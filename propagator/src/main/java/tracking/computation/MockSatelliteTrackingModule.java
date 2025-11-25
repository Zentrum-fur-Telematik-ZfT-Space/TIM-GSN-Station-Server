/*
 * @(#)MockSatelliteTrackingModule.java 1.0 2025/11/20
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
package tracking.computation;

import org.hipparchus.ode.events.Action;

import org.orekit.propagation.SpacecraftState;
import org.orekit.propagation.analytical.tle.TLEPropagator;
import org.orekit.time.AbsoluteDate;

import tracking.OverpassEvent;
import utility.debug.DebugLogger;

/**
 * Class for propagation when ground station is put into test mode.
 *
 * @version 1.0 20 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class MockSatelliteTrackingModule extends LiveSatelliteTrackingModule {

    /**
     * Constructor of this class.
     * 
     * @param propagationRate horizon of the propagation
     */
    public MockSatelliteTrackingModule(long propagationRate) { super(propagationRate); }

    /**
     * Simulates for one propagation step while making sure everything is set up.
     * 
     * @param start start point of the simulation
     * @return number of successful simulations of individual propagators
     */
    @Override
    public int simulateInitial(AbsoluteDate start) { return simulate(start); }

    /**
     * Does the one time propagation for all available tle propagators for the
     * duration of _propagationRate (usually one day)
     */

    /**
     * Simulates one time propagation for all available tle propagators based on the
     * propagation rate.
     * 
     * @param start start point of the simulation
     * @return number of successful simulations of individual propagators
     */
    @Override
    public int simulate(AbsoluteDate start) {
        activeComputation = true;
        int simulationCount = 0;
        AbsoluteDate end = start.shiftedBy(propagationRate);
        lastSimulationEnd = end;
        boolean setEvent = false;

        for (TLEPropagator propagator : tracker.getPropagators()) {
            simulationCount++;
            activeTLE = propagator.getTLE();
            OverpassEvent existingEvent = events.get(activeTLE);
            if (existingEvent == null) {
                SpacecraftState startState = propagator.propagate(start);
                SpacecraftState endState = propagator.propagate(start, end);
                OverpassEvent event = new OverpassEvent(activeTLE, startState, endState);
                events.set(activeTLE, event);
                setEvent = true;
                DebugLogger.printLogString("Overpass event was set.");
            }
        }
        activeComputation = false;
        if (simulationCount > 0 && setEvent)
            subscriber.forEach(handler -> handler.handleEvent(collectOverpassEvents()));
        return simulationCount;
    }

    /**
     * Event handler function when field of view event has been detected. This type
     * of event is automatically triggered by Orekit if a satellite comes into or
     * leaves the field of view of a ground station. Since a geostationary satellite
     * is always selected in test mode, this function should not be triggered at
     * all.
     * 
     * @param state    Orekit's description of a satellite state
     * @param entering flag indication wether the satellite is entering the FOV
     * @return Action indicating to the propagator how to proceed
     */
    @Override
    public Action handleFOVEvent(SpacecraftState state, boolean entering) {

        if (entering) {
            DebugLogger.printLogString("We are within an entering state -> all good!");
            return Action.CONTINUE;
        }

        DebugLogger.printLogString("We are within a leaving state -> all good!");
        return Action.CONTINUE;
    }
}
