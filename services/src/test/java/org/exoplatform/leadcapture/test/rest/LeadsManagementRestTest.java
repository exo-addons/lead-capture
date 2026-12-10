/*
 * Copyright (C) 2026 eXo Platform SAS.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package org.exoplatform.leadcapture.test.rest;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.ws.rs.core.Response;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;

import org.exoplatform.leadcapture.Utils;
import org.exoplatform.leadcapture.dto.FormInfo;
import org.exoplatform.leadcapture.dto.LeadCaptureSettings;
import org.exoplatform.leadcapture.dto.LeadDTO;
import org.exoplatform.leadcapture.dto.PersonalTask;
import org.exoplatform.leadcapture.exception.UnsupportedLeadSortException;
import org.exoplatform.leadcapture.rest.LeadsManagementRest;
import org.exoplatform.leadcapture.services.LeadCaptureSettingsService;
import org.exoplatform.leadcapture.services.LeadsManagementService;
import org.exoplatform.leadcapture.test.LogCapture;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.service.rest.Util;
import org.exoplatform.task.exception.EntityNotFoundException;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;

/**
 * Unit test of the status and the body {@link LeadsManagementRest} answers when
 * the service refuses or fails: the response never carries an exception
 * message, the cause is logged once on the server, and a refused leads list
 * request is a 400 logged without a stack trace.
 */
public class LeadsManagementRestTest {

  private static final String                  INTERNAL_DETAIL        = "could not execute statement [FK_LEAD_TASK] in /srv/exo/data/lead";

  private static final String                  UNSUPPORTED_SORT       = "Unsupported lead sort attribute";

  private static final long                    ID                     = 7L;

  private LeadsManagementService               leadsManagementService;

  private LeadCaptureSettingsService           leadCaptureSettingsService;

  private LeadsManagementRest                  rest;

  private MockedStatic<Util>                   util;

  private LogCapture                           logs;

  @Before
  public void setUp() {
    leadsManagementService = mock(LeadsManagementService.class, invocation -> {
      throw new IllegalStateException(INTERNAL_DETAIL);
    });
    leadCaptureSettingsService = mock(LeadCaptureSettingsService.class);
    LeadCaptureSettings settings = new LeadCaptureSettings();
    settings.setCaptureEnabled(true);
    settings.setCaptureToken("token");
    settings.setAllowedCaptureSourceDomain("https://www.example.com");
    when(leadCaptureSettingsService.getSettings()).thenReturn(settings);
    Identity identity = mock(Identity.class);
    when(identity.getRemoteId()).thenReturn("root");
    util = mockStatic(Util.class);
    util.when(() -> Util.getAuthenticatedUserIdentity("portal")).thenReturn(identity);
    rest = new LeadsManagementRest(leadsManagementService, leadCaptureSettingsService);
    logs = new LogCapture(LeadsManagementRest.class);
  }

  @After
  public void tearDown() {
    logs.close();
    util.close();
  }

  @Test
  public void unsupportedSortAttributeIsAnsweredWithBadRequestAndItsMessageCode() throws Exception {
    leadsManagementService = serviceRefusing(new UnsupportedLeadSortException());
    rest = new LeadsManagementRest(leadsManagementService, leadCaptureSettingsService);

    Response response = getLeads();

    assertEquals(Response.Status.BAD_REQUEST.getStatusCode(), response.getStatus());
    assertEquals("leads.sort.unsupported", response.getEntity());
  }

  /**
   * An IllegalArgumentException that is not the refusal of the sort attribute
   * comes from the query engine: it is a failure of the server, answered with
   * the fixed phrase and logged with its cause.
   */
  @Test
  public void otherIllegalArgumentOfTheLeadsListIsAnsweredWithServerError() throws Exception {
    leadsManagementService = serviceRefusing(new IllegalArgumentException(INTERNAL_DETAIL));
    rest = new LeadsManagementRest(leadsManagementService, leadCaptureSettingsService);

    Response response = getLeads();

    assertEquals(Response.Status.INTERNAL_SERVER_ERROR.getStatusCode(), response.getStatus());
    assertEquals("Internal server error", response.getEntity());
    assertLoggedOnceWithItsCause("get leads list");
  }

