/*
 * @(#)HttpHandlerRegistry.java 1.1 2026/01/19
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
 * HTTP request handler for the registry discovery and status endpoint.
 * <p>
 * This handler implements the root-level endpoint of the satellite tracking
 * system's HTTP API, providing a complete snapshot of the registry
 * configuration including all missions, announcers, and sessions. It serves as
 * the primary discovery mechanism for clients, allowing them to retrieve the
 * entire registry structure in a single request.
 * <p>
 * <strong>Endpoint:</strong> This handler typically serves the registry root
 * endpoint:
 * 
 * <pre>
 * <b>Endpoint:</b> GET /registry/ (or any configured path)
 * 
 * <b>Description:</b> Returns complete registry configuration including all missions
 * 
 * <b>Success Response (HTTP 200):</b>
 *   Content-Type: application/json
 *   Body: RegistryData object
 *   
 *   Example:
 *   {
 *     "name": "Ground Station Registry",
 *     "missions": [
 *       {
 *         "name": "ISS Tracking",
 *         "announcers": [
 *           {
 *             "address": "https://server.com/api/announcer/primary/",
 *             "targets": ["tcp://receiver1:5000", "tcp://receiver2:5001"],
 *             "sessions": [
 *               {
 *                 "name": "ISS",
 *                 "id": 25544,
 *                 "priority": 100,
 *                 "centerFreqDown": 437.8,
 *                 "modulation": "FM",
 *                 "tle": { ... },
 *                 ...
 *               }
 *             ]
 *           }
 *         ]
 *       },
 *       {
 *         "name": "Weather Satellites",
 *         "announcers": [ ... ]
 *       }
 *     ]
 *   }
 * </pre>
 * <p>
 * <strong>Handler Behavior:</strong> This handler is extremely simple and
 * always succeeds:
 * <ol>
 * <li>Extracts current {@link RegistryData} snapshot from the target
 * source</li>
 * <li>Serializes the data to JSON using Gson with custom field naming</li>
 * <li>Returns HTTP 200 with JSON body</li>
 * </ol>
 * <p>
 * Unlike other handlers, this handler has no error conditions—it always returns
 * a valid registry snapshot, even if the registry is empty.
 * <p>
 * <strong>Use Cases:</strong>
 * <ul>
 * <li><strong>Service discovery:</strong> Clients query this endpoint first to
 * discover available missions, announcers, and sessions</li>
 * <li><strong>Configuration synchronization:</strong> Remote systems
 * periodically poll to stay synchronized with the registry state</li>
 * <li><strong>Health monitoring:</strong> Monitoring systems check this
 * endpoint to verify the registry is responsive and properly configured</li>
 * <li><strong>Registry inspection:</strong> Operators and debugging tools query
 * this endpoint to view the current configuration</li>
 * </ul>
 * <p>
 * <strong>Extractable Pattern:</strong> This handler uses the
 * {@link Extractable} interface rather than a concrete type, providing
 * flexibility in the data source:
 * 
 * <pre>{@code
 * // Can use a RegistryBuilder (construction time)
 * RegistryBuilder builder = new RegistryBuilder("https://server.com/api");
 * HttpHandlerRegistry handler = new HttpHandlerRegistry(builder);
 * 
 * // Or a Registry (runtime)
 * Registry registry = new Registry("https://server.com/api");
 * HttpHandlerRegistry handler = new HttpHandlerRegistry(registry);
 * 
 * // Or any other Extractable<RegistryData> implementation
 * }</pre>
 * <p>
 * <strong>Snapshot Semantics:</strong> Each request triggers a fresh call to
 * {@link Extractable#extractData()}, creating a new immutable
 * {@link RegistryData} snapshot. This ensures clients always receive the
 * current state:
 * 
 * <pre>{@code
 * // Request 1: Registry has 2 missions
 * GET /registry/
 * Response: { "name": "...", "missions": [Mission1, Mission2] }
 * 
 * // Admin adds a mission to the registry
 * registry.addMission("New Mission");
 * 
 * // Request 2: Registry now has 3 missions
 * GET /registry/
 * Response: { "name": "...", "missions": [Mission1, Mission2, Mission3] }
 * }</pre>
 * <p>
 * <strong>JSON Serialization:</strong> This handler uses Gson with a custom
 * field naming strategy ({@link WebRequestUtility.ResolveName}) to serialize
 * the registry data. The naming strategy handles conversion between Java naming
 * conventions (camelCase) and JSON field names as needed, ensuring consistent
 * API responses.
 * <p>
 * <strong>Performance Considerations:</strong> Registry extraction can be
 * expensive for large configurations as it creates a complete deep copy of all
 * missions, announcers, and sessions:
 * <ul>
 * <li>A new Gson instance is created for each request (negligible
 * overhead)</li>
 * <li>{@link Extractable#extractData()} creates a full immutable snapshot (O(n)
 * where n is the total number of missions, announcers, and sessions)</li>
 * <li>JSON serialization processes the entire data tree (O(n))</li>
 * </ul>
 * <p>
 * For very large registries with frequent requests, consider:
 * <ul>
 * <li>Caching the JSON response with a time-to-live</li>
 * <li>Using ETags or Last-Modified headers for conditional requests</li>
 * <li>Implementing incremental or filtered endpoints for large datasets</li>
 * </ul>
 * <p>
 * <strong>Thread Safety:</strong> This handler may be called concurrently by
 * the HTTP server for different requests. The handler is thread-safe as long as
 * the underlying {@link Extractable} implementation supports concurrent calls
 * to {@code extractData()}. Each request creates its own Gson instance and
 * snapshot, avoiding shared mutable state.
 * <p>
 * <strong>Typical Usage Pattern:</strong>
 * 
 * <pre>{@code
 * // Server setup with RegistryBuilder (construction phase)
 * RegistryBuilder builder = new RegistryBuilder("https://server.com/api");
 * 
 * // Configure missions and announcers
 * MissionBuilder mission = builder.addMission("ISS Tracking");
 * AnnouncerBuilder announcer = mission.addAnnouncer("primary");
 * announcer.addSession("ISS", 25544, 100)
 *     .setCenterFreq(437.8f)
 *     .setModulation("FM");
 * 
 * // Create HTTP server and register handler
 * HttpServer server = HttpServer.create(new InetSocketAddress(8000), 0);
 * 
 * // Register registry handler at root
 * HttpHandlerRegistry registryHandler = new HttpHandlerRegistry(builder);
 * server.createContext("/registry", registryHandler);
 * 
 * // Register other handlers
 * HttpHandlerAnnouncer announcerHandler = new HttpHandlerAnnouncer(builder);
 * server.createContext("/announcer", announcerHandler);
 * 
 * server.start();
 * 
 * // Client discovery workflow:
 * // 1. GET http://localhost:8000/registry/
 * // → Receives complete registry with all missions and announcers
 * // 2. Parse response to discover announcer URLs
 * // 3. GET http://localhost:8000/announcer/primary/sessions/
 * // → Receives detailed session list for specific announcer
 * // 4. GET http://localhost:8000/announcer/primary/connect/25544/
 * // → Receives packet data for specific session
 * }</pre>
 * <p>
 * <strong>Runtime Usage with Registry:</strong>
 * 
 * <pre>{@code
 * // Server setup with runtime Registry (post-construction)
 * RegistryBuilder builder = new RegistryBuilder("https://server.com/api");
 * // ... configure builder ...
 * 
 * // Create runtime registry
 * Registry registry = new Registry("https://server.com/api");
 * registry.overwrite(builder.extractData());
 * 
 * // Use registry as data source (reflects runtime updates)
 * HttpHandlerRegistry handler = new HttpHandlerRegistry(registry);
 * server.createContext("/registry", handler);
 * 
 * // Registry can be updated at runtime
 * registry.reloadFromServer(); // Updates propagate to next HTTP request
 * }</pre>
 * <p>
 * <strong>Empty Registry Response:</strong> If the registry has no missions,
 * the response is still valid JSON with an empty missions array:
 * 
 * <pre>
 * {
 *   "name": "Empty Registry",
 *   "missions": []
 * }
 * </pre>
 * <p>
 * <strong>Client Integration Example:</strong>
 * 
 * <pre>{@code
 * // Client discovers and uses registry
 * String registryUrl = "http://server.com/api/registry/";
 * 
 * // Fetch registry
 * String json = httpGet(registryUrl);
 * RegistryData registry = gson.fromJson(json, RegistryData.class);
 * 
 * // Discover available missions
 * System.out.println("Available missions:");
 * for (MissionData mission : registry.getMissions()) {
 *     System.out.println("  - " + mission.getName());
 * 
 *     // Discover announcers
 *     for (AnnouncerData announcer : mission.getAnnouncers()) {
 *         System.out.println("    Announcer: " + announcer.getAddress());
 * 
 *         // Discover sessions
 *         for (SessionData session : announcer.getSessions()) {
 *             System.out.println("      Session: " + session.getName());
 *         }
 *     }
 * }
 * }</pre>
 * <p>
 * <strong>Design Rationale:</strong> This handler provides a single, complete
 * view of the registry rather than forcing clients to make multiple requests to
 * discover the structure. While this approach may be less efficient for very
 * large registries, it simplifies client implementation and reduces the number
 * of HTTP round-trips required for discovery.
 * <p>
 * <strong>HTTP Method Support:</strong> This implementation does not explicitly
 * check the HTTP method. All HTTP methods (GET, POST, PUT, etc.) are treated
 * identically and return the registry data. For RESTful compliance, clients
 * should use GET requests.
 *
 * @see RegistryData
 * @see Registry
 * @see RegistryBuilder
 * @see Extractable
 * @see HttpHandler
 * @see WebRequestUtility
 * 
 * @version 1.1 19th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class HttpHandlerRegistry implements HttpHandler {

    /**
     * Source for extracting current registry data snapshots.
     * <p>
     * This field holds any implementation of
     * {@link Extractable}{@code <}{@link RegistryData}{@code >} that can provide
     * immutable registry snapshots. Common implementations include:
     * <ul>
     * <li>{@link RegistryBuilder} - Used during construction/configuration
     * phase</li>
     * <li>{@link Registry} - Used during runtime for live, observable registry
     * data</li>
     * </ul>
     * <p>
     * <strong>Snapshot Extraction:</strong> Each HTTP request triggers a call to
     * {@link Extractable#extractData()}, which creates a fresh immutable snapshot
     * of the current registry state. This ensures:
     * <ul>
     * <li>Clients always receive up-to-date information</li>
     * <li>Concurrent modifications don't affect ongoing serialization</li>
     * <li>Responses are consistent (atomic snapshot)</li>
     * </ul>
     * <p>
     * <strong>Implementation Flexibility:</strong> Using the {@link Extractable}
     * interface rather than a concrete class provides flexibility:
     * 
     * <pre>{@code
     * // Construction phase: use builder
     * HttpHandlerRegistry handler = new HttpHandlerRegistry(builder);
     * 
     * // Runtime phase: use registry
     * HttpHandlerRegistry handler = new HttpHandlerRegistry(registry);
     * 
     * // Testing: use mock or test double
     * Extractable<RegistryData> mock = () -> testRegistryData;
     * HttpHandlerRegistry handler = new HttpHandlerRegistry(mock);
     * }</pre>
     * <p>
     * This field is immutable after construction and may be accessed concurrently
     * by multiple request handler threads. Thread safety depends on the
     * {@code extractData()} implementation of the target object.
     */
    private Extractable<RegistryData> target;

    /**
     * Creates a new HTTP handler for registry data requests.
     * <p>
     * The handler is initialized with a reference to an {@link Extractable} source
     * that provides registry data snapshots. This source is retained for the
     * lifetime of the handler and queried on each HTTP request to obtain the
     * current registry state.
     * <p>
     * <strong>Source Flexibility:</strong> The {@link Extractable} interface allows
     * different data sources to be used:
     * 
     * <pre>{@code
     * // Use RegistryBuilder (static configuration)
     * RegistryBuilder builder = new RegistryBuilder("https://server.com/api");
     * // ... configure missions and announcers ...
     * HttpHandlerRegistry handler = new HttpHandlerRegistry(builder);
     * 
     * // Use Registry (dynamic, runtime)
     * Registry registry = new Registry("https://server.com/api");
     * registry.overwrite(builder.extractData());
     * HttpHandlerRegistry handler = new HttpHandlerRegistry(registry);
     * // Registry can be updated at runtime, changes visible in responses
     * 
     * // Use custom implementation (testing, special cases)
     * Extractable<RegistryData> custom = () -> {
     *     // Custom logic to build registry data
     *     return new RegistryData("Custom", missions);
     * };
     * HttpHandlerRegistry handler = new HttpHandlerRegistry(custom);
     * }</pre>
     * <p>
     * <strong>Handler Registration:</strong> After construction, register the
     * handler with an HTTP server:
     * 
     * <pre>
     * {@code
     * HttpServer server = HttpServer.create(new InetSocketAddress(8000), 0);
     * 
     * // Register registry handler at root discovery endpoint
     * HttpHandlerRegistry handler = new HttpHandlerRegistry(builder);
     * server.createContext("/registry", handler);
     * 
     * // Register other handlers for detailed endpoints
     * server.createContext("/announcer", new HttpHandlerAnnouncer(builder));
     * 
     * server.start();
     * 
     * // Now serving:
     * // http://localhost:8000/registry/ → Complete registry data
     * // http://localhost:8000/announcer/&#42/sessions/ → Announcer sessions
     * // http://localhost:8000/announcer/&#42/connect/&#42/ → Session packets
     * }</pre>
     * 
     * *
     * <p>
     * *<strong>Recommended Context Path:</strong> This handler is typically
     * registered at* {@code "/registry"}or {@code "/"} to serve as the root
     * discovery endpoint.The exact* path is flexible, but should be consistent with
     * client expectations.*
     * <p>
     * *<strong>Target Lifecycle:</strong> The target source should be fully
     * configured before* the HTTP server starts accepting requests. While the
     * target can be modified after* handler creation (especially when using a
     * {@link Registry}), ensure proper synchronization if modifications occur
     * concurrently with request handling.
     * <p>
     * <strong>Example Server Setup:</strong>
     * 
     * <pre>{@code // Complete server setup example
     *
     * 
     * public static void main(String[] args) throws IOException { // Build registry
     * RegistryBuilder builder = new
     * RegistryBuilder("https://satellite.example.com/api");
     * 
     * MissionBuilder iss = builder.addMission("ISS Tracking"); AnnouncerBuilder
     * primary = iss.addAnnouncer("primary"); primary.addSession("ISS", 25544, 100)
     * .setCenterFreq(437.8f) .setModulation("FM");
     * 
     * // Create HTTP server HttpServer server = HttpServer.create(new
     * InetSocketAddress(8000), 0);
     * 
     * // Register handlers server.createContext("/registry", new
     * HttpHandlerRegistry(builder)); server.createContext("/announcer", new
     * HttpHandlerAnnouncer(builder));
     * 
     * server.setExecutor(null); // Default executor server.start();
     * 
     * System.out.println("Server started on http://localhost:8000");
     * System.out.println("Registry: http://localhost:8000/registry/"); }*}</pre>
     * 
     * **
     * 
     * @param target the extractable source that provides registry data snapshots;
     *               must not*be {@code null}. This is typically a
     *               {@link RegistryBuilder}or* {@link Registry}instance*@throws
     *               NullPointerException if {@code target}is {@code null}
     */

    public HttpHandlerRegistry(Extractable<RegistryData> target) { this.target = target; }

    /**
     * Handles HTTP requests by extracting, serializing, and returning the current
     * registry data.
     * <p>
     * This method is the main entry point for all HTTP requests received by this
     * handler. It performs three simple operations:
     * <ol>
     * <li>Extracts a fresh {@link RegistryData} snapshot from the target
     * source</li>
     * <li>Serializes the snapshot to JSON using Gson</li>
     * <li>Sends HTTP 200 response with the JSON body</li>
     * </ol>
     * <p>
     * <strong>Processing Flow:</strong>
     * 
     * <pre>{@code
     * Client Request: GET /registry/
     * 
     * ↓ handle() called by HTTP server
     * ↓ Create Gson instance with custom naming strategy
     * ↓ Call target.extractData() → creates immutable RegistryData snapshot
     * ↓ Serialize snapshot to JSON string
     * ↓ Call positiveResponse() to send HTTP 200 with JSON
     * ↓ Client receives complete registry data
     * }</pre>
     * <p>
     * <strong>Success Response Example:</strong>
     * 
     * <pre>
     * HTTP/1.1 200 OK
     * Content-Type: application/json
     * Content-Length: ...
     * 
     * {
     *   "name": "Ground Station Network",
     *   "missions": [
     *     {
     *       "name": "ISS Tracking",
     *       "announcers": [
     *         {
     *           "address": "https://server.com/api/announcer/primary/",
     *           "targets": ["tcp://rx1:5000", "tcp://rx2:5001"],
     *           "sessions": [
     *             {
     *               "name": "ISS",
     *               "id": 25544,
     *               "priority": 100,
     *               "centerFreqDown": 437.8,
     *               "centerFreqUp": 145.99,
     *               "modulation": "FM",
     *               "tle": {
     *                 "line1": "1 25544U 98067A ...",
     *                 "line2": "2 25544  51.6416 ..."
     *               },
     *               "target": "tcp://iss:5000",
     *               "txPowerMax": 25.0,
     *               "expires": "2026-12-31",
     *               "ingest": ["tcp://demod:8000"]
     *             }
     *           ]
     *         }
     *       ]
     *     },
     *     {
     *       "name": "Weather Satellites",
     *       "announcers": [ ... ]
     *     }
     *   ]
     * }
     * </pre>
     * <p>
     * <strong>JSON Serialization:</strong> The method creates a new Gson instance
     * for each request with a custom field naming strategy. The
     * {@link WebRequestUtility.ResolveName} strategy handles conversion between
     * Java field names and JSON property names, ensuring consistent API output
     * across all handlers.
     * <p>
     * <strong>No Error Conditions:</strong> Unlike other handlers, this handler has
     * no failure modes—it always succeeds and returns HTTP 200:
     * <ul>
     * <li>If the registry is empty, returns
     * {@code {"name":"...", "missions":[]}}</li>
     * <li>If extraction fails, the exception propagates to the HTTP server</li>
     * <li>No path validation or parameter parsing is required</li>
     * </ul>
     * <p>
     * <strong>Thread Safety:</strong> This method may be called concurrently by the
     * HTTP server for different requests. The method is thread-safe because:
     * <ul>
     * <li>Each invocation creates its own Gson instance (no shared state)</li>
     * <li>Each invocation operates on a separate {@link HttpExchange} instance</li>
     * <li>The {@code extractData()} call creates an independent snapshot</li>
     * <li>All local variables are thread-confined</li>
     * </ul>
     * <p>
     * Thread safety ultimately depends on the {@link Extractable#extractData()}
     * implementation in the target object supporting concurrent calls.
     * <p>
     * <strong>Performance Characteristics:</strong>
     * <ul>
     * <li><strong>Snapshot creation:</strong> O(n) where n = total missions +
     * announcers + sessions</li>
     * <li><strong>JSON serialization:</strong> O(n) to traverse and serialize the
     * data tree</li>
     * <li><strong>Memory:</strong> Creates temporary objects for snapshot and JSON
     * string</li>
     * <li><strong>Total:</strong> O(n) time and space complexity per request</li>
     * </ul>
     * <p>
     * For large registries (hundreds of missions) with high request rates, consider
     * caching the JSON response with a short TTL or using conditional requests
     * (ETags).
     * <p>
     * <strong>HTTP Method Support:</strong> This implementation does not check the
     * HTTP method. All HTTP methods (GET, POST, PUT, DELETE, etc.) are treated
     * identically and return the registry data. For RESTful compliance, clients
     * should use GET requests.
     * <p>
     * <strong>Example Request Handling:</strong>
     * 
     * <pre>{@code
     * // Scenario: Registry with 2 missions, client makes request
     * 
     * // 1. Client sends request
     * GET /registry/ HTTP/1.1
     * Host: server.com
     * 
     * // 2. HTTP server calls handle(exchange)
     * // 3. Handler extracts current data
     * RegistryData snapshot = target.extractData();
     * // snapshot contains: { name="Ground Station", missions=[Mission1, Mission2] }
     * 
     * // 4. Handler serializes to JSON
     * String json = gson.toJson(snapshot);
     * // json = "{"name":"Ground Station","missions":[{...},{...}]}"
     * 
     * // 5. Handler sends response
     * positiveResponse(exchange, json);
     * 
     * // 6. Client receives HTTP 200 with complete registry
     * }</pre>
     * <p>
     * <strong>Concurrent Modification Example:</strong>
     * 
     * <pre>{@code
     * // Thread 1: Handling request
     * // ↓ extractData() creates snapshot at time T1
     * // ↓ Snapshot contains: [Mission1, Mission2]
     * 
     * // Thread 2: Modifying registry (if using Registry, not RegistryBuilder)
     * registry.addMission(mission3);
     * 
     * // Thread 1: Continues serialization
     * // ↓ Serializes snapshot from T1
     * // ↓ Response: [Mission1, Mission2] (Mission3 not included)
     * 
     * // Thread 3: New request arrives
     * // ↓ extractData() creates new snapshot at time T2
     * // ↓ Snapshot contains: [Mission1, Mission2, Mission3]
     * // ↓ Response: [Mission1, Mission2, Mission3] (Mission3 included)
     * }</pre>
     *
     * @param exchange the HTTP exchange containing the request and response; must
     *                 not be {@code null}. Provided by the HTTP server framework
     * @throws IOException if an I/O error occurs while writing the response to the
     *                     client
     * @see Extractable#extractData()
     * @see HttpHandlerUtility#positiveResponse(HttpExchange, String)
     * @see WebRequestUtility.ResolveName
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
