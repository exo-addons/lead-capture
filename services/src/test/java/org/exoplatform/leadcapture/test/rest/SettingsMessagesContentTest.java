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
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.List;
import java.util.concurrent.Callable;

import javax.ws.rs.core.Response;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;

import org.exoplatform.commons.api.settings.SettingService;
import org.exoplatform.commons.api.settings.SettingValue;
import org.exoplatform.leadcapture.Utils;
import org.exoplatform.leadcapture.dto.FormInfo;
import org.exoplatform.leadcapture.dto.LeadCaptureSettings;
import org.exoplatform.leadcapture.rest.LeadCaptureSettingsRest;
import org.exoplatform.leadcapture.rest.LeadsManagementRest;
import org.exoplatform.leadcapture.services.LeadCaptureSettingsService;
import org.exoplatform.leadcapture.services.LeadsManagementService;
import org.exoplatform.leadcapture.test.LogCapture;
import org.exoplatform.portal.config.UserACL;
import org.exoplatform.services.security.ConversationState;
import org.exoplatform.social.core.identity.model.Identity;
import org.exoplatform.social.service.rest.Util;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.ThrowableProxyUtil;

/**
 * The error messages and log lines about the lead capture settings, and about a
 * refused capture token, name the failure only.
 */
public class SettingsMessagesContentTest {

  private static final String   MODULE_LOG  = "org.exoplatform.leadcapture";

  private static final String   TOKEN       = "QZXW-capture-token";

  private static final String   MISPLACED   = "#";

  private static final String   MAIL_LIST   = "blocked-mail.example";

  private static final String   SENDER_MAIL = "sender@settings.example";

  private MockedStatic<Util>    util;

  @Before
  public void setUp() {
    Identity identity = mock(Identity.class);
    when(identity.getRemoteId()).thenReturn("root");
    util = mockStatic(Util.class);
    util.when(() -> Util.getAuthenticatedUserIdentity("portal")).thenReturn(identity);
    ConversationState.setCurrent(new ConversationState(new org.exoplatform.services.security.Identity("root")));
  }

  @After
  public void tearDown() {
    ConversationState.setCurrent(null);
    util.close();
  }

  @Test
  public void truncatedStoredSettingsAreLoggedWithoutTheirContent() throws Exception {
    String json = Utils.toJsonString(settings());

    assertEndpointsLogTheFailureOnly(json.substring(0, json.length() - 1));
  }

  @Test
  public void storedSettingsWithAMalformedEscapeAreLoggedWithoutTheirContent() throws Exception {
    String json = Utils.toJsonString(settings()).replace(TOKEN, "\\u" + TOKEN);

    assertEndpointsLogTheFailureOnly(json);
  }

  @Test
  public void storedSettingsWithAMissingValueAreLoggedAsMalformed() throws Exception {
    assertEndpointsLogTheFailureOnly("{\"captureToken\":}");
  }

  /**
   * The parser's message ends with the character found where the parse stopped
   */
  @Test
  public void storedSettingsWithAMisplacedCharacterAreLoggedWithoutIt() throws Exception {
    assertEndpointsLogTheFailureOnly("{\"captureToken\"" + MISPLACED + "\"value\"}");
  }

  @Test
  public void anObjectThatCannotBeWrittenIsNamedByItsClass() {
    UnwritableSettings unwritable = new UnwritableSettings();
    fill(unwritable);

    IllegalStateException failure = assertThrows(IllegalStateException.class, () -> Utils.toJsonString(unwritable));

    StringWriter printed = new StringWriter();
    failure.printStackTrace(new PrintWriter(printed));
    assertTrue(failure.getMessage(), failure.getMessage().contains(UnwritableSettings.class.getName()));
    assertHoldsNoSettingsValue(printed.toString());
  }

  @Test
  public void aWrongCaptureTokenIsRefusedAndNotLogged() throws Exception {
    LeadCaptureSettingsService settingsService = mock(LeadCaptureSettingsService.class);
    when(settingsService.getSettings()).thenReturn(settings());
    LeadsManagementRest rest = new LeadsManagementRest(mock(LeadsManagementService.class), settingsService);

    try (LogCapture logs = new LogCapture(MODULE_LOG, Level.ALL)) {
      Response response = rest.add(null, "received-value", new FormInfo());

      assertEquals(Response.Status.FORBIDDEN.getStatusCode(), response.getStatus());
      assertEquals("Access forbidden to the add lead rest service, wrong token", response.getEntity());
      String logged = printed(logs.events());
      assertTrue(logged, logged.contains("wrong token"));
      assertFalse(logged, logged.contains("received-value"));
      assertFalse(logged, logged.contains(TOKEN));
    }
  }

