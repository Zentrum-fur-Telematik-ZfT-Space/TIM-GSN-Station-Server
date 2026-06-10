/*
 * @(#)HttpHandlerUtility.java 1.1 2026/01/14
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
package utility;

import java.io.IOException;
import java.io.OutputStream;

import com.sun.net.httpserver.HttpExchange;

/**
 * Utility class providing helper methods for handling HTTP exchanges in web
 * services.
 * <p>
 * This class contains static utility methods that simplify common HTTP response
 * operations, such as sending responses with appropriate headers and status
 * codes. It is designed to reduce boilerplate code in HTTP handler
 * implementations.
 * <p>
 * This class cannot be instantiated as it serves purely as a utility class with
 * static methods only.
 * <h2>Usage Example</h2>
 * 
 * <pre>{@code
 * public class MyHandler implements HttpHandler {
 *     public void handle(HttpExchange exchange) throws IOException {
 *         String responseData = "{ \"status\": \"success\" }";
 *         HttpHandlerUtility.positiveResponse(exchange, responseData);
 *     }
 * }
 * }</pre>
 * 
 * @see HttpExchange
 * @see HttpHandler
 * 
 * @version 1.1 14th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class HttpHandlerUtility {

    /**
     * Private constructor to prevent instantiation of this utility class.
     */
    private HttpHandlerUtility() {}

    /**
     * Sends a successful HTTP 200 response with CORS headers enabled.
     * <p>
     * This method configures the HTTP response with:
     * <ul>
     * <li>HTTP status code 200 (OK)</li>
     * <li>CORS header allowing all origins
     * ({@code Access-Control-Allow-Origin: *})</li>
     * <li>Content-Length header based on the response string length</li>
     * </ul>
     * <p>
     * The response body is written as UTF-8 encoded bytes and the output stream is
     * automatically closed after writing.
     * <p>
     * <strong>Note:</strong> This method is intended primarily for debugging and
     * development purposes. The permissive CORS policy
     * ({@code Access-Control-Allow-Origin: *}) should be restricted in production
     * environments for security reasons.
     * 
     * @param exchange the HTTP exchange containing the request and response
     *                 context; must not be {@code null}
     * @param response the response body content to send to the client; must not be
     *                 {@code null}. The string is encoded as UTF-8 bytes.
     * @throws IOException          if an I/O error occurs while writing the
     *                              response or closing the output stream
     * @throws NullPointerException if either {@code exchange} or {@code response}
     *                              is {@code null}
     */
    public static void positiveResponse(HttpExchange exchange, String response) throws IOException {
        exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
        exchange.sendResponseHeaders(200, response.length());
        OutputStream os = exchange.getResponseBody();
        os.write(response.getBytes());
        os.close();
    }
}
