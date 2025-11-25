/*
 * @(#)LiveSatelliteTrackingModule.java 1.0 2025/11/20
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
package tracking.computation;

import java.util.ArrayList;
import java.util.List;

import org.orekit.time.AbsoluteDate;

import tracking.OverpassEvent;
import tracking.OverpassEventHandler;
import tracking.data.SatelliteDataBinding;

import static utility.SatelliteUtility.now;

/**
 * Abstract base class for modules propagating from the current point in time
 * and notifying subscribers about found overpass events.
 *
 * @version 1.0 20 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public abstract class LiveSatelliteTrackingModule extends SatelliteTrackingModule {

    protected AbsoluteDate lastSimulationEnd;

    protected SatelliteDataBinding<OverpassEvent> events;

    /** How far one step will look into the future, in seconds */
    protected long propagationRate;

    /** All subscriber, that want to get callback on a detected overpass event */
    protected List<OverpassEventHandler> subscriber = new ArrayList<>();

    /**
     * Constructor of this class.
     * 
     * @param propagationRate horizon of the propagation
     */
    protected LiveSatelliteTrackingModule(long propagationRate) {
        this.propagationRate = propagationRate;
    }

    /**
     * Collecting all overpass events which were calculated by the tle propagators.
     * 
     * @return list of overpass events
     */
    public List<OverpassEvent> collectOverpassEvents() { return events.stream()
        .toList(); }

    /**
     * Adds a subscriber, so that it will receive overpass events.
     * 
     * @param handler event handler for overpass events
     */
    public void subscribeOnNewOverpassFound(OverpassEventHandler handler) {
        subscriber.add(handler);
    }

    /**
     * Removes a subscriber, so that it will no longer receive events.
     * 
     * @param handler event handler for overpass events
     */
    public void unsubscribeOnNewOverpassFound(OverpassEventHandler handler) {
        subscriber.remove(handler);
    }

    /**
     * Abstract method for simulating overpasses.
     * 
     * @param start start point for the simulation
     * @return number of successful simulations of individual propagators
     */
    public abstract int simulate(AbsoluteDate start);

    /**
     * Simulate the next few moments based on the propagation rate.
     * 
     * @return number of successful simulations of individual propagators
     */
    public int simulate() { return simulate(now()); }

    /**
     * Initializes tracker and events stored in this class.
     * 
     * @param tracker satellite tracker
     */
    @Override
    public void initialize(SatelliteTracker tracker) {
        super.initialize(tracker);
        events = new SatelliteDataBinding<>(tracker.getTLEs());
    }

    /**
     * Abstract method for a first simulation based on propagation rate after
     * initialization.
     * 
     * @param start
     * @return number of successful simulations of individual propagators
     */
    public abstract int simulateInitial(AbsoluteDate start);

    /**
     * Simulates from current point in time for the full propagation horizon while
     * making sure everything is set up.
     * 
     * @return number of successful simulations of individual propagators
     */
    public int simulateInitial() { return simulateInitial(now()); }

    // Getters
    public AbsoluteDate getLastSimulationEnd() { return lastSimulationEnd; }
}
