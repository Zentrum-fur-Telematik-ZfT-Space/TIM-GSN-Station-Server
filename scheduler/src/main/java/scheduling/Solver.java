/*
 * @(#)Solver.java 1.0 2025/11/23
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

import java.util.List;

import tracking.OverpassEvent;

/**
 * Interface specifying feature set of a solver for overlapping overpass events.
 *
 * @version 1.0 24 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public interface Solver {

    /**
     * Function for solving the scheduling problem.
     * 
     * @param events List of overpass events (AOS/LOS) for all available sessions
     * @return List of the resolved schedule accounting e.g. for priorities
     */
    public List<SolvedTimeWindowOverlap> evaluate(List<OverpassEvent> events);
}
