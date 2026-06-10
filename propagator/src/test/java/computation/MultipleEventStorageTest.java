/*
 * @(#)MultipleEventStorageTest.java 1.1 2026/01/30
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

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.orekit.propagation.analytical.tle.TLE;
import org.orekit.time.AbsoluteDate;
import org.orekit.time.TimeScalesFactory;

import data.eventinterfaces.ObservableList;
import tracking.OverpassEvent;
import tracking.computation.RealTimeSatelliteTrackingModule;
import tracking.computation.SatelliteTracker;
import utility.SatelliteUtility;
import utility.TestUtility;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Test suite for multiple event storage functionality.
 * <p>
 * Tests the ability of RealTimeSatelliteTrackingModule to detect and store
 * multiple overpass events per satellite within a single propagation horizon.
 * This is a key new feature that enables tracking multiple passes in extended
 * time windows (e.g., 24-hour propagation horizons).
 * </p>
 */
@DisplayName("Multiple Event Storage Tests")
class MultipleEventStorageTest {

    private static TLE iss;

    @BeforeAll
    static void Setup() {
        SatelliteUtility.setupOrekit("../ext/orekit-data");
        iss = TestUtility.CreateISSTLE();
    }

    @Test
    @DisplayName("Find Multiple Overpasses in 24-Hour Window")
    void testMultipleOverpassesIn24Hours() {
        ObservableList<TLE> list = new ObservableList<>();
        list.add(iss);

        // Use 24-hour propagation horizon to capture multiple ISS passes
        RealTimeSatelliteTrackingModule track = new RealTimeSatelliteTrackingModule(24 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(list, track);

        // Start from a known time
        AbsoluteDate startDate = new AbsoluteDate(2026, 2, 10, 0, 0, 0, TimeScalesFactory.getUTC());
        track.simulateInitial(startDate);

        List<OverpassEvent> events = track.collectOverpassEvents();

        // ISS typically passes overhead 2-4 times per day for a given location & a minimum elevation of 5 deg
        if (tracker.getFactory().getElevationFovDetector().getMinElevation() >= 5.0) {
            assertTrue(events.size() >= 2, 
                "Should detect at least 2 ISS overpasses in 24 hours, found: " + events.size());
            assertTrue(events.size() <= 5, 
                "Should detect at most 5 ISS overpasses in 24 hours, found: " + events.size());
        }
        // if min elevation is smaller than 5 deg, up to 7 overpasses are possible
        else {
            assertTrue(events.size() >= 2, 
                "Should detect at least 2 ISS overpasses in 24 hours, found: " + events.size());
            assertTrue(events.size() <= 7, 
                "Should detect at most 7 ISS overpasses in 24 hours, found: " + events.size());
        }

        // Verify all events are complete
        for (OverpassEvent event : events) {
            assertTrue(event.hasEnterState(), "Event should have enter state");
            assertTrue(event.hasLeaveState(), "Event should have leave state");
            assertNotNull(event.getTLE(), "Event should have TLE");
            assertEquals(iss.getSatelliteNumber(), event.getTLE().getSatelliteNumber(), 
                "Event should be for ISS");
        }

        // Verify events are in chronological order
        for (int i = 1; i < events.size(); i++) {
            AbsoluteDate prevEnter = events.get(i - 1).getEnterState().getDate();
            AbsoluteDate currEnter = events.get(i).getEnterState().getDate();
            assertTrue(prevEnter.isBefore(currEnter), 
                "Events should be in chronological order");
        }

        System.out.println("Found " + events.size() + " ISS overpasses:");
        for (int i = 0; i < events.size(); i++) {
            OverpassEvent event = events.get(i);
            System.out.println("  Pass " + (i + 1) + ": " + 
                event.getEnterState().getDate() + " to " + 
                event.getLeaveState().getDate());
        }
    }

    @Test
    @DisplayName("Verify Each Event Has Both Enter and Leave States")
    void testEventCompleteness() {
        ObservableList<TLE> list = new ObservableList<>();
        list.add(iss);

        RealTimeSatelliteTrackingModule track = new RealTimeSatelliteTrackingModule(12 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(list, track);

        AbsoluteDate startDate = new AbsoluteDate(2026, 2, 1, 0, 0, 0, TimeScalesFactory.getUTC());
        track.simulateInitial(startDate);

        List<OverpassEvent> events = track.collectOverpassEvents();

        assertTrue(events.size() > 0, "Should have at least one event");

        for (OverpassEvent event : events) {
            assertNotNull(event.getEnterState(), "Enter state should not be null");
            assertNotNull(event.getLeaveState(), "Leave state should not be null");
            
            AbsoluteDate enterTime = event.getEnterState().getDate();
            AbsoluteDate leaveTime = event.getLeaveState().getDate();
            
            assertTrue(enterTime.isBefore(leaveTime), 
                "Enter time must be before leave time");
            
            double durationSeconds = leaveTime.durationFrom(enterTime);
            assertTrue(durationSeconds > 0, "Event duration must be positive");
            assertTrue(durationSeconds < 20 * 60, 
                "ISS overpass should not exceed 20 minutes, was: " + durationSeconds + " seconds");
        }
    }

    @Test
    @DisplayName("Events Should Not Overlap")
    void testNoOverlappingEvents() {
        ObservableList<TLE> list = new ObservableList<>();
        list.add(iss);

        RealTimeSatelliteTrackingModule track = new RealTimeSatelliteTrackingModule(24 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(list, track);

        AbsoluteDate startDate = new AbsoluteDate(2026, 2, 1, 0, 0, 0, TimeScalesFactory.getUTC());
        track.simulateInitial(startDate);

        List<OverpassEvent> events = track.collectOverpassEvents();

        // Check that no two events overlap
        for (int i = 0; i < events.size(); i++) {
            for (int j = i + 1; j < events.size(); j++) {
                OverpassEvent event1 = events.get(i);
                OverpassEvent event2 = events.get(j);

                AbsoluteDate leave1 = event1.getLeaveState().getDate();
                AbsoluteDate enter2 = event2.getEnterState().getDate();

                assertTrue(leave1.isBefore(enter2) || leave1.equals(enter2),
                    "Event " + i + " should end before event " + j + " starts");
            }
        }
    }

    @Test
    @DisplayName("Multiple Satellites Should Each Have Their Own Events")
    void testMultipleSatellitesWithMultipleEvents() {
        // Create a second TLE for testing (different satellite)
        TLE satellite2 = new TLE(
            "1 33591U 09005A   25001.00000000  .00000296  00000-0  14856-4 0  9997",
            "2 33591  99.1683  23.7536 0014789 127.3915 232.9035 14.12501077608689"
        );

        ObservableList<TLE> list = new ObservableList<>();
        list.add(iss);
        list.add(satellite2);

        RealTimeSatelliteTrackingModule track = new RealTimeSatelliteTrackingModule(24 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(list, track);

        AbsoluteDate startDate = new AbsoluteDate(2025, 1, 1, 0, 0, 0, TimeScalesFactory.getUTC());
        track.simulateInitial(startDate);

        List<OverpassEvent> allEvents = track.collectOverpassEvents();

        // Count events per satellite
        long issEvents = allEvents.stream()
            .filter(e -> e.getTLE().getSatelliteNumber() == iss.getSatelliteNumber())
            .count();
        
        long sat2Events = allEvents.stream()
            .filter(e -> e.getTLE().getSatelliteNumber() == satellite2.getSatelliteNumber())
            .count();

        assertTrue(issEvents > 0, "Should have events for ISS");
        assertTrue(sat2Events > 0, "Should have events for satellite 2");

        System.out.println("ISS events: " + issEvents);
        System.out.println("Satellite 2 events: " + sat2Events);
        System.out.println("Total events: " + allEvents.size());

        assertEquals(issEvents + sat2Events, allEvents.size(), 
            "Total events should equal sum of individual satellite events");
    }

    @Test
    @DisplayName("Short Propagation Window Should Find Fewer Events")
    void testShortPropagationHorizon() {
        ObservableList<TLE> list = new ObservableList<>();
        list.add(iss);

        // 3-hour window
        RealTimeSatelliteTrackingModule shortTrack = new RealTimeSatelliteTrackingModule(3 * 60 * 60);
        SatelliteTracker shortTracker = new SatelliteTracker(list, shortTrack);

        // 24-hour window
        RealTimeSatelliteTrackingModule longTrack = new RealTimeSatelliteTrackingModule(24 * 60 * 60);
        SatelliteTracker longTracker = new SatelliteTracker(list, longTrack);

        AbsoluteDate startDate = new AbsoluteDate(2026, 2, 1, 0, 0, 0, TimeScalesFactory.getUTC());
        
        shortTrack.simulateInitial(startDate);
        longTrack.simulateInitial(startDate);

        List<OverpassEvent> shortEvents = shortTrack.collectOverpassEvents();
        List<OverpassEvent> longEvents = longTrack.collectOverpassEvents();

        assertTrue(shortEvents.size() < longEvents.size(),
            "3-hour window should find fewer events than 24-hour window. " +
            "Found: " + shortEvents.size() + " vs " + longEvents.size());

        System.out.println("3-hour window: " + shortEvents.size() + " events");
        System.out.println("24-hour window: " + longEvents.size() + " events");
    }

    @Test
    @DisplayName("All Events Should Be Within Propagation Horizon")
    void testEventsWithinPropagationHorizon() {
        ObservableList<TLE> list = new ObservableList<>();
        list.add(iss);

        long horizonSeconds = 12 * 60 * 60; // 12 hours
        RealTimeSatelliteTrackingModule track = new RealTimeSatelliteTrackingModule(horizonSeconds);
        SatelliteTracker tracker = new SatelliteTracker(list, track);

        AbsoluteDate startDate = new AbsoluteDate(2026, 2, 1, 0, 0, 0, TimeScalesFactory.getUTC());
        track.simulateInitial(startDate);

        List<OverpassEvent> events = track.collectOverpassEvents();

        AbsoluteDate horizonEnd = startDate.shiftedBy(horizonSeconds);

        for (OverpassEvent event : events) {
            AbsoluteDate enterTime = event.getEnterState().getDate();
            AbsoluteDate leaveTime = event.getLeaveState().getDate();

            // Entry should be within or slightly before horizon
            assertTrue(enterTime.isBefore(horizonEnd) || 
                       enterTime.durationFrom(horizonEnd) < 3600, // Allow 1 hour tolerance for backward search
                "Event entry at " + enterTime + " should be within horizon ending at " + horizonEnd);

            // Leave should be within horizon or slightly after (forward search tolerance)
            assertTrue(leaveTime.isBefore(horizonEnd) || 
                       leaveTime.durationFrom(horizonEnd) < 3600, // Allow 1 hour tolerance for forward search
                "Event exit at " + leaveTime + " should be within horizon ending at " + horizonEnd);
        }
    }
}
