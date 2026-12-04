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

import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Arrays;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import org.exoplatform.leadcapture.dao.ResourceDAO;
import org.exoplatform.leadcapture.entity.ResourceEntity;
import org.exoplatform.leadcapture.services.ResourcesManagementService;

/**
 * Unit test of {@link ResourcesManagementService#getResourceUrlByPath(String)}:
 * resource paths are stored as typed by an administrator (often
 * {@code http://www...}) while forms send the page URL the visitor is on
 * (often {@code https://...}, with tracking parameters). Each normalisation
 * test differs from its resource's path in that one respect only.
 */
@RunWith(MockitoJUnitRunner.class)
public class ResourcesManagementServiceTest {

  private static final ResourceEntity ANACT      = resource("Anact", "http://www.exoplatform.com/fr/etude-de-cas-anact/");

  private static final ResourceEntity ANACT_2024 = resource("Anact 2024",
                                                            "http://www.exoplatform.com/fr/etude-de-cas-anact-2024/");

  private static final ResourceEntity SNVEL      = resource("SNVEL", "http://www.exoplatform.com/fr/etude-de-cas-snvel/");

  @Mock
  private ResourceDAO                 resourceDAO;

  private ResourcesManagementService  service;

  @Before
  public void setUp() {
    service = new ResourcesManagementService(resourceDAO);
  }

  @Test
  public void exactValueStillMatches() {
    when(resourceDAO.findAll()).thenReturn(Arrays.asList(ANACT, SNVEL));

    assertSame(ANACT, service.getResourceUrlByPath("http://www.exoplatform.com/fr/etude-de-cas-anact/"));
  }

  @Test
  public void httpsPageMatchesResourceStoredWithHttp() {
    when(resourceDAO.findAll()).thenReturn(Arrays.asList(ANACT, SNVEL));

    assertSame(SNVEL, service.getResourceUrlByPath("https://www.exoplatform.com/fr/etude-de-cas-snvel/"));
  }

  @Test
  public void matchIgnoresCase() {
    when(resourceDAO.findAll()).thenReturn(Arrays.asList(ANACT));

    assertSame(ANACT, service.getResourceUrlByPath("http://www.exoplatform.com/FR/Etude-De-Cas-Anact/"));
  }

  @Test
  public void matchIgnoresWww() {
    when(resourceDAO.findAll()).thenReturn(Arrays.asList(ANACT));

    assertSame(ANACT, service.getResourceUrlByPath("http://exoplatform.com/fr/etude-de-cas-anact/"));
  }

  @Test
  public void matchIgnoresQueryString() {
    when(resourceDAO.findAll()).thenReturn(Arrays.asList(ANACT));

    assertSame(ANACT, service.getResourceUrlByPath("http://www.exoplatform.com/fr/etude-de-cas-anact/?utm_source=newsletter"));
  }

  @Test
  public void matchIgnoresFragment() {
    when(resourceDAO.findAll()).thenReturn(Arrays.asList(ANACT));

    assertSame(ANACT, service.getResourceUrlByPath("http://www.exoplatform.com/fr/etude-de-cas-anact/#download"));
  }

  @Test
  public void matchIgnoresTrailingSlash() {
    when(resourceDAO.findAll()).thenReturn(Arrays.asList(ANACT));

    assertSame(ANACT, service.getResourceUrlByPath("http://www.exoplatform.com/fr/etude-de-cas-anact"));
  }

  @Test
  public void pageDoesNotMatchSiblingWhoseSlugStartsLikeItsOwn() {
    when(resourceDAO.findAll()).thenReturn(Arrays.asList(ANACT, ANACT_2024));
    assertSame(ANACT_2024, service.getResourceUrlByPath("https://www.exoplatform.com/fr/etude-de-cas-anact-2024/"));
    assertSame(ANACT_2024, service.getResourceUrlByPath("http://www.exoplatform.com/fr/etude-de-cas-anact-2024/"));

    when(resourceDAO.findAll()).thenReturn(Arrays.asList(ANACT_2024, ANACT));
    assertSame(ANACT, service.getResourceUrlByPath("https://www.exoplatform.com/fr/etude-de-cas-anact/"));
    assertSame(ANACT, service.getResourceUrlByPath("https://www.exoplatform.com/fr/etude-de-cas-anact"));
  }

  @Test
  public void listingPageMatchesNoResource() {
    when(resourceDAO.findAll()).thenReturn(Arrays.asList(ANACT, SNVEL));

    assertNull(service.getResourceUrlByPath("https://www.exoplatform.com/fr/etude-de-cas/"));
  }

