/*
 * @(#)SolverSelfManaged.java 1.1 2026/01/14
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

import data.eventinterfaces.ReadOnlyObservableList;

/**
 * Defines the contract for solvers that automatically maintain and update their
 * scheduling solutions without explicit evaluation requests.
 * <p>
 * Unlike the standard {@link Solver} interface where solutions are computed
 * on-demand via {@code evaluate()}, self-managed solvers continuously monitor
 * for changes (such as new overpass events, priority updates, or configuration
 * changes) and automatically recompute their solutions as needed.
 * <p>
 * This interface is designed for real-time scheduling systems where:
 * <ul>
 * <li>The schedule must stay current as new satellite passes are
 * discovered</li>
 * <li>Solutions need to be immediately available without triggering
 * recomputation</li>
 * <li>Multiple components need to observe and react to schedule changes</li>
 * <li>The scheduling process runs continuously in the background</li>
 * </ul>
 * <h2>Observable Pattern</h2> The returned solution list is observable,
 * enabling reactive programming patterns where clients can subscribe to changes
 * and be notified automatically when the schedule is updated. This eliminates
 * the need for polling and ensures components always have access to the most
 * current schedule.
 * <h2>Typical Implementations</h2> Common implementations include:
 * <ul>
 * <li>{@link SolverCached} - Wraps a solver and caches results, updating
 * automatically when the tracking module discovers new overpass events</li>
 * <li>Real-time solvers that subscribe to event streams and recompute on
 * changes</li>
 * <li>Adaptive solvers that adjust schedules based on system state changes</li>
 * </ul>
 * <h2>Usage Example</h2>
 * 
 * <pre>{@code
 * SolverSelfManaged solver = new SolverCached(coreSolver, trackingModule);
 * 
 * // Access the current solution
 * ReadOnlyObservableList<SolvedTimeWindowOverlap> schedule = solver.getSolution();
 * 
 * // Subscribe to updates
 * schedule.subscribe(new ArrayEvent<>() {
 *     public void onAnyChange() {
 *         System.out.println("Schedule automatically updated!");
 *         processNewSchedule(schedule);
 *     }
 * });
 * 
 * // No need to call evaluate() - solver updates automatically
 * }</pre>
 * 
 * @see Solver
 * @see SolverCached
 * @see ReadOnlyObservableList
 * @see SolvedTimeWindowOverlap
 * 
 * @version 1.1 14th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public interface SolverSelfManaged {

    /**
     * Returns an observable view of the solver's current scheduling solution.
     * <p>
     * This method provides immediate access to the solver's most recent solution
     * without triggering any computation. The solution is maintained automatically
     * by the solver's internal update mechanisms, which may be triggered by events
     * such as new overpass discoveries, priority changes, or other
     * scheduling-relevant updates.
     * <p>
     * The returned list is observable, allowing clients to subscribe and be
     * notified whenever the solver updates its solution. This enables reactive
     * architectures where components automatically respond to schedule changes
     * without explicit polling or callback registration.
     * <p>
     * The solution is typically ordered chronologically by the start time of each
     * time window, though specific ordering guarantees depend on the
     * implementation.
     * 
     * @return a read-only observable list of the current scheduling solution; never
     *         {@code null}, but may be empty if no solution has been computed yet
     *         or if no valid schedule exists for the current conditions
     */
    public ReadOnlyObservableList<SolvedTimeWindowOverlap> getSolution();
}
