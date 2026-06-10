/*
 * @(#)Propagator.java 1.1 2026/01/30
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

import java.rmi.Remote;

import data.registry.RegistryDataExtractable;
import data.session.SessionDataExtractable;
import data.session.SessionProvider;
import data.session.SessionTestMode;
import tracking.computation.BatchSatelliteTrackingModule;
import tracking.computation.LiveSatelliteTrackingModule;
import tracking.computation.MockSatelliteTrackingModule;
import tracking.computation.RealTimeSatelliteTrackingModule;
import tracking.computation.SatelliteTracker;
import utility.debug.DebugLogger;

/**
 * Core propagator component responsible for continuous satellite tracking and
 * orbit propagation.
 * <p>
 * This class serves as the main SSA (Station Server Application) propagator
 * that monitors and predicts satellite positions for ground station field of
 * view (FOV) events. It manages multiple tracking modules and uses Orekit's
 * TLEPropagator for orbit calculations with customizable event detection
 * capabilities.
 * </p>
 * <p>
 * The propagator operates in two modes:
 * <ul>
 * <li><b>Production mode:</b> Uses real-time tracking with configurable
 * propagation horizons</li>
 * <li><b>Test mode:</b> Uses mock tracking with a fixed 24-hour propagation
 * horizon</li>
 * </ul>
 * </p>
 * <p>
 * Propagation is performed periodically on a separate thread, recalculating
 * satellite trajectories at intervals specified by the simulation interval.
 * </p>
 * 
 * @see SatelliteTracker
 * @see LiveSatelliteTrackingModule
 * @see RegistryDataExtractable
 * 
 * @version 1.1 30th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class Propagator implements SessionProvider, Remote {

    /** Tracker for calculating antenna pointing based on satellite positions */
    private final SatelliteTracker tracker;

    /** Module responsible for live satellite tracking from current time forward */
    private final LiveSatelliteTrackingModule liveModule;

    /** Flag indicating whether the propagator is operating in test mode */
    private final boolean inTestMode;

    /**
     * Registry containing TLE data and session information for all tracked
     * satellites
     */
    private final RegistryDataExtractable registry;

    /**
     * Duration in seconds for which propagation calculations extend into the
     * future. This represents the time horizon for which satellite positions and
     * overpass events are predicted.
     */
    private final long propagationHorizonSeconds;

    /**
     * Time interval in seconds between successive propagation recalculations. This
     * determines how frequently the satellite trajectories are updated to maintain
     * accuracy and capture new overpass events.
     */
    private final long simulationIntervalSeconds;

    /**
     * Creates a new SSA propagator component which continually watches for new
     * field of view (FOV) events of known satellites for a ground station. It
     * contains multiple modules each concerned with propagating and therefore
     * tracking satellites, but in a different way. Orekit's various event detectors
     * and handlers can be used to customize overpasses/events of interest. For
     * propagation itself, Orekit's TLEPropagator is used.
     * <p>
     * In production mode, this constructor initializes both real-time and batch
     * tracking modules. In test mode, it uses a mock tracking module with a fixed
     * 24-hour propagation horizon, a hard-coded GEO satellite TLE as well as a mock
     * session.
     * </p>
     * 
     * @param registry                  used to update TLEs for propagation and
     *                                  provide session data; must not be null
     * @param propagationHorizonSeconds how far into the future the propagation
     *                                  should be executed (horizon) in seconds;
     *                                  must be positive. Ignored in test mode where
     *                                  24 hours (86400 seconds) is used
     * @param simulationIntervalSeconds time interval in seconds at which the
     *                                  propagation will be recalculated/updated;
     *                                  must be positive
     * @param inTestMode                whether the SSA has been configured to start
     *                                  in test mode with mock tracking capabilities
     * @throws NullPointerException     if registry is null
     * @throws IllegalArgumentException if propagationHorizonSeconds or
     *                                  simulationIntervalSeconds are not positive
     * @see SessionTestMode
     * @see MockSatelliteTrackingModule
     */
    public Propagator(RegistryDataExtractable registry, long propagationHorizonSeconds,
        long simulationIntervalSeconds, boolean inTestMode) {

        // Validation
        if (registry == null) {
            throw new NullPointerException("Registry cannot be null");
        }
        if (propagationHorizonSeconds <= 0) {
            throw new IllegalArgumentException(
                "Propagation horizon must be positive, got: " + propagationHorizonSeconds);
        }
        if (simulationIntervalSeconds <= 0) {
            throw new IllegalArgumentException(
                "Simulation interval must be positive, got: " + simulationIntervalSeconds);
        }

        this.registry = registry;
        this.inTestMode = inTestMode;
        this.simulationIntervalSeconds = simulationIntervalSeconds;

        if (!inTestMode) {
            this.propagationHorizonSeconds = propagationHorizonSeconds;
            liveModule = new RealTimeSatelliteTrackingModule(propagationHorizonSeconds);
            tracker = new SatelliteTracker(registry.getAllTLEs(), liveModule,
                new BatchSatelliteTrackingModule());
        }
        else {
            this.propagationHorizonSeconds = 60L * 60L * 24L; // default in test mode: one day
            liveModule = new MockSatelliteTrackingModule(this.propagationHorizonSeconds);
            tracker = new SatelliteTracker(registry.getAllTLEs(), liveModule);
        }
    }

    /**
     * Creates and starts a thread solely concerned with periodically performing the
     * propagation.
     * <p>
     * The spawned thread executes the {@link #propagate()} method, which performs
     * initial propagation and then continuously recalculates satellite trajectories
     * at the configured simulation interval.
     * </p>
     * 
     * @return the thread concerned with propagation of known satellites, already
     *         started
     * @see #propagate()
     */
    public Thread startPropagating() {
        Thread thread;
        thread = new Thread(this::propagate);
        thread.start();
        return thread;
    }

    /**
     * The task logic of the propagation thread. On launch, it instantly propagates
     * satellites for the duration of the provided propagation horizon starting from
     * the current point in time. Then, the propagation is indefinitely recalculated
     * at an interval of size simulationIntervalSeconds. If the thread is
     * interrupted, we log it to console/logs and continue with the task. The number
     * of known satellites for which the propagation is done is also logged.
     * <p>
     * This method runs in an infinite loop until the thread is interrupted. Each
     * iteration:
     * <ol>
     * <li>Simulates/propagates all known satellites</li>
     * <li>Logs the number of satellites processed</li>
     * <li>Sleeps for the configured simulation interval duration</li>
     * </ol>
     * </p>
     * <p>
     * <b>Thread Safety:</b> This method is designed to run on a dedicated thread
     * and checks for interruption status between iterations.
     * </p>
     * 
     * @see #startPropagating()
     * @see LiveSatelliteTrackingModule#simulate()
     * @see LiveSatelliteTrackingModule#simulateInitial()
     */
    public void propagate() {
        int startCount = liveModule.simulateInitial();
        DebugLogger.printLogString("Simulated " + startCount + " satellite(s) on startup.");

        while (!Thread.currentThread().isInterrupted()) {
            int simulationCount = liveModule.simulate();
            DebugLogger.printLogString("Simulated " + simulationCount + " Satellites");

            try {
                Thread.sleep(simulationIntervalSeconds * 1000);
            }
            catch (InterruptedException e) {
                DebugLogger.printErrorString(
                    "Propagate thread was interrupted: " + e.toString());
            }
        }

        DebugLogger.printErrorString("Propagation thread terminated.");
    }

    // Getters

    /**
     * Returns the live tracking module responsible for propagating satellites from
     * the current point in time.
     * <p>
     * This module performs the core propagation calculations and maintains current
     * satellite position predictions within the configured propagation horizon.
     * </p>
     * 
     * @return module concerned with propagation starting from the current point in
     *         time; either {@code RealTimeSatelliteTrackingModule} or
     *         {@code MockSatelliteTrackingModule} depending on the mode
     */
    public LiveSatelliteTrackingModule getComputeModule() { return liveModule; }

    /**
     * Returns the satellite tracker that calculates antenna pointing directions.
     * <p>
     * The tracker uses propagated satellite positions to determine optimal antenna
     * pointing for the satellite of interest based on scheduled solutions or
     * queries.
     * </p>
     * 
     * @return satellite tracker calculating antenna pointing based on the satellite
     *         of interest/scheduled solution
     */
    public SatelliteTracker getSatelliteTracker() { return tracker; }

    /**
     * Checks whether the propagator is operating in test mode.
     * <p>
     * Test mode uses mock tracking modules and a fixed 24-hour propagation horizon,
     * while production mode uses real-time tracking with configurable horizons.
     * </p>
     * 
     * @return {@code true} if the SSA has been configured to start in test mode;
     *         {@code false} for production mode
     */
    public boolean isInTestMode() { return inTestMode; }

    /**
     * Returns the propagation horizon duration.
     * <p>
     * This value represents how far into the future satellite positions are
     * calculated during each propagation cycle.
     * </p>
     * 
     * @return span of one propagation horizon in seconds; in test mode this is
     *         always 86400 (24 hours), in production mode this is the configured
     *         value
     */
    public long getPropagationHorizonSeconds() { return propagationHorizonSeconds; }

    /**
     * Returns the simulation update interval.
     * <p>
     * This is the period between successive propagation recalculations. Shorter
     * intervals provide more frequent updates but increase computational load.
     * Longer intervals may result in neglecting overpasses of durations shorter
     * than the simulation interval.
     * </p>
     * 
     * @return period in seconds at which propagation is repeated and satellite
     *         positions are recalculated
     */
    public long getSimulationIntervalSeconds() { return simulationIntervalSeconds; }

    /**
     * Retrieves session information for a specific satellite identified by its
     * NORAD ID.
     * <p>
     * This method delegates to the underlying registry to fetch session data.
     * </p>
     * 
     * @param noradId the unique NORAD catalog number identifying the satellite
     * @return session information related to the provided NORAD ID, or {@code null}
     *         if no session exists for the given ID
     * @see SessionProvider#getSession(int)
     */
    @Override
    public SessionDataExtractable getSession(int noradId) { return registry.getSession(noradId); }

    /**
     * Retrieves session data for all known tracked satellites.
     * <p>
     * This method provides access to the complete set of satellite sessions
     * maintained by the registry.
     * </p>
     * 
     * @return iterable collection containing data about all known sessions; never
     *         {@code null}
     * @see SessionProvider#getSessions()
     */
    @Override
    public Iterable<SessionDataExtractable> getSessions() { return registry.getSessions(); }
}
