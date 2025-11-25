/*
 * @(#)SolverCached.java 1.0 2025/11/23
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

import data.eventinterfaces.ReadOnlyObservableList;
import data.eventinterfaces.ObservableList;
import tracking.computation.LiveSatelliteTrackingModule;
import tracking.OverpassEvent;

/**
 * Class caching overlapping overpasses and forwarding them to another solver.
 *
 * @version 1.0 24 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class SolverCached implements Solver, SolverSelfManaged {
    private ObservableList<SolvedTimeWindowOverlap> cache = new ObservableList<>();
    private final Solver subSolver;
    private final LiveSatelliteTrackingModule module;

    /**
     * Constructs a solver with cache.
     * 
     * @param subSolver The solver which is wrapped with cache functionality
     * @param module    Live satellite / session tracker, notifier for new
     *                  overpasses
     */
    public SolverCached(Solver subSolver, LiveSatelliteTrackingModule module) {
        this.subSolver = subSolver;
        this.module = module;

        // update our cache every time an event happens
        this.module.subscribeOnNewOverpassFound(
            event -> cache.overrideValues(this.subSolver.evaluate(event)));
        this.subSolver.evaluate(this.module.collectOverpassEvents());
    }

    // Getters
    @Override
    public ReadOnlyObservableList<SolvedTimeWindowOverlap> getSolution() { return cache; }

    @Override
    public List<SolvedTimeWindowOverlap> evaluate(List<OverpassEvent> events) { return cache; }
}
