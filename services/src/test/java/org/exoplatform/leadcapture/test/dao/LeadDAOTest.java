package org.exoplatform.leadcapture.test.dao;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

import org.junit.Test;

import org.exoplatform.leadcapture.dao.LeadDAO;
import org.exoplatform.leadcapture.entity.LeadEntity;
import org.exoplatform.leadcapture.exception.UnsupportedLeadSortException;
import org.exoplatform.leadcapture.test.BaseLeadManagementTest;
import org.exoplatform.leadcapture.test.LogCapture;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;

public class LeadDAOTest extends BaseLeadManagementTest {

  private static final long   ONE_DAY                      = 24L * 60 * 60 * 1000;

  private static final String UNSUPPORTED_SORT_ATTRIBUTE = "Unsupported lead sort attribute";

  /**
   * Closes the quote of a filter value and adds a predicate that is true for
   * every lead, while matching no lead when it is handled as a plain value.
   */
  private static final String TAUTOLOGY = "nomatch' or lead.id > 0 or lead.mail = 'nomatch";

  protected String userName = "root";

  /**
   * Check that service is instantiated and functional
   */
  @Test
  public void testServiceInstantiated() {
    LeadDAO leadDAO = getService(LeadDAO.class);
    assertNotNull(leadDAO);
  }

  @Test
  public void getLeadByMail() {
    LeadDAO leadDAO = getService(LeadDAO.class);
    LeadEntity entity = leadDAO.getLeadByMail(mail);
    assertEquals(null, entity);
    newLead();
    entity = leadDAO.getLeadByMail(mail);
    assertNotNull(entity);
  }

  @Test
  public void searchTermIsHandledAsAValue() {
    newLead();
    assertNoLeadMatches(TAUTOLOGY, null, null, null, null);
  }

  @Test
  public void statusFilterIsHandledAsAValue() {
    newLead();
    assertNoLeadMatches(null, TAUTOLOGY, null, null, null);
  }

  @Test
  public void ownerFilterIsHandledAsAValue() {
    newLead();
    assertNoLeadMatches(null, null, TAUTOLOGY, null, null);
  }

  @Test
  public void captureMethodFilterIsHandledAsAValue() {
    newLead();
    assertNoLeadMatches(null, null, null, TAUTOLOGY, null);
  }

  @Test
  public void zoneFilterIsHandledAsAValue() {
    newLead();
    assertNoLeadMatches(null, null, null, null, TAUTOLOGY);
  }

  @Test
  public void searchTermWithAQuoteFindsTheLead() {
    LeadDAO leadDAO = getService(LeadDAO.class);
    newLead("brien@a.test", "Pat", "O'Brien", "Acme", "France");
    newLead("other@a.test", "Sam", "Other", "Globex", "Spain");

    List<LeadEntity> leads = search(leadDAO, "O'Brien");

    assertEquals(1, leads.size());
    assertEquals("brien@a.test", leads.get(0).getMail());
    assertEquals(1, leadDAO.countLeads("O'Brien", null, null, null, null, null, null, 0, 0, false));
  }

  @Test
  public void searchTermIsMatchedAgainstEachSearchedColumn() {
    LeadDAO leadDAO = getService(LeadDAO.class);
    newLead("a@a.test", "Alice", "Zed", "Acme", "France");
    newLead("b@b.test", "Bob", "Young", "Globex", "Spain");

    assertEquals("a@a.test", onlyMail(search(leadDAO, "ALICE")));
    assertEquals("b@b.test", onlyMail(search(leadDAO, "young")));
    assertEquals("a@a.test", onlyMail(search(leadDAO, "a@a.t")));
    assertEquals("b@b.test", onlyMail(search(leadDAO, "spain")));
    assertEquals("a@a.test", onlyMail(search(leadDAO, "acme")));
    assertEquals(2, search(leadDAO, "e").size());
    assertEquals(2, leadDAO.countLeads("e", null, null, null, null, null, null, 0, 0, false));
  }

