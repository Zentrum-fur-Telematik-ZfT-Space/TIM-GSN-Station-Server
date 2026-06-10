/*
 * @(#)Scheduler.java 1.1 2026/01/14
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
 * Defines the contract for a scheduling system that manages session execution
 * and propagation of time window overlap solutions.
 * <p>
 * A {@code Scheduler} is responsible for determining which sessions should be
 * executed and when, based on resolved time window overlaps. It provides
 * observable access to the current scheduling state, including the active
 * session, current and upcoming solutions, and the complete history of all
 * propagated solutions.
 * <p>
 * This interface extends {@link Remote}, indicating that implementations may be
 * accessed remotely via RMI (Remote Method Invocation). The
 * {@link SchedulerConnector} utility class provides methods for hosting and
 * retrieving scheduler instances over RMI on port 7200.
 * <p>
 * All methods return observable values or collections, enabling reactive
 * programming patterns where clients can monitor scheduling changes in
 * real-time without polling.
 * <h2>Typical Usage</h2>
 * 
 * <pre>{@code
 * Scheduler scheduler = // obtain scheduler instance
 * 
 *     // Monitor the currently active session
 *     scheduler.getActiveSession().addListener((observable, oldValue, newValue) -> {
 *         System.out.println("Active session changed to: " + newValue);
 *     });
 * 
 * // Access all computed solutions
 * ReadOnlyObservableList<SolvedTimeWindowOverlap> solutions = scheduler.getAllSolutions();
 * }</pre>
 * 
 * @see SessionDataExtractable
 * @see SolvedTimeWindowOverlap
 * @see Remote
 * 
 * @version 1.1 14th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public interface Scheduler extends Remote {

    /**
     * Returns the session currently scheduled by the scheduling algorithm.
     * <p>
     * This provides an observable view of the active session, allowing clients to
     * monitor changes to the currently executing or scheduled session in real-time.
     * 
     * @return a read-only observable value containing the currently scheduled
     *         session, or {@code null} if no session is currently active
     */
    public ReadOnlyObservableValue<SessionDataExtractable> getActiveSession();

    /**
     * Returns the propagation solution currently active for the current time.
     * <p>
     * This represents the time window overlap solution that is presently being
     * executed or is in effect at the current moment.
     * 
     * @return a read-only observable value containing the currently active
     *         propagation solution, or {@code null} if no solution is currently
     *         active
     */
    public ReadOnlyObservableValue<SolvedTimeWindowOverlap> getActiveSolution();

    /**
     * Returns the next propagation solution scheduled to become active.
     * <p>
     * This provides advance visibility into the upcoming solution that will replace
     * the current active solution once its time window begins.
     * 
     * @return a read-only observable value containing the next queued propagation
     *         solution, or {@code null} if no solution is queued
     */
    public ReadOnlyObservableValue<SolvedTimeWindowOverlap> getQueuedSolution();

    /**
     * Returns all propagated overpass solutions resolved by the scheduler.
     * <p>
     * This provides access to the complete collection of time window overlap
     * solutions that have been computed and propagated by the scheduling algorithm,
     * including past, current, and future solutions.
     * 
     * @return a read-only observable list of all propagated overpass solutions;
     *         never {@code null}, but may be empty if no solutions have been
     *         computed
     */
    public ReadOnlyObservableList<SolvedTimeWindowOverlap> getAllSolutions();
}
