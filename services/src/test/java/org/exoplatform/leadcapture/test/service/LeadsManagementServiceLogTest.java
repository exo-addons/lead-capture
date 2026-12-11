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

import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.Test;

import org.exoplatform.leadcapture.services.LeadsManagementService;
import org.exoplatform.leadcapture.test.LogCapture;
import org.exoplatform.task.exception.EntityNotFoundException;
import org.exoplatform.task.service.TaskService;

/**
 * Unit test of what {@link LeadsManagementService} logs when the task of a lead
 * is looked up and does not exist.
 */
public class LeadsManagementServiceLogTest {

  private static final long TASK_ID = 7L;

  /**
   * A missing task is the caller's to report: the exception reaches it as is and
   * nothing is logged at WARN or above.
   */
  @Test
  public void missingTaskIsNotLoggedAndItsExceptionPropagates() throws Exception {
    TaskService taskService = mock(TaskService.class);
    EntityNotFoundException missing = new EntityNotFoundException(TASK_ID, Object.class);
    when(taskService.getTask(TASK_ID)).thenThrow(missing);
    LeadsManagementService service = new LeadsManagementService(null, null, null, null, taskService, null, null, null, null, null, null);

    try (LogCapture logs = new LogCapture(LeadsManagementService.class)) {
      EntityNotFoundException thrown = assertThrows(EntityNotFoundException.class, () -> service.getTask(TASK_ID));

      assertSame(missing, thrown);
      assertTrue("a missing task is not an incident: " + logs.events(), logs.events().isEmpty());
    }
  }

}
