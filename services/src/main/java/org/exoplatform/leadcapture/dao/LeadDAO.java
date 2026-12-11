package org.exoplatform.leadcapture.dao;

import static org.exoplatform.leadcapture.Utils.*;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.apache.commons.lang3.StringUtils;

import org.exoplatform.commons.persistence.impl.GenericDAOJPAImpl;
import org.exoplatform.leadcapture.entity.LeadEntity;
import org.exoplatform.leadcapture.exception.UnsupportedLeadSortException;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;

import jakarta.persistence.NoResultException;
import jakarta.persistence.TypedQuery;
import jakarta.persistence.metamodel.SingularAttribute;

public class LeadDAO extends GenericDAOJPAImpl<LeadEntity, Long> {

  private static final Log    LOG           = ExoLogger.getLogger(LeadDAO.class);

  private static final String WHERE_KEYWORD = " where ";

  public List<LeadEntity> getLeads(String search,
                                   String status,
                                   String owner,
                                   String captureMethod,
                                   String from,
                                   String to,
                                   String zone,
                                   int min,
                                   int max,
                                   Boolean notassigned,
                                   int offset,
                                   int limit,
                                   String sortBy,
                                   boolean sortDesc) {
    // A refused sort attribute is an error of the request, reported by the
    // caller: it is checked before the try block, which logs failures of the
    // query itself.
    String orderByClause = buildOrderByClause(sortBy, sortDesc);
    try {
      Map<String, Object> parameters = new HashMap<>();
      String queryString = "SELECT lead FROM LeadEntity lead"
          + buildWhereClause(parameters, search, status, owner, captureMethod, from, to, zone, min, max, notassigned)
          + orderByClause;
      TypedQuery<LeadEntity> query = getEntityManager().createQuery(queryString, LeadEntity.class);
      parameters.forEach((name, value) -> query.setParameter(name, value));
      if (offset >= 0 && limit > 0) {
        query.setFirstResult(offset).setMaxResults(limit);
      }
      return query.getResultList();
    } catch (Exception e) {
      LOG.warn("Exception while attempting to get leads with offset = {} and limit = {}.", offset, limit, e);
      throw e;
    }
  }

  public long countLeads(String search,
                         String status,
                         String owner,
                         String captureMethod,
                         String from,
                         String to,
                         String zone,
                         int min,
                         int max,
                         Boolean notassigned) {
    try {
      Map<String, Object> parameters = new HashMap<>();
      String queryString = "SELECT count(lead.id) FROM  LeadEntity lead"
          + buildWhereClause(parameters, search, status, owner, captureMethod, from, to, zone, min, max, notassigned);
      TypedQuery<Long> query = getEntityManager().createQuery(queryString, Long.class);
      parameters.forEach((name, value) -> query.setParameter(name, value));
      return query.getSingleResult();
    } catch (Exception e) {
      LOG.warn("Exception while attempting to get leads count.", e);
      throw e;
    }
  }

  public LeadEntity getLeadByMail(String mail) {

    TypedQuery<LeadEntity> query = getEntityManager().createNamedQuery("LeadEntity.getLeadByMail", LeadEntity.class)
                                                     .setParameter("mail", mail);

    try {
      return query.getSingleResult();
    } catch (NoResultException e) {
      return null;
    } catch (Exception e) {
      LOG.error("Error occurred when trying to get lead by email {}", mail, e);
      return null;
    }
  }
  public List<LeadEntity> getLeadsByStatus(String status) {

    TypedQuery<LeadEntity> query = getEntityManager().createNamedQuery("LeadEntity.getLeadsByStatus", LeadEntity.class)
                                                     .setParameter("status", status);

    try {
      return query.getResultList();
    } catch (NoResultException e) {
      return new ArrayList<LeadEntity>();
    } catch (Exception e) {
      LOG.error("Error occurred when trying to get list of leads by status {}", status, e);
      return new ArrayList<LeadEntity>();
    }
  }

  public LeadEntity getLeadByTask(Long taskId) {

    TypedQuery<LeadEntity> query = getEntityManager().createNamedQuery("LeadEntity.getLeadByTask", LeadEntity.class)
                                                     .setParameter("taskId", taskId);

    try {
      return query.getSingleResult();
    } catch (NoResultException e) {
      return null;
    } catch (Exception e) {
      LOG.error("Error occurred when trying to get lead by taskId {}", taskId, e);
      return null;
    }
  }

