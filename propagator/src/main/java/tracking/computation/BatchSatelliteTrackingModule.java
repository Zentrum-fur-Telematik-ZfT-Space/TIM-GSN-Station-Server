/*
 * @(#)BatchSatelliteTrackingModule.java 1.0 2025/11/20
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

import java.util.LinkedList;
import java.util.List;

import org.hipparchus.ode.events.Action;

import org.orekit.propagation.SpacecraftState;
import org.orekit.propagation.analytical.tle.TLE;
import org.orekit.propagation.analytical.tle.TLEPropagator;
import org.orekit.time.AbsoluteDate;

import tracking.OverpassEvent;

/**
 * Class for first propagation into the future identifying at least one half of
 * the OverpassEvent (enter or leave state).
 *
 * @version 1.0 20 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class BatchSatelliteTrackingModule extends SatelliteTrackingModule {

    private List<OverpassEvent> eventStack = new LinkedList<>();
    private OverpassEvent currentEvent;

    /** Makes use of default, implicit constructor. */

    /**
     * Simulates future overpasses by propagating satellite state.
     * 
     * @param start   start point of the simulation
     * @param end     end point of the simulation
     * @param noradID unique identifier of the satellite to simulate
     * @return result of simulation with propagator of specified satellite
     */
    public OverpassEvent simulate(AbsoluteDate start, AbsoluteDate end, int noradID) {
        clearPastData();
        return simulate(start, end, tracker.getPropagator(noradID));
    }

    /**
     * Simulates future overpasses by propagating satellite state.
     * 
     * @param start  start point of the simulation
     * @param end    end point of the simulation
     * @param target Two Line Element (TLE) specifying satellite to be propagated
     * @return result of simulation with propagator of specified satellite
     */
    public OverpassEvent simulate(AbsoluteDate start, AbsoluteDate end, TLE target) {
        clearPastData();
        return simulate(start, end, tracker.getPropagator(target));
    }

    /**
     * Simulates future overpasses by propagating states of all known satellites.
     * 
     * @param start start point of the simulation
     * @param end   end point of the simulation
     * @return list of all detected overpass events
     */
    public List<OverpassEvent> simulate(AbsoluteDate start, AbsoluteDate end) {
        clearPastData();
        for (TLEPropagator propagator : tracker.getPropagators()) {
            simulate(start, end, propagator);
        }
        return eventStack;
    }

    /**
     * Utility function to remove previously calculated data.
     */
    private void clearPastData() {
        eventStack.clear();
        currentEvent = null;
        activeTLE = null;
    }

    /**
     * Simulate a certain timeframe based on the propagation rate.
     * 
     * @param start      start point for the simulation
     * @param end        end point of the simulation
     * @param propagator Orekit's TLEPropagator
     * @return overpass event that is currently happening or null if there is none
     */
    private OverpassEvent simulate(AbsoluteDate start, AbsoluteDate end, TLEPropagator propagator) {
        activeComputation = true;

        // add the event detectors, do the calculation and remove them afterwards
        // we only want them here, since they mess with the other calculations
        activeTLE = propagator.getTLE();
        propagator.addEventDetector(tracker.getFactory().fovDetector);
        propagator.propagate(start, end);
        propagator.clearEventsDetectors();

        if (currentEvent != null) {
            if (!currentEvent.hasEnterState())
                currentEvent.setEnterState(propagator.propagate(start));
            if (!currentEvent.hasLeaveState())
                currentEvent.setLeaveState(propagator.propagate(end));
        }

        activeComputation = false;
        return currentEvent;
    }

    /**
     * Event handler function when field of view event has been detected. This type
     * of event is automatically triggered by Orekit if a satellite comes into or
     * leaves the field of view of a ground station.
     * 
     * @param state   Orekit's description of a satellite state
     * @param leaving flag indication wether the satellite is leaving the FOV
     * @return Action indicating to the propagator how to proceed
     */
    @Override
    public Action handleFOVEvent(SpacecraftState state, boolean leaving) {

        if (leaving) {
            currentEvent = new OverpassEvent(activeTLE, state, null);
        }
        else {
            // skip if we don't have an exit
            if (currentEvent != null) {

                // finalize and register the event
                currentEvent.setLeaveState(state);
                eventStack.add(currentEvent);
                currentEvent = null;
            }
        }
        return Action.CONTINUE;
    }
}
