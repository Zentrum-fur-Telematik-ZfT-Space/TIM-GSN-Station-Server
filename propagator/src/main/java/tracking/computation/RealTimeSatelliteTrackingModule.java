/*
 * @(#)RealTimeSatelliteTrackingModule.java 1.0 2025/11/20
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
import org.orekit.propagation.analytical.tle.TLE;
import org.orekit.propagation.analytical.tle.TLEPropagator;
import org.orekit.time.AbsoluteDate;

import tracking.OverpassEvent;
import utility.config.Config;
import utility.debug.DebugLogger;

/**
 * Class for controlling (Orekit) propagation of satellites. In detail, it does:
 * - initiates propagation into past/future - also contains fun called within
 * EventHandler (SatelliteTracker) fun - initiates propagation when offset
 * changed - simulate fun is frequently called within propagate() Thread of SSA
 * Propagator - subscribers: are SolverSmoothBrain instances which organize all
 * overpass time windows slots
 *
 * @version 1.0 20 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class RealTimeSatelliteTrackingModule extends LiveSatelliteTrackingModule {

    private long lastOffset;

    private enum State {
        NORMAL_PROPAGATION, BACKWARD_SEARCH, FORWARD_SEARCH
    }

    private State state;
    private AbsoluteDate lastSimulationStart;

    /**
     * Constructor of this class.
     * 
     * @param propagationRate horizon of the propagation/simulation
     */
    public RealTimeSatelliteTrackingModule(long propagationRate) { super(propagationRate); }

    /**
     * Simulates from provided point in time for full propagation horizon while
     * making sure everything is set up.
     * 
     * @param start start point of the simulation
     * @return number of successful simulations of individual propagators
     */
    @Override
    public int simulateInitial(AbsoluteDate start) {
        trackTimeChanges();
        return simulate(start);
    }

    /**
     * Simulate a certain timeframe based on the propagation rate.
     * 
     * @param start the start point for the simulation
     * @return number of successful simulations of individual propagators
     */
    @Override
    public int simulate(AbsoluteDate start) {
        activeComputation = true;
        int simulationCount = 0;
        lastSimulationStart = start;
        lastSimulationEnd = start.shiftedBy(propagationRate);

        boolean didTimeOffsetChange = (trackTimeChanges() != 0);
        if (didTimeOffsetChange && events.hasAnyData())
            DebugLogger.printLogString("Timechange detected, Propagation data is discarded");

        DebugLogger.printTraceString("Sim start: " + lastSimulationStart + " end: "
            + lastSimulationEnd + " for propagating a window of " + propagationRate + " seconds.");
        for (TLEPropagator propagator : tracker.getPropagators()) {

            // check if we know a current overpass for our propagator
            TLE tle = propagator.getTLE();
            OverpassEvent event = events.get(tle);
            if (event != null) {

                // We don't want to recalculate overpasses that we already know
                AbsoluteDate leave = event.getLeaveState().getDate();
                boolean eventIsRelevant = leave.isAfter(lastSimulationStart);

                // but if the overpass is in the past, or the timeoffset has changed, we need to
                // look for new ones
                if (eventIsRelevant && !didTimeOffsetChange)
                    continue;
                events.clear(tle);
            }

            // add the event detectors, do the calculation and remove them afterwards
            // we only want them here, since they mess with the other calculations
            propagate(propagator, State.NORMAL_PROPAGATION, lastSimulationStart, lastSimulationEnd);
            simulationCount++;

            event = events.get(tle);
            if (event != null) {

                if (!event.hasEnterState()) {
                    AbsoluteDate oneHourAgo = lastSimulationStart.shiftedBy(-60D * 60D);
                    propagate(propagator, State.BACKWARD_SEARCH, lastSimulationStart, oneHourAgo);
                    if (!event.hasEnterState())
                        event.setEnterState(propagator.propagate(oneHourAgo));
                }

                if (!event.hasLeaveState()) {
                    AbsoluteDate oneHourLater = lastSimulationEnd.shiftedBy(60D * 60D);
                    propagate(propagator, State.FORWARD_SEARCH, lastSimulationEnd, oneHourLater);
                    if (!event.hasLeaveState())
                        events.clear(tle);
                }
            }
        }

        activeComputation = false;
        if (simulationCount > 0)
            subscriber.forEach(handler -> handler.handleEvent(collectOverpassEvents()));
        else
            DebugLogger.printLogString("Simulation count is " + simulationCount);
        return simulationCount;
    }

    /**
     * Adds the FOV event detector to the TLEPropagator, propagates based on
     * propagation horizon while handling detected events and clears detectors
     * afterwards.
     * 
     * @param propagator tle based propagator
     * @param state      description of the propagation state
     * @param start      the start point for the simulation
     * @param end        end point of the simulation
     */
    private void propagate(TLEPropagator propagator, State state, AbsoluteDate start,
        AbsoluteDate end) {
        this.state = state;
        activeTLE = propagator.getTLE(); // storing currently used tle
        propagator.addEventDetector(tracker.getFactory().fovDetector);
        propagator.propagate(start, end);
        propagator.clearEventsDetectors();
    }

    /**
     * Event handler function when field of view event has been detected. This type
     * of event is automatically triggered by Orekit when a satellite comes into or
     * leaves the field of view of a ground station.
     * 
     * @param state    Orekit's description of a satellite state
     * @param entering flag indication wether the satellite is entering (raising
     *                 edge) the FOV
     * @return Action indicating to the propagator how to proceed
     */
    @Override
    public Action handleFOVEvent(SpacecraftState state, boolean entering) {
        switch (this.state) {
        case NORMAL_PROPAGATION:
            return handleDefaultPropagationEvent(state, entering);
        case BACKWARD_SEARCH:
            return handleBackwardSearchEvent(state, entering);
        case FORWARD_SEARCH:
            return handleForwardSearchEvent(state, entering);
        default:
            return Action.STOP;
        }
    }

    /**
     * FOV event handler function for normal propagation mode.
     * 
     * @param state    Orekit's description of a satellite's state
     * @param entering flag indication wether the satellite is entering (rising
     *                 edge) the FOV
     * @return Action indicating to the propagator how to proceed
     */
    private Action handleDefaultPropagationEvent(SpacecraftState state, boolean entering) {
        if (entering) {
            // check if there is an already existing overpass event for this satellite
            if (events.get(activeTLE) != null) {
                DebugLogger.printWarnString(
                    activeTLE.getSatelliteNumber() + ": Collision, two overpassEvents");
            }

            // register the event
            events.set(activeTLE, new OverpassEvent(activeTLE, state, null));
            return Action.CONTINUE;
        }
        else {
            // check if we already have an overpass event, we can now finalize
            OverpassEvent event = events.get(activeTLE);
            if (event == null) {
                events.set(activeTLE, new OverpassEvent(activeTLE, null, state));
                DebugLogger
                    .printTraceString(activeTLE.getSatelliteNumber() + ": Half assed event!");
                return Action.STOP;
            }

            // finalize the event and invoke subscriber
            event.setLeaveState(state);
            return Action.STOP;
        }
    }

    /**
     * FOV event handler function finding leave state for leaving satellites
     * (falling edge).
     * 
     * @param state    Orekit's description of a satellite's state
     * @param entering flag indication wether the satellite is entering (rising
     *                 edge) the FOV
     * @return Action indicating to the propagator how to proceed
     */
    private Action handleForwardSearchEvent(SpacecraftState state, boolean entering) {
        if (!entering) {
            OverpassEvent searchedEvent = events.get(activeTLE);
            if (searchedEvent != null) {
                searchedEvent.setLeaveState(state);
                return Action.STOP;
            }
        }
        return Action.CONTINUE;
    }

    /**
     * FOV event handler function finding enter state for entering satellites
     * (rising edge).
     * 
     * @param state    Orekit's description of a satellite's state
     * @param entering flag indication wether the satellite is entering (rising
     *                 edge) the FOV
     * @return Action indicating to the propagator how to proceed
     */
    private Action handleBackwardSearchEvent(SpacecraftState state, boolean entering) {
        if (entering) {
            OverpassEvent searchedEvent = events.get(activeTLE);
            if (searchedEvent != null) {
                searchedEvent.setEnterState(state);
                return Action.STOP;
            }
        }
        return Action.CONTINUE;
    }

    /**
     * Gets configurable time offset and shifts it by this amount. Also recognizes
     * if offset has changed.
     * 
     * @return difference to previously configured offset
     */
    private long trackTimeChanges() {
        long currentOffset = Config.get().getGsnSystem().getTimingOffset();
        long delta = currentOffset - lastOffset;
        lastOffset = currentOffset;
        if (delta != 0)
            DebugLogger.printTraceString("Shifted time by " + delta + " secundos");
        return delta;
    }

    // Getters
    public AbsoluteDate getLastSimulationStart() { return lastSimulationStart; }
}
