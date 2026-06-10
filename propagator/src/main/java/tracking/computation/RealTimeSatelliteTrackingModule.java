/*
 * @(#)RealTimeSatelliteTrackingModule.java 1.1 2026/01/30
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
import java.util.Arrays;
import java.util.List;

import org.hipparchus.ode.events.Action;

import org.orekit.propagation.analytical.tle.TLE;
import org.orekit.propagation.analytical.tle.TLEPropagator;
import org.orekit.propagation.events.EventDetector;
import org.orekit.propagation.SpacecraftState;
import org.orekit.time.AbsoluteDate;

import tracking.OverpassEvent;
import utility.config.Config;
import utility.debug.DebugLogger;

/**
 * Real-time satellite tracking module for continuous propagation and overpass
 * event detection.
 * <p>
 * This module extends {@link LiveSatelliteTrackingModule} to provide
 * production-ready real-time tracking with sophisticated event detection and
 * handling. Unlike mock tracking, this module uses Orekit's FOV (Field of View)
 * event detectors to identify actual satellite visibility periods as they enter
 * and exit the ground station's observable area.
 * </p>
 * <p>
 * <b>Key Features:</b>
 * <ul>
 * <li><b>Multiple event storage:</b> Stores all complete overpass events within
 * the propagation horizon for each satellite</li>
 * <li><b>Intelligent event detection:</b> Detects FOV entry and exit events in
 * real-time</li>
 * <li><b>Backward/forward search:</b> Automatically searches for missing enter
 * or leave states when events span beyond the propagation window</li>
 * <li><b>Time offset tracking:</b> Monitors and responds to system time
 * configuration changes</li>
 * <li><b>Efficient caching:</b> Avoids recalculating known future overpasses
 * that remain valid</li>
 * <li><b>Automatic cleanup:</b> Removes old events that are no longer within
 * the retention period</li>
 * <li><b>Edge case handling:</b> Properly handles events that start before or
 * end after the simulation window</li>
 * </ul>
 * </p>
 * <p>
 * <b>Propagation States:</b> The module operates in three distinct states
 * during propagation:
 * <ul>
 * <li>{@code NORMAL_PROPAGATION}: Standard forward propagation detecting new
 * events</li>
 * <li>{@code BACKWARD_SEARCH}: Searches backwards in time to find FOV entry for
 * ongoing events</li>
 * <li>{@code FORWARD_SEARCH}: Searches forward in time to find FOV exit for
 * ongoing events</li>
 * </ul>
 * </p>
 * <p>
 * <b>State Transition Diagram:</b>
 * 
 * <pre>
 * NORMAL_PROPAGATION:
 *   - Entry detected → Create incomplete event with enter state → CONTINUE
 *   - Exit detected (event exists) → Complete event with leave state → CONTINUE
 *   - Exit detected (no event) → Create incomplete event with leave state → CONTINUE
 * 
 * After NORMAL_PROPAGATION:
 *   - If event missing enter state → Switch to BACKWARD_SEARCH
 *   - If event missing leave state → Switch to FORWARD_SEARCH
 * 
 * BACKWARD_SEARCH:
 *   - Exit detected → CONTINUE (ignore, we're looking for entry)
 *   - Entry detected → Set enter state on existing event → STOP
 * 
 * FORWARD_SEARCH:
 *   - Entry detected → CONTINUE (ignore, we're looking for exit)
 *   - Exit detected → Set leave state on existing event → STOP
 * </pre>
 * </p>
 * <p>
 * <b>Event Lifecycle:</b>
 * <ol>
 * <li>Normal propagation detects FOV entry → creates incomplete event with
 * enter state</li>
 * <li>Normal propagation detects FOV exit → completes event with leave
 * state</li>
 * <li>If enter state missing (satellite already visible) → backward search for
 * entry</li>
 * <li>If leave state missing (satellite still visible) → forward search for
 * exit</li>
 * <li>Complete events are stored in the list for the propagation horizon</li>
 * <li>Old events are periodically cleaned up based on retention period</li>
 * </ol>
 * </p>
 * <p>
 * <b>Time Offset Handling:</b> When the system time offset changes (via
 * configuration), all cached propagation data is discarded and recalculated to
 * ensure accuracy with the new time reference.
 * </p>
 * 
 * @see LiveSatelliteTrackingModule
 * @see MockSatelliteTrackingModule
 * @see OverpassEvent
 * @see TLEPropagator
 * 
 * @version 1.1 30th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class RealTimeSatelliteTrackingModule extends LiveSatelliteTrackingModule {

    /**
     * Default time window for backward search when looking for FOV entry points.
     * Set to 1 hour (3600 seconds) to balance search coverage with performance.
     */
    private static final long BACKWARD_SEARCH_WINDOW_SECONDS = 3600; // 1 hour

    /**
     * Default time window for forward search when looking for FOV exit points. Set
     * to 1 hour (3600 seconds) to balance search coverage with performance.
     */
    private static final long FORWARD_SEARCH_WINDOW_SECONDS = 3600; // 1 hour

    /**
     * Retention period for completed overpass events in seconds. Events older than
     * this are removed during cleanup to prevent memory growth. Set to 2 hours
     * (7200 seconds) to retain recent history beyond the propagation horizon.
     */
    private static final long EVENT_RETENTION_PERIOD_SECONDS = 7200; // 2 hours

    /**
     * The last recorded time offset value from system configuration.
     * <p>
     * Used to detect changes in the configured time offset, which would require
     * discarding cached propagation data and recalculating all events.
     * </p>
     */
    private long lastOffset;

    /**
     * Enumeration representing the current propagation mode.
     * <p>
     * The state determines how FOV events are interpreted and handled:
     * <ul>
     * <li>{@code NORMAL_PROPAGATION}: Standard forward propagation within the
     * configured horizon</li>
     * <li>{@code BACKWARD_SEARCH}: Searching backwards to find the entry point of
     * an ongoing overpass</li>
     * <li>{@code FORWARD_SEARCH}: Searching forward to find the exit point of an
     * ongoing overpass</li>
     * </ul>
     * </p>
     */
    private enum State {
        /** Standard forward propagation detecting new FOV entry and exit events */
        NORMAL_PROPAGATION,
        /** Backward time search to locate FOV entry for satellites already visible */
        BACKWARD_SEARCH,
        /** Forward time search to locate FOV exit for satellites still visible */
        FORWARD_SEARCH
    }

    /**
     * The current propagation state determining event handling behavior.
     * <p>
     * This state is set before each propagation call and consulted by the FOV event
     * handler to determine the appropriate action for detected events.
     * </p>
     */
    private State state;

    /**
     * The starting time of the most recent simulation cycle.
     * <p>
     * Used in conjunction with {@link #lastSimulationEnd} to define the current
     * propagation window and to determine if cached events are still relevant.
     * </p>
     */
    private AbsoluteDate lastSimulationStart;

    /**
     * Constructs a new real-time satellite tracking module with the specified
     * propagation horizon.
     * <p>
     * The propagation horizon defines how far into the future satellites are
     * propagated during each simulation cycle. In production environments, typical
     * values range from 1800 seconds (30 minutes) for frequent updates to 86400
     * seconds (24 hours) for long-term predictions.
     * </p>
     * 
     * @param propagationHorizonSeconds the time horizon of the
     *                                  propagation/simulation in seconds; must be
     *                                  positive. Determines how far ahead overpass
     *                                  events are predicted. Longer horizons
     *                                  provide more advance notice but require more
     *                                  computation
     * @throws IllegalArgumentException if propagationHorizonSeconds is not positive
     */
    public RealTimeSatelliteTrackingModule(long propagationHorizonSeconds) {
        super(propagationHorizonSeconds);
        if (propagationHorizonSeconds <= 0) {
            throw new IllegalArgumentException(
                    "Propagation horizon must be positive, got: " + propagationHorizonSeconds);
        }
        this.activeComputation = false;
    }

    /**
     * Performs the initial simulation from the specified time for the full
     * propagation horizon.
     * <p>
     * This method is called once after module initialization to establish the
     * baseline set of overpass predictions. It performs the following setup steps:
     * <ol>
     * <li>Records the initial time offset from system configuration</li>
     * <li>Delegates to {@link #simulate(AbsoluteDate)} to perform the actual
     * propagation</li>
     * </ol>
     * </p>
     * <p>
     * Unlike subsequent simulations, this initial run establishes the time offset
     * baseline used to detect future configuration changes that would invalidate
     * cached propagation data.
     * </p>
     * 
     * @param start the absolute starting time for the initial simulation; typically
     *              the current system time when the tracking module is first
     *              activated
     * @return the number of satellites successfully simulated/propagated; typically
     *         equals the total number of satellites in the tracker unless
     *         propagation errors occur
     * @see #simulate(AbsoluteDate)
     * @see #trackTimeChanges()
     */
    @Override
    public int simulateInitial(AbsoluteDate start) {
        trackTimeChanges();
        return simulate(start);
    }

    /**
     * Performs real-time satellite propagation with intelligent caching and event
     * completion.
     * <p>
     * This is the core simulation method that implements sophisticated tracking
     * behavior:
     * </p>
     * <p>
     * <b>Time Offset Monitoring:</b> Checks if the system time offset has changed
     * since the last simulation. If changed, all cached propagation data is
     * discarded to ensure accuracy.
     * </p>
     * <p>
     * <b>Event Caching Optimization:</b> For each satellite, checks if known
     * overpass events already exist and are still relevant (leave time is after the
     * current simulation start). Relevant events are not recalculated,
     * significantly improving performance.
     * </p>
     * <p>
     * <b>Normal Propagation:</b> Propagates each satellite through the configured
     * horizon (start → start + propagationHorizonSeconds) to detect FOV entry and
     * exit events. Multiple events may be detected for a single satellite if it has
     * multiple passes within the horizon.
     * </p>
     * <p>
     * <b>Event Completion Logic:</b>
     * <ul>
     * <li>If an event is missing its enter state (satellite was already in FOV at
     * simulation start), performs a backward search up to
     * {@link #BACKWARD_SEARCH_WINDOW_SECONDS} before the start time to locate the
     * entry point</li>
     * <li>If an event is missing its leave state (satellite is still in FOV at
     * simulation end), performs a forward search up to
     * {@link #FORWARD_SEARCH_WINDOW_SECONDS} after the end time to locate the exit
     * point</li>
     * <li>If the leave state still cannot be found after forward search, the event
     * is removed as it extends too far beyond the searchable window</li>
     * </ul>
     * </p>
     * <p>
     * <b>Event Cleanup:</b> After propagation, removes old events that ended more
     * than {@link #EVENT_RETENTION_PERIOD_SECONDS} ago to prevent unbounded memory
     * growth.
     * </p>
     * <p>
     * <b>Subscriber Notification:</b> After all satellites are processed, notifies
     * all registered event handlers with the complete set of detected overpass
     * events.
     * </p>
     * <p>
     * <b>Thread Safety:</b> Sets the {@code activeComputation} flag during
     * execution to coordinate with other components that may need to know when
     * propagation is in progress.
     * </p>
     * 
     * @param start the absolute starting time for the propagation cycle; defines
     *              the beginning of the simulation window
     * @return the number of satellites successfully simulated/propagated; may be
     *         less than the total number of tracked satellites if propagation
     *         errors occur
     * @see #propagate(TLEPropagator, State, AbsoluteDate, AbsoluteDate)
     * @see #handleFOVEvent(SpacecraftState, boolean)
     * @see #cleanupOldEvents(AbsoluteDate)
     */
    @Override
    public int simulate(AbsoluteDate start) {
        activeComputation = true;
        tracker.setActiveModule(this); // Register as active module for efficient event routing

        int simulationCount = 0;
        lastSimulationStart = start;
        lastSimulationEnd = start.shiftedBy(propagationHorizonSeconds);

        try {
            // ── Catalogue-change guard ──────────────────────────────────────────
            // Poll atomically: if onAnyChange() fired since our last cycle, clear
            // events here at the top of the cycle — before any cache checks — so
            // every satellite is unconditionally re-propagated with the new TLEs.
            // onAnyChange() already tries to call clearAllEvents(), but it may have
            // aborted early due to a concurrent exception; this is the fail-safe.
            if (tracker.pollCatalogUpdated()) {
                clearAllEvents();
                DebugLogger.printLogString(
                        "Catalogue update acknowledged in simulate(); "
                                + "all cached events discarded for full re-propagation");
            }

            // ── Propagator snapshot ─────────────────────────────────────────────
            // Capture a stable, point-in-time list before any further processing.
            // If onAnyChange() replaces tracker.propagators on another thread
            // mid-simulation, this loop is completely unaffected.
            final List<TLEPropagator> propagatorSnapshot = new ArrayList<>();
            for (TLEPropagator p : tracker.getPropagators()) {
                propagatorSnapshot.add(p);
            }

            boolean didTimeOffsetChange = (trackTimeChanges() != 0);
            if (didTimeOffsetChange) {
                DebugLogger.printLogString("Time change detected, propagation data is discarded");
                clearAllEvents();
            }

            DebugLogger.printTraceString("Sim start: " + lastSimulationStart + " end: "
                    + lastSimulationEnd + " for propagating a window of " + propagationHorizonSeconds
                    + " seconds.");

            for (TLEPropagator propagator : propagatorSnapshot) {
                TLE tle = propagator.getTLE();

                // Check if we already have relevant overpass events for this satellite
                List<OverpassEvent> eventList = events.get(tle);
                if (eventList != null && !didTimeOffsetChange) {
                    // Check if we still have relevant future events
                    boolean hasRelevantEvents = eventList.stream()
                            .anyMatch(event -> event.hasLeaveState() &&
                                    event.getLeaveState().getDate().isAfter(lastSimulationStart));

                    if (hasRelevantEvents) {
                        DebugLogger.printTraceString("There are still future events available.");
                        continue; // Skip propagation for this satellite
                    }
                } else if (eventList == null) {
                    // Initialize empty list for this satellite
                    eventList = new ArrayList<>();
                    events.set(tle, eventList);
                }

                // Perform normal propagation to detect new events
                propagate(propagator, State.NORMAL_PROPAGATION, lastSimulationStart, lastSimulationEnd);
                simulationCount++;

                // Get the current event list (may have been updated during propagation)
                eventList = events.get(tle);
                if (eventList != null) {
                    // Process each incomplete event
                    List<OverpassEvent> eventsToRemove = new ArrayList<>();

                    for (OverpassEvent event : eventList) {
                        // Handle missing enter state (satellite already in FOV at start)
                        if (!event.hasEnterState()) {
                            AbsoluteDate searchStart = lastSimulationStart
                                    .shiftedBy(-BACKWARD_SEARCH_WINDOW_SECONDS);
                            propagate(propagator, State.BACKWARD_SEARCH, lastSimulationStart,
                                    searchStart);

                            // If still no enter state after backward search, set it to search boundary
                            if (!event.hasEnterState()) {
                                event.setEnterState(propagator.propagate(searchStart));
                                DebugLogger.printTraceString(
                                        tle.getSatelliteNumber() + ": Enter state set to search boundary");
                            }
                        }

                        // Handle missing leave state (satellite still in FOV at end)
                        if (!event.hasLeaveState()) {
                            AbsoluteDate searchEnd = lastSimulationEnd
                                    .shiftedBy(FORWARD_SEARCH_WINDOW_SECONDS);
                            propagate(propagator, State.FORWARD_SEARCH, lastSimulationEnd, searchEnd);

                            // If still no leave state after forward search, remove the event
                            if (!event.hasLeaveState()) {
                                eventsToRemove.add(event);
                                DebugLogger.printWarnString(
                                        tle.getSatelliteNumber()
                                                + ": Event extends beyond search window, removing");
                            }
                        }
                    }

                    // Remove events that couldn't be completed
                    eventList.removeAll(eventsToRemove);
                }
            }

            // Cleanup old events to prevent memory growth
            cleanupOldEvents(lastSimulationStart);

            for (List<OverpassEvent> satEvents : events) {
                DebugLogger.printTraceString(Arrays.toString(satEvents.toArray()));
            }

        } finally {
            // Guaranteed to execute even if OrekitInternalError (or any other
            // RuntimeException) escapes from the loop above, preventing activeComputation
            // from being permanently stuck at true and activeModule from staying set.
            activeComputation = false;
            tracker.setActiveModule(null); // Clear active module reference
        }

        // Subscriber notification is intentionally outside try/finally:
        // • activeComputation is already false, so the system is in a consistent
        // idle state when callbacks fire.
        // • If an exception escaped the try block, this line is skipped — correct,
        // because a partial simulation should not publish results.
        if (simulationCount > 0) {
            subscriber.forEach(handler -> handler.handleEvent(collectOverpassEvents()));
        }

        DebugLogger.printLogString("Simulation count is " + simulationCount);
        return simulationCount;
    }

    /**
     * Performs satellite propagation with FOV event detection for a specified time
     * range.
     * <p>
     * This private helper method encapsulates the mechanics of propagation with
     * event detection:
     * <ol>
     * <li>Sets the module's state to determine how detected events will be
     * handled</li>
     * <li>Stores the active TLE for use by the event handler</li>
     * <li>Attaches the FOV event detector to the propagator</li>
     * <li>Executes propagation from start to end time</li>
     * <li>Removes event detectors to prevent interference with other
     * calculations</li>
     * </ol>
     * </p>
     * <p>
     * <p>
     * A <em>fresh</em> {@link EventDetector} instance is created before every
     * call. Orekit's event-detector implementations are stateful: they track the
     * sign of {@code g()} across integration steps to locate zero-crossings, and
     * that internal sign is never automatically reset between separate
     * {@code propagate()} calls. Reusing the same instance across satellites, or
     * across normal/backward/forward passes for the same satellite, leaves dirty
     * state that causes {@code OrekitInternalError}.
     * <p>
     * Creating the detector here rather than in
     * {@link SatelliteTracker#onAnyChange()} also closes the race window where
     * {@code onAnyChange()} could replace the factory's stored detector while a
     * propagation on the simulate thread was still using it.
     * </p>
     * <p>
     * The state parameter determines how the
     * {@link #handleFOVEvent(SpacecraftState, boolean)} method will interpret and
     * process any detected FOV crossing events.
     * </p>
     * 
     * @param propagator the TLE-based propagator configured for a specific
     *                   satellite
     * @param state      the propagation state indicating the current operation mode
     *                   (normal, backward search, or forward search)
     * @param start      the absolute starting time for the propagation
     * @param end        the absolute ending time for the propagation
     * @see State
     * @see #handleFOVEvent(SpacecraftState, boolean)
     */
    private void propagate(TLEPropagator propagator, State state, AbsoluteDate start,
            AbsoluteDate end) {
        this.state = state;
        activeTLE = propagator.getTLE(); // storing currently used tle

        // Always create a fresh detector. If PropagatorFactory.createEventDetector()
        // can be changed to *return* the newly constructed instance (rather than
        // only storing it), prefer the single-call form:
        //
        // EventDetector fresh = tracker.getFactory().createEventDetector(tracker);
        //
        // That eliminates the tiny window between create and get below.
        EventDetector freshDetector = tracker.getFactory().createElevationFovDetector(tracker);

        propagator.addEventDetector(freshDetector);
        propagator.propagate(start, end);
        propagator.clearEventsDetectors();
    }

    /**
     * Handles field of view (FOV) events detected during satellite propagation.
     * <p>
     * This callback method is automatically invoked by Orekit's event detection
     * system when a satellite crosses the FOV boundary of the ground station. The
     * handling behavior is determined by the current propagation state:
     * </p>
     * <ul>
     * <li><b>NORMAL_PROPAGATION:</b> Delegates to
     * {@link #handleDefaultPropagationEvent} to create new events or complete
     * existing ones</li>
     * <li><b>BACKWARD_SEARCH:</b> Delegates to {@link #handleBackwardSearchEvent}
     * to locate the entry point for events that started before the simulation
     * window</li>
     * <li><b>FORWARD_SEARCH:</b> Delegates to {@link #handleForwardSearchEvent} to
     * locate the exit point for events that extend beyond the simulation
     * window</li>
     * </ul>
     * <p>
     * This dispatcher pattern allows the same event callback to handle different
     * scenarios based on the current propagation context.
     * </p>
     * 
     * @param state    Orekit's description of the satellite state at the FOV
     *                 crossing, including position, velocity, and time
     * @param entering flag indicating whether the satellite is entering
     *                 ({@code true}) or leaving ({@code false}) the field of view
     * @return action instructing the propagator how to proceed: {@code CONTINUE} to
     *         keep propagating, {@code STOP} to halt propagation once the event is
     *         complete, or {@code STOP} by default for unexpected states
     * @see #handleDefaultPropagationEvent(SpacecraftState, boolean)
     * @see #handleBackwardSearchEvent(SpacecraftState, boolean)
     * @see #handleForwardSearchEvent(SpacecraftState, boolean)
     */
    @Override
    public Action handleFOVEvent(SpacecraftState state, boolean entering) {
        switch (this.state) {
            case NORMAL_PROPAGATION:
                return handleDefaultPropagationEvent(state, entering);
            case BACKWARD_SEARCH:
                return handleBackwardSearchEvent(state, entering);
            case FORWARD_SEARCH:
                return handleForwardSearchEvent(state, entering);
            default:
                return Action.STOP;
        }
    }

    /**
     * Handles FOV events during normal forward propagation mode.
     * <p>
     * This method implements the standard event handling logic for detecting new
     * overpass events and adding them to the event list for the satellite:
     * </p>
     * <p>
     * <b>Entry Events (satellite entering FOV):</b>
     * <ul>
     * <li>Creates a new incomplete {@link OverpassEvent} with only the enter
     * state</li>
     * <li>Adds it to the satellite's event list</li>
     * <li>Returns {@code CONTINUE} to keep searching for the corresponding exit
     * event</li>
     * </ul>
     * </p>
     * <p>
     * <b>Exit Events (satellite leaving FOV):</b>
     * <ul>
     * <li>If an incomplete entry event exists: Completes the most recent event by
     * setting the leave state and returns {@code CONTINUE} to detect potential
     * additional events in the horizon</li>
     * <li>If no entry event exists: Creates an incomplete event with only the leave
     * state, logs a trace message about the "half-assed event", and returns
     * {@code CONTINUE}. This scenario occurs when the satellite was already in FOV
     * at simulation start.</li>
     * </ul>
     * </p>
     * 
     * @param state    Orekit's description of the satellite state at the FOV
     *                 crossing
     * @param entering {@code true} if the satellite is entering the FOV (rising
     *                 edge); {@code false} if leaving (falling edge)
     * @return {@code Action.CONTINUE} to continue searching for additional events
     *         within the propagation horizon
     */
    private Action handleDefaultPropagationEvent(SpacecraftState state, boolean entering) {
        List<OverpassEvent> eventList = events.get(activeTLE);
        if (eventList == null) {
            eventList = new ArrayList<>();
            events.set(activeTLE, eventList);
        }

        if (entering) {
            // Create new incomplete event with enter state
            OverpassEvent newEvent = new OverpassEvent(activeTLE, state, null);
            eventList.add(newEvent);
            DebugLogger.printTraceString(
                    activeTLE.getSatelliteNumber() + ": FOV entry detected at " + state.getDate());
            return Action.CONTINUE;
        } else {
            // Try to complete the most recent incomplete event
            OverpassEvent incompleteEvent = null;
            for (int i = eventList.size() - 1; i >= 0; i--) {
                OverpassEvent event = eventList.get(i);
                if (!event.hasLeaveState()) {
                    incompleteEvent = event;
                    break;
                }
            }

            if (incompleteEvent != null) {
                // Complete the event with leave state
                incompleteEvent.setLeaveState(state);
                DebugLogger.printTraceString(
                        activeTLE.getSatelliteNumber() + ": FOV exit detected, event completed");
            } else {
                // Satellite was already in FOV at simulation start
                OverpassEvent newEvent = new OverpassEvent(activeTLE, null, state);
                eventList.add(newEvent);
                DebugLogger.printTraceString(
                        activeTLE.getSatelliteNumber() + ": Half-assed event (exit only)");
            }
            return Action.CONTINUE; // Continue to detect more events
        }
    }

    /**
     * Handles FOV events during forward search mode to locate exit points.
     * <p>
     * This method is invoked when searching forward in time to find where a
     * satellite exits the FOV. It is used for events that were still in progress at
     * the end of the normal propagation window.
     * </p>
     * <p>
     * <b>Behavior:</b>
     * <ul>
     * <li>Ignores entry events (returns {@code CONTINUE}) as we're only looking for
     * the exit</li>
     * <li>When an exit event is detected: Finds the first incomplete event in the
     * list, sets its leave state, and returns {@code STOP} to halt the forward
     * search</li>
     * <li>If no matching event exists in storage, continues searching</li>
     * </ul>
     * </p>
     * 
     * @param state    Orekit's description of the satellite state at the FOV
     *                 crossing
     * @param entering {@code true} if entering the FOV (ignored in forward search);
     *                 {@code false} if leaving the FOV (the event we're searching
     *                 for)
     * @return {@code Action.STOP} when the exit event is found and recorded;
     *         {@code Action.CONTINUE} to keep searching if the exit hasn't been
     *         found yet
     */
    private Action handleForwardSearchEvent(SpacecraftState state, boolean entering) {
        if (!entering) {
            List<OverpassEvent> eventList = events.get(activeTLE);
            if (eventList != null) {
                // Find the first incomplete event and set its leave state
                for (OverpassEvent event : eventList) {
                    if (!event.hasLeaveState()) {
                        event.setLeaveState(state);
                        DebugLogger.printTraceString(
                                activeTLE.getSatelliteNumber() + ": Forward search found exit");
                        return Action.STOP;
                    }
                }
            }
        }
        return Action.CONTINUE;
    }

    /**
     * Handles FOV events during backward search mode to locate entry points.
     * <p>
     * This method is invoked when searching backward in time to find where a
     * satellite entered the FOV. It is used for events that were already in
     * progress at the start of the normal propagation window.
     * </p>
     * <p>
     * <b>Behavior:</b>
     * <ul>
     * <li>Ignores exit events (returns {@code CONTINUE}) as we're only looking for
     * the entry</li>
     * <li>When an entry event is detected: Finds the first incomplete event in the
     * list, sets its enter state, and returns {@code STOP} to halt the backward
     * search</li>
     * <li>If no matching event exists in storage, continues searching</li>
     * </ul>
     * </p>
     * 
     * @param state    Orekit's description of the satellite state at the FOV
     *                 crossing
     * @param entering {@code true} if entering the FOV (the event we're searching
     *                 for); {@code false} if leaving the FOV (ignored in backward
     *                 search)
     * @return {@code Action.STOP} when the entry event is found and recorded;
     *         {@code Action.CONTINUE} to keep searching if the entry hasn't been
     *         found yet
     */
    private Action handleBackwardSearchEvent(SpacecraftState state, boolean entering) {
        if (entering) {
            List<OverpassEvent> eventList = events.get(activeTLE);
            if (eventList != null) {
                // Find the first incomplete event and set its enter state
                for (OverpassEvent event : eventList) {
                    if (!event.hasEnterState()) {
                        event.setEnterState(state);
                        DebugLogger.printTraceString(
                                activeTLE.getSatelliteNumber() + ": Backward search found entry");
                        return Action.STOP;
                    }
                }
            }
        }
        return Action.CONTINUE;
    }

    /**
     * Tracks changes to the system time offset configuration.
     * <p>
     * This method retrieves the current timing offset from the system configuration
     * and compares it to the previously recorded value. If the offset has changed,
     * it indicates that all cached propagation data should be discarded and
     * recalculated using the new time reference.
     * </p>
     * <p>
     * <b>Purpose:</b> Time offset changes affect the absolute time reference used
     * for all calculations. When the offset changes, previously calculated
     * satellite positions and overpass predictions become invalid and must be
     * regenerated.
     * </p>
     * <p>
     * The method updates the internal {@code lastOffset} field to the current value
     * for future comparisons.
     * </p>
     * 
     * @return the difference in seconds between the current and previous time
     *         offset; zero if unchanged, positive if the offset increased, negative
     *         if decreased. A non-zero value indicates that cached propagation data
     *         should be invalidated
     * @see Config#getGsnSystem()
     */
    private long trackTimeChanges() {
        long currentOffset = Config.get().getGsnSystem().getTimingOffset();
        long delta = currentOffset - lastOffset;
        lastOffset = currentOffset;
        if (delta != 0) {
            DebugLogger.printTraceString("Shifted time by " + delta + " seconds");
        }
        return delta;
    }

    /**
     * Removes old overpass events that are beyond the retention period.
     * <p>
     * This method prevents unbounded memory growth by cleaning up events that have
     * ended more than {@link #EVENT_RETENTION_PERIOD_SECONDS} before the current
     * time. Only complete events with known leave states are considered for
     * removal.
     * </p>
     * <p>
     * <b>Cleanup Strategy:</b>
     * <ul>
     * <li>Iterates through all satellites in the tracker</li>
     * <li>For each satellite's event list, removes events where the leave time is
     * earlier than (currentTime - retention period)</li>
     * <li>Incomplete events (missing leave state) are never removed by this method,
     * as they may still be in progress</li>
     * </ul>
     * </p>
     * <p>
     * This method is called at the end of each {@link #simulate(AbsoluteDate)}
     * cycle to maintain memory efficiency over long-running operations.
     * </p>
     * 
     * @param currentTime the current simulation time used as reference for
     *                    calculating event age
     */
    private void cleanupOldEvents(AbsoluteDate currentTime) {
        int totalRemoved = 0;

        for (TLE tle : tracker.getTLEs()) {
            List<OverpassEvent> eventList = events.get(tle);
            if (eventList != null) {
                int sizeBefore = eventList.size();
                eventList.removeIf(event -> event.hasLeaveState() &&
                        currentTime.durationFrom(
                                event.getLeaveState().getDate()) > EVENT_RETENTION_PERIOD_SECONDS);
                int sizeAfter = eventList.size();
                totalRemoved += (sizeBefore - sizeAfter);
            }
        }

        if (totalRemoved > 0) {
            DebugLogger.printTraceString("Cleaned up " + totalRemoved + " old overpass events");
        }
    }

    /**
     * Checks whether this module is currently performing propagation calculations.
     * <p>
     * This method is thread-safe due to the volatile modifier on the
     * {@code activeComputation} field, ensuring that all threads see the most
     * current value.
     * </p>
     * 
     * @return {@code true} if propagation is currently in progress; {@code false}
     *         otherwise
     */
    @Override
    public boolean isComputing() {
        return activeComputation;
    }

    // Getters

    /**
     * Returns the starting time of the most recent simulation cycle.
     * <p>
     * This timestamp, used in conjunction with {@link #getLastSimulationEnd()},
     * defines the time window covered by the current propagation data. It's useful
     * for determining whether cached events are still within the valid simulation
     * range.
     * </p>
     * 
     * @return the absolute date when the last simulation started, or {@code null}
     *         if no simulation has been performed yet
     * @see #getLastSimulationEnd()
     */
    public AbsoluteDate getLastSimulationStart() {
        return lastSimulationStart;
    }
}
