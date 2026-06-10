/*
 * @(#)ReadOnlySessionList.java 1.1 2026/01/19
 * 
 * Copyright (C) 2025 Zentrum für Telematik e.V.
 *
 * This file is part of the TIM-GSN Station Server.
 *
 * The TIM-GSN Station Server is free software: you can redistribute it and/or
 * modify it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or (at your
 * option) any later version.
 *
 * The TIM-GSN Station Server is distributed in the hope that it will be useful
 * and enable collaboration, but WITHOUT ANY WARRANTY; without even the implied
 * warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with
 * the TIM-GSN Station Server. If not, see <https://www.gnu.org/licenses/>.
 */
package data.session;

import data.eventinterfaces.ReadOnlyObservableList;

/**
 * Combines observable list behavior with satellite session lookup capabilities.
 * <p>
 * This interface unifies two complementary access patterns for session
 * collections:
 * <ul>
 * <li><strong>Sequential access:</strong> Iterate, filter, and observe sessions
 * as an observable list via {@link ReadOnlyObservableList}</li>
 * <li><strong>Direct lookup:</strong> Retrieve sessions by satellite identifier
 * via {@link SessionProvider}</li>
 * </ul>
 * <p>
 * <strong>Typical Usage Pattern:</strong>
 * 
 * <pre>{@code
 * ReadOnlySessionList sessions = registry.getAllSessions();
 * 
 * // Use as observable list
 * sessions.addListener((ListChangeListener<SessionDataExtractable>) change -> {
 *     System.out.println("Sessions changed!");
 * });
 * 
 * // Iterate all sessions
 * for (SessionDataExtractable session : sessions) {
 *     System.out.println(session.getName());
 * }
 * 
 * // Direct lookup by satellite ID
 * SessionDataExtractable issSession = sessions.getSession(25544); // ISS
 * if (issSession != null) {
 *     System.out.println("Found ISS session");
 * }
 * 
 * // Lookup by TLE
 * SessionDataExtractable session = sessions.getSession(someTLE);
 * }</pre>
 * <p>
 * <strong>Design Rationale:</strong> This interface exists to provide both
 * efficient indexed/sequential access and fast O(1) lookup by satellite ID
 * without requiring clients to maintain separate data structures. The
 * combination is particularly useful for UI components that need to display all
 * sessions while also responding to satellite-specific events or queries.
 * <p>
 * <strong>Consistency:</strong> The list content and lookup results are always
 * consistent—sessions returned by {@link #getSession(int)} are guaranteed to be
 * present in the list, and vice versa.
 * <p>
 * <strong>Thread Safety:</strong> Implementations should follow JavaFX
 * threading requirements for observable collections. Access and observation
 * should typically occur on the JavaFX Application Thread unless explicitly
 * documented otherwise.
 *
 * @see ReadOnlyObservableList
 * @see SessionProvider
 * @see SessionDataExtractable
 * 
 * @version 1.1 19th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public interface ReadOnlySessionList
    extends ReadOnlyObservableList<SessionDataExtractable>, SessionProvider {}