  @Test
  public void boundFiltersSelectTheLeadsTheyDescribe() {
    LeadDAO leadDAO = getService(LeadDAO.class);
    String yesterday = formatDay(new Date(System.currentTimeMillis() - ONE_DAY));
    String tomorrow = formatDay(new Date(System.currentTimeMillis() + ONE_DAY));
    status = "Open";
    assignee = "root";
    captureMethod = "web";
    geographiqueZone = "EMEA";
    LeadEntity lead = newLead("a@a.test", "Alice", "Zed", "Acme", "France");
    lead.setUsersNumber("50");
    leadDAO.update(lead);
    newLeadWith("b@b.test", "Closed", "john", "mail", "APAC");

    assertFilters(leadDAO, 1, "Open", "root", "web", yesterday, tomorrow, "EMEA", 40, 60);
    assertFilters(leadDAO, 0, "Closed", "root", "web", yesterday, tomorrow, "EMEA", 40, 60);
    assertFilters(leadDAO, 0, "Open", "john", "web", yesterday, tomorrow, "EMEA", 40, 60);
    assertFilters(leadDAO, 0, "Open", "root", "mail", yesterday, tomorrow, "EMEA", 40, 60);
    assertFilters(leadDAO, 0, "Open", "root", "web", tomorrow, tomorrow, "EMEA", 40, 60);
    assertFilters(leadDAO, 0, "Open", "root", "web", yesterday, yesterday, "EMEA", 40, 60);
    assertFilters(leadDAO, 0, "Open", "root", "web", yesterday, tomorrow, "APAC", 40, 60);
    assertFilters(leadDAO, 0, "Open", "root", "web", yesterday, tomorrow, "EMEA", 60, 60);
    assertFilters(leadDAO, 0, "Open", "root", "web", yesterday, tomorrow, "EMEA", 40, 40);
  }

  /**
   * A minimum or a maximum users number is a filter on its own: used with no
   * other filter, it still narrows the list and its count.
   */
  @Test
  public void usersNumberAloneNarrowsTheLeads() {
    LeadDAO leadDAO = getService(LeadDAO.class);
    LeadEntity smaller = newLead("small@a.test", "Sue", "Small", "Acme", "France");
    smaller.setUsersNumber("40");
    leadDAO.update(smaller);
    LeadEntity larger = newLead("large@a.test", "Leo", "Large", "Globex", "Spain");
    larger.setUsersNumber("70");
    leadDAO.update(larger);

    assertEquals("large@a.test", onlyMail(leadDAO.getLeads(null, null, null, null, null, null, null, 50, 0, false, 0, 10, null, false)));
    assertEquals(1, leadDAO.countLeads(null, null, null, null, null, null, null, 50, 0, false));
    assertEquals("small@a.test", onlyMail(leadDAO.getLeads(null, null, null, null, null, null, null, 0, 50, false, 0, 10, null, false)));
    assertEquals(1, leadDAO.countLeads(null, null, null, null, null, null, null, 0, 50, false));
    assertEquals(2, leadDAO.countLeads(null, null, null, null, null, null, null, 0, 0, false));
  }

  /**
   * A search term narrows the other filters: a lead matching the term is still
   * excluded by a status or an owner it does not have.
   */
  @Test
  public void searchTermCombinedWithAFilterKeepsThatFilter() {
    LeadDAO leadDAO = getService(LeadDAO.class);
    newLeadWith("a@a.test", "Open", "root", "web", "EMEA");
    newLeadWith("b@b.test", "Closed", "john", "web", "EMEA");

    List<LeadEntity> byStatus = leadDAO.getLeads("b@b.test", "Open", null, null, null, null, null, 0, 0, false, 0, 10, null, false);
    assertTrue(byStatus.isEmpty());
    assertEquals(0, leadDAO.countLeads("b@b.test", "Open", null, null, null, null, null, 0, 0, false));

    List<LeadEntity> byOwner = leadDAO.getLeads("b@b.test", null, "root", null, null, null, null, 0, 0, false, 0, 10, null, false);
    assertTrue(byOwner.isEmpty());
    assertEquals(0, leadDAO.countLeads("b@b.test", null, "root", null, null, null, null, 0, 0, false));

    assertEquals("a@a.test", onlyMail(leadDAO.getLeads(".test", "Open", null, null, null, null, null, 0, 0, false, 0, 10, null, false)));
    assertEquals(1, leadDAO.countLeads(".test", null, "root", null, null, null, null, 0, 0, false));
  }