  @Test
  public void refusedLeadsListRequestIsLoggedOnceWithoutStackTrace() throws Exception {
    leadsManagementService = serviceRefusing(new UnsupportedLeadSortException());
    rest = new LeadsManagementRest(leadsManagementService, leadCaptureSettingsService);

    getLeads();

    List<ILoggingEvent> events = logs.events();
    assertEquals(1, events.size());
    ILoggingEvent event = events.get(0);
    assertEquals(Level.WARN, event.getLevel());
    assertNull(event.getThrowableProxy());
    assertTrue(event.getFormattedMessage(), event.getFormattedMessage().contains(UNSUPPORTED_SORT));
  }

  @Test
  public void failedLeadsListIsAnsweredWithAFixedPhraseAndItsCauseIsLogged() throws Exception {
    Response response = getLeads();

    assertEquals(Response.Status.INTERNAL_SERVER_ERROR.getStatusCode(), response.getStatus());
    assertEquals("Internal server error", response.getEntity());
    assertLoggedOnceWithItsCause("get leads list");
  }

  @Test
  public void missingTaskIsAnsweredWithNotFoundAndNoBody() throws Exception {
    leadsManagementService = mock(LeadsManagementService.class);
    when(leadsManagementService.getTask(ID)).thenThrow(new EntityNotFoundException(ID, Object.class));
    rest = new LeadsManagementRest(leadsManagementService, leadCaptureSettingsService);

    Response response = rest.getTask(null, ID);

    assertEquals(Response.Status.NOT_FOUND.getStatusCode(), response.getStatus());
    assertNull(response.getEntity());
    assertTrue("a missing task is not an incident", logs.events().isEmpty());
  }

  @Test
  public void captureOfALeadWithoutNamesIsNotBlockedByTheBlacklists() throws Exception {
    LeadsManagementService service = mock(LeadsManagementService.class);
    rest = captureRestWithBlacklists(service);
    LeadDTO lead = new LeadDTO();
    lead.setMail("lead@example.com");

    Response response = rest.add(null, "token", formInfoOf(lead));

    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    verify(service).addLeadInfo(any(FormInfo.class), eq(true));
  }

  @Test
  public void blacklistedLeadIsStillRefused() throws Exception {
    LeadsManagementService service = mock(LeadsManagementService.class);
    rest = captureRestWithBlacklists(service);
    LeadDTO byMail = leadWith("someone@spam.test", "Jane", "Doe", "Initech");
    LeadDTO byFirstName = leadWith("jane@example.com", "Spammer", "Doe", "Initech");
    LeadDTO byLastName = leadWith("jane@example.com", "Jane", "Botson", "Initech");
    LeadDTO byCompany = leadWith("jane@example.com", "Jane", "Doe", "Evil Corp");
    LeadDTO allowed = leadWith("jane@example.com", "Jane", "Doe", "Initech");

    for (LeadDTO refused : List.of(byMail, byFirstName, byLastName, byCompany)) {
      Response response = rest.add(null, "token", formInfoOf(refused));

      assertEquals(refused.getMail() + refused.getFirstName() + refused.getLastName() + refused.getCompany(),
                   Response.Status.UNAUTHORIZED.getStatusCode(),
                   response.getStatus());
    }
    verify(service, never()).addLeadInfo(any(FormInfo.class), anyBoolean());
    assertEquals(Response.Status.OK.getStatusCode(), rest.add(null, "token", formInfoOf(allowed)).getStatus());
  }

  @Test
  public void preflightAnswersTheCaptureHeadersOfTheSettings() throws Exception {
    Response response = rest.allowCORS(null);

    assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
    assertEquals("https://www.example.com", response.getMetadata().getFirst("Access-Control-Allow-Origin"));
    assertEquals("*", response.getMetadata().getFirst("Access-Control-Allow-Headers"));
    assertEquals("POST", response.getMetadata().getFirst("Access-Control-Request-Method"));
    assertTrue("a preflight is not an incident", logs.events().isEmpty());
  }

  /**
   * The allowed origin comes from the settings: when they cannot be read the
   * preflight answers no header at all.
   */
  @Test
  public void failedPreflightAnswersNoBodyAndNoCorsHeader() throws Exception {
    rest = new LeadsManagementRest(leadsManagementService, failingSettings());

    Response response = rest.allowCORS(null);

    assertEquals(Response.Status.INTERNAL_SERVER_ERROR.getStatusCode(), response.getStatus());
    assertNull(response.getEntity());
    assertTrue("no header: " + response.getMetadata(), response.getMetadata().isEmpty());
    assertLoggedOnceWithItsCause("answer the lead capture preflight");
  }

