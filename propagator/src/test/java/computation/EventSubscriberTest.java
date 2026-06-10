/*
 * @(#)EventSubscriberTest.java 1.1 2026/01/30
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
import tracking.OverpassEventHandler;
import tracking.computation.RealTimeSatelliteTrackingModule;
import tracking.computation.SatelliteTracker;
import utility.SatelliteUtility;
import utility.TestUtility;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Test suite for subscriber/event handler notification system.
 * <p>
 * Tests that registered handlers are properly notified when new overpass
 * events are detected during propagation.
 * </p>
 */
@DisplayName("Event Subscriber and Handler Tests")
class EventSubscriberTest {

    private static TLE iss;

    @BeforeAll
    static void Setup() {
        SatelliteUtility.setupOrekit("../ext/orekit-data");
        iss = TestUtility.CreateISSTLE();
    }

    @Test
    @DisplayName("Subscriber Should Be Notified After Simulation")
    void testSubscriberNotification() {
        ObservableList<TLE> list = new ObservableList<>();
        list.add(iss);

        RealTimeSatelliteTrackingModule track = new RealTimeSatelliteTrackingModule(12 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(list, track);

        // Track notification count
        AtomicInteger notificationCount = new AtomicInteger(0);
        List<OverpassEvent> receivedEvents = new ArrayList<>();

        // Subscribe to events
        OverpassEventHandler handler = events -> {
            notificationCount.incrementAndGet();
            receivedEvents.addAll(events);
        };
        track.subscribeOnNewOverpassFound(handler);

        // Run simulation
        AbsoluteDate startDate = new AbsoluteDate(2026, 2, 1, 0, 0, 0, TimeScalesFactory.getUTC());
        track.simulateInitial(startDate);

        // Handler should have been called
        assertEquals(1, notificationCount.get(), "Handler should be called once after simulation");
        assertTrue(receivedEvents.size() > 0, "Handler should receive events");

        System.out.println("Handler called: " + notificationCount.get() + " time(s)");
        System.out.println("Events received: " + receivedEvents.size());
    }

    @Test
    @DisplayName("Multiple Subscribers Should All Be Notified")
    void testMultipleSubscribers() {
        ObservableList<TLE> list = new ObservableList<>();
        list.add(iss);

        RealTimeSatelliteTrackingModule track = new RealTimeSatelliteTrackingModule(12 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(list, track);

        // Create three subscribers
        AtomicInteger count1 = new AtomicInteger(0);
        AtomicInteger count2 = new AtomicInteger(0);
        AtomicInteger count3 = new AtomicInteger(0);

        track.subscribeOnNewOverpassFound(events -> count1.incrementAndGet());
        track.subscribeOnNewOverpassFound(events -> count2.incrementAndGet());
        track.subscribeOnNewOverpassFound(events -> count3.incrementAndGet());

        // Run simulation
        AbsoluteDate startDate = new AbsoluteDate(2026, 2, 1, 0, 0, 0, TimeScalesFactory.getUTC());
        track.simulateInitial(startDate);

        // All handlers should be called
        assertEquals(1, count1.get(), "Handler 1 should be called");
        assertEquals(1, count2.get(), "Handler 2 should be called");
        assertEquals(1, count3.get(), "Handler 3 should be called");

        System.out.println("All three handlers were called successfully");
    }

    @Test
    @DisplayName("Unsubscribed Handler Should Not Be Notified")
    void testUnsubscribe() {
        ObservableList<TLE> list = new ObservableList<>();
        list.add(iss);

        RealTimeSatelliteTrackingModule track = new RealTimeSatelliteTrackingModule(12 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(list, track);

        AtomicInteger notificationCount = new AtomicInteger(0);
        OverpassEventHandler handler = events -> notificationCount.incrementAndGet();

        // Subscribe
        track.subscribeOnNewOverpassFound(handler);

        // Run simulation - should be notified
        AbsoluteDate startDate = new AbsoluteDate(2026, 2, 1, 0, 0, 0, TimeScalesFactory.getUTC());
        track.simulateInitial(startDate);
        assertEquals(1, notificationCount.get(), "Should be notified once");

        // Unsubscribe
        boolean removed = track.unsubscribeOnNewOverpassFound(handler);
        assertTrue(removed, "Unsubscribe should return true");

        // Run simulation again - should NOT be notified
        AbsoluteDate laterDate = startDate.shiftedBy(6 * 60 * 60);
        track.simulate(laterDate);
        assertEquals(1, notificationCount.get(), 
            "Should still be 1 (not notified after unsubscribe)");

        System.out.println("Handler was successfully unsubscribed");
    }

    @Test
    @DisplayName("Handler Should Receive Complete Event List")
    void testHandlerReceivesCompleteEventList() {
        ObservableList<TLE> list = new ObservableList<>();
        list.add(iss);

        RealTimeSatelliteTrackingModule track = new RealTimeSatelliteTrackingModule(24 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(list, track);

        List<OverpassEvent> handlerEvents = new ArrayList<>();
        track.subscribeOnNewOverpassFound(events -> handlerEvents.addAll(events));

        AbsoluteDate startDate = new AbsoluteDate(2026, 2, 1, 0, 0, 0, TimeScalesFactory.getUTC());
        track.simulateInitial(startDate);

        // Handler should receive same events as collectOverpassEvents()
        List<OverpassEvent> collectedEvents = track.collectOverpassEvents();

        assertEquals(collectedEvents.size(), handlerEvents.size(),
            "Handler should receive same number of events as collected");

        // Verify all events are complete
        for (OverpassEvent event : handlerEvents) {
            assertTrue(event.hasEnterState(), "Event should have enter state");
            assertTrue(event.hasLeaveState(), "Event should have leave state");
        }

        System.out.println("Handler received " + handlerEvents.size() + " complete events");
    }

    @Test
    @DisplayName("Handler Should Be Called For Each Simulation")
    void testHandlerCalledForEachSimulation() {
        ObservableList<TLE> list = new ObservableList<>();
        list.add(iss);

        RealTimeSatelliteTrackingModule track = new RealTimeSatelliteTrackingModule(6 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(list, track);

        AtomicInteger callCount = new AtomicInteger(0);
        track.subscribeOnNewOverpassFound(events -> callCount.incrementAndGet());

        AbsoluteDate currentDate = new AbsoluteDate(2026, 2, 1, 0, 0, 0, TimeScalesFactory.getUTC());

        // Run multiple simulations
        track.simulateInitial(currentDate);
        currentDate = currentDate.shiftedBy(6 * 60 * 60);
        track.simulate(currentDate);
        currentDate = currentDate.shiftedBy(6 * 60 * 60);
        track.simulate(currentDate);

        assertEquals(3, callCount.get(), "Handler should be called 3 times (once per simulation)");

        System.out.println("Handler was called " + callCount.get() + " times for 3 simulations");
    }

    @Test
    @DisplayName("Null Handler Should Be Ignored")
    void testNullHandlerIgnored() {
        ObservableList<TLE> list = new ObservableList<>();
        list.add(iss);

        RealTimeSatelliteTrackingModule track = new RealTimeSatelliteTrackingModule(12 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(list, track);

        // Subscribe with null - should not crash
        assertDoesNotThrow(() -> track.subscribeOnNewOverpassFound(null));

        // Simulation should still work
        AbsoluteDate startDate = new AbsoluteDate(2026, 2, 1, 0, 0, 0, TimeScalesFactory.getUTC());
        assertDoesNotThrow(() -> track.simulateInitial(startDate));

        System.out.println("Null handler was safely ignored");
    }

    @Test
    @DisplayName("Handler Exceptions Should Not Break Simulation")
    void testHandlerExceptionHandling() {
        ObservableList<TLE> list = new ObservableList<>();
        list.add(iss);

        RealTimeSatelliteTrackingModule track = new RealTimeSatelliteTrackingModule(12 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(list, track);

        AtomicInteger goodHandlerCount = new AtomicInteger(0);

        // Add handler that throws exception
        track.subscribeOnNewOverpassFound(events -> {
            throw new RuntimeException("Test exception");
        });

        // Add handler that should still be called
        track.subscribeOnNewOverpassFound(events -> goodHandlerCount.incrementAndGet());

        AbsoluteDate startDate = new AbsoluteDate(2026, 2, 1, 0, 0, 0, TimeScalesFactory.getUTC());

        // This may throw or may not depending on implementation
        // But the simulation itself should complete
        try {
            track.simulateInitial(startDate);
        } catch (RuntimeException e) {
            // Expected - handler threw exception
        }

        // Events should still be collected
        List<OverpassEvent> events = track.collectOverpassEvents();
        assertTrue(events.size() > 0, "Events should still be collected despite handler exception");

        System.out.println("Simulation completed despite handler exception");
        System.out.println("Events collected: " + events.size());
    }
}
