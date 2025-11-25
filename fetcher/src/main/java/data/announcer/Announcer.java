/*
 * @(#)Announcer.java 1.0 2025/11/19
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
package data.announcer;

import java.net.ConnectException;
import java.util.List;
import java.util.Objects;

import com.google.gson.JsonSyntaxException;

import data.eventinterfaces.Overwritable;
import data.eventinterfaces.ReadOnlyObservableList;
import data.eventinterfaces.ObservableList;
import data.eventinterfaces.OverwritableList;
import data.registry.Registry;
import data.session.SessionDataExtractable;
import data.session.Session;
import data.session.SessionData;
import data.session.SessionTestMode;
import utility.WebRequestUtility;
import utility.debug.DebugLogger;

/**
 * Announcer class modelling SSA's idea of an announcer and providing an update
 * mechanism for known sessions.
 *
 * @version 1.0 19 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class Announcer implements AnnouncerDataExtractable, Overwritable<AnnouncerData> {

    private String address;
    private ObservableList<String> targets;
    private OverwritableList<Session, SessionData> sessions;
    private Registry registry;
    private int priority;

    public Announcer(Registry registry, AnnouncerData data) {
        this.registry = registry;
        address = data.address;
        targets = new ObservableList<>(List.of(data.targets));
        sessions = new OverwritableList<>();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (o instanceof Announcer announcer)
            return AnnouncerData.equals(this, announcer);
        if (o instanceof AnnouncerData data)
            return AnnouncerData.equals(this, data);
        return false;
    }

    @Override
    public int hashCode() { return Objects.hash(getAddress()); }

    /**
     * Reloads sessions from this announcer's remote endpoint and updates the local
     * session list. For each loaded session, the priority is set to its index in
     * the list and an attempt is made to reload its packets.
     * <p>
     * 
     * @param inTestMode if {@code true}, creates SessionTestMode instances;
     *                   otherwise creates Session instances
     * @throws ConnectException    if a connection-related error occurs while
     *                             loading session data
     * @throws JsonSyntaxException if the received JSON cannot be parsed
     */
    public boolean reloadSessions(boolean inTestMode) throws ConnectException, JsonSyntaxException {
        String target = WebRequestUtility.resolveURLTrustMeBro(address, "sessions/");
        SessionData[] newSessions = WebRequestUtility.loadFromURL(target, SessionData[].class);

        boolean result;
        if (inTestMode)
            result = sessions.overrideFromData(List.of(newSessions),
                data -> new SessionTestMode(this, data));
        else
            result = sessions.overrideFromData(List.of(newSessions),
                data -> new Session(this, data));

        int index = 0;
        for (Session session : sessions) {
            session.overwritePriority(index);
            try {
                session.reloadPackets();
            }
            catch (Exception e) {
                DebugLogger
                    .printErrorString("Failed to reload Packages for Session " + session.getName());
                DebugLogger.printErrorString(" -> " + e.getMessage());
            }
            index++;
        }
        return result;
    }

    @Override
    public boolean overwrite(AnnouncerData data) {
        return targets.overrideValues(List.of(data.targets));
    }

    /**
     * Sets the priority value for this announcer.
     *
     * @param priority new priority value
     */
    public void overwritePriority(int priority) { this.priority = priority; }

    @Override
    public AnnouncerData extractData() {
        return new AnnouncerData(address, targets.toArray(new String[] {}));
    }

    // Getters
    public Registry getRegistry() { return registry; }
    @Override
    public String getAddress() { return address; }
    @Override
    public int getPriority() { return priority; }

    /**
     * Returns a read-only observable view of the sessions provided by this
     * announcer.
     */
    @Override @SuppressWarnings("unchecked") // Unchecked cast required to expose the underlying
                                             // sessions
    public ReadOnlyObservableList<SessionDataExtractable> getSessions() {
        return (ReadOnlyObservableList<SessionDataExtractable>) (ReadOnlyObservableList<?>) sessions;
    }
}
