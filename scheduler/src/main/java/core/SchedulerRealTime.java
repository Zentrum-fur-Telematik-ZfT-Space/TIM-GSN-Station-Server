/*
 * @(#)SchedulerRealTime.java 1.1 2026/01/14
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
import data.eventinterfaces.ObservableValue;
import data.eventinterfaces.ReadOnlyObservableList;
import data.eventinterfaces.ReadOnlyObservableValue;
import data.registry.RegistryDataExtractable;
import data.session.SessionDataExtractable;
import scheduling.SolvedTimeWindowOverlap;
import scheduling.SolverSelfManaged;
import utility.debug.DebugLogger;

import static utility.SatelliteUtility.now;

/**
 * A real-time scheduler implementation that continuously monitors and updates
 * the active session based on computed time window overlap solutions.
 * <p>
 * This scheduler operates in real-time by:
 * <ul>
 * <li>Automatically detecting when solution time windows become active or
 * expire</li>
 * <li>Responding to session priority changes and re-evaluating the active
 * session</li>
 * <li>Maintaining observable state for the current and upcoming solutions</li>
 * <li>Running a background thread that triggers re-evaluation at appropriate
 * times</li>
 * </ul>
 * <p>
 * The scheduler delegates the actual scheduling algorithm to a
 * {@link SolverSelfManaged} instance and focuses on the temporal management and
 * priority-based selection of sessions within their computed time windows.
 * <h2>Priority Management</h2> Session priorities can change dynamically during
 * execution. When a priority change occurs, the scheduler immediately
 * re-evaluates which session should be active within the current solution
 * window, potentially switching to a higher-priority session.
 * <h2>Thread Safety</h2> This class manages a background wait thread that
 * handles time-based re-evaluation. When solutions change, any existing wait
 * thread is interrupted and replaced with a new one targeting the updated
 * schedule.
 * 
 * @see Scheduler
 * @see SolverSelfManaged
 * @see SolvedTimeWindowOverlap
 * @see SessionDataExtractable
 * 
 * @version 1.1 14th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class SchedulerRealTime implements Scheduler {
    private SolverSelfManaged solver;
    private ObservableValue<SessionDataExtractable> activeSession;
    private ObservableValue<SolvedTimeWindowOverlap> activeSolution;
    private ObservableValue<SolvedTimeWindowOverlap> queuedSolution;
    private Thread waitThread;

    /**
     * Event handler that responds to priority updates in sessions.
     * <p>
     * When a session's priority changes, this handler re-evaluates the current
     * solution to determine if a different session should now be active. If a
     * higher-priority session is available within the current time window, the
     * active session is switched to that session.
     * <p>
     * This enables dynamic priority-based scheduling where urgent sessions can
     * preempt lower-priority ones without waiting for the next solution window.
     * 
     * @param <T> the type parameter (unused, maintained for interface
     *            compatibility)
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
     * Array event handler that subscribes to priority updates for newly added
     * sessions.
     * <p>
     * When a new session is added to the registry, this handler automatically
     * attaches a {@link PriorityUpdateEvent} listener to monitor future priority
     * changes for that session.
     * 
     * @param <T> the element type of the array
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
     * Constructs a real-time scheduler with the specified scheduling algorithm and
     * session registry.
     * <p>
     * The scheduler is initialized with the following behaviors:
     * <ul>
     * <li>Subscribes to solution updates from the solver to detect schedule
     * changes</li>
     * <li>Monitors all existing sessions for priority changes</li>
     * <li>Automatically subscribes to priority updates for newly added
     * sessions</li>
     * <li>Starts background threads to handle time-based re-evaluation</li>
     * </ul>
     * 
     * @param scheduler the solver containing the scheduling algorithm that computes
     *                  time window overlap solutions; must not be {@code null}
     * @param registry  the registry containing all sessions to be scheduled; must
     *                  not be {@code null}
     * @throws NullPointerException if either {@code scheduler} or {@code registry}
     *                              is {@code null}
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

    /**
     * Evaluates all current solutions to identify which one is active at the
     * present time.
     * <p>
     * A solution is considered active if its time window encompasses the current
     * time (i.e., the current time is after the solution's start time and before
     * its end time). If no solution is currently active, the active solution is set
     * to {@code null}.
     */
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
     * Evaluates all solutions to identify the next solution that will become active
     * after the current time.
     * <p>
     * Searches through all computed solutions to find the first one whose start
     * time is in the future. This represents the next queued solution that will
     * become active once its time window begins. If no future solutions exist, the
     * queued solution is set to {@code null}.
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
     * Updates the currently active solution and its associated session.
     * <p>
     * This method updates both the active solution and the active session
     * observable values. If the new solution is {@code null}, the active session is
     * also set to {@code null}. Changes are logged for debugging purposes.
     * 
     * @param newValue the solution to set as active, or {@code null} if no solution
     *                 is currently active
     */
    private void setActiveSolution(SolvedTimeWindowOverlap newValue) {
        activeSolution.set(newValue);
        activeSession.set(newValue != null ? newValue.getSession() : null);
        DebugLogger.printLogString("Active Solution changed: "
            + (activeSession.get() != null ? activeSession.get().getName() : "Null"));
    }

    /**
     * Starts a background thread that waits until the next re-evaluation point and
     * then updates the active and queued solutions.
     * <p>
     * If a wait thread is already running, it is interrupted and replaced with a
     * new thread targeting the updated schedule. The thread sleeps until the next
     * significant time point (either the end of the active solution or the start of
     * the queued solution), then re-evaluates which solution should be active.
     * <p>
     * This method ensures the scheduler responds promptly to time-based transitions
     * between solutions without continuous polling.
     */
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
     * Sleeps until the specified target time is reached, using a dynamic polling
     * approach to accommodate time configuration changes.
     * <p>
     * This method repeatedly sleeps in 10-second intervals until the target time is
     * within 10 seconds, then performs a final precise sleep. The polling approach
     * allows the system to respond to configuration changes that might affect time
     * progression (e.g., simulated time acceleration).
     * <p>
     * An additional 1-second buffer is added after reaching the target to ensure
     * the target time has definitely passed.
     * 
     * @param target the absolute time to sleep until; must be in the future
     * @throws InterruptedException if the thread is interrupted while sleeping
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
     * Determines the next time point at which the scheduler needs to re-evaluate
     * the active solution.
     * <p>
     * The re-evaluation point is determined as follows:
     * <ul>
     * <li>If an active solution exists, returns its end time</li>
     * <li>Otherwise, if a queued solution exists, returns its start time</li>
     * <li>If neither exists, returns {@code null}</li>
     * </ul>
     * 
     * @return the absolute time of the next re-evaluation point, or {@code null} if
     *         no solutions are available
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
