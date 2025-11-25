/*
 * @(#)SatelliteTracker.java 1.0 2025/11/20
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

import java.util.HashMap;

import org.hipparchus.ode.events.Action;
import org.hipparchus.util.FastMath;

import org.orekit.propagation.SpacecraftState;
import org.orekit.propagation.analytical.tle.TLE;
import org.orekit.propagation.analytical.tle.TLEPropagator;
import org.orekit.propagation.events.EventDetector;
import org.orekit.propagation.events.handlers.EventHandler;
import org.orekit.time.AbsoluteDate;

import data.eventinterfaces.ArrayEvent;
import data.eventinterfaces.ReadOnlyObservableList;
import tracking.data.AntennaPointing;
import tracking.data.ReadOnlySatelliteDataBinding;
import tracking.data.SatelliteDataBinding;
import tracking.data.SatelliteDataBindingPropagator;
import tracking.PropagatorFactory;
import utility.config.Config;
import utility.debug.DebugLogger;

import static utility.SatelliteUtility.now;

/**
 * Class providing the ability to track existing overpass event for a ground
 * station. EventHandler registered with FOV EventDetector registered with
 * (Orekit) TLEPropagator. Handler fun eventOccured triggered during (SSA
 * Propagator's) Propagate Thread when FOV Detector detects FOV Event while
 * (Orekit) TLEPropagator propagates satellite state.
 * 
 * @version 1.0 20 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class SatelliteTracker implements EventHandler, ArrayEvent<TLE> {

    /** All active propagators and events for our tle set */
    private ReadOnlyObservableList<TLE> tleList;
    private SatelliteDataBinding<TLEPropagator> propagators;

    /** The factory handeling the complicated setup process we need to detect */
    private final PropagatorFactory factory;

    private final HashMap<Class, SatelliteTrackingModule> modules;

    /**
     * Constructor of this class.
     * 
     * @param satellites list of tles
     * @param modules    computing tracking-modules to use
     */
    public SatelliteTracker(ReadOnlyObservableList<TLE> satellites,
        SatelliteTrackingModule... modules) {
        this(Config.get(), satellites, modules);
    }

    /**
     * Constructor of this class with config argument.
     * 
     * @param config     deserialized configuration from file
     * @param satellites list of tles
     * @param modules    computing tracking-modules to use
     */
    private SatelliteTracker(Config config, ReadOnlyObservableList<TLE> satellites,
        SatelliteTrackingModule... modules) {
        this(config.getGroundStation().getLatitude(),
            config.getGroundStation().getLongitude(),
            config.getGroundStation().getAltitude(),
            config.getGroundStation().getMinimumElevation(),
            satellites,
            modules);

    }

    /**
     * Constructor of this class with ground station position and minimum elevation
     * arguments.
     * 
     * @param latitude         latitude of the ground station
     * @param longitude        longitude of the ground station
     * @param altitude         altitude of the ground station
     * @param minimumElevation elevation at which satellite tracking should start
     * @param satellites       list of tles
     * @param modules          computing tracking-modules to use
     */
    public SatelliteTracker(double latitude, double longitude, double altitude,
        double minimumElevation,
        ReadOnlyObservableList<TLE> satellites, SatelliteTrackingModule... modules) {

        tleList = satellites;
        factory = new PropagatorFactory(latitude, longitude, altitude, minimumElevation, this);
        tleList.subscribe(this);
        onAnyChange();

        this.modules = new HashMap<>();
        for (SatelliteTrackingModule module : modules) {
            module.initialize(this);
            this.modules.put(module.getClass(), module);
        }
    }

    /**
     * Gets updated TLE list.
     */
    @Override
    public void onAnyChange() {
        propagators = new SatelliteDataBindingPropagator(factory, tleList);
        DebugLogger.printLogString("TLE list change has been recognized at SatelliteTracker");
    }

    /**
     * Propagates the current state for the satellite.
     * 
     * @param targetSatellite the noradID of the satellite we will calculate the
     *                        state for
     * @return null if we don't know the tle, SpacecraftState otherwise
     */
    public SpacecraftState calculateCurrentState(int targetSatellite) {
        return calculateState(targetSatellite, now());
    }

    /**
     * Propagates the current State for the satellite.
     * 
     * @param targetSatellite the noradID of the satellite we will calculate the
     *                        state for
     * @param date            the exact moment in time we will calculate the state
     *                        for
     * @return null if we don't know the tle, SpacecraftState otherwise
     */
    public SpacecraftState calculateState(int targetSatellite, AbsoluteDate date) {
        TLEPropagator propagator = propagators.get(targetSatellite);
        if (propagator == null)
            return null;

        return propagator.propagate(date);
    }

    /**
     * Calculates the pointing of the antenna in radians.
     * 
     * @param targetSatellite the satellite to track
     * @return antenna pointing data class/record
     */
    public AntennaPointing calculateAntennaPointing(int targetSatellite) {
        return calculateAntennaPointing(targetSatellite, now());
    }

    /**
     * Calculates the pointing of the antenna in radians.
     * 
     * @param targetSatellite the satellite to track
     * @param date            the date for which to calculate the tracking for
     * @return antenna pointing data class/record
     */
    public AntennaPointing calculateAntennaPointing(int targetSatellite, AbsoluteDate date) {
        if (Config.get().getGsnSystem().getTestMode()) {
            return new AntennaPointing(FastMath.toRadians(Config.get().getGroundStation().getAz()),
                FastMath.toRadians(Config.get().getGroundStation().getEl()), date);
        }
        SpacecraftState state = calculateState(targetSatellite, date);

        double azimuth = factory.groundStationFrame.getAzimuth(state.getPosition(), state.getFrame(),
            date);
        double elevation = factory.groundStationFrame.getElevation(state.getPosition(), state.getFrame(),
            date);
        return new AntennaPointing(azimuth, elevation, date);
    }

    /**
     * The event handler for when a satellite steps into or leaves the ground
     * station's field of view.
     * 
     * @param state    the current state of the satellite
     * @param entering true if the satellite is entering the ground station's field
     *                 of view, false when leaving
     */
    @Override
    public Action eventOccurred(SpacecraftState state, EventDetector fovDetector,
        boolean entering) {

        for (SatelliteTrackingModule module : modules.values()) {
            if (module.isComputing())
                return module.handleFOVEvent(state, entering);
        }
        DebugLogger.printWarnString("Event occurred, but no one is Computing");
        return Action.STOP;
    }

    /**
     * Gets the specified computing tracking-module if present.
     * 
     * @param <T>    type of the tracking-module
     * @param target class of the tracking-module
     * @return null if requested module has not been registered, requested module
     *         otherwise
     */
    public <T extends SatelliteTrackingModule> T getModule(Class<T> target) {
        SatelliteTrackingModule module = modules.get(target);
        return module != null ? (T) module : null;
    }

    /** Gets internal list of all present tles. */
    public ReadOnlyObservableList<TLE> getTLEs() {
        return tleList;
    }

    /**
     * Gets Orekit's TLEPropagator of satellite with provided tle.
     * 
     * @param tle tle of the satellite
     * @return satellite's associated TLEPropagator
     */
    public TLEPropagator getPropagator(TLE tle) { return propagators.get(tle); }

    /**
     * Gets Orekit's TLEPropagator of satellite with provided noradID.
     * 
     * @param noradId norad id of the satellite
     * @return satellite's associated TLEPropagator
     */
    public TLEPropagator getPropagator(int noradID) { return propagators.get(noradID); }

    /**
     * Gets observable list of all present propagators.
     */
    public ReadOnlySatelliteDataBinding<TLEPropagator> getPropagators() { return propagators; }

    /** Gets factory object. */
    public PropagatorFactory getFactory() { return factory; }
}
