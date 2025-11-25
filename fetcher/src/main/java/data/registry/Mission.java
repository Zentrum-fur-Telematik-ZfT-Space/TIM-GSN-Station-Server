/*
 * @(#)Mission.java 1.0 2025/11/19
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

import java.util.List;
import java.util.Objects;

import data.announcer.Announcer;
import data.announcer.AnnouncerData;
import data.announcer.AnnouncerDataExtractable;
import data.eventinterfaces.Overwritable;
import data.eventinterfaces.ReadOnlyObservableList;
import data.eventinterfaces.OverwritableList;
import data.session.ReadOnlySessionList;
import data.session.UnifiedSessionList;

/**
 * Class modelling the characteristics of a mission.
 *
 * @version 1.0 19 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class Mission implements MissionDataExtractable, Overwritable<MissionData> {

    private String name;
    private OverwritableList<Announcer, AnnouncerData> announcers;
    private UnifiedSessionList<Announcer> allSessions;
    private Registry registry;

    /**
     * Creates a mission from registry data by constructing its announcers and
     * building a unified view of all sessions from those announcers.
     *
     * @param registry owning registry instance
     * @param data     mission data received from the registry
     */
    public Mission(Registry registry, MissionData data) {
        this.registry = registry;
        name = data.name;
        announcers = new OverwritableList<>(List.of(data.announcers),
            announcerData -> new Announcer(registry, announcerData));
        allSessions = new UnifiedSessionList<>(announcers, announcer -> announcer.getSessions());
    }

    public String getName() { return name; }

    public ReadOnlySessionList getAllSessions() { return allSessions; }

    /**
     * Returns a read-only observable view of the announcers for this mission.
     */
    @SuppressWarnings("unchecked") // Unchecked cast to expose announcers via their extractable
                                   // interface
    public ReadOnlyObservableList<AnnouncerDataExtractable> getAnnouncers() {
        return (ReadOnlyObservableList<AnnouncerDataExtractable>) (ReadOnlyObservableList<?>) announcers;
    }

    public OverwritableList<Announcer, AnnouncerData> getEditableAnnouncers() { return announcers; }

    /**
     * Updates this mission's announcers from the given mission data.
     *
     * @param data new mission data
     * @return {@code true} if the announcer list or its elements changed;
     *         {@code false} otherwise
     */
    @Override
    public boolean overwrite(MissionData data) {
        return announcers.overrideFromData(List.of(data.announcers),
            announcerData -> new Announcer(registry, announcerData));
    }

    @Override
    public MissionData extractData() {
        return new MissionData(name, announcers.toExtractedArray(AnnouncerData[]::new));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (o instanceof Mission session)
            return MissionData.equals(this, session);
        if (o instanceof MissionData data)
            return MissionData.equals(this, data);
        return false;
    }

    @Override
    public int hashCode() { return Objects.hash(name); }
}
