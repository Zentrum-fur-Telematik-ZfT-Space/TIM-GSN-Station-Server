/*
 * @(#)MockSatelliteTrackingModule.java 1.1 2026/01/13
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

import java.util.ArrayList;
import java.util.List;

import org.hipparchus.ode.events.Action;
import org.orekit.propagation.analytical.tle.TLE;
import org.orekit.propagation.analytical.tle.TLEPropagator;
import org.orekit.propagation.SpacecraftState;
import org.orekit.time.AbsoluteDate;

import data.session.SessionTestMode;
import tracking.OverpassEvent;
import utility.debug.DebugLogger;

/**
 * Mock satellite tracking module for testing and simulation purposes.
 * <p>
 * This module extends {@link LiveSatelliteTrackingModule} to provide simplified
 * tracking behavior suitable for testing scenarios. Unlike real-time tracking
 * modules that detect actual field of view (FOV) events, the mock module
 * creates synthetic overpass events spanning the entire propagation period for
 * each satellite.
 * </p>
 * <p>
 * <b>Key Characteristics:</b>
 * <ul>
 * <li>Creates full-duration overpass events from start to end of propagation
 * window</li>
 * <li>Does not rely on FOV event detection (satellites are treated as always
 * visible)</li>
 * <li>Suitable for testing with geostationary satellites that remain
 * continuously visible</li>
 * <li>Propagates satellites only once rather than maintaining a rolling
 * window</li>
 * <li>Notifies subscribers of all synthetic events after each simulation</li>
 * </ul>
 * </p>
 * <p>
 * <b>Typical Use Case:</b> Testing ground station tracking systems with
 * predictable satellite behavior without requiring complex orbital mechanics or
 * actual satellite visibility calculations. The default propagation rate in
 * test mode is typically 24 hours (86400 seconds).
 * </p>
 * 
 * @see LiveSatelliteTrackingModule
 * @see RealTimeSatelliteTrackingModule
 * @see OverpassEvent
 * @see SessionTestMode
 * @version 1.1 30th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class MockSatelliteTrackingModule extends LiveSatelliteTrackingModule {

    /**
     * Constructs a new mock satellite tracking module with the specified
     * propagation horizon.
     * <p>
     * The propagation rate defines the duration of synthetic overpass events
     * created for each satellite. In typical test configurations, this is set to
     * 86400 seconds (24 hours) to simulate a full day of satellite visibility.
     * </p>
     * 
     * @param propagationRate the time horizon of the propagation in seconds;
     *                        determines the duration of each synthetic overpass
     *                        event. Must be positive. Common test value is 86400
     *                        (one day)
     */
    public MockSatelliteTrackingModule(long propagationRate) { super(propagationRate); }

    /**
     * Performs the initial simulation setup by delegating to the standard
     * simulation method.
     * <p>
     * Unlike real-time tracking modules that may have different initialization
     * behavior, the mock module treats initial simulation identically to subsequent
     * simulations. Both create synthetic overpass events spanning the full
     * propagation period.
     * </p>
     * <p>
     * This method is called once after module initialization to establish the
     * baseline set of overpass events before any periodic updates begin.
     * </p>
     * 
     * @param start the absolute starting time for the initial simulation; typically
     *              the current system time when the test begins
     * @return the number of satellites successfully simulated; equal to the total
     *         number of satellites in the tracker unless propagation errors occur
     * @see #simulate(AbsoluteDate)
     */
    @Override
    public int simulateInitial(AbsoluteDate start) { return simulate(start); }

    /**
     * Performs a one-time propagation for all available satellites, creating
     * synthetic overpass events.
     * <p>
     * This method implements the core mock tracking behavior by:
     * <ol>
     * <li>Calculating satellite states at the start and end of the propagation
     * window</li>
     * <li>Creating synthetic {@link OverpassEvent} objects spanning the entire
     * window</li>
     * <li>Storing events only if they don't already exist for a satellite</li>
     * <li>Notifying all registered subscribers with the complete set of overpass
     * events</li>
     * </ol>
     * </p>
     * <p>
     * <b>Mock Behavior:</b> Unlike real tracking modules that detect actual FOV
     * crossing events, this module treats all satellites as continuously visible
     * throughout the propagation period. Each overpass event starts at the
     * simulation start time and ends at start + propagationRate.
     * </p>
     * <p>
     * <b>Event Creation:</b> Overpass events are created only if one doesn't
     * already exist for a satellite's TLE. This prevents duplicate events and
     * maintains idempotent behavior across multiple simulation calls.
     * </p>
     * <p>
     * <b>Thread Safety:</b> Sets {@code activeComputation} flag to indicate
     * simulation is in progress, which may be used by other components to
     * coordinate access.
     * </p>
     * 
     * @param start the absolute starting time for the propagation cycle; the
     *              beginning of the synthetic overpass event window
     * @return the number of satellites successfully simulated/propagated; typically
     *         equals the total number of satellites unless propagation errors occur
     * @see #simulateInitial(AbsoluteDate)
     * @see OverpassEvent
     */
    @Override
    public int simulate(AbsoluteDate start) {
        activeComputation = true;
        tracker.setActiveModule(this);
        int simulationCount = 0;
        int numOfEventsCreated = 0;

        DebugLogger.printLogString("MockSatelliteTrackingModule: Simulating from " + start);
        AbsoluteDate end = start.shiftedBy(propagationHorizonSeconds);
        lastSimulationEnd = end;

        // Cleanup old events to prevent unbounded memory growth
        cleanupOldMockEvents(start);

        for (TLEPropagator propagator : tracker.getPropagators()) {
            activeTLE = propagator.getTLE();
            List<OverpassEvent> existingEventList = events.get(activeTLE);

            // first check if first propagation, second check if clearing of events happened
            if (existingEventList == null || existingEventList.isEmpty()) {
                simulationCount++;
                SpacecraftState startState = propagator.propagate(start);
                SpacecraftState endState = propagator.propagate(start, end);
                OverpassEvent event = new OverpassEvent(activeTLE, startState, endState);
                existingEventList = new ArrayList<>();
                existingEventList.add(event);
                events.set(activeTLE, existingEventList);
                numOfEventsCreated++;
                DebugLogger.printLogString("Overpass event was set.");
                DebugLogger.printLogString(
                    "MockSatelliteTrackingModule: Created mock overpass event from " +
                        start + " to " + end +
                        " (duration: " + propagationHorizonSeconds + " seconds, " +
                        "total events: " + numOfEventsCreated + ")");
            }
        }

        activeComputation = false;
        tracker.setActiveModule(null);
        List<OverpassEvent> allEvents = collectOverpassEvents();

        if (simulationCount > 0 && !subscriber.isEmpty()) {
            subscriber.forEach(handler -> handler.handleEvent(allEvents));
            DebugLogger.printLogString(
                "MockSatelliteTrackingModule: Notified " + subscriber.size() +
                " subscriber(s) with " + allEvents.size() + " event(s)");
        }

        return simulationCount;
    }

    /**
     * Handles field of view (FOV) events detected during satellite propagation.
     * <p>
     * <b>Mock Behavior Note:</b> In test mode, this handler should rarely or never
     * be invoked because:
     * <ul>
     * <li>Mock tracking creates synthetic events without FOV detection</li>
     * <li>Test scenarios typically use geostationary satellites that remain
     * continuously visible</li>
     * <li>FOV event detectors are not actively used in the mock simulation
     * logic</li>
     * </ul>
     * </p>
     * <p>
     * If this method is invoked (which would be unexpected in normal test
     * operation), it simply logs the event for debugging purposes and instructs the
     * propagator to continue. Both entry and exit events are handled identically
     * without creating or modifying overpass events.
     * </p>
     * <p>
     * <b>Debugging:</b> If this handler is called during testing, it may indicate:
     * <ul>
     * <li>FOV event detectors were inadvertently attached to propagators</li>
     * <li>Non-geostationary satellites are being used in test mode</li>
     * <li>The mock module is being used in an unexpected configuration</li>
     * </ul>
     * </p>
     * 
     * @param state    Orekit's description of the satellite state at the FOV
     *                 crossing, including position, velocity, and time
     * @param entering flag indicating whether the satellite is entering
     *                 ({@code true}) or leaving ({@code false}) the field of view
     * @return {@code Action.CONTINUE} to instruct the propagator to continue
     *         simulation; no special action is taken for FOV events in test mode
     * @see Action
     * @see SpacecraftState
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

    /**
     * Cleans up old mock events based on the retention period.
     * <p>
     * Removes synthetic events that ended more than
     * {@link #EVENT_RETENTION_PERIOD_SECONDS} before the current simulation time.
     * This prevents unbounded memory growth during long-running test scenarios
     * while retaining recent events for logging and analysis.
     * </p>
     * <p>
     * The cleanup logic is consistent with real tracking modules, ensuring similar
     * memory management behavior between test and production modes.
     * </p>
     * 
     * @param currentTime the current simulation time used as reference for
     *                    calculating event age
     */
    private void cleanupOldMockEvents(AbsoluteDate currentTime) {
        for (TLE tle : tracker.getTLEs()) {
            List<OverpassEvent> existingEventList = events.get(tle);

            if (existingEventList != null && !existingEventList.isEmpty()) {
                int sizeBefore = existingEventList.size();

                existingEventList.removeIf(event -> event.hasLeaveState() &&
                    currentTime.durationFrom(
                        event.getLeaveState().getDate()) >= 0.0);

                int sizeAfter = existingEventList.size();
                int removed = sizeBefore - sizeAfter;

                if (removed > 0) {
                    DebugLogger.printTraceString(
                        "MockSatelliteTrackingModule: Cleaned up " + removed +
                            " old mock event(s) (retention period: " +
                            0.0 + " seconds)");
                }
            }
        }
    }
}