  @Test
  public void hostOnlyResourceMatchesNoPage() {
    ResourceEntity home = resource("Home", "http://www.exoplatform.com/");
    when(resourceDAO.findAll()).thenReturn(Arrays.asList(home, ANACT));

    assertSame(ANACT, service.getResourceUrlByPath("https://www.exoplatform.com/fr/etude-de-cas-anact/"));
    assertNull(service.getResourceUrlByPath("https://www.exoplatform.com/fr/etude-de-cas-snvel/"));
  }

  @Test
  public void resourceStoredAsRelativePathMatchesFullPageUrl() {
    ResourceEntity relativeSnvel = resource("SNVEL relative", "/fr/etude-de-cas-snvel/");
    when(resourceDAO.findAll()).thenReturn(Arrays.asList(ANACT, relativeSnvel));

    assertSame(relativeSnvel, service.getResourceUrlByPath("https://www.exoplatform.com/fr/etude-de-cas-snvel/"));
  }

  @Test
  public void resourceStoredProtocolRelativeMatchesHttpsPage() {
    ResourceEntity protocolRelativeSnvel = resource("SNVEL protocol relative", "//www.exoplatform.com/fr/etude-de-cas-snvel/");
    when(resourceDAO.findAll()).thenReturn(Arrays.asList(ANACT, protocolRelativeSnvel));

    assertSame(protocolRelativeSnvel, service.getResourceUrlByPath("https://www.exoplatform.com/fr/etude-de-cas-snvel/"));
  }

  @Test
  public void slugValueMatchesResourceFullPath() {
    when(resourceDAO.findAll()).thenReturn(Arrays.asList(ANACT, SNVEL));

    assertSame(SNVEL, service.getResourceUrlByPath("etude-de-cas-snvel"));
  }

  @Test
  public void partialSlugMatchesNothing() {
    when(resourceDAO.findAll()).thenReturn(Arrays.asList(ANACT, SNVEL));

    assertNull(service.getResourceUrlByPath("cas-snvel"));
  }

  @Test
  public void longestResourcePathWinsAmongPartialMatches() {
    ResourceEntity slugSnvel = resource("SNVEL slug", "etude-de-cas-snvel");
    ResourceEntity relativeSnvel = resource("SNVEL relative", "/fr/etude-de-cas-snvel/");
    when(resourceDAO.findAll()).thenReturn(Arrays.asList(slugSnvel, relativeSnvel));

    assertSame(relativeSnvel, service.getResourceUrlByPath("https://www.exoplatform.com/fr/etude-de-cas-snvel/"));
  }

  @Test
  public void exactMatchWinsOverLongerResourcePath() {
    ResourceEntity relativeSnvel = resource("SNVEL relative", "/fr/etude-de-cas-snvel/");
    when(resourceDAO.findAll()).thenReturn(Arrays.asList(SNVEL, relativeSnvel));

    assertSame(relativeSnvel, service.getResourceUrlByPath("/fr/etude-de-cas-snvel/"));
  }

  @Test
  public void returnsNullWhenNoResourceMatches() {
    when(resourceDAO.findAll()).thenReturn(Arrays.asList(ANACT, SNVEL));

    assertNull(service.getResourceUrlByPath("https://www.exoplatform.com/fr/livre-blanc-intranet/"));
  }

  @Test
  public void resourceWithoutPathMatchesNothing() {
    ResourceEntity noPath = resource("No path", "");
    ResourceEntity nullPath = resource("Null path", null);
    when(resourceDAO.findAll()).thenReturn(Arrays.asList(noPath, nullPath, ANACT));

    assertSame(ANACT, service.getResourceUrlByPath("https://www.exoplatform.com/fr/etude-de-cas-anact/"));
    assertNull(service.getResourceUrlByPath("https://www.exoplatform.com/fr/livre-blanc-intranet/"));
  }

  @Test
  public void blankValueMatchesNothingWithoutReadingResources() {
    assertNull(service.getResourceUrlByPath(null));
    assertNull(service.getResourceUrlByPath(" "));
    assertNull(service.getResourceUrlByPath("https://"));
    verifyNoInteractions(resourceDAO);
  }

  private static ResourceEntity resource(String name, String path) {
    return new ResourceEntity(name, "Case study", path, "https://www.exoplatform.com/wp-content/uploads/" + name + ".pdf");
  }
}
