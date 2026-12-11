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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.ws.rs.core.Response;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;

import org.exoplatform.leadcapture.dto.MailTemplateDTO;
import org.exoplatform.leadcapture.entity.MailTemplateEntity;
import org.exoplatform.leadcapture.rest.MailTemplatesManagementRest;
import org.exoplatform.leadcapture.services.MailTemplatesManagementService;
import org.exoplatform.leadcapture.test.LogCapture;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.service.rest.Util;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;

/**
 * Unit test of the status and the body {@link MailTemplatesManagementRest} answers: a failed request
 * never carries an exception message, its cause is logged once on the server,
 * and the fixed phrases of the other answers are unchanged.
 */
public class MailTemplatesManagementRestTest {

  private static final String INTERNAL_DETAIL = "could not execute statement [FK_MAIL_CONTENT_TEMPLATE] in /srv/exo/data/lead";

  private static final long   ID              = 7L;

  private MailTemplatesManagementService service;

  private MailTemplatesManagementRest rest;

  private MockedStatic<Util>  util;

  @Before
  public void setUp() {
    service = mock(MailTemplatesManagementService.class, invocation -> {
      throw new IllegalStateException(INTERNAL_DETAIL);
    });
    Identity identity = mock(Identity.class);
    when(identity.getRemoteId()).thenReturn("root");
    util = mockStatic(Util.class);
    util.when(() -> Util.getAuthenticatedUserIdentity("portal")).thenReturn(identity);
    rest = new MailTemplatesManagementRest(service);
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
    MailTemplateDTO item = item();
    Map<String, Call> endpoints = new LinkedHashMap<>();
    endpoints.put("getTemplates", () -> rest.getTemplates(null));
    endpoints.put("add", () -> rest.add(null, item));
    endpoints.put("delete", () -> rest.delete(null, ID));
    endpoints.put("update", () -> rest.update(null, item));
    endpoints.put("importTemplates", () -> rest.importTemplates(null, List.of(item)));

    for (Map.Entry<String, Call> endpoint : endpoints.entrySet()) {
      try (LogCapture capture = new LogCapture(MailTemplatesManagementRest.class)) {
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
   * A failure of the deletion itself, once the item is found, is answered like a
   * failure of its lookup.
   */
  @Test
  public void failedDeletionIsAnsweredWithoutTheExceptionMessage() throws Exception {
    service = mock(MailTemplatesManagementService.class);
    when(service.getTemplatebyId(ID)).thenReturn(new MailTemplateEntity());
    doThrow(new IllegalStateException(INTERNAL_DETAIL)).when(service).deleteTemplate(any(MailTemplateEntity.class));
    rest = new MailTemplatesManagementRest(service);

    try (LogCapture capture = new LogCapture(MailTemplatesManagementRest.class)) {
      Response response = rest.delete(null, ID);

      assertEquals(Response.Status.INTERNAL_SERVER_ERROR.getStatusCode(), response.getStatus());
      assertNull(response.getEntity());
      List<ILoggingEvent> errors = errors(capture);
      assertEquals(1, errors.size());
      assertNotNull(errors.get(0).getThrowableProxy());
    }
  }

  @Test
  public void missingItemIsAnsweredWithNotFoundAndItsFixedPhrase() throws Exception {
    service = mock(MailTemplatesManagementService.class);
    rest = new MailTemplatesManagementRest(service);

    try (LogCapture capture = new LogCapture(MailTemplatesManagementRest.class)) {
      Response response = rest.delete(null, ID);

      assertEquals(Response.Status.NOT_FOUND.getStatusCode(), response.getStatus());
      assertEquals("Lead Not found", response.getEntity());
      assertTrue("a missing item is not an incident", capture.events().isEmpty());
    }
    verify(service, never()).deleteTemplate(any(MailTemplateEntity.class));
  }

  @Test
  public void succeededRequestsKeepTheirFixedPhrase() throws Exception {
    service = mock(MailTemplatesManagementService.class);
    when(service.getTemplatebyId(ID)).thenReturn(new MailTemplateEntity());
    rest = new MailTemplatesManagementRest(service);

    Response added = rest.add(null, item());
    Response updated = rest.update(null, item());
    Response deleted = rest.delete(null, ID);
    Response imported = rest.importTemplates(null, List.of(item()));

    assertEquals(Response.Status.OK.getStatusCode(), added.getStatus());
    assertEquals("Mail template created", added.getEntity());
    assertEquals(Response.Status.OK.getStatusCode(), updated.getStatus());
    assertEquals("Mail template updated", updated.getEntity());
    assertEquals(Response.Status.OK.getStatusCode(), deleted.getStatus());
    assertEquals("Mail template deleted", deleted.getEntity());
    assertEquals(Response.Status.OK.getStatusCode(), imported.getStatus());
    assertEquals("Mail templates iported", imported.getEntity());
  }

  private MailTemplateDTO item() {
    MailTemplateDTO item = new MailTemplateDTO();
    item.setId(ID);
    item.setName("Welcome");
    item.setContents(new ArrayList<>());
    return item;
  }

  private List<ILoggingEvent> errors(LogCapture capture) {
    return capture.events().stream().filter(event -> event.getLevel() == Level.ERROR).toList();
  }

  @FunctionalInterface
  private interface Call {
    Response call() throws Exception;
  }

}