  /**
   * Builds the optional WHERE clause shared by the list and the count queries.
   * Every value coming from the request is registered in {@code parameters} and
   * bound by name: none is concatenated into the statement.
   */
  private String buildWhereClause(Map<String, Object> parameters,
                                  String search,
                                  String status,
                                  String owner,
                                  String captureMethod,
                                  String from,
                                  String to,
                                  String zone,
                                  int min,
                                  int max,
                                  Boolean notassigned) {
    if (StringUtils.isEmpty(search) && StringUtils.isEmpty(status) && StringUtils.isEmpty(owner)
        && StringUtils.isEmpty(captureMethod) && StringUtils.isEmpty(from) && StringUtils.isEmpty(to)
        && StringUtils.isEmpty(zone) && min <= 0 && max <= 0 && !Boolean.TRUE.equals(notassigned)) {
      return "";
    }
    StringBuilder where = new StringBuilder(WHERE_KEYWORD);
    if (StringUtils.isNotEmpty(search)) {
      parameters.put("search", "%" + search.toLowerCase() + "%");
      where.append(" (lower(lead.firstName) LIKE :search or lower(lead.lastName) LIKE :search")
           .append(" or lower(lead.mail) LIKE :search or lower(lead.country) LIKE :search")
           .append(" or lower(lead.company) LIKE :search)");
      where.append(" and ");
    }
    if (StringUtils.isNotEmpty(status)) {
      if (status.equals(ACTIVE_FILTER)) {
        where.append(" lead.status NOT IN (").append(getStatusList(LEAD_INACTIVE_STATUSES)).append(")");
      } else {
        parameters.put("status", status);
        where.append(" lead.status = :status");
      }
      where.append(" and ");
    }
    if (StringUtils.isNotEmpty(owner)) {
      parameters.put("owner", owner);
      where.append(" lead.assignee = :owner");
      where.append(" and ");
    }
    if (StringUtils.isNotEmpty(captureMethod)) {
      parameters.put("captureMethod", captureMethod);
      where.append(" lead.captureMethod = :captureMethod");
      where.append(" and ");
    }

    if (StringUtils.isNotEmpty(zone)) {
      parameters.put("zone", zone);
      where.append(" lead.geographiqueZone = :zone");
      where.append(" and ");
    }

    if (min > 0) {
      parameters.put("usersMin", String.valueOf(min));
      where.append(" lead.usersNumber >= :usersMin");
      where.append(" and ");
    }

    if (max > 0) {
      parameters.put("usersMax", String.valueOf(max));
      where.append(" lead.usersNumber <= :usersMax");
      where.append(" and ");
    }

    if (StringUtils.isNotEmpty(from)) {
      try {
        parameters.put("fromDate", taskFormatter.parse(from));
        where.append(" lead.createdDate >= :fromDate");
        where.append(" and ");
      } catch (Exception e) {
        LOG.error("Cannot parse from date, the from date filer will not applied to get th list of leads");
      }
    }
    if (StringUtils.isNotEmpty(to)) {
      try {
        Date toDate = taskFormatter.parse(to);
        Calendar cal = Calendar.getInstance();
        cal.setTime(toDate);
        cal.set(Calendar.MINUTE, 59);
        cal.set(Calendar.SECOND, 59);
        cal.set(Calendar.HOUR_OF_DAY, 23);
        cal.set(Calendar.MILLISECOND, 999);
        parameters.put("toDate", cal.getTime());
        where.append(" lead.createdDate <= :toDate");
        where.append(" and ");
      } catch (Exception e) {
        LOG.error("Cannot parse from date, the to date filer will not applied to get th list of leads");
      }
    }
    if (Boolean.TRUE.equals(notassigned)) {
      where.append(" lead.assignee is null");
    }
    String clause = where.toString();
    if (clause.endsWith(" and ")) {
      clause = clause.substring(0, clause.length() - 5);
    }
    // Every filter of the request may have been refused (a date that cannot be
    // parsed): no predicate is left, so no where keyword either.
    return WHERE_KEYWORD.equals(clause) ? "" : clause;
  }

  /**
   * Builds the ORDER BY clause. A sort attribute cannot be bound as a
   * parameter, so it is checked against the singular attributes of
   * {@link LeadEntity} and only the attribute name taken from the entity model
   * reaches the statement.
   *
   * @throws UnsupportedLeadSortException when the requested attribute is not a
   *           sortable attribute of {@link LeadEntity}
   */
  private String buildOrderByClause(String sortBy, boolean sortDesc) {
    if (StringUtils.isEmpty(sortBy)) {
      return " ORDER BY lead.id DESC";
    }
    String attribute = getEntityManager().getMetamodel()
                                         .entity(LeadEntity.class)
                                         .getSingularAttributes()
                                         .stream()
                                         .map(SingularAttribute::getName)
                                         .filter(sortBy::equals)
                                         .findFirst()
                                         .orElseThrow(UnsupportedLeadSortException::new);
    return " ORDER BY lead." + attribute + (sortDesc ? " DESC" : " ASC");
  }

  private String getStatusList(String[] statuses) {
    String statusList = "";
    for (String status : statuses) {
      statusList += "'" + status + "',";
    }
    if (statusList.endsWith(",")) {
      statusList = statusList.substring(0, statusList.length() - 1);
    }
    return statusList;
  }

}
