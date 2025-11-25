/*
 * @(#)SolvedTimeWindow.java 1.0 2025/11/23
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
 * Class structuring data of an overpass window that has already been found &
 * scheduled (therefore 'solved').
 *
 * @version 1.0 24 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class SolvedTimeWindow {
    protected AbsoluteDate start;
    protected AbsoluteDate end;
    protected OverpassEvent solution;
    protected SessionDataExtractable session;

    public SolvedTimeWindow(AbsoluteDate start, AbsoluteDate end, OverpassEvent solution,
        SessionDataExtractable session) {
        this.start = start;
        this.end = end;
        this.solution = solution;
        this.session = session;
    }

    // Setters

    /**
     * Extends or updates the end date of this solution interval.
     *
     * @param newEnd the new end date to assign
     */
    public void elongate(AbsoluteDate newEnd) { end = newEnd; }

    // Getters

    /**
     * Gets the start date of this solution interval.
     *
     * @return the start date
     */
    public AbsoluteDate getStart() { return start; }

    /**
     * Gets the end date of this solution interval.
     *
     * @return the end date
     */
    public AbsoluteDate getEnd() { return end; }

    /**
     * Retrieves the scheduled overpass event solution.
     *
     * @return the solution event
     */
    public OverpassEvent getSolution() { return solution; }

    /**
     * Retrieves the session scheduled in this solution interval.
     *
     * @return the session data object scheduled for the solution interval
     */
    public SessionDataExtractable getSession() { return session; }

}
