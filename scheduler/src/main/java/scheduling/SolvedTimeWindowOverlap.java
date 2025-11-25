/*
 * @(#)SolvedTimeWindowOverlap.java 1.0 2025/11/23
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
package scheduling;

import java.util.Map;

import org.orekit.time.AbsoluteDate;

import data.session.SessionDataExtractable;
import tracking.OverpassEvent;
import utility.debug.DebugLogger;

/**
 * Class structuring data of overpass windows that have already been found &
 * scheduled, but they overlap in time so that priority defines active solution.
 *
 * @version 1.0 24 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class SolvedTimeWindowOverlap extends SolvedTimeWindow {

    public SolvedTimeWindowOverlap(AbsoluteDate start, AbsoluteDate end,
        Map<SessionDataExtractable, OverpassEvent> availableSolutions) {
        super(start,
            end,
            availableSolutions.entrySet().stream().findFirst().map(Map.Entry::getValue)
                .orElse(null),
            availableSolutions.entrySet().stream().findFirst().map(Map.Entry::getKey).orElse(null));
        this.availableSolutions = availableSolutions;
        updatePriorityNotifier();
    }

    protected Map<SessionDataExtractable, OverpassEvent> availableSolutions;

    /**
     * Update function called when a priority update is fetched. This might change
     * the session selected for the solved time interval.
     */
    public void updatePriorityNotifier() {
        for (var entry : availableSolutions.entrySet()) {
            SessionDataExtractable session = entry.getKey();
            DebugLogger
                .printLogString(session.getName() + " has Prio: " + session.getPriority().get());

            if (this.getSession().getPriority().get() < session.getPriority().get()) {
                this.session = session;
                this.solution = entry.getValue();
            }
        }

        if (this.session != null) {
            DebugLogger.printLogString("We use " + this.session.getName() + " as solution.");
        }
    }
}
