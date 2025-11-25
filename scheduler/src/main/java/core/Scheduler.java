/*
 * @(#)Scheduler.java 1.0 2025/11/23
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
package core;

import java.rmi.Remote;

import data.eventinterfaces.ReadOnlyObservableList;
import data.eventinterfaces.ReadOnlyObservableValue;
import data.session.SessionDataExtractable;
import scheduling.SolvedTimeWindowOverlap;

/**
 * Interface defining feature set of a scheduler.
 *
 * @version 1.0 24 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public interface Scheduler extends Remote {

    /**
     * Getter for the session which is currently scheduled by the scheduling
     * algorithm
     * 
     * @return Currently scheduled session
     */
    public ReadOnlyObservableValue<SessionDataExtractable> getActiveSession();

    /**
     * Getter for the propagated solution for the current time
     * 
     * @return Currently active propagation solution
     */
    public ReadOnlyObservableValue<SolvedTimeWindowOverlap> getActiveSolution();

    /**
     * Getter for the next propagation solution available
     * 
     * @return Next propagation solution
     */
    public ReadOnlyObservableValue<SolvedTimeWindowOverlap> getQueuedSolution();

    /**
     * Get all propagated overpass solutions, as resolved by the scheduler
     * 
     * @return Read only list of all propagated overpass solutions
     */
    public ReadOnlyObservableList<SolvedTimeWindowOverlap> getAllSolutions();
}
