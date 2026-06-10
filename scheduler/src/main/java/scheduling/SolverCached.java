/*
 * @(#)SolverCached.java 1.1 2026/01/14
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

import data.eventinterfaces.ObservableList;
import data.eventinterfaces.ReadOnlyObservableList;
import tracking.computation.LiveSatelliteTrackingModule;
import tracking.OverpassEvent;

/**
 * A caching wrapper for {@link Solver} implementations that maintains an
 * automatically updated cache of scheduling solutions.
 * <p>
 * This solver delegates the actual scheduling computation to an underlying
 * solver while providing two key enhancements:
 * <ul>
 * <li><strong>Caching:</strong> Solutions are stored and can be retrieved
 * without recomputation, improving performance for repeated queries</li>
 * <li><strong>Automatic updates:</strong> The cache is automatically refreshed
 * whenever new overpass events are discovered by the tracking module</li>
 * </ul>
 * <p>
 * This class implements both {@link Solver} and {@link SolverSelfManaged},
 * making it suitable for use in real-time scheduling systems where the schedule
 * must stay current as new satellite passes are computed.
 * <h2>Automatic Cache Management</h2> The cache is maintained through a
 * subscription to the {@link LiveSatelliteTrackingModule}. When the tracking
 * module discovers new overpass opportunities:
 * <ol>
 * <li>The module triggers a notification with the updated overpass events</li>
 * <li>The cached solver automatically invokes the underlying solver with the
 * new events</li>
 * <li>The cache is completely replaced with the freshly computed schedule</li>
 * <li>Observers of the cache are notified of the change</li>
 * </ol>
 * <h2>Usage Example</h2>
 * 
 * <pre>{@code
 * Solver coreSolver = new SolverSmoothBrain(propagator);
 * LiveSatelliteTrackingModule tracker = propagator.getComputeModule();
 * 
 * SolverCached cachedSolver = new SolverCached(coreSolver, tracker);
 * 
 * // Get the current solution (from cache)
 * ReadOnlyObservableList<SolvedTimeWindowOverlap> schedule = cachedSolver.getSolution();
 * 
 * // Cache updates automatically when tracker finds new passes
 * schedule.subscribe(new ArrayEvent<>() {
 *     public void onAnyChange() { System.out.println("Schedule updated!"); }
 * });
 * }</pre>
 * 
 * @see Solver
 * @see SolverSelfManaged
 * @see LiveSatelliteTrackingModule
 * @see SolvedTimeWindowOverlap
 * 
 * @version 1.1 14th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class SolverCached implements Solver, SolverSelfManaged {

    private ObservableList<SolvedTimeWindowOverlap> cache = new ObservableList<>();
    private final Solver subSolver;
    private final LiveSatelliteTrackingModule module;

    /**
     * Constructs a caching solver that wraps an existing solver and automatically
     * updates its cache when new overpass events are discovered.
     * <p>
     * Upon construction, this solver:
     * <ol>
     * <li>Subscribes to the tracking module's new overpass notifications</li>
     * <li>Performs an initial evaluation using all currently known overpass
     * events</li>
     * <li>Populates the cache with the initial schedule</li>
     * </ol>
     * <p>
     * After construction, the cache will be automatically updated whenever the
     * tracking module discovers new satellite passes or visibility windows.
     * 
     * @param subSolver the underlying solver that performs the actual scheduling
     *                  computation; must not be {@code null}
     * @param module    the live satellite tracking module that monitors for new
     *                  overpass opportunities and triggers cache updates; must not
     *                  be {@code null}
     * @throws NullPointerException if either {@code subSolver} or {@code module} is
     *                              {@code null}
     */
    public SolverCached(Solver subSolver, LiveSatelliteTrackingModule module) {
        this.subSolver = subSolver;
        this.module = module;

        // update our cache every time an event happens
        this.module.subscribeOnNewOverpassFound(
            eventList -> cache.overrideValues(this.subSolver.evaluate(eventList)));
        this.subSolver.evaluate(this.module.collectOverpassEvents());
    }

    // Getters

    /**
     * Returns an observable view of the cached scheduling solution.
     * <p>
     * The returned list provides real-time access to the current schedule and
     * allows observers to be notified when the cache is updated with a new
     * solution. This is the primary method for accessing the solver's results in a
     * {@link SolverSelfManaged} context.
     * 
     * @return a read-only observable list of the cached time window solutions,
     *         ordered chronologically; never {@code null}, but may be empty if no
     *         overpass events have been processed yet
     */
    @Override
    public ReadOnlyObservableList<SolvedTimeWindowOverlap> getSolution() { return cache; }

    /**
     * Returns the cached scheduling solution without recomputation.
     * <p>
     * This method implements the {@link Solver#evaluate(List)} interface but does
     * not actually use the provided events parameter. Instead, it returns the
     * current cached solution, which is automatically maintained by the tracking
     * module subscription.
     * <p>
     * <strong>Note:</strong> Unlike a typical {@link Solver} implementation, this
     * method does not perform any computation based on the input events. The cache
     * is only updated through the automatic subscription mechanism, not through
     * explicit calls to this method.
     * 
     * @param events the overpass events parameter (ignored in this implementation)
     * @return the current cached solution as a list; never {@code null}, but may be
     *         empty if no solution has been computed yet
     */
    @Override
    public List<SolvedTimeWindowOverlap> evaluate(List<OverpassEvent> events) { return cache; }
}
