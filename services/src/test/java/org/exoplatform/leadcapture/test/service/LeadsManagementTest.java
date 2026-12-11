package org.exoplatform.leadcapture.test.service;

import static org.junit.Assert.*;

import java.util.List;

import org.json.JSONException;
import org.junit.Test;

import org.exoplatform.leadcapture.dao.LeadDAO;
import org.exoplatform.leadcapture.dto.*;
import org.exoplatform.leadcapture.entity.FieldEntity;
import org.exoplatform.leadcapture.entity.FormEntity;
import org.exoplatform.leadcapture.entity.LeadEntity;
import org.exoplatform.leadcapture.entity.ResponseEntity;
import org.exoplatform.leadcapture.services.LeadsManagementService;
import org.exoplatform.leadcapture.test.BaseLeadManagementTest;

public class LeadsManagementTest extends BaseLeadManagementTest {

  /**
   * Check that service is instantiated and functional
   */
  @Test
  public void testServiceInstantiated() {
    LeadsManagementService leadsManagementService = getService(LeadsManagementService.class);
    assertNotNull(leadsManagementService);
  }

  @Test
  public void addLeadInfo() {
    LeadsManagementService leadsManagementService = getService(LeadsManagementService.class);
    FormInfo formInfo = new FormInfo();
    formInfo.setLead(newLeadDto());
    formInfo.setResponse(newResponseDTO());
    List<LeadDTO> leads = leadsManagementService.getLeads();
    assertNotNull(leads);
    assertEquals(0, leads.size());
    try {
      leadsManagementService.addLeadInfo(formInfo, false);
    } catch (Exception e) {
      fail();
    }
    leads = leadsManagementService.getLeads();

    assertNotNull(leads);
    assertEquals(1, leads.size());
    assertEquals(1, leadsManagementService.getResponses(leads.get(0).getId()).length());
  }

  @Test
  public void deleteLead() {
    LeadsManagementService leadsManagementService = getService(LeadsManagementService.class);
    LeadEntity leadEntity = newLead();
    assertNotNull(leadsManagementService.getLeadbyId(leadEntity.getId()));
    try {
      leadsManagementService.deleteLead(leadEntity);
    } catch (Exception e) {
      fail();
    }
    assertEquals(null, leadsManagementService.getLeadbyId(leadEntity.getId()));
  }

  @Test
  public void updateLead() {
    LeadsManagementService leadsManagementService = getService(LeadsManagementService.class);
    LeadEntity leadEntity = newLead();
    assertEquals(language, leadEntity.getLanguage());
    leadEntity.setLanguage("fr");
    try {
      leadsManagementService.updateLead(leadsManagementService.toLeadDto(leadEntity));
    } catch (Exception e) {
      fail();
    }
    leadEntity = leadsManagementService.getLeadbyId(leadEntity.getId());
    assertEquals("fr", leadEntity.getLanguage());
  }

  @Test
  public void updateForm() {
    LeadsManagementService leadsManagementService = getService(LeadsManagementService.class);
    FormEntity formEntity = newForm();
    assertEquals(formName, formEntity.getName());
    formEntity.setName("new name");
    formEntity = leadsManagementService.updateForm(formEntity);
    assertEquals("new name", formEntity.getName());
  }

  @Test
  public void assigneLead() {
    LeadsManagementService leadsManagementService = getService(LeadsManagementService.class);
    LeadEntity leadEntity = newLead();
    assertEquals(assignee, leadEntity.getAssignee());
    try {
      leadsManagementService.assigneLead(leadEntity.getId(), "testUser");
    } catch (Exception e) {
      fail();
    }
    leadEntity = leadsManagementService.getLeadbyId(leadEntity.getId());
    assertEquals("testUser", leadEntity.getAssignee());
  }

  @Test
  public void updateStatus() {
    LeadsManagementService leadsManagementService = getService(LeadsManagementService.class);
    LeadEntity leadEntity = newLead();
    assertEquals(status, leadEntity.getStatus());
    try {
      leadsManagementService.updateStatus(leadEntity.getId(), "Raw", "test");
    } catch (Exception e) {
      fail();
    }
    leadEntity = leadsManagementService.getLeadbyId(leadEntity.getId());
    assertEquals("Raw", leadEntity.getStatus());
  }

  @Test
  public void getLeads() {
    LeadsManagementService leadsManagementService = getService(LeadsManagementService.class);
    assertEquals(0, leadsManagementService.getLeads().size());
    newLead();
    assertEquals(1, leadsManagementService.getLeads().size());
  }

  /**
   * A request without the {@code notassigned} and {@code sortdesc} parameters
   * lists every lead, in ascending order: both mean false.
   */
  @Test
  public void getLeadsWithoutNotAssignedAndSortDirectionMeansFalse() {
    LeadsManagementService leadsManagementService = getService(LeadsManagementService.class);
    mail = "a@a.test";
    company = "Acme";
    newLead();
    mail = "b@b.test";
    company = "Globex";
    LeadEntity unassigned = newLead();
    unassigned.setAssignee(null);
    getService(LeadDAO.class).update(unassigned);

    LeadsAccessList leads = leadsManagementService.getLeads(null, null, null, null, null, null, null, 0, 0, null, "company", null, 1, 10, null);

    assertEquals(2, leads.getLeads().size());
    assertEquals(Long.valueOf(2), leads.getSize());
    assertEquals("a@a.test", leads.getLeads().get(0).getMail());
  }