  /**
   * The endpoints check the mail of a lead before looking it up in the
   * blacklists, so the guard on a missing mail is only reached by a direct call.
   */
  @Test
  public void leadWithoutFieldsIsNotBlacklisted() {
    rest = captureRestWithBlacklists(mock(LeadsManagementService.class));

    assertFalse(rest.isBlacklisted(new LeadDTO()));
  }

  /**
   * Every endpoint answers its status alone when its service fails, and logs the
   * cause once.
   */
  @Test
  public void failedEndpointsAnswerTheirStatusWithoutTheExceptionMessage() throws Exception {
    for (Map.Entry<String, Call> endpoint : failingEndpoints().entrySet()) {
      try (LogCapture capture = new LogCapture(LeadsManagementRest.class)) {
        Response response = endpoint.getValue().call();

        assertEquals(endpoint.getKey(), Response.Status.INTERNAL_SERVER_ERROR.getStatusCode(), response.getStatus());
        assertNull(endpoint.getKey() + " answers a body", response.getEntity());
        List<ILoggingEvent> errors = errors(capture);
        assertEquals(endpoint.getKey() + " logs its failure once", 1, errors.size());
        assertNotNull(endpoint.getKey() + " logs its cause", errors.get(0).getThrowableProxy());
      }
    }
  }

  /**
   * The log record of an operation names that operation: the message of the
   * leads list is not reused for the other reads and writes.
   */
  @Test
  public void failedEndpointsLogTheirOwnOperation() throws Exception {
    Map<String, String> operations = new LinkedHashMap<>();
    operations.put("getLead", "get lead " + ID);
    operations.put("getTimeLine", "get timeline for lead " + ID);
    operations.put("exportLeads", "export leads");
    operations.put("createLead", "create lead");
    Map<String, Call> endpoints = failingEndpoints();
    for (Map.Entry<String, String> operation : operations.entrySet()) {
      try (LogCapture capture = new LogCapture(LeadsManagementRest.class)) {
        endpoints.get(operation.getKey()).call();

        List<ILoggingEvent> errors = errors(capture);
        assertEquals(operation.getKey(), 1, errors.size());
        assertTrue(operation.getKey() + " logs: " + errors.get(0).getFormattedMessage(),
                   errors.get(0).getFormattedMessage().contains(operation.getValue()));
      }
    }
  }

  private Map<String, Call> failingEndpoints() {
    LeadDTO lead = new LeadDTO();
    lead.setId(ID);
    lead.setMail("lead@example.com");
    lead.setAssignee("root");
    lead.setStatus("Open");
    LeadDTO capturedLead = new LeadDTO();
    capturedLead.setMail("captured@example.com");
    FormInfo formInfo = new FormInfo();
    formInfo.setLead(capturedLead);
    PersonalTask task = new PersonalTask();
    task.setId(ID);
    task.setFormattedDueDate(Utils.taskFormatter.format(new Date()));
    Map<String, Call> endpoints = new LinkedHashMap<>();
    endpoints.put("getLead", () -> rest.getLead(null, ID));
    endpoints.put("allowCORS", () -> new LeadsManagementRest(leadsManagementService, failingSettings()).allowCORS(null));
    endpoints.put("add", () -> rest.add(null, "token", formInfo));
    endpoints.put("addWithFailingSettings",
                  () -> new LeadsManagementRest(leadsManagementService, failingSettings()).add(null, "token", formInfo));
    endpoints.put("addWithFailingLaterSettingsRead",
                  () -> new LeadsManagementRest(leadsManagementService, settingsFailingAfterTheFirstRead()).add(null, "token", formInfo));
    endpoints.put("deleteLead", () -> rest.deleteLead(null, ID));
    endpoints.put("deleteLeads", () -> rest.deleteLeads(null, List.of(ID)));
    endpoints.put("update", () -> rest.update(null, ID, lead));
    endpoints.put("suspend", () -> rest.suspend(null, Map.of("mail", "lead@example.com", "cause", "unsubscribed")));
    endpoints.put("assign", () -> rest.assign(null, lead));
    endpoints.put("updateStatus", () -> rest.updateStatus(null, lead));
    endpoints.put("resetTask", () -> rest.resetTask(null, ID));
    endpoints.put("getResponses", () -> rest.getResponses(null, ID));
    endpoints.put("getTimeLine", () -> rest.getTimeLine(null, ID));
    endpoints.put("addPersonalTask", () -> rest.addPersonalTask(null, task));
    endpoints.put("updateTask", () -> rest.updateTask(null, ID, task));
    endpoints.put("getPersonalTasks", () -> rest.getPersonalTasks(null, ID));
    endpoints.put("addComment", () -> rest.addComment(null, ID, "a comment"));
    endpoints.put("getComments", () -> rest.getComments(null, ID));
    endpoints.put("getTask", () -> rest.getTask(null, ID));
    endpoints.put("getMarketers", () -> new LeadsManagementRest(leadsManagementService, failingSettings()).getMarketers(null));
    endpoints.put("importLeads", () -> rest.importLeads(null, new ArrayList<>(List.of(formInfo))));
    endpoints.put("exportLeads", () -> rest.exportLeads(null));
    endpoints.put("createLead", () -> rest.createLead(null, lead));
    endpoints.put("updateMethodes", () -> rest.updateMethodes(null));
    endpoints.put("mergeZone", () -> rest.mergeZone(null));
    return endpoints;
  }

