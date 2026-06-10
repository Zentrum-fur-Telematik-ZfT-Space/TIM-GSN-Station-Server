/*
 * @(#)SchedulerConnector.java 1.1 2026/01/14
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
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.RemoteException;
import java.rmi.server.ExportException;
import java.util.concurrent.TimeUnit;

import utility.debug.DebugLogger;

/**
 * Provides static utility methods for connecting to and hosting
 * {@link Scheduler} instances via Java RMI (Remote Method Invocation).
 * <p>
 * This connector class manages the RMI registry operations for the scheduler
 * service, including remote lookup, blocking retrieval, and hosting
 * capabilities. All scheduler instances are bound to port 7200 under the name
 * "Scheduler".
 * <p>
 * This class cannot be instantiated as it serves purely as a utility class with
 * static methods only.
 * <h2>Typical Usage - Client Side</h2>
 * 
 * <pre>{@code
 * // Non-blocking retrieval (returns null if not available)
 * Scheduler scheduler = SchedulerConnector.retrieveScheduler();
 * 
 * // Blocking retrieval (waits until scheduler becomes available)
 * Scheduler scheduler = SchedulerConnector.awaitScheduler();
 * }</pre>
 * 
 * <h2>Typical Usage - Server Side</h2>
 * 
 * <pre>{@code
 * Scheduler scheduler = new SchedulerImpl();
 * SchedulerConnector.hostScheduler(scheduler);
 * }</pre>
 * 
 * @see Scheduler
 * @see java.rmi.registry.Registry
 * 
 * @version 1.1 14th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class SchedulerConnector {

    private static String binding = "Scheduler";

    /**
     * Private constructor to prevent instantiation of this utility class.
     */
    private SchedulerConnector() {}

    /**
     * Blocks until a scheduler instance becomes available, then returns it.
     * <p>
     * This method repeatedly attempts to retrieve the scheduler every 5 seconds
     * until successful. It is useful when the scheduler may not be immediately
     * available at startup but is expected to become available shortly.
     * 
     * @return the scheduler singleton instance once it becomes available; never
     *         {@code null}
     * @throws InterruptedException if the thread is interrupted while waiting
     *                              between retrieval attempts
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
     * Attempts to retrieve the scheduler instance from the RMI registry.
     * <p>
     * This method performs a non-blocking lookup in the RMI registry on port 7200
     * for a scheduler bound under the name "Scheduler". If the scheduler is not
     * currently available or if an RMI error occurs, this method returns
     * {@code null}.
     * <p>
     * Any {@link RemoteException} or {@link NotBoundException} encountered during
     * lookup is logged and suppressed, resulting in a {@code null} return value.
     * 
     * @return the scheduler instance if available, or {@code null} if the scheduler
     *         cannot be found or an RMI error occurs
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
                "Error while retrieving the scheduler, error is " + e.getMessage());
        }
        return null;
    }

    /**
     * Hosts the specified scheduler instance in the RMI registry, making it
     * accessible to remote clients.
     * <p>
     * This method creates an RMI registry on port 7200 (or reuses an existing one)
     * and binds the provided scheduler under the name "Scheduler". If a scheduler
     * is already bound to this name, it will be replaced with the new instance.
     * <p>
     * This method is primarily intended for testing purposes or for manually
     * configuring the RMI scheduler service.
     * 
     * @param hostObject the scheduler instance to host and make available via RMI;
     *                   must not be {@code null}
     * @throws RemoteException      if an RMI communication error occurs during
     *                              registry operations or binding
     * @throws NullPointerException if {@code hostObject} is {@code null}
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
