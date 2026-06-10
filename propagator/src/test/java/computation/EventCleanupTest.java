/*
 * @(#)EventCleanupTest.java 1.1 2026/01/30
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
 * Test suite for event cleanup and retention functionality.
 * <p>
 * Tests that old events are properly removed based on the retention period
 * to prevent unbounded memory growth during long-running operations.
 * </p>
 */
@DisplayName("Event Cleanup and Retention Tests")
class EventCleanupTest {

    private static TLE iss;

    @BeforeAll
    static void Setup() {
        SatelliteUtility.setupOrekit("../ext/orekit-data");
        iss = TestUtility.CreateISSTLE();
    }

    @Test
    @DisplayName("Old Events Should Be Removed After Retention Period")
    void testOldEventsAreRemoved() {
        ObservableList<TLE> list = new ObservableList<>();
        list.add(iss);

        // Short propagation horizon for testing
        RealTimeSatelliteTrackingModule track = new RealTimeSatelliteTrackingModule(6 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(list, track);

        // Initial simulation
        AbsoluteDate startDate = new AbsoluteDate(2026, 2, 1, 17, 0, 0, TimeScalesFactory.getUTC());
        track.simulateInitial(startDate);

        int initialEventCount = track.collectOverpassEvents().size();
        assertTrue(initialEventCount > 0, "Should have initial events");

        // Simulate again 3 hours later (retention period is 2 hours by default)
        // This should clean up old events
        AbsoluteDate laterDate = startDate.shiftedBy(3 * 60 * 60);
        track.simulate(laterDate);

        List<OverpassEvent> eventsAfterCleanup = track.collectOverpassEvents();

        // Events from the first simulation should be cleaned up
        // Only events within 2 hours of the latest simulation should remain
        for (OverpassEvent event : eventsAfterCleanup) {
            AbsoluteDate leaveTime = event.getLeaveState().getDate();
            double ageSeconds = laterDate.durationFrom(leaveTime);
            
            // Should not have events older than retention period (2 hours = 7200 seconds)
            assertTrue(ageSeconds <= 7200 + 600, // Add 600s tolerance
                "Event should not be older than retention period. Age: " + ageSeconds + " seconds");
        }

        System.out.println("Initial events: " + initialEventCount);
        System.out.println("Events after cleanup: " + eventsAfterCleanup.size());
    }

    @Test
    @DisplayName("Recent Events Should Be Retained")
    void testRecentEventsAreRetained() {
        ObservableList<TLE> list = new ObservableList<>();
        list.add(iss);

        RealTimeSatelliteTrackingModule track = new RealTimeSatelliteTrackingModule(6 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(list, track);

        AbsoluteDate startDate = new AbsoluteDate(2026, 2, 1, 0, 0, 0, TimeScalesFactory.getUTC());
        track.simulateInitial(startDate);

        List<OverpassEvent> initialEvents = track.collectOverpassEvents();
        int initialCount = initialEvents.size();

        // Simulate again just 30 minutes later (well within retention period)
        AbsoluteDate slightlyLater = startDate.shiftedBy(30 * 60);
        track.simulate(slightlyLater);

        List<OverpassEvent> eventsAfterUpdate = track.collectOverpassEvents();

        // Recent events should still be present
        assertTrue(eventsAfterUpdate.size() >= initialCount,
            "Recent events should be retained. Had: " + initialCount + 
            ", now have: " + eventsAfterUpdate.size());

        System.out.println("Initial events: " + initialCount);
        System.out.println("Events after 30-min update: " + eventsAfterUpdate.size());
    }

    @Test
    @DisplayName("clearAllEvents Should Remove All Events")
    void testClearAllEvents() {
        ObservableList<TLE> list = new ObservableList<>();
        list.add(iss);

        RealTimeSatelliteTrackingModule track = new RealTimeSatelliteTrackingModule(12 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(list, track);

        AbsoluteDate startDate = new AbsoluteDate(2026, 2, 1, 0, 0, 0, TimeScalesFactory.getUTC());
        track.simulateInitial(startDate);

        List<OverpassEvent> eventsBefore = track.collectOverpassEvents();
        assertTrue(eventsBefore.size() > 0, "Should have events before clearing");

        // Use reflection to call protected clearAllEvents method
        try {
            java.lang.reflect.Method clearMethod = 
                track.getClass().getSuperclass().getDeclaredMethod("clearAllEvents");
            clearMethod.setAccessible(true);
            clearMethod.invoke(track);
        } catch (Exception e) {
            fail("Failed to invoke clearAllEvents: " + e.getMessage());
        }

        List<OverpassEvent> eventsAfter = track.collectOverpassEvents();
        assertEquals(0, eventsAfter.size(), 
            "Should have no events after clearing");

        System.out.println("Events before clear: " + eventsBefore.size());
        System.out.println("Events after clear: " + eventsAfter.size());
    }

    @Test
    @DisplayName("Events Can Be Added After Clear")
    void testAddingEventsAfterClear() {
        ObservableList<TLE> list = new ObservableList<>();
        list.add(iss);

        RealTimeSatelliteTrackingModule track = new RealTimeSatelliteTrackingModule(12 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(list, track);

        AbsoluteDate startDate = new AbsoluteDate(2026, 2, 1, 0, 0, 0, TimeScalesFactory.getUTC());
        track.simulateInitial(startDate);

        assertTrue(track.collectOverpassEvents().size() > 0, "Should have initial events");

        // Clear all events
        try {
            java.lang.reflect.Method clearMethod = 
                track.getClass().getSuperclass().getDeclaredMethod("clearAllEvents");
            clearMethod.setAccessible(true);
            clearMethod.invoke(track);
        } catch (Exception e) {
            fail("Failed to invoke clearAllEvents: " + e.getMessage());
        }

        assertEquals(0, track.collectOverpassEvents().size(), "Should be empty after clear");

        // Simulate again to generate new events
        AbsoluteDate newStartDate = new AbsoluteDate(2026, 2, 2, 0, 0, 0, TimeScalesFactory.getUTC());
        track.simulate(newStartDate);

        List<OverpassEvent> newEvents = track.collectOverpassEvents();
        assertTrue(newEvents.size() > 0, 
            "Should be able to add new events after clearing");

        System.out.println("New events after clear and re-simulate: " + newEvents.size());
    }

    @Test
    @DisplayName("Sequential Simulations Should Accumulate Then Clean Events")
    void testSequentialSimulations() {
        ObservableList<TLE> list = new ObservableList<>();
        list.add(iss);

        // 6-hour propagation window
        RealTimeSatelliteTrackingModule track = new RealTimeSatelliteTrackingModule(6 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(list, track);

        AbsoluteDate startDate = new AbsoluteDate(2026, 2, 1, 0, 0, 0, TimeScalesFactory.getUTC());
        
        // First simulation
        track.simulateInitial(startDate);
        int count1 = track.collectOverpassEvents().size();
        System.out.println("After 1st simulation (T+0h): " + count1 + " events");

        // Second simulation 1 hour later
        track.simulate(startDate.shiftedBy(1 * 60 * 60));
        int count2 = track.collectOverpassEvents().size();
        System.out.println("After 2nd simulation (T+1h): " + count2 + " events");

        // Third simulation 2 hours later
        track.simulate(startDate.shiftedBy(2 * 60 * 60));
        int count3 = track.collectOverpassEvents().size();
        System.out.println("After 3rd simulation (T+2h): " + count3 + " events");

        // Fourth simulation 3 hours later (should start cleaning old events)
        track.simulate(startDate.shiftedBy(3 * 60 * 60));
        int count4 = track.collectOverpassEvents().size();
        System.out.println("After 4th simulation (T+3h): " + count4 + " events");

        // Fifth simulation 4 hours later (more old events cleaned)
        track.simulate(startDate.shiftedBy(4 * 60 * 60));
        int count5 = track.collectOverpassEvents().size();
        System.out.println("After 5th simulation (T+4h): " + count5 + " events");

        // Later simulations should not keep growing unbounded
        assertTrue(count5 <= count2 + 3, 
            "Event count should not grow unbounded due to cleanup");
    }

    @Test
    @DisplayName("Memory Should Not Grow Unbounded Over Long Period")
    void testMemoryManagement() {
        ObservableList<TLE> list = new ObservableList<>();
        list.add(iss);

        RealTimeSatelliteTrackingModule track = new RealTimeSatelliteTrackingModule(6 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(list, track);

        AbsoluteDate currentDate = new AbsoluteDate(2026, 2, 1, 0, 0, 0, TimeScalesFactory.getUTC());
        
        // Initial simulation
        track.simulateInitial(currentDate);

        // Simulate over a "week" with 6-hour intervals
        int maxEventCount = 0;
        for (int i = 0; i < 28; i++) { // 7 days * 4 simulations per day
            currentDate = currentDate.shiftedBy(6 * 60 * 60);
            track.simulate(currentDate);
            
            int eventCount = track.collectOverpassEvents().size();
            maxEventCount = Math.max(maxEventCount, eventCount);
        }

        int finalEventCount = track.collectOverpassEvents().size();

        // Final count should be reasonable (not accumulated over entire week)
        assertTrue(finalEventCount < 20, 
            "Event count should not accumulate unbounded. Final count: " + finalEventCount);
        
        assertTrue(maxEventCount < 30, 
            "Maximum event count should be bounded. Max seen: " + maxEventCount);

        System.out.println("Final event count after 1 week simulation: " + finalEventCount);
        System.out.println("Maximum event count seen: " + maxEventCount);
    }
}
