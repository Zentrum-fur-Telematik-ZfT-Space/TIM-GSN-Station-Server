/*
 * @(#)TestUtility.java 1.0 2025/11/20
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
        String line1 = "1 25544U 98067A   22181.74337650  .00007747  00000-0  14467-3 0  9999";
        String line2 = "2 25544  51.6441 269.4482 0004518 317.1696 147.9084 15.49779362347289";
        return new TLE(line1, line2);
    }
}