  /**
   * The {@code to} bound covers its whole day: a lead created that day after
   * midnight is selected, one created the next day is not.
   */
  @Test
  public void toBoundIncludesTheWholeDay() {
    LeadDAO leadDAO = getService(LeadDAO.class);
    LeadEntity sameDay = newLead("a@a.test", "Alice", "Zed", "Acme", "France");
    sameDay.setCreatedDate(at(2026, Calendar.MARCH, 10, 23, 30));
    leadDAO.update(sameDay);
    LeadEntity nextDay = newLead("b@b.test", "Bob", "Young", "Globex", "Spain");
    nextDay.setCreatedDate(at(2026, Calendar.MARCH, 11, 0, 30));
    leadDAO.update(nextDay);

    List<LeadEntity> leads = leadDAO.getLeads(null, null, null, null, "2026-03-10", "2026-03-10", null, 0, 0, false, 0, 10, null, false);

    assertEquals("a@a.test", onlyMail(leads));
    assertEquals(1, leadDAO.countLeads(null, null, null, null, "2026-03-10", "2026-03-10", null, 0, 0, false));
  }

  @Test
  public void activeStatusFilterExcludesInactiveLeads() {
    LeadDAO leadDAO = getService(LeadDAO.class);
    newLeadWith("a@a.test", "Open", "root", "web", "EMEA");
    newLeadWith("b@b.test", "Recycled", "root", "web", "EMEA");
    newLeadWith("c@c.test", "Duplicate", "root", "web", "EMEA");

    List<LeadEntity> leads = leadDAO.getLeads(null, "active", null, null, null, null, null, 0, 0, false, 0, 10, null, false);

    assertEquals("a@a.test", onlyMail(leads));
    assertEquals(1, leadDAO.countLeads(null, "active", null, null, null, null, null, 0, 0, false));
  }

  @Test
  public void notAssignedFilterKeepsTheLeadsWithoutOwner() {
    LeadDAO leadDAO = getService(LeadDAO.class);
    newLeadWith("a@a.test", "Open", "root", "web", "EMEA");
    LeadEntity unassigned = newLeadWith("b@b.test", "Open", "root", "web", "EMEA");
    unassigned.setAssignee(null);
    leadDAO.update(unassigned);

    List<LeadEntity> leads = leadDAO.getLeads(null, null, null, null, null, null, null, 0, 0, true, 0, 10, null, false);

    assertEquals("b@b.test", onlyMail(leads));
    assertEquals(1, leadDAO.countLeads(null, null, null, null, null, null, null, 0, 0, true));
  }

  @Test
  public void leadsAreSortedByTheRequestedAttribute() {
    LeadDAO leadDAO = getService(LeadDAO.class);
    newLead("a@a.test", "Alice", "Zed", "Acme", "France");
    newLead("b@b.test", "Bob", "Young", "Globex", "Spain");

    assertEquals("a@a.test", sorted(leadDAO, "company", false).get(0).getMail());
    assertEquals("b@b.test", sorted(leadDAO, "company", true).get(0).getMail());
    assertEquals("b@b.test", sorted(leadDAO, null, false).get(0).getMail());
  }

  /**
   * The Country column of the list sorts on the {@code country} attribute of the
   * lead: the list answers in country order, in both directions.
   */
  @Test
  public void leadsAreSortedByCountry() {
    LeadDAO leadDAO = getService(LeadDAO.class);
    newLead("a@a.test", "Alice", "Zed", "Acme", "Spain");
    newLead("b@b.test", "Bob", "Young", "Globex", "France");
    newLead("c@c.test", "Cy", "Xi", "Initech", "Italy");

    assertEquals(List.of("b@b.test", "c@c.test", "a@a.test"), mails(sorted(leadDAO, "country", false)));
    assertEquals(List.of("a@a.test", "c@c.test", "b@b.test"), mails(sorted(leadDAO, "country", true)));
  }

