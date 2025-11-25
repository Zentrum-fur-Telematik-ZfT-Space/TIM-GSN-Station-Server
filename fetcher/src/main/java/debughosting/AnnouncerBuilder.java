/*
 * @(#)AnnouncerBuilder.java 1.0 2025/11/19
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
package debughosting;

import java.util.LinkedList;
import java.util.List;

import data.announcer.AnnouncerData;
import data.session.SessionData;

/**
 * Class modelling announcer characteristics after the builder pattern for json
 * de-/serialization.
 *
 * @version 1.0 19 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class AnnouncerBuilder {

    public final String address;
    private List<String> targets = new LinkedList<>();
    private List<SessionBuilder> sessions = new LinkedList<>();
    private MissionBuilder mission;

    public AnnouncerBuilder(MissionBuilder mission, String address) {
        this.mission = mission;
        this.address = "/announcer/" + address + "/";
    }

    /**
     * Builds AnnouncerData using the registry's base server address, this
     * announcer's relative address and the current targets.
     *
     * @return announcer data with fully resolved URL and current targets
     */
    public AnnouncerData extractData() {
        // build the entire string to the handler
        String url = mission.getRegistryBuilder().getServerAddress(address);
        return new AnnouncerData(url, targets.toArray(new String[0]));
    }

    /**
     * Returns a snapshot of all configured sessions as an array of SessionData.
     *
     * @return session data for each stored SessionBuilder
     */
    public SessionData[] extractSessions() {
        return sessions.stream().map(SessionBuilder::extractData).toArray(SessionData[]::new);
    }

    public AnnouncerBuilder addTarget(String target) {
        targets.add(target);
        return this;
    }

    public AnnouncerBuilder removeTarget(String target) {
        targets.remove(target);
        return this;
    }

    public Iterable<SessionBuilder> getSessions() { return sessions; }

    public SessionBuilder addSession(String name, int id, int prio) {
        SessionBuilder builder = new SessionBuilder(this, name, id, prio);
        sessions.add(builder);
        return builder;
    }

    public AnnouncerBuilder removeSession(SessionBuilder builder) {
        sessions.remove(builder);
        return this;
    }

    public MissionBuilder getMissionBuilder() { return mission; }

    public void clear() {
        while (!sessions.isEmpty()) {
            removeSession(sessions.get(0));
        }
    }
}
