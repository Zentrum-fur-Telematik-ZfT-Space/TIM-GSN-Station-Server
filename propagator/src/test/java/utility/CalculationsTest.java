/*
 * @(#)CalculationsTest.java 1.1 2026/01/13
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

import org.hipparchus.util.FastMath;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import org.orekit.bodies.GeodeticPoint;
import org.orekit.propagation.SpacecraftState;
import org.orekit.propagation.analytical.tle.TLE;
import org.orekit.time.AbsoluteDate;
import org.orekit.time.TimeScalesFactory;
import data.eventinterfaces.ObservableList;
import tracking.computation.SatelliteTracker;

class CalculationsTest {

    private static SatelliteTracker tracker;
    private static AbsoluteDate targetMoment;
    private static TLE iss;

    @BeforeAll
    static void Setup() {
        SatelliteUtility.setupOrekit("../ext/orekit-data");
        iss = TestUtility.CreateISSTLE();

        tracker = new SatelliteTracker(new ObservableList<>(){{ add(iss); }});
        targetMoment = new AbsoluteDate(2026, 2, 7, 7, 36, 21, TimeScalesFactory.getUTC());
    }

    @Test
    @DisplayName("Calculation Lat, Long, Alt")
    void TestLogData() {

        SpacecraftState state = tracker.calculateState(iss.getSatelliteNumber(), targetMoment);
        GeodeticPoint point = SatelliteUtility.stateToPoint(state);

        // values come from gPredict
        Assertions.assertEquals(1.06f, FastMath.toDegrees(point.getLongitude()), 0.1);
        Assertions.assertEquals(32.49f, FastMath.toDegrees(point.getLatitude()), 0.1);
        Assertions.assertEquals(417000, point.getAltitude(), 500);
    }

    @Test
    @DisplayName("Test RangeRate Calculation")
    void TestRangeRateCalculation() {

        // we need the rangeRate to calculate the doppler freq, rangeRate is again taken from gPredict
        double rangeRate = SatelliteUtility.calculateRangeRate(tracker, iss.getSatelliteNumber(), targetMoment);
        Assertions.assertEquals(-6177, rangeRate, 20);
    }

    @Test
    @DisplayName("Test Doppler Calculation")
    void TestDopplerCalculation() {

        double dopplerBase = SatelliteUtility.calculateDoppler(tracker, iss.getSatelliteNumber(),
                145890000, targetMoment);
        double dopplerFreq = SatelliteUtility.calculateDoppler(tracker, iss.getSatelliteNumber(),
                150890000, targetMoment);
        double dopplerTime = SatelliteUtility.calculateDoppler(tracker, iss.getSatelliteNumber(),
                145890000, targetMoment.shiftedBy(60 * 60));

        // the expected frequency from gpredict
        Assertions.assertEquals(3001, dopplerBase, 25);
        Assertions.assertEquals(3117, dopplerFreq, 25);
        Assertions.assertEquals(830, dopplerTime, 25);
    }
}
