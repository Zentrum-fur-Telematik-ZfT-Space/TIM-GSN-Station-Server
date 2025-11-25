/*
 * @(#)Fetcher.java 1.0 2025/11/19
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
import data.registry.RegistryDataExtractable;
import data.registry.Registry;
import data.session.ReadOnlySessionList;
import data.session.SessionDataExtractable;
import utility.config.Config;
import utility.config.Config.ConfigFetcher.FetchRates;
import utility.debug.DebugLogger;

/**
 * Fetcher class which periodically fetches announcer & registry info.
 *
 * @version 1.0 19 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class Fetcher {

    private final Registry registry;
    private boolean inTestMode;
    private FetchRates rates;

    /**
     * Constructs a new RegistryFetcher that takes care of loading the latest
     * sessions
     * 
     * @param serverRoot the url where we get the registry from
     */
    public Fetcher(String serverRoot) throws ConnectException {
        this(serverRoot, Config.get().getFetcher().getRates(), Config.get().getGsnSystem().getTestMode());
    }

    /**
     * Constructs a new RegistryFetcher that takes care of loading the latest
     * sessions
     * 
     * @param serverRoot                the url where we get the registry from
     * @param announcerRefreshFrequency how often we will send requests to every
     *                                  announcer to look for new sessions and
     *                                  packages *
     * @param registryRefreshFrequency  how often we will send requests to the
     *                                  registry to look for new missions and
     *                                  announcers
     */
    public Fetcher(String serverRoot, FetchRates rates, boolean inTestMode)
        throws ConnectException {
        registry = new Registry(serverRoot);
        this.rates = rates;
        this.inTestMode = inTestMode;
    }

    public RegistryDataExtractable getRegistry() { return registry; }

    /**
     * Fetches by continually requesting new data from the responsible webservers
     * 
     * @implNote this will start a new thread, that will take care of this task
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
     * Fetches by continually requesting new data from the responsible webservers
     * 
     * @implNote will block the thread from execution and will loop infinite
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
