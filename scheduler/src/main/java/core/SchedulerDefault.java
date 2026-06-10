/*
 * @(#)SchedulerDefault.java 1.1 2026/01/14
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

import data.registry.RegistryDataExtractable;
import scheduling.SolverCached;
import scheduling.SolverSmoothBrain;

/**
 * A default implementation of a real-time scheduler that uses cached overpass
 * window solving with a basic scheduling algorithm.
 * <p>
 * This scheduler combines three key components in a layered architecture:
 * <ul>
 * <li><strong>Core Algorithm:</strong> {@link SolverSmoothBrain} - A simple
 * boundary-based partitioning algorithm that creates time windows from overpass
 * events</li>
 * <li><strong>Caching Layer:</strong> {@link SolverCached} - Wraps the core
 * solver to cache results and automatically update when new overpass events are
 * discovered</li>
 * <li><strong>Real-Time Management:</strong> {@link SchedulerRealTime} -
 * Manages temporal transitions and priority-based session selection in
 * real-time</li>
 * </ul>
 * <p>
 * The "SmoothBrain" algorithm represents a straightforward, basic scheduling
 * approach, with its results cached to avoid redundant computations for
 * identical scenarios. This implementation extends {@link SchedulerRealTime} to
 * provide real-time scheduling capabilities.
 * <h2>Usage Example</h2>
 * 
 * <pre>{@code
 * Propagator propagator = // obtain propagator instance
 * RegistryDataExtractable registry = // obtain registry with session data
 * 
 * Scheduler scheduler = new SchedulerDefault(propagator, registry);
 * }</pre>
 * 
 * @see SchedulerRealTime
 * @see SolverCached
 * @see SolverSmoothBrain
 * @see Propagator
 * 
 * @version 1.1 14th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class SchedulerDefault extends SchedulerRealTime {

    /**
     * Constructs a default scheduler instance with cached overpass window solving.
     * <p>
     * The scheduler is configured with a two-layer solving architecture: the
     * {@link SolverSmoothBrain} provides the core scheduling algorithm, which is
     * then wrapped by {@link SolverCached} to cache results and improve performance
     * for repeated computations with identical parameters.
     * 
     * @param propagator the propagator instance used to compute overpass time
     *                   windows and orbital mechanics; must not be {@code null}
     * @param registry   the registry instance containing session information and
     *                   scheduling constraints; must not be {@code null}
     * @throws NullPointerException if either {@code propagator} or {@code registry}
     *                              is {@code null}
     */
    public SchedulerDefault(Propagator propagator, RegistryDataExtractable registry) {
        super(new SolverCached(new SolverSmoothBrain(propagator), propagator.getComputeModule()),
            registry);
    }
}
