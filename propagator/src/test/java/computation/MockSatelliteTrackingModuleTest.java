/*
 * @(#)MockSatelliteTrackingModuleTest.java 1.1 2026/01/30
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
import tracking.computation.MockSatelliteTrackingModule;
import tracking.computation.SatelliteTracker;
import utility.SatelliteUtility;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Test suite for MockSatelliteTrackingModule.
 * <p>
 * Tests the mock tracking module's ability to create synthetic overpass events
 * for testing purposes. The module uses hard-coded TLEs (provided by config/test
 * setup) and creates full-duration events spanning the propagation horizon.
 * </p>
 * <p>
 * <b>Key Behaviors Tested:</b>
 * <ul>
 * <li>Creates new event for each simulation cycle</li>
 * <li>Events span the full propagation horizon</li>
 * <li>Old events are deleted immediately after they end</li>
 * <li>Subscribers are notified on each simulation</li>
 * <li>Events are sequential and non-overlapping</li>
 * </ul>
 * </p>
 */
@DisplayName("Mock Satellite Tracking Module Tests")
class MockSatelliteTrackingModuleTest {

    private static TLE mockSatellite;

    @BeforeAll
    static void Setup() {
        SatelliteUtility.setupOrekit("../ext/orekit-data");
        
        // Create a test TLE (in real usage, this would be provided by config)
        // Using a geostationary-like TLE for testing
        mockSatellite = new TLE(
            "1 99999U 99999A   26030.50000000  .00000000  00000-0  00000+0 0  9999",
            "2 99999   0.0000   0.0000 0000001   0.0000   0.0000  1.00273791000019"
        );
    }

