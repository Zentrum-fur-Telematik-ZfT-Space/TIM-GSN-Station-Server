/*
 * @(#)Main.java 1.0 2025/11/17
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
package app;

import java.io.IOException;

import core.EmbeddedWebserverFull;
import core.Fetcher;
import core.PriorityFetchThread;
import core.Propagator;
import core.SchedulerDefault;
import core.Router;
import data.announcer.AnnouncerData;
import data.registry.MissionData;
import data.registry.RegistryData;
import debugregistry.DebugRegistry;
import gnuconnection.GnuRadioManager;
import gnuconnection.GnuRadioVariablesDriver;
import utility.OrekitUtility;
import utility.config.Config;
import utility.config.Config.ConfigGSNSystem;
import utility.debug.DebugLogger;

/**
 * Main class/entry point of the project.
 *
 * @version 1.0 17 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class Main {

    /**
     * Sets up all of the components and waits for fetch thread to be terminated
     * before finishing.
     * 
     * @param args launch arguments
     * @throws IOException          when resolving registry address and on fetcher
     *                              creation
     * @throws InterruptedException when interrupted while waiting for fetch thread
     */
    public static void main(String[] args) throws IOException, InterruptedException {
        DebugLogger.printLogString("TIM GSN Appliance starting up...");
        Config.get();
        OrekitUtility.setup("ext/orekit-data");
        DebugLogger.printLogString("Orekit data loaded");

        String registryAddress = resolveRegistryAddress();
        Fetcher fetcher = new Fetcher(registryAddress);
        Thread fetchThread = fetcher.getStartedFetchThread();

        ConfigGSNSystem config = Config.get().getGsnSystem();
        Propagator propagator = new Propagator(fetcher.getRegistry(), 60L * 60L * 24L * 2L, 10L,
            config.getTestMode());
        Thread propagationThread = propagator.startPropagating();
        SchedulerDefault scheduler = new SchedulerDefault(propagator, fetcher.getRegistry());

        PriorityFetchThread priorityFetchThread = new PriorityFetchThread();
        priorityFetchThread.getStartedFetchThread(scheduler.getActiveSession());

        GnuRadioManager connection = new GnuRadioManager("router/gnu/", 45012, 45013);
        GnuRadioVariablesDriver gnuDriver = new GnuRadioVariablesDriver(45010, true);
        Router router = new Router(connection, gnuDriver, scheduler, propagator);

        EmbeddedWebserverFull server = new EmbeddedWebserverFull(fetcher.getRegistry(), scheduler,
            propagator);

        fetchThread.join();
    }

    /**
     * Based on the config it either directly returns the defined registry or
     * launches a self hosted one which links to a single announcer server.
     * 
     * @return the resolved address for a registry server
     * @throws IOException incase an error accours when setting up the self hosted
     *                     registry
     */
    private static String resolveRegistryAddress() throws IOException {
        ConfigGSNSystem config = Config.get().getGsnSystem();
        if (config.getRegistryAddress() != null)
            return config.getRegistryAddress();

        if (config.getAnnouncerAddress() != null) {
            DebugRegistry registry = new DebugRegistry(
                new RegistryData("SelfHosted",
                    new MissionData("Single", new AnnouncerData(config.getAnnouncerAddress()))));
            registry.launch();
            return "http://localhost:9000";
        }

        throw new RuntimeException(
            """
            The config must at least contain one of "system/registry_address" or "system/announcer_address",
            both are missing or malformed
            """);
    }
}
