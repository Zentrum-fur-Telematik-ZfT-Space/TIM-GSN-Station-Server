/*
 * @(#)AnnouncerDataExtractable.java 1.1 2026/01/14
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
package data.announcer;

import data.eventinterfaces.Extractable;
import data.eventinterfaces.ReadOnlyObservableList;
import data.session.SessionDataExtractable;

/**
 * Interface specifying the data that can be extracted from an announcer.
 * <p>
 * This interface provides a read-only contract for accessing announcer
 * information, including the announcer's address, priority, and associated
 * sessions. It serves as an abstraction layer that allows consumers to access
 * announcer data without being coupled to the concrete {@link Announcer}
 * implementation.
 * <p>
 * Implementations of this interface extend {@link Extractable}, enabling the
 * complete announcer state to be extracted as {@link AnnouncerData} for
 * serialization, comparison, or data transfer purposes.
 * <p>
 * The primary implementation of this interface is {@link Announcer}, which
 * provides the full runtime behavior and state management of an announcer.
 *
 * @see Announcer
 * @see AnnouncerData
 * @see Extractable
 * 
 * @version 1.1 14th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public interface AnnouncerDataExtractable extends Extractable<AnnouncerData> {

    /**
     * Returns a read-only observable list of sessions associated with this
     * announcer.
     * <p>
     * The returned list allows external components to observe changes to the
     * session collection without being able to modify it directly. Sessions are
     * automatically updated when the announcer reloads data from its remote
     * endpoint.
     * <p>
     * Sessions in the list are ordered by priority, with lower indices representing
     * higher-priority sessions. This ordering is maintained automatically when
     * sessions are reloaded.
     *
     * @return read-only observable list of session data; may be empty but never
     *         {@code null}
     * @see Announcer#reloadSessions(boolean)
     */
    public ReadOnlyObservableList<SessionDataExtractable> getSessions();

    /**
     * Returns the address string identifying this announcer.
     * <p>
     * The address serves as the unique identifier for the announcer and represents
     * the base URL of the announcer's remote endpoint. It is used to construct full
     * URLs for fetching session data and other announcer-related information.
     * <p>
     * This address is also the sole determinant of announcer equality across
     * {@link Announcer} and {@link AnnouncerData} instances.
     *
     * @return the announcer's base address as a string, never {@code null}
     * @see AnnouncerData#equals(Object)
     */
    public String getAddress();

    /**
     * Returns the priority value associated with this announcer.
     * <p>
     * The priority is assigned by the {@link Registry} and typically reflects the
     * announcer's position in the registry's announcer list. Lower values generally
     * indicate higher priority, though the exact interpretation may depend on the
     * application's prioritization strategy.
     * <p>
     * This value can be used for filtering, sorting, or making decisions about
     * which announcer to query when multiple announcers are available.
     *
     * @return the announcer's priority value
     * @see Registry
     */
    public int getPriority();
}