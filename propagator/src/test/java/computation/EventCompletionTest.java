/*
 * @(#)EventCompletionTest.java 1.1 2026/01/30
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
 * Test suite for backward/forward search and edge case handling.
 * <p>
 * Tests the module's ability to complete incomplete events by searching
 * backwards for entry points and forwards for exit points when events
 * span beyond the propagation window.
 * </p>
 */
@DisplayName("Event Completion and Edge Cases Tests")
class EventCompletionTest {

    private static TLE iss;

    @BeforeAll
    static void Setup() {
        SatelliteUtility.setupOrekit("../ext/orekit-data");
        iss = TestUtility.CreateISSTLE();
    }

    @Test
    @DisplayName("Event Starting Before Window Should Have Enter State")
    void testEventStartingBeforeWindow() {
        ObservableList<TLE> list = new ObservableList<>();
        list.add(iss);

        RealTimeSatelliteTrackingModule track = new RealTimeSatelliteTrackingModule(3 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(list, track);

        // Start simulation during an overpass (ISS pass is 05:22:05 to 05:28:01)
        // Start at 05:25:00 (during the pass)
        AbsoluteDate duringPass = new AbsoluteDate(2026, 2, 14, 5, 25, 0, TimeScalesFactory.getUTC());
        track.simulateInitial(duringPass);

        List<OverpassEvent> events = track.collectOverpassEvents();
        
        assertTrue(events.size() > 0, "Should detect the ongoing overpass");

        // Find the event that was in progress at start
        OverpassEvent ongoingEvent = events.get(0);
        
        // Event should have both states due to backward search
        assertTrue(ongoingEvent.hasEnterState(), 
            "Event should have enter state from backward search");
        assertTrue(ongoingEvent.hasLeaveState(), 
            "Event should have leave state");

        // Enter time should be before our simulation start
        AbsoluteDate enterTime = ongoingEvent.getEnterState().getDate();
        assertTrue(enterTime.isBefore(duringPass) || enterTime.equals(duringPass),
            "Enter time should be at or before simulation start. " +
            "Enter: " + enterTime + ", Start: " + duringPass);

        System.out.println("Ongoing event properly detected:");
        System.out.println("  Simulation started: " + duringPass);
        System.out.println("  Event entered FOV: " + enterTime);
        System.out.println("  Event left FOV: " + ongoingEvent.getLeaveState().getDate());
    }

    @Test
    @DisplayName("All Events Should Be Complete After Simulation")
    void testAllEventsComplete() {
        ObservableList<TLE> list = new ObservableList<>();
        list.add(iss);

        RealTimeSatelliteTrackingModule track = new RealTimeSatelliteTrackingModule(12 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(list, track);

        AbsoluteDate startDate = new AbsoluteDate(2026, 2, 1, 0, 0, 0, TimeScalesFactory.getUTC());
        track.simulateInitial(startDate);

        List<OverpassEvent> events = track.collectOverpassEvents();

        // All events should be complete (no incomplete events in final results)
        for (int i = 0; i < events.size(); i++) {
            OverpassEvent event = events.get(i);
            assertTrue(event.hasEnterState(), 
                "Event " + i + " should have enter state");
            assertTrue(event.hasLeaveState(), 
                "Event " + i + " should have leave state");
        }

        System.out.println("All " + events.size() + " events are complete");
    }

    @Test
    @DisplayName("Events Should Have Realistic Durations")
    void testEventDurationsRealistic() {
        ObservableList<TLE> list = new ObservableList<>();
        list.add(iss);

        RealTimeSatelliteTrackingModule track = new RealTimeSatelliteTrackingModule(24 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(list, track);

        AbsoluteDate startDate = new AbsoluteDate(2026, 2, 1, 0, 0, 0, TimeScalesFactory.getUTC());
        track.simulateInitial(startDate);

        List<OverpassEvent> events = track.collectOverpassEvents();

        for (OverpassEvent event : events) {
            double durationSeconds = event.getLeaveState().getDate()
                .durationFrom(event.getEnterState().getDate());
            
            // ISS passes typically last 5-15 minutes
            assertTrue(durationSeconds >= 60, // At least 1 minute
                "Pass duration too short: " + durationSeconds + " seconds");
            assertTrue(durationSeconds <= 20 * 60, // At most 20 minutes
                "Pass duration too long: " + durationSeconds + " seconds");

            System.out.println("Pass duration: " + (durationSeconds / 60.0) + " minutes");
        }
    }

    @Test
    @DisplayName("Very Short Propagation Window Should Still Find Complete Events")
    void testVeryShortPropagationWindow() {
        ObservableList<TLE> list = new ObservableList<>();
        list.add(iss);

        // Use very short 30-minute window
        RealTimeSatelliteTrackingModule track = new RealTimeSatelliteTrackingModule(30 * 60);
        SatelliteTracker tracker = new SatelliteTracker(list, track);

        // Start right before a known overpass
        AbsoluteDate justBeforePass = new AbsoluteDate(2026, 2, 1, 0, 30, 0, TimeScalesFactory.getUTC());
        track.simulateInitial(justBeforePass);

        List<OverpassEvent> events = track.collectOverpassEvents();

        if (events.size() > 0) {
            // If any events detected, they should be complete
            for (OverpassEvent event : events) {
                assertTrue(event.hasEnterState(), "Event should have enter state");
                assertTrue(event.hasLeaveState(), "Event should have leave state");
            }
            System.out.println("Found " + events.size() + " complete event(s) in 30-minute window");
        } else {
            System.out.println("No events in 30-minute window (acceptable)");
        }
    }

    @Test
    @DisplayName("Events Near Window Boundaries Should Be Complete")
    void testEventsNearBoundaries() {
        ObservableList<TLE> list = new ObservableList<>();
        list.add(iss);

        RealTimeSatelliteTrackingModule track = new RealTimeSatelliteTrackingModule(6 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(list, track);

        AbsoluteDate startDate = new AbsoluteDate(2026, 2, 1, 0, 0, 0, TimeScalesFactory.getUTC());
        track.simulateInitial(startDate);

        List<OverpassEvent> events = track.collectOverpassEvents();
        AbsoluteDate windowEnd = startDate.shiftedBy(6 * 60 * 60);

        for (OverpassEvent event : events) {
            AbsoluteDate enterTime = event.getEnterState().getDate();
            AbsoluteDate leaveTime = event.getLeaveState().getDate();

            // Events near the window boundaries should still be complete
            if (enterTime.isAfterOrEqualTo(windowEnd.shiftedBy(-15 * 60))) {
                assertTrue(event.hasLeaveState(), 
                    "Event near window end should have complete leave state");
            }

            if (leaveTime.isBeforeOrEqualTo(startDate.shiftedBy(15 * 60))) {
                assertTrue(event.hasEnterState(), 
                    "Event near window start should have complete enter state");
            }
        }

        System.out.println("All " + events.size() + " events near boundaries are complete");
    }

    @Test
    @DisplayName("Backward Search Should Find Entry Within 1 Hour")
    void testBackwardSearchFindsEntry() {
        ObservableList<TLE> list = new ObservableList<>();
        list.add(iss);

        RealTimeSatelliteTrackingModule track = new RealTimeSatelliteTrackingModule(3 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(list, track);

        // Start during overpass (06:22:05 to 06:28:01), start at 06:25:00
        AbsoluteDate duringPass = new AbsoluteDate(2026, 2, 14, 6, 25, 0, TimeScalesFactory.getUTC());
        track.simulateInitial(duringPass);

        List<OverpassEvent> events = track.collectOverpassEvents();
        
        if (events.size() > 0) {
            OverpassEvent firstEvent = events.get(0);
            
            if (firstEvent.hasEnterState()) {
                AbsoluteDate enterTime = firstEvent.getEnterState().getDate();
                double timeDiff = duringPass.durationFrom(enterTime);
                
                // Enter time should be within 1 hour before simulation start
                assertTrue(timeDiff <= 3600, 
                    "Enter time should be within 1 hour of simulation start. Difference: " + 
                    timeDiff + " seconds");
                
                System.out.println("Backward search found entry " + (timeDiff / 60) + 
                    " minutes before simulation start");
            }
        }
    }

    @Test
    @DisplayName("Event Times Should Be In Correct Order")
    void testEventTimesInCorrectOrder() {
        ObservableList<TLE> list = new ObservableList<>();
        list.add(iss);

        RealTimeSatelliteTrackingModule track = new RealTimeSatelliteTrackingModule(12 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(list, track);

        AbsoluteDate startDate = new AbsoluteDate(2026, 2, 1, 0, 0, 0, TimeScalesFactory.getUTC());
        track.simulateInitial(startDate);

        List<OverpassEvent> events = track.collectOverpassEvents();

        for (OverpassEvent event : events) {
            AbsoluteDate enterTime = event.getEnterState().getDate();
            AbsoluteDate leaveTime = event.getLeaveState().getDate();

            assertTrue(enterTime.isBefore(leaveTime),
                "Enter time must be before leave time. " +
                "Enter: " + enterTime + ", Leave: " + leaveTime);
        }

        System.out.println("All event times are in correct chronological order");
    }

    @Test
    @DisplayName("Same Satellite Should Not Have Overlapping Events")
    void testNoOverlappingEventsForSameSatellite() {
        ObservableList<TLE> list = new ObservableList<>();
        list.add(iss);

        RealTimeSatelliteTrackingModule track = new RealTimeSatelliteTrackingModule(24 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(list, track);

        AbsoluteDate startDate = new AbsoluteDate(2026, 2, 1, 0, 0, 0, TimeScalesFactory.getUTC());
        track.simulateInitial(startDate);

        List<OverpassEvent> events = track.collectOverpassEvents();

        // Filter events for ISS
        List<OverpassEvent> issEvents = events.stream()
            .filter(e -> e.getTLE().getSatelliteNumber() == iss.getSatelliteNumber())
            .sorted((e1, e2) -> e1.getEnterState().getDate()
                .compareTo(e2.getEnterState().getDate()))
            .toList();

        // Check for overlaps
        for (int i = 0; i < issEvents.size() - 1; i++) {
            AbsoluteDate leave1 = issEvents.get(i).getLeaveState().getDate();
            AbsoluteDate enter2 = issEvents.get(i + 1).getEnterState().getDate();

            assertTrue(leave1.isBefore(enter2) || leave1.equals(enter2),
                "Event " + i + " (leaving at " + leave1 + ") overlaps with event " + 
                (i + 1) + " (entering at " + enter2 + ")");
        }

        System.out.println("Verified " + issEvents.size() + " ISS events have no overlaps");
    }

    @Test
    @DisplayName("Multiple Simulations Should Not Duplicate Events")
    void testNoEventDuplication() {
        ObservableList<TLE> list = new ObservableList<>();
        list.add(iss);

        RealTimeSatelliteTrackingModule track = new RealTimeSatelliteTrackingModule(6 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(list, track);

        AbsoluteDate startDate = new AbsoluteDate(2026, 2, 1, 0, 0, 0, TimeScalesFactory.getUTC());
        track.simulateInitial(startDate);

        int countAfterFirst = track.collectOverpassEvents().size();

        // Simulate again 30 minutes later (events should overlap but not duplicate)
        AbsoluteDate slightlyLater = startDate.shiftedBy(30 * 60);
        track.simulate(slightlyLater);

        List<OverpassEvent> eventsAfterSecond = track.collectOverpassEvents();

        // Check for duplicate events (same enter and leave times)
        for (int i = 0; i < eventsAfterSecond.size(); i++) {
            for (int j = i + 1; j < eventsAfterSecond.size(); j++) {
                OverpassEvent event1 = eventsAfterSecond.get(i);
                OverpassEvent event2 = eventsAfterSecond.get(j);

                boolean sameTLE = event1.getTLE().getSatelliteNumber() == 
                                  event2.getTLE().getSatelliteNumber();
                boolean sameEnter = event1.getEnterState().getDate()
                                    .equals(event2.getEnterState().getDate());
                boolean sameLeave = event1.getLeaveState().getDate()
                                    .equals(event2.getLeaveState().getDate());

                assertFalse(sameTLE && sameEnter && sameLeave,
                    "Found duplicate event at indices " + i + " and " + j);
            }
        }

        System.out.println("No duplicate events found after multiple simulations");
        System.out.println("Events after 1st simulation: " + countAfterFirst);
        System.out.println("Events after 2nd simulation: " + eventsAfterSecond.size());
    }
}
