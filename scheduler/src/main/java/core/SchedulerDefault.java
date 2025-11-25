/*
 * @(#)SchedulerDefault.java 1.0 2025/11/23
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
 * Class sub-classing SchedulerRealTime, which reflects the basic/default kind
 * of scheduler one wants to run for normal operation/scheduling.
 *
 * @version 1.0 24 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class SchedulerDefault extends SchedulerRealTime {

    /**
     * Constructs the default schedulder instance, consisting of a cached overpass
     * window solver, the basic smooth-brain scheduling algorithm and a propagator
     * 
     * @param propagator The propagator instance to be used to compute the overpass
     *                   windows
     * @param registry   The registry instance to be used, containing the session
     *                   information fetched
     */
    public SchedulerDefault(Propagator propagator, RegistryDataExtractable registry) {
        super(new SolverCached(new SolverSmoothBrain(propagator), propagator.getComputeModule()),
            registry);
    }
}
