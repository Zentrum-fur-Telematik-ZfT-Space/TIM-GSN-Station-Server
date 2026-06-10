/*
 * @(#)ControllerStatusSub.java 1.0 2025/11/17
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
package webserver;

import java.util.List;

import org.orekit.propagation.SpacecraftState;
import org.orekit.time.AbsoluteDate;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import core.Propagator;
import core.Scheduler;
import data.registry.RegistryDataExtractable;
import data.session.SessionDataExtractable;
import scheduling.SolvedTimeWindow;
import tracking.computation.SatelliteTracker;
import tracking.OverpassEvent;
import utility.data.FrequencyData;
import utility.SatelliteUtility;

/**
 * Specifies handler routine for GET requests to http endpoint.
 *
 * @version 1.0 17 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
@RestController
public class ControllerStatusSub {

    private final RegistryDataExtractable registry;
    private final Propagator propagator;
    private final Scheduler scheduler;

    /**
     * Constructor of this class.
     * 
     * @param registry   data class storing all available sessions
     * @param propagator SSA component calculating antenna pointings as well as
     *                   overpass data
     * @param scheduler  SSA component storing scheduled/active overpass windows
     */
    public ControllerStatusSub(RegistryDataExtractable registry, Propagator propagator,
        Scheduler scheduler) {
        this.registry = registry;
        this.propagator = propagator;
        this.scheduler = scheduler;
    }

    /**
     * Class simply holding data about the satellite and its related link while
     * providing: 1. private, final field for each piece of data, 2. getter for each
     * field, 3. public constructor with a corresponding argument for each field, 4.
     * equals method that returns true for objects of the same class when all fields
     * match 5. hashCode method that returns the same value when all fields match
     * and 6. toString method that includes the name of the class and the name of
     * each field and its corresponding value.
     */
    private record State(SpacecraftState position, SessionDataExtractable session,
        FrequencyData info) {
    }

    /**
     * Handles {@code GET} requests for the specified http endpoint. It provides
     * information about registered satellites (position, orbit, ...), their
     * associated session (tle, transmission power, ...) as well as their link data
     * (transmission frequency, doppler, ...) to requesting clients.
     * 
     * @return array of States
     */
    @GetMapping("/status/satellites") @CrossOrigin
    public State[] getSatellites() {
        AbsoluteDate now = SatelliteUtility.now();
        SatelliteTracker tracker = propagator.getSatelliteTracker();
        return tracker.getTLEs().stream()
            .map(tle -> {
                int noradID = tle.getSatelliteNumber();
                SpacecraftState state = tracker.calculateCurrentState(noradID);
                SessionDataExtractable session = registry.getSession(noradID);
                FrequencyData info = new FrequencyData(tracker, session, now);
                return new State(state, session, info);
            })
            .toArray(State[]::new);
    }

    /**
     * Handles {@code GET} requests for the specified http endpoint. A client can
     * learn about all known, abcoming overpass events of all known satellites for
     * this ground station.
     * 
     * @return list of all known overpass events
     */
    @GetMapping("/status/overpasses") @CrossOrigin
    public List<OverpassEvent> getOverpasses() {
        return propagator.getComputeModule().collectOverpassEvents();
    }

    /**
     * Handles {@code GET} requests for the specified http endpoint. A client can
     * request all scheduled overpass windows of all known satellites , which will
     * be tracked at this ground station. The scheduled solutions consider
     * priorities in case of multiple overpasses at the same time.
     * 
     * @return array of all scheduled overpass windows
     */
    @GetMapping("/status/scheduling") @CrossOrigin
    public SolvedTimeWindow[] getSchedule() {
        return scheduler.getAllSolutions().stream().toArray(SolvedTimeWindow[]::new);
    }
}
