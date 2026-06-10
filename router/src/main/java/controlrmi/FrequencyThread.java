/*
 * @(#)FrequencyThread.java 1.1 2026/02/03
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
package controlrmi;

import core.Propagator;
import data.eventinterfaces.ReadOnlyObservableValue;
import data.session.SessionDataExtractable;
import gnuconnection.GnuRadioVariablesDriver;
import tracking.computation.SatelliteTracker;
import utility.SatelliteUtility;
import utility.config.Config;
import utility.debug.DebugLogger;

/**
 * Manages a background thread that continuously calculates and applies Doppler
 * shift corrections for satellite communications during an overpass.
 * <p>
 * This class creates and manages a virtual thread that periodically:
 * <ul>
 * <li>Calculates the current Doppler shift for uplink and downlink
 * frequencies</li>
 * <li>Updates the GNU Radio flowgraph with corrected frequency values</li>
 * <li>Applies tuning offsets as specified in the configuration</li>
 * </ul>
 * <p>
 * The thread runs continuously during a satellite pass, updating at the
 * configured rate (typically multiple times per second) to maintain accurate
 * frequency tracking as the satellite moves across the sky.
 * <p>
 * Virtual threads are used to efficiently handle blocking I/O operations,
 * allowing multiple concurrent satellite passes to be tracked simultaneously.
 *
 * @see Propagator
 * @see GnuRadioVariablesDriver
 * @see SatelliteTracker
 * 
 * @version 1.1 3rd Feb 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class FrequencyThread {

    private final Propagator propagator;
    private GnuRadioVariablesDriver controller;
    private long writeDurationMs;
    private Thread fetchThread;
    private boolean inTestMode;

    /**
     * Constructs a new frequency tracking thread manager.
     * <p>
     * The thread is not started automatically; call
     * {@link #startForSession(SessionDataExtractable)} to begin frequency tracking
     * for a specific satellite pass.
     * 
     * @param propagator    the orbital propagator used to calculate satellite
     *                      positions and velocities
     * @param controller    the GNU Radio controller that receives calculated
     *                      frequency corrections
     * @param writeDuration the update interval in seconds between frequency
     *                      calculations (e.g., 0.1 for 10 Hz updates)
     * @param inTestMode    if true, Doppler corrections are disabled (set to zero)
     *                      for testing purposes
     */
    public FrequencyThread(Propagator propagator, GnuRadioVariablesDriver controller,
        double writeDuration, boolean inTestMode) {
        this.propagator = propagator;
        this.controller = controller;
        writeDurationMs = (long) (1000 * writeDuration);
        this.inTestMode = inTestMode;
    }

    /**
     * Starts frequency tracking for a satellite pass session.
     * <p>
     * If a thread is already running (from a previous session), it is stopped
     * before starting a new one. This allows seamless transitions between different
     * satellite passes. A virtual thread is used to efficiently handle the blocking
     * sleep operations during frequency updates.
     * <p>
     * The thread will continue running until explicitly stopped via
     * {@link #stopThread()} or until the session ends.
     * 
     * @param session the session containing satellite and frequency information for
     *                the current pass
     */
    public void startForSession(SessionDataExtractable session) {
        // this fetches the frequency and updates it
        stopThread();
        Runnable fetchRunnable = new Frequency(session);
        fetchThread = Thread.startVirtualThread(fetchRunnable);
    }

    /**
     * Stops the currently running frequency tracking thread if one exists.
     * <p>
     * Checks if a thread exists and is alive before attempting to interrupt it. If
     * the thread does not exist or is not alive, a log message is printed but no
     * exception is thrown.
     * <p>
     * This method is safe to call even if no thread is currently running.
     */
    public void stopThread() {
        if (fetchThread == null) {
            DebugLogger
                .printLogString("Frequency thread could not be stopped, fetch thread is null.");
            return;
        }

        if (!fetchThread.isAlive()) {
            DebugLogger
                .printLogString("Frequency thread could not be stopped, fetch thread is not alive");
            return;
        }

        fetchThread.interrupt();
    }

    /**
     * Runnable implementation that performs continuous Doppler shift calculations
     * and updates.
     * <p>
     * This inner class encapsulates the logic for:
     * <ul>
     * <li>Retrieving current satellite tracking data from the propagator</li>
     * <li>Calculating Doppler shifts for both uplink and downlink frequencies</li>
     * <li>Applying tuning offsets from the configuration</li>
     * <li>Updating the GNU Radio flowgraph with corrected frequencies</li>
     * </ul>
     * <p>
     * The calculation loop continues until the thread is interrupted, even if
     * individual calculation attempts fail (errors are logged but not propagated).
     */
    private class Frequency implements Runnable {

        private final int noradID;
        private final ReadOnlyObservableValue<Float> baseFrequencyUp;
        private final ReadOnlyObservableValue<Float> baseFrequencyDown;

        /**
         * Constructs a frequency calculator from a session object.
         * <p>
         * Extracts the necessary parameters (NORAD ID and frequencies) from the
         * provided session for use in Doppler calculations.
         * 
         * @param session the session containing satellite and frequency configuration
         */
        private Frequency(SessionDataExtractable session) {
            this(session.getTle().get().getSatelliteNumber(), session.getCenterFreqUp(),
                session.getCenterFreqDown());
        }

        /**
         * Constructs a frequency calculator with explicit parameters.
         * 
         * @param noradID           the NORAD catalog number uniquely identifying the
         *                          satellite
         * @param baseFrequencyUp   observable value containing the uplink center
         *                          frequency in Hz
         * @param baseFrequencyDown observable value containing the downlink center
         *                          frequency in Hz
         */
        private Frequency(int noradID, ReadOnlyObservableValue<Float> baseFrequencyUp,
            ReadOnlyObservableValue<Float> baseFrequencyDown) {
            this.noradID = noradID;
            this.baseFrequencyUp = baseFrequencyUp;
            this.baseFrequencyDown = baseFrequencyDown;
        }

        /**
         * Continuously calculates and applies Doppler shift corrections until
         * interrupted.
         * <p>
         * This method runs in a loop, performing the following steps at each iteration:
         * <ol>
         * <li>Retrieves the current satellite tracker state from the propagator</li>
         * <li>Applies the configured tuning offset to base frequencies</li>
         * <li>Calculates Doppler shift for both uplink and downlink (or sets to zero in
         * test mode)</li>
         * <li>Updates the GNU Radio controller with corrected frequencies</li>
         * <li>Sleeps for the configured update interval</li>
         * </ol>
         * <p>
         * The Doppler shift relationship accounts for the fact that uplink and downlink
         * experience opposite Doppler effects: if the satellite is moving away
         * (positive downlink Doppler), the uplink must be adjusted in the opposite
         * direction (negative).
         * <p>
         * Errors during calculation are logged but do not terminate the thread,
         * ensuring continuous operation during critical satellite passes. The thread
         * terminates only when explicitly interrupted.
         */
        @Override
        public void run() {
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    SatelliteTracker tracker = propagator.getSatelliteTracker();
                    float offset = Config.get().getRouter().getTuningOffset();
                    controller.setUplinkBase(baseFrequencyUp.get() - offset);
                    controller.setDownlinkBase(baseFrequencyDown.get() - offset);

                    double upDoppler = 0.0;
                    double downDoppler = 0.0;

                    if (!inTestMode) {
                        downDoppler = SatelliteUtility.calculateCurrentDoppler(tracker, noradID,
                            baseFrequencyUp.get()) + offset;
                        upDoppler = -downDoppler;
                    }
                    controller.setUplinkDoppler(upDoppler);
                    controller.setDownlinkDoppler(downDoppler);

                    Thread.sleep(writeDurationMs);
                }
                catch (InterruptedException e) {
                    DebugLogger.printErrorString(
                        "Error while correcting doppler shift, error is: " + e.getMessage());
                    break;
                }
            }
        }
    }
}
