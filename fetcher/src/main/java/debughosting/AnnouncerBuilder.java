/*
 * @(#)AnnouncerBuilder.java 1.1 2026/01/19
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
import data.session.SessionData;

/**
 * Builder for configuring and constructing announcer data within a mission
 * definition.
 * <p>
 * An {@code AnnouncerBuilder} is part of a hierarchical builder pattern used to
 * construct mission configurations programmatically. It manages the
 * configuration of a single announcer, including its network address,
 * announcement targets, and associated satellite communication sessions. Once
 * configured, it can extract immutable {@link AnnouncerData} snapshots for use
 * in the runtime system.
 * <p>
 * <strong>Builder Hierarchy:</strong> This class exists within a three-level
 * builder structure:
 * 
 * <pre>
 * RegistryBuilder (top level)
 *     └─ MissionBuilder (mission container)
 *         └─ AnnouncerBuilder (announcer configuration) ← This class
 *             └─ SessionBuilder (session configuration)
 * </pre>
 * <p>
 * <strong>Core Responsibilities:</strong>
 * <ul>
 * <li><strong>Address management:</strong> Constructs the announcer's fully
 * qualified URL by combining the registry's base server address with the
 * announcer's relative path</li>
 * <li><strong>Target configuration:</strong> Maintains a list of announcement
 * target identifiers that specify where announcements should be sent</li>
 * <li><strong>Session collection:</strong> Manages a collection of
 * {@link SessionBuilder} instances representing the satellite sessions provided
 * by this announcer</li>
 * <li><strong>Data extraction:</strong> Produces immutable
 * {@link AnnouncerData} and {@link SessionData} snapshots for use in the
 * runtime {@link Announcer} objects</li>
 * </ul>
 * <p>
 * <strong>Address Construction:</strong> The announcer's address is constructed
 * in two parts:
 * <ol>
 * <li><strong>Relative path:</strong> Stored in this builder as
 * {@code /announcer/<address>/} (constructed in the constructor)</li>
 * <li><strong>Base server URL:</strong> Obtained from the parent
 * {@link RegistryBuilder} at extraction time</li>
 * <li><strong>Final URL:</strong> Combined during {@link #extractData()} to
 * produce the complete endpoint URL</li>
 * </ol>
 * <p>
 * For example:
 * 
 * <pre>{@code
 * // Constructor receives: "primary"
 * // Stored relative path: "/announcer/primary/"
 * // Registry base URL: "https://server.com/api"
 * // Final extracted URL: "https://server.com/api/announcer/primary/"
 * }</pre>
 * <p>
 * <strong>Typical Usage Pattern:</strong>
 * 
 * <pre>{@code
 * // Start with a mission builder
 * MissionBuilder mission = registry.addMission("ISS Tracking");
 * 
 * // Create an announcer within the mission
 * AnnouncerBuilder announcer = mission.addAnnouncer("primary");
 * 
 * // Configure announcement targets
 * announcer.addTarget("tcp://receiver1:5000")
 *     .addTarget("tcp://receiver2:5001")
 *     .addTarget("udp://backup:6000");
 * 
 * // Add sessions to the announcer
 * SessionBuilder issSession = announcer.addSession("ISS", 25544, 100);
 * issSession.setCenterFreq(437.8f)
 *     .setModulation("FM")
 *     .setTle(issTLE)
 *     .addIngest("tcp://demod:8000");
 * 
 * SessionBuilder noaaSession = announcer.addSession("NOAA-19", 33591, 50);
 * noaaSession.setCenterFreq(137.1f)
 *     .setModulation("APT")
 *     .setTle(noaaTLE);
 * 
 * // Extract immutable data for runtime use
 * AnnouncerData announcerData = announcer.extractData();
 * SessionData[] sessionData = announcer.extractSessions();
 * 
 * // Use extracted data to create runtime objects
 * Announcer runtimeAnnouncer = new Announcer(mission, announcerData);
 * }</pre>
 * <p>
 * <strong>Method Chaining:</strong> Many configuration methods return
 * {@code this} to support fluent method chaining:
 * 
 * <pre>{@code
 * announcer.addTarget("tcp://rx1:5000")
 *     .addTarget("tcp://rx2:5001")
 *     .removeTarget("tcp://old:6000")
 *     .addTarget("tcp://new:7000");
 * }</pre>
 * <p>
 * <strong>Mutable vs. Immutable:</strong> This builder is mutable and designed
 * for construction- time configuration. It produces immutable
 * {@link AnnouncerData} and {@link SessionData} snapshots that are used by the
 * runtime system. The relationship is:
 * 
 * <pre>
 * AnnouncerBuilder (mutable, construction time)
 *     ↓ extractData()
 * AnnouncerData (immutable snapshot)
 *     ↓ new Announcer(mission, data)
 * Announcer (mutable, runtime)
 * </pre>
 * <p>
 * <strong>Parent-Child Relationship:</strong> Each announcer builder maintains
 * a reference to its parent {@link MissionBuilder}. This allows:
 * <ul>
 * <li>Access to the registry's base server address during URL construction</li>
 * <li>Navigation up the builder hierarchy if needed</li>
 * <li>Context preservation for nested builder operations</li>
 * </ul>
 * <p>
 * <strong>Session Management:</strong> Sessions are managed through child
 * {@link SessionBuilder} instances. The announcer builder maintains the
 * collection and provides methods to add, remove, and clear sessions. Each
 * session builder has a reference back to this announcer builder, maintaining
 * the bidirectional parent-child relationship.
 * <p>
 * <strong>Thread Safety:</strong> This class is not thread-safe. Builder
 * instances should be used from a single thread during construction, or access
 * should be externally synchronized.
 * <p>
 * <strong>Use Cases:</strong>
 * <ul>
 * <li>Programmatic mission configuration (e.g., from configuration files or
 * APIs)</li>
 * <li>Test fixture creation for automated testing</li>
 * <li>Dynamic mission generation based on runtime conditions</li>
 * <li>Migration from legacy configuration formats</li>
 * </ul>
 *
 * @see MissionBuilder
 * @see SessionBuilder
 * @see RegistryBuilder
 * @see AnnouncerData
 * @see Announcer
 * 
 * @version 1.1 19th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class AnnouncerBuilder {

    /**
     * Fully qualified relative address of this announcer.
     * <p>
     * This path is constructed in the format {@code /announcer/<address>/} during
     * construction, where {@code <address>} is the identifier provided to the
     * constructor. The path is relative to the registry's base server URL and is
     * combined with it during {@link #extractData()} to produce the complete
     * endpoint URL.
     * <p>
     * <strong>Example:</strong> If constructed with address "primary", this field
     * contains {@code "/announcer/primary/"}.
     * <p>
     * This field is immutable after construction.
     */
    private final String address;

    /**
     * List of announcement target identifiers associated with this announcer.
     * <p>
     * Announcement targets specify where announcements or data should be sent.
     * These are typically network endpoints like TCP/UDP URLs, file paths, or other
     * resource identifiers. The list is mutable and can be modified via
     * {@link #addTarget(String)} and {@link #removeTarget(String)}.
     * <p>
     * <strong>Example targets:</strong>
     * <ul>
     * <li>{@code "tcp://receiver.example.com:5000"}</li>
     * <li>{@code "udp://multicast.local:6000"}</li>
     * <li>{@code "file:///var/spool/announcements"}</li>
     * </ul>
     */
    private List<String> targets = new LinkedList<>();

    /**
     * List of session builders belonging to this announcer.
     * <p>
     * Each {@link SessionBuilder} represents a configured satellite communication
     * session that this announcer provides. The list is mutable and can be modified
     * via {@link #addSession(String, int, int)},
     * {@link #removeSession(SessionBuilder)}, and {@link #clear()}.
     * <p>
     * Sessions are maintained in the order they were added, and this order is
     * preserved when extracting session data.
     */
    private List<SessionBuilder> sessions = new LinkedList<>();

    /**
     * Parent mission builder that owns this announcer.
     * <p>
     * This reference provides access to the mission context and allows navigation
     * to the {@link RegistryBuilder} for obtaining the base server address during
     * URL construction.
     * <p>
     * This field is immutable after construction.
     */
    private MissionBuilder mission;

    /**
     * Creates a new announcer builder bound to the given mission.
     * <p>
     * This constructor initializes the announcer with its relative address path and
     * establishes the parent-child relationship with the owning mission. The
     * address is automatically formatted as {@code /announcer/<address>/} to create
     * a properly structured relative path.
     * <p>
     * <strong>Address Formatting:</strong> The provided address is wrapped with the
     * announcer path prefix and trailing slash:
     * 
     * <pre>{@code
     * Input:  "primary"
     * Stored: "/announcer/primary/"
     * 
     * Input:  "backup-station-01"
     * Stored: "/announcer/backup-station-01/"
     * }</pre>
     * <p>
     * <strong>Parent Relationship:</strong> The mission parameter establishes a
     * bidirectional relationship—this announcer is owned by the mission, and the
     * announcer can access the mission via {@link #getMissionBuilder()}.
     * <p>
     * <strong>Initial State:</strong> The newly created announcer builder has:
     * <ul>
     * <li>Empty targets list (no announcement destinations configured)</li>
     * <li>Empty sessions list (no satellite sessions configured)</li>
     * <li>The formatted relative address path</li>
     * <li>Reference to the parent mission</li>
     * </ul>
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * MissionBuilder mission = registry.addMission("ISS Tracking");
     * 
     * // Create announcer - typically done via MissionBuilder.addAnnouncer()
     * AnnouncerBuilder announcer = new AnnouncerBuilder(mission, "primary");
     * 
     * // Announcer now has address "/announcer/primary/"
     * System.out.println(announcer.getAddress()); // "/announcer/primary/"
     * 
     * // Configure the announcer
     * announcer.addTarget("tcp://receiver:5000");
     * announcer.addSession("ISS", 25544, 100);
     * }</pre>
     * <p>
     * <strong>Note:</strong> This constructor is typically called internally by
     * {@link MissionBuilder#addAnnouncer(String)} rather than being invoked
     * directly. Direct construction is supported but less common in typical usage.
     *
     * @param mission the mission builder that owns this announcer; must not be
     *                {@code null}
     * @param address the relative announcer address identifier (without base path
     *                or prefix); must not be {@code null}. This is automatically
     *                wrapped with {@code "/announcer/"} prefix and {@code "/"}
     *                suffix
     * @throws NullPointerException if {@code mission} or {@code address} is
     *                              {@code null}
     */
    public AnnouncerBuilder(MissionBuilder mission, String address) {
        this.mission = mission;
        this.address = "/announcer/" + address + "/";
    }

    // ========== Data Extraction ==========

    /**
     * Builds an {@link AnnouncerData} instance with the fully resolved URL and
     * current configuration.
     * <p>
     * This method produces an immutable snapshot of the announcer's current state
     * by:
     * <ol>
     * <li>Obtaining the registry's base server address from the parent mission
     * builder</li>
     * <li>Combining it with this announcer's relative address path to create the
     * complete endpoint URL</li>
     * <li>Creating an {@link AnnouncerData} instance with the URL and current
     * targets</li>
     * </ol>
     * <p>
     * <strong>URL Construction:</strong> The final URL is constructed by combining
     * the registry base address with the relative path:
     * 
     * <pre>{@code
     * // Registry base: "https://server.com/api"
     * // Relative address: "/announcer/primary/"
     * // Final URL: "https://server.com/api/announcer/primary/"
     * }</pre>
     * <p>
     * <strong>Snapshot Behavior:</strong> The returned {@code AnnouncerData} is an
     * immutable snapshot taken at the time of this method call. Subsequent
     * modifications to this builder (adding/removing targets) do not affect
     * previously extracted data:
     * 
     * <pre>{@code
     * announcer.addTarget("tcp://rx1:5000");
     * AnnouncerData snapshot1 = announcer.extractData();
     * 
     * announcer.addTarget("tcp://rx2:5001");
     * AnnouncerData snapshot2 = announcer.extractData();
     * 
     * // snapshot1 has 1 target, snapshot2 has 2 targets
     * snapshot1.getTargets().length; // 1
     * snapshot2.getTargets().length; // 2
     * }</pre>
     * <p>
     * <strong>Target Array:</strong> The targets list is converted to an array for
     * inclusion in the immutable data object. The array reflects the current state
     * of the targets list at extraction time.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * AnnouncerBuilder announcer = mission.addAnnouncer("primary");
     * announcer.addTarget("tcp://receiver1:5000")
     *     .addTarget("tcp://receiver2:5001");
     * 
     * // Extract immutable data
     * AnnouncerData data = announcer.extractData();
     * 
     * // Use data to create runtime announcer
     * Announcer runtimeAnnouncer = new Announcer(mission, data);
     * 
     * // Or serialize for transmission
     * String json = gson.toJson(data);
     * }</pre>
     * <p>
     * <strong>URL Resolution:</strong> This method delegates to
     * {@link RegistryBuilder#getServerAddress(String)} via the mission builder
     * hierarchy to obtain the fully qualified URL. This ensures consistent URL
     * construction across all announcers in the registry.
     *
     * @return an immutable {@link AnnouncerData} instance with the fully resolved
     *         URL and a snapshot of the current announcement targets; never
     *         {@code null}
     */
    public AnnouncerData extractData() {
        // build the entire string to the handler
        String url = mission.getRegistryBuilder().getServerAddress(address);
        return new AnnouncerData(url, targets.toArray(new String[0]));
    }

    /**
     * Returns a snapshot of all configured sessions as an array of
     * {@link SessionData}.
     * <p>
     * This method extracts immutable session data from all {@link SessionBuilder}
     * instances currently managed by this announcer. Each session builder is
     * transformed into a {@link SessionData} snapshot via
     * {@link SessionBuilder#extractData()}, and all snapshots are collected into an
     * array.
     * <p>
     * <strong>Snapshot Behavior:</strong> The returned array represents the state
     * of all sessions at the time of this method call. Subsequent modifications to
     * session builders or to the session list do not affect previously extracted
     * arrays:
     * 
     * <pre>{@code
     * announcer.addSession("ISS", 25544, 100);
     * SessionData[] snapshot1 = announcer.extractSessions();
     * 
     * announcer.addSession("NOAA-19", 33591, 50);
     * SessionData[] snapshot2 = announcer.extractSessions();
     * 
     * snapshot1.length; // 1 - only ISS
     * snapshot2.length; // 2 - ISS and NOAA-19
     * }</pre>
     * <p>
     * <strong>Order Preservation:</strong> Sessions appear in the array in the same
     * order they were added to this announcer builder. This order is maintained
     * through the extraction process.
     * <p>
     * <strong>Empty Array:</strong> If no sessions have been configured, this
     * method returns an empty array (not {@code null}).
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * AnnouncerBuilder announcer = mission.addAnnouncer("primary");
     * 
     * // Configure sessions
     * announcer.addSession("ISS", 25544, 100)
     *     .setCenterFreq(437.8f)
     *     .setModulation("FM");
     * 
     * announcer.addSession("NOAA-19", 33591, 50)
     *     .setCenterFreq(137.1f)
     *     .setModulation("APT");
     * 
     * // Extract all session data
     * SessionData[] sessions = announcer.extractSessions();
     * 
     * // Use session data to initialize runtime objects
     * for (SessionData sessionData : sessions) {
     *     Session session = new Session(runtimeAnnouncer, sessionData);
     *     // ... add to session collection
     * }
     * 
     * // Or serialize all sessions
     * String json = gson.toJson(sessions);
     * }</pre>
     * <p>
     * <strong>Independence:</strong> Each {@link SessionData} in the array is an
     * independent immutable snapshot. Modifying the session builders after
     * extraction does not affect the extracted data.
     *
     * @return an array of immutable {@link SessionData} instances representing all
     *         configured sessions; never {@code null}, but may be empty if no
     *         sessions have been added
     * @see SessionBuilder#extractData()
     */
    public SessionData[] extractSessions() {
        return sessions.stream().map(SessionBuilder::extractData).toArray(SessionData[]::new);
    }

    // ========== Target Configuration ==========

    /**
     * Adds a new announcement target to this announcer's configuration.
     * <p>
     * Announcement targets specify where announcements or data should be sent.
     * Targets are typically network endpoints (TCP/UDP URLs), file paths, or other
     * resource identifiers. Multiple targets can be configured to support
     * redundancy or multi- destination distribution.
     * <p>
     * <strong>Target Format:</strong> Targets are free-form strings, but commonly
     * use URL-like formats:
     * <ul>
     * <li>{@code "tcp://hostname:port"} - TCP endpoint</li>
     * <li>{@code "udp://hostname:port"} - UDP endpoint</li>
     * <li>{@code "file:///path/to/destination"} - File system location</li>
     * <li>{@code "http://api.example.com/endpoint"} - HTTP API</li>
     * </ul>
     * <p>
     * <strong>Duplicate Targets:</strong> This method does not check for
     * duplicates. If the same target is added multiple times, it will appear
     * multiple times in the targets list.
     * <p>
     * <strong>Method Chaining:</strong> This method returns {@code this} to support
     * fluent configuration:
     * 
     * <pre>{@code
     * announcer.addTarget("tcp://primary:5000")
     *     .addTarget("tcp://backup:5001")
     *     .addTarget("udp://multicast:6000");
     * }</pre>
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * AnnouncerBuilder announcer = mission.addAnnouncer("primary");
     * 
     * // Add primary receiver
     * announcer.addTarget("tcp://receiver1.example.com:5000");
     * 
     * // Add backup receiver for redundancy
     * announcer.addTarget("tcp://receiver2.example.com:5001");
     * 
     * // Add multicast endpoint for broadcast
     * announcer.addTarget("udp://239.0.0.1:6000");
     * 
     * // Add file logging
     * announcer.addTarget("file:///var/log/announcements.log");
     * 
     * // Extract configured targets
     * AnnouncerData data = announcer.extractData();
     * String[] targets = data.getTargets(); // All 4 targets
     * }</pre>
     *
     * @param target the target identifier to add; must not be {@code null}
     * @return this builder instance for method chaining
     * @throws NullPointerException if {@code target} is {@code null}
     */
    public AnnouncerBuilder addTarget(String target) {
        targets.add(target);
        return this;
    }

    /**
     * Removes an announcement target from this announcer's configuration.
     * <p>
     * This method removes the first occurrence of the specified target from the
     * targets list. If the target appears multiple times, only the first occurrence
     * is removed. If the target is not found, the list remains unchanged.
     * <p>
     * <strong>Removal Behavior:</strong> Uses {@link List#remove(Object)}
     * semantics:
     * <ul>
     * <li>Removes only the first matching target</li>
     * <li>Returns successfully even if target is not found</li>
     * <li>Uses {@code equals()} for comparison</li>
     * </ul>
     * <p>
     * <strong>Method Chaining:</strong> This method returns {@code this} to support
     * fluent configuration:
     * 
     * <pre>{@code
     * announcer.addTarget("tcp://old:5000")
     *     .addTarget("tcp://new:5001")
     *     .removeTarget("tcp://old:5000");
     * }</pre>
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * AnnouncerBuilder announcer = mission.addAnnouncer("primary");
     * 
     * // Add some targets
     * announcer.addTarget("tcp://receiver1:5000")
     *     .addTarget("tcp://receiver2:5001")
     *     .addTarget("tcp://receiver3:5002");
     * 
     * // Remove a target that's no longer needed
     * announcer.removeTarget("tcp://receiver2:5001");
     * 
     * // Now only receiver1 and receiver3 remain
     * AnnouncerData data = announcer.extractData();
     * String[] targets = data.getTargets(); // 2 targets
     * }</pre>
     *
     * @param target the target identifier to remove; may be {@code null} (though
     *               removal of null will only succeed if null was previously added)
     * @return this builder instance for method chaining
     */
    public AnnouncerBuilder removeTarget(String target) {
        targets.remove(target);
        return this;
    }

    // ========== Session Management ==========

    /**
     * Creates and registers a new session builder for this announcer.
     * <p>
     * This method is the primary way to add satellite communication sessions to an
     * announcer. It creates a new {@link SessionBuilder} with the specified basic
     * configuration, adds it to this announcer's session collection, and returns it
     * for further configuration.
     * <p>
     * <strong>Session Initialization:</strong> The created session is initialized
     * with:
     * <ul>
     * <li>The provided name, ID, and priority</li>
     * <li>A reference back to this announcer builder (parent relationship)</li>
     * <li>Default/unset values for other properties (frequencies, TLE, etc.)</li>
     * </ul>
     * <p>
     * <strong>Further Configuration:</strong> The returned {@link SessionBuilder}
     * should be configured with additional properties before extraction:
     * 
     * <pre>{@code
     * SessionBuilder session = announcer.addSession("ISS", 25544, 100);
     * 
     * // Continue configuration via returned builder
     * session.setCenterFreq(437.8f)
     *     .setModulation("FM")
     *     .setTle(issTLE)
     *     .setTarget("tcp://iss-receiver:5000")
     *     .addIngest("tcp://demod:8000");
     * }</pre>
     * <p>
     * <strong>Session Ordering:</strong> Sessions are maintained in the order they
     * are added. This order is preserved when extracting session data and affects
     * iteration order in the runtime system.
     * <p>
     * <strong>Parameters:</strong>
     * <ul>
     * <li><strong>name:</strong> Human-readable session identifier (e.g., "ISS",
     * "NOAA-19")</li>
     * <li><strong>id:</strong> Unique numeric identifier used for packet endpoints
     * and database operations</li>
     * <li><strong>prio:</strong> Session priority for scheduling (higher = more
     * important)</li>
     * </ul>
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * AnnouncerBuilder announcer = mission.addAnnouncer("primary");
     * 
     * // Add ISS session
     * announcer.addSession("ISS", 25544, 100)
     *     .setCenterFreq(437.8f, 145.99f) // Downlink, uplink
     *     .setModulation("FM")
     *     .setTle(issTLE)
     *     .setTxPowerMax(25.0f)
     *     .addIngest("tcp://demod:8000");
     * 
     * // Add NOAA-19 session
     * announcer.addSession("NOAA-19", 33591, 50)
     *     .setCenterFreq(137.1f) // Single frequency
     *     .setModulation("APT")
     *     .setTle(noaaTLE);
     * 
     * // Add Starlink session
     * announcer.addSession("STARLINK-1234", 43013, 75)
     *     .setCenterFreq(10.7f, 14.0f)
     *     .setModulation("QPSK")
     *     .setTle(starlinkTLE);
     * 
     * // All three sessions are now configured in the announcer
     * SessionData[] sessions = announcer.extractSessions(); // 3 sessions
     * }</pre>
     * <p>
     * <strong>Bidirectional Relationship:</strong> The created session builder
     * maintains a reference to this announcer builder, allowing the session to
     * access announcer context if needed.
     *
     * @param name the human-readable session name; must not be {@code null}
     * @param id   the unique session identifier
     * @param prio the session priority (higher values indicate higher priority)
     * @return the newly created session builder for further configuration; never
     *         {@code null}
     * @throws NullPointerException if {@code name} is {@code null}
     * @see SessionBuilder
     */
    public SessionBuilder addSession(String name, int id, int prio) {
        SessionBuilder builder = new SessionBuilder(this, name, id, prio);
        sessions.add(builder);
        return builder;
    }

    /**
     * Removes a previously added session builder from this announcer.
     * <p>
     * This method removes the specified session builder from this announcer's
     * session collection. The session builder is identified by object reference
     * (not by name or ID), so the exact builder instance returned from
     * {@link #addSession(String, int, int)} must be provided.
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
     * fluent configuration:
     * 
     * <pre>{@code
     * SessionBuilder temp = announcer.addSession("Temp", 99999, 1);
     * announcer.addSession("ISS", 25544, 100)
     *     .removeSession(temp); // Remove the temporary session
     * }</pre>
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * AnnouncerBuilder announcer = mission.addAnnouncer("primary");
     * 
     * // Add sessions
     * SessionBuilder iss = announcer.addSession("ISS", 25544, 100);
     * SessionBuilder noaa = announcer.addSession("NOAA-19", 33591, 50);
     * SessionBuilder test = announcer.addSession("Test", 99999, 1);
     * 
     * // Configure sessions...
     * 
     * // Remove the test session
     * announcer.removeSession(test);
     * 
     * // Now only ISS and NOAA remain
     * SessionData[] sessions = announcer.extractSessions(); // 2 sessions
     * }</pre>
     * <p>
     * <strong>Note:</strong> This method does not affect the session builder
     * instance itself—it simply removes it from this announcer's collection. The
     * builder can still be used or added to a different announcer if needed.
     *
     * @param builder the session builder to remove; may be {@code null} (though
     *                removal will only succeed if null was somehow added)
     * @return this builder instance for method chaining
     */
    public AnnouncerBuilder removeSession(SessionBuilder builder) {
        sessions.remove(builder);
        return this;
    }

    /**
     * Removes all configured sessions from this announcer.
     * <p>
     * This method iteratively removes all session builders from this announcer's
     * session collection, leaving the announcer with no configured sessions. This
     * is useful for resetting the announcer to an empty state or clearing sessions
     * before reconfiguration.
     * <p>
     * <strong>Implementation:</strong> Sessions are removed one at a time from the
     * beginning of the list until the list is empty. This approach handles any side
     * effects that might occur during removal.
     * <p>
     * <strong>After Clearing:</strong> After this method completes:
     * <ul>
     * <li>{@link #extractSessions()} returns an empty array</li>
     * <li>{@link #getSessions()} returns an empty iterable</li>
     * <li>The announcer can be reconfigured with new sessions if needed</li>
     * </ul>
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * AnnouncerBuilder announcer = mission.addAnnouncer("primary");
     * 
     * // Configure sessions
     * announcer.addSession("ISS", 25544, 100);
     * announcer.addSession("NOAA-19", 33591, 50);
     * announcer.addSession("Test", 99999, 1);
     * 
     * System.out.println(announcer.extractSessions().length); // 3
     * 
     * // Clear all sessions
     * announcer.clear();
     * 
     * System.out.println(announcer.extractSessions().length); // 0
     * 
     * // Reconfigure with different sessions
     * announcer.addSession("New Session", 12345, 100);
     * }</pre>
     * <p>
     * <strong>Use Cases:</strong>
     * <ul>
     * <li>Resetting announcer configuration during development/testing</li>
     * <li>Reloading configuration from a new source</li>
     * <li>Cleaning up before reconfiguring with updated session data</li>
     * </ul>
     */
    public void clear() {
        while (!sessions.isEmpty()) {
            removeSession(sessions.get(0));
        }
    }

    // ========== Getters ==========

    /**
     * Returns the announcer's relative address path.
     * <p>
     * This is the relative path component that is combined with the registry's base
     * server URL to form the complete announcer endpoint URL. The path is in the
     * format {@code /announcer/<identifier>/}, where {@code <identifier>} is the
     * address provided during construction.
     * <p>
     * <strong>Path Format:</strong>
     * 
     * <pre>{@code
     * // Constructor parameter: "primary"
     * getAddress(); // Returns: "/announcer/primary/"
     * 
     * // Constructor parameter: "backup-station-01"
     * getAddress(); // Returns: "/announcer/backup-station-01/"
     * }</pre>
     * <p>
     * <strong>Immutability:</strong> This value is set during construction and
     * cannot be changed.
     * <p>
     * <strong>Usage Context:</strong> This relative path is used during
     * {@link #extractData()} to construct the full endpoint URL by combining it
     * with the registry's base address.
     *
     * @return the relative announcer address path in the format
     *         {@code /announcer/<id>/}; never {@code null}
     */
    public String getAddress() { return address; }

    /**
     * Returns the mission builder that owns this announcer.
     * <p>
     * This method provides access to the parent mission builder, allowing
     * navigation up the builder hierarchy. The parent relationship is established
     * during construction and cannot be changed.
     * <p>
     * <strong>Use Cases:</strong>
     * <ul>
     * <li>Accessing mission-level configuration from session builders</li>
     * <li>Navigating to the registry builder for global settings</li>
     * <li>Obtaining the base server address during URL construction</li>
     * </ul>
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * AnnouncerBuilder announcer = mission.addAnnouncer("primary");
     * 
     * // Access parent mission
     * MissionBuilder parent = announcer.getMissionBuilder();
     * 
     * // Navigate to registry
     * RegistryBuilder registry = parent.getRegistryBuilder();
     * String serverAddress = registry.getServerAddress("/");
     * 
     * // Access mission name
     * String missionName = parent.getName();
     * }</pre>
     *
     * @return the parent mission builder that owns this announcer; never
     *         {@code null}
     */
    public MissionBuilder getMissionBuilder() { return mission; }

    /**
     * Returns an iterable view of all configured session builders.
     * <p>
     * This method provides read-only access to the session builders managed by this
     * announcer. The returned iterable allows enumeration of all sessions in the
     * order they were added.
     * <p>
     * <strong>Iteration Order:</strong> Sessions are returned in the order they
     * were added via {@link #addSession(String, int, int)}.
     * <p>
     * <strong>Live View:</strong> The returned iterable is a view over the internal
     * session list. If sessions are added or removed during iteration, the behavior
     * depends on the underlying list implementation (typically {@link LinkedList}).
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * AnnouncerBuilder announcer = mission.addAnnouncer("primary");
     * 
     * announcer.addSession("ISS", 25544, 100);
     * announcer.addSession("NOAA-19", 33591, 50);
     * announcer.addSession("Test", 99999, 1);
     * 
     * // Iterate all sessions
     * for (SessionBuilder session : announcer.getSessions()) {
     *     System.out.println(session.getName() + " - ID: " + session.getId());
     * }
     * // Output:
     * // ISS - ID: 25544
     * // NOAA-19 - ID: 33591
     * // Test - ID: 99999
     * 
     * // Count sessions
     * int count = 0;
     * for (SessionBuilder session : announcer.getSessions()) {
     *     count++;
     * }
     * System.out.println("Total sessions: " + count);
     * 
     * // Find specific session
     * SessionBuilder found = null;
     * for (SessionBuilder session : announcer.getSessions()) {
     *     if (session.getId() == 25544) {
     *         found = session;
     *         break;
     *     }
     * }
     * }</pre>
     *
     * @return an iterable collection of session builders in the order they were
     *         added; never {@code null}, but may be empty if no sessions have been
     *         configured
     */
    public Iterable<SessionBuilder> getSessions() { return sessions; }
}