  private LeadsManagementRest captureRestWithBlacklists(LeadsManagementService service) {
    LeadCaptureSettings settings = new LeadCaptureSettings();
    settings.setCaptureEnabled(true);
    settings.setCaptureToken("token");
    settings.setMailsBlackList("@spam.test");
    settings.setFirstNamesBlackList("Spammer");
    settings.setLaslNamesBlackList("Botson");
    settings.setCompaniesBlackList("Evil Corp");
    when(leadCaptureSettingsService.getSettings()).thenReturn(settings);
    return new LeadsManagementRest(service, leadCaptureSettingsService);
  }

  private LeadDTO leadWith(String mail, String firstName, String lastName, String company) {
    LeadDTO lead = new LeadDTO();
    lead.setMail(mail);
    lead.setFirstName(firstName);
    lead.setLastName(lastName);
    lead.setCompany(company);
    return lead;
  }

  private FormInfo formInfoOf(LeadDTO lead) {
    FormInfo formInfo = new FormInfo();
    formInfo.setLead(lead);
    return formInfo;
  }

  private LeadCaptureSettingsService failingSettings() {
    LeadCaptureSettingsService settingsService = mock(LeadCaptureSettingsService.class);
    when(settingsService.getSettings()).thenThrow(new IllegalStateException(INTERNAL_DETAIL));
    return settingsService;
  }

  private LeadCaptureSettingsService settingsFailingAfterTheFirstRead() {
    LeadCaptureSettings settings = new LeadCaptureSettings();
    settings.setCaptureEnabled(true);
    settings.setCaptureToken("token");
    LeadCaptureSettingsService settingsService = mock(LeadCaptureSettingsService.class);
    when(settingsService.getSettings()).thenReturn(settings).thenThrow(new IllegalStateException(INTERNAL_DETAIL));
    return settingsService;
  }

  private Response getLeads() throws Exception {
    return rest.getLeads(null, null, null, null, null, null, null, null, 0, 0, null, "noSuchAttribute", null, 1, 10, null);
  }

  private LeadsManagementService serviceRefusing(RuntimeException refusal) {
    LeadsManagementService service = mock(LeadsManagementService.class);
    when(service.getLeads(nullable(String.class),
                          nullable(String.class),
                          nullable(String.class),
                          nullable(String.class),
                          nullable(String.class),
                          nullable(String.class),
                          nullable(String.class),
                          anyInt(),
                          anyInt(),
                          nullable(Boolean.class),
                          nullable(String.class),
                          nullable(Boolean.class),
                          anyInt(),
                          anyInt(),
                          nullable(Boolean.class))).thenThrow(refusal);
    return service;
  }

  private List<ILoggingEvent> errors(LogCapture capture) {
    return capture.events().stream().filter(event -> event.getLevel() == Level.ERROR).toList();
  }

  private void assertLoggedOnceWithItsCause(String operation) {
    List<ILoggingEvent> errors = errors(logs);
    assertEquals(1, errors.size());
    assertNotNull(errors.get(0).getThrowableProxy());
    assertTrue(errors.get(0).getFormattedMessage(), errors.get(0).getFormattedMessage().contains(operation));
  }

  @FunctionalInterface
  private interface Call {
    Response call() throws Exception;
  }

}
