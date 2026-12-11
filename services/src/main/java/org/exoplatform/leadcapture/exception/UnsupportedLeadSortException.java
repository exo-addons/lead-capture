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
package org.exoplatform.leadcapture.exception;

/**
 * Raised when the requested sort attribute of the leads list is not a sortable
 * attribute of the lead entity. It is the only refusal of the leads list that
 * is an error of the request: any other {@link IllegalArgumentException} comes
 * from the query engine and is a failure of the server.
 */
public class UnsupportedLeadSortException extends IllegalArgumentException {

  private static final long serialVersionUID = 4318046123915606203L;

  public UnsupportedLeadSortException() {
    super("Unsupported lead sort attribute");
  }

}
