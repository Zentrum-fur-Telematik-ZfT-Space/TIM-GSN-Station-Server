/*
 * @(#)HttpHandlerAnnouncer.java 1.1 2026/01/19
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

import data.packet.PacketData;
import data.session.SessionData;
import utility.WebRequestUtility;

import static debughosting.HttpHandlerUtility.negativeResponse;
import static debughosting.HttpHandlerUtility.positiveResponse;

/**
 * HTTP request handler for announcer-related REST API endpoints.
 * <p>
 * This handler implements the announcer service layer of the satellite tracking
 * system's HTTP API, providing access to session configurations and received
 * packet data. It serves as the bridge between HTTP clients and the backend
 * {@link RegistryBuilder} configuration, exposing announcer data through
 * RESTful JSON endpoints.
 * <p>
 * <strong>Supported Endpoints:</strong> This handler serves two primary
 * endpoint patterns:
 * <ol>
 * <li><strong>Session List Endpoint:</strong>
 * {@code /announcer/<announcer-id>/sessions/} <br>
 * Returns all sessions configured for a specific announcer</li>
 * <li><strong>Packet Data Endpoint:</strong>
 * {@code /announcer/<announcer-id>/connect/<session-id>/} <br>
 * Returns packet data received for a specific session</li>
 * </ol>
 * <p>
 * <strong>Request Routing:</strong> The handler examines the request URI path
 * to determine routing:
 * <ul>
 * <li>Paths containing {@code "/connect/"} → routed to packet data handler</li>
 * <li>All other paths → routed to session list handler</li>
 * </ul>
 * <p>
 * <strong>Endpoint Details - Session List:</strong>
 * 
 * <pre>
 * <b>Endpoint:</b> GET /announcer/{announcer-id}/sessions/
 * 
 * <b>Description:</b> Returns all satellite sessions configured for the specified announcer
 * 
 * <b>URL Parameters:</b>
 *   {announcer-id} - The announcer identifier (e.g., "primary", "backup-01")
 * 
 * <b>Success Response (HTTP 200):</b>
 *   Content-Type: application/json
 *   Body: Array of SessionData objects
 *   
 *   Example:
 *   [
 *     {
 *       "name": "ISS",
 *       "id": 25544,
 *       "priority": 100,
 *       "centerFreqDown": 437.8,
 *       "centerFreqUp": 145.99,
 *       "modulation": "FM",
 *       "tle": { ... },
 *       "target": "tcp://receiver:5000",
 *       "txPowerMax": 25.0,
 *       "expires": "2026-12-31",
 *       "ingest": ["tcp://demod:8000"]
 *     },
 *     {
 *       "name": "NOAA-19",
 *       "id": 33591,
 *       "priority": 50,
 *       "centerFreq": 137.1,
 *       "modulation": "APT",
 *       ...
 *     }
 *   ]
 * 
 * <b>Error Response (HTTP 400 or 404):</b>
 *   Content-Type: text/plain
 *   Body: Error description
 *   
 *   Example: "There was no matching announcer with an address of \"/announcer/unknown/sessions/\""
 * </pre>
 * <p>
 * <strong>Endpoint Details - Packet Data:</strong>
 * 
 * <pre>
 * <b>Endpoint:</b> GET /announcer/{announcer-id}/connect/{session-id}/
 * 
 * <b>Description:</b> Returns packet data received for a specific session
 * 
 * <b>URL Parameters:</b>
 *   {announcer-id} - The announcer identifier
 *   {session-id}   - The numeric session identifier (e.g., 25544)
 * 
 * <b>Success Response (HTTP 200):</b>
 *   Content-Type: application/json
 *   Body: Array of PacketData objects
 *   
 *   Example:
 *   [
 *     {
 *       "id": "packet-001",
 *       "timestamp": "2026-01-19T10:30:00Z",
 *       "data": "...",
 *       ...
 *     },
 *     {
 *       "id": "packet-002",
 *       "timestamp": "2026-01-19T10:31:00Z",
 *       "data": "...",
 *       ...
 *     }
 *   ]
 * 
 * <b>Error Responses:</b>
 *   HTTP 400 - Malformed request (invalid session ID format)
 *   Body: "Malformed packet request"
 *   
 *   HTTP 404 - Session not found
 *   Body: "There was no matching session with an id of \"99999\""
 * </pre>
 * <p>
 * <strong>Request Flow Example:</strong>
 * 
 * <pre>{@code
 * // Client requests session list
 * GET /announcer/primary/sessions/
 * 
 * ↓ Handler.handle() receives request
 * ↓ Path doesn't contain "/connect/" → route to session handler
 * ↓ handleSessionRequest() searches for announcer with address "/announcer/primary/"
 * ↓ Found! Extract session data: announcer.extractSessions()
 * ↓ Serialize to JSON using Gson
 * ↓ Send HTTP 200 with JSON body
 * 
 * // Client requests packet data
 * GET /announcer/primary/connect/25544/
 * 
 * ↓ Handler.handle() receives request
 * ↓ Path contains "/connect/" → route to packet handler
 * ↓ Split path: address="/announcer/primary/", id=25544
 * ↓ handlePacketRequest() searches for announcer and session
 * ↓ Found! Extract packet data: session.extractPackets()
 * ↓ Serialize to JSON using Gson
 * ↓ Send HTTP 200 with JSON body
 * }</pre>
 * <p>
 * <strong>JSON Serialization:</strong> This handler uses Gson with a custom
 * field naming strategy ({@link WebRequestUtility.ResolveName}) to serialize
 * data objects. The naming strategy handles conversion between Java naming
 * conventions (camelCase) and JSON field names as needed.
 * <p>
 * <strong>Error Handling:</strong> The handler performs validation and returns
 * appropriate error responses:
 * <ul>
 * <li>Malformed packet requests (invalid URL structure) → HTTP 400</li>
 * <li>Unknown announcer address → HTTP 404 with descriptive message</li>
 * <li>Unknown session ID → HTTP 404 with descriptive message</li>
 * <li>Number format errors in session ID → Propagated as exception</li>
 * </ul>
 * <p>
 * <strong>Thread Safety:</strong> This handler may be called concurrently by
 * the HTTP server for different requests. The handler itself is thread-safe as
 * it only reads from the {@link RegistryBuilder} and creates new Gson instances
 * per request. However, the safety of concurrent access depends on the thread
 * safety of the underlying {@link RegistryBuilder}.
 * <p>
 * <strong>Typical Usage Pattern:</strong>
 * 
 * <pre>{@code
 * // Server setup
 * RegistryBuilder registry = new RegistryBuilder("https://server.com/api");
 * 
 * // Configure missions and announcers
 * MissionBuilder mission = registry.addMission("ISS Tracking");
 * AnnouncerBuilder announcer = mission.addAnnouncer("primary");
 * announcer.addSession("ISS", 25544, 100)
 *     .setCenterFreq(437.8f)
 *     .setModulation("FM");
 * 
 * // Create and register handler
 * HttpServer server = HttpServer.create(new InetSocketAddress(8000), 0);
 * HttpHandlerAnnouncer handler = new HttpHandlerAnnouncer(registry);
 * server.createContext("/announcer", handler);
 * server.start();
 * 
 * // Now clients can make requests:
 * // GET http://localhost:8000/announcer/primary/sessions/
 * // GET http://localhost:8000/announcer/primary/connect/25544/
 * }</pre>
 * <p>
 * <strong>URL Matching:</strong> The handler uses
 * {@link WebRequestUtility#urlEqual(String, String)} for comparing request
 * paths with announcer addresses. This utility method handles URL normalization
 * and comparison, ensuring consistent matching regardless of trailing slashes
 * or other formatting variations.
 * <p>
 * <strong>Design Rationale:</strong> This handler separates session
 * configuration (relatively static) from packet data (frequently updated) into
 * distinct endpoints. This allows clients to:
 * <ul>
 * <li>Cache session lists (changes infrequently)</li>
 * <li>Poll packet endpoints frequently without retrieving redundant session
 * data</li>
 * <li>Discover available sessions before requesting their packets</li>
 * </ul>
 *
 * @see RegistryBuilder
 * @see MissionBuilder
 * @see AnnouncerBuilder
 * @see SessionBuilder
 * @see SessionData
 * @see PacketData
 * @see HttpHandler
 * @see WebRequestUtility
 * 
 * @version 1.1 19th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class HttpHandlerAnnouncer implements HttpHandler {

    /**
     * Registry builder containing all configured missions, announcers, and
     * sessions.
     * <p>
     * This builder provides the data source for all HTTP responses. The handler
     * traverses the builder's hierarchy (missions → announcers → sessions) to
     * locate and extract the requested data.
     * <p>
     * <strong>Data Access Pattern:</strong> The handler performs linear searches
     * through:
     * <ol>
     * <li>All missions in the registry</li>
     * <li>All announcers in each mission</li>
     * <li>All sessions in each announcer (for packet requests)</li>
     * </ol>
     * <p>
     * This field is immutable after construction and may be accessed concurrently
     * by multiple request handler threads.
     */
    private RegistryBuilder builder;

    /**
     * Creates a new HTTP handler for announcer-related REST API endpoints.
     * <p>
     * The handler is initialized with a reference to the registry builder, which
     * provides access to all configured missions, announcers, sessions, and packet
     * data. This reference is retained for the lifetime of the handler and used to
     * service all incoming requests.
     * <p>
     * <strong>Handler Registration:</strong> After construction, this handler
     * should be registered with an HTTP server at an appropriate context path:
     * 
     * <pre>{@code
     * RegistryBuilder registry = new RegistryBuilder("https://server.com/api");
     * 
     * // Configure registry with missions and announcers
     * // ...
     * 
     * // Create handler
     * HttpHandlerAnnouncer handler = new HttpHandlerAnnouncer(registry);
     * 
     * // Register with HTTP server
     * HttpServer server = HttpServer.create(new InetSocketAddress(8000), 0);
     * server.createContext("/announcer", handler);
     * server.start();
     * 
     * // Handler now serves:
     * // http://localhost:8000/announcer/&#42/sessions/
     * // http://localhost:8000/announcer/&#42/connect/&#42/
     * }</pre>
     * <p>
     * <strong>Context Path Considerations:</strong> The handler expects to be
     * registered at the {@code "/announcer"} context path to match the URL
     * structure used by announcer addresses. If registered at a different path,
     * announcer addresses in the builder should be adjusted accordingly.
     * <p>
     * <strong>Builder Lifecycle:</strong> The provided builder should be fully
     * configured before the HTTP server starts accepting requests. While the
     * builder can be modified after handler creation (e.g., adding new missions),
     * ensure proper synchronization if modifications occur concurrently with
     * request handling.
     *
     * @param builder the registry builder providing access to missions, announcers,
     *                sessions, and packet data; must not be {@code null}
     * @throws NullPointerException if {@code builder} is {@code null}
     */
    public HttpHandlerAnnouncer(RegistryBuilder builder) { this.builder = builder; }

    /**
     * Handles incoming HTTP requests by routing them to the appropriate handler
     * based on the request URI path.
     * <p>
     * This is the main entry point for all HTTP requests received by this handler.
     * It examines the request path to determine the type of request and delegates
     * to either {@link #handleSessionRequest(HttpExchange, String)} or
     * {@link #handlePacketRequest(HttpExchange, String, int)}.
     * <p>
     * <strong>Routing Logic:</strong>
     * <ul>
     * <li><strong>Packet requests</strong> (path contains {@code "/connect/"}):
     * <ul>
     * <li>Path is split on {@code "/connect/"} to extract announcer address and
     * session ID</li>
     * <li>Session ID is parsed from the second path segment</li>
     * <li>Request is routed to
     * {@link #handlePacketRequest(HttpExchange, String, int)}</li>
     * </ul>
     * </li>
     * <li><strong>Session list requests</strong> (all other paths):
     * <ul>
     * <li>Full path is passed to
     * {@link #handleSessionRequest(HttpExchange, String)}</li>
     * </ul>
     * </li>
     * </ul>
     * <p>
     * <strong>Path Parsing Examples:</strong>
     * 
     * <pre>{@code
     * // Session list request
     * Request: GET /announcer/primary/sessions/
     * Path: "/announcer/primary/sessions/"
     * → Does not contain "/connect/"
     * → Routes to handleSessionRequest(exchange, "/announcer/primary/sessions/")
     * 
     * // Packet request
     * Request: GET /announcer/primary/connect/25544/
     * Path: "/announcer/primary/connect/25544/"
     * → Contains "/connect/"
     * → Split: parts[0]="/announcer/primary", parts[1]="25544/"
     * → Clean: parts[1]="25544" (slashes removed)
     * → Parse: id=25544
     * → Routes to handlePacketRequest(exchange, "/announcer/primary", 25544)
     * 
     * // Malformed packet request
     * Request: GET /announcer/connect/
     * Path: "/announcer/connect/"
     * → Contains "/connect/"
     * → Split: parts=["/announcer", ""]
     * → parts.length=2, but parts[1] is empty
     * → Returns error: "Malformed packet request"
     * }</pre>
     * <p>
     * <strong>Error Handling:</strong>
     * <ul>
     * <li><strong>Malformed packet request:</strong> If the path contains
     * {@code "/connect/"} but doesn't split into exactly 2 non-empty parts, returns
     * a negative response</li>
     * <li><strong>Invalid session ID:</strong> If {@code Integer.parseInt()} fails
     * on the session ID segment, a {@link NumberFormatException} is thrown</li>
     * <li><strong>IOException:</strong> Any I/O errors during request/response
     * handling are propagated to the HTTP server</li>
     * </ul>
     * <p>
     * <strong>Thread Safety:</strong> This method may be called concurrently by the
     * HTTP server for different requests. Each invocation operates on a separate
     * {@link HttpExchange} instance and creates new local variables, making it
     * thread-safe as long as the underlying {@link RegistryBuilder} supports
     * concurrent read access.
     * <p>
     * <strong>HTTP Method Support:</strong> This implementation does not explicitly
     * check the HTTP method (GET, POST, etc.). All HTTP methods are treated
     * identically and routed based solely on the path. For RESTful compliance,
     * clients should use GET requests for retrieving session and packet data.
     *
     * @param exchange the HTTP exchange containing the request and response; must
     *                 not be {@code null}
     * @throws IOException           if an I/O error occurs while reading the
     *                               request or writing the response
     * @throws NumberFormatException if the session ID in a packet request cannot be
     *                               parsed as an integer
     * @see #handleSessionRequest(HttpExchange, String)
     * @see #handlePacketRequest(HttpExchange, String, int)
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
     * Handles session list requests for a specific announcer.
     * <p>
     * This method searches for an announcer whose address matches the request path,
     * extracts its configured sessions, serializes them to JSON, and returns them
     * as an HTTP 200 response. If no matching announcer is found, an HTTP error
     * response is returned.
     * <p>
     * <strong>Search Algorithm:</strong> The method performs a linear search
     * through the registry hierarchy:
     * <ol>
     * <li>Iterate through all missions in the registry</li>
     * <li>For each mission, iterate through all announcers</li>
     * <li>Compare each announcer's address (with {@code "sessions/"} appended) to
     * the request path</li>
     * <li>On first match, extract sessions and return response</li>
     * <li>If no match found after searching all announcers, return error</li>
     * </ol>
     * <p>
     * <strong>URL Matching:</strong> The request path is compared to announcer
     * addresses using {@link WebRequestUtility#urlEqual(String, String)}, which
     * handles URL normalization. The announcer's address has {@code "sessions/"}
     * appended before comparison to match the expected endpoint pattern.
     * <p>
     * <strong>Example Request/Response Flow:</strong>
     * 
     * <pre>{@code
     * // Registry contains:
     * // - Mission "ISS Tracking"
     * //   - Announcer "/announcer/primary/"
     * //     - Session "ISS" (ID: 25544)
     * //     - Session "NOAA-19" (ID: 33591)
     * 
     * // Client request:
     * GET /announcer/primary/sessions/
     * 
     * // Handler processing:
     * 1. Search for announcer with address "/announcer/primary/"
     * 2. Found! Extract sessions: [ISS SessionData, NOAA-19 SessionData]
     * 3. Serialize to JSON with Gson
     * 4. Send HTTP 200 with JSON body:
     * 
     * [
     *   {
     *     "name": "ISS",
     *     "id": 25544,
     *     "priority": 100,
     *     ...
     *   },
     *   {
     *     "name": "NOAA-19",
     *     "id": 33591,
     *     "priority": 50,
     *     ...
     *   }
     * ]
     * }</pre>
     * <p>
     * <strong>JSON Serialization:</strong> The method creates a new Gson instance
     * with a custom field naming strategy for each request. This strategy
     * (implemented in {@link WebRequestUtility.ResolveName}) handles conversion
     * between Java field names and JSON property names.
     * <p>
     * <strong>Empty Session List:</strong> If an announcer is found but has no
     * configured sessions, the response is an empty JSON array {@code []} with HTTP
     * 200.
     * <p>
     * <strong>Error Cases:</strong>
     * 
     * <pre>{@code
     * // Request for non-existent announcer
     * GET /announcer/unknown/sessions/
     * 
     * Response: HTTP 404 (or 400)
     * Body: "There was no matching announcer with an address of \"/announcer/unknown/sessions/\""
     * 
     * // Request with incorrect path format (missing trailing slash)
     * GET /announcer/primary/sessions
     * 
     * Response: HTTP 404 (or 400)
     * Body: "There was no matching announcer with an address of \"/announcer/primary/sessions\""
     * // (depends on WebRequestUtility.urlEqual() behavior)
     * }</pre>
     * <p>
     * <strong>Performance Note:</strong> This method performs a linear O(n*m)
     * search where n is the number of missions and m is the average number of
     * announcers per mission. For large registries with frequent requests, consider
     * adding an index structure.
     *
     * @param exchange the HTTP exchange for sending the response; must not be
     *                 {@code null}
     * @param request  the request path used to locate the announcer (e.g.,
     *                 {@code "/announcer/primary/sessions/"}); must not be
     *                 {@code null}
     * @throws IOException if an I/O error occurs while writing the response
     * @see AnnouncerBuilder#extractSessions()
     * @see WebRequestUtility#urlEqual(String, String)
     */
    private void handleSessionRequest(HttpExchange exchange, String request) throws IOException {
        for (MissionBuilder mission : builder.getMissions()) {
            for (AnnouncerBuilder announcer : mission.getAnnouncer()) {
                if (!WebRequestUtility.urlEqual(request, announcer.getAddress() + "sessions/"))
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
     * Handles packet data requests for a specific announcer and session.
     * <p>
     * This method searches for an announcer and session matching the provided
     * address and ID, extracts the session's packet data, serializes it to JSON,
     * and returns it as an HTTP 200 response. If no matching announcer/session is
     * found, an HTTP error response is returned.
     * <p>
     * <strong>Search Algorithm:</strong> The method performs a linear search
     * through the registry hierarchy:
     * <ol>
     * <li>Iterate through all missions in the registry</li>
     * <li>For each mission, iterate through all announcers</li>
     * <li>Compare each announcer's address to the provided address parameter</li>
     * <li>If announcer matches, iterate through all sessions in that announcer</li>
     * <li>Compare each session's ID to the provided ID parameter</li>
     * <li>On first match, extract packets and return response</li>
     * <li>If no match found after searching all sessions, return error</li>
     * </ol>
     * <p>
     * <strong>URL Matching:</strong> The announcer address is compared using
     * {@link WebRequestUtility#urlEqual(String, String)}, which handles URL
     * normalization and ensures consistent matching.
     * <p>
     * <strong>Example Request/Response Flow:</strong>
     * 
     * <pre>{@code
     * // Registry contains:
     * // - Mission "ISS Tracking"
     * //   - Announcer "/announcer/primary/"
     * //     - Session "ISS" (ID: 25544)
     * //       - Packet "packet-001" (timestamp: 2026-01-19T10:30:00Z)
     * //       - Packet "packet-002" (timestamp: 2026-01-19T10:31:00Z)
     * 
     * // Client request:
     * GET /announcer/primary/connect/25544/
     * 
     * // Handler processing:
     * 1. Request split: address="/announcer/primary/", id=25544
     * 2. Search for announcer with address "/announcer/primary/"
     * 3. Found! Search for session with ID 25544
     * 4. Found! Extract packets: [packet-001, packet-002]
     * 5. Serialize to JSON with Gson
     * 6. Send HTTP 200 with JSON body:
     * 
     * [
     *   {
     *     "id": "packet-001",
     *     "timestamp": "2026-01-19T10:30:00Z",
     *     "data": "...",
     *     ...
     *   },
     *   {
     *     "id": "packet-002",
     *     "timestamp": "2026-01-19T10:31:00Z",
     *     "data": "...",
     *     ...
     *   }
     * ]
     * }</pre>
     * <p>
     * <strong>JSON Serialization:</strong> The method creates a new Gson instance
     * with a custom field naming strategy for each request. This strategy
     * (implemented in {@link WebRequestUtility.ResolveName}) handles conversion
     * between Java field names and JSON property names.
     * <p>
     * <strong>Empty Packet List:</strong> If a session is found but has no packets
     * (no data received yet), the response is an empty JSON array {@code []} with
     * HTTP 200.
     * <p>
     * <strong>Error Cases:</strong>
     * 
     * <pre>{@code
     * // Request for non-existent announcer
     * GET /announcer/unknown/connect/25544/
     * 
     * Response: HTTP 404 (or 400)
     * Body: "There was no matching session with an id of \"25544\""
     * // Note: Error message mentions session, but announcer wasn't found first
     * 
     * // Request for non-existent session
     * GET /announcer/primary/connect/99999/
     * 
     * Response: HTTP 404 (or 400)
     * Body: "There was no matching session with an id of \"99999\""
     * 
     * // Request for valid announcer and session, but no packets yet
     * GET /announcer/primary/connect/25544/
     * 
     * Response: HTTP 200
     * Body: []
     * }</pre>
     * <p>
     * <strong>Performance Note:</strong> This method performs a linear O(n*m*p)
     * search where n is the number of missions, m is the average number of
     * announcers per mission, and p is the average number of sessions per
     * announcer. For large registries with frequent requests, consider adding index
     * structures for O(1) lookup.
     * <p>
     * <strong>Error Message Limitation:</strong> The error response only mentions
     * the session ID, not the announcer address. If the announcer is not found, the
     * error message may be misleading. Consider enhancing error messages to
     * indicate whether the announcer or session was not found.
     *
     * @param exchange the HTTP exchange for sending the response; must not be
     *                 {@code null}
     * @param address  the announcer address extracted from the request path (e.g.,
     *                 {@code "/announcer/primary/"}); must not be {@code null}
     * @param id       the session identifier extracted from the request path (e.g.,
     *                 25544)
     * @throws IOException if an I/O error occurs while writing the response
     * @see SessionBuilder#extractPackets()
     * @see WebRequestUtility#urlEqual(String, String)
     */
    private void handlePacketRequest(HttpExchange exchange, String address, int id)
        throws IOException {
        for (MissionBuilder mission : builder.getMissions()) {
            for (AnnouncerBuilder announcer : mission.getAnnouncer()) {
                if (!WebRequestUtility.urlEqual(announcer.getAddress(), address))
                    continue;
                for (SessionBuilder session : announcer.getSessions()) {
                    if (session.getId() != id)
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