  @Test
  public void aCaptureWithoutAConfiguredTokenIsRefusedAsSuch() throws Exception {
    LeadCaptureSettingsService settingsService = mock(LeadCaptureSettingsService.class);
    when(settingsService.getSettings()).thenReturn(new LeadCaptureSettings());
    LeadsManagementRest rest = new LeadsManagementRest(mock(LeadsManagementService.class), settingsService);

    try (LogCapture logs = new LogCapture(MODULE_LOG, Level.ALL)) {
      Response response = rest.add(null, "received-value", new FormInfo());

      assertEquals(Response.Status.FORBIDDEN.getStatusCode(), response.getStatus());
      assertEquals("Access forbidden to the add lead rest service, wrong token", response.getEntity());
      String logged = printed(logs.events());
      assertTrue(logged, logged.contains("no capture token is configured"));
      assertFalse(logged, logged.contains("received-value"));
    }
  }

  @Test
  public void theSettingsDescriptionLeavesTheCaptureTokenOut() {
    String description = settings().toString();

    assertTrue(description, description.contains(SENDER_MAIL));
    assertFalse(description, description.contains(TOKEN));
  }

  private void assertEndpointsLogTheFailureOnly(String storedText) throws Exception {
    SettingService settingService = mock(SettingService.class);
    SettingValue<?> stored = SettingValue.create(storedText);
    when(settingService.get(any(), any(), any())).thenAnswer(invocation -> stored);
    UserACL userACL = mock(UserACL.class);
    when(userACL.isAdministrator(any(org.exoplatform.services.security.Identity.class))).thenReturn(true);
    LeadCaptureSettingsService settingsService = new LeadCaptureSettingsService(settingService, null, userACL);
    LeadCaptureSettingsRest settingsRest = new LeadCaptureSettingsRest(settingsService);
    LeadsManagementRest leadsRest = new LeadsManagementRest(mock(LeadsManagementService.class), settingsService);

    assertLogsTheFailureOnly(() -> settingsRest.getSettings(null));
    assertLogsTheFailureOnly(() -> settingsRest.save(null, new LeadCaptureSettings()));
    assertLogsTheFailureOnly(() -> settingsRest.getContext(null));
    assertLogsTheFailureOnly(() -> leadsRest.allowCORS(null));
    assertLogsTheFailureOnly(() -> leadsRest.add(null, TOKEN, new FormInfo()));
    assertLogsTheFailureOnly(() -> leadsRest.importLeads(null, List.of()));
  }

  private void assertLogsTheFailureOnly(Callable<Response> endpoint) throws Exception {
    try (LogCapture logs = new LogCapture(MODULE_LOG, Level.ALL)) {
      Response response = endpoint.call();

      assertEquals(Response.Status.INTERNAL_SERVER_ERROR.getStatusCode(), response.getStatus());
      assertNull(response.getEntity());
      String logged = printed(logs.events());
      assertTrue(logged, logged.contains("Error reading an object of class " + LeadCaptureSettings.class.getName()));
      assertHoldsNoSettingsValue(logged);
    }
  }

  private static void assertHoldsNoSettingsValue(String text) {
    // The first characters of the token are enough to tell that it is quoted
    assertFalse(text, text.contains(TOKEN.substring(0, 4)));
    assertFalse(text, text.contains(MAIL_LIST));
    assertFalse(text, text.contains(MISPLACED));
    assertFalse(text, text.contains(SENDER_MAIL));
  }

  private static String printed(List<ILoggingEvent> events) {
    StringBuilder text = new StringBuilder();
    for (ILoggingEvent event : events) {
      text.append(event.getFormattedMessage()).append('\n');
      if (event.getThrowableProxy() != null) {
        text.append(ThrowableProxyUtil.asString(event.getThrowableProxy()));
      }
    }
    return text.toString();
  }

  private static LeadCaptureSettings settings() {
    LeadCaptureSettings settings = new LeadCaptureSettings();
    fill(settings);
    return settings;
  }

  private static void fill(LeadCaptureSettings settings) {
    settings.setCaptureEnabled(true);
    settings.setCaptureToken(TOKEN);
    settings.setMailsBlackList(MAIL_LIST);
    settings.setSenderMail(SENDER_MAIL);
  }

  public static class UnwritableSettings extends LeadCaptureSettings {

    private static final long serialVersionUID = 1L;

    public String getUnwritable() {
      throw new IllegalStateException("unreadable property");
    }
  }

}
