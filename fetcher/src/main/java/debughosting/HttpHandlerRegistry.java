/*
 * @(#)HttpHandlerRegistry.java 1.0 2025/11/19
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

import data.eventinterfaces.Extractable;
import data.registry.RegistryData;
import utility.WebRequestUtility;

/**
 * Class handling registry specific data extraction from http requests.
 *
 * @version 1.0 19 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class HttpHandlerRegistry implements HttpHandler {

    private Extractable<RegistryData> target;

    public HttpHandlerRegistry(Extractable<RegistryData> target) { this.target = target; }

    /**
     * Serializes the current RegistryData to JSON and sends it as the HTTP response
     * body.
     *
     * @param exchange current HTTP exchange
     * @throws IOException if an I/O error occurs while writing the response
     */
    @Override
    public void handle(HttpExchange exchange) throws IOException {

        // we need to handle the states we will calculate
        Gson gson = new GsonBuilder()
            .setFieldNamingStrategy(new WebRequestUtility.ResolveName())
            .create();

        String json = gson.toJson(target.extractData());
        HttpHandlerUtility.positiveResponse(exchange, json);
    }
}