    @Test
    @DisplayName("Mock module should use tracker's satellites")
    void testUsesTrackerSatellites() {
        // Create tracker with test satellite
        ObservableList<TLE> satelliteList = new ObservableList<>();
        satelliteList.add(mockSatellite);
        
        // 24-hour propagation horizon (typical test mode)
        MockSatelliteTrackingModule mockModule = new MockSatelliteTrackingModule(24 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(satelliteList, mockModule);

        // Simulate
        AbsoluteDate startDate = new AbsoluteDate(2025, 1, 1, 0, 0, 0, TimeScalesFactory.getUTC());
        int count = mockModule.simulateInitial(startDate);

        // Should simulate 1 satellite (from tracker's list)
        assertEquals(1, count, "Should simulate satellites from tracker's list");

        // Should have created one event
        List<OverpassEvent> events = mockModule.collectOverpassEvents();
        assertEquals(1, events.size(), "Should have created one mock event");

        // Event should be for the satellite in tracker's list
        OverpassEvent event = events.get(0);
        assertNotNull(event.getTLE(), "Event should have TLE");
        assertEquals(mockSatellite.getSatelliteNumber(), event.getTLE().getSatelliteNumber(), 
            "Event should be for satellite in tracker's list");

        System.out.println("Mock module correctly uses tracker's satellite");
        System.out.println("Satellite NORAD ID: " + event.getTLE().getSatelliteNumber());
    }

    @Test
    @DisplayName("Mock module should work with empty satellite list")
    void testWithEmptySatelliteList() {
        // Create tracker with empty list
        ObservableList<TLE> emptyList = new ObservableList<>();
        
        MockSatelliteTrackingModule mockModule = new MockSatelliteTrackingModule(24 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(emptyList, mockModule);

        AbsoluteDate startDate = new AbsoluteDate(2025, 1, 1, 0, 0, 0, TimeScalesFactory.getUTC());
        int count = mockModule.simulateInitial(startDate);

        // Should simulate 0 satellites
        assertEquals(0, count, "Should simulate 0 satellites when list is empty");

        // Should have no events
        List<OverpassEvent> events = mockModule.collectOverpassEvents();
        assertEquals(0, events.size(), "Should have no events when no satellites");

        System.out.println("Mock module correctly handles empty satellite list");
    }

    @Test
    @DisplayName("Each simulation should create a NEW event (with immediate cleanup)")
    void testCreatesNewEventEachSimulation() {
        ObservableList<TLE> satelliteList = new ObservableList<>();
        satelliteList.add(mockSatellite);
        
        MockSatelliteTrackingModule mockModule = new MockSatelliteTrackingModule(24 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(satelliteList, mockModule);

        AbsoluteDate startDate = new AbsoluteDate(2025, 1, 1, 0, 0, 0, TimeScalesFactory.getUTC());

        // First simulation at T=0h
        mockModule.simulateInitial(startDate);
        List<OverpassEvent> eventsAfterFirst = mockModule.collectOverpassEvents();
        assertEquals(1, eventsAfterFirst.size(), "Should have 1 event after first simulation");

        // Second simulation at T=24h (exactly when first event ends)
        // With immediate cleanup (>= 0.0), old event is removed BEFORE new one created
        AbsoluteDate secondStart = startDate.shiftedBy(24 * 60 * 60);
        mockModule.simulate(secondStart);
        List<OverpassEvent> eventsAfterSecond = mockModule.collectOverpassEvents();
        assertEquals(1, eventsAfterSecond.size(), 
            "Should have 1 event after second simulation (old deleted, new created)");

        // Verify it's a different event (different time)
        OverpassEvent firstEvent = eventsAfterFirst.get(0);
        OverpassEvent secondEvent = eventsAfterSecond.get(0);
        assertFalse(firstEvent.getEnterState().getDate().equals(secondEvent.getEnterState().getDate()),
            "Second event should be different from first (different start time)");

        // Third simulation at T=48h
        AbsoluteDate thirdStart = startDate.shiftedBy(48 * 60 * 60);
        mockModule.simulate(thirdStart);
        List<OverpassEvent> eventsAfterThird = mockModule.collectOverpassEvents();
        assertEquals(1, eventsAfterThird.size(), 
            "Should have 1 event after third simulation (immediate cleanup)");

        System.out.println("Events after simulation 1 (T=0h): " + eventsAfterFirst.size());
        System.out.println("Events after simulation 2 (T=24h): " + eventsAfterSecond.size());
        System.out.println("Events after simulation 3 (T=48h): " + eventsAfterThird.size());
        System.out.println("Each simulation creates a NEW event, old ones immediately deleted");
    }

    @Test
    @DisplayName("Each event should span the full propagation horizon")
    void testEventSpansFullHorizon() {
        ObservableList<TLE> satelliteList = new ObservableList<>();
        satelliteList.add(mockSatellite);
        
        long horizonSeconds = 24 * 60 * 60; // 24 hours
        MockSatelliteTrackingModule mockModule = new MockSatelliteTrackingModule(horizonSeconds);
        SatelliteTracker tracker = new SatelliteTracker(satelliteList, mockModule);

        AbsoluteDate startDate = new AbsoluteDate(2025, 1, 1, 0, 0, 0, TimeScalesFactory.getUTC());
        mockModule.simulateInitial(startDate);

        List<OverpassEvent> events = mockModule.collectOverpassEvents();
        assertEquals(1, events.size(), "Should have one event");
        OverpassEvent event = events.get(0);

        // Verify event has both states
        assertTrue(event.hasEnterState(), "Event should have enter state");
        assertTrue(event.hasLeaveState(), "Event should have leave state");

        // Verify duration equals propagation horizon
        double durationSeconds = event.getLeaveState().getDate()
            .durationFrom(event.getEnterState().getDate());
        
        assertEquals(horizonSeconds, durationSeconds, 1.0, // 1 second tolerance
            "Event duration should equal propagation horizon (24 hours)");

        // Verify times
        AbsoluteDate enterTime = event.getEnterState().getDate();
        AbsoluteDate leaveTime = event.getLeaveState().getDate();
        
        assertTrue(Math.abs(enterTime.durationFrom(startDate)) < 1.0,
            "Enter time should be at simulation start");
        
        assertTrue(Math.abs(leaveTime.durationFrom(startDate.shiftedBy(horizonSeconds))) < 1.0,
            "Leave time should be at simulation end (start + horizon)");

        System.out.println("Event enter time: " + enterTime);
        System.out.println("Event leave time: " + leaveTime);
        System.out.println("Event duration: " + (durationSeconds / 3600.0) + " hours");
        System.out.println("Event spans full 24-hour propagation horizon");
    }

    @Test
    @DisplayName("Old events should be deleted immediately after they end")
    void testImmediateEventCleanup() {
        ObservableList<TLE> satelliteList = new ObservableList<>();
        satelliteList.add(mockSatellite);
        
        MockSatelliteTrackingModule mockModule = new MockSatelliteTrackingModule(24 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(satelliteList, mockModule);

        AbsoluteDate startDate = new AbsoluteDate(2025, 1, 1, 0, 0, 0, TimeScalesFactory.getUTC());

        // First simulation: creates event 0h-24h
        mockModule.simulateInitial(startDate);
        assertEquals(1, mockModule.collectOverpassEvents().size(), "Should have 1 event");

        // Second simulation at exactly T=24h (when first event ends)
        // Cleanup runs with >= 0.0, so duration of 0.0 triggers deletion
        AbsoluteDate exactEnd = startDate.shiftedBy(24 * 60 * 60);
        mockModule.simulate(exactEnd);
        
        List<OverpassEvent> eventsAfter = mockModule.collectOverpassEvents();
        assertEquals(1, eventsAfter.size(), 
            "Should have 1 event (old deleted immediately, new created)");
        
        // Verify it's the new event (24h-48h), not the old one (0h-24h)
        OverpassEvent currentEvent = eventsAfter.get(0);
        AbsoluteDate enterTime = currentEvent.getEnterState().getDate();
        
        assertTrue(Math.abs(enterTime.durationFrom(exactEnd)) < 1.0,
            "Event should start at T=24h (the new event), not T=0h (old event)");

        System.out.println("Event after cleanup starts at: " + enterTime);
        System.out.println("Expected start time: " + exactEnd);
        System.out.println("Old event immediately deleted, new event created");
    }

    @Test
    @DisplayName("Subscribers should be notified for each simulation")
    void testSubscriberNotification() {
        ObservableList<TLE> satelliteList = new ObservableList<>();
        satelliteList.add(mockSatellite);
        
        MockSatelliteTrackingModule mockModule = new MockSatelliteTrackingModule(24 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(satelliteList, mockModule);

        AtomicInteger notificationCount = new AtomicInteger(0);
        AtomicInteger totalEventsReceived = new AtomicInteger(0);

        mockModule.subscribeOnNewOverpassFound(events -> {
            notificationCount.incrementAndGet();
            totalEventsReceived.set(events.size());
        });

        AbsoluteDate startDate = new AbsoluteDate(2025, 1, 1, 0, 0, 0, TimeScalesFactory.getUTC());

        // First simulation
        mockModule.simulateInitial(startDate);
        assertEquals(1, notificationCount.get(), "Should be notified after first simulation");
        assertEquals(1, totalEventsReceived.get(), "Should receive 1 event");

        // Second simulation (old event deleted, new one created)
        mockModule.simulate(startDate.shiftedBy(24 * 60 * 60));
        assertEquals(2, notificationCount.get(), "Should be notified after second simulation");
        assertEquals(1, totalEventsReceived.get(), "Should receive 1 event (immediate cleanup)");

        System.out.println("Notifications received: " + notificationCount.get());
        System.out.println("Total events in last notification: " + totalEventsReceived.get());
        System.out.println("Subscribers properly notified (with immediate cleanup)");
    }

    @Test
    @DisplayName("Each simulation creates sequential non-overlapping events")
    void testSequentialEvents() {
        ObservableList<TLE> satelliteList = new ObservableList<>();
        satelliteList.add(mockSatellite);
        
        MockSatelliteTrackingModule mockModule = new MockSatelliteTrackingModule(24 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(satelliteList, mockModule);

        AbsoluteDate startDate = new AbsoluteDate(2025, 1, 1, 0, 0, 0, TimeScalesFactory.getUTC());

        // Track events created at each simulation
        mockModule.simulateInitial(startDate);
        OverpassEvent event1 = mockModule.collectOverpassEvents().get(0);
        
        mockModule.simulate(startDate.shiftedBy(24 * 60 * 60));
        OverpassEvent event2 = mockModule.collectOverpassEvents().get(0);
        
        mockModule.simulate(startDate.shiftedBy(48 * 60 * 60));
        OverpassEvent event3 = mockModule.collectOverpassEvents().get(0);

        // Verify each event is sequential (leave time of N equals enter time of N+1)
        AbsoluteDate leave1 = event1.getLeaveState().getDate();
        AbsoluteDate enter2 = event2.getEnterState().getDate();
        AbsoluteDate leave2 = event2.getLeaveState().getDate();
        AbsoluteDate enter3 = event3.getEnterState().getDate();
        
        assertTrue(Math.abs(leave1.durationFrom(enter2)) < 1.0,
            "Event 1 should end when event 2 starts");
        assertTrue(Math.abs(leave2.durationFrom(enter3)) < 1.0,
            "Event 2 should end when event 3 starts");

        System.out.println("Event 1: " + event1.getEnterState().getDate() + 
            " to " + event1.getLeaveState().getDate());
        System.out.println("Event 2: " + event2.getEnterState().getDate() + 
            " to " + event2.getLeaveState().getDate());
        System.out.println("Event 3: " + event3.getEnterState().getDate() + 
            " to " + event3.getLeaveState().getDate());
        System.out.println("Events are properly sequential and non-overlapping");
    }

    @Test
    @DisplayName("Module should work with different propagation horizons")
    void testDifferentPropagationHorizons() {
        // Use same test satellite for both
        ObservableList<TLE> satelliteList12h = new ObservableList<>();
        satelliteList12h.add(mockSatellite);
        
        ObservableList<TLE> satelliteList6h = new ObservableList<>();
        satelliteList6h.add(mockSatellite);
        
        // Test with 12-hour horizon
        MockSatelliteTrackingModule module12h = new MockSatelliteTrackingModule(12 * 60 * 60);
        SatelliteTracker tracker12h = new SatelliteTracker(satelliteList12h, module12h);
        
        AbsoluteDate startDate = new AbsoluteDate(2025, 1, 1, 0, 0, 0, TimeScalesFactory.getUTC());
        module12h.simulateInitial(startDate);
        
        OverpassEvent event12h = module12h.collectOverpassEvents().get(0);
        double duration12h = event12h.getLeaveState().getDate()
            .durationFrom(event12h.getEnterState().getDate());
        
        assertEquals(12 * 60 * 60, duration12h, 1.0, 
            "12-hour horizon should create 12-hour event");

        // Test with 6-hour horizon
        MockSatelliteTrackingModule module6h = new MockSatelliteTrackingModule(6 * 60 * 60);
        SatelliteTracker tracker6h = new SatelliteTracker(satelliteList6h, module6h);
        
        module6h.simulateInitial(startDate);
        
        OverpassEvent event6h = module6h.collectOverpassEvents().get(0);
        double duration6h = event6h.getLeaveState().getDate()
            .durationFrom(event6h.getEnterState().getDate());
        
        assertEquals(6 * 60 * 60, duration6h, 1.0, 
            "6-hour horizon should create 6-hour event");

        System.out.println("12-hour event duration: " + (duration12h / 3600) + " hours");
        System.out.println("6-hour event duration: " + (duration6h / 3600) + " hours");
        System.out.println("Works correctly with different propagation horizons");
    }
}
