/*
 * @(#)Solver.java 1.1 2026/01/14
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
 * Defines the contract for scheduling algorithms that resolve time window
 * overlaps and produce optimized session schedules.
 * <p>
 * A {@code Solver} takes a collection of overpass events (representing
 * opportunities for satellite communication or observation) and produces a
 * schedule of time windows that determines which sessions should execute and
 * when. The solver must handle scenarios where multiple sessions have
 * overlapping opportunities during the same time period.
 * <p>
 * Implementations are responsible for:
 * <ul>
 * <li>Identifying time windows where multiple sessions could be scheduled</li>
 * <li>Resolving conflicts based on priorities, constraints, or other
 * criteria</li>
 * <li>Producing a feasible schedule that maximizes system objectives</li>
 * <li>Handling edge cases such as no available sessions or no valid
 * solutions</li>
 * </ul>
 * <h2>Implementation Notes</h2> Solvers may use various scheduling strategies
 * such as:
 * <ul>
 * <li>Priority-based selection (highest priority sessions are scheduled
 * first)</li>
 * <li>Optimization algorithms (maximizing coverage, minimizing gaps)</li>
 * <li>Constraint satisfaction (respecting resource limitations, timing
 * requirements)</li>
 * </ul>
 * <h2>Usage Example</h2>
 * 
 * <pre>{@code
 * Solver solver = new SolverSmoothBrain(propagator);
 * List<OverpassEvent> events = propagator.computeOverpasses();
 * List<SolvedTimeWindowOverlap> schedule = solver.evaluate(events);
 * 
 * for (SolvedTimeWindowOverlap window : schedule) {
 *     System.out.println("Scheduled: " + window.getSession().getName());
 * }
 * }</pre>
 * 
 * @see SolvedTimeWindowOverlap
 * @see OverpassEvent
 * @see SolverSelfManaged
 * 
 * @version 1.1 14th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public interface Solver {

    /**
     * Evaluates a list of overpass events and produces an optimized schedule of
     * resolved time windows.
     * <p>
     * This method analyzes all provided overpass events (which represent
     * acquisition of signal/loss of signal opportunities for ground station passes
     * or satellite visibility windows) and determines which sessions should be
     * scheduled during which time periods. The solver considers factors such as
     * session priorities, overlapping opportunities, and scheduling constraints to
     * produce an optimal or near-optimal schedule.
     * <p>
     * Each returned {@link SolvedTimeWindowOverlap} may contain multiple candidate
     * sessions, with the highest-priority session selected as the active one. This
     * allows the scheduler to dynamically switch sessions if priorities change
     * during execution.
     * <p>
     * The returned schedule is typically ordered chronologically by the start time
     * of each time window, though this may vary by implementation.
     * 
     * @param events a list of overpass events representing all available
     *               opportunities across all sessions; must not be {@code null} but
     *               may be empty
     * @return a list of resolved time windows representing the computed schedule,
     *         ordered chronologically; never {@code null}, but may be empty if no
     *         valid schedule can be produced or if the input is empty
     * @throws NullPointerException if {@code events} is {@code null}
     */
    public List<SolvedTimeWindowOverlap> evaluate(List<OverpassEvent> events);
}
