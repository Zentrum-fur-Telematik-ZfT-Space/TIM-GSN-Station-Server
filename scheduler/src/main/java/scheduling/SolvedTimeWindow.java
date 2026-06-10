/*
 * @(#)SolvedTimeWindow.java 1.1 2026/01/14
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

import org.orekit.time.AbsoluteDate;

import data.session.SessionDataExtractable;
import tracking.OverpassEvent;

/**
 * Represents a resolved time window during which a specific session is
 * scheduled to execute based on an overpass event solution.
 * <p>
 * A solved time window combines temporal boundaries (start and end times) with
 * the scheduling context (the overpass event and the session assigned to it).
 * This class serves as a fundamental scheduling unit that associates a time
 * interval with a concrete session execution plan.
 * <p>
 * The time window can be extended using the {@link #elongate(AbsoluteDate)}
 * method, which is useful when adjacent or overlapping time windows are merged
 * or when a session's execution period needs to be prolonged.
 * <h2>Usage Example</h2>
 * 
 * <pre>{@code
 * AbsoluteDate start = new AbsoluteDate("2026-01-12T10:00:00Z", TimeScalesFactory.getUTC());
 * AbsoluteDate end = new AbsoluteDate("2026-01-12T10:15:00Z", TimeScalesFactory.getUTC());
 * OverpassEvent event = // computed overpass event
 * SessionDataExtractable session = // session to schedule
 * 
 * SolvedTimeWindow window = new SolvedTimeWindow(start, end, event, session);
 * 
 * // Extend the window if needed
 * window.elongate(new AbsoluteDate("2026-01-12T10:20:00Z", TimeScalesFactory.getUTC()));
 * }</pre>
 * 
 * @see AbsoluteDate
 * @see OverpassEvent
 * @see SessionDataExtractable
 * @see SolvedTimeWindowOverlap
 * 
 * @version 1.1 14th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class SolvedTimeWindow {
    protected AbsoluteDate start;
    protected AbsoluteDate end;
    protected OverpassEvent solution;
    protected SessionDataExtractable session;

    /**
     * Constructs a solved time window with the specified temporal bounds, overpass
     * event, and assigned session.
     * <p>
     * This creates a complete scheduling solution that defines when (start/end),
     * what (session), and based on which orbital event (solution) a session should
     * be executed.
     * 
     * @param start    the start time of the time window; must not be {@code null}
     *                 and should be before or equal to {@code end}
     * @param end      the end time of the time window; must not be {@code null} and
     *                 should be after or equal to {@code start}
     * @param solution the overpass event that defines the orbital geometry and
     *                 constraints for this time window; must not be {@code null}
     * @param session  the session assigned to execute during this time window; must
     *                 not be {@code null}
     * @throws NullPointerException if any parameter is {@code null}
     */
    public SolvedTimeWindow(AbsoluteDate start, AbsoluteDate end, OverpassEvent solution,
        SessionDataExtractable session) {
        this.start = start;
        this.end = end;
        this.solution = solution;
        this.session = session;
    }

    // Setters

    /**
     * Extends the end time of this time window to a new date.
     * <p>
     * This method is typically used to merge adjacent time windows or to extend a
     * session's execution period when scheduling constraints allow for a longer
     * duration. The start time remains unchanged.
     * <p>
     * <strong>Note:</strong> This method does not validate that {@code newEnd} is
     * after the current end time or start time. Callers should ensure the new end
     * time maintains temporal consistency.
     *
     * @param newEnd the new end date to assign; should be after or equal to the
     *               start date to maintain a valid time window
     */
    public void elongate(AbsoluteDate newEnd) { end = newEnd; }

    // Getters

    /**
     * Returns the start time of this time window.
     *
     * @return the start date; never {@code null}
     */
    public AbsoluteDate getStart() { return start; }

    /**
     * Returns the end time of this time window.
     *
     * @return the end date; never {@code null}
     */
    public AbsoluteDate getEnd() { return end; }

    /**
     * Returns the overpass event solution that defines this time window.
     * <p>
     * The overpass event contains the orbital mechanics and geometric constraints
     * that determined when and how this time window was computed.
     *
     * @return the overpass event solution; never {@code null}
     */
    public OverpassEvent getSolution() { return solution; }

    /**
     * Returns the session scheduled to execute during this time window.
     * <p>
     * This is the session that was assigned by the scheduling algorithm to utilize
     * the overpass opportunity represented by this time window.
     *
     * @return the scheduled session; never {@code null}
     */
    public SessionDataExtractable getSession() { return session; }

}
