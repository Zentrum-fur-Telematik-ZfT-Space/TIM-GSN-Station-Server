/*
 * @(#)Propagator.java 1.0 2025/11/20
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
package core;

import java.rmi.Remote;

import data.registry.RegistryDataExtractable;
import data.session.SessionDataExtractable;
import data.session.SessionProvider;
import tracking.computation.RealTimeSatelliteTrackingModule;
import tracking.computation.BatchSatelliteTrackingModule;
import tracking.computation.LiveSatelliteTrackingModule;
import tracking.computation.SatelliteTracker;
import tracking.computation.MockSatelliteTrackingModule;
import utility.debug.DebugLogger;

/**
 * Class defining the characteristics of the propagator component of the GS.
 *
 * @version 1.0 20 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class Propagator implements SessionProvider, Remote {

    private final SatelliteTracker tracker;
    private final LiveSatelliteTrackingModule liveModule;
    private final boolean inTestMode;
    private RegistryDataExtractable registry;

    public final long propagationRate;
    public final long simulationRate;

    /**
     * Creates a new propagator which continually watches for new overpasses
     * 
     * @param registry        used to update tle's for propagation
     * @param propagationRate how far into the future one propagation step will look
     * @param simulationRate  how often we will propagate into the future, should be
     *                        around half of the propagation rate
     */
    public Propagator(RegistryDataExtractable registry, long propagationRate, long simulationRate,
        boolean inTestMode) {
        this.registry = registry;
        this.inTestMode = inTestMode;
        this.simulationRate = simulationRate;

        if (!inTestMode) {
            this.propagationRate = propagationRate;
            liveModule = new RealTimeSatelliteTrackingModule(propagationRate);
            tracker = new SatelliteTracker(registry.getAllTLEs(), liveModule,
                new BatchSatelliteTrackingModule());
        }
        else {
            this.propagationRate = 60L * 60L * 24L;
            liveModule = new MockSatelliteTrackingModule(propagationRate);
            tracker = new SatelliteTracker(registry.getAllTLEs(), liveModule);
        }
    }

    public Thread startPropagating() {
        Thread thread;
        thread = new Thread(this::propagate);
        thread.start();
        return thread;
    }

    public void propagate() {
        int startCount = liveModule.simulateInitial();
        DebugLogger.printLogString("Simulated " + startCount + " satellite(s) on startup.");

        while (!Thread.currentThread().isInterrupted()) {
            int simulationCount = liveModule.simulate();
            DebugLogger.printLogString("Simulated " + simulationCount + " Satellites");

            try {
                Thread.sleep(simulationRate * 1000);
            }
            catch (InterruptedException e) {
                DebugLogger.printErrorString(
                    "Propagate thread was interrupted, error is: " + e.getMessage());
                e.printStackTrace();
            }
        }
    }

    // Getters
    public LiveSatelliteTrackingModule getComputeModule() { return liveModule; }
    public SatelliteTracker getSatelliteTracker() { return tracker; }
    public boolean isInTestMode() { return inTestMode; }

    @Override
    public SessionDataExtractable getSession(int noradId) { return registry.getSession(noradId); }

    @Override
    public Iterable<SessionDataExtractable> getSessions() { return registry.getSessions(); }
}
