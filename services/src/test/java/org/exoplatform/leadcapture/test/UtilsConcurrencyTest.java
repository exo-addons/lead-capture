/*
 * Copyright (C) 2003-2026 eXo Platform SAS.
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
package org.exoplatform.leadcapture.test;

import static org.junit.Assert.assertEquals;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.IntFunction;

import org.junit.Test;

import org.exoplatform.leadcapture.Utils;
import org.exoplatform.leadcapture.dto.LeadCaptureSettings;

/**
 * The helpers of {@link Utils} are shared by every request: simultaneous calls
 * must not disturb each other. These helpers build the parser, its input and
 * its handler, and the date format, themselves: a test cannot pause one call in
 * the middle of another, so many threads are released together and each of
 * their results is checked.
 */
public class UtilsConcurrencyTest {

  private static final int THREADS    = 16;

  private static final int ITERATIONS = 500;

  @Test
  public void fromJsonStringReadsTheSettingsFromSimultaneousCalls() throws Exception {
    LeadCaptureSettings settings = new LeadCaptureSettings();
    settings.setUserExperienceSpace("ux-space");
    settings.setUserExperienceGroup("/platform/users");
    settings.setLeadTaskProject("Leads");
    settings.setSenderMail("leads@exoplatform.com");
    settings.setMailsBlackList("spam.com,junk.org");
    settings.setCaptureToken("s3cr3t-token");
    settings.setMailingEnabled(true);
    settings.setCaptureEnabled(true);
    String json = Utils.toJsonString(settings);

    runSimultaneously(thread -> () -> {
      assertEquals(settings, Utils.fromJsonString(json, LeadCaptureSettings.class));
      return null;
    });
  }

  @Test
  public void datesAreFormattedAndParsedFromSimultaneousCalls() throws Exception {
    runSimultaneously(thread -> {
      Date day = new GregorianCalendar(2000 + thread, thread % 12, thread + 1).getTime();
      String formattedDate = new SimpleDateFormat(Utils.DATE_FORMAT).format(day);
      String taskDate = new SimpleDateFormat(Utils.TASK_DATE_FORMAT).format(day);
      return () -> {
        assertEquals(formattedDate, Utils.formatDate(day));
        assertEquals(formattedDate, Utils.formatDate(day.getTime()));
        assertEquals(taskDate, Utils.formatTaskDate(day));
        assertEquals(day, Utils.parseTaskDate(taskDate));
        return null;
      };
    });
  }

  private void runSimultaneously(IntFunction<Callable<Void>> callPerThread) throws Exception {
    ExecutorService executor = Executors.newFixedThreadPool(THREADS);
    try {
      CountDownLatch start = new CountDownLatch(1);
      List<Future<Void>> results = new ArrayList<>();
      for (int thread = 0; thread < THREADS; thread++) {
        Callable<Void> call = callPerThread.apply(thread);
        results.add(executor.submit(() -> {
          start.await();
          for (int i = 0; i < ITERATIONS; i++) {
            call.call();
          }
          return null;
        }));
      }
      start.countDown();
      for (Future<Void> result : results) {
        result.get(30, TimeUnit.SECONDS);
      }
    } finally {
      executor.shutdownNow();
    }
  }

}
