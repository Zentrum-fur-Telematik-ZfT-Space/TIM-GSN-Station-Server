/*
 * @(#)LiveSatelliteTrackingModule.java 1.1 2026/01/30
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
import java.util.Collections;
import java.util.List;

import org.orekit.propagation.analytical.tle.TLE;
import org.orekit.time.AbsoluteDate;

import tracking.data.SatelliteDataBinding;
import tracking.OverpassEvent;
import tracking.OverpassEventHandler;

import static utility.SatelliteUtility.now;

/**
 * Abstract base class for live satellite tracking modules that continuously
 * propagate satellites from the current point in time.
 * <p>
 * This module extends {@link SatelliteTrackingModule} to provide real-time
 * tracking capabilities with periodic propagation updates. Unlike batch
 * tracking, live tracking modules maintain a rolling window of future overpass
 * predictions that advances with each simulation cycle.
 * </p>
 * <p>
 * <b>Key Features:</b>
 * <ul>
 * <li><b>Multiple event storage:</b> Stores all complete overpass events within
 * the propagation horizon for each satellite using list-based storage</li>
 * <li><b>Event subscription:</b> Supports observer pattern for overpass events,
 * allowing external handlers to subscribe and receive notifications</li>
 * <li><b>Continuous propagation:</b> Maintains rolling window of future
 * predictions
 * that advances with each simulation cycle</li>
 * <li><b>Flexible cleanup:</b> Provides methods to clear events when needed
 * (e.g., on time offset changes)</li>
 * </ul>
 * </p>
 * <p>
 * <b>Event Storage Architecture:</b>
 * Events are organized in a two-level structure:
 * <ul>
 * <li><b>Outer level:</b> {@link SatelliteDataBinding} maps satellites (by TLE)
 * to their event collections</li>
 * <li><b>Inner level:</b> Each satellite has a {@code List<OverpassEvent>}
 * containing all detected overpasses</li>
 * </ul>
 * This architecture allows:
 * <ul>
 * <li>Efficient lookup of events by satellite</li>
 * <li>Storage of multiple overpass events per satellite</li>
 * <li>Automatic cleanup when satellites are removed from tracking</li>
 * </ul>
 * </p>
 * <p>
 * <b>Propagation Cycle:</b>
 * <ol>
 * <li>Initial simulation: {@link #simulateInitial()} propagates all satellites
 * for the full propagation horizon from the current time</li>
 * <li>Periodic updates: {@link #simulate()} repeatedly propagates from the
 * current
 * time, maintaining continuous coverage</li>
 * <li>Event notification: After each simulation, registered subscribers are
 * notified of all detected events</li>
 * </ol>
 * </p>
 * <p>
 * Concrete implementations must define the specific propagation strategy by
 * implementing {@link #simulate(AbsoluteDate)} and
 * {@link #simulateInitial(AbsoluteDate)}.
 * </p>
 * 
 * @see SatelliteTrackingModule
 * @see OverpassEvent
 * @see OverpassEventHandler
 * @see RealTimeSatelliteTrackingModule
 * @see MockSatelliteTrackingModule
 * @see SatelliteDataBinding
 * 
 * @version 1.1 30th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public abstract class LiveSatelliteTrackingModule extends SatelliteTrackingModule {

    /**
     * The end time of the most recent simulation cycle.
     * <p>
     * This timestamp is used to determine the start point for the next simulation
     * cycle in some implementations, ensuring continuous coverage without gaps or
     * overlaps in the propagation timeline. Updated after each successful
     * simulation.
     * </p>
     * <p>
     * <b>Note:</b> Some implementations may always propagate from the current time
     * rather than using this as the start point, depending on the tracking
     * strategy.
     * </p>
     */
    protected AbsoluteDate lastSimulationEnd;

    /**
     * Data structure binding overpass event lists to their corresponding
     * satellites.
     * <p>
     * Each satellite (identified by its TLE) maps to a {@code List<OverpassEvent>}
     * containing all detected overpass events within the propagation horizon. This
     * two-level structure allows:
     * <ul>
     * <li>Storage of multiple events per satellite (e.g., multiple passes in 24
     * hours)</li>
     * <li>Efficient lookup of all events for a specific satellite</li>
     * <li>Automatic cleanup when satellites are removed from the TLE list</li>
     * </ul>
     * </p>
     * <p>
     * The binding is initialized during {@link #initialize(SatelliteTracker)} and
     * subscribes to the TLE list for automatic synchronization.
     * </p>
     */
    protected SatelliteDataBinding<List<OverpassEvent>> events;

    /**
     * Duration in seconds defining how far into the future each propagation step
     * extends.
     * <p>
     * This propagation horizon determines the time span covered by each simulation
     * cycle. For example:
     * <ul>
     * <li>1800 seconds (30 minutes): Frequent updates, suitable for real-time
     * tracking</li>
     * <li>3600 seconds (1 hour): Balanced between update frequency and advance
     * notice</li>
     * <li>86400 seconds (24 hours): Long-term predictions with less frequent
     * updates</li>
     * </ul>
     * </p>
     * <p>
     * All overpass events within this time window from the current simulation start
     * are detected and stored.
     * </p>
     */
    protected long propagationHorizonSeconds;

    /**
     * List of registered event handlers that receive callbacks when new overpass
     * events are detected.
     * <p>
     * Handlers are notified after each propagation cycle completes, receiving the
     * complete set of detected events via {@link OverpassEventHandler#handleEvent}.
     * Multiple handlers can be registered and will all receive event notifications.
     * </p>
     * <p>
     * <b>Thread Safety:</b> If propagation occurs on a separate thread, handlers
     * must be thread-safe as they may be invoked concurrently with other
     * operations.
     * </p>
     * 
     * @see OverpassEventHandler
     * @see #subscribeOnNewOverpassFound(OverpassEventHandler)
     * @see #unsubscribeOnNewOverpassFound(OverpassEventHandler)
     */
    protected List<OverpassEventHandler> subscriber = new ArrayList<>();

    /**
     * Constructs a new live satellite tracking module with the specified
     * propagation horizon.
     * <p>
     * The propagation horizon defines how far into the future satellites will be
     * propagated during each simulation cycle. Longer horizons provide more advance
     * notice of overpasses but require more computation time and may be less
     * accurate
     * for distant predictions.
     * </p>
     * 
     * @param propagationHorizonSeconds the time horizon of the propagation in
     *                                  seconds;
     *                                  must be positive. Typical values:
     *                                  <ul>
     *                                  <li>1800 (30 min): High-frequency
     *                                  updates</li>
     *                                  <li>3600 (1 hour): Standard tracking</li>
     *                                  <li>86400 (24 hours): Daily predictions</li>
     *                                  </ul>
     * @throws IllegalArgumentException if propagationHorizonSeconds is not positive
     *                                  (implementation-dependent)
     */
    protected LiveSatelliteTrackingModule(long propagationHorizonSeconds) {
        this.propagationHorizonSeconds = propagationHorizonSeconds;
    }

    /**
     * Collects all currently known overpass events from all tracked satellites.
     * <p>
     * This method flattens the two-level event storage structure (satellites →
     * event lists)
     * into a single collection containing all events across all satellites. The
     * returned
     * list includes:
     * <ul>
     * <li>Past events that haven't been cleaned up yet</li>
     * <li>Current events (if any satellites are currently visible)</li>
     * <li>Future predicted events within the propagation horizon</li>
     * </ul>
     * </p>
     * <p>
     * <b>Use Cases:</b>
     * <ul>
     * <li>Notifying subscribers of all detected events</li>
     * <li>Generating reports of upcoming satellite passes</li>
     * <li>Analyzing overpass patterns across the satellite constellation</li>
     * <li>Debugging and logging the current tracking state</li>
     * </ul>
     * </p>
     * <p>
     * <b>Thread Safety:</b> This method creates a new collection, so modifications
     * to the returned list won't affect internal storage. However, if called during
     * propagation, it may capture an inconsistent snapshot of events.
     * </p>
     * 
     * @return immutable list of all overpass events across all satellites; may be
     *         empty if no events have been detected or if simulation has not yet
     *         run. Never returns {@code null}
     */
    public List<OverpassEvent> collectOverpassEvents() {
        List<OverpassEvent> allEvents = new ArrayList<>();

        for (TLE tle : tracker.getTLEs()) {
            List<OverpassEvent> satelliteEvents = events.get(tle);
            if (satelliteEvents != null) {
                allEvents.addAll(satelliteEvents);
            }
        }

        return Collections.unmodifiableList(allEvents);
    }

    /**
     * Clears all stored events for all satellites and reinitializes the event
     * binding.
     * <p>
     * This method removes all event data from the internal storage by recreating
     * the entire data binding structure. It's typically called when:
     * <ul>
     * <li>Time offset changes, invalidating all cached propagation data</li>
     * <li>A complete reset of the tracking state is needed</li>
     * <li>The TLE list has been updated and events need to be recalculated</li>
     * </ul>
     * </p>
     * <p>
     * <b>Implementation Details:</b> The method recreates the
     * {@link SatelliteDataBinding}
     * with the current TLE list from the tracker. This ensures:
     * <ul>
     * <li>Proper subscription to the TLE list for automatic cleanup</li>
     * <li>All event lists are completely discarded</li>
     * <li>Memory is freed from old event data</li>
     * <li>The binding is synchronized with the current satellite catalog</li>
     * </ul>
     * </p>
     * <p>
     * <b>Performance Note:</b> This operation is more thorough than clearing
     * individual
     * event lists, as it completely rebuilds the storage structure. However, it
     * ensures
     * the binding remains properly synchronized with the TLE list and is the safest
     * approach when a complete reset is needed.
     * </p>
     * <p>
     * <b>Thread Safety:</b> This method is not thread-safe. Callers must ensure
     * it's
     * not called concurrently with propagation or event access operations.
     * </p>
     */
    protected void clearAllEvents() {
        // Recreate the entire binding to ensure proper subscription and cleanup
        events = new SatelliteDataBinding<>(tracker.getTLEs());
    }

    /**
     * Registers an event handler to receive notifications when new overpass events
     * are detected.
     * <p>
     * The handler will be invoked after each propagation cycle completes, receiving
     * the complete set of detected events via
     * {@link OverpassEventHandler#handleEvent}.
     * Multiple handlers can be registered and will all receive event notifications.
     * </p>
     * <p>
     * <b>Invocation Timing:</b> Handlers are called after all satellites have been
     * propagated and all events have been detected/completed. This ensures handlers
     * receive a consistent snapshot of the overpass situation.
     * </p>
     * <p>
     * <b>Thread Safety:</b> If propagation occurs on a separate thread, the handler
     * must be thread-safe as it may be invoked concurrently with the caller's main
     * thread. Handlers should complete quickly to avoid blocking propagation.
     * </p>
     * 
     * @param handler the event handler to register for overpass event callbacks;
     *                must not be null
     * @throws NullPointerException if handler is null (implementation-dependent)
     * @see #unsubscribeOnNewOverpassFound(OverpassEventHandler)
     * @see OverpassEventHandler#handleEvent(List)
     */
    public void subscribeOnNewOverpassFound(OverpassEventHandler handler) {
        if (handler != null) {
            subscriber.add(handler);
        }
    }

    /**
     * Unregisters an event handler so it will no longer receive overpass event
     * notifications.
     * <p>
     * After removal, the handler will not be invoked for any future overpass
     * events. If the handler was not previously registered, this method has no
     * effect.
     * </p>
     * <p>
     * <b>Use Cases:</b>
     * <ul>
     * <li>Cleaning up handlers when a component is disposed</li>
     * <li>Temporarily disabling event notifications</li>
     * <li>Replacing a handler with an updated version</li>
     * </ul>
     * </p>
     * 
     * @param handler the event handler to unregister; must not be null
     * @return {@code true} if the handler was registered and successfully removed;
     *         {@code false} if the handler was not found in the subscriber list
     * @see #subscribeOnNewOverpassFound(OverpassEventHandler)
     */
    public boolean unsubscribeOnNewOverpassFound(OverpassEventHandler handler) {
        return subscriber.remove(handler);
    }

    /**
     * Performs satellite propagation starting from the specified time point.
     * <p>
     * This abstract method must be implemented by concrete subclasses to define the
     * specific propagation strategy. Implementations should:
     * <ul>
     * <li>Propagate all tracked satellites from the start time for the duration of
     * the propagation horizon</li>
     * <li>Detect and record any overpass events that occur during the propagation
     * window</li>
     * <li>Store multiple events per satellite if they occur within the window</li>
     * <li>Notify registered subscribers of newly detected events via
     * {@code subscriber.forEach(handler -> handler.handleEvent(events))}</li>
     * <li>Update {@link #lastSimulationEnd} to reflect the end of the propagation
     * window (if used)</li>
     * </ul>
     * </p>
     * <p>
     * <b>Event Handling:</b> Implementations should properly handle:
     * <ul>
     * <li>Multiple overpass events for a single satellite</li>
     * <li>Incomplete events (satellite already/still in FOV)</li>
     * <li>Backward/forward searches to complete partial events</li>
     * </ul>
     * </p>
     * 
     * @param start the absolute starting time for the propagation cycle
     * @return the number of satellites successfully simulated/propagated; may be
     *         less than the total number of tracked satellites if some propagations
     *         fail
     * @see #simulate()
     * @see #simulateInitial(AbsoluteDate)
     */
    public abstract int simulate(AbsoluteDate start);

    /**
     * Performs satellite propagation starting from the current time.
     * <p>
     * This convenience method invokes {@link #simulate(AbsoluteDate)} with the
     * current system time as the starting point. It is typically called
     * periodically by the propagation thread to maintain continuous tracking.
     * </p>
     * <p>
     * <b>Usage Pattern:</b>
     * 
     * <pre>{@code
     * // Initial simulation
     * module.simulateInitial();
     * 
     * // Periodic updates (e.g., every simulation interval)
     * while (running) {
     *     module.simulate(); // Uses current time
     *     Thread.sleep(simulationInterval * 1000);
     * }
     * }</pre>
     * </p>
     * 
     * @return the number of satellites successfully simulated/propagated
     * @see #simulate(AbsoluteDate)
     * @see #now()
     */
    public int simulate() {
        return simulate(now());
    }

    /**
     * Initializes the tracking module with a satellite tracker and prepares event
     * storage.
     * <p>
     * This method must be called before any simulation can occur. It performs the
     * following initialization steps:
     * <ol>
     * <li>Calls the superclass initialization to set up the base tracking
     * infrastructure</li>
     * <li>Creates the event data structure and binds it to all satellites in the
     * tracker's TLE list</li>
     * </ol>
     * </p>
     * <p>
     * <b>Event Storage Initialization:</b> The event binding is created with the
     * tracker's TLE list, which:
     * <ul>
     * <li>Sets up the two-level storage structure (satellites → event lists)</li>
     * <li>Subscribes to TLE list changes for automatic cleanup</li>
     * <li>Prepares empty event lists for each satellite (created on demand)</li>
     * </ul>
     * </p>
     * 
     * @param tracker the satellite tracker containing all TLEs and propagators to
     *                be monitored; must be fully initialized before passing to this
     *                method
     * @throws NullPointerException if tracker is null (implementation-dependent)
     * @see SatelliteTracker
     * @see SatelliteDataBinding
     */
    @Override
    public void initialize(SatelliteTracker tracker) {
        super.initialize(tracker);
        events = new SatelliteDataBinding<>(tracker.getTLEs());
    }

    /**
     * Performs the initial satellite propagation after module initialization.
     * <p>
     * This abstract method must be implemented by concrete subclasses to define the
     * initial propagation strategy. Unlike {@link #simulate(AbsoluteDate)}, this
     * method is called only once after initialization and may perform additional
     * setup tasks such as:
     * <ul>
     * <li>Propagating satellites for the full propagation horizon from the start
     * time</li>
     * <li>Establishing the baseline for future incremental propagations</li>
     * <li>Initializing {@link #lastSimulationEnd} to set up the propagation
     * cycle (if used)</li>
     * <li>Performing any one-time setup required before periodic simulations
     * begin</li>
     * </ul>
     * </p>
     * <p>
     * <b>Difference from Regular Simulation:</b> Some implementations may treat
     * initial simulation differently:
     * <ul>
     * <li>Record baseline time offset for detecting future changes</li>
     * <li>Perform more extensive event completion searches</li>
     * <li>Initialize tracking state that subsequent simulations will update</li>
     * </ul>
     * </p>
     * 
     * @param start the absolute starting time for the initial propagation;
     *              typically the current system time when the module is started
     * @return the number of satellites successfully simulated/propagated during
     *         initialization; may be less than the total if some propagations fail
     * @see #simulateInitial()
     * @see #simulate(AbsoluteDate)
     */
    public abstract int simulateInitial(AbsoluteDate start);

    /**
     * Performs the initial satellite propagation starting from the current time.
     * <p>
     * This convenience method invokes {@link #simulateInitial(AbsoluteDate)} with
     * the current system time as the starting point. It should be called once after
     * module initialization and before beginning periodic simulations with
     * {@link #simulate()}.
     * </p>
     * <p>
     * This method propagates all satellites for the full propagation horizon,
     * establishing the initial set of predicted overpass events and setting up the
     * baseline for subsequent incremental propagations.
     * </p>
     * 
     * @return the number of satellites successfully simulated/propagated during
     *         initialization
     * @see #simulateInitial(AbsoluteDate)
     * @see #now()
     */
    public int simulateInitial() {
        return simulateInitial(now());
    }

    // Getters

    /**
     * Returns the end time of the most recent simulation cycle.
     * <p>
     * This timestamp indicates the furthest point in time for which satellite
     * positions have been calculated. It serves as the starting point for the next
     * simulation cycle in some implementations, ensuring continuous coverage of the
     * propagation timeline.
     * </p>
     * <p>
     * <b>Note:</b> Some implementations may always propagate from the current time
     * rather than using this value, depending on their tracking strategy.
     * </p>
     * 
     * @return the absolute date representing when the last simulation ended, or
     *         {@code null} if no simulation has been performed yet
     */
    public AbsoluteDate getLastSimulationEnd() {
        return lastSimulationEnd;
    }
}
