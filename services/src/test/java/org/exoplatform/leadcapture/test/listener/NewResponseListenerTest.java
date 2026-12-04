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
package org.exoplatform.leadcapture.test.listener;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.Collections;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.MockitoJUnitRunner;

import org.exoplatform.commons.utils.CommonsUtils;
import org.exoplatform.leadcapture.dao.FieldDAO;
import org.exoplatform.leadcapture.dto.LeadCaptureSettings;
import org.exoplatform.leadcapture.dto.MailContentDTO;
import org.exoplatform.leadcapture.dto.MailTemplateDTO;
import org.exoplatform.leadcapture.entity.FieldEntity;
import org.exoplatform.leadcapture.entity.FormEntity;
import org.exoplatform.leadcapture.entity.LeadEntity;
import org.exoplatform.leadcapture.entity.MailTemplateEntity;
import org.exoplatform.leadcapture.entity.ResourceEntity;
import org.exoplatform.leadcapture.entity.ResponseEntity;
import org.exoplatform.leadcapture.listeners.NewResponseListener;
import org.exoplatform.leadcapture.services.LCMailService;
import org.exoplatform.leadcapture.services.LeadCaptureSettingsService;
import org.exoplatform.leadcapture.services.MailTemplatesManagementService;
import org.exoplatform.leadcapture.services.ResourcesManagementService;
import org.exoplatform.services.listener.Event;

/**
 * Unit test of {@link NewResponseListener#onEvent(Event)}: each mail template
 * of a form response gets the resource its own field asks for, never the one a
 * previous template resolved.
 */
@RunWith(MockitoJUnitRunner.class)
public class NewResponseListenerTest {

  private static final String            FORM             = "caseStudyFormFr";

  private static final String            CASE_STUDY_PAGE  = "https://www.exoplatform.com/fr/etude-de-cas-anact/";

  private static final String            WHITE_PAPER_PAGE = "https://www.exoplatform.com/fr/livre-blanc-inconnu/";

  private static final String            ANACT_URL        = "https://www.exoplatform.com/wp-content/uploads/anact.pdf";

  @Mock
  private LCMailService                  lcMailService;

  @Mock
  private MailTemplatesManagementService mailTemplatesManagementService;

  @Mock
  private ResourcesManagementService     resourcesManagementService;

  @Mock
  private LeadCaptureSettingsService     leadCaptureSettingsService;

  @Mock
  private FieldDAO                       fieldDAO;

  private MockedStatic<CommonsUtils>     commonsUtils;

  @Before
  public void setUp() {
    LeadCaptureSettings settings = new LeadCaptureSettings();
    settings.setResourcesIdentifier("etude-de-cas,livre-blanc");
    when(leadCaptureSettingsService.getSettings()).thenReturn(settings);
    commonsUtils = mockStatic(CommonsUtils.class);
    commonsUtils.when(() -> CommonsUtils.getService(LeadCaptureSettingsService.class)).thenReturn(leadCaptureSettingsService);
  }

  @After
  public void tearDown() {
    commonsUtils.close();
  }

  @Test
  public void templateWhoseResourceIsNotFoundDoesNotGetThePreviousTemplateResource() throws Exception {
    LeadEntity lead = new LeadEntity();
    lead.setId(1L);
    lead.setMail("lead@example.com");
    ResponseEntity response = new ResponseEntity(new FormEntity(FORM, "caseStudy,whitePaper"), lead);
    response.setId(10L);
    when(fieldDAO.getFieldsByResponse(10L)).thenReturn(Arrays.asList(new FieldEntity("caseStudy", CASE_STUDY_PAGE, response),
                                                                     new FieldEntity("whitePaper", WHITE_PAPER_PAGE, response)));
    MailTemplateEntity caseStudyTemplate = template("Case study", "etude-de-cas");
    MailTemplateEntity whitePaperTemplate = template("White paper", "livre-blanc");
    when(mailTemplatesManagementService.getTemplatesbyEvent("newResponse")).thenReturn(Arrays.asList(caseStudyTemplate,
                                                                                                      whitePaperTemplate));
    when(mailTemplatesManagementService.toMailTemplateDTO(caseStudyTemplate)).thenReturn(templateDTO("Case study"));
    when(mailTemplatesManagementService.toMailTemplateDTO(whitePaperTemplate)).thenReturn(templateDTO("White paper"));
    when(resourcesManagementService.getResourceUrlByPath(CASE_STUDY_PAGE)).thenReturn(new ResourceEntity("Anact",
                                                                                                          "Case study",
                                                                                                          "http://www.exoplatform.com/fr/etude-de-cas-anact/",
                                                                                                          ANACT_URL));

    new NewResponseListener(lcMailService,
                            mailTemplatesManagementService,
                            resourcesManagementService,
                            leadCaptureSettingsService,
                            fieldDAO).onEvent(new Event<>("newResponse", lead, response));

    verify(lcMailService).sendMail(eq("Case study"), anyString(), anyString(), eq(lead), eq(ANACT_URL), eq("Anact"));
    verify(lcMailService).sendMail(eq("White paper"), anyString(), anyString(), eq(lead), isNull(), isNull());
  }

  private static MailTemplateEntity template(String name, String field) {
    MailTemplateEntity template = new MailTemplateEntity(name, name);
    template.setEvent("newResponse");
    template.setForm(FORM);
    template.setField(field);
    return template;
  }

  private static MailTemplateDTO templateDTO(String name) {
    MailContentDTO content = new MailContentDTO();
    content.setLanguage("en");
    content.setSubject("Your " + name);
    content.setContent("<p>Download <a href=\"$RESOURCE\">$RESOURCE_NAME</a></p>");
    MailTemplateDTO templateDTO = new MailTemplateDTO();
    templateDTO.setName(name);
    templateDTO.setContents(Collections.singletonList(content));
    return templateDTO;
  }
}
