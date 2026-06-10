/*
 * @(#)DebugScheduler.java 1.1 2026/01/14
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

import java.util.List;

import data.eventinterfaces.ReadOnlyObservableList;
import data.eventinterfaces.ReadOnlyObservableValue;
import data.eventinterfaces.ObservableList;
import data.eventinterfaces.ObservableValue;
import data.session.SessionDataExtractable;
import scheduling.SolvedTimeWindowOverlap;

public class DebugScheduler implements Scheduler {
    private ObservableValue<SessionDataExtractable> activeSession = new ObservableValue<SessionDataExtractable>(null);
    private ObservableValue<SolvedTimeWindowOverlap> queuedSolution = new ObservableValue<SolvedTimeWindowOverlap>(null);
    private ObservableValue<SolvedTimeWindowOverlap> activeSolution = new ObservableValue<SolvedTimeWindowOverlap>(null);
    private ObservableList<SolvedTimeWindowOverlap> allSolutions;

    public void OverwriteActiveSolution(SolvedTimeWindowOverlap newSolution) {
        activeSession.set(newSolution != null ? newSolution.getSession() : null);
        activeSolution.set(newSolution);
    }

    public void OverwriteQueuedSolution(SolvedTimeWindowOverlap newSolution) {
        queuedSolution.set(newSolution);
    }

    public void OverwriteAllSolutions(List<SolvedTimeWindowOverlap> newSolutions) {
        allSolutions.overrideValues(newSolutions);
    }
    
    @Override public ReadOnlyObservableValue<SessionDataExtractable> getActiveSession() { return activeSession; }
    @Override public ReadOnlyObservableValue<SolvedTimeWindowOverlap> getActiveSolution() { return activeSolution; }
    @Override public ReadOnlyObservableValue<SolvedTimeWindowOverlap> getQueuedSolution() { return queuedSolution; }
    @Override public ReadOnlyObservableList<SolvedTimeWindowOverlap> getAllSolutions() { return allSolutions; }
}
