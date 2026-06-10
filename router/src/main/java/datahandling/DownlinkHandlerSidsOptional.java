/*
 * @(#)DownlinkHandlerSidsOptional.java 1.1 2026/02/03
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
package datahandling;

import java.util.Map;

import tracking.computation.SatelliteTracker;
import tracking.data.AntennaPointing;
import utility.SatelliteUtility;

/**
 * Extended SIDS downlink handler that includes real-time tracking and Doppler
 * data in submissions.
 * <p>
 * This subclass of {@link DownlinkHandlerSids} enhances the standard SIDS
 * submission format by adding four additional parameters calculated in
 * real-time during the satellite pass:
 * <ul>
 * <li><strong>tncPort:</strong> Session identifier for tracking multiple
 * concurrent passes</li>
 * <li><strong>azimuth:</strong> Current antenna pointing azimuth angle in
 * degrees (0-360)</li>
 * <li><strong>elevation:</strong> Current antenna pointing elevation angle in
 * degrees (0-90)</li>
 * <li><strong>fDown:</strong> Current downlink Doppler shift in Hz (positive =
 * moving away, negative = approaching)</li>
 * </ul>
 * <p>
 * These additional parameters enable SIDS to:
 * <ul>
 * <li>Correlate data with precise satellite positions</li>
 * <li>Validate reception quality based on elevation angle</li>
 * <li>Analyze Doppler shift patterns for orbital refinement</li>
 * <li>Distinguish between multiple simultaneous satellite passes</li>
 * </ul>
 * <p>
 * In test mode (typically for geostationary satellites), Doppler shift is
 * reported as zero since the satellite's relative motion is negligible.
 * <p>
 * This is the standard handler used by the Router for production deployments
 * where detailed tracking metadata is valuable for data analysis and quality
 * assessment.
 *
 * @see DownlinkHandlerSids
 * @see SatelliteTracker
 * @see AntennaPointing
 * 
 * @version 1.1 3rd Feb 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class DownlinkHandlerSidsOptional extends DownlinkHandlerSids {

    private SatelliteTracker tracker;
    private final boolean inTestMode;

    /**
     * Constructs an enhanced SIDS handler with real-time tracking capabilities.
     * <p>
     * The satellite tracker is used to calculate antenna pointing and Doppler shift
     * for each received packet based on the current satellite position and
     * velocity.
     * 
     * @param tracker    the satellite tracker for calculating real-time orbital
     *                   positions, velocities, and antenna pointing angles
     * @param inTestMode if {@code true}, Doppler shift calculations are disabled
     *                   and reported as zero (typically used for geostationary
     *                   satellites where Doppler is negligible)
     */
    public DownlinkHandlerSidsOptional(SatelliteTracker tracker, boolean inTestmode) {
        this.tracker = tracker;
        inTestMode = inTestmode;
    }

    /**
     * Appends real-time tracking and Doppler data to SIDS submission parameters.
     * <p>
     * This method extends the base SIDS submission format by calculating and adding
     * four additional parameters at the moment each packet is received:
     * <ul>
     * <li><strong>tncPort:</strong> The session ID, used to distinguish multiple
     * concurrent satellite passes</li>
     * <li><strong>azimuth:</strong> Current antenna azimuth angle in degrees
     * (0-360°), measured clockwise from true north</li>
     * <li><strong>elevation:</strong> Current antenna elevation angle in degrees
     * (0-90°), measured from the horizon</li>
     * <li><strong>fDown:</strong> Current downlink Doppler shift in Hz. Positive
     * values indicate the satellite is moving away (redshift), negative values
     * indicate approaching (blueshift). Set to 0 in test mode.</li>
     * </ul>
     * <p>
     * All calculations are performed using the satellite's NORAD ID from the
     * current session and the satellite tracker's current orbital state. This
     * ensures the metadata accurately reflects conditions at the time of reception.
     * <p>
     * <strong>Performance Note:</strong> This method performs orbital calculations
     * for each received packet. The calculations are optimized but still add
     * processing overhead compared to the base handler.
     * 
     * @param parameters mutable map of existing SIDS parameters (noradID, source,
     *                   timestamp, location, frame) to which the tracking data will
     *                   be added
     */
    @Override
    protected void appendOptionalData(Map<String, String> parameters) {
        AntennaPointing pointing;
        pointing = tracker.calculateAntennaPointing(session.getNoradID());

        double fDown = 0.0;
        if (!inTestMode)
            fDown = SatelliteUtility.calculateCurrentDoppler(tracker, session.getNoradID(),
                session.getCenterFreqDown().get());

        parameters.put("tncPort", String.valueOf(session.getId()));
        parameters.put("azimuth", String.valueOf(pointing.azimuth()));
        parameters.put("elevation", String.valueOf(pointing.elevation()));
        parameters.put("fDown", String.valueOf(fDown));
    }
}
