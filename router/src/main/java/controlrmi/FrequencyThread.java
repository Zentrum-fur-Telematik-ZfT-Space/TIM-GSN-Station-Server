/*
 * @(#)FrequencyThread.java 1.0 2025/11/21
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
 * Class periodically updating frequency related data for http controller.
 *
 * @version 1.0 20 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class FrequencyThread {
    
    private final Propagator propagator;
    private GnuRadioVariablesDriver controller;
    private long writeDurationMs;
    private Thread fetchThread;
    private boolean inTestMode;

    /**
     * Constructor of this class.
     * 
     * @param propagator    propagator class from the propagator sub-module of the
     *                      same name
     * @param controller    sets the calculated frequency quantities of the
     *                      flowgraph
     * @param writeDuration time to sleep for the concerned thread in seconds
     * @param inTestMode    flag if the SSA has been started in test mode
     */
    public FrequencyThread(Propagator propagator, GnuRadioVariablesDriver controller,
        double writeDuration, boolean inTestMode) {
        this.propagator = propagator;
        this.controller = controller;
        writeDurationMs = (long) (1000 * writeDuration);
        this.inTestMode = inTestMode;
    }

    /**
     * Stops previously running threads of this class if there are any and starts a
     * thread for the provided session. A virtual thread is used since heavily
     * blocking IO operations are performed. With this design, overpasses of various
     * different satellites/sessions can be handled.
     * 
     * @param session the session for which to calculate the fequency related
     *                quantities during an overpass of the associated satellite
     */
    public void startForSession(SessionDataExtractable session) {
        // this fetches the frequency and updates it
        stopThread();
        Runnable fetchRunnable = new Frequency(session);
        fetchThread = Thread.startVirtualThread(fetchRunnable);
    }

    /**
     * Checks if there exists any thread or if it is still running. In case of the
     * latter, the thread is interrupted.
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
     * Private nested class implementing the Runnable interface since it will be
     * started as a virtual thread.
     */
    private class Frequency implements Runnable {

        private final int noradID;
        private final ReadOnlyObservableValue<Float> baseFrequencyUp;
        private final ReadOnlyObservableValue<Float> baseFrequencyDown;

        /**
         * Constructor of this runnable class.
         * 
         * @param session stores information on which the calculations are based
         */
        private Frequency(SessionDataExtractable session) {
            this(session.getTle().get().getSatelliteNumber(), session.getCenterFreqUp(),
                session.getCenterFreqDown());
        }

        /**
         * Constructor with more distinct arguments.
         * 
         * @param noradID           unique identifier of the satellite used in TLEs
         * @param baseFrequencyUp   the frequency of the uplink
         * @param baseFrequencyDown the frequenvy of the downlink
         */
        private Frequency(int noradID, ReadOnlyObservableValue<Float> baseFrequencyUp,
            ReadOnlyObservableValue<Float> baseFrequencyDown) {
            this.noradID = noradID;
            this.baseFrequencyUp = baseFrequencyUp;
            this.baseFrequencyDown = baseFrequencyDown;
        }

        /**
         * The run function specified by the Runnable interface, which is overwritten by
         * this class. It is intended to be wrapped by a thread so that on the start
         * call of the wrapping thread this function will be executed. It calculates the
         * doppler shift and forwards the result to the flowgraph. Especially during
         * overpass, we want to continue doing so even in case of an error. Hence, we
         * log it and continue as long as the thread is terminated by another instance.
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
                }
            }
        }
    }
}
