/*
 * @(#)DebugRegistry.java 1.0 2025/11/17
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
package debugregistry;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.LinkedList;
import java.util.List;

import data.eventinterfaces.Extractable;
import data.registry.RegistryData;
import debughosting.HttpHandlerRegistry;
import debughosting.MissionBuilder;

/**
 * Substitute registry to host locally.
 *
 * @version 1.0 17 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class DebugRegistry implements Extractable<RegistryData> {

    private final RegistryData data;
    private final HttpServer server;
    private List<MissionBuilder> missions = new LinkedList<>();

    /**
     * Constructor of this class.
     * 
     * @param data the data that is going to be provided on a fetch
     * @throws IOException if an I/O error occurs during http server creation
     */
    public DebugRegistry(RegistryData data) throws IOException {
        this.data = data;
        server = HttpServer.create(new InetSocketAddress("localhost", 9000), 5);
        server.createContext("/", new HttpHandlerRegistry(this));
    }

    /**
     * Starts the debug registry, which acts as a server.
     */
    public void launch() { server.start(); }

    // Getters
    @Override
    public RegistryData extractData() { return data; }
    public HttpServer getServer() { return server; }
    public List<MissionBuilder> getMissions() { return missions; }
}
