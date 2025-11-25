/*
 * @(#)HttpHandlerUtility.java 1.0 2025/11/19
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
import java.io.OutputStream;

import com.sun.net.httpserver.HttpExchange;

/**
 * Class providing util functions for handling ACKs.
 *
 * @version 1.0 19 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class HttpHandlerUtility {

    private HttpHandlerUtility() {}

    /**
     * Sends a 200 OK response with the given body and a permissive CORS header.
     *
     * @param exchange current HTTP exchange
     * @param response response body to send
     * @throws IOException if an I/O error occurs while writing the response
     */
    public static void positiveResponse(HttpExchange exchange, String response) throws IOException {
        exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
        exchange.sendResponseHeaders(200, response.length());
        OutputStream os = exchange.getResponseBody();
        os.write(response.getBytes());
        os.close();
    }

    /**
     * Sends a 400 Bad Request response with the given body and a permissive CORS
     * header.
     *
     * @param exchange current HTTP exchange
     * @param response response body to send
     * @throws IOException if an I/O error occurs while writing the response
     */
    public static void negativeResponse(HttpExchange exchange, String response) throws IOException {
        exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
        exchange.sendResponseHeaders(400, response.length());
        OutputStream os = exchange.getResponseBody();
        os.write(response.getBytes());
        os.close();
    }
}
