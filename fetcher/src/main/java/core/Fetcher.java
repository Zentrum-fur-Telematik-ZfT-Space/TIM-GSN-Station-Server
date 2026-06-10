/*
 * @(#)Fetcher.java 1.1 2026/01/14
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
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

import data.registry.MissionDataExtractable;
import data.registry.Registry;
import data.registry.RegistryDataExtractable;
import data.session.ReadOnlySessionList;
import data.session.SessionDataExtractable;
import data.session.SessionTestMode;
import utility.config.Config;
import utility.config.Config.ConfigFetcher.FetchRates;
import utility.debug.DebugLogger;

/**
 * The {@code Fetcher} is responsible for periodically fetching data from a
 * registry and its associated announcers.
 * <p>
 * It manages refresh intervals, handles background fetching via a dedicated
 * thread, and keeps the local {@link Registry} instance up to date. The fetcher
 * operates in a continuous loop, alternating between registry updates and
 * announcer updates based on configurable refresh rates.
 * <p>
 * The fetcher supports two operational modes:
 * <ul>
 * <li>Normal mode: Fetches live session data from announcers</li>
 * <li>Test mode: Loads test session data via {@link SessionTestMode}</li>
 * </ul>
 *
 * @version 1.1 14th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class Fetcher {

    /**
     * The registry used to fetch missions, announcers, and sessions.
     * <p>
     * This registry instance is kept synchronized with the remote server through
     * periodic refresh operations.
     */
    private final Registry registry;

    /**
     * Indicates whether the fetcher is running in test mode.
     * <p>
     * Test mode alters announcer fetching behavior to load {@link SessionTestMode}
     * instead of live data from announcers.
     */
    private boolean inTestMode;

    /**
     * Defines the refresh rates for registry and announcer fetching.
     * <p>
     * These rates determine how frequently the fetcher polls the registry server
     * and its associated announcers for updates.
     */
    private FetchRates rates;

    /**
     * Constructs a new {@code Fetcher} using configuration defaults.
     * <p>
     * Fetch rates and test mode are read from {@link Config}. This constructor is a
     * convenience method that delegates to the full constructor with configuration
     * values extracted from the global configuration.
     *
     * @param serverRoot the base URL of the registry server (must not be
     *                   {@code null})
     * @throws ConnectException     if the registry cannot be reached or the server
     *                              URL is invalid
     * @throws NullPointerException if {@code serverRoot} is {@code null}
     */
    public Fetcher(String serverRoot) throws ConnectException {
        this(serverRoot, Config.get().getFetcher().getRates(),
            Config.get().getGsnSystem().getTestMode());
    }

    /**
     * Constructs a new {@code Fetcher} with explicit configuration.
     * <p>
     * This constructor allows fine-grained control over the fetcher's behavior by
     * specifying custom refresh rates and test mode settings.
     *
     * @param serverRoot the base URL of the registry server (must not be
     *                   {@code null})
     * @param rates      the refresh rates for registry and announcer polling (must
     *                   not be {@code null})
     * @param inTestMode {@code true} if announcers should be fetched in test mode,
     *                   {@code false} for normal operation
     * @throws ConnectException     if the registry cannot be reached or the server
     *                              URL is invalid
     * @throws NullPointerException if {@code serverRoot} or {@code rates} is
     *                              {@code null}
     */
    public Fetcher(String serverRoot, FetchRates rates, boolean inTestMode)
        throws ConnectException {
        registry = new Registry(serverRoot);
        this.rates = rates;
        this.inTestMode = inTestMode;
    }

    /**
     * Returns the underlying registry instance.
     * <p>
     * This provides read-only access to the registry data including missions,
     * announcers, and sessions that have been fetched from the server.
     *
     * @return the registry as a {@link RegistryDataExtractable}, never {@code null}
     */
    public RegistryDataExtractable getRegistry() { return registry; }

    /**
     * Starts the fetch loop in a new background thread.
     * <p>
     * The returned thread is already started and will continuously fetch data from
     * the registry and announcers until interrupted. The thread is configured to
     * catch {@link InterruptedException} and log errors appropriately.
     *
     * @implNote This method creates and starts a new {@link Thread} that
     *           continuously calls {@link #fetch()}. The thread does not have a
     *           specific name and runs with default priority.
     * @return the started fetch thread, never {@code null}
     * @see #fetch()
     */
    public Thread getStartedFetchThread() {
        Thread thread = new Thread(() -> {
            try {
                fetch();
            }
            catch (InterruptedException e) {
                DebugLogger
                    .printErrorString("Fetch thread got interrupted, error is: " + e.getMessage());
            }
        });

        thread.start();
        return thread;
    }

    /**
     * Continuously fetches data from the registry and announcers.
     * <p>
     * This method blocks indefinitely and alternates between registry and announcer
     * refreshes based on configured fetch rates. It maintains separate timers for
     * registry and announcer updates, sleeping until the next scheduled event.
     * <p>
     * The fetch cycle operates as follows:
     * <ol>
     * <li>Determine which fetch event occurs next (registry or announcer)</li>
     * <li>Sleep until that event time</li>
     * <li>Perform the appropriate fetch operation</li>
     * <li>Log the results and update timing counters</li>
     * <li>Repeat indefinitely</li>
     * </ol>
     * <p>
     * Registry fetches reload mission and announcer metadata. Announcer fetches
     * reload session data from all known announcers and log detailed information
     * about available sessions and their priorities.
     *
     * @implNote This method runs an infinite loop and should therefore be executed
     *           in a dedicated thread. Use {@link #getStartedFetchThread()} for
     *           automatic thread management.
     * @throws InterruptedException if the thread is interrupted while sleeping.
     *                              Callers should handle this to allow graceful
     *                              shutdown.
     * @see #getStartedFetchThread()
     */
    public void fetch() throws InterruptedException {

        // wait for the next fetch event
        double nextRegistryFetch = 0;
        double nextAnnouncerFetch = 0;
        while (true) {

            if (nextRegistryFetch < nextAnnouncerFetch) {
                // wait until we refresh again
                Thread.sleep((long) (nextRegistryFetch * 1000));
                nextAnnouncerFetch -= nextRegistryFetch;
                nextRegistryFetch = rates.getRegistry();
                boolean success = registry.reloadRegistry();
                DebugLogger
                    .printLogString(success ? "Fetched Registry" : "Lost connection to Registry");
            }
            else {
                // wait until we refresh again
                Thread.sleep((long) (nextAnnouncerFetch * 1000));
                nextRegistryFetch -= nextAnnouncerFetch;
                nextAnnouncerFetch = rates.getAnnouncer();
                registry.reloadAnnouncers(inTestMode);
                ReadOnlySessionList allSessions = registry.getAllSessions();
                DebugLogger.printLogString(
                    "Fetched Announcer: " + allSessions.size() + " Sessions, yay!:\n"
                        +
                        StreamSupport.stream(allSessions.spliterator(), false)
                            .map(SessionDataExtractable::getName) // Extract names
                            .collect(Collectors.joining(", "))
                        +
                        "\nwith missions: " +
                        StreamSupport.stream(registry.getMissions().spliterator(), false)
                            .map(MissionDataExtractable::getName) // Extract names
                            .collect(Collectors.joining(", ")));
                for (var session : allSessions) {
                    DebugLogger.printLogString(
                        session.getName() + " with prio: " + session.getPriority().get()
                            + " and id " + session.getId());
                }
            }
        }
    }
}
