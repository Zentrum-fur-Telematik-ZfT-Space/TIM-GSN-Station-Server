/*
 * @(#)FrequencyData.java 1.0 2025/11/17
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
package utility.data;

import org.orekit.time.AbsoluteDate;

import data.session.SessionDataExtractable;
import tracking.computation.SatelliteTracker;
import utility.SatelliteUtility;

/**
 * Calculates frequency related quantities, e.g. doppler shift.
 *
 * @version 1.0 17 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class FrequencyData {

    private double rangeRate;
    private double dopplerShiftUp;
    private double dopplerShiftDown;
    private double actualFrequencyUp;
    private double actualFrequencyDown;

    /**
     * Constructor of this class.
     * 
     * @param tracker SatelliteTracker instance to calculate range rate
     * @param session session data to get satellite specific data
     * @param now     current point in time
     */
    public FrequencyData(SatelliteTracker tracker, SessionDataExtractable session,
        AbsoluteDate now) {
        rangeRate = SatelliteUtility.calculateRangeRate(tracker,
            session.getTle().get().getSatelliteNumber(), now);
        calculateFreqData(session);
    }

    /**
     * Calculates frequeny related quantities like doppler shift and the resulting
     * up-/downlink frequency.
     * 
     * @param session satellite specific data
     */
    private void calculateFreqData(SessionDataExtractable session) {
        dopplerShiftUp = -SatelliteUtility.calculateDoppler(rangeRate,
            session.getCenterFreqUp().get());
        dopplerShiftDown = SatelliteUtility.calculateDoppler(rangeRate,
            session.getCenterFreqDown().get());
        actualFrequencyUp = session.getCenterFreqUp().get() + dopplerShiftUp;
        actualFrequencyDown = session.getCenterFreqDown().get() + dopplerShiftDown;
    }

    // Getters

    /**
     * rangeRate is the rate with which the distance between ground station and
     * satellite changes. It is changing throughout the whole overpass, hence needs
     * to be calculated multiple times. It is negative if the satellites decreases
     * its distance to the ground station and positive if that distance increases.
     * 
     * @return rangeRate in m/s or zero if the associated TLE propagator is unknown
     */
    public double getRangeRate() { return rangeRate; }

    /**
     * dopplerShiftUp is the current change of the frequency for the uplink due to
     * the doppler effect/the movement of the satellite relative to the ground
     * station. It can be positive or negative depending on the satellite moving
     * closer to or further away from the ground station.
     * 
     * @return frequency in Hertz (Hz) by which the nominal transmission frequency of the uplink
     *         must be adjusted on ground
     */
    public double getDopplerShiftUp() { return dopplerShiftUp; }

    /**
     * dopplerShiftDown is the current change of the frequency for the downlink due
     * to the doppler effect/the movement of the satellite relative to the ground
     * station. It can be positive or negative depending on the satellite moving
     * further away from or closer to the ground station.
     * 
     * @return frequency in Hz by which the nominal transmission frequency of the downlink
     *         must be adjusted on ground
     */
    public double getDopplerShiftDown() { return dopplerShiftDown; }

    /**
     * actualFrequencyUp is the frequency used for transmission in the uplink to
     * compensate for the doppler effect.
     * 
     * @return frequency in Hz
     */
    public double getActualFrequencyUp() {
        return actualFrequencyUp;
    }

    /**
     * actualFrequencyDown is the frequency used for transmission in the downlink to
     * compensate for the doppler effect.
     * 
     * @return frequency in Hz
     */
    public double getActualFrequencyDown() {
        return actualFrequencyDown;
    }
}
