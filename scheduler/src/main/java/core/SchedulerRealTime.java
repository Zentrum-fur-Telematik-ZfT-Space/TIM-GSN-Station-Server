/*
 * @(#)SchedulerRealTime.java 1.0 2025/11/23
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

import org.orekit.time.AbsoluteDate;

import data.eventinterfaces.ArrayEvent;
import data.eventinterfaces.EventHandler;
import data.eventinterfaces.ReadOnlyObservableList;
import data.eventinterfaces.ReadOnlyObservableValue;
import data.eventinterfaces.ObservableValue;
import data.registry.RegistryDataExtractable;
import data.session.SessionDataExtractable;
import scheduling.SolverSelfManaged;
import scheduling.SolvedTimeWindowOverlap;
import utility.debug.DebugLogger;

import static utility.SatelliteUtility.now;

/**
 * Class providing base class for scheduler, which runs as a realtime system
 * (schedules solution in reference to current point in time).
 *
 * @version 1.0 24 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class SchedulerRealTime implements Scheduler {
    private SolverSelfManaged solver;
    private ObservableValue<SessionDataExtractable> activeSession;
    private ObservableValue<SolvedTimeWindowOverlap> activeSolution;
    private ObservableValue<SolvedTimeWindowOverlap> queuedSolution;
    private Thread waitThread;

    /**
     * React on priority updates in active session. Priority updates may change the
     * selected active session if a session also available in the solution window
     * gets a higher priority.
     */
    private class PriorityUpdateEvent<T> implements EventHandler<T> {
        @Override
        public void onEventOccurred(Object context) {
            if (activeSolution.get() == null) {
                if (queuedSolution.get() != null) {
                    queuedSolution.get().updatePriorityNotifier();
                }
                return;
            }
            String oldSession = activeSolution.get().getSession().getName();
            activeSolution.get().updatePriorityNotifier();
            String newSession = activeSolution.get().getSession().getName();
            activeSession.set(activeSolution.get().getSession());
            DebugLogger.printLogString("Updated prio of current solution, changed from "
                + oldSession + ", to " + newSession);
        }
    }

    /**
     * Adds priority update subscription, in order to react to changes in the
     * priority given by the announcer.
     */
    private class SessionUpdate<T> implements ArrayEvent<T> {
        @Override
        public void onElementAdded(T element) {
            if (element instanceof SessionDataExtractable castedSession) {
                castedSession = (SessionDataExtractable) element;
                castedSession.getPriority().subscribe(new PriorityUpdateEvent<>());
            }
        }
    }

    /**
     * Constructs the real time scheduler with a scheduling algorithm and the
     * registry instance.
     * 
     * @param scheduler Scheduler which contains the actual scheduling algorithm
     * @param registry  Registry for session management and updates
     */
    public SchedulerRealTime(SolverSelfManaged scheduler, RegistryDataExtractable registry) {
        activeSession = new ObservableValue<>(null);
        activeSolution = new ObservableValue<>(null);
        queuedSolution = new ObservableValue<>(null);

        solver = scheduler;
        solver.getSolution().subscribe(new ArrayEvent<SolvedTimeWindowOverlap>() {
            @Override
            public void onAnyChange() {
                findActiveSolution();
                findQueuedSolution();
                awaitReevaluation();
            }
        });

        // monitor changes in active solution, to immediately check for priority
        // reordering
        activeSolution.subscribe(new PriorityUpdateEvent<>());

        // monitor priority changes and immediately reorder the active session
        // appropriately
        for (SessionDataExtractable s : registry.getAllSessions()) {
            s.getPriority().subscribe(new PriorityUpdateEvent<>());
        }
        registry.getAllSessions().subscribe(new SessionUpdate<>());
    }

    /** Evaluates all current solutions to find the active one */
    private void findActiveSolution() {
        AbsoluteDate now = now();
        ReadOnlyObservableList<SolvedTimeWindowOverlap> solvedTimeWindows = solver.getSolution();
        for (SolvedTimeWindowOverlap window : solvedTimeWindows) {
            if (window.getStart().isBefore(now) && window.getEnd().isAfter(now)) {
                setActiveSolution(window);
                return;
            }
        }

        setActiveSolution(null);
    }

    /**
     * Evaluates all solutions to find the next one after the currently active
     * session
     */
    private void findQueuedSolution() {
        AbsoluteDate now = now();
        ReadOnlyObservableList<SolvedTimeWindowOverlap> solvedTimeWindows = solver.getSolution();
        for (SolvedTimeWindowOverlap window : solvedTimeWindows) {
            if (window.getStart().isAfter(now)) {
                queuedSolution.set(window);
                return;
            }
        }
        queuedSolution.set(null);
    }

    /**
     * Updates the currently active solution.
     * 
     * @param newValue Solution which should be set as active
     */
    private void setActiveSolution(SolvedTimeWindowOverlap newValue) {
        activeSolution.set(newValue);
        activeSession.set(newValue != null ? newValue.getSession() : null);
        DebugLogger.printLogString("Active Solution changed: "
            + (activeSession.get() != null ? activeSession.get().getName() : "Null"));
    }

    /** Wait until enough time passed so a new Solution is active */
    private void awaitReevaluation() {
        if (waitThread != null && waitThread.isAlive()) {
            waitThread.interrupt();
            DebugLogger.printTraceString("Interrupted previous WaitThread");
        }
        waitThread = new Thread(() -> {
            try {
                AbsoluteDate target = getNextWaitPoint();
                while (target != null && target.isAfter(now())) {
                    dynamicSleep(target);
                    findActiveSolution();
                    findQueuedSolution();
                    target = getNextWaitPoint();
                }
            }
            catch (InterruptedException e) {
                DebugLogger.printErrorString(
                    "Error while awaiting re-evaluation, error is " + e.getMessage());
            }
        });
        waitThread.start();
    }

    /**
     * Helper function required so we can change the time using the config parameter
     * 
     * @param target Time until we want to sleep (absolute time)
     */
    private void dynamicSleep(AbsoluteDate target) throws InterruptedException {
        long interval = 10;
        while (target.durationFrom(now()) > interval) {
            Thread.sleep(interval * 1000);
        }
        if (target.durationFrom(now()) > 0)
            Thread.sleep((long) target.durationFrom(now()) * 1000);
        Thread.sleep(1000);
    }

    /**
     * Gets the time until we have to reevalute again, i.e. end of available
     * solutions.
     * 
     * @return Time until we have solutions available in the scheduler
     */
    private AbsoluteDate getNextWaitPoint() {
        if (activeSolution.get() != null)
            return activeSolution.get().getEnd();
        if (queuedSolution.get() != null)
            return queuedSolution.get().getStart();
        return null;
    }

    @Override
    public ReadOnlyObservableValue<SessionDataExtractable> getActiveSession() {
        return activeSession;
    }

    @Override
    public ReadOnlyObservableValue<SolvedTimeWindowOverlap> getActiveSolution() {
        return activeSolution;
    }

    @Override
    public ReadOnlyObservableValue<SolvedTimeWindowOverlap> getQueuedSolution() {
        return queuedSolution;
    }

    @Override
    public ReadOnlyObservableList<SolvedTimeWindowOverlap> getAllSolutions() {
        return solver.getSolution();
    }
}
