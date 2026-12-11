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
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.ws.rs.core.Response;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;

import org.exoplatform.leadcapture.dto.CompaignDTO;
import org.exoplatform.leadcapture.entity.CompaignEntity;
import org.exoplatform.leadcapture.rest.CompaignsManagementRest;
import org.exoplatform.leadcapture.services.CompaignManagementService;
import org.exoplatform.leadcapture.test.LogCapture;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.service.rest.Util;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;

/**
 * Unit test of the status and the body {@link CompaignsManagementRest} answers:
 * a failed request never carries an exception message, its cause is logged once
 * on the server, and the fixed phrases of the other answers are unchanged.
 */
public class CompaignsManagementRestTest {

  private static final String           INTERNAL_DETAIL = "could not execute statement [FK_COMPAIGN_TEMPLATE] in /srv/exo/data/lead";

  private static final long             ID              = 7L;

  private CompaignManagementService     service;

  private CompaignsManagementRest       rest;

  private MockedStatic<Util>            util;

  @Before
  public void setUp() {
    service = mock(CompaignManagementService.class, invocation -> {
      throw new IllegalStateException(INTERNAL_DETAIL);
    });
    Identity identity = mock(Identity.class);
    when(identity.getRemoteId()).thenReturn("root");
    util = mockStatic(Util.class);
    util.when(() -> Util.getAuthenticatedUserIdentity("portal")).thenReturn(identity);
    rest = new CompaignsManagementRest(service);
  }

  @After
  public void tearDown() {
    util.close();
  }

  /**
   * Every endpoint answers its status alone when its service fails, and logs the
   * cause once.
   */
  @Test
  public void failedEndpointsAnswerTheirStatusWithoutTheExceptionMessage() throws Exception {
    CompaignDTO compaign = compaign();
    Map<String, Call> endpoints = new LinkedHashMap<>();
    endpoints.put("getCompaigns", () -> rest.getCompaigns(null));
    endpoints.put("add", () -> rest.add(null, compaign));
    endpoints.put("delete", () -> rest.delete(null, ID));
    endpoints.put("update", () -> rest.update(null, compaign));

    for (Map.Entry<String, Call> endpoint : endpoints.entrySet()) {
      try (LogCapture capture = new LogCapture(CompaignsManagementRest.class)) {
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
   * A failure of the deletion itself, once the compaign is found, is answered
   * like a failure of its lookup.
   */
  @Test
  public void failedDeletionIsAnsweredWithoutTheExceptionMessage() throws Exception {
    service = mock(CompaignManagementService.class);
    when(service.getCompaignById(ID)).thenReturn(new CompaignEntity());
    doThrow(new IllegalStateException(INTERNAL_DETAIL)).when(service).deleteCompaign(any(CompaignEntity.class));
    rest = new CompaignsManagementRest(service);

    try (LogCapture capture = new LogCapture(CompaignsManagementRest.class)) {
      Response response = rest.delete(null, ID);

      assertEquals(Response.Status.INTERNAL_SERVER_ERROR.getStatusCode(), response.getStatus());
      assertNull(response.getEntity());
      List<ILoggingEvent> errors = errors(capture);
      assertEquals(1, errors.size());
      assertNotNull(errors.get(0).getThrowableProxy());
    }
  }

  @Test
  public void missingCompaignIsAnsweredWithNotFoundAndItsFixedPhrase() throws Exception {
    service = mock(CompaignManagementService.class);
    rest = new CompaignsManagementRest(service);

    try (LogCapture capture = new LogCapture(CompaignsManagementRest.class)) {
      Response response = rest.delete(null, ID);

      assertEquals(Response.Status.NOT_FOUND.getStatusCode(), response.getStatus());
      assertEquals("Compaign not found", response.getEntity());
      assertTrue("a missing compaign is not an incident", capture.events().isEmpty());
    }
    verify(service, never()).deleteCompaign(any(CompaignEntity.class));
  }

  @Test
  public void succeededRequestsKeepTheirFixedPhrase() throws Exception {
    service = mock(CompaignManagementService.class);
    when(service.getCompaignById(ID)).thenReturn(new CompaignEntity());
    rest = new CompaignsManagementRest(service);

    Response added = rest.add(null, compaign());
    Response updated = rest.update(null, compaign());
    Response deleted = rest.delete(null, ID);

    assertEquals(Response.Status.OK.getStatusCode(), added.getStatus());
    assertEquals("Compaign added", added.getEntity());
    assertEquals(Response.Status.OK.getStatusCode(), updated.getStatus());
    assertEquals("Compaign updated", updated.getEntity());
    assertEquals(Response.Status.OK.getStatusCode(), deleted.getStatus());
    assertEquals("Compaign deleted", deleted.getEntity());
  }

  private CompaignDTO compaign() {
    CompaignDTO compaign = new CompaignDTO();
    compaign.setId(ID);
    compaign.setName("Welcome");
    return compaign;
  }

  private List<ILoggingEvent> errors(LogCapture capture) {
    return capture.events().stream().filter(event -> event.getLevel() == Level.ERROR).toList();
  }

  @FunctionalInterface
  private interface Call {
    Response call() throws Exception;
  }

}
