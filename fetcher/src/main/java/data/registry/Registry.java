/*
 * @(#)Registry.java 1.0 2025/11/19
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
package data.registry;

import java.net.ConnectException;
import java.rmi.Remote;
import java.util.List;
import java.util.Objects;

import org.orekit.propagation.analytical.tle.TLE;

import com.google.gson.JsonSyntaxException;

import data.announcer.Announcer;
import data.eventinterfaces.Overwritable;
import data.eventinterfaces.ReadOnlyObservableList;
import data.eventinterfaces.OverwritableList;
import data.eventinterfaces.SelectedObservableList;
import data.session.ReadOnlySessionList;
import data.session.SessionDataExtractable;
import data.session.UnifiedSessionList;
import utility.WebRequestUtility;
import utility.debug.DebugLogger;

/**
 * Class defining interaction with registry component and its data.
 *
 * @version 1.0 19 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class Registry implements RegistryDataExtractable, Overwritable<RegistryData>, Remote {
    
    private final String name;
    private final OverwritableList<Mission, MissionData> missions;
    private final UnifiedSessionList<Mission> allSessions;
    private final SelectedObservableList<SessionDataExtractable, TLE> allTLEs;
    private final String serverRoot;

    /**
     * Creates a registry backed by a remote server and initializes missions,
     * sessions and TLE views from the server's registry data.
     *
     * @param serverRoot base URL of the remote registry endpoint
     * @throws ConnectException if the initial registry data cannot be fetched
     */
    public Registry(String serverRoot) throws ConnectException {
        this.serverRoot = serverRoot;
        RegistryData data = fetchData();
        name = data.name;
        missions = new OverwritableList<>();
        overwrite(data);
        reloadRegistry();
        allSessions = new UnifiedSessionList<>(missions, Mission::getAllSessions);
        allTLEs = new SelectedObservableList<>(allSessions, session -> session.getTle().get());
    }

    public String getName() { return name; }

    /**
     * Returns a read-only observable view of the missions in this registry.
     */
    @SuppressWarnings("unchecked") // Unchecked cast to expose missions via their extractable
                                   // interface
    public ReadOnlyObservableList<MissionDataExtractable> getMissions() {
        return (ReadOnlyObservableList<MissionDataExtractable>) (ReadOnlyObservableList<?>) missions;
    }

    public ReadOnlySessionList getAllSessions() { return allSessions; }

    public ReadOnlyObservableList<TLE> getAllTLEs() { return allTLEs; }

    private RegistryData fetchData() throws ConnectException, JsonSyntaxException {
        return WebRequestUtility.loadFromURL(serverRoot, RegistryData.class);
    }

    /**
     * Refetches registry data from the remote server and applies it to this
     * instance.
     *
     * @return {@code true} if the reload succeeded; {@code false} if an error
     *         occurred
     */
    public boolean reloadRegistry() {
        try {
            overwrite(fetchData());
            return true;
        }
        catch (Exception e) {
            DebugLogger.printErrorString("Failed to reload Registry");
            return false;
        }
    }

    /**
     * Reloads sessions for all announcers of all missions.
     *
     * @param inTestMode whether announcers should reload sessions in test mode
     */
    public void reloadAnnouncers(boolean inTestMode) {
        for (Mission mission : missions) {
            for (Announcer announcer : mission.getEditableAnnouncers()) {
                DebugLogger.printLogString(
                    "Announcer " + announcer.getAddress() + " has prio:" + announcer.getPriority());
                try {
                    announcer.reloadSessions(inTestMode);
                }
                catch (Exception e) {
                    DebugLogger
                        .printErrorString("Failed to reload Announcer " + announcer.getAddress());
                    DebugLogger.printErrorString(" -> " + e.getMessage());
                }
            }
        }
    }

    /**
     * Updates the missions in this registry from the given registry data and
     * recalculates announcer priorities.
     *
     * @param data new registry data
     * @return {@code true} if the missions list was modified according to the new
     *         data; {@code false} otherwise
     */
    @Override
    public boolean overwrite(RegistryData data) {
        boolean result = missions.overrideFromData(List.of(data.missions),
            missionData -> new Mission(this, missionData));

        int index = 0;
        for (Mission mission : missions) {
            for (Announcer announcer : mission.getEditableAnnouncers()) {
                announcer.overwritePriority(index);
                index++;
            }
        }

        return result;
    }

    @Override
    public RegistryData extractData() {
        return new RegistryData(name, missions.toArray(MissionData[]::new));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (o instanceof Registry session)
            return RegistryData.equals(this, session);
        if (o instanceof RegistryData data)
            return RegistryData.equals(this, data);
        return false;
    }

    @Override
    public int hashCode() { return Objects.hash(name); }

    @Override
    public SessionDataExtractable getSession(int noradId) {
        for (SessionDataExtractable session : allSessions) {
            if (session.getNoradID() == noradId)
                return session;
        }
        return null;
    }

    @Override
    public Iterable<SessionDataExtractable> getSessions() { return allSessions; }
}
