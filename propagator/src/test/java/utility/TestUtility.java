/*
 * @(#)TestUtility.java 1.1 2026/01/30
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
package utility;

import org.orekit.propagation.analytical.tle.TLE;

public class TestUtility {

    public static TLE CreateISSTLE() {
        String line1 = "1 25544U 98067A   26036.88937857  .00013241  00000-0  25264-3 0  9995";
        String line2 = "2 25544  51.6315 229.5575 0011141  68.7050 291.5126 15.48424825551406";
        return new TLE(line1, line2);
    }
}
