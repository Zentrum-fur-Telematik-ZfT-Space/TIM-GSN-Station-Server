/*
 * @(#)ControllerStatus.java 1.0 2025/11/17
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

import org.hipparchus.util.FastMath;

import org.orekit.time.AbsoluteDate;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import core.Scheduler;
import data.session.SessionDataExtractable;
import scheduling.SolvedTimeWindow;
import tracking.computation.SatelliteTracker;
import tracking.data.AntennaPointing;
import utility.config.Config;
import utility.data.FrequencyData;

import static utility.SatelliteUtility.now;

/**
 * Specifies class wrapping handler routine for GET requests to http endpoint.
 *
 * @version 1.0 17 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
@RestController
public class ControllerStatus {

    private final Scheduler scheduler;
    private final SatelliteTracker tracker;

    /**
     * Constructor of this class.
     * 
     * @param scheduler SSA component storing scheduled/active overpass windows
     * @param tracker   SatelliteTracker instance to calculate ground station's
     *                  antenna pointing
     */
    public ControllerStatus(Scheduler scheduler, SatelliteTracker tracker) {
        this.scheduler = scheduler;
        this.tracker = tracker;
    }

    /**
     * Class defining data structure for the response of the planning endpoint.
     */
    public class ResponseStatus {

        private String signal;
        private double azimuth;
        private double elevation;
        private FrequencyData info;
        private float timingOffset;

        /**
         * Default, implicit constructor of this class.
         */
        public ResponseStatus() {
            signal = "NoSignal";
            timingOffset = Config.get().getGsnSystem().getTimingOffset();
        }

        /**
         * Constructor with more distinct arguments.
         * 
         * @param signal    wether there is an active overpass or not
         * @param azimuth   ground station antenna pointing, horizontal angle
         * @param elevation ground station antenna pointing, vertical angle
         * @param info      frequency related data (range rate, doppler shift,
         *                  transmission frequency)
         */
        public ResponseStatus(boolean signal, double azimuth, double elevation,
            FrequencyData info) {
            this.signal = signal ? "Active" : "Queued";
            this.azimuth = azimuth;
            this.elevation = elevation;
            this.info = info;
            timingOffset = Config.get().getGsnSystem().getTimingOffset();
        }

        // Getters

        /**
         * @return indicator String wether an overpass is currently happening or
         *         scheduled for the future
         */
        public String getSignal() { return signal; }

        /**
         * @return the horizontal angle of the antenna pointing in degrees
         */
        public double getAzimuth() { return azimuth; }

        /**
         * @return the vertical angle of the antenna pointing in degrees
         */
        public double getElevation() { return elevation; }

        /**
         * @return the frequency related information like range rate, doppler shift etc.
         */
        public FrequencyData getInfo() { return info; }

        /**
         * @return the configured timing offset to UTC in seconds
         */
        public float getTimingOffset() { return timingOffset; }
    }

    /**
     * Handles {@code GET} requests for the specified http endpoint. A client can
     * get condensed, combined information about the ground station's antenna
     * pointing, up- and downlink frequency information as well as overpass data.
     * 
     * @return ResponseStatus containing antenna pointing, overpass and session
     *         information
     */
    @GetMapping("/status") @CrossOrigin
    public ResponseStatus statusRequest() {

        SolvedTimeWindow solution = scheduler.getActiveSolution().get();
        SessionDataExtractable session = solution != null ? solution.getSession() : null;

        if (session == null) {
            SolvedTimeWindow nextUp = scheduler.getQueuedSolution().get();
            if (nextUp == null)
                return new ResponseStatus();
            return calculateResponse(tracker, false, nextUp.getSession(), nextUp.getStart());
        }

        return calculateResponse(tracker, true, session, now());
    }

    /**
     * Creates instances structuring requested information.
     * 
     * @param tracker satellite tracker calculating antenna pointing
     * @param signal  flag if there currently is an active overpass
     * @param session corresponding session of the overpass
     * @param date    Orekit's date structure describing date and time
     * @return ResponseStatus instance with relevant data for provided timestamp
     */
    private ResponseStatus calculateResponse(SatelliteTracker tracker, boolean signal,
        SessionDataExtractable session, AbsoluteDate date) {
        AntennaPointing state = tracker.calculateAntennaPointing(session.getNoradID(), date);
        return new ResponseStatus(signal,
            FastMath.toDegrees(state.azimuth()),
            FastMath.toDegrees(state.elevation()),
            new FrequencyData(tracker, session, date));
    }
}
