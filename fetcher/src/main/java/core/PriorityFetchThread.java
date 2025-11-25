/*
 * @(#)PriorityFetchThread.java 1.0 2025/11/19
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
import data.session.SessionDataExtractable;
import data.session.Session;
import utility.config.Config;
import utility.debug.DebugLogger;

/**
 * Priority fetcher class which periodically fetches priority of session.
 *
 * @version 1.0 19 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class PriorityFetchThread {

    /**
     * Starts a virtual thread that runs the priority fetch loop.
     *
     * @param target observable providing the current active session
     * @return the started virtual thread
     */
    public Thread getStartedFetchThread(ReadOnlyObservableValue<SessionDataExtractable> target) {
        Runnable fetchThread = () -> fetchLogic(target);
        Thread thread = Thread.startVirtualThread(fetchThread);
        DebugLogger.printLogString("Start up fast lane...");
        return thread;
    }

    /**
     * Loop that sleeps for the configured interval and reloads packets of the
     * active session, if present.
     *
     * @param target observable providing the current active session
     */
    private void fetchLogic(ReadOnlyObservableValue<SessionDataExtractable> target) {
        while (!Thread.currentThread().isInterrupted()) {
            try {
                Thread.sleep((long) (Config.get().getFetcher().getRates().getActiveSession() * 1000));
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
