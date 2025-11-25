/*
 * @(#)SessionTestMode.java 1.0 2025/11/19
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
package data.session;

import org.orekit.propagation.analytical.tle.TLE;

import data.announcer.Announcer;
import data.eventinterfaces.ReadOnlyObservableValue;
import data.eventinterfaces.ObservableValue;
import utility.debug.DebugLogger;

/**
 * Class modelling a dummy session when SSA is put to test mode.
 *
 * @version 1.0 19 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class SessionTestMode extends Session {

    // from Eutelsat 7B, geostationary sat
    private static final String TLE_LINE1 = "1 39163U 13022A   25145.66056667  .00000055  00000+0  00000+0 0  9997";
    private static final String TLE_LINE2 = "2 39163   0.0700   8.9103 0004966  24.9400  94.4285  1.00270579 44074";

    public SessionTestMode(Announcer announcer, SessionData data) { super(announcer, data); }

    /**
     * Returns a synthetic TLE built from a fixed template and this session's NORAD
     * ID. Falls back to the underlying session TLE if the synthetic TLE cannot be
     * constructed.
     */
    @Override
    public ReadOnlyObservableValue<TLE> getTle() {
        try {
            int satNumber = getNoradID();
            String newIdStr = String.format("%05d", satNumber);

            String newLine1 = TLE_LINE1.substring(0, 2) + newIdStr + TLE_LINE1.substring(7);
            String newLine2 = TLE_LINE2.substring(0, 2) + newIdStr + TLE_LINE2.substring(7);
            TLE testModeTle = new TLE(newLine1, newLine2);

            return new ObservableValue<>(testModeTle);
        }
        catch (Exception e) {
            DebugLogger.printErrorString(e.getMessage());
            return super.getTle();
        }
    }
}