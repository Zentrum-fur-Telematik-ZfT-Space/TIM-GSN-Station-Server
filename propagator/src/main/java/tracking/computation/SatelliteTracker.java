/*
 * @(#)SatelliteTracker.java 1.1 2026/01/30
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
import java.util.concurrent.atomic.AtomicBoolean;

import org.hipparchus.ode.events.Action;
import org.hipparchus.util.FastMath;

import org.orekit.propagation.analytical.tle.TLE;
import org.orekit.propagation.analytical.tle.TLEPropagator;
import org.orekit.propagation.events.EventDetector;
import org.orekit.propagation.events.handlers.EventHandler;
import org.orekit.propagation.SpacecraftState;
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
 * Central coordinator for satellite tracking, propagation, and antenna pointing
 * calculations.
 * <p>
 * This class serves as the primary hub for satellite tracking operations,
 * managing the lifecycle of TLE-based propagators and coordinating multiple
 * tracking modules. It bridges the gap between raw satellite orbital data
 * (TLEs) and practical tracking outputs such as antenna pointing angles and
 * spacecraft states.
 * </p>
 * <p>
 * <b>Core Responsibilities:</b>
 * <ul>
 * <li><b>Propagator Management:</b> Creates and maintains TLE propagators for
 * all tracked satellites</li>
 * <li><b>Module Coordination:</b> Manages multiple tracking modules (live,
 * batch, mock) and routes FOV events to the active module</li>
 * <li><b>State Calculation:</b> Computes satellite positions and velocities at
 * any given time</li>
 * <li><b>Antenna Pointing:</b> Calculates azimuth and elevation angles for
 * ground station tracking</li>
 * <li><b>TLE Updates:</b> Responds to changes in the satellite catalog by
 * recreating propagators</li>
 * </ul>
 * </p>
 * <p>
 * <b>Architecture Pattern:</b> The tracker implements an observer pattern for
 * TLE updates and an event handler pattern for FOV events. When the TLE list
 * changes, propagators are automatically regenerated. When FOV events occur
 * during propagation, they are routed to the currently active tracking module.
 * </p>
 * <p>
 * <b>Thread Safety:</b> This class coordinates between potentially concurrent
 * operations (propagation threads, TLE updates, state queries). The active
 * module tracking ensures FOV events are only handled by modules actively
 * performing propagation. State calculations are thread-safe as they use
 * immutable propagators.
 * </p>
 * <p>
 * <b>Test Mode Support:</b> In test mode, antenna pointing returns fixed
 * configured values rather than calculated positions, allowing system testing
 * without active satellite tracking.
 * </p>
 * 
 * @see SatelliteTrackingModule
 * @see TLEPropagator
 * @see PropagatorFactory
 * @see AntennaPointing
 * 
 * @version 1.1 30th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class SatelliteTracker implements EventHandler, ArrayEvent<TLE> {

    /**
     * Observable list of all tracked satellites represented by their TLEs.
     * <p>
     * This list is monitored for changes; when satellites are added, removed, or
     * updated, the tracker automatically regenerates propagators to reflect the new
     * catalog state. The list is immutable from the tracker's perspective.
     * </p>
     */
    private final ReadOnlyObservableList<TLE> tleList;

    /**
     * Data structure mapping satellites to their corresponding TLE propagators.
     * <p>
     * Provides efficient lookup of propagators by either TLE object or NORAD ID.
     * Automatically regenerated whenever the TLE list changes to maintain
     * synchronization between the satellite catalog and available propagators.
     * </p>
     */
    private volatile SatelliteDataBinding<TLEPropagator> propagators;

    /**
     * Factory responsible for creating configured TLE propagators with ground
     * station parameters.
     * <p>
     * The factory encapsulates the complex setup required for propagation,
     * including ground station location (latitude, longitude, altitude), minimum
     * elevation angle, and FOV event detector configuration. All propagators
     * created by this tracker share these common configuration parameters.
     * </p>
     */
    private final PropagatorFactory factory;

    /**
     * Registry of tracking modules indexed by their class type.
     * <p>
     * Allows registration of multiple tracking modules (e.g.,
     * {@code RealTimeSatelliteTrackingModule},
     * {@code BatchSatelliteTrackingModule}, {@code MockSatelliteTrackingModule})
     * and efficient retrieval by type. Only one module is typically active
     * (computing) at any given time.
     * </p>
     */
    private final HashMap<Class, SatelliteTrackingModule> modules;

    /**
     * Reference to the currently active tracking module performing computation.
     * <p>
     * This field is set by tracking modules when they begin propagation and
     * cleared when they complete. It enables efficient routing of FOV events
     * to the correct module without iterating through all registered modules.
     * </p>
     * <p>
     * <b>Thread Safety:</b> This field should only be accessed/modified by
     * tracking modules during their computation lifecycle. Modules set this
     * reference before propagation and clear it after completion.
     * </p>
     */
    private volatile SatelliteTrackingModule activeModule;

    // dirty flag (atomic for correct read-reset semantics)
    private final AtomicBoolean catalogUpdated = new AtomicBoolean(false);

    /**
     * Constructs a satellite tracker with default configuration.
     * <p>
     * This convenience constructor loads ground station parameters (latitude,
     * longitude, altitude, minimum elevation) from the system configuration file
     * and delegates to the full constructor.
     * </p>
     * 
     * @param satellites the observable list of TLEs representing all satellites to
     *                   track; must not be null. Changes to this list will
     *                   automatically trigger propagator regeneration
     * @param modules    variable number of tracking modules to register with this
     *                   tracker; each module will be initialized and made available
     *                   for use. Common modules include real-time, batch, and mock
     *                   tracking
     * @throws NullPointerException if satellites is null
     * @see Config#getGroundStation()
     */
    public SatelliteTracker(ReadOnlyObservableList<TLE> satellites,
            SatelliteTrackingModule... modules) {
        this(Config.get(), satellites, modules);
    }

    /**
     * Constructs a satellite tracker with explicit configuration.
     * <p>
     * This private constructor extracts ground station parameters from the provided
     * configuration and delegates to the full constructor. It serves as an
     * intermediate step in the constructor chain to separate configuration loading
     * from tracker initialization.
     * </p>
     * 
     * @param config     the deserialized configuration containing ground station
     *                   parameters; must not be null and must contain valid ground
     *                   station data
     * @param satellites the observable list of TLEs representing all satellites to
     *                   track; must not be null
     * @param modules    variable number of tracking modules to register with this
     *                   tracker
     * @throws NullPointerException if config or satellites is null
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
     * Constructs a satellite tracker with explicit ground station parameters.
     * <p>
     * This is the primary constructor that performs the complete tracker
     * initialization:
     * <ol>
     * <li>Validates all input parameters</li>
     * <li>Stores the TLE list and subscribes to its change notifications</li>
     * <li>Creates the propagator factory with ground station parameters</li>
     * <li>Generates initial propagators for all satellites in the list</li>
     * <li>Initializes and registers all provided tracking modules</li>
     * </ol>
     * </p>
     * <p>
     * <b>Ground Station Parameters:</b> The latitude, longitude, altitude, and
     * minimum elevation define the observer's location and visibility constraints.
     * The minimum elevation determines at what angle above the horizon satellites
     * become "visible" and trigger FOV events.
     * </p>
     * <p>
     * <b>Module Initialization:</b> Each module is initialized with a reference to
     * this tracker, allowing it to access propagators and TLE data. Modules are
     * indexed by their class type for efficient retrieval.
     * </p>
     * 
     * @param latitude         the geographic latitude of the ground station in
     *                         degrees; valid range is -90 to +90 (negative for
     *                         south, positive for north)
     * @param longitude        the geographic longitude of the ground station in
     *                         degrees; valid range is -180 to +180 (negative for
     *                         west, positive for east)
     * @param altitude         the altitude of the ground station above sea level in
     *                         meters; must be non-negative
     * @param minimumElevation the minimum elevation angle in degrees above the
     *                         horizon at which satellites are considered visible;
     *                         typical values range from 0 to 30 degrees. Higher
     *                         values exclude low-elevation passes
     * @param satellites       the observable list of TLEs representing all
     *                         satellites to track; must not be null. Changes
     *                         trigger automatic propagator regeneration
     * @param modules          variable number of tracking modules to register; each
     *                         module provides different tracking capabilities
     *                         (real-time, batch, mock)
     * @throws NullPointerException     if satellites is null
     * @throws IllegalArgumentException if latitude, longitude, altitude, or
     *                                  minimumElevation are out of valid ranges
     * @see PropagatorFactory
     * @see SatelliteTrackingModule#initialize(SatelliteTracker)
     */
    public SatelliteTracker(double latitude, double longitude, double altitude,
            double minimumElevation, ReadOnlyObservableList<TLE> satellites,
            SatelliteTrackingModule... modules) {

        // Validation
        if (satellites == null) {
            throw new NullPointerException("Satellites list cannot be null");
        }
        if (latitude < -90.0 || latitude > 90.0) {
            throw new IllegalArgumentException(
                    "Latitude must be between -90 and +90 degrees, got: " + latitude);
        }
        if (longitude < -180.0 || longitude > 180.0) {
            throw new IllegalArgumentException(
                    "Longitude must be between -180 and +180 degrees, got: " + longitude);
        }
        if (altitude < 0.0) {
            throw new IllegalArgumentException(
                    "Altitude must be non-negative, got: " + altitude);
        }
        if (minimumElevation < -90 || minimumElevation > 90.0) {
            throw new IllegalArgumentException(
                    "Minimum elevation must be between -90 and 90 degrees, got: " + minimumElevation);
        }

        tleList = satellites;
        factory = new PropagatorFactory(latitude, longitude, altitude, minimumElevation, this);
        tleList.subscribe(this);
        onAnyChange();

        this.modules = new HashMap<>();
        if (modules != null) {
            for (SatelliteTrackingModule module : modules) {
                if (module != null) {
                    module.initialize(this);
                    this.modules.put(module.getClass(), module);
                }
            }
        }

        this.activeModule = null;
    }

    /**
     * Handles changes to the TLE list by regenerating all propagators.
     * <p>
     * This callback method is automatically invoked when the observable TLE list
     * changes (satellites added, removed, or updated). It ensures that the
     * propagator collection remains synchronized with the current satellite catalog
     * by recreating all propagators from the updated TLE list.
     * </p>
     * <p>
     * <b>Performance Note:</b> Regenerating propagators is a relatively lightweight
     * operation as TLE propagators primarily store orbital parameters rather than
     * computed trajectories. However, any cached propagation results in tracking
     * modules may become invalid and should be cleared.
     * </p>
     * <p>
     * This method is called:
     * <ul>
     * <li>During initial tracker construction</li>
     * <li>Whenever the subscribed TLE list changes</li>
     * </ul>
     * </p>
     * 
     * @see ArrayEvent#onAnyChange()
     * @see SatelliteDataBindingPropagator
     */
    @Override
    public void onAnyChange() {
        this.propagators = new SatelliteDataBindingPropagator(factory, tleList);
        DebugLogger.printLogString("Created SatelliteDataBindingPropagator");

        // Set the flag BEFORE clearing events. simulate() polls this atomically at
        // the top of its run, so even if it enters between the flag-set and the
        // clearAllEvents() below, it will redo the clear at the start of the next
        // cycle — a belt-and-suspenders guarantee.
        catalogUpdated.set(true);

        // at the startup, modules is null
        if (this.modules != null) {
            for (SatelliteTrackingModule module : this.modules.values()) {
                if (module != null && module instanceof LiveSatelliteTrackingModule liveModule) {
                    liveModule.clearAllEvents();
                    DebugLogger.printLogString("Cached events have been cleared");
                }
            }
        }

        DebugLogger.printLogString("TLE list change has been recognized at SatelliteTracker");
    }

    /**
     * Atomically checks whether the TLE catalogue has changed since the last
     * call and resets the flag in one operation.
     *
     * <p>A return value of {@code true} means the caller must discard any cached
     * events and re-propagate from scratch. Using
     * {@link AtomicBoolean#getAndSet} ensures that two concurrent callers cannot
     * both see {@code true}.
     *
     * @return {@code true} if {@link #onAnyChange()} fired since the last time
     *         this method returned {@code true}
     */
    public boolean pollCatalogUpdated() {
        return catalogUpdated.getAndSet(false);
    }

    /**
     * Calculates the current spacecraft state for a specific satellite.
     * <p>
     * This convenience method computes the satellite's position, velocity, and
     * other orbital parameters at the current system time. It delegates to
     * {@link #calculateState(int, AbsoluteDate)} using the current time as the
     * calculation moment.
     * </p>
     * 
     * @param targetSatellite the NORAD catalog number uniquely identifying the
     *                        satellite; must correspond to a satellite in the
     *                        tracked TLE list
     * @return the computed spacecraft state containing position, velocity, mass,
     *         attitude, and other orbital parameters at the current time;
     *         {@code null} if the NORAD ID is not found in the tracker's satellite
     *         catalog
     * @see #calculateState(int, AbsoluteDate)
     * @see SpacecraftState
     */
    public SpacecraftState calculateCurrentState(int targetSatellite) {
        return calculateState(targetSatellite, now());
    }

    /**
     * Calculates the spacecraft state for a specific satellite at a given time.
     * <p>
     * This method propagates the satellite's orbital elements (from its TLE) to
     * compute its complete state at the specified moment. The state includes
     * position and velocity in the inertial reference frame, along with other
     * orbital parameters.
     * </p>
     * <p>
     * <b>Propagation Accuracy:</b> TLE-based propagation (SGP4/SDP4) is most
     * accurate near the TLE epoch. Accuracy decreases for times far from the epoch,
     * typically becoming unreliable beyond 1-2 weeks.
     * </p>
     * <p>
     * <b>Performance:</b> State calculation is relatively fast (milliseconds) as it
     * uses analytical propagation rather than numerical integration.
     * </p>
     * 
     * @param targetSatellite the NORAD catalog number uniquely identifying the
     *                        satellite; must correspond to a satellite in the
     *                        tracked TLE list
     * @param date            the absolute date and time for which to calculate the
     *                        state; accuracy is best when this is close to the TLE
     *                        epoch
     * @return the computed spacecraft state at the specified time; {@code null} if
     *         the NORAD ID is not found in the tracker's satellite catalog or if
     *         date is null
     * @see TLEPropagator#propagate(AbsoluteDate)
     * @see SpacecraftState
     */
    public SpacecraftState calculateState(int targetSatellite, AbsoluteDate date) {
        if (date == null) {
            DebugLogger.printWarnString("Cannot calculate state with null date");
            return null;
        }

        TLEPropagator propagator = propagators.get(targetSatellite);
        if (propagator == null) {
            DebugLogger.printWarnString(
                    "No propagator found for satellite NORAD ID: " + targetSatellite);
            return null;
        }

        return propagator.propagate(date);
    }

    /**
     * Calculates the current antenna pointing angles for tracking a specific
     * satellite.
     * <p>
     * This convenience method computes the azimuth and elevation angles required
     * for the ground station antenna to point at the satellite at the current
     * system time. It delegates to
     * {@link #calculateAntennaPointing(int, AbsoluteDate)} using the current time.
     * </p>
     * <p>
     * <b>Test Mode:</b> When the system is in test mode, this method returns fixed
     * azimuth and elevation values from the configuration rather than calculated
     * positions.
     * </p>
     * 
     * @param targetSatellite the NORAD catalog number of the satellite to track;
     *                        must correspond to a satellite in the tracked TLE list
     * @return antenna pointing data containing azimuth (0-2π radians, measured
     *         clockwise from north), elevation (0-π/2 radians above horizon), and
     *         the calculation timestamp; {@code null} if the satellite is not found
     * @see #calculateAntennaPointing(int, AbsoluteDate)
     * @see AntennaPointing
     */
    public AntennaPointing calculateAntennaPointing(int targetSatellite) {
        return calculateAntennaPointing(targetSatellite, now());
    }

    /**
     * Calculates the antenna pointing angles for tracking a specific satellite at a
     * given time.
     * <p>
     * This method computes the azimuth and elevation angles required for the ground
     * station antenna to point at the satellite at the specified moment. The
     * calculation transforms the satellite's position from the inertial reference
     * frame to the ground station's topocentric frame.
     * </p>
     * <p>
     * <b>Test Mode Behavior:</b> When
     * {@code Config.get().getGsnSystem().getTestMode()} is {@code true}, this
     * method bypasses calculation and returns fixed azimuth and elevation values
     * from the configuration. This allows system testing without requiring actual
     * satellite tracking.
     * </p>
     * <p>
     * <b>Coordinate System:</b>
     * <ul>
     * <li><b>Azimuth:</b> Angle in radians (0 to 2π) measured clockwise from true
     * north. 0 = North, π/2 = East, π = South, 3π/2 = West</li>
     * <li><b>Elevation:</b> Angle in radians (0 to π/2) above the horizon. 0 =
     * horizon, π/2 = zenith (directly overhead)</li>
     * </ul>
     * </p>
     * <p>
     * <b>Visibility:</b> The returned pointing is valid regardless of whether the
     * satellite is actually visible (above minimum elevation). Callers should check
     * elevation against the configured minimum if visibility is required.
     * </p>
     * 
     * @param targetSatellite the NORAD catalog number of the satellite to track;
     *                        must correspond to a satellite in the tracked TLE list
     * @param date            the absolute date and time for which to calculate
     *                        pointing angles; must not be null
     * @return antenna pointing data containing azimuth and elevation in radians,
     *         plus the calculation timestamp; in test mode, returns configured
     *         fixed values; {@code null} if the satellite is not found, date is
     *         null, or state calculation fails
     * @see AntennaPointing
     * @see PropagatorFactory#groundStationFrame
     */
    public AntennaPointing calculateAntennaPointing(int targetSatellite, AbsoluteDate date) {
        if (date == null) {
            DebugLogger.printWarnString("Cannot calculate antenna pointing with null date");
            return null;
        }

        if (Config.get().getGsnSystem().getTestMode()) {
            return new AntennaPointing(
                    FastMath.toRadians(Config.get().getGroundStation().getAz()),
                    FastMath.toRadians(Config.get().getGroundStation().getEl()),
                    date);
        }

        SpacecraftState state = calculateState(targetSatellite, date);
        if (state == null) {
            DebugLogger.printWarnString(
                    "Cannot calculate antenna pointing: state is null for satellite " + targetSatellite);
            return null;
        }

        double azimuth = factory.getGroundStationFrame().getAzimuth(
                state.getPosition(),
                state.getFrame(),
                date);
        double elevation = factory.getGroundStationFrame().getElevation(
                state.getPosition(),
                state.getFrame(),
                date);

        return new AntennaPointing(azimuth, elevation, date);
    }

    /**
     * Handles field of view (FOV) events by routing them to the currently active
     * tracking module.
     * <p>
     * This event handler is invoked by Orekit's propagation system when a satellite
     * crosses the FOV boundary (enters or exits the ground station's visible area).
     * The tracker acts as a dispatcher, forwarding the event to the tracking module
     * that is currently performing computation.
     * </p>
     * <p>
     * <b>Module Selection:</b> The tracker checks the active module reference. If
     * a module is active and computing, the event is routed directly to it. This
     * provides efficient O(1) event routing without iterating through all
     * registered
     * modules.
     * </p>
     * <p>
     * <b>Thread Safety:</b> The {@code activeModule} field is volatile, ensuring
     * visibility across threads. The active module is responsible for setting and
     * clearing this reference during its computation lifecycle.
     * </p>
     * <p>
     * <b>Error Handling:</b> If an event occurs when no module is actively
     * computing (which should not happen in normal operation), a warning is logged
     * and {@code Action.STOP} is returned to halt propagation.
     * </p>
     * 
     * @param state       Orekit's description of the satellite state at the FOV
     *                    crossing, including position, velocity, time, and
     *                    reference frame
     * @param fovDetector the event detector that triggered this callback; typically
     *                    the FOV detector configured in the propagator factory
     * @param entering    {@code true} if the satellite is entering the FOV (rising
     *                    above minimum elevation); {@code false} if leaving
     *                    (setting below minimum elevation)
     * @return the action returned by the active tracking module, instructing the
     *         propagator how to proceed (typically {@code CONTINUE} or
     *         {@code STOP}); returns {@code Action.STOP} if no module is computing
     * @see EventHandler#eventOccurred(SpacecraftState, EventDetector, boolean)
     * @see SatelliteTrackingModule#handleFOVEvent(SpacecraftState, boolean)
     */
    @Override
    public Action eventOccurred(SpacecraftState state, EventDetector fovDetector,
            boolean entering) {

        SatelliteTrackingModule active = activeModule;
        if (active != null && active.isComputing()) {
            return active.handleFOVEvent(state, entering);
        }

        DebugLogger.printWarnString(
                "FOV event occurred, but no module is actively computing");
        return Action.STOP;
    }

    /**
     * Sets the currently active tracking module.
     * <p>
     * This method should be called by tracking modules when they begin propagation
     * to register themselves as the active module. This enables efficient event
     * routing without searching through all registered modules.
     * </p>
     * <p>
     * <b>Usage:</b> Tracking modules should call this with {@code this} when
     * starting computation and {@code null} when finishing.
     * </p>
     * 
     * @param module the tracking module that is now active, or {@code null} to
     *               clear the active module
     */
    public void setActiveModule(SatelliteTrackingModule module) {
        this.activeModule = module;
    }

    /**
     * Retrieves a registered tracking module by its class type.
     * <p>
     * This generic method provides type-safe access to tracking modules registered
     * with the tracker. It allows clients to obtain specific module implementations
     * without casting.
     * </p>
     * <p>
     * <b>Usage Example:</b>
     * 
     * <pre>{@code
     * RealTimeSatelliteTrackingModule liveModule = tracker
     *         .getModule(RealTimeSatelliteTrackingModule.class);
     * if (liveModule != null) {
     *     liveModule.simulate();
     * }
     * }</pre>
     * </p>
     * 
     * @param <T>    the type of the tracking module; must extend
     *               {@link SatelliteTrackingModule}
     * @param target the class object representing the desired module type
     * @return the requested tracking module if registered; {@code null} if no
     *         module of the specified type has been registered with this tracker
     *         or if target is null
     */
    public <T extends SatelliteTrackingModule> T getModule(Class<T> target) {
        if (target == null) {
            return null;
        }
        SatelliteTrackingModule module = modules.get(target);
        return module != null ? (T) module : null;
    }

    /**
     * Returns the observable list of all tracked satellites.
     * <p>
     * This list is read-only from the caller's perspective to maintain tracker
     * integrity. Changes to the underlying list (if mutable) will trigger automatic
     * propagator regeneration via the {@link #onAnyChange()} callback.
     * </p>
     * 
     * @return read-only observable list of TLEs for all tracked satellites; never
     *         {@code null}, but may be empty if no satellites are being tracked
     */
    public ReadOnlyObservableList<TLE> getTLEs() {
        return tleList;
    }

    /**
     * Retrieves the TLE propagator for a specific satellite identified by its TLE.
     * <p>
     * This method provides direct access to Orekit's propagator for a satellite,
     * allowing advanced operations such as custom event detection or manual
     * propagation.
     * </p>
     * 
     * @param tle the Two Line Element set identifying the satellite; must match a
     *            TLE in the tracker's catalog (typically compared by NORAD ID)
     * @return the TLEPropagator configured for the specified satellite;
     *         {@code null} if the TLE is not found in the tracker's catalog or if
     *         tle is null
     * @see TLEPropagator
     */
    public TLEPropagator getPropagator(TLE tle) {
        if (tle == null) {
            return null;
        }
        return propagators.get(tle);
    }

    /**
     * Retrieves the TLE propagator for a specific satellite identified by its NORAD
     * ID.
     * <p>
     * This method provides direct access to Orekit's propagator for a satellite,
     * allowing advanced operations such as custom event detection or manual
     * propagation.
     * </p>
     * 
     * @param noradID the NORAD catalog number uniquely identifying the satellite
     * @return the TLEPropagator configured for the specified satellite;
     *         {@code null} if the NORAD ID is not found in the tracker's catalog
     * @see TLEPropagator
     */
    public TLEPropagator getPropagator(int noradID) {
        return propagators.get(noradID);
    }

    /**
     * Returns the complete collection of all satellite propagators.
     * <p>
     * This read-only binding provides access to all propagators managed by the
     * tracker, useful for operations that need to iterate over all tracked
     * satellites or access the propagator collection as a whole.
     * </p>
     * 
     * @return read-only data binding containing all TLE propagators indexed by both
     *         TLE and NORAD ID; never {@code null}, but may be empty if no
     *         satellites are tracked
     * @see ReadOnlySatelliteDataBinding
     */
    public ReadOnlySatelliteDataBinding<TLEPropagator> getPropagators() {
        return propagators;
    }

    /**
     * Returns the propagator factory used to create configured propagators.
     * <p>
     * The factory encapsulates ground station parameters and provides access to
     * shared resources such as the ground station reference frame and FOV event
     * detector. This is primarily used by tracking modules that need to access
     * these configuration details.
     * </p>
     * 
     * @return the propagator factory containing ground station configuration and
     *         detector setup; never {@code null}
     * @see PropagatorFactory
     */
    public PropagatorFactory getFactory() {
        return factory;
    }
}
