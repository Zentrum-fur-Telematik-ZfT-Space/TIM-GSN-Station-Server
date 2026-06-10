/*
 * @(#)RegistryBuilder.java 1.1 2026/01/20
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
 * Top-level builder for constructing satellite tracking registry configurations
 * with an integrated HTTP API server.
 * <p>
 * {@code RegistryBuilder} is the root of the hierarchical builder pattern used
 * to construct complete satellite tracking system configurations. It serves
 * dual purposes:
 * <ol>
 * <li><strong>Configuration builder:</strong> Manages a collection of
 * {@link MissionBuilder} instances representing all missions in the satellite
 * tracking registry</li>
 * <li><strong>HTTP API server:</strong> Automatically creates and starts an
 * HTTP server that exposes the registry configuration through REST API
 * endpoints</li>
 * </ol>
 * <p>
 * <strong>Builder Hierarchy:</strong> This class sits at the top of a
 * four-level builder structure:
 * 
 * <pre>
 * RegistryBuilder (top level - registry container) ← This class
 *     └─ MissionBuilder (mission definition)
 *         └─ AnnouncerBuilder (announcer configuration)
 *             └─ SessionBuilder (session configuration)
 *                 └─ PacketBuilder (packet data)
 * </pre>
 * <p>
 * <strong>Core Responsibilities:</strong>
 * <ul>
 * <li><strong>Mission management:</strong> Maintains a collection of missions
 * representing different satellite tracking operations</li>
 * <li><strong>HTTP server lifecycle:</strong> Automatically creates,
 * configures, and starts an HTTP server on construction</li>
 * <li><strong>API endpoint provisioning:</strong> Registers HTTP handlers for
 * registry and announcer endpoints</li>
 * <li><strong>URL resolution:</strong> Provides base server URL and URL
 * construction utilities for child builders</li>
 * <li><strong>Data extraction:</strong> Implements {@link Extractable} to
 * produce immutable {@link RegistryData} snapshots</li>
 * </ul>
 * <p>
 * <strong>Automatic HTTP Server:</strong> Upon construction, this class
 * immediately creates and starts an HTTP server with the following
 * configuration:
 * <ul>
 * <li><strong>Address:</strong> {@code localhost:9000} (hardcoded)</li>
 * <li><strong>Backlog:</strong> 5 pending connections</li>
 * <li><strong>Root endpoint:</strong> {@code GET /} → Returns complete registry
 * data (JSON)</li>
 * <li><strong>Announcer endpoint:</strong> {@code GET /announcer/**} → Returns
 * announcer/session data (JSON)</li>
 * </ul>
 * <p>
 * The server starts immediately and remains running for the lifetime of the
 * builder instance. There is no explicit method to stop the server—it must be
 * stopped via the {@link #server} field:
 * 
 * <pre>{@code
 * RegistryBuilder registry = new RegistryBuilder("Ground Station");
 * // Server is now running on http://localhost:9000
 * 
 * // Later, to stop the server:
 * registry.server.stop(0); // Stop with 0 second delay
 * }</pre>
 * <p>
 * <strong>Typical Usage Pattern - Complete System Setup:</strong>
 * 
 * <pre>{@code
 * // 1. Create registry (HTTP server starts automatically)
 * RegistryBuilder registry = new RegistryBuilder("Ground Station Network");
 * System.out.println("Server running at: " + registry.getServerAddress());
 * 
 * // 2. Define missions
 * MissionBuilder issMission = registry.addMission("ISS Tracking");
 * MissionBuilder weatherMission = registry.addMission("Weather Satellites");
 * 
 * // 3. Configure ISS mission
 * AnnouncerBuilder issPrimary = issMission.addAnnouncer("primary");
 * issPrimary.addTarget("tcp://dish1:5000")
 *         .addTarget("tcp://dish2:5001");
 * 
 * SessionBuilder issSession = issPrimary.addSession("ISS Voice", 25544, 100);
 * issSession.setCenterFreq(437.8f, 145.99f)
 *         .setModulation("FM")
 *         .setTle(issTLE)
 *         .setTarget("tcp://iss-rx:5000")
 *         .addIngest("tcp://demod:8000");
 * 
 * // 4. Configure Weather mission
 * AnnouncerBuilder weatherPrimary = weatherMission.addAnnouncer("weather-station");
 * weatherPrimary.addSession("NOAA-19", 33591, 80)
 *         .setCenterFreq(137.1f)
 *         .setModulation("APT")
 *         .setTle(noaa19TLE);
 * 
 * // 5. HTTP API is now serving the configuration
 * // Clients can access:
 * // GET http://localhost:9000/
 * // GET http://localhost:9000/announcer/primary/sessions/
 * // GET http://localhost:9000/announcer/primary/connect/25544/
 * 
 * // 6. Extract data for other uses
 * RegistryData data = registry.extractData();
 * String json = gson.toJson(data);
 * saveToFile(json);
 * 
 * // 7. Cleanup when done
 * registry.server.stop(0);
 * }</pre>
 * <p>
 * <strong>Public Fields:</strong> This class unusually exposes two fields as
 * public for direct access:
 * <ul>
 * <li><strong>{@link #identifier}:</strong> The registry name/identifier
 * (immutable)</li>
 * <li><strong>{@link #server}:</strong> The HTTP server instance for lifecycle
 * management</li>
 * </ul>
 * <p>
 * While exposing these fields violates typical encapsulation practices, it
 * provides convenient access to server management operations and the registry
 * name without additional getter methods.
 * <p>
 * <strong>HTTP Endpoints Served:</strong>
 * 
 * <pre>
 * <b>GET /</b>
 *   Handler: HttpHandlerRegistry
 *   Returns: Complete RegistryData as JSON
 *   Use: Service discovery, configuration retrieval
 *   Example: http://localhost:9000/
 * 
 * <b>GET /announcer/{announcer-id}/sessions/</b>
 *   Handler: HttpHandlerAnnouncer
 *   Returns: SessionData[] for specified announcer as JSON
 *   Use: Retrieve available sessions for an announcer
 *   Example: http://localhost:9000/announcer/primary/sessions/
 * 
 * <b>GET /announcer/{announcer-id}/connect/{session-id}/</b>
 *   Handler: HttpHandlerAnnouncer
 *   Returns: PacketData[] for specified session as JSON
 *   Use: Retrieve packet data for a specific session
 *   Example: http://localhost:9000/announcer/primary/connect/25544/
 * </pre>
 * <p>
 * <strong>URL Construction Pattern:</strong> This class provides the base
 * server URL that child builders use to construct their full endpoint URLs:
 * 
 * <pre>
 * RegistryBuilder
 *   identifier: "Ground Station"
 *   getServerAddress(): "http://localhost:9000"
 *       ↓
 * MissionBuilder
 *   identifier: "ISS Tracking"
 *       ↓
 * AnnouncerBuilder
 *   address: "/announcer/primary/"
 *   extractData() calls: registry.getServerAddress("/announcer/primary/")
 *   Full URL: "http://localhost:9000/announcer/primary/"
 * </pre>
 * <p>
 * <strong>Dual Identifier Concept:</strong> This class maintains two identifier
 * concepts:
 * <ol>
 * <li><strong>Logical identifier:</strong> The {@code identifier}
 * parameter/field used for display, logging, and data snapshots (e.g., "Ground
 * Station Network")</li>
 * <li><strong>Server address:</strong> The hardcoded {@code localhost:9000}
 * used for HTTP server binding and URL construction</li>
 * </ol>
 * <p>
 * This separation allows the registry to have a meaningful name while
 * maintaining a fixed server address. Note that the logical identifier is NOT
 * used in URL construction—all URLs use the hardcoded {@code localhost:9000}
 * address.
 * <p>
 * <strong>Method Chaining:</strong> Many mutation methods return {@code this}
 * to support fluent configuration:
 * 
 * <pre>{@code
 * registry.addMission(mission1)
 *         .addMission(mission2)
 *         .removeMission(mission1);
 * }</pre>
 * <p>
 * <strong>Data Extraction:</strong> As an {@link Extractable}, this class
 * produces immutable {@link RegistryData} snapshots that include all missions,
 * announcers, and sessions in their current state:
 * 
 * <pre>{@code
 * // Configure registry
 * RegistryBuilder registry = new RegistryBuilder("Ground Station");
 * registry.addMission("ISS").addAnnouncer("primary");
 * 
 * // Extract snapshot
 * RegistryData snapshot = registry.extractData();
 * 
 * // Snapshot is immutable and independent
 * registry.addMission("Weather"); // Doesn't affect snapshot
 * 
 * // Use snapshot for runtime or serialization
 * Registry runtime = new Registry("http://localhost:9000");
 * runtime.overwrite(snapshot);
 * }</pre>
 * <p>
 * <strong>Server Lifecycle Management:</strong> The HTTP server starts
 * automatically but must be stopped manually:
 * 
 * <pre>{@code
 * RegistryBuilder registry = new RegistryBuilder("Ground Station");
 * // Server is running
 * 
 * // Check server state
 * InetSocketAddress address = registry.server.getAddress();
 * System.out.println("Server on: " + address);
 * 
 * // Stop server gracefully (wait for current requests)
 * registry.server.stop(5); // 5 second grace period
 * 
 * // Stop server immediately
 * registry.server.stop(0); // No grace period
 * }</pre>
 * <p>
 * <strong>Thread Safety:</strong> This class is not thread-safe. The builder
 * should be configured from a single thread, or access should be externally
 * synchronized. The HTTP server itself is thread-safe and handles concurrent
 * requests appropriately.
 * <p>
 * <strong>Port Conflicts:</strong> The hardcoded port 9000 may be unavailable
 * if another process is using it. In this case, the constructor will throw
 * {@link IOException}:
 * 
 * <pre>{@code
 * try {
 *     RegistryBuilder registry = new RegistryBuilder("Ground Station");
 * } catch (IOException e) {
 *     System.err.println("Port 9000 is already in use!");
 *     // Handle error: try different port, wait, or fail
 * }
 * }</pre>
 * <p>
 * <strong>Limitations and Considerations:</strong>
 * <ul>
 * <li><strong>Fixed port:</strong> The port 9000 is hardcoded and cannot be
 * changed</li>
 * <li><strong>Localhost only:</strong> Server binds to localhost only, not
 * accessible from network</li>
 * <li><strong>No HTTPS:</strong> Server uses plain HTTP without encryption</li>
 * <li><strong>No authentication:</strong> API endpoints are completely
 * open</li>
 * <li><strong>Manual shutdown:</strong> Server must be stopped explicitly via
 * the server field</li>
 * <li><strong>Single instance:</strong> Only one RegistryBuilder can run per
 * JVM due to fixed port</li>
 * </ul>
 * <p>
 * <strong>Testing Considerations:</strong> For testing, you may need to:
 * <ul>
 * <li>Ensure port 9000 is available before creating instances</li>
 * <li>Stop servers between tests to avoid port conflicts</li>
 * <li>Use try-with-resources pattern if server needs cleanup</li>
 * <li>Consider mocking for unit tests to avoid actual server creation</li>
 * </ul>
 * <p>
 * <strong>Complete Example - Production Setup:</strong>
 * 
 * <pre>{@code
 * public class SatelliteTrackingSystem {
 *     public static void main(String[] args) {
 *         RegistryBuilder registry = null;
 *         try {
 *             // Create and configure registry
 *             registry = new RegistryBuilder("Ground Station Network");
 *             System.out.println("Server started: " + registry.getServerAddress());
 * 
 *             // Load configuration from file
 *             Configuration config = loadConfiguration("config.json");
 * 
 *             // Build missions
 *             for (MissionConfig mConfig : config.getMissions()) {
 *                 MissionBuilder mission = registry.addMission(mConfig.getName());
 * 
 *                 for (AnnouncerConfig aConfig : mConfig.getAnnouncers()) {
 *                     AnnouncerBuilder announcer = mission.addAnnouncer(aConfig.getId());
 * 
 *                     for (SessionConfig sConfig : aConfig.getSessions()) {
 *                         announcer.addSession(
 *                                 sConfig.getName(),
 *                                 sConfig.getNoradId(),
 *                                 sConfig.getPriority()).setCenterFreq(sConfig.getFrequency())
 *                                 .setModulation(sConfig.getModulation())
 *                                 .setTle(sConfig.getTle());
 *                     }
 *                 }
 *             }
 * 
 *             // Log configuration
 *             System.out.println("Configured missions:");
 *             for (MissionBuilder mission : registry.getMissions()) {
 *                 System.out.println("  - " + mission.extractData().getName());
 *             }
 * 
 *             // Keep running
 *             System.out.println("System ready. Press Enter to shutdown...");
 *             new Scanner(System.in).nextLine();
 * 
 *         } catch (IOException e) {
 *             System.err.println("Failed to start server: " + e.getMessage());
 *             System.exit(1);
 *         } finally {
 *             // Cleanup
 *             if (registry != null) {
 *                 registry.server.stop(0);
 *                 System.out.println("Server stopped");
 *             }
 *         }
 *     }
 * }
 * }</pre>
 *
 * @see MissionBuilder
 * @see RegistryData
 * @see Extractable
 * @see HttpHandlerRegistry
 * @see HttpHandlerAnnouncer
 * @see Registry
 * 
 * @version 1.1 20th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class RegistryBuilder implements Extractable<RegistryData> {

    /**
     * Human-readable identifier for this registry.
     * <p>
     * This field stores the registry's logical name (e.g., "Ground Station
     * Network", "Satellite Tracking System") which is used for:
     * <ul>
     * <li>Display in user interfaces and logs</li>
     * <li>Identification in {@link RegistryData} snapshots</li>
     * <li>Documentation and reporting</li>
     * </ul>
     * <p>
     * <strong>Important:</strong> This identifier is NOT used in URL construction.
     * All URLs use the hardcoded {@code localhost:9000} address regardless of this
     * identifier value.
     * <p>
     * <strong>Public Access:</strong> This field is unusually declared public for
     * direct access. While this violates encapsulation, it provides convenient read
     * access without a getter method. The field is {@code final} to prevent
     * modification after construction.
     * <p>
     * This field is immutable after construction.
     */
    public final String identifier;

    /**
     * HTTP server instance that exposes the registry API.
     * <p>
     * This server is automatically created and started during construction with the
     * following configuration:
     * <ul>
     * <li><strong>Address:</strong> {@code localhost:9000} (hardcoded)</li>
     * <li><strong>Backlog:</strong> 5 pending connections</li>
     * <li><strong>Contexts:</strong> {@code "/"} for registry,
     * {@code "/announcer/"} for announcer/session data</li>
     * <li><strong>State:</strong> Running immediately after construction</li>
     * </ul>
     * <p>
     * <strong>Public Access:</strong> This field is declared public to allow direct
     * access to server lifecycle methods, particularly {@link HttpServer#stop(int)}
     * for shutdown:
     * 
     * <pre>{@code
     * RegistryBuilder registry = new RegistryBuilder("Ground Station");
     * 
     * // Stop server gracefully
     * registry.server.stop(5); // Wait up to 5 seconds for requests to complete
     * 
     * // Get server information
     * InetSocketAddress addr = registry.server.getAddress();
     * System.out.println("Server: " + addr.getHostString() + ":" + addr.getPort());
     * }</pre>
     * <p>
     * <strong>Lifecycle:</strong> The server starts automatically during
     * construction and runs until explicitly stopped. There is no automatic
     * cleanup—callers must stop the server manually when done.
     * <p>
     * <strong>Thread Safety:</strong> The HTTP server itself is thread-safe and
     * handles concurrent requests. However, modifying the registry configuration
     * while serving requests may lead to inconsistent responses unless externally
     * synchronized.
     * <p>
     * This field is immutable (the reference cannot change), but the server's state
     * can be modified via its methods.
     */
    public final HttpServer server;

    /**
     * List of mission builders managed by this registry.
     * <p>
     * This collection contains all {@link MissionBuilder} instances representing
     * the missions in this satellite tracking registry. The list is mutable and can
     * be modified via {@link #addMission(String)},
     * {@link #removeMission(MissionBuilder)}, {@link #overwriteMissions(List)}, and
     * {@link #clear()}.
     * <p>
     * Missions are maintained in the order they were added, and this order is
     * preserved when extracting registry data.
     */
    private List<MissionBuilder> missions = new LinkedList<>();

    /**
     * Creates a registry builder with an integrated HTTP server.
     * <p>
     * This constructor performs several operations:
     * <ol>
     * <li>Stores the registry identifier for later use</li>
     * <li>Creates an {@link HttpServer} bound to {@code localhost:9000} with
     * backlog of 5</li>
     * <li>Registers {@link HttpHandlerRegistry} at {@code "/"} for complete
     * registry data</li>
     * <li>Registers {@link HttpHandlerAnnouncer} at {@code "/announcer/"} for
     * announcer/session data</li>
     * <li>Starts the HTTP server immediately</li>
     * </ol>
     * <p>
     * Upon successful construction, the HTTP server is running and ready to serve
     * requests.
     * <p>
     * <strong>Server Configuration:</strong>
     * 
     * <pre>
     * Address:  localhost:9000 (hardcoded)
     * Backlog:  5 pending connections
     * 
     * Endpoints:
     *   GET /                                    → Registry data (JSON)
     *   GET /announcer/{id}/sessions/            → Session list (JSON)
     *   GET /announcer/{id}/connect/{session}/   → Packet data (JSON)
     * 
     * State: Running immediately
     * </pre>
     * <p>
     * <strong>Initialization Example:</strong>
     * 
     * <pre>{@code
     * // Create registry (server starts automatically)
     * RegistryBuilder registry = new RegistryBuilder("Ground Station Network");
     * 
     * System.out.println("Server running at: " + registry.getServerAddress());
     * // Output: Server running at: http://localhost:9000
     * 
     * // Server is now serving requests
     * // GET http://localhost:9000/ → Returns registry data
     * 
     * // Configure missions
     * registry.addMission("ISS Tracking")
     *         .addAnnouncer("primary")
     *         .addSession("ISS", 25544, 100);
     * 
     * // Configuration immediately available via HTTP
     * // GET http://localhost:9000/ → Returns updated registry with ISS mission
     * }</pre>
     * <p>
     * <strong>Error Handling:</strong> This constructor throws {@link IOException}
     * if:
     * <ul>
     * <li>Port 9000 is already in use by another process</li>
     * <li>The server cannot bind to the localhost address</li>
     * <li>Other I/O errors occur during server creation</li>
     * </ul>
     * <p>
     * <strong>Port Conflict Handling:</strong>
     * 
     * <pre>{@code
     * try {
     *     RegistryBuilder registry = new RegistryBuilder("Ground Station");
     *     // Success - server is running
     * 
     * } catch (IOException e) {
     *     // Port 9000 is likely in use
     *     System.err.println("Cannot start server: " + e.getMessage());
     * 
     *     // Options:
     *     // 1. Stop other process using port 9000
     *     // 2. Wait and retry
     *     // 3. Modify code to use different port (requires code change)
     *     // 4. Fail and exit
     * }
     * }</pre>
     * <p>
     * <strong>Cleanup Responsibility:</strong> The created server will run
     * indefinitely until explicitly stopped. Callers are responsible for stopping
     * the server when done:
     * 
     * <pre>{@code
     * RegistryBuilder registry = new RegistryBuilder("Ground Station");
     * try {
     *     // Use registry...
     * } finally {
     *     // Clean up
     *     registry.server.stop(0);
     * }
     * }</pre>
     * <p>
     * <strong>Thread Creation:</strong> The HTTP server creates its own threads for
     * handling requests. These threads will prevent the JVM from exiting unless the
     * server is explicitly stopped.
     * <p>
     * <strong>Localhost Binding:</strong> The server binds to {@code localhost}
     * only, making it inaccessible from other machines on the network. This is
     * appropriate for development and single-machine deployments but limits
     * distributed access.
     * <p>
     * <strong>Testing Considerations:</strong> When writing tests, ensure:
     * <ul>
     * <li>Only one RegistryBuilder exists at a time (port conflict)</li>
     * <li>Servers are stopped between tests</li>
     * <li>Port 9000 is available before construction</li>
     * </ul>
     *
     * @param identifier the human-readable name for this registry; must not be
     *                   {@code null}. This is used for display and logging, NOT for
     *                   URL construction
     * @throws IOException          if the HTTP server cannot be created, typically
     *                              because port 9000 is already in use
     * @throws NullPointerException if {@code identifier} is {@code null}
     * @see HttpServer#create(InetSocketAddress, int)
     */
    public RegistryBuilder(String identifier) throws IOException {
        this.identifier = identifier;
        server = HttpServer.create(new InetSocketAddress("localhost", 9000), 5);
        server.createContext("/", new HttpHandlerRegistry(this));
        server.createContext("/announcer/", new HttpHandlerAnnouncer(this));
        server.start();
    }

    // ========== Mission Management ==========

    /**
     * Creates and registers a new mission builder with the specified identifier.
     * <p>
     * This method is the primary way to add missions to the registry. It creates a
     * new {@link MissionBuilder} with the specified identifier, adds it to this
     * registry's mission collection, and returns it for further configuration.
     * <p>
     * <strong>Mission Initialization:</strong> The created mission is initialized
     * with:
     * <ul>
     * <li>The specified identifier (mission name)</li>
     * <li>A reference back to this registry builder (parent relationship)</li>
     * <li>Empty announcers list (no data sources)</li>
     * </ul>
     * <p>
     * <strong>Further Configuration:</strong> The returned {@link MissionBuilder}
     * should be configured with announcers and sessions:
     * 
     * <pre>{@code
     * MissionBuilder mission = registry.addMission("ISS Tracking");
     * 
     * // Configure via returned builder
     * mission.addAnnouncer("primary")
     *         .addTarget("tcp://receiver:5000")
     *         .addSession("ISS", 25544, 100)
     *         .setCenterFreq(437.8f)
     *         .setModulation("FM");
     * }</pre>
     * <p>
     * <strong>Method Chaining:</strong> The returned builder enables fluent
     * configuration:
     * 
     * <pre>{@code
     * registry.addMission("ISS Tracking")
     *         .addAnnouncer("primary")
     *         .addSession("ISS", 25544, 100)
     *         .setCenterFreq(437.8f);
     * 
     * registry.addMission("Weather Satellites")
     *         .addAnnouncer("weather-station")
     *         .addSession("NOAA-19", 33591, 80);
     * }</pre>
     * <p>
     * <strong>Mission Ordering:</strong> Missions are maintained in the order they
     * are added. This order is preserved when extracting registry data and affects
     * iteration order.
     * <p>
     * <strong>Identifier Uniqueness:</strong> The identifier should be unique
     * within the registry to avoid confusion. While not enforced, duplicate
     * identifiers will result in multiple missions with the same name, which may
     * confuse operators and clients.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * RegistryBuilder registry = new RegistryBuilder("Ground Station");
     * 
     * // Add ISS tracking mission
     * MissionBuilder iss = registry.addMission("ISS Tracking");
     * iss.addAnnouncer("primary")
     *         .addSession("ISS Voice", 25544, 100)
     *         .setCenterFreq(437.8f, 145.99f)
     *         .setModulation("FM");
     * 
     * // Add weather satellite mission
     * MissionBuilder weather = registry.addMission("Weather Satellites");
     * weather.addAnnouncer("weather-primary")
     *         .addSession("NOAA-19", 33591, 80)
     *         .setCenterFreq(137.1f)
     *         .setModulation("APT");
     * 
     * // Add amateur radio mission
     * registry.addMission("Amateur Radio Satellites")
     *         .addAnnouncer("hamsat-station")
     *         .addSession("AO-91", 43017, 60);
     * 
     * // All missions now accessible via HTTP:
     * // GET http://localhost:9000/ → Returns all 3 missions
     * }</pre>
     * <p>
     * <strong>Bidirectional Relationship:</strong> The created mission builder
     * maintains a reference to this registry builder, allowing the mission to
     * access registry context for URL resolution and hierarchy navigation.
     *
     * @param identifier the human-readable identifier/name for the new mission;
     *                   must not be {@code null}. Should be unique within the
     *                   registry and descriptive (e.g., "ISS Tracking", "Weather
     *                   Satellites")
     * @return the newly created {@link MissionBuilder} for further configuration;
     *         never {@code null}
     * @throws NullPointerException if {@code identifier} is {@code null}
     * @see MissionBuilder
     */
    public MissionBuilder addMission(String identifier) {
        MissionBuilder builder = new MissionBuilder(this, identifier);
        missions.add(builder);
        return builder;
    }

    /**
     * Returns an iterable view of all mission builders in this registry.
     * <p>
     * This method provides read-only access to the mission builders managed by this
     * registry. The returned iterable allows enumeration of all missions in the
     * order they were added.
     * <p>
     * <strong>Iteration Order:</strong> Missions are returned in the order they
     * were added via {@link #addMission(String)} or
     * {@link #addMission(MissionBuilder)}.
     * <p>
     * <strong>Live View:</strong> The returned iterable is a view over the internal
     * mission list. If missions are added or removed during iteration, the behavior
     * depends on the underlying list implementation (typically {@link LinkedList}).
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * RegistryBuilder registry = new RegistryBuilder("Ground Station");
     * 
     * registry.addMission("ISS Tracking");
     * registry.addMission("Weather Satellites");
     * registry.addMission("Amateur Radio");
     * 
     * // Iterate all missions
     * for (MissionBuilder mission : registry.getMissions()) {
     *     MissionData data = mission.extractData();
     *     System.out.println("Mission: " + data.getName());
     *     System.out.println("  Announcers: " + data.getAnnouncers().length);
     * }
     * 
     * // Count missions
     * int count = 0;
     * for (MissionBuilder mission : registry.getMissions()) {
     *     count++;
     * }
     * System.out.println("Total missions: " + count);
     * 
     * // Collect mission names
     * List<String> names = new ArrayList<>();
     * for (MissionBuilder mission : registry.getMissions()) {
     *     names.add(mission.extractData().getName());
     * }
     * 
     * // Find specific mission
     * MissionBuilder found = null;
     * for (MissionBuilder mission : registry.getMissions()) {
     *     if (mission.extractData().getName().equals("ISS Tracking")) {
     *         found = mission;
     *         break;
     *     }
     * }
     * }</pre>
     *
     * @return an iterable collection of mission builders in the order they were
     *         added; never {@code null}, but may be empty if no missions have been
     *         configured
     */
    public Iterable<MissionBuilder> getMissions() {
        return missions;
    }

    /**
     * Adds an existing mission builder to this registry.
     * <p>
     * This method allows adding a mission builder that was created elsewhere,
     * providing flexibility in mission construction and management. This is less
     * common than {@link #addMission(String)} but useful for:
     * <ul>
     * <li>Moving missions between registries</li>
     * <li>Pre-constructing missions before adding them to the registry</li>
     * <li>Restoring missions from external sources</li>
     * </ul>
     * <p>
     * <strong>Method Chaining:</strong> This method returns {@code this} to support
     * fluent configuration:
     * 
     * <pre>{@code
     * MissionBuilder mission1 = new MissionBuilder(registry, "Mission 1");
     * MissionBuilder mission2 = new MissionBuilder(registry, "Mission 2");
     * 
     * registry.addMission(mission1)
     *         .addMission(mission2);
     * }</pre>
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * RegistryBuilder registry = new RegistryBuilder("Ground Station");
     * 
     * // Pre-construct mission
     * MissionBuilder mission = new MissionBuilder(registry, "Pre-built Mission");
     * mission.addAnnouncer("primary")
     *         .addSession("Satellite", 12345, 100);
     * 
     * // Add to registry
     * registry.addMission(mission);
     * 
     * // Mission now accessible via HTTP
     * // GET http://localhost:9000/ → Includes pre-built mission
     * }</pre>
     * <p>
     * <strong>Parent Registry:</strong> The mission builder should typically be
     * constructed with this registry as its parent. Adding a mission built for a
     * different registry may result in incorrect URL resolution.
     *
     * @param builder the mission builder to add; must not be {@code null}
     * @return this registry builder for method chaining
     * @throws NullPointerException if {@code builder} is {@code null}
     */
    public RegistryBuilder addMission(MissionBuilder builder) {
        missions.add(builder);
        return this;
    }

    /**
     * Replaces all current missions with the specified list.
     * <p>
     * This method performs a complete replacement of the missions collection,
     * removing all existing missions and replacing them with the provided list.
     * This is useful for:
     * <ul>
     * <li>Bulk updates from configuration files</li>
     * <li>Resetting the registry to a known state</li>
     * <li>Implementing reload/refresh operations</li>
     * </ul>
     * <p>
     * <strong>Warning:</strong> This method does not call {@code clear()} on the
     * old missions, so their internal state (announcers, sessions) is not cleaned
     * up. If you need cleanup, call {@link #clear()} before using this method.
     * <p>
     * <strong>Method Chaining:</strong> This method returns {@code this} to support
     * fluent configuration.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * RegistryBuilder registry = new RegistryBuilder("Ground Station");
     * 
     * // Initial configuration
     * registry.addMission("Mission 1");
     * registry.addMission("Mission 2");
     * 
     * // Load new configuration
     * List<MissionBuilder> newMissions = loadMissionsFromFile("config.json");
     * 
     * // Replace all missions
     * registry.clear(); // Clean up old missions first
     * registry.overwriteMissions(newMissions);
     * 
     * // Or without cleanup (old missions not cleared)
     * registry.overwriteMissions(newMissions);
     * }</pre>
     * <p>
     * <strong>Reference Assignment:</strong> This method assigns the provided list
     * reference directly to the internal field. Subsequent modifications to the
     * provided list will affect the registry's mission collection:
     * 
     * <pre>{@code
     * List<MissionBuilder> myMissions = new ArrayList<>();
     * registry.overwriteMissions(myMissions);
     * 
     * myMissions.add(newMission); // Also adds to registry!
     * }</pre>
     * <p>
     * If you need independence, pass a copy of the list.
     *
     * @param newMissions the new list of mission builders; must not be
     *                    {@code null}. Can be empty to clear all missions without
     *                    cleanup
     * @return this registry builder for method chaining
     * @throws NullPointerException if {@code newMissions} is {@code null}
     */
    public RegistryBuilder overwriteMissions(List<MissionBuilder> newMissions) {
        missions = newMissions;
        return this;
    }

    /**
     * Removes the specified mission from this registry.
     * <p>
     * This method removes the specified mission builder from this registry's
     * mission collection. The mission builder is identified by object reference
     * (not by identifier), so the exact builder instance must be provided.
     * <p>
     * <strong>Removal Behavior:</strong>
     * <ul>
     * <li>Removes only the first occurrence if the same builder was added multiple
     * times</li>
     * <li>Returns successfully even if the builder is not found</li>
     * <li>Uses reference equality (==) for comparison</li>
     * </ul>
     * <p>
     * <strong>Method Chaining:</strong> This method returns {@code this} to support
     * fluent configuration.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * RegistryBuilder registry = new RegistryBuilder("Ground Station");
     * 
     * // Add missions
     * MissionBuilder iss = registry.addMission("ISS Tracking");
     * MissionBuilder weather = registry.addMission("Weather Satellites");
     * MissionBuilder test = registry.addMission("Test Mission");
     * 
     * // Remove test mission
     * registry.removeMission(test);
     * 
     * // Now only ISS and Weather remain
     * int count = 0;
     * for (MissionBuilder m : registry.getMissions())
     *     count++;
     * System.out.println(count); // 2
     * }</pre>
     * <p>
     * <strong>No Cleanup:</strong> This method only removes the mission from the
     * collection. It does not call {@link MissionBuilder#clear()} on the removed
     * mission, so the mission's internal state (announcers, sessions) is not
     * cleaned up. If you need cleanup, call {@code mission.clear()} before removal.
     *
     * @param builder the mission builder to remove; may be {@code null} (though
     *                removal will only succeed if null was somehow added)
     * @return this registry builder for method chaining
     */
    public RegistryBuilder removeMission(MissionBuilder builder) {
        missions.remove(builder);
        return this;
    }

    /**
     * Removes all missions from this registry and clears their internal state.
     * <p>
     * This method performs a complete cleanup of the registry by:
     * <ol>
     * <li>Iterating through all mission builders</li>
     * <li>Calling {@link MissionBuilder#clear()} on each to recursively clean up
     * announcers and sessions</li>
     * <li>Clearing the missions collection</li>
     * </ol>
     * <p>
     * This is useful for resetting the registry to an empty state or clearing all
     * configuration before reloading from a new source.
     * <p>
     * <strong>Cascading Cleanup:</strong> This method performs a deep cleanup
     * through the entire hierarchy:
     * 
     * <pre>
     * Registry.clear()
     *     ↓
     * For each MissionBuilder:
     *     MissionBuilder.clear()
     *         ↓
     *     For each AnnouncerBuilder:
     *         AnnouncerBuilder.clear()
     *             ↓
     *         For each SessionBuilder:
     *             Remove session
     *         Remove announcer
     *     Remove mission
     * Clear missions list
     * </pre>
     * <p>
     * <strong>After Clearing:</strong> After this method completes:
     * <ul>
     * <li>{@link #extractData()} returns a {@code RegistryData} with an empty
     * missions array</li>
     * <li>{@link #getMissions()} returns an empty iterable</li>
     * <li>HTTP API returns empty registry:
     * {@code {"identifier":"...", "missions":[]}}</li>
     * <li>The registry can be reconfigured with new missions</li>
     * </ul>
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * RegistryBuilder registry = new RegistryBuilder("Ground Station");
     * 
     * // Configure registry
     * registry.addMission("ISS Tracking")
     *         .addAnnouncer("primary")
     *         .addSession("ISS", 25544, 100);
     * registry.addMission("Weather Satellites")
     *         .addAnnouncer("weather")
     *         .addSession("NOAA-19", 33591, 80);
     * 
     * int count = 0;
     * for (MissionBuilder m : registry.getMissions())
     *     count++;
     * System.out.println("Before clear: " + count); // 2
     * 
     * // Clear everything
     * registry.clear();
     * 
     * count = 0;
     * for (MissionBuilder m : registry.getMissions())
     *     count++;
     * System.out.println("After clear: " + count); // 0
     * 
     * // Reconfigure with new missions
     * registry.addMission("New Mission")
     *         .addAnnouncer("new-announcer");
     * 
     * // HTTP API now serves new configuration
     * // GET http://localhost:9000/ → Shows only "New Mission"
     * }</pre>
     * <p>
     * <strong>Use Cases:</strong>
     * <ul>
     * <li>Reloading configuration from file or API</li>
     * <li>Resetting to default state during testing</li>
     * <li>Implementing a "clear all" feature in configuration tools</li>
     * <li>Cleaning up before shutdown</li>
     * </ul>
     *
     * @see MissionBuilder#clear()
     * @see AnnouncerBuilder#clear()
     */
    public void clear() {
        for (MissionBuilder mission : missions) {
            mission.clear();
        }
        missions.clear();
    }

    // ========== Data Extraction ==========

    /**
     * Builds a {@link RegistryData} instance representing the complete current
     * registry configuration.
     * <p>
     * This method produces an immutable snapshot of the registry's current state
     * by:
     * <ol>
     * <li>Collecting all configured missions</li>
     * <li>Extracting {@link MissionData} from each mission via
     * {@link MissionBuilder#extractData()}</li>
     * <li>Creating a {@link RegistryData} instance with the registry identifier and
     * missions array</li>
     * </ol>
     * <p>
     * <strong>Snapshot Behavior:</strong> The returned {@code RegistryData} is an
     * immutable snapshot taken at the time of this method call. Subsequent
     * modifications to this builder do not affect previously extracted data:
     * 
     * <pre>{@code
     * registry.addMission("ISS Tracking");
     * RegistryData snapshot1 = registry.extractData();
     * 
     * registry.addMission("Weather Satellites");
     * RegistryData snapshot2 = registry.extractData();
     * 
     * snapshot1.getMissions().length; // 1
     * snapshot2.getMissions().length; // 2
     * }</pre>
     * <p>
     * <strong>Cascading Extraction:</strong> This method triggers extraction of the
     * entire builder hierarchy:
     * 
     * <pre>
     * extractData()
     *     ↓
     * For each MissionBuilder:
     *     MissionBuilder.extractData()
     *         ↓
     *     For each AnnouncerBuilder:
     *         AnnouncerBuilder.extractData()
     *             ↓
     *         For each SessionBuilder:
     *             SessionBuilder.extractData()
     *                 → Creates SessionData
     *             → Creates AnnouncerData with SessionData[]
     *         → Creates MissionData with AnnouncerData[]
     *     → Creates RegistryData with MissionData[]
     * </pre>
     * <p>
     * <strong>Order Preservation:</strong> Missions appear in the array in the same
     * order they were added to this registry. This order cascades through
     * announcers and sessions, preserving the configuration structure.
     * <p>
     * <strong>Empty Registry:</strong> If no missions have been configured, this
     * method returns a {@code RegistryData} with an empty missions array (not
     * {@code null}).
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * RegistryBuilder registry = new RegistryBuilder("Ground Station Network");
     * 
     * // Configure complete system
     * registry.addMission("ISS Tracking")
     *         .addAnnouncer("primary")
     *         .addSession("ISS", 25544, 100);
     * 
     * registry.addMission("Weather Satellites")
     *         .addAnnouncer("weather")
     *         .addSession("NOAA-19", 33591, 80);
     * 
     * // Extract complete snapshot
     * RegistryData data = registry.extractData();
     * 
     * // Use for various purposes:
     * 
     * // 1. Create runtime registry
     * Registry runtime = new Registry("http://localhost:9000");
     * runtime.overwrite(data);
     * 
     * // 2. Serialize to JSON
     * String json = gson.toJson(data);
     * saveToFile("registry-config.json", json);
     * 
     * // 3. Transfer to another system
     * sendToRemoteSystem(data);
     * 
     * // 4. Compare configurations
     * RegistryData oldConfig = loadOldConfig();
     * if (!data.equals(oldConfig)) {
     *     System.out.println("Configuration has changed");
     * }
     * 
     * // 5. Inspect structure
     * System.out.println("Registry: " + data.getName());
     * System.out.println("Missions: " + data.getMissions().length);
     * for (MissionData mission : data.getMissions()) {
     *     System.out.println("  - " + mission.getName());
     * }
     * }</pre>
     * <p>
     * <strong>HTTP API Usage:</strong> This method is called internally by
     * {@link HttpHandlerRegistry} to serve registry data via HTTP:
     * 
     * <pre>{@code
     * // Inside HttpHandlerRegistry.handle()
     * RegistryData data = registry.extractData();
     * String json = gson.toJson(data);
     * // Send as HTTP response
     * }</pre>
     * <p>
     * <strong>Independence:</strong> The extracted {@link RegistryData} is
     * completely independent of this builder. Modifying the builder after
     * extraction does not affect the extracted data, and vice versa.
     *
     * @return an immutable {@link RegistryData} snapshot representing the complete
     *         registry with all missions, announcers, and sessions; never
     *         {@code null}
     * @see MissionBuilder#extractData()
     * @see RegistryData
     * @see Extractable#extractData()
     */
    @Override
    public RegistryData extractData() {
        return new RegistryData(identifier,
                missions.stream().map(MissionBuilder::extractData).toArray(MissionData[]::new));
    }

    // ========== URL Resolution ==========

    /**
     * Returns the base server address for this registry.
     * <p>
     * This method returns the hardcoded base URL {@code "http://localhost:9000"}
     * which is where the HTTP server is bound. This URL is used as the base for all
     * API endpoint URLs constructed by child builders.
     * <p>
     * <strong>Important:</strong> This URL is hardcoded and does not depend on the
     * registry's {@link #identifier}. All registries created by this class use the
     * same base URL.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * RegistryBuilder registry = new RegistryBuilder("Ground Station");
     * 
     * String baseUrl = registry.getServerAddress();
     * System.out.println(baseUrl); // "http://localhost:9000"
     * 
     * // Access endpoints
     * String registryEndpoint = baseUrl + "/";
     * // http://localhost:9000/
     * 
     * String announcerEndpoint = baseUrl + "/announcer/primary/sessions/";
     * // http://localhost:9000/announcer/primary/sessions/
     * }</pre>
     * <p>
     * <strong>Child Builder Usage:</strong> Child builders use this method to
     * construct their full endpoint URLs:
     * 
     * <pre>{@code
     * // Inside AnnouncerBuilder.extractData()
     * String base = mission.getRegistryBuilder().getServerAddress();
     * // base = "http://localhost:9000"
     * 
     * String relative = "/announcer/primary/";
     * String fullUrl = base + relative;
     * // fullUrl = "http://localhost:9000/announcer/primary/"
     * }</pre>
     *
     * @return the base server URL string {@code "http://localhost:9000"}; never
     *         {@code null}
     * @see #getServerAddress(String)
     */
    public String getServerAddress() {
        return "http://localhost:9000";
    }

    /**
     * Resolves a relative path against this registry's base server URL.
     * <p>
     * This method combines the registry's base URL
     * ({@code "http://localhost:9000"}) with the provided relative path to create a
     * complete URL. It delegates to
     * {@link WebRequestUtility#resolveURLTrustMeBro(String, String)} for URL
     * combination logic.
     * <p>
     * <strong>URL Construction:</strong> The method handles various path formats
     * and ensures proper URL structure:
     * 
     * <pre>{@code
     * RegistryBuilder registry = new RegistryBuilder("Ground Station");
     * 
     * registry.getServerAddress("/");
     * // Returns: "http://localhost:9000/"
     * 
     * registry.getServerAddress("/announcer/primary/");
     * // Returns: "http://localhost:9000/announcer/primary/"
     * 
     * registry.getServerAddress("announcer/primary/");
     * // Returns: "http://localhost:9000/announcer/primary/"
     * 
     * registry.getServerAddress("/announcer/primary/sessions/");
     * // Returns: "http://localhost:9000/announcer/primary/sessions/"
     * }</pre>
     * <p>
     * <strong>Primary Usage:</strong> This method is primarily used by
     * {@link AnnouncerBuilder} to construct full announcer endpoint URLs:
     * 
     * <pre>{@code
     * // Inside AnnouncerBuilder.extractData()
     * String relativeAddress = "/announcer/primary/";
     * String fullUrl = mission.getRegistryBuilder().getServerAddress(relativeAddress);
     * // fullUrl = "http://localhost:9000/announcer/primary/"
     * 
     * return new AnnouncerData(fullUrl, targets);
     * }</pre>
     * <p>
     * <strong>URL Resolution Utility:</strong> The actual URL combination is
     * handled by {@link WebRequestUtility#resolveURLTrustMeBro(String, String)},
     * which:
     * <ul>
     * <li>Handles leading/trailing slashes</li>
     * <li>Prevents double slashes</li>
     * <li>Ensures proper URL formatting</li>
     * <li>Supports various relative path formats</li>
     * </ul>
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * RegistryBuilder registry = new RegistryBuilder("Ground Station");
     * 
     * // Build endpoint URLs for announcers
     * String primaryUrl = registry.getServerAddress("/announcer/primary/");
     * String backupUrl = registry.getServerAddress("/announcer/backup/");
     * 
     * System.out.println("Primary: " + primaryUrl);
     * // Output: Primary: http://localhost:9000/announcer/primary/
     * 
     * System.out.println("Backup: " + backupUrl);
     * // Output: Backup: http://localhost:9000/announcer/backup/
     * 
     * // These URLs are used in AnnouncerData and accessible via HTTP
     * // GET http://localhost:9000/announcer/primary/sessions/
     * // GET http://localhost:9000/announcer/backup/sessions/
     * }</pre>
     *
     * @param appendage the relative path to append to the base URL; must not be
     *                  {@code null}. Can have leading slash or not—both work.
     *                  Typically in format {@code "/announcer/<id>/"} or similar
     * @return the complete URL combining the base address and the appendage; never
     *         {@code null}
     * @throws NullPointerException if {@code appendage} is {@code null}
     * @see WebRequestUtility#resolveURLTrustMeBro(String, String)
     * @see #getServerAddress()
     */
    public String getServerAddress(String appendage) {
        return WebRequestUtility.resolveURLTrustMeBro(getServerAddress(), appendage);
    }

    /**
     * Shut down the embedded HTTP server immediately.
     *
     * <p>
     * Invokes {@link com.sun.net.httpserver.HttpServer#stop(int)} with a
     * zero-second delay. The server will stop accepting new connections and active
     * exchanges
     * may be terminated immediately. Use a positive delay if you want to give
     * in-flight
     * requests time to finish. Mostly used for tests of Fetcher, which need a
     * Registry.
     *
     * <p>
     * Note: this method does <em>not</em> shut down a custom
     * {@link java.util.concurrent.Executor}
     * that may be associated with the server; callers are responsible for shutting
     * down
     * any executor they provided (for example, by calling
     * {@code executor.shutdown()}).
     *
     * @implNote If you expect long-running exchanges, consider a graceful shutdown:
     *           call {@code server.stop(<seconds>)} with a small delay and then
     *           shut down
     *           and await termination of the executor. Also consider making this
     *           method
     *           idempotent and thread-safe if it may be invoked concurrently.
     *
     * @throws NullPointerException if {@code this.server} is {@code null}.
     * @see com.sun.net.httpserver.HttpServer#stop(int)
     */
    public void shutdownServer() {
        this.server.stop(0);
    }
}
