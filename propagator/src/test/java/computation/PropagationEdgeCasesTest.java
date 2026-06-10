/*
 * @(#)PropagationEdgeCasesTest.java 1.1 2026/01/30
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
package computation;

import org.junit.jupiter.api.Test;

import org.orekit.propagation.analytical.tle.TLE;
import org.orekit.time.AbsoluteDate;
import org.orekit.time.TimeScalesFactory;

import data.eventinterfaces.ObservableList;
import tracking.computation.SatelliteTracker;
import tracking.computation.RealTimeSatelliteTrackingModule;
import utility.SatelliteUtility;
import utility.TestUtility;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PropagationEdgeCasesTest {
    
    @Test
    void FindAllOverpasses() {
        SatelliteUtility.setupOrekit("../ext/orekit-data");
        TLE iss = TestUtility.CreateISSTLE();
        ObservableList<TLE> list = new ObservableList<TLE>();
        list.add(iss);

        RealTimeSatelliteTrackingModule track = new RealTimeSatelliteTrackingModule(3*60*60);
        SatelliteTracker tracker = new SatelliteTracker(list, track);
        
        // the overpass is from 05:22:05 to 05:28:01, we want to test 
        AbsoluteDate date = new AbsoluteDate(2026, 2, 14, 5, 25, 0, TimeScalesFactory.getUTC());
        track.simulateInitial(date);
        var overpass = track.collectOverpassEvents().get(0);
        assertEquals(19, overpass.getEnterState().getDate().getComponents(TimeScalesFactory.getUTC()).getTime().getMinute());
        assertEquals(30, overpass.getLeaveState().getDate().getComponents(TimeScalesFactory.getUTC()).getTime().getMinute());
        System.out.println("From: " + overpass.getEnterState().getDate() + ", To: " + overpass.getLeaveState().getDate());
    }
}
