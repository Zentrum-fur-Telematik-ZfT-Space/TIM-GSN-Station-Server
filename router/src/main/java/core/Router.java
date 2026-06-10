/*
 * @(#)Router.java 1.2 2026/03/16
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

import controlrmi.FrequencyThread;
import controlrmi.SessionDownlink;
import controlrmi.SessionUplink;
import data.eventinterfaces.EventHandler;
import data.session.SessionDataExtractable;
import datahandling.DownlinkHandlerSidsOptional;
import gnuconnection.GnuRadioManager;
import gnuconnection.GnuRadioVariablesDriver;
import utility.config.Config;
import utility.debug.DebugLogger;

/**
 * Central coordinator for satellite communication session management and signal
 * routing.
 * <p>
 * The Router acts as the bridge between the scheduler, GNU Radio flowgraph, and
 * session management components. It orchestrates all aspects of satellite
 * communication including:
 * <ul>
 * <li>Uplink packet transmission and queue management</li>
 * <li>Downlink packet reception and processing</li>
 * <li>Doppler shift correction via frequency tracking</li>
 * <li>Modulation configuration for different satellite modes</li>
 * <li>Session lifecycle management (start, switch, stop)</li>
 * </ul>
 * <p>
 * The Router subscribes to the scheduler's active session events and
 * automatically reconfigures all communication components when sessions change.
 * This enables seamless transitions between satellite passes without manual
 * intervention.
 * <p>
 * In test mode (typically for geostationary satellites), Doppler correction is
 * disabled since the satellite's relative motion is negligible.
 * <p>
 * <strong>Lifecycle Management:</strong> Call {@link #shutdown()} during
 * application termination to ensure all background threads are stopped cleanly
 * and resources are released properly.
 *
 * @see SessionUplink
 * @see SessionDownlink
 * @see FrequencyThread
 * @see GnuRadioManager
 * @see Scheduler
 * 
 * @version 1.2 16th Mar 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class Router implements EventHandler<SessionDataExtractable> {

    private GnuRadioManager connection;
    private GnuRadioVariablesDriver driver;
    private Scheduler scheduler;
    private SessionUplink uplink;
    private DownlinkHandlerSidsOptional downlinkSet;
    private SessionDownlink downlink;
    private FrequencyThread frequencyThread;
    private Thread downlinkThread;
    private final long WAIT_FOR_TERMINATION_MILLIS = 3_000;

    /**
     * Guards against redundant work when {@link #onEventOccurred} is called
     * with {@code null} repeatedly while already idle. Volatile because it is
     * read from the scheduler event thread and written here.
     */
    private volatile boolean sessionActive = false;

    /**
     * Constructs and initializes the Router with all necessary communication
     * components.
     * <p>
     * This constructor performs complete system initialization:
     * <ol>
     * <li>Registers the router with the GNU Radio connection manager</li>
     * <li>Creates and configures uplink and downlink processors</li>
     * <li>Starts the downlink processing thread</li>
     * <li>Initializes the frequency tracking thread with appropriate update
     * rate</li>
     * <li>Subscribes to scheduler events for automatic session management</li>
     * <li>Activates the current session if one is already scheduled</li>
     * </ol>
     * <p>
     * The Doppler correction update rate is automatically adjusted based on the
     * operational mode:
     * <ul>
     * <li><strong>Normal mode:</strong> Uses configured doppler update rate
     * (typically 0.2-5 Hz)</li>
     * <li><strong>Test mode:</strong> Updates only once per day (86400 seconds)
     * since geostationary satellites have negligible Doppler shift</li>
     * </ul>
     * 
     * @param connection the GNU Radio connection manager for flowgraph
     *                   communication
     * @param driver     the frequency controller for setting RF parameters in the
     *                   flowgraph
     * @param scheduler  the scheduler that manages satellite pass timing and
     *                   sessions
     * @param propagator the orbital propagator for satellite tracking and Doppler
     *                   calculations
     */
    public Router(GnuRadioManager connection, GnuRadioVariablesDriver driver, Scheduler scheduler,
            Propagator propagator) {
        this.connection = connection;
        this.driver = driver;
        this.scheduler = scheduler;

        connection.registerRouter(this);

        // setup uplink
        uplink = new SessionUplink(connection.getUplinkSink(), connection.getDownlinkSource());

        // setup downlink
        downlinkSet = new DownlinkHandlerSidsOptional(propagator.getSatelliteTracker(),
                propagator.isInTestMode());
        downlink = new SessionDownlink(connection.getDownlinkSource(), downlinkSet);
        downlinkThread = new Thread(() -> downlink.downlinkSendThread(), "Router-Downlink");
        downlinkThread.setDaemon(true);
        downlinkThread.start();

        Config config = Config.get();
        double freqUpdateRate = config.getGsnSystem().getTestMode() ? 60.0 * 60.0 * 24.0
                : config.getRouter().getDopplerUpdateRate(); // in test mode GEO sat, so doppler doesn't
                                                             // need to
        // be updated frequently
        frequencyThread = new FrequencyThread(propagator, this.driver, freqUpdateRate,
                config.getGsnSystem().getTestMode());
        scheduler.getActiveSession().subscribe(this);
        onEventOccurred(scheduler.getActiveSession().get());
    }

    /**
     * Attempts to recover from communication errors by resetting active components.
     * <p>
     * This method implements a recovery strategy for transient failures by:
     * <ol>
     * <li>Clearing the current session (stops all active communication and blocks
     * until cleanup is complete)</li>
     * <li>Waiting 2 seconds for external state to stabilize</li>
     * <li>Reactivating the scheduled session (restarts communication)</li>
     * </ol>
     * <p>
     * The 2-second delay provides a buffer for:
     * <ul>
     * <li>Scheduler state updates to propagate</li>
     * <li>External monitoring systems to detect the recovery</li>
     * <li>Any lingering network timeouts to complete</li>
     * </ul>
     * <p>
     * <strong>Note on timing:</strong> Unlike previous versions, the cleanup in
     * step 1 now blocks until the GNU Radio process has fully exited and its
     * resources have been released. The 2-second wait is therefore much shorter
     * than the previous 10-second delay, which was necessary when cleanup was
     * asynchronous.
     * <p>
     * This recovery mechanism is typically triggered by the
     * {@link gnuconnection.GnuRadioDataStream} when reconnection attempts are
     * exhausted, or by external error detection systems when communication
     * anomalies
     * are detected.
     * <p>
     * <strong>Threading Note:</strong> This method blocks for approximately 2-4
     * seconds (depending on cleanup time). It should be called from a background
     * thread to avoid blocking critical operations.
     */
    public void failureRecovery() {
        DebugLogger.printLogString("Router: initiating failure recovery");

        // Clear session and wait for cleanup to complete
        // (This now blocks until flowgraph is stopped and released)
        onEventOccurred(null);

        // Brief delay for external state to stabilize
        try {
            Thread.sleep(2_000);
        } catch (InterruptedException e) {
            // Do not restore interrupt flag - allow recovery to continue
            DebugLogger.printLogString(
                    "Router: recovery sleep interrupted, continuing anyway");
        }

        // Reactivate the session
        SessionDataExtractable activeSession = scheduler.getActiveSession().get();
        if (activeSession != null) {
            DebugLogger.printLogString(
                    "Router: reactivating session " + activeSession.getName());
        } else {
            DebugLogger.printLogString("Router: no active session to reactivate");
        }
        onEventOccurred(activeSession);
    }

    /**
     * Handles session change events by reconfiguring all communication components.
     * <p>
     * This method is the core event handler that responds to scheduler state
     * changes. It ensures all components are synchronized with the current session:
     * <p>
     * <strong>When session is cleared ({@code active == null}):</strong>
     * <ul>
     * <li>Clears downlink handler session</li>
     * <li>Clears uplink session (stops packet transmission)</li>
     * <li>Clears flowgraph modulation configuration (blocks until GNU Radio process
     * exits)</li>
     * <li>Stops frequency tracking thread</li>
     * <li>Logs that no session is active</li>
     * </ul>
     * <p>
     * <strong>When session is activated ({@code active != null}):</strong>
     * <ul>
     * <li>Updates downlink handler with new session</li>
     * <li>Updates uplink with new session (begins processing queued packets)</li>
     * <li>Configures flowgraph with session's modulation parameters</li>
     * <li>Starts frequency tracking thread for Doppler correction</li>
     * <li>Logs the active session name</li>
     * </ul>
     * <p>
     * All components are updated atomically to maintain consistent state across the
     * entire communication system. This prevents race conditions where some
     * components operate on the old session while others use the new session.
     * <p>
     * <strong>Blocking Behavior:</strong> When clearing a session,
     * {@code connection.clearModulation()} blocks until the GNU Radio flowgraph
     * process has fully exited. This ensures that a subsequent session activation
     * (even in rapid succession) will not encounter "Address already in use"
     * errors.
     * 
     * @param active the newly active session for transmission and reception, or
     *               {@code null} to clear the current session and stop all
     *               communication
     */
    @Override
    public void onEventOccurred(SessionDataExtractable active) {
        if (active == null) {
            // skip if we are already idle to avoid repeated
            // clearModulation() calls (each one joins threads and waits for
            // the flowgraph delay unnecessarily).
            if (!sessionActive) {
                DebugLogger.printLogString("Updated Schedule: None (already idle, skipping).");
                return;
            }
            sessionActive = false;
            downlinkSet.clearSession();
            uplink.clearSession();
            connection.clearModulation(); // blocks until cleanup complete
            frequencyThread.stopThread();
            DebugLogger.printLogString("Updated Schedule: None");
        } else {
            sessionActive = true;
            downlinkSet.setActiveSession(active);
            uplink.updateSession(active);
            connection.setModulation(active.getModulation().get());
            frequencyThread.startForSession(active);
            DebugLogger.printLogString("Updated Schedule: " + active.getName());
        }
    }

    /**
     * Stops all background threads and releases resources. Call once during
     * application shutdown.
     *
     * <p>
     * {@code downlinkThread} is intentionally kept alive for the
     * entire day (it reads from a persistent queue shared across all overpasses).
     * It is only stopped here, at true application exit — not between overpasses.
     * </p>
     */
    public void shutdown() {
        DebugLogger.printLogString("Router: shutting down.");
        onEventOccurred(null); // stop session, clear modulation
        frequencyThread.stopThread(); // idempotent if already stopped

        downlinkThread.interrupt();
        try {
            downlinkThread.join(WAIT_FOR_TERMINATION_MILLIS);
            if (downlinkThread.isAlive())
                DebugLogger.printWarnString("Router-Downlink thread did not stop within 3 s.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        DebugLogger.printLogString("Router: shutdown complete.");
    }
}