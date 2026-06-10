/*
 * @(#)SolvedTimeWindowOverlap.java 1.1 2026/01/14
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
 * Represents a time window where multiple sessions have overlapping overpass
 * opportunities, requiring priority-based session selection.
 * <p>
 * Unlike a basic {@link SolvedTimeWindow} which represents a single session
 * assignment, this class handles the more complex case where multiple sessions
 * could potentially be scheduled during the same time interval. The scheduler
 * must select which session to execute based on their relative priorities.
 * <p>
 * The active session can change dynamically if session priorities are updated
 * during execution. When {@link #updatePriorityNotifier()} is called, the class
 * re-evaluates all available sessions and switches to the highest-priority
 * session if it differs from the current selection.
 * <h2>Priority-Based Selection</h2> The session selection algorithm works as
 * follows:
 * <ol>
 * <li>All sessions with overpass solutions during this time window are stored
 * in {@code availableSolutions}</li>
 * <li>Initially, the first available session is selected (arbitrary
 * choice)</li>
 * <li>When priorities are evaluated or updated, the highest-priority session
 * becomes the active session</li>
 * <li>If multiple sessions have equal priority, the current selection is
 * maintained unless a higher priority session is found</li>
 * </ol>
 * <h2>Usage Example</h2>
 * 
 * <pre>{@code
 * Map<SessionDataExtractable, OverpassEvent> solutions = new HashMap<>();
 * solutions.put(session1, overpass1);
 * solutions.put(session2, overpass2);
 * 
 * SolvedTimeWindowOverlap window = new SolvedTimeWindowOverlap(
 *     start, end, solutions);
 * 
 * // Later, if priorities change
 * window.updatePriorityNotifier();
 * SessionDataExtractable activeSession = window.getSession();
 * }</pre>
 * 
 * @see SolvedTimeWindow
 * @see SessionDataExtractable
 * @see OverpassEvent
 * 
 * @version 1.1 14th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class SolvedTimeWindowOverlap extends SolvedTimeWindow {

    private transient Map<SessionDataExtractable, OverpassEvent> availableSolutions;

    /**
     * Constructs a time window with multiple overlapping session opportunities.
     * <p>
     * The constructor initializes the time window with all available
     * session-to-overpass mappings. The initial active session is arbitrarily set
     * to the first entry in the map (based on the map's iteration order). This
     * initial selection is then immediately re-evaluated based on priorities via
     * {@link #updatePriorityNotifier()}.
     * <p>
     * If the {@code availableSolutions} map is empty, both the session and solution
     * will be initialized to {@code null}.
     * 
     * @param start              the start time of the overlapping time window; must
     *                           not be {@code null}
     * @param end                the end time of the overlapping time window; must
     *                           not be {@code null}
     * @param availableSolutions a map of all sessions that have overpass
     *                           opportunities during this time window, paired with
     *                           their respective overpass events; must not be
     *                           {@code null} but may be empty
     * @throws NullPointerException if any parameter is {@code null}
     */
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

    /**
     * Returns the map of available scheduling solutions.
     * <p>
     * The map links each {@link SessionDataExtractable} instance to its
     * corresponding {@link OverpassEvent}. It represents all computed solution
     * candidates for a specific time‑window overlap.
     * </p>
     * <p>
     * Note that this raw map is not directly suitable for JSON serialization,
     * because {@code SessionDataExtractable} objects cannot be used as JSON keys.
     * Custom serialization logic (e.g., via
     * {@code SolvedTimeWindowOverlapAdapterFactory}) converts the keys to their
     * {@code getName()} string representation when producing JSON.
     * </p>
     *
     * @return a map of session descriptors to their associated scheduling events
     */
    public Map<SessionDataExtractable, OverpassEvent> getAvailableSolutions() {
        return availableSolutions;
    }

    /**
     * Re-evaluates and updates the active session based on current priorities.
     * <p>
     * This method iterates through all available sessions and selects the one with
     * the highest priority value. If a session with a higher priority than the
     * currently selected session is found, it becomes the new active session and
     * its corresponding overpass event becomes the active solution.
     * <p>
     * <strong>Important:</strong> This method assumes that
     * {@code this.getSession()} is not {@code null} when comparing priorities. If
     * called when no session is currently selected, a {@link NullPointerException}
     * will occur. Callers should ensure at least one session exists in
     * {@code availableSolutions} before calling this method. This method should be
     * called whenever:
     * <ul>
     * <li>A session's priority changes (automatically triggered by priority
     * listeners)</li>
     * <li>The time window becomes active (to ensure the correct session is
     * selected)</li>
     * <li>Manual re-evaluation is needed due to external scheduling changes</li>
     * </ul>
     * <p>
     * The selection process logs all session priorities and the final selected
     * session for debugging purposes. If no sessions are available, the active
     * session remains {@code null}.
     * <p>
     * <strong>Note:</strong> This method uses a simple greedy selection approach.
     * If multiple sessions have the same highest priority, the first one
     * encountered during iteration will be selected (or the current session will be
     * retained if it's already at the highest priority).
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
