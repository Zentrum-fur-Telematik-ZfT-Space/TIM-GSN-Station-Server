/*
 * @(#)BatchSatelliteTrackingModule.java 1.1 2026/01/13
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

import org.orekit.propagation.analytical.tle.TLE;
import org.orekit.propagation.analytical.tle.TLEPropagator;
import org.orekit.propagation.events.EventDetector;
import org.orekit.propagation.SpacecraftState;
import org.orekit.time.AbsoluteDate;

import tracking.OverpassEvent;

/**
 * Batch satellite tracking module for simulating satellite overpasses over
 * specified time periods.
 * <p>
 * This module extends {@link SatelliteTrackingModule} to provide batch
 * propagation capabilities, allowing simulation of satellite trajectories over
 * custom time ranges rather than real-time tracking. It detects and records
 * field of view (FOV) events when satellites enter or leave the ground
 * station's observable area.
 * </p>
 * <p>
 * The module maintains a stack of detected overpass events and can simulate:
 * <ul>
 * <li>Single satellite trajectories by NORAD ID or TLE</li>
 * <li>All known satellites in the tracker's registry</li>
 * </ul>
 * </p>
 * <p>
 * <b>Usage Pattern:</b> Each simulation call clears previous results, so event
 * data should be retrieved immediately after simulation completes.
 * </p>
 * 
 * @see SatelliteTrackingModule
 * @see OverpassEvent
 * @see TLEPropagator
 * 
 * @version 1.1 13th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class BatchSatelliteTrackingModule extends SatelliteTrackingModule {

    /**
     * Stack containing all detected overpass events from the most recent simulation
     */
    private List<OverpassEvent> eventStack = new LinkedList<>();

    /**
     * The currently active overpass event being constructed during simulation.
     * Becomes null once the event is finalized and added to the event stack.
     */
    private OverpassEvent currentEvent;

    /**
     * Creates a new batch satellite tracking module.
     * <p>
     * Uses the default implicit constructor. The module must be properly
     * initialized with a satellite tracker before use.
     * </p>
     */
    public BatchSatelliteTrackingModule() {
        // Makes use of default, implicit constructor
    }

    /**
     * Simulates future overpasses for a specific satellite identified by NORAD ID.
     * <p>
     * This method clears any previously calculated data before performing the
     * simulation. The propagator for the specified satellite is retrieved from the
     * tracker and used to calculate its trajectory over the given time period.
     * </p>
     * 
     * @param start   start point of the simulation (absolute time reference)
     * @param end     end point of the simulation (absolute time reference)
     * @param noradID unique NORAD catalog number identifying the satellite to
     *                simulate
     * @return the overpass event currently in progress at the end time, or
     *         {@code null} if no overpass is occurring at that moment
     * @throws IllegalArgumentException if no propagator exists for the given NORAD
     *                                  ID
     * @see #simulate(AbsoluteDate, AbsoluteDate, TLE)
     */
    public OverpassEvent simulate(AbsoluteDate start, AbsoluteDate end, int noradID) {
        clearPastData();
        return simulate(start, end, tracker.getPropagator(noradID));
    }

    /**
     * Simulates future overpasses for a specific satellite identified by its TLE.
     * <p>
     * This method clears any previously calculated data before performing the
     * simulation. A propagator is created from the provided TLE and used to
     * calculate the satellite's trajectory over the given time period.
     * </p>
     * 
     * @param start  start point of the simulation (absolute time reference)
     * @param end    end point of the simulation (absolute time reference)
     * @param target Two Line Element (TLE) set specifying the satellite to be
     *               propagated
     * @return the overpass event currently in progress at the end time, or
     *         {@code null} if no overpass is occurring at that moment
     * @see #simulate(AbsoluteDate, AbsoluteDate, int)
     */
    public OverpassEvent simulate(AbsoluteDate start, AbsoluteDate end, TLE target) {
        clearPastData();
        return simulate(start, end, tracker.getPropagator(target));
    }

    /**
     * Simulates future overpasses for all known satellites in the tracker's
     * registry.
     * <p>
     * This method clears any previously calculated data before performing the
     * simulation. Each satellite in the registry is propagated over the specified
     * time period, and all detected FOV events are collected and returned.
     * </p>
     * <p>
     * <b>Performance Note:</b> This method propagates all satellites sequentially,
     * which may be time-consuming for large satellite catalogs or long time
     * periods.
     * </p>
     * 
     * @param start start point of the simulation (absolute time reference)
     * @param end   end point of the simulation (absolute time reference)
     * @return list of all detected overpass events across all satellites, ordered
     *         by detection time; empty list if no events occurred
     */
    public List<OverpassEvent> simulate(AbsoluteDate start, AbsoluteDate end) {
        clearPastData();
        for (TLEPropagator propagator : tracker.getPropagators()) {
            simulate(start, end, propagator);
        }
        return eventStack;
    }

    /**
     * Clears all previously calculated simulation data.
     * <p>
     * This utility method resets the module's state by:
     * <ul>
     * <li>Clearing the event stack of all recorded overpass events</li>
     * <li>Resetting the current event being processed</li>
     * <li>Clearing the active TLE reference</li>
     * </ul>
     * </p>
     * <p>
     * Called automatically at the start of each simulation to ensure clean state.
     * </p>
     */
    private void clearPastData() {
        eventStack.clear();
        currentEvent = null;
        activeTLE = null;
    }

    /**
     * Performs the core propagation simulation for a single satellite over a
     * specified timeframe.
     * <p>
     * This private method handles the actual propagation mechanics:
     * <ol>
     * <li>Activates computation mode</li>
     * <li>Attaches the FOV event detector to the propagator</li>
     * <li>Propagates the satellite from start to end time</li>
     * <li>Removes event detectors to avoid interference with other
     * calculations</li>
     * <li>Finalizes any in-progress event by computing enter/leave states if
     * missing</li>
     * </ol>
     * </p>
     * <p>
     * Event detectors are added and removed around propagation to ensure they only
     * affect this specific calculation and don't interfere with other modules.
     * </p>
     * 
     * @param start      start point for the simulation (absolute time reference)
     * @param end        end point of the simulation (absolute time reference)
     * @param propagator Orekit's TLEPropagator configured for the target satellite
     * @return the overpass event currently in progress at the end time, or
     *         {@code null} if no overpass is occurring; note that completed events
     *         are added to {@code eventStack} rather than returned
     */
    private OverpassEvent simulate(AbsoluteDate start, AbsoluteDate end, TLEPropagator propagator) {
        activeComputation = true;

        // add the event detectors, do the calculation and remove them afterwards
        // we only want them here, since they mess with the other calculations
        activeTLE = propagator.getTLE();
        EventDetector freshDetector = tracker.getFactory().createElevationFovDetector(tracker);
        propagator.addEventDetector(freshDetector);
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
     * Handles field of view (FOV) events detected during satellite propagation.
     * <p>
     * This callback method is automatically invoked by Orekit's event detection
     * system when a satellite enters or exits the ground station's field of view.
     * The method:
     * <ul>
     * <li><b>On entry:</b> Creates a new {@code OverpassEvent} with the enter
     * state</li>
     * <li><b>On exit:</b> Finalizes the current event with the leave state and adds
     * it to the event stack</li>
     * </ul>
     * </p>
     * <p>
     * <b>State Management:</b> Exit events are skipped if there is no corresponding
     * entry event (i.e., if {@code currentEvent} is null), which can occur if the
     * satellite was already in the FOV at simulation start.
     * </p>
     * 
     * @param state    Orekit's description of the satellite state at the moment of
     *                 FOV crossing, including position, velocity, and time
     * @param entering flag indicating whether the satellite is entering
     *                 ({@code true}) or leaving ({@code false}) the field of view
     * @return {@code Action.CONTINUE} to instruct the propagator to continue with
     *         the simulation after handling this event
     * @see Action
     * @see SpacecraftState
     */
    @Override
    public Action handleFOVEvent(SpacecraftState state, boolean entering) {

        if (entering) {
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
