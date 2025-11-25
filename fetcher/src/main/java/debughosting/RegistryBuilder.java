/*
 * @(#)RegistryBuilder.java 1.0 2025/11/19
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

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.LinkedList;
import java.util.List;

import com.sun.net.httpserver.HttpServer;

import data.eventinterfaces.Extractable;
import data.registry.MissionData;
import data.registry.RegistryData;
import utility.WebRequestUtility;

/**
 * Class modelling registry characteristics after the builder pattern for json
 * de-/serialization.
 *
 * @version 1.0 19 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class RegistryBuilder implements Extractable<RegistryData> {

    public final String identifier;
    public final HttpServer server;
    private List<MissionBuilder> missions = new LinkedList<>();

    /**
     * Creates a registry builder and starts a HTTP server on {@code localhost:9000}
     * with handlers for registry and announcer endpoints.
     *
     * @param identifier registry name
     * @throws IOException if the HTTP server cannot be created
     */
    public RegistryBuilder(String identifier) throws IOException {
        this.identifier = identifier;
        server = HttpServer.create(new InetSocketAddress("localhost", 9000), 5);
        server.createContext("/", new HttpHandlerRegistry(this));
        server.createContext("/announcer/", new HttpHandlerAnnouncer(this));
        server.start();
    }

    public MissionBuilder addMission(String identifier) {
        MissionBuilder builder = new MissionBuilder(this, identifier);
        missions.add(builder);
        return builder;
    }

    public Iterable<MissionBuilder> getMissions() { return missions; }

    public RegistryBuilder addMission(MissionBuilder builder) {
        missions.add(builder);
        return this;
    }

    public RegistryBuilder overwriteMissions(List<MissionBuilder> newMissions) {
        missions = newMissions;
        return this;
    }

    public RegistryBuilder removeMission(MissionBuilder builder) {
        missions.remove(builder);
        return this;
    }

    public void clear() {
        for (MissionBuilder mission : missions) {
            mission.clear();
        }
        missions.clear();
    }

    /**
     * Builds RegistryData for this registry using its identifier and the current
     * set of missions.
     *
     * @return registry data snapshot
     */
    @Override
    public RegistryData extractData() {
        return new RegistryData(identifier,
            missions.stream().map(MissionBuilder::extractData).toArray(MissionData[]::new));
    }

    public String getServerAddress() { return "http://localhost:9000"; }

    /**
     * Resolves the given relative path against this registry's base server URL.
     *
     * @param appendage relative path to append to the base URL
     * @return full URL string
     */
    public String getServerAddress(String appendage) {
        return WebRequestUtility.resolveURLTrustMeBro(getServerAddress(), appendage);
    }
}
