/*
 * @(#)AnnouncerDataExtractable.java 1.0 2025/11/19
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
 *
 * @version 1.0 19 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public interface AnnouncerDataExtractable extends Extractable<AnnouncerData> {

    /**
     * Returns a read-only observable list of sessions associated with this
     * announcer.
     *
     * @return read-only observable list of session data
     */
    public ReadOnlyObservableList<SessionDataExtractable> getSessions();

    /**
     * Returns the address string identifying this announcer.
     *
     * @return announcer address
     */
    public String getAddress();

    /**
     * Returns the priority value associated with this announcer.
     *
     * @return announcer priority
     */
    public int getPriority();
}