  /**
   * The Country column of the list sorts on the {@code country} attribute: the
   * leads answered carry their country, in country order.
   */
  @Test
  public void getLeadsSortedByCountryAnswersInCountryOrder() {
    LeadsManagementService leadsManagementService = getService(LeadsManagementService.class);
    mail = "a@a.test";
    inferredCountry = "Spain";
    newLead();
    mail = "b@b.test";
    inferredCountry = "France";
    newLead();
    mail = "c@c.test";
    inferredCountry = "Italy";
    newLead();

    LeadsAccessList ascending = leadsManagementService.getLeads(null, null, null, null, null, null, null, 0, 0, false, "country", false, 1, 10, null);
    LeadsAccessList descending = leadsManagementService.getLeads(null, null, null, null, null, null, null, 0, 0, false, "country", true, 1, 10, null);

    assertEquals(List.of("France", "Italy", "Spain"), countries(ascending));
    assertEquals(List.of("Spain", "Italy", "France"), countries(descending));
  }

  @Test
  public void getResponses() {
    LeadsManagementService leadsManagementService = getService(LeadsManagementService.class);
    LeadEntity leadEntity = newLead();
    assertEquals(0, leadsManagementService.getResponses(leadEntity.getId()).length());
    newResponse(newForm(), leadEntity);
    assertEquals(1, leadsManagementService.getResponses(leadEntity.getId()).length());
  }

  @Test
  public void addResponse() {
    LeadsManagementService leadsManagementService = getService(LeadsManagementService.class);
    LeadEntity leadEntity = newLead();
    assertEquals(0, leadsManagementService.getResponses(leadEntity.getId()).length());
    try {
      leadsManagementService.addResponse(newResponseDTO(), leadEntity);
    } catch (Exception e) {
      fail();
    }
    assertEquals(1, leadsManagementService.getResponses(leadEntity.getId()).length());
  }

  @Test
  public void getLeadbyId() {
    LeadsManagementService leadsManagementService = getService(LeadsManagementService.class);
    LeadEntity leadEntity = newLead();
    assertNotNull(leadsManagementService.getLeadbyId(leadEntity.getId()));
  }

  @Test
  public void getLeadByMail() {
    LeadsManagementService leadsManagementService = getService(LeadsManagementService.class);
    LeadEntity leadEntity = newLead();
    assertNotNull(leadsManagementService.getLeadByMail(mail));
  }

  @Test
  public void mergeLead() {
    LeadsManagementService leadsManagementService = getService(LeadsManagementService.class);
    assertNotNull(leadsManagementService.mergeLead(newLead(), newLeadDto()));
  }

  @Test
  public void toFormJson() {
    LeadsManagementService leadsManagementService = getService(LeadsManagementService.class);
    try {
      assertNotNull(leadsManagementService.toFormJson(newForm()));
    } catch (JSONException e) {
      fail();
    }
  }

  @Test
  public void toLeadDto() {
    LeadsManagementService leadsManagementService = getService(LeadsManagementService.class);
    LeadEntity leadEntity = newLead();
    LeadDTO leadDTO = leadsManagementService.toLeadDto(leadEntity);
    compareLeadResult(leadEntity, leadDTO);
  }

  @Test
  public void toLeadEntity() {
    LeadsManagementService leadsManagementService = getService(LeadsManagementService.class);
    LeadDTO leadDTO = newLeadDto();
    LeadEntity leadEntity = leadsManagementService.toLeadEntity(leadDTO);
    compareLeadResult(leadEntity, leadDTO);
  }

  @Test
  public void toFieldDto() {
    LeadsManagementService leadsManagementService = getService(LeadsManagementService.class);
    ResponseEntity responseEntity = newResponse(newForm(), newLead());
    FieldEntity fieldEntity = newField(responseEntity);
    FieldDTO fieldDTO = leadsManagementService.toFieldDto(fieldEntity);
    compareFieldResult(fieldEntity, fieldDTO);
  }

  @Test
  public void toFieldEntity() {
    LeadsManagementService leadsManagementService = getService(LeadsManagementService.class);
    FieldDTO fieldDTO = newFieldDTO();
    FieldEntity fieldEntity = leadsManagementService.toFieldEntity(fieldDTO);
    compareFieldResult(fieldEntity, fieldDTO);
  }

  @Test
  public void toFormDto() {
    LeadsManagementService leadsManagementService = getService(LeadsManagementService.class);
    FormEntity formEntity = newForm();
    FormDTO formDTO = leadsManagementService.toFormDto(formEntity);
    compareFormResult(formEntity, formDTO);
  }

  @Test
  public void toFormEntity() {
    LeadsManagementService leadsManagementService = getService(LeadsManagementService.class);
    FormDTO formDTO = newFormDto();
    FormEntity formEntity = leadsManagementService.toFormEntity(formDTO);
    compareFormResult(formEntity, formDTO);
  }

  @Test
  public void toResponseDto() {
    LeadsManagementService leadsManagementService = getService(LeadsManagementService.class);
    ResponseEntity responseEntity = newResponse(newForm(), newLead());
    ResponseDTO responseDTO = leadsManagementService.toResponseDto(responseEntity);
    compareResponseResult(responseEntity, responseDTO);

  }

  @Test
  public void toResponseEntity() {
    LeadsManagementService leadsManagementService = getService(LeadsManagementService.class);
    ResponseDTO responseDTO = newResponseDTO();
    ResponseEntity responseEntity = leadsManagementService.toResponseEntity(responseDTO);
    compareResponseResult(responseEntity, responseDTO);
  }

  private List<String> countries(LeadsAccessList leads) {
    return leads.getLeads().stream().map(LeadDTO::getInferredCountry).toList();
  }

}
