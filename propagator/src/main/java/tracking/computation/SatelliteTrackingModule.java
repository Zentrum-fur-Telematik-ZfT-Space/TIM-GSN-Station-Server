/*
 * @(#)SatelliteTrackingModule.java 1.1 2026/01/13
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

import org.orekit.propagation.analytical.tle.TLE;
import org.orekit.propagation.analytical.tle.TLEPropagator;
import org.orekit.propagation.events.EventDetector;
import org.orekit.propagation.SpacecraftState;

import data.eventinterfaces.ReadOnlyObservableList;
import tracking.OverpassEvent;

/**
 * Abstract base class for satellite tracking modules that handle propagation
 * and event detection.
 * <p>
 * This class serves as the foundation for different tracking strategies, each
 * implementing specific propagation and event handling logic. Concrete
 * implementations include:
 * <ul>
 * <li>{@link LiveSatelliteTrackingModule}: Base for real-time tracking with
 * rolling time windows</li>
 * <li>{@link RealTimeSatelliteTrackingModule}: Production real-time tracking
 * with FOV detection</li>
 * <li>{@link MockSatelliteTrackingModule}: Test mode tracking with synthetic
 * events</li>
 * <li>{@link BatchSatelliteTrackingModule}: On-demand propagation over custom
 * time ranges</li>
 * </ul>
 * </p>
 * <p>
 * <b>Module Lifecycle:</b>
 * <ol>
 * <li>Module is constructed with configuration parameters</li>
 * <li>{@link #initialize(SatelliteTracker)} is called to provide access to
 * propagators and TLEs</li>
 * <li>Module performs propagation, setting {@code activeComputation} flag
 * during processing</li>
 * <li>{@link #handleFOVEvent(SpacecraftState, boolean)} is called by Orekit
 * when FOV events occur</li>
 * </ol>
 * </p>
 * <p>
 * <b>Computation State Tracking:</b> The {@code activeComputation} flag serves
 * a critical role in coordinating between modules and ensuring proper event
 * routing. When {@code true}, it indicates this module is actively performing
 * propagation and should receive FOV events. This prevents events from being
 * handled by the wrong module in multi-module scenarios.
 * </p>
 * <p>
 * <b>Active TLE Context:</b> The {@code activeTLE} field maintains the current
 * satellite being propagated, allowing event handlers to associate detected FOV
 * events with the correct satellite. This is essential because Orekit's event
 * callbacks don't inherently include TLE information.
 * </p>
 * <p>
 * <b>Thread Safety:</b> Subclasses should be aware that FOV events may occur on
 * propagation threads. The {@code activeComputation} flag helps coordinate
 * access, but modules must ensure their event handling is thread-safe if
 * concurrent propagation is possible.
 * </p>
 * 
 * @see SatelliteTracker
 * @see LiveSatelliteTrackingModule
 * @see RealTimeSatelliteTrackingModule
 * @see MockSatelliteTrackingModule
 * @see BatchSatelliteTrackingModule
 * @see TLEPropagator
 * 
 * @version 1.1 13th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public abstract class SatelliteTrackingModule {

    /**
     * Reference to the parent satellite tracker providing access to propagators and
     * TLE data.
     * <p>
     * The tracker serves as the central coordinator, giving modules access to:
     * <ul>
     * <li>TLE propagators for all tracked satellites</li>
     * <li>The current catalog of satellites (TLE list)</li>
     * <li>Ground station configuration via the propagator factory</li>
     * <li>Other registered tracking modules</li>
     * </ul>
     * Set during initialization and remains constant throughout the module's
     * lifetime.
     * </p>
     */
    protected SatelliteTracker tracker;

    /**
     * Thread-safe flag indicating whether this module is currently performing active
     * propagation computation.
     * <p>
     * <b>Critical for Event Routing:</b> This flag is used by
     * {@link SatelliteTracker#eventOccurred} to determine which module should
     * handle FOV events. When {@code true}, FOV events detected during propagation
     * will be routed to this module's {@link #handleFOVEvent} method.
     * </p>
     * <p>
     * <b>Usage Pattern:</b>
     * 
     * <pre>{@code
     * activeComputation = true;
     * // perform propagation - any FOV events will be routed here
     * propagator.propagate(start, end);
     * activeComputation = false;
     * }</pre>
     * </p>
     * <p>
     * <b>Thread Safety:</b> In multi-threaded scenarios, this flag prevents race
     * conditions by ensuring only the module that initiated propagation handles the
     * resulting events.
     * </p>
     */
    protected volatile boolean activeComputation;

    /**
     * The TLE of the satellite currently being propagated.
     * <p>
     * This field provides context for FOV event handlers, allowing them to
     * associate detected events with the correct satellite. Orekit's event
     * callbacks provide spacecraft state but not the source TLE, so modules must
     * track this separately.
     * </p>
     * <p>
     * <b>Usage Pattern:</b> Set immediately before propagating a satellite, then
     * used within {@link #handleFOVEvent} to create or update events for the
     * correct satellite:
     * 
     * <pre>{@code
     * activeTLE = propagator.getTLE();
     * propagator.propagate(start, end);
     * // In handleFOVEvent: events.set(activeTLE, new OverpassEvent(...));
     * }</pre>
     * </p>
     * <p>
     * <b>Lifecycle:</b> Set at the start of each satellite's propagation and
     * typically cleared or overwritten when moving to the next satellite. May be
     * null when no propagation is in progress.
     * </p>
     */
    protected TLE activeTLE;

    /**
     * Initializes the tracking module with a reference to the parent satellite
     * tracker.
     * <p>
     * This method must be called before the module can perform any tracking
     * operations. It establishes the connection between the module and the tracker,
     * giving the module access to propagators, TLE data, and ground station
     * configuration.
     * </p>
     * <p>
     * <b>Called By:</b> {@link SatelliteTracker} during its construction, after all
     * modules have been created. This ensures modules are fully initialized before
     * any tracking begins.
     * </p>
     * <p>
     * <b>Subclass Extensions:</b> Concrete implementations may override this method
     * to perform additional initialization (e.g., creating data structures based on
     * the TLE list), but should call {@code super.initialize(tracker)} to ensure
     * proper setup.
     * </p>
     * 
     * @param tracker the satellite tracker that will coordinate this module's
     *                operations; provides access to propagators, TLEs, and ground
     *                station configuration. Must not be null
     * @throws NullPointerException if tracker is null (implementation-dependent)
     * @see SatelliteTracker#SatelliteTracker(double, double, double, double,
     *      ReadOnlyObservableList, SatelliteTrackingModule...)
     */
    public void initialize(SatelliteTracker tracker) { this.tracker = tracker; }

    /**
     * Handles field of view (FOV) events detected during satellite propagation.
     * <p>
     * This abstract method must be implemented by concrete tracking modules to
     * define how FOV crossing events are processed. The method is invoked
     * automatically by Orekit's event detection system (via
     * {@link SatelliteTracker#eventOccurred}) when a satellite crosses the ground
     * station's FOV boundary.
     * </p>
     * <p>
     * <b>Event Types:</b>
     * <ul>
     * <li><b>Entry (entering = true):</b> Satellite rises above the minimum
     * elevation angle and becomes visible to the ground station. Typically triggers
     * creation of a new {@link OverpassEvent} with the enter state.</li>
     * <li><b>Exit (entering = false):</b> Satellite drops below the minimum
     * elevation angle and leaves visibility. Typically completes an existing
     * {@link OverpassEvent} by setting the leave state.</li>
     * </ul>
     * </p>
     * <p>
     * <b>Implementation Guidelines:</b>
     * <ul>
     * <li>Use {@link #activeTLE} to identify which satellite triggered the
     * event</li>
     * <li>Return {@code Action.CONTINUE} to continue propagation through additional
     * events</li>
     * <li>Return {@code Action.STOP} to halt propagation immediately (e.g., when
     * event is complete)</li>
     * <li>Handle both entry and exit events appropriately for your module's
     * strategy</li>
     * <li>Consider thread safety if propagation may occur on multiple threads</li>
     * </ul>
     * </p>
     * <p>
     * <b>Propagation Context:</b> This method is only called when
     * {@link #activeComputation} is {@code true}, ensuring events are routed to the
     * module actively performing propagation.
     * </p>
     * <p>
     * <b>Example Implementations:</b>
     * <ul>
     * <li>{@link RealTimeSatelliteTrackingModule#handleFOVEvent}: Creates/completes
     * overpass events with different behavior for normal, backward, and forward
     * search modes</li>
     * <li>{@link BatchSatelliteTrackingModule#handleFOVEvent}: Collects events into
     * a stack for batch analysis</li>
     * <li>{@link MockSatelliteTrackingModule#handleFOVEvent}: Logs events for
     * debugging (typically not used as mock modules create synthetic events)</li>
     * </ul>
     * </p>
     * 
     * @param state    Orekit's complete description of the satellite state at the
     *                 FOV crossing moment, including:
     *                 <ul>
     *                 <li>Position and velocity vectors in the inertial reference
     *                 frame</li>
     *                 <li>Absolute date/time of the crossing</li>
     *                 <li>Reference frame information</li>
     *                 <li>Mass, attitude, and other orbital parameters</li>
     *                 </ul>
     *                 Must not be null
     * @param entering {@code true} if the satellite is entering the FOV (rising
     *                 edge, becoming visible); {@code false} if leaving the FOV
     *                 (falling edge, becoming invisible). Corresponds to the
     *                 satellite crossing above or below the configured minimum
     *                 elevation angle
     * @return action instructing Orekit's propagator how to proceed:
     *         <ul>
     *         <li>{@code Action.CONTINUE}: Continue propagation to detect
     *         additional events</li>
     *         <li>{@code Action.STOP}: Halt propagation immediately (event
     *         processing complete)</li>
     *         <li>{@code Action.RESET_STATE}: Reset and continue (rarely used)</li>
     *         <li>{@code Action.RESET_DERIVATIVES}: Reset derivatives and continue
     *         (rarely used)</li>
     *         </ul>
     * @see SpacecraftState
     * @see Action
     * @see OverpassEvent
     * @see SatelliteTracker#eventOccurred(SpacecraftState, EventDetector, boolean)
     */
    public abstract Action handleFOVEvent(SpacecraftState state, boolean entering);

    // Getters

    /**
     * Checks whether this module is currently performing active propagation
     * computation.
     * <p>
     * This method is primarily used by {@link SatelliteTracker} to determine which
     * module should handle FOV events. When {@code true}, it indicates this module
     * has initiated propagation and should receive any resulting FOV event
     * callbacks.
     * </p>
     * <p>
     * <b>Thread Safety Role:</b> In multi-module or multi-threaded scenarios, this
     * flag ensures proper event routing by identifying the active computation
     * context. Only the module that set {@code activeComputation = true} should
     * handle events triggered during that computation.
     * </p>
     * 
     * @return {@code true} if this module is actively performing propagation and
     *         should handle FOV events; {@code false} if the module is idle
     * @see SatelliteTracker#eventOccurred(SpacecraftState, EventDetector, boolean)
     */
    public boolean isComputing() { return activeComputation; }

    /**
     * Returns the satellite tracker that coordinates this module's operations.
     * <p>
     * Provides access to the parent tracker, which gives the module access to
     * propagators, TLE data, ground station configuration, and other registered
     * modules. This reference is set during initialization and remains constant.
     * </p>
     * 
     * @return the satellite tracker providing propagators and TLE data;
     *         {@code null} if {@link #initialize(SatelliteTracker)} has not been
     *         called yet
     * @see #initialize(SatelliteTracker)
     */
    public SatelliteTracker getTracker() { return tracker; }
}
