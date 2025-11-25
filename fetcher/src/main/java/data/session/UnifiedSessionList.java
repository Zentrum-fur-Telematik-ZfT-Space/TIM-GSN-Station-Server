/*
 * @(#)UnifiedSessionList.java 1.0 2025/11/19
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
import data.eventinterfaces.UnifiedObservableList;

/**
 * Class modelling a unified list for sessions.
 *
 * @version 1.0 19 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class UnifiedSessionList<T> extends UnifiedObservableList<T, SessionDataExtractable>
    implements ReadOnlySessionList {

    /**
     * Creates a unified read-only session list from a set of target objects, each
     * of which provides its own session list via the given transformer.
     *
     * @param target      source list whose elements provide session lists
     * @param transformer function to extract a session list from each target
     */
    public UnifiedSessionList(ReadOnlyObservableList<T> target,
        Transformer<T, ReadOnlyObservableList<SessionDataExtractable>> transformer) {
        super(target, transformer);
    }

    /**
     * Returns the first session in this unified list whose NORAD ID matches the
     * given value, or {@code null} if none is found.
     */
    @Override
    public SessionDataExtractable getSession(int noradId) {
        for (SessionDataExtractable element : this) {
            if (element.getNoradID() == noradId)
                return element;
        }
        return null;
    }

    @Override
    public Iterable<SessionDataExtractable> getSessions() { return this; }
}
