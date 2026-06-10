/*
 * @(#)PriorityFetchThread.java 1.1 2026/01/14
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

import java.net.ConnectException;

import data.eventinterfaces.ReadOnlyObservableValue;
import data.session.Session;
import data.session.SessionDataExtractable;
import utility.config.Config;
import utility.debug.DebugLogger;

/**
 * The {@code PriorityFetchThread} manages a high-priority fetch loop for the
 * currently active session.
 * <p>
 * This class provides a dedicated virtual thread that periodically reloads
 * packet data for the active session at a higher frequency than the standard
 * fetch cycle. This ensures that the user interface has access to the most
 * up-to-date information for the session they are actively viewing or
 * interacting with.
 * <p>
 * The fetch interval is configured via {@link Config} and typically runs more
 * frequently than the general announcer fetch rate to provide a responsive user
 * experience.
 * <p>
 * Key characteristics:
 * <ul>
 * <li>Uses lightweight virtual threads for efficient resource usage</li>
 * <li>Dynamically tracks the currently active session via an observable</li>
 * <li>Gracefully handles session changes and null states</li>
 * <li>Continues running until explicitly interrupted</li>
 * </ul>
 *
 * @version 1.1 14th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class PriorityFetchThread {

    /**
     * Starts a virtual thread that periodically fetches packets for the currently
     * active session.
     * <p>
     * This method creates and immediately starts a virtual thread that monitors the
     * provided observable for the active session. The thread will continuously
     * reload packet data at the configured refresh interval until interrupted.
     * <p>
     * Virtual threads are used to minimize resource overhead, making this suitable
     * for long-running background operations. The thread will handle session
     * changes gracefully by checking the observable value on each iteration.
     *
     * @param target an observable providing the currently active session; may be
     *               {@code null} or contain a {@code null} value at any given time.
     *               When {@code null} or empty, no fetch operation is performed.
     * @return the started virtual thread responsible for priority fetching, never
     *         {@code null}
     * @throws NullPointerException if {@code target} is {@code null}
     * @see Thread#startVirtualThread(Runnable)
     * @see #fetchLogic(ReadOnlyObservableValue)
     */
    public Thread getStartedFetchThread(ReadOnlyObservableValue<SessionDataExtractable> target) {
        Runnable fetchThread = () -> fetchLogic(target);
        Thread thread = Thread.startVirtualThread(fetchThread);
        DebugLogger.printLogString("Start up fast lane...");
        return thread;
    }

    /**
     * Continuously executes the priority fetch logic.
     * <p>
     * The method operates in an infinite loop that performs the following steps:
     * <ol>
     * <li>Sleeps for the configured active-session refresh interval</li>
     * <li>Retrieves the current active session from the observable</li>
     * <li>If a session is present and is a {@link Session} instance, reloads its
     * packets</li>
     * <li>Logs any errors that occur during the fetch operation</li>
     * <li>Repeats until the thread is interrupted</li>
     * </ol>
     * <p>
     * This method handles two types of exceptions:
     * <ul>
     * <li>{@link InterruptedException}: Occurs when the thread is interrupted
     * during sleep, signaling a graceful shutdown request</li>
     * <li>{@link ConnectException}: Occurs when packet reloading fails due to
     * network issues, allowing the loop to continue and retry on the next
     * iteration</li>
     * </ul>
     * <p>
     * The fetch interval is retrieved from
     * {@code Config.get().getFetcher().getRates().getActiveSession()} and is
     * specified in seconds.
     *
     * @param target an observable providing the currently active session; if the
     *               value is {@code null} or not a {@link Session} instance, the
     *               iteration skips the reload operation
     * @implNote This method should only be called from a dedicated thread as it
     *           contains an infinite loop. The loop checks
     *           {@link Thread#isInterrupted()} to allow for graceful termination.
     * @see Session#reloadPackets()
     */
    private void fetchLogic(ReadOnlyObservableValue<SessionDataExtractable> target) {
        while (!Thread.currentThread().isInterrupted()) {
            try {
                Thread
                    .sleep((long) (Config.get().getFetcher().getRates().getActiveSession() * 1000));
                SessionDataExtractable targetSession = target.get();
                if (targetSession instanceof Session session)
                    session.reloadPackets();
            }
            catch (InterruptedException | ConnectException e) {
                DebugLogger.printErrorString(
                    "Error in priority fetch thread, error is: " + e.getMessage());
            }
        }
    }
}
