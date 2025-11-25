/*
 * @(#)SolverSmoothBrain.java 1.0 2025/11/23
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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.orekit.time.AbsoluteDate;

import data.session.SessionDataExtractable;
import data.session.SessionProvider;
import tracking.OverpassEvent;
import utility.debug.DebugLogger;

/**
 * Class putting all found time windows of overpasses of all satellites into an
 * order in which they will be managed.
 *
 * @version 1.0 24 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class SolverSmoothBrain implements Solver {
    private final SessionProvider provider;

    /**
     * Creates solver for the sessions provided by the provided session-provider
     * 
     * @param sessionProvider Provides the solver with sessions to be scheduled
     */
    public SolverSmoothBrain(SessionProvider sessionProvider) { provider = sessionProvider; }

    @Override
    public List<SolvedTimeWindowOverlap> evaluate(List<OverpassEvent> events) {
        List<AbsoluteDate> eventBorders = new ArrayList<>();

        for (OverpassEvent event : events) {
            eventBorders.add(event.getEnterState().getDate());
            eventBorders.add(event.getLeaveState().getDate());
        }
        eventBorders.sort(AbsoluteDate::compareTo);

        List<SolvedTimeWindowOverlap> result = new ArrayList<>();
        AbsoluteDate previous = null;
        for (AbsoluteDate eventBorder : eventBorders) {
            if (previous != null) {
                List<OverpassEvent> window = collectInTimeWindow(events, previous, eventBorder);
                DebugLogger.printLogString("From " + previous + " to " + eventBorder
                    + " , Passes available: " + window.size());
                Map<SessionDataExtractable, OverpassEvent> availableSolutions = new HashMap<>();
                for (OverpassEvent solution : window) {
                    availableSolutions.put(provider.getSession(solution.getTLE()), solution);
                }
                SolvedTimeWindowOverlap newRes = new SolvedTimeWindowOverlap(previous, eventBorder,
                    availableSolutions);
                result.add(newRes);
            }
            previous = eventBorder;
        }
        return result;
    }

    /**
     * Filter a overpass event list for a given time range.
     * 
     * @param events Overpass events to be filtered
     * @param start  Start date for filter
     * @param end    End date for filter
     * @return Overpass events that are starting and ending is in between the start
     *         and end dates
     */
    public List<OverpassEvent> collectInTimeWindow(List<OverpassEvent> events, AbsoluteDate start,
        AbsoluteDate end) {
        return events.stream().filter(event -> {
            AbsoluteDate eventStart = event.getEnterState().getDate();
            if (start.isBeforeOrEqualTo(eventStart) && end.isAfter(eventStart))
                return true;

            AbsoluteDate eventEnd = event.getLeaveState().getDate();
            return (start.isBefore(eventEnd) && end.isAfterOrEqualTo(eventEnd));
        }).toList();
    }
}
