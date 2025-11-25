/*
 * @(#)MissionBuilder.java 1.0 2025/11/19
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
import data.registry.MissionData;

/**
 * Class modelling Mission characteristics after the builder pattern for json
 * de-/serialization.
 *
 * @version 1.0 19 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class MissionBuilder {

    private String identifier;
    private List<AnnouncerBuilder> announcer = new LinkedList<>();
    private RegistryBuilder registryBuilder;

    public MissionBuilder(RegistryBuilder registryBuilder, String identifier) {
        this.registryBuilder = registryBuilder;
        this.identifier = identifier;
    }

    /**
     * Builds {@code MissionData} for this mission using its identifier and the
     * current set of announcers.
     *
     * @return mission data snapshot
     */
    public MissionData extractData() {
        return new MissionData(identifier,
            announcer.stream().map(AnnouncerBuilder::extractData).toArray(AnnouncerData[]::new));
    }

    public AnnouncerBuilder addAnnouncer(String address) {
        AnnouncerBuilder builder = new AnnouncerBuilder(this, address);
        announcer.add(builder);
        return builder;
    }

    public Iterable<AnnouncerBuilder> getAnnouncer() { return announcer; }

    public MissionBuilder removeAnnouncer(AnnouncerBuilder builder) {
        announcer.remove(builder);
        return this;
    }

    public void clear() {
        while (!announcer.isEmpty()) {
            AnnouncerBuilder announcerBuilder = announcer.get(0);
            announcerBuilder.clear();
            removeAnnouncer(announcerBuilder);
        }
    }

    public RegistryBuilder getRegistryBuilder() { return registryBuilder; }
}
