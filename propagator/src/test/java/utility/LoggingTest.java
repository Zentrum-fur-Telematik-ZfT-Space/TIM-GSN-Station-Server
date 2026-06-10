/*
 * @(#)LoggingTest.java 1.1 2026/01/13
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

import java.util.List;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import org.orekit.time.AbsoluteDate;

import data.eventinterfaces.ObservableList;
import tracking.computation.BatchSatelliteTrackingModule;
import tracking.computation.SatelliteTracker;
import tracking.OverpassEvent;

import static utility.SatelliteUtility.now;

class LoggingTest {

    @BeforeAll
    static void Setup() {
        SatelliteUtility.setupOrekit("../ext/orekit-data");
    }

    @Test
    @DisplayName("Test Small Rate")
    void TestLogging() {
        AbsoluteDate bigStartTime = now();
        AbsoluteDate bigEndTime = bigStartTime.shiftedBy(10 * 60 * 60f);

        SatelliteTracker tracker = new SatelliteTracker(
                new ObservableList<>() {{ add(TestUtility.CreateISSTLE()); }},
                new BatchSatelliteTrackingModule());

        List<OverpassEvent> events = tracker.getModule(BatchSatelliteTrackingModule.class).simulate(bigStartTime, bigEndTime);
        for (OverpassEvent event : events) {
            SatelliteUtility.logPoint(event.getEnterState(), "green");
            SatelliteUtility.logPoint(event.getLeaveState(), "green");
        }

        SatelliteUtility.logPoint(tracker.getFactory().getGroundStationFrame().getPoint(), "red");
        Assertions.assertTrue(true);
    }
}
