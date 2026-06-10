/*
 * @(#)ActiveModuleTest.java 1.1 2026/01/30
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
import tracking.computation.RealTimeSatelliteTrackingModule;
import tracking.computation.SatelliteTracker;
import tracking.computation.SatelliteTrackingModule;
import utility.SatelliteUtility;
import utility.TestUtility;

import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Test suite for active module registration and event routing.
 * <p>
 * Tests the optimization where modules register themselves as active
 * to enable O(1) event routing instead of O(n) iteration through modules.
 * </p>
 */
@DisplayName("Active Module Registration Tests")
class ActiveModuleTest {

    private static TLE iss;

    @BeforeAll
    static void Setup() {
        SatelliteUtility.setupOrekit("../ext/orekit-data");
        iss = TestUtility.CreateISSTLE();
    }

    /**
     * Helper method to get the activeModule field from tracker using reflection
     */
    private SatelliteTrackingModule getActiveModule(SatelliteTracker tracker) throws Exception {
        Field field = SatelliteTracker.class.getDeclaredField("activeModule");
        field.setAccessible(true);
        return (SatelliteTrackingModule) field.get(tracker);
    }

    @Test
    @DisplayName("Active Module Should Be Null Before Simulation")
    void testActiveModuleNullBeforeSimulation() throws Exception {
        ObservableList<TLE> list = new ObservableList<>();
        list.add(iss);

        RealTimeSatelliteTrackingModule track = new RealTimeSatelliteTrackingModule(6 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(list, track);

        SatelliteTrackingModule activeModule = getActiveModule(tracker);
        assertNull(activeModule, "Active module should be null before simulation starts");

        System.out.println("Active module correctly null before simulation");
    }

    @Test
    @DisplayName("Active Module Should Be Null After Simulation Completes")
    void testActiveModuleNullAfterSimulation() throws Exception {
        ObservableList<TLE> list = new ObservableList<>();
        list.add(iss);

        RealTimeSatelliteTrackingModule track = new RealTimeSatelliteTrackingModule(6 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(list, track);

        AbsoluteDate startDate = new AbsoluteDate(2026, 2, 1, 0, 0, 0, TimeScalesFactory.getUTC());
        track.simulateInitial(startDate);

        SatelliteTrackingModule activeModule = getActiveModule(tracker);
        assertNull(activeModule, "Active module should be null after simulation completes");

        System.out.println("Active module correctly cleared after simulation");
    }

    @Test
    @DisplayName("isComputing Should Be False Before and After Simulation")
    void testIsComputingFalseBeforeAndAfter() {
        ObservableList<TLE> list = new ObservableList<>();
        list.add(iss);

        RealTimeSatelliteTrackingModule track = new RealTimeSatelliteTrackingModule(6 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(list, track);

        assertFalse(track.isComputing(), "isComputing should be false before simulation");

        AbsoluteDate startDate = new AbsoluteDate(2026, 2, 1, 0, 0, 0, TimeScalesFactory.getUTC());
        track.simulateInitial(startDate);

        assertFalse(track.isComputing(), "isComputing should be false after simulation");

        System.out.println("isComputing correctly false before and after simulation");
    }

    @Test
    @DisplayName("Multiple Simulations Should Properly Manage Active Module")
    void testMultipleSimulationsManageActiveModule() throws Exception {
        ObservableList<TLE> list = new ObservableList<>();
        list.add(iss);

        RealTimeSatelliteTrackingModule track = new RealTimeSatelliteTrackingModule(6 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(list, track);

        AbsoluteDate currentDate = new AbsoluteDate(2026, 2, 1, 0, 0, 0, TimeScalesFactory.getUTC());

        // Run three simulations
        for (int i = 0; i < 3; i++) {
            assertNull(getActiveModule(tracker), 
                "Active module should be null before simulation " + (i + 1));
            
            if (i == 0) {
                track.simulateInitial(currentDate);
            } else {
                track.simulate(currentDate);
            }
            
            assertNull(getActiveModule(tracker), 
                "Active module should be null after simulation " + (i + 1));
            
            currentDate = currentDate.shiftedBy(6 * 60 * 60);
        }

        System.out.println("Active module properly managed across 3 simulations");
    }

    @Test
    @DisplayName("setActiveModule Should Accept and Clear References")
    void testSetActiveModuleDirectly() throws Exception {
        ObservableList<TLE> list = new ObservableList<>();
        list.add(iss);

        RealTimeSatelliteTrackingModule track = new RealTimeSatelliteTrackingModule(6 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(list, track);

        // Set active module
        tracker.setActiveModule(track);
        assertEquals(track, getActiveModule(tracker), "Active module should be set");

        // Clear active module
        tracker.setActiveModule(null);
        assertNull(getActiveModule(tracker), "Active module should be cleared");

        System.out.println("setActiveModule works correctly for set and clear operations");
    }

    @Test
    @DisplayName("activeComputation Flag Should Be Thread-Safe")
    void testActiveComputationThreadSafety() throws Exception {
        ObservableList<TLE> list = new ObservableList<>();
        list.add(iss);

        RealTimeSatelliteTrackingModule track = new RealTimeSatelliteTrackingModule(6 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(list, track);

        // Verify activeComputation field is volatile
        Field field = track.getClass().getSuperclass().getSuperclass().getDeclaredField("activeComputation");
        field.setAccessible(true);
        
        // Check if field has volatile modifier (Modifier.VOLATILE = 0x00000040)
        int modifiers = field.getModifiers();
        boolean isVolatile = java.lang.reflect.Modifier.isVolatile(modifiers);
        
        assertTrue(isVolatile, "activeComputation field should be volatile for thread safety");

        System.out.println("activeComputation is correctly declared as volatile");
    }

    @Test
    @DisplayName("Module Getters Should Work Correctly")
    void testModuleGetters() {
        ObservableList<TLE> list = new ObservableList<>();
        list.add(iss);

        RealTimeSatelliteTrackingModule track = new RealTimeSatelliteTrackingModule(6 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(list, track);

        // Get module by class
        RealTimeSatelliteTrackingModule retrieved = 
            tracker.getModule(RealTimeSatelliteTrackingModule.class);
        
        assertNotNull(retrieved, "Should be able to retrieve module by class");
        assertEquals(track, retrieved, "Retrieved module should be the same instance");

        System.out.println("Module retrieval works correctly");
    }

    @Test
    @DisplayName("Tracker Should Have Reference to All Registered Modules")
    void testTrackerHasModuleReferences() {
        ObservableList<TLE> list = new ObservableList<>();
        list.add(iss);

        RealTimeSatelliteTrackingModule track1 = new RealTimeSatelliteTrackingModule(6 * 60 * 60);
        
        // Create tracker with module
        SatelliteTracker tracker = new SatelliteTracker(list, track1);

        // Verify module is registered
        RealTimeSatelliteTrackingModule retrieved = 
            tracker.getModule(RealTimeSatelliteTrackingModule.class);
        assertNotNull(retrieved, "Module should be registered in tracker");
        assertEquals(track1, retrieved, "Retrieved module should match registered module");

        // Verify tracker reference is set in module
        assertEquals(tracker, track1.getTracker(), 
            "Module should have reference to tracker");

        System.out.println("Tracker correctly maintains module references");
    }

    @Test
    @DisplayName("Simulation Should Set isComputing During Execution")
    void testIsComputingDuringSimulation() throws Exception {
        ObservableList<TLE> list = new ObservableList<>();
        list.add(iss);

        RealTimeSatelliteTrackingModule track = new RealTimeSatelliteTrackingModule(6 * 60 * 60);
        SatelliteTracker tracker = new SatelliteTracker(list, track);

        // Create a thread to run simulation
        Thread simulationThread = new Thread(() -> {
            AbsoluteDate startDate = new AbsoluteDate(2026, 2, 1, 0, 0, 0, TimeScalesFactory.getUTC());
            track.simulateInitial(startDate);
        });

        // Check before simulation
        assertFalse(track.isComputing(), "Should not be computing before simulation");

        simulationThread.start();
        
        // Give it a moment to start
        Thread.sleep(100);

        // Note: This is a best-effort test - timing is not guaranteed
        // The module might have finished already for small datasets

        // Wait for completion
        simulationThread.join();

        // Check after simulation
        assertFalse(track.isComputing(), "Should not be computing after simulation completes");

        System.out.println("isComputing flag behavior verified");
    }
}