  /**
   * A sort value that is valid in the statement once concatenated (it only
   * changes the order) is refused by the allow-list, with its own message.
   */
  @Test
  public void sortAttributeOutsideTheLeadModelIsRefused() {
    LeadDAO leadDAO = getService(LeadDAO.class);
    newLead();

    IllegalArgumentException refused = assertThrows(UnsupportedLeadSortException.class,
                                                    () -> sorted(leadDAO, "mail DESC, lead.id", false));
    assertEquals(UNSUPPORTED_SORT_ATTRIBUTE, refused.getMessage());
  }

  /**
   * The query engine also refuses an unknown attribute by itself, with another
   * message: the allow-list's message tells that the value never reached it.
   */
  @Test
  public void unknownSortAttributeIsRefusedByTheAllowList() {
    LeadDAO leadDAO = getService(LeadDAO.class);
    newLead();

    IllegalArgumentException refused = assertThrows(IllegalArgumentException.class,
                                                    () -> sorted(leadDAO, "noSuchAttribute", false));
    assertEquals(UNSUPPORTED_SORT_ATTRIBUTE, refused.getMessage());
  }

  /**
   * A refused sort attribute is an error of the request: the DAO leaves it to
   * its caller to report and writes nothing itself.
   */
  @Test
  public void refusedSortAttributeIsNotLoggedByTheDao() {
    LeadDAO leadDAO = getService(LeadDAO.class);
    newLead();

    try (LogCapture logs = new LogCapture(LeadDAO.class)) {
      assertThrows(IllegalArgumentException.class, () -> sorted(leadDAO, "noSuchAttribute", false));

      assertTrue(logs.events().isEmpty());
    }
  }

  /**
   * A failure of the leads query itself is logged once, with its cause, as a
   * failure to get leads.
   */
  @Test
  public void failedLeadsQueryIsLoggedAsAFailureToGetLeads() {
    LeadDAO leadDAO = mock(LeadDAO.class, invocation -> {
      if ("getEntityManager".equals(invocation.getMethod().getName())) {
        throw new IllegalStateException("database unavailable");
      }
      return invocation.callRealMethod();
    });

    try (LogCapture logs = new LogCapture(LeadDAO.class)) {
      assertThrows(IllegalStateException.class, () -> sorted(leadDAO, null, false));

      List<ILoggingEvent> events = logs.events();
      assertEquals(1, events.size());
      assertEquals(Level.WARN, events.get(0).getLevel());
      assertNotNull(events.get(0).getThrowableProxy());
      String message = events.get(0).getFormattedMessage();
      assertTrue(message, message.contains("get leads with offset = 0 and limit = 10"));
      assertFalse(message, message.contains("scores"));
    }
  }

  /**
   * A request without the {@code notassigned} parameter reaches the DAO with a
   * null value, which means that the filter is off.
   */
  @Test
  public void missingNotAssignedFilterMeansFalse() {
    LeadDAO leadDAO = getService(LeadDAO.class);
    newLeadWith("a@a.test", "Open", "root", "web", "EMEA");
    LeadEntity unassigned = newLeadWith("b@b.test", "Open", "root", "web", "EMEA");
    unassigned.setAssignee(null);
    leadDAO.update(unassigned);

    List<LeadEntity> leads = leadDAO.getLeads(null, null, null, null, null, null, null, 0, 0, null, 0, 10, null, false);

    assertEquals(2, leads.size());
    assertEquals(2, leadDAO.countLeads(null, null, null, null, null, null, null, 0, 0, null));

    List<LeadEntity> openLeads = leadDAO.getLeads(null, "Open", null, null, null, null, null, 0, 0, null, 0, 10, null, false);

    assertEquals(2, openLeads.size());
    assertEquals(2, leadDAO.countLeads(null, "Open", null, null, null, null, null, 0, 0, null));
  }

