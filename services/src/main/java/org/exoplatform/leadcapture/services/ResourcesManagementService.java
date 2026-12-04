package org.exoplatform.leadcapture.services;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import org.apache.commons.lang3.StringUtils;

import org.exoplatform.leadcapture.dao.ResourceDAO;
import org.exoplatform.leadcapture.dto.ResourceDTO;
import org.exoplatform.leadcapture.entity.ResourceEntity;
import org.exoplatform.services.log.ExoLogger;
import org.exoplatform.services.log.Log;

public class ResourcesManagementService {

  private static final Pattern URL_SCHEME_PATTERN = Pattern.compile("^[a-z][a-z0-9+.-]*://");

  private final Log   LOG = ExoLogger.getLogger(ResourcesManagementService.class);

  private ResourceDAO resourceDAO;

  public ResourcesManagementService(ResourceDAO resourceDAO) {
    this.resourceDAO = resourceDAO;
  }

  public List<ResourceDTO> getResources() {
    List<ResourceDTO> resourceDTOList = new ArrayList<>();
    List<ResourceEntity> resourceEntities = resourceDAO.findAll();
    if (resourceEntities != null) {
      for (ResourceEntity resourceEntity : resourceEntities) {
        if (resourceEntity != null) {
          resourceDTOList.add(toResourceDTO(resourceEntity));
        }
      }
    }
    return resourceDTOList;
  }

  public ResourceDTO addResource(ResourceDTO resourceDTO) {
    return toResourceDTO(resourceDAO.create(toResourceEntity(resourceDTO)));
  }

  public void deleteResource(ResourceEntity resourceEntityEntity) {
    resourceDAO.delete(resourceEntityEntity);
  }

  public ResourceDTO updateResource(ResourceDTO resourceDTO) {
    ResourceEntity newRessource = resourceDAO.update(toResourceEntity(resourceDTO));
    return toResourceDTO(newRessource);

  }

  public ResourceEntity getResourceById(Long id) {
    return resourceDAO.find(id);

  }

  /**
   * Finds the resource a form response asks for. Both the value and the
   * resource paths are compared without their URL scheme, leading
   * {@code www.}, query string, fragment, surrounding slashes and case.
   *
   * @param path the value a form response holds for a resource, usually the URL
   *          of the page the form was posted from
   * @return the resource whose path is this value; failing that, the resource
   *         with the longest path that ends this value, or that this value
   *         ends, on a path segment boundary (a resource stored as a relative
   *         path, a value holding only the page's slug); {@code null} when the
   *         value is blank or no resource matches. A page never matches the
   *         resource of its parent page or of a sibling page whose slug starts
   *         like its own ({@code .../etude-de-cas/},
   *         {@code .../etude-de-cas-anact-2024/} against
   *         {@code .../etude-de-cas-anact/}).
   */
  public ResourceEntity getResourceUrlByPath(String path) {
    String requestedPath = normalizePath(path);
    if (requestedPath.isEmpty()) {
      return null;
    }
    List<ResourceEntity> resourceEntities = resourceDAO.findAll();
    if (resourceEntities == null) {
      return null;
    }
    ResourceEntity closestResource = null;
    int closestPathLength = 0;
    for (ResourceEntity resourceEntity : resourceEntities) {
      String resourcePath = resourceEntity == null ? "" : normalizePath(resourceEntity.getPath());
      if (resourcePath.equals(requestedPath)) {
        return resourceEntity;
      }
      if (resourcePath.length() > closestPathLength
          && (endsWithSegments(requestedPath, resourcePath) || endsWithSegments(resourcePath, requestedPath))) {
        closestResource = resourceEntity;
        closestPathLength = resourcePath.length();
      }
    }
    return closestResource;
  }

  public List<ResourceDTO> toResourceDtoList(List<ResourceEntity> resourceEntities) {
    List<ResourceDTO> resourceDTOS = new ArrayList<>();
    for (ResourceEntity resourceEntity : resourceEntities) {
      resourceDTOS.add(toResourceDTO(resourceEntity));
    }
    return resourceDTOS;
  }

  public ResourceDTO toResourceDTO(ResourceEntity resourceEntity) {
    ResourceDTO resourceDTO = new ResourceDTO();
    resourceDTO.setId(resourceEntity.getId());
    resourceDTO.setName(resourceEntity.getName());
    resourceDTO.setType(resourceEntity.getType());
    resourceDTO.setPath(resourceEntity.getPath());
    resourceDTO.setUrl(resourceEntity.getUrl());
    return resourceDTO;
  }

  public ResourceEntity toResourceEntity(ResourceDTO resourceDTO) {
    ResourceEntity resourceEntity = new ResourceEntity();
    resourceEntity.setId(resourceDTO.getId());
    resourceEntity.setName(resourceDTO.getName());
    resourceEntity.setType(resourceDTO.getType());
    resourceEntity.setPath(resourceDTO.getPath());
    resourceEntity.setUrl(resourceDTO.getUrl());
    return resourceEntity;
  }

  private static String normalizePath(String path) {
    if (StringUtils.isBlank(path)) {
      return "";
    }
    String normalized = URL_SCHEME_PATTERN.matcher(path.trim().toLowerCase(Locale.ROOT)).replaceFirst("");
    normalized = StringUtils.removeStart(StringUtils.stripStart(normalized, "/"), "www.");
    int queryOrFragmentIndex = StringUtils.indexOfAny(normalized, '?', '#');
    if (queryOrFragmentIndex >= 0) {
      normalized = normalized.substring(0, queryOrFragmentIndex);
    }
    return StringUtils.strip(normalized, "/");
  }

  private static boolean endsWithSegments(String path, String lastSegments) {
    return path.endsWith(lastSegments)
        && (path.length() == lastSegments.length() || path.charAt(path.length() - lastSegments.length() - 1) == '/');
  }
}
