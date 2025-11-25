/*
 * @(#)SchedulerConnector.java 1.0 2025/11/23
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

import java.rmi.NotBoundException;
import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.ExportException;
import java.util.concurrent.TimeUnit;

import utility.debug.DebugLogger;

/**
 * Class providing the opportunity to run a stripped-down/dummy version of the
 * scheduler, e.g. for testing purposes.
 *
 * @version 1.0 24 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class SchedulerConnector {

    private static String binding = "Scheduler";

    /**
     * Make default constructor private
     */
    private SchedulerConnector() {}

    /**
     * Blocks code execution until scheduler is created and available. Then returns
     * the scheduler instance
     * 
     * @return Scheduler singleton instance
     */
    public static Scheduler awaitScheduler() throws InterruptedException {
        while (true) {
            Scheduler scheduler = retrieveScheduler();
            if (scheduler != null)
                return scheduler;
            TimeUnit.SECONDS.sleep(5);
        }
    }

    /**
     * Getter for the scheduler singleton.
     * 
     * @return Scheduler instance, may be null
     */
    public static Scheduler retrieveScheduler() {
        try {
            java.rmi.registry.Registry registry = LocateRegistry.getRegistry(7200);
            Scheduler scheduler = (Scheduler) registry.lookup(binding);
            if (scheduler != null)
                return scheduler;
        }
        catch (RemoteException | NotBoundException e) {
            DebugLogger.printErrorString(
                "Error while retrieving the propagator, error is " + e.getMessage());
        }
        return null;
    }

    /**
     * Hosting the scheduler for test purposes.
     * 
     * @param hostObject Scheduler to be hosted
     */
    public static void hostScheduler(Scheduler hostObject) throws RemoteException {

        // create the controller and make it available via rmi
        Registry registry;
        try {
            registry = LocateRegistry.createRegistry(7200);
        }
        catch (ExportException e) {
            registry = LocateRegistry.getRegistry(7200);
        }

        registry.rebind(binding, hostObject);
    }
}