  /**
   * A date that cannot be parsed is not applied as a filter. When it is the only
   * filter of the request, no predicate is left and the leads are listed as
   * they are without a filter.
   */
  @Test
  public void unparsableDateAsTheOnlyFilterListsTheLeads() {
    LeadDAO leadDAO = getService(LeadDAO.class);
    newLead("a@a.test", "Alice", "Zed", "Acme", "France");
    newLead("b@b.test", "Bob", "Young", "Globex", "Spain");

    List<LeadEntity> unparsableFrom = leadDAO.getLeads(null, null, null, null, "not a date", null, null, 0, 0, false, 0, 10, null, false);
    List<LeadEntity> unparsableTo = leadDAO.getLeads(null, null, null, null, null, "not a date", null, 0, 0, false, 0, 10, null, false);

    assertEquals(2, unparsableFrom.size());
    assertEquals(2, unparsableTo.size());
    assertEquals(2, leadDAO.countLeads(null, null, null, null, "not a date", null, null, 0, 0, false));
    assertEquals(2, leadDAO.countLeads(null, null, null, null, null, "not a date", null, 0, 0, false));
  }

  private void assertNoLeadMatches(String search, String status, String owner, String captureMethod, String zone) {
    LeadDAO leadDAO = getService(LeadDAO.class);
    assertEquals(1, leadDAO.countLeads(null, null, null, null, null, null, null, 0, 0, false));

    List<LeadEntity> leads = leadDAO.getLeads(search, status, owner, captureMethod, null, null, zone, 0, 0, false, 0, 10, null, false);
    long count = leadDAO.countLeads(search, status, owner, captureMethod, null, null, zone, 0, 0, false);

    assertTrue(leads.isEmpty());
    assertEquals(0, count);
  }

  private void assertFilters(LeadDAO leadDAO,
                             int expected,
                             String status,
                             String owner,
                             String captureMethod,
                             String from,
                             String to,
                             String zone,
                             int min,
                             int max) {
    List<LeadEntity> leads = leadDAO.getLeads(null, status, owner, captureMethod, from, to, zone, min, max, false, 0, 10, null, false);
    assertEquals(expected, leads.size());
    assertEquals(expected, leadDAO.countLeads(null, status, owner, captureMethod, from, to, zone, min, max, false));
    if (expected == 1) {
      assertEquals("a@a.test", leads.get(0).getMail());
    }
  }

  private List<LeadEntity> search(LeadDAO leadDAO, String search) {
    return leadDAO.getLeads(search, null, null, null, null, null, null, 0, 0, false, 0, 10, null, false);
  }

  private List<LeadEntity> sorted(LeadDAO leadDAO, String sortBy, boolean sortDesc) {
    return leadDAO.getLeads(null, null, null, null, null, null, null, 0, 0, false, 0, 10, sortBy, sortDesc);
  }

  private List<String> mails(List<LeadEntity> leads) {
    return leads.stream().map(LeadEntity::getMail).toList();
  }

  private String onlyMail(List<LeadEntity> leads) {
    assertEquals(1, leads.size());
    return leads.get(0).getMail();
  }

  private Date at(int year, int month, int day, int hour, int minute) {
    Calendar calendar = Calendar.getInstance();
    calendar.clear();
    calendar.set(year, month, day, hour, minute);
    return calendar.getTime();
  }

  private String formatDay(Date date) {
    return new SimpleDateFormat("yyyy-MM-dd").format(date);
  }

  private LeadEntity newLead(String mail, String firstName, String lastName, String company, String country) {
    this.mail = mail;
    this.firstName = firstName;
    this.lastName = lastName;
    this.company = company;
    this.inferredCountry = country;
    return newLead();
  }

  private LeadEntity newLeadWith(String mail, String status, String assignee, String captureMethod, String zone) {
    this.status = status;
    this.assignee = assignee;
    this.captureMethod = captureMethod;
    this.geographiqueZone = zone;
    return newLead(mail, firstName, lastName, company, inferredCountry);
  }

}
