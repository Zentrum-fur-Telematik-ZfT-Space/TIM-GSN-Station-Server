/*
 * @(#)OverpassEventHandler.java 1.1 2026/01/13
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
package tracking;

import java.util.List;

import tracking.computation.BatchSatelliteTrackingModule;
import tracking.computation.LiveSatelliteTrackingModule;
import tracking.computation.RealTimeSatelliteTrackingModule;

/**
 * Callback interface for receiving notifications when new satellite overpass
 * events are detected.
 * <p>
 * This interface defines the observer pattern for overpass event notifications.
 * Implementations register with tracking modules via
 * {@link LiveSatelliteTrackingModule#subscribeOnNewOverpassFound} and receive
 * callbacks whenever new overpass events are detected during satellite
 * propagation.
 * </p>
 * <p>
 * <b>Event Delivery:</b> The handler receives a list of all currently known
 * overpass events, not just newly detected ones. This allows handlers to:
 * <ul>
 * <li>Process individual new events that were just detected</li>
 * <li>Update displays or data structures with the complete set of events</li>
 * <li>Compare new events against previously known events</li>
 * <li>Maintain a comprehensive view of all upcoming satellite passes</li>
 * </ul>
 * </p>
 * <p>
 * <b>Invocation Context:</b> The {@link #handleEvent} method is typically
 * called:
 * <ul>
 * <li>After each simulation cycle in {@link RealTimeSatelliteTrackingModule}
 * when new events are found</li>
 * <li>After batch propagation completes in
 * {@link BatchSatelliteTrackingModule}</li>
 * <li>After initial simulation setup to provide the baseline set of events</li>
 * <li>On the same thread that performs propagation (usually a dedicated
 * propagation thread)</li>
 * </ul>
 * </p>
 * <p>
 * <b>Thread Safety Considerations:</b> Implementations must be thread-safe if
 * propagation occurs on a separate thread. The handler may be invoked
 * concurrently with other application operations, so any shared state must be
 * properly synchronized. Consider using thread-safe collections or
 * synchronization primitives when updating shared data structures.
 * </p>
 * <p>
 * <b>Performance Guidelines:</b> Handler implementations should execute quickly
 * to avoid blocking the propagation thread. For expensive operations (database
 * updates, complex calculations, UI updates), consider:
 * <ul>
 * <li>Offloading work to a separate thread or executor service</li>
 * <li>Making a defensive copy of the event list before asynchronous
 * processing</li>
 * <li>Using event queues for decoupling processing from notification</li>
 * </ul>
 * </p>
 * <p>
 * <b>Common Use Cases:</b>
 * <ul>
 * <li><b>UI Updates:</b> Refreshing displays showing upcoming satellite
 * passes</li>
 * <li><b>Pass Scheduling:</b> Automatically scheduling communication windows or
 * observations</li>
 * <li><b>Alert Systems:</b> Notifying operators of imminent satellite
 * passes</li>
 * <li><b>Data Logging:</b> Recording overpass predictions for analysis or
 * replay</li>
 * <li><b>Antenna Control:</b> Preparing antenna systems for upcoming
 * passes</li>
 * </ul>
 * </p>
 * <p>
 * <b>Example Implementation:</b>
 * 
 * <pre>{@code
 * public class OverpassLogger implements OverpassEventHandler {
 *     private final Logger logger = LoggerFactory.getLogger(OverpassLogger.class);
 * 
 *     @Override
 *     public void handleEvent(List<OverpassEvent> events) {
 *         logger.info("Received {} overpass events", events.size());
 * 
 *         for (OverpassEvent event : events) {
 *             if (event.hasEnterState() && event.hasLeaveState()) {
 *                 AbsoluteDate start = event.getEnterState().getDate();
 *                 AbsoluteDate end = event.getLeaveState().getDate();
 *                 double duration = end.durationFrom(start);
 * 
 *                 logger.info("Satellite {} pass: {} to {} (duration: {} sec)",
 *                     event.getTLE().getSatelliteNumber(),
 *                     start, end, duration);
 *             }
 *         }
 *     }
 * }
 * 
 * // Registration
 * OverpassEventHandler handler = new OverpassLogger();
 * liveModule.subscribeOnNewOverpassFound(handler);
 * }</pre>
 * </p>
 * <p>
 * <b>Subscription Management:</b>
 * <ul>
 * <li>Register:
 * {@link LiveSatelliteTrackingModule#subscribeOnNewOverpassFound(OverpassEventHandler)}</li>
 * <li>Unregister:
 * {@link LiveSatelliteTrackingModule#unsubscribeOnNewOverpassFound(OverpassEventHandler)}</li>
 * </ul>
 * Handlers should be unregistered when no longer needed to prevent memory leaks
 * and unnecessary callback invocations.
 * </p>
 * 
 * @see OverpassEvent
 * @see LiveSatelliteTrackingModule
 * @see RealTimeSatelliteTrackingModule
 * @see BatchSatelliteTrackingModule
 * 
 * @version 1.1 13th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public interface OverpassEventHandler {

    /**
     * Invoked when new overpass events are detected during satellite propagation.
     * <p>
     * This callback method receives the complete list of currently known overpass
     * events, including both newly detected events and previously known events that
     * are still relevant. The tracking module invokes this method after each
     * propagation cycle that detects new events or after batch operations complete.
     * </p>
     * <p>
     * <b>Event List Contents:</b> The provided list contains:
     * <ul>
     * <li>All overpass events within the current propagation horizon</li>
     * <li>Both complete events (with enter and leave states) and incomplete
     * events</li>
     * <li>Events for all tracked satellites that are or will be visible</li>
     * <li>Events ordered by the tracking module's internal storage (typically by
     * satellite)</li>
     * </ul>
     * </p>
     * <p>
     * <b>Event Completeness:</b> Events in the list may be in various states:
     * <ul>
     * <li><b>Complete:</b> Both {@link OverpassEvent#hasEnterState()} and
     * {@link OverpassEvent#hasLeaveState()} return true</li>
     * <li><b>Incomplete:</b> One or both states may be missing if the event extends
     * beyond the propagation window or if backward/forward searches are
     * pending</li>
     * </ul>
     * Implementations should check state availability using {@code hasEnterState()}
     * and {@code hasLeaveState()} before accessing state data.
     * </p>
     * <p>
     * <b>List Ownership:</b> The provided list is typically a snapshot created by
     * the tracking module. Modifications to the list (adding, removing elements)
     * will not affect the module's internal event storage. However, the
     * {@link OverpassEvent} objects themselves are shared and may be modified by
     * the module (e.g., when completing incomplete events). For safe asynchronous
     * processing, consider making defensive copies of events if needed.
     * </p>
     * <p>
     * <b>Execution Context:</b> This method is typically invoked:
     * <ul>
     * <li>On the propagation thread (not the main application thread)</li>
     * <li>Synchronously during or immediately after propagation</li>
     * <li>While the module's {@code activeComputation} flag is still set</li>
     * </ul>
     * Long-running operations in this method will block the propagation thread and
     * delay subsequent propagation cycles.
     * </p>
     * <p>
     * <b>Exception Handling:</b> Implementations should handle exceptions
     * internally and not let them propagate to the calling module, as uncaught
     * exceptions may disrupt the propagation cycle or thread. Consider logging
     * exceptions and continuing gracefully.
     * </p>
     * <p>
     * <b>Implementation Guidelines:</b>
     * <ul>
     * <li>Check event completeness before accessing states</li>
     * <li>Keep processing fast or offload to another thread</li>
     * <li>Handle exceptions gracefully without propagating them</li>
     * <li>Be thread-safe if accessing shared application state</li>
     * <li>Don't modify the tracking module state during callback</li>
     * </ul>
     * </p>
     * <p>
     * <b>Example - Filtering for Complete Events:</b>
     * 
     * <pre>{@code
     * @Override
     * public void handleEvent(List<OverpassEvent> events) {
     *     List<OverpassEvent> completeEvents = events.stream()
     *         .filter(e -> e.hasEnterState() && e.hasLeaveState())
     *         .collect(Collectors.toList());
     * 
     *     if (!completeEvents.isEmpty()) {
     *         processCompleteEvents(completeEvents);
     *     }
     * }
     * }</pre>
     * </p>
     * <p>
     * <b>Example - Asynchronous Processing:</b>
     * 
     * <pre>{@code
     * private final ExecutorService executor = Executors.newSingleThreadExecutor();
     * 
     * @Override
     * public void handleEvent(List<OverpassEvent> events) {
     *     // Make defensive copy for async processing
     *     List<OverpassEvent> eventsCopy = new ArrayList<>(events);
     * 
     *     executor.submit(() -> {
     *         try {
     *             processEventsAsync(eventsCopy);
     *         }
     *         catch (Exception e) {
     *             logger.error("Error processing events", e);
     *         }
     *     });
     * }
     * }</pre>
     * </p>
     * 
     * @param event the list of currently known overpass events; never {@code null},
     *              but may be empty if no events have been detected. Contains all
     *              events within the current propagation horizon, including both
     *              newly detected and previously known events. Events may be
     *              complete or incomplete depending on propagation progress
     * @see OverpassEvent
     * @see OverpassEvent#hasEnterState()
     * @see OverpassEvent#hasLeaveState()
     * @see LiveSatelliteTrackingModule#subscribeOnNewOverpassFound(OverpassEventHandler)
     */
    public void handleEvent(List<OverpassEvent> event);
}
