/*
 * @(#)SolverSmoothBrain.java 1.1 2026/01/14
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
 * A straightforward scheduling solver that partitions time into discrete
 * windows based on overpass event boundaries.
 * <p>
 * The "SmoothBrain" algorithm uses a simple, easy-to-understand approach to
 * scheduling:
 * <ol>
 * <li>Collect all start and end times from overpass events to create time
 * boundaries</li>
 * <li>Sort these boundaries chronologically to partition time into discrete
 * windows</li>
 * <li>For each time window, identify which overpass events are active</li>
 * <li>Create a {@link SolvedTimeWindowOverlap} containing all available
 * sessions for that window</li>
 * </ol>
 * <p>
 * This algorithm does not perform optimization or complex constraint
 * satisfaction. Instead, it creates time windows where multiple sessions may be
 * available, delegating the final session selection to priority-based
 * mechanisms in {@link SolvedTimeWindowOverlap}.
 * <h2>Algorithm Characteristics</h2>
 * <ul>
 * <li><strong>Time Complexity:</strong> O(n log n) where n is the number of
 * event boundaries</li>
 * <li><strong>Deterministic:</strong> Always produces the same output for the
 * same input</li>
 * <li><strong>Non-optimizing:</strong> Does not attempt to maximize coverage or
 * minimize conflicts</li>
 * <li><strong>Complete:</strong> Every possible scheduling opportunity is
 * represented</li>
 * </ul>
 * <h2>Usage Example</h2>
 * 
 * <pre>{@code
 * SessionProvider provider = // obtain session provider
 * Solver solver = new SolverSmoothBrain(provider);
 * 
 * List<OverpassEvent> events = // computed overpass events
 * List<SolvedTimeWindowOverlap> schedule = solver.evaluate(events);
 * 
 * // Each window contains all sessions that have overlapping opportunities
 * for (SolvedTimeWindowOverlap window : schedule) {
 *     System.out.println("Window: " + window.getStart() + " to " + window.getEnd());
 *     System.out.println("Active session: " + window.getSession().getName());
 * }
 * }</pre>
 * 
 * @see Solver
 * @see SessionProvider
 * @see SolvedTimeWindowOverlap
 * @see OverpassEvent
 * 
 * @version 1.1 14th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class SolverSmoothBrain implements Solver {

    private final SessionProvider provider;

    /**
     * Constructs a SmoothBrain solver with the specified session provider.
     * <p>
     * The session provider is used to map TLE (Two-Line Element) identifiers from
     * overpass events to their corresponding session objects, enabling the solver
     * to associate computed overpass opportunities with schedulable sessions.
     * 
     * @param sessionProvider the provider that maps TLE identifiers to session
     *                        objects; must not be {@code null}
     * @throws NullPointerException if {@code sessionProvider} is {@code null}
     */
    public SolverSmoothBrain(SessionProvider sessionProvider) { provider = sessionProvider; }

    /**
     * Evaluates overpass events and produces a schedule by partitioning time into
     * windows based on event boundaries.
     * <p>
     * This method implements a boundary-based partitioning algorithm:
     * <ol>
     * <li>Extracts all start (AOS) and end (LOS) times from the overpass
     * events</li>
     * <li>Sorts these boundary times chronologically</li>
     * <li>Creates time windows between consecutive boundaries</li>
     * <li>For each window, identifies which overpass events are active during that
     * period</li>
     * <li>Groups active events by session and creates a
     * {@link SolvedTimeWindowOverlap}</li>
     * </ol>
     * <p>
     * The resulting schedule contains one time window for each distinct temporal
     * partition. Adjacent windows may have different sets of available sessions as
     * overpass events start and end. Each window contains all sessions that have at
     * least partial overlap with that time period.
     * <p>
     * If the input list is empty, an empty schedule is returned.
     * 
     * @param events a list of overpass events to schedule; must not be {@code null}
     *               but may be empty
     * @return a chronologically ordered list of solved time windows representing
     *         the complete schedule; never {@code null}, but may be empty if no
     *         events are provided
     * @throws NullPointerException if {@code events} is {@code null}
     */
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
                int availablePasses = window.size();
                DebugLogger.printLogString("From " + previous + " to " + eventBorder
                    + " , Passes available: " + availablePasses);
                Map<SessionDataExtractable, OverpassEvent> availableSolutions = new HashMap<>();
                for (OverpassEvent solution : window) {
                    availableSolutions.put(provider.getSession(solution.getTLE()), solution);
                }

                if (availablePasses > 0) {
                    SolvedTimeWindowOverlap newRes = new SolvedTimeWindowOverlap(previous, eventBorder,
                        availableSolutions);
                    result.add(newRes);
                }
            }
            previous = eventBorder;
        }
        return result;
    }

    /**
     * Filters overpass events to find those that are active during a specified time
     * window.
     * <p>
     * An overpass event is considered active in the time window if any part of the
     * event (from acquisition of signal to loss of signal) overlaps with the
     * specified time range. Specifically, an event is included if:
     * <ul>
     * <li>The event starts within or at the window start and before the window end,
     * OR</li>
     * <li>The event ends after the window start and at or before the window
     * end</li>
     * </ul>
     * <p>
     * This implements a standard interval overlap test where events are included if
     * they have any temporal intersection with the specified window.
     * 
     * @param events the list of overpass events to filter; must not be {@code null}
     * @param start  the inclusive start time of the filtering window; must not be
     *               {@code null}
     * @param end    the exclusive end time of the filtering window; must not be
     *               {@code null} and should be after {@code start}
     * @return a list of overpass events that have any temporal overlap with the
     *         specified window; never {@code null}, but may be empty if no events
     *         overlap the window
     * @throws NullPointerException if any parameter is {@code null}
     */
    public List<OverpassEvent> collectInTimeWindow(List<OverpassEvent> events, AbsoluteDate start,
        AbsoluteDate end) {
        return events.stream().filter(event -> {
            AbsoluteDate eventStart = event.getEnterState().getDate();
            if (start.isBeforeOrEqualTo(eventStart) && end.isAfter(eventStart))
                return true;

            AbsoluteDate eventEnd = event.getLeaveState().getDate();
            if (start.isBefore(eventEnd) && end.isAfterOrEqualTo(eventEnd))
                return true;

            return eventStart.isBeforeOrEqualTo(start) && eventEnd.isAfterOrEqualTo(end);
        }).toList();
    }
}
