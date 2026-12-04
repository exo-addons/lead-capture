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
package org.exoplatform.leadcapture.test.service;

import static org.exoplatform.leadcapture.Utils.ALLOWED_MAIL_DOMAIN;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import org.exoplatform.leadcapture.dto.LeadCaptureSettings;
import org.exoplatform.leadcapture.entity.LeadEntity;
import org.exoplatform.leadcapture.services.LCMailService;
import org.exoplatform.leadcapture.services.LeadCaptureSettingsService;
import org.exoplatform.services.mail.MailService;
import org.exoplatform.services.mail.Message;

/**
 * Unit test of {@link LCMailService#sendMail}: a mail template that uses the
 * resource placeholder is never sent with the placeholder left in it.
 */
@RunWith(MockitoJUnitRunner.class)
public class LCMailServiceTest {

  private static final String        TEMPLATE         = "Case study";

  private static final String        RESOURCE_URL     = "https://www.exoplatform.com/wp-content/uploads/anact.pdf";

  private static final String        RESOURCE_CONTENT = "<p>Download <a href=\"$RESOURCE\">$RESOURCE_NAME</a></p>";

  @Mock
  private MailService                mailService;

  @Mock
  private LeadCaptureSettingsService leadCaptureSettingsService;

  private LCMailService              lcMailService;

  private LeadEntity                 lead;

  @Before
  public void setUp() {
    System.clearProperty(ALLOWED_MAIL_DOMAIN);
    LeadCaptureSettings settings = new LeadCaptureSettings();
    settings.setMailingEnabled(true);
    settings.setSenderMail("leads@example.com");
    when(leadCaptureSettingsService.getSettings()).thenReturn(settings);
    lcMailService = new LCMailService(mailService, leadCaptureSettingsService);
    lead = new LeadEntity();
    lead.setId(1L);
    lead.setMail("lead@example.com");
    lead.setFirstName("Jane");
  }

  @Test
  public void resourceTemplateIsNotSentWithoutResource() throws Exception {
    assertFalse(lcMailService.sendMail(TEMPLATE, RESOURCE_CONTENT, "Your case study", lead, null, null));
    assertFalse(lcMailService.sendMail(TEMPLATE, RESOURCE_CONTENT, "Your case study", lead, " ", "Anact"));

    verify(mailService, never()).sendMessage(any(Message.class));
  }

  @Test
  public void resourcePlaceholderInSubjectAloneAlsoBlocksTheMail() throws Exception {
    assertFalse(lcMailService.sendMail(TEMPLATE, "<p>Hello $FIRST_NAME</p>", "Your $RESOURCE_NAME", lead, null, null));

    verify(mailService, never()).sendMessage(any(Message.class));
  }

  @Test
  public void resourceTemplateIsSentWithTheResolvedResource() throws Exception {
    assertTrue(lcMailService.sendMail(TEMPLATE, RESOURCE_CONTENT, "Your $RESOURCE_NAME", lead, RESOURCE_URL, "Anact"));

    ArgumentCaptor<Message> sent = ArgumentCaptor.forClass(Message.class);
    verify(mailService).sendMessage(sent.capture());
    assertTrue(sent.getValue().getBody(), sent.getValue().getBody().contains(RESOURCE_URL));
    assertFalse(sent.getValue().getBody(), sent.getValue().getBody().contains("$RESOURCE"));
    assertFalse(sent.getValue().getSubject(), sent.getValue().getSubject().contains("$RESOURCE"));
  }

  @Test
  public void templateWithoutResourcePlaceholderIsSentWithoutResource() throws Exception {
    assertTrue(lcMailService.sendMail(TEMPLATE, "<p>Hello $FIRST_NAME</p>", "Welcome", lead, null, null));

    verify(mailService).sendMessage(any(Message.class));
  }

  @Test
  public void nothingIsSentWhenMailingIsDisabled() throws Exception {
    leadCaptureSettingsService.getSettings().setMailingEnabled(false);

    assertFalse(lcMailService.sendMail(TEMPLATE, "<p>Hello $FIRST_NAME</p>", "Welcome", lead, null, null));
    verify(mailService, never()).sendMessage(any(Message.class));
  }
}
