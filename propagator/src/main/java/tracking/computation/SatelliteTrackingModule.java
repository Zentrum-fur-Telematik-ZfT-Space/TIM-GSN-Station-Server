/*
 * @(#)SatelliteTrackingModule.java 1.0 2025/11/20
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

import org.hipparchus.ode.events.Action;

import org.orekit.propagation.SpacecraftState;
import org.orekit.propagation.analytical.tle.TLE;

/**
 * Abstract base class defining capabilities of SatelliteTrackingModules.
 * 
 * @version 1.0 20 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public abstract class SatelliteTrackingModule {

    protected SatelliteTracker tracker;
    protected boolean activeComputation;
    protected TLE activeTLE;

    /**
     * Sets satellite tracker of this class.
     * 
     * @param tracker satellite tracker tracking overpassing satellites for specific
     *                ground station
     */
    public void initialize(SatelliteTracker tracker) { this.tracker = tracker; }

    /**
     * Event handler function when field of view event has been detected. This type
     * of event is automatically triggered by Orekit when a satellite comes into or
     * leaves the field of view of a ground station.
     * 
     * @param state    Orekit's description of a satellite state
     * @param entering flag indication wether the satellite is entering (raising
     *                 edge) the FOV
     * @return Action indicating to the propagator how to proceed
     */
    public abstract Action handleFOVEvent(SpacecraftState state, boolean entering);

    // Getters
    public boolean isComputing() { return activeComputation; }
    public SatelliteTracker getTracker() { return tracker; }
}
