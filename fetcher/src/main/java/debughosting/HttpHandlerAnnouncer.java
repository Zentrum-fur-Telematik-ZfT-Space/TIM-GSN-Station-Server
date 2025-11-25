/*
 * @(#)HttpHandlerAnnouncer.java 1.0 2025/11/19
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

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import utility.WebRequestUtility;

import static debughosting.HttpHandlerUtility.negativeResponse;
import static debughosting.HttpHandlerUtility.positiveResponse;

/**
 * Class handling announcer specific data extraction from http requests.
 *
 * @version 1.0 19 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class HttpHandlerAnnouncer implements HttpHandler {

    private RegistryBuilder builder;

    public HttpHandlerAnnouncer(RegistryBuilder builder) { this.builder = builder; }

    /**
     * Dispatches incoming HTTP requests either to the session list handler or the
     * packet handler based on the request path.
     *
     * @param exchange current HTTP exchange
     * @throws IOException if an I/O error occurs while handling the request
     */
    @Override
    public void handle(HttpExchange exchange) throws IOException {

        String request = exchange.getRequestURI().getPath();

        if (request.contains("/connect/")) {
            String[] parts = request.split("/connect/");
            if (parts.length != 2)
                negativeResponse(exchange, "Malformed packet request");
            else {
                parts[1] = parts[1].replace("/", "");
                handlePacketRequest(exchange, parts[0], Integer.parseInt(parts[1]));
            }
        }
        else
            handleSessionRequest(exchange, request);
    }

    /**
     * Handles requests for session lists of a specific announcer and responds with
     * a JSON array of {@code data.session.SessionData} for that announcer.
     *
     * @param exchange current HTTP exchange
     * @param request  requested path used to locate the announcer
     * @throws IOException if an I/O error occurs while writing the response
     */
    private void handleSessionRequest(HttpExchange exchange, String request) throws IOException {
        for (MissionBuilder mission : builder.getMissions()) {
            for (AnnouncerBuilder announcer : mission.getAnnouncer()) {
                if (!WebRequestUtility.urlEqual(request, announcer.address + "sessions/"))
                    continue;

                // we need to handle the states we will calculate
                Gson gson = new GsonBuilder()
                    .setFieldNamingStrategy(new WebRequestUtility.ResolveName())
                    .create();

                positiveResponse(exchange, gson.toJson(announcer.extractSessions()));
                return;
            }
        }
        negativeResponse(exchange,
            "There was no matching announcer with an address of \"" + request + "\"");
    }

    /**
     * Handles packet requests for a specific announcer and session id and responds
     * with a JSON array of {@code data.packet.PacketData}.
     *
     * @param exchange current HTTP exchange
     * @param address  announcer address extracted from the request path
     * @param id       session id extracted from the request path
     * @throws IOException if an I/O error occurs while writing the response
     */
    private void handlePacketRequest(HttpExchange exchange, String address, int id)
        throws IOException {
        for (MissionBuilder mission : builder.getMissions()) {
            for (AnnouncerBuilder announcer : mission.getAnnouncer()) {
                if (!WebRequestUtility.urlEqual(announcer.address, address))
                    continue;
                for (SessionBuilder session : announcer.getSessions()) {
                    if (session.id != id)
                        continue;

                    // we need to handle the states we will calculate
                    Gson gson = new GsonBuilder()
                        .setFieldNamingStrategy(new WebRequestUtility.ResolveName())
                        .create();

                    positiveResponse(exchange, gson.toJson(session.extractPackets()));
                    return;
                }
            }
        }
        negativeResponse(exchange, "There was no matching session with an id of \"" + id + "\"");
    }
}
