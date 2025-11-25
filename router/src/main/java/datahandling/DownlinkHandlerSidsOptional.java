/*
 * @(#)DownlinkHandlerSidsOptional.java 1.0 2025/11/21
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
 * Class handling optional additional data via SiDS endpoint.
 *
 * @version 1.0 20 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class DownlinkHandlerSidsOptional extends DownlinkHandlerSids {

    private SatelliteTracker tracker;
    private final boolean inTestMode;

    /**
     * Constructor of this class.
     * 
     * @param tracker    the used satellite tracker
     * @param inTestmode flag wether the SSA was launched in test mode
     */
    public DownlinkHandlerSidsOptional(SatelliteTracker tracker, boolean inTestmode) {
        this.tracker = tracker;
        inTestMode = inTestmode;
    }

    /**
     * Appends optional, additional data by sub-classing DownlinkHandlerSids and
     * implementing its appendOptionalData function.
     * 
     * @param parameters required data which has already been parsed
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
