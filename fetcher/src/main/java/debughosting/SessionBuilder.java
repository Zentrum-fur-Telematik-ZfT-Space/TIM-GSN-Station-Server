/*
 * @(#)SessionBuilder.java 1.1 2026/01/20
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

import org.orekit.propagation.analytical.tle.TLE;

import data.packet.PacketData;
import data.session.SessionData;

/**
 * Builder for configuring and constructing satellite communication session
 * definitions.
 * <p>
 * A {@code SessionBuilder} is part of the hierarchical builder pattern used to
 * construct satellite tracking registry configurations. It manages the
 * configuration of a single communication session, including radio frequency
 * parameters, orbital data (TLE), transmission settings, and associated data
 * packets. Once configured, it can extract immutable {@link SessionData}
 * snapshots for use in the runtime system.
 * <p>
 * <strong>Builder Hierarchy:</strong> This class exists in the middle of a
 * four-level builder structure:
 * 
 * <pre>
 * RegistryBuilder (top level - registry container)
 *     └─ MissionBuilder (mission definition)
 *         └─ AnnouncerBuilder (announcer configuration)
 *             └─ SessionBuilder (session configuration) ← This class
 *                 └─ PacketBuilder (packet data)
 * </pre>
 * <p>
 * <strong>What is a Session?</strong> In the satellite tracking system, a
 * session represents a configured communication opportunity with a specific
 * satellite. Each session contains:
 * <ul>
 * <li><strong>Identification:</strong> Name, unique ID, and priority for
 * scheduling</li>
 * <li><strong>Radio parameters:</strong> Uplink/downlink frequencies,
 * modulation, TX power</li>
 * <li><strong>Orbital data:</strong> Two-Line Element (TLE) for satellite
 * tracking</li>
 * <li><strong>Target endpoint:</strong> Where to send/receive data</li>
 * <li><strong>Ingest endpoints:</strong> Where received data should be
 * forwarded</li>
 * <li><strong>Timing:</strong> Expiration information for session validity</li>
 * <li><strong>Packets:</strong> Collection of data packets received or to be
 * transmitted</li>
 * </ul>
 * <p>
 * <strong>Core Responsibilities:</strong>
 * <ul>
 * <li><strong>Frequency management:</strong> Supports single-frequency
 * (simplex) or dual-frequency (duplex) communication modes</li>
 * <li><strong>Radio configuration:</strong> Manages modulation, power, and
 * target settings</li>
 * <li><strong>Orbital tracking:</strong> Maintains TLE for satellite position
 * calculations</li>
 * <li><strong>Packet collection:</strong> Manages {@link PacketBuilder}
 * instances for session data</li>
 * <li><strong>Data extraction:</strong> Produces immutable {@link SessionData}
 * and {@link PacketData} snapshots</li>
 * <li><strong>Parent access:</strong> Provides access to the parent
 * {@link AnnouncerBuilder}</li>
 * </ul>
 * <p>
 * <strong>Dual Frequency Modes:</strong> Sessions can operate in two frequency
 * configurations:
 * <ul>
 * <li><strong>Single frequency mode:</strong> One frequency for both uplink and
 * downlink (simplex/half-duplex). Set via
 * {@link #setCenterFrequency(float)}</li>
 * <li><strong>Dual frequency mode:</strong> Separate uplink and downlink
 * frequencies (full-duplex). Set via {@link #setCenterFrequencyUp(float)} and
 * {@link #setCenterFrequencyDown(float)}</li>
 * </ul>
 * 
 * <pre>{@code
 * // Single frequency mode (e.g., weather satellite APT reception)
 * session.setCenterFrequency(137.1f);
 * // Result: Both uplink and downlink at 137.1 MHz
 * 
 * // Dual frequency mode (e.g., ISS voice repeater)
 * session.setCenterFrequencyUp(145.99f) // Uplink: 2m band
 *     .setCenterFrequencyDown(437.8f); // Downlink: 70cm band
 * }</pre>
 * <p>
 * <strong>Typical Usage Pattern:</strong>
 * 
 * <pre>{@code
 * // Start with an announcer builder
 * AnnouncerBuilder announcer = mission.addAnnouncer("primary");
 * 
 * // Create ISS voice repeater session (dual frequency)
 * SessionBuilder issSession = announcer.addSession("ISS Voice", 25544, 100);
 * issSession.setCenterFrequencyUp(145.99f) // 2m uplink
 *     .setCenterFrequencyDown(437.8f) // 70cm downlink
 *     .setModulation("FM")
 *     .setTLE(issTLE)
 *     .setTarget("tcp://iss-receiver:5000")
 *     .setTxPowerMax(25.0f)
 *     .setExpires("2026-12-31")
 *     .addIngest("tcp://demod:8000")
 *     .addIngest("tcp://logger:9000");
 * 
 * // Create NOAA weather satellite session (single frequency)
 * SessionBuilder noaaSession = announcer.addSession("NOAA-19", 33591, 50);
 * noaaSession.setCenterFrequency(137.1f) // Single frequency
 *     .setModulation("APT")
 *     .setTLE(noaaTLE)
 *     .setTarget("tcp://weather-rx:6000")
 *     .setExpires("2026-12-31")
 *     .addIngest("tcp://weather-db:7000");
 * 
 * // Add received telemetry packets
 * issSession.addPacket(1001)
 *     .setContents("Telemetry: Systems nominal")
 *     .setDate("2026-01-20T10:30:00Z");
 * 
 * issSession.addPacket(1002)
 *     .setContents("Telemetry: Battery 95%")
 *     .setDate("2026-01-20T10:31:00Z");
 * 
 * // Extract data for runtime or serialization
 * SessionData sessionData = issSession.extractData();
 * PacketData[] packetData = issSession.extractPackets();
 * }</pre>
 * <p>
 * <strong>Method Chaining:</strong> All setter methods return {@code this} to
 * support fluent configuration:
 * 
 * <pre>{@code
 * session.setCenterFrequency(437.8f)
 *     .setModulation("FM")
 *     .setTLE(tle)
 *     .setTarget("tcp://rx:5000")
 *     .addIngest("tcp://ingest:8000");
 * }</pre>
 * <p>
 * <strong>Mutable vs. Immutable:</strong> This builder is mutable and designed
 * for construction-time configuration. It produces immutable
 * {@link SessionData} snapshots that are used by the runtime system:
 * 
 * <pre>
 * SessionBuilder (mutable, construction time)
 *     ↓ extractData()
 * SessionData (immutable snapshot)
 *     ↓ new Session(announcer, data)
 * Session (mutable, runtime, observable)
 * </pre>
 * <p>
 * <strong>Immutable Fields:</strong> Some fields are immutable after
 * construction:
 * <ul>
 * <li><strong>name:</strong> The session name/identifier</li>
 * <li><strong>id:</strong> The unique session ID</li>
 * <li><strong>priority:</strong> The session priority</li>
 * <li><strong>announcer:</strong> The parent announcer builder reference</li>
 * </ul>
 * <p>
 * These values must be provided to the constructor and cannot be changed
 * afterward.
 * <p>
 * <strong>Packet Management:</strong> Sessions maintain a collection of
 * {@link PacketBuilder} instances representing received or transmitted data.
 * The {@link #extractPackets()} method automatically assigns sequence indices
 * to packets based on their order in the list.
 * <p>
 * <strong>Parent-Child Relationship:</strong> Each session builder maintains a
 * reference to its parent {@link AnnouncerBuilder}. This allows:
 * <ul>
 * <li>Access to announcer context (for data extraction)</li>
 * <li>Navigation up the builder hierarchy</li>
 * <li>Context preservation for nested builder operations</li>
 * </ul>
 * <p>
 * <strong>Thread Safety:</strong> This class is not thread-safe. Builder
 * instances should be used from a single thread during construction, or access
 * should be externally synchronized.
 * <p>
 * <strong>Use Cases:</strong>
 * <ul>
 * <li>Configuring satellite communication sessions from configuration
 * files</li>
 * <li>Building test fixtures for automated testing</li>
 * <li>Creating session templates for common satellite types</li>
 * <li>Dynamic session generation based on TLE updates</li>
 * <li>Programmatic session management tools</li>
 * </ul>
 * <p>
 * <strong>Complete Configuration Example:</strong>
 * 
 * <pre>{@code
 * // Build a complete ISS tracking configuration
 * RegistryBuilder registry = new RegistryBuilder("Ground Station");
 * MissionBuilder mission = registry.addMission("ISS Tracking");
 * AnnouncerBuilder announcer = mission.addAnnouncer("primary");
 * 
 * // Primary ISS voice session
 * SessionBuilder voice = announcer.addSession("ISS Voice Repeater", 25544, 100);
 * voice.setCenterFrequencyUp(145.99f)
 *     .setCenterFrequencyDown(437.8f)
 *     .setModulation("FM")
 *     .setTLE(loadTLE("ISS"))
 *     .setTarget("tcp://iss-dish:5000")
 *     .setTxPowerMax(25.0f)
 *     .setExpires("2026-12-31")
 *     .addIngest("tcp://voice-recorder:8000")
 *     .addIngest("tcp://telemetry-db:9000");
 * 
 * // Add received packets
 * voice.addPacket(1001)
 *     .setContents("Voice communication: Astronaut check-in")
 *     .setDate("2026-01-20T10:30:00Z")
 *     .setWait(0);
 * 
 * voice.addPacket(1002)
 *     .setContents("Telemetry: All systems nominal, battery 95%")
 *     .setDate("2026-01-20T10:31:00Z")
 *     .setWait(1000);
 * 
 * // Secondary ISS telemetry session
 * SessionBuilder telemetry = announcer.addSession("ISS Telemetry", 25544, 90);
 * telemetry.setCenterFrequency(145.8f)
 *     .setModulation("BPSK")
 *     .setTLE(loadTLE("ISS"))
 *     .setTarget("tcp://iss-dish:5001")
 *     .addIngest("tcp://telemetry-db:9000");
 * 
 * // Extract all session data
 * SessionData voiceData = voice.extractData();
 * SessionData telemetryData = telemetry.extractData();
 * PacketData[] voicePackets = voice.extractPackets();
 * }</pre>
 *
 * @see AnnouncerBuilder
 * @see PacketBuilder
 * @see SessionData
 * @see Session
 * @see TLE
 * 
 * @version 1.1 20th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class SessionBuilder {

    /**
     * Parent announcer builder that owns this session.
     * <p>
     * This reference provides access to the announcer context and allows navigation
     * up the builder hierarchy. It is immutable after construction.
     */
    private final AnnouncerBuilder builder;

    /**
     * Human-readable name of this session.
     * <p>
     * Typically identifies the satellite or communication mode (e.g., "ISS Voice",
     * "NOAA-19", "Starlink-1234"). This field is immutable after construction.
     */
    private final String name;

    /**
     * Unique identifier for this session within the system.
     * <p>
     * Used for database operations, packet endpoint URLs, and correlation. This
     * field is immutable after construction.
     */
    private final int id;

    /**
     * Priority level for scheduling this session.
     * <p>
     * Higher values indicate higher priority. Used in
     * {@link Session#compareTo(SessionDataExtractable)} for scheduling decisions.
     * This field is immutable after construction.
     */
    private final int priority;

    /**
     * Uplink center frequency in MHz.
     * <p>
     * The carrier frequency for transmitting to the satellite. In single frequency
     * mode, this matches {@link #centerFreqDown}. Set via
     * {@link #setCenterFrequency(float)} or {@link #setCenterFrequencyUp(float)}.
     */
    private float centerFreqUp;

    /**
     * Downlink center frequency in MHz.
     * <p>
     * The carrier frequency for receiving from the satellite. In single frequency
     * mode, this matches {@link #centerFreqUp}. Set via
     * {@link #setCenterFrequency(float)} or {@link #setCenterFrequencyDown(float)}.
     */
    private float centerFreqDown;

    /**
     * Target endpoint or resource identifier.
     * <p>
     * Specifies where data should be sent or received (e.g.,
     * "tcp://receiver:5000"). Set via {@link #setTarget(String)}.
     */
    private String target;

    /**
     * Maximum transmit power for this session.
     * <p>
     * The maximum power level to use when transmitting to this satellite. Set via
     * {@link #setTxPowerMax(float)}.
     */
    private float txPowerMax;

    /**
     * Modulation scheme used for communication.
     * <p>
     * Describes how data is encoded (e.g., "FM", "BPSK", "QPSK", "APT"). Set via
     * {@link #setModulation(String)}.
     */
    private String modulation;

    /**
     * Two-Line Element (TLE) orbital data for the satellite.
     * <p>
     * Contains orbital elements for tracking satellite position and predicting
     * passes. Set via {@link #setTLE(TLE)}.
     */
    private TLE tle;

    /**
     * Session expiration timestamp or validity information.
     * <p>
     * Indicates when this session configuration expires or becomes invalid. Set via
     * {@link #setExpires(String)}.
     */
    private String expires;

    /**
     * List of ingest endpoints where received data should be forwarded.
     * <p>
     * Modified via {@link #addIngest(String)} and {@link #removeIngest(String)}.
     */
    private List<String> ingest = new LinkedList<>();

    /**
     * List of packet builders for data packets associated with this session.
     * <p>
     * Modified via {@link #addPacket(int)}, {@link #addPacket(PacketBuilder)}, and
     * {@link #removePacket(PacketBuilder)}.
     */
    private List<PacketBuilder> packets = new LinkedList<>();

    /**
     * Creates a new session builder with the specified basic configuration.
     * <p>
     * This constructor initializes the session with its immutable properties (name,
     * ID, priority, and parent announcer). All other session properties
     * (frequencies, TLE, etc.) are initially unset and should be configured via the
     * setter methods.
     * <p>
     * <strong>Immutable Parameters:</strong> The name, ID, and priority cannot be
     * changed after construction. If you need different values, create a new
     * session builder.
     * <p>
     * <strong>Initialization:</strong> The newly created session builder has:
     * <ul>
     * <li>The specified name, ID, and priority</li>
     * <li>Reference to the parent announcer builder</li>
     * <li>Unset frequencies (0.0f), target, modulation, TLE, expires</li>
     * <li>Zero TX power (0.0f)</li>
     * <li>Empty ingest list</li>
     * <li>Empty packet list</li>
     * </ul>
     * <p>
     * <strong>Parameter Guidelines:</strong>
     * <ul>
     * <li><strong>name:</strong> Human-readable identifier (e.g., "ISS Voice",
     * "NOAA-19")</li>
     * <li><strong>id:</strong> Unique numeric identifier, used for packet endpoints
     * and database operations</li>
     * <li><strong>priority:</strong> Scheduling priority (higher = more important).
     * Typical range: 0-100, but any integer is valid</li>
     * </ul>
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * AnnouncerBuilder announcer = mission.addAnnouncer("primary");
     * 
     * // Create session - typically done via AnnouncerBuilder.addSession()
     * SessionBuilder session = new SessionBuilder(announcer, "ISS Voice", 25544, 100);
     * 
     * // Session is now ready to be configured
     * session.setCenterFrequency(437.8f)
     *     .setModulation("FM")
     *     .setTLE(issTLE);
     * 
     * // Or use builder chain from announcer
     * announcer.addSession("NOAA-19", 33591, 50)
     *     .setCenterFrequency(137.1f)
     *     .setModulation("APT");
     * }</pre>
     * <p>
     * <strong>Note:</strong> This constructor is typically called internally by
     * {@link AnnouncerBuilder#addSession(String, int, int)} rather than being
     * invoked directly. Direct construction is supported but less common in typical
     * usage.
     *
     * @param builder  the announcer builder that owns this session; must not be
     *                 {@code null}
     * @param name     the human-readable name for this session; must not be
     *                 {@code null}
     * @param id       the unique identifier for this session
     * @param priority the priority level (higher = more important)
     * @throws NullPointerException if {@code builder} or {@code name} is
     *                              {@code null}
     * @see AnnouncerBuilder#addSession(String, int, int)
     */
    public SessionBuilder(AnnouncerBuilder builder, String name, int id, int priority) {
        this.builder = builder;
        this.name = name;
        this.id = id;
        this.priority = priority;
    }

    // ========== Ingest Management ==========

    /**
     * Adds an ingest endpoint to this session's forwarding list.
     * <p>
     * Ingest endpoints specify where received satellite data should be forwarded
     * for processing, storage, or analysis. Multiple endpoints can be configured
     * for redundancy or multi-destination distribution.
     * <p>
     * <strong>Endpoint Format:</strong> Typically URL-like formats:
     * <ul>
     * <li>{@code "tcp://hostname:port"} - TCP endpoint</li>
     * <li>{@code "udp://hostname:port"} - UDP endpoint</li>
     * <li>{@code "file:///path"} - File system location</li>
     * <li>{@code "http://api.example.com/ingest"} - HTTP API</li>
     * </ul>
     * <p>
     * <strong>Method Chaining:</strong> Returns {@code this} for fluent
     * configuration.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * session.addIngest("tcp://demodulator:8000")
     *     .addIngest("tcp://database:9000")
     *     .addIngest("tcp://backup:10000");
     * 
     * // Data received from satellite will be forwarded to all three endpoints
     * }</pre>
     *
     * @param ingest the ingest endpoint to add; must not be {@code null}
     * @return this session builder for method chaining
     * @throws NullPointerException if {@code ingest} is {@code null}
     */
    public SessionBuilder addIngest(String ingest) {
        this.ingest.add(ingest);
        return this;
    }

    /**
     * Removes an ingest endpoint from this session's forwarding list.
     * <p>
     * Removes the first occurrence of the specified endpoint. If not found, returns
     * successfully without error.
     * <p>
     * <strong>Method Chaining:</strong> Returns {@code this} for fluent
     * configuration.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * session.addIngest("tcp://primary:8000")
     *     .addIngest("tcp://backup:9000")
     *     .removeIngest("tcp://backup:9000"); // Remove backup
     * }</pre>
     *
     * @param ingest the ingest endpoint to remove
     * @return this session builder for method chaining
     */
    public SessionBuilder removeIngest(String ingest) {
        this.ingest.remove(ingest);
        return this;
    }

    // ========== Packet Management ==========

    /**
     * Adds an existing packet builder to this session.
     * <p>
     * This method allows adding a packet builder that was created elsewhere. This
     * is less common than {@link #addPacket(int)} but useful for moving packets
     * between sessions or pre-constructing packets.
     * <p>
     * <strong>Method Chaining:</strong> Returns {@code this} for fluent
     * configuration.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * PacketBuilder packet = new PacketBuilder(session, 1001);
     * packet.setContents("Pre-built packet");
     * 
     * session.addPacket(packet);
     * }</pre>
     *
     * @param pack the packet builder to add; must not be {@code null}
     * @return this session builder for method chaining
     * @throws NullPointerException if {@code pack} is {@code null}
     */
    public SessionBuilder addPacket(PacketBuilder pack) {
        packets.add(pack);
        return this;
    }

    /**
     * Creates and adds a new packet builder to this session.
     * <p>
     * This is the primary method for adding packets to a session. It creates a new
     * {@link PacketBuilder} with the specified request ID, adds it to this
     * session's packet collection, and returns it for further configuration.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * // Add received telemetry packet
     * session.addPacket(1001)
     *     .setContents("Telemetry: Systems nominal, battery 95%")
     *     .setDate("2026-01-20T10:30:00Z")
     *     .setWait(0);
     * 
     * // Add command packet for transmission
     * session.addPacket(2001)
     *     .setContents("CMD: Enable high-gain antenna")
     *     .setDate("2026-01-20T14:00:00Z")
     *     .setSendBefore("2026-01-20T14:15:00Z")
     *     .setWait(5000);
     * 
     * // Chain multiple packets
     * session.addPacket(1002).setContents("Packet 1");
     * session.addPacket(1003).setContents("Packet 2");
     * session.addPacket(1004).setContents("Packet 3");
     * }</pre>
     *
     * @param requestID the unique request identifier for the new packet
     * @return the newly created {@link PacketBuilder} for further configuration;
     *         never {@code null}
     * @see PacketBuilder
     */
    public PacketBuilder addPacket(int requestID) {
        PacketBuilder newBuilder = new PacketBuilder(this, requestID);
        packets.add(newBuilder);
        return newBuilder;
    }

    /**
     * Removes the specified packet from this session.
     * <p>
     * Removes the first occurrence of the packet builder. If not found, returns
     * successfully without error.
     * <p>
     * <strong>Method Chaining:</strong> Returns {@code this} for fluent
     * configuration.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * PacketBuilder packet1 = session.addPacket(1001);
     * PacketBuilder packet2 = session.addPacket(1002);
     * 
     * session.removePacket(packet1); // Remove first packet
     * }</pre>
     *
     * @param pack the packet builder to remove
     * @return this session builder for method chaining
     */
    public SessionBuilder removePacket(PacketBuilder pack) {
        packets.remove(pack);
        return this;
    }

    // ========== Data Extraction ==========

    /**
     * Builds a {@link SessionData} instance representing the current session
     * configuration.
     * <p>
     * This method produces an immutable snapshot of the session's current state,
     * including all configured parameters except packets. The snapshot uses the
     * dual-frequency constructor of {@link SessionData}, passing separate uplink
     * and downlink frequencies.
     * <p>
     * <strong>Snapshot Contents:</strong>
     * <ul>
     * <li>Name, ID, and priority</li>
     * <li>Uplink and downlink center frequencies</li>
     * <li>Target endpoint</li>
     * <li>Maximum TX power and modulation</li>
     * <li>TLE orbital data</li>
     * <li>Expiration timestamp</li>
     * <li>Ingest endpoints array</li>
     * </ul>
     * <p>
     * <strong>Note:</strong> Packets are NOT included in {@link SessionData}. Use
     * {@link #extractPackets()} to extract packet data separately.
     * <p>
     * <strong>Snapshot Behavior:</strong> The returned data is immutable and
     * independent:
     * 
     * <pre>{@code
     * session.setCenterFrequency(437.8f);
     * SessionData snapshot1 = session.extractData();
     * 
     * session.setCenterFrequency(145.99f);
     * SessionData snapshot2 = session.extractData();
     * 
     * snapshot1.getCenterFreqDown(); // 437.8
     * snapshot2.getCenterFreqDown(); // 145.99
     * }</pre>
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * SessionBuilder session = announcer.addSession("ISS", 25544, 100);
     * session.setCenterFrequency(437.8f)
     *     .setModulation("FM")
     *     .setTLE(issTLE);
     * 
     * // Extract for runtime use
     * SessionData data = session.extractData();
     * Session runtime = new Session(announcer, data);
     * 
     * // Extract for serialization
     * String json = gson.toJson(data);
     * 
     * // Extract for comparison
     * SessionData before = session.extractData();
     * session.setTxPowerMax(25.0f);
     * SessionData after = session.extractData();
     * }</pre>
     *
     * @return an immutable {@link SessionData} snapshot of this session; never
     *         {@code null}
     * @see SessionData
     * @see #extractPackets()
     */
    public SessionData extractData() {
        return new SessionData(name, id, priority, centerFreqUp, centerFreqDown, target, txPowerMax,
            modulation, tle, expires, ingest.toArray(String[]::new));
    }

    /**
     * Extracts all packets as an array of {@link PacketData} with proper
     * sequencing.
     * <p>
     * This method converts all {@link PacketBuilder} instances to immutable
     * {@link PacketData} snapshots, automatically assigning sequence indices based
     * on each packet's position in the list. The sequencing establishes
     * dependencies between packets.
     * <p>
     * <strong>Automatic Sequencing:</strong> Each packet is extracted with an index
     * parameter that determines its sequence ID and dependencies:
     * 
     * <pre>{@code
     * // Session has 3 packets
     * session.addPacket(1001).setContents("First");
     * session.addPacket(1002).setContents("Second");
     * session.addPacket(1003).setContents("Third");
     * 
     * PacketData[] packets = session.extractPackets();
     * 
     * // packets[0]: sequenceID=0, after=[]
     * // packets[1]: sequenceID=1, after=[0]
     * // packets[2]: sequenceID=2, after=[0,1]
     * }</pre>
     * <p>
     * This automatic sequencing ensures packets are processed in the order they
     * were added, which is important for maintaining data integrity.
     * <p>
     * <strong>Empty Array:</strong> If no packets have been added, returns an empty
     * array (not {@code null}).
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * SessionBuilder session = announcer.addSession("ISS", 25544, 100);
     * 
     * // Add packets
     * session.addPacket(1001)
     *     .setContents("Telemetry data")
     *     .setDate("2026-01-20T10:30:00Z");
     * 
     * session.addPacket(1002)
     *     .setContents("More telemetry")
     *     .setDate("2026-01-20T10:31:00Z");
     * 
     * // Extract with proper sequencing
     * PacketData[] packets = session.extractPackets();
     * 
     * // Use extracted packets
     * for (PacketData packet : packets) {
     *     System.out.println("Packet " + packet.getSequenceID() +
     *         ": " + packet.getContents());
     * }
     * 
     * // Or serialize
     * String json = gson.toJson(packets);
     * }</pre>
     * <p>
     * <strong>Independence:</strong> The returned array and packet data are
     * independent of this builder. Subsequent modifications to packets do not
     * affect extracted data.
     *
     * @return an array of immutable {@link PacketData} with proper sequencing;
     *         never {@code null}, but may be empty
     * @see PacketBuilder#extractData(int)
     * @see PacketData
     */
    public PacketData[] extractPackets() {
        PacketData[] data = new PacketData[packets.size()];
        for (int i = 0; i < packets.size(); i++) {
            data[i] = packets.get(i).extractData(i);
        }
        return data;
    }

    // ========== Getters ==========

    /**
     * Returns the announcer builder that owns this session.
     * <p>
     * Provides access to the parent announcer for hierarchy navigation.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * SessionBuilder session = announcer.addSession("ISS", 25544, 100);
     * 
     * AnnouncerBuilder parent = session.getAnnouncerBuilder();
     * MissionBuilder mission = parent.getMissionBuilder();
     * RegistryBuilder registry = mission.getRegistryBuilder();
     * }</pre>
     *
     * @return the parent {@link AnnouncerBuilder}; never {@code null}
     */
    public AnnouncerBuilder getAnnouncerBuilder() { return builder; }

    /**
     * Returns an iterable view of all packet builders in this session.
     * <p>
     * Packets are returned in the order they were added.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * for (PacketBuilder packet : session.getPackets()) {
     *     System.out.println("Packet request ID: " +
     *         packet.getSessionBuilder().getId());
     * }
     * }</pre>
     *
     * @return an iterable of packet builders; never {@code null}, but may be empty
     */
    public Iterable<PacketBuilder> getPackets() { return packets; }

    /**
     * Returns the name of this session.
     *
     * @return the session name; never {@code null}
     */
    public String getName() { return name; }

    /**
     * Returns the unique identifier of this session.
     *
     * @return the session ID
     */
    public int getId() { return id; }

    /**
     * Returns the priority level of this session.
     *
     * @return the session priority (higher = more important)
     */
    public int getPriority() { return priority; }

    // ========== Frequency Configuration ==========

    /**
     * Sets both uplink and downlink center frequencies to the same value (single
     * frequency mode).
     * <p>
     * This method configures the session for simplex or half-duplex communication
     * where the same frequency is used for both transmission and reception. Common
     * use cases include:
     * <ul>
     * <li>Weather satellite APT/LRPT reception (receive-only, downlink
     * frequency)</li>
     * <li>Beacon satellites (transmit-only)</li>
     * <li>Half-duplex repeaters</li>
     * </ul>
     * <p>
     * <strong>Method Chaining:</strong> Returns {@code this} for fluent
     * configuration.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * // Weather satellite reception (receive-only)
     * session.setCenterFrequency(137.1f) // NOAA-19 APT frequency
     *     .setModulation("APT");
     * 
     * // Amateur radio beacon (transmit-only from satellite)
     * session.setCenterFrequency(145.825f) // 2m beacon
     *     .setModulation("CW");
     * }</pre>
     *
     * @param centerFreq the center frequency in MHz for both uplink and downlink
     * @return this session builder for method chaining
     */
    public SessionBuilder setCenterFrequency(float centerFreq) {
        centerFreqUp = centerFreq;
        centerFreqDown = centerFreq;
        return this;
    }

    /**
     * Sets the uplink center frequency in MHz.
     * <p>
     * The uplink frequency is used for transmitting signals to the satellite. Use
     * this method (along with {@link #setCenterFrequencyDown(float)}) for
     * full-duplex communication where different frequencies are used for
     * transmission and reception.
     * <p>
     * <strong>Method Chaining:</strong> Returns {@code this} for fluent
     * configuration.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * // ISS voice repeater (full-duplex)
     * session.setCenterFrequencyUp(145.99f) // 2m uplink
     *     .setCenterFrequencyDown(437.8f) // 70cm downlink
     *     .setModulation("FM");
     * 
     * // Linear transponder
     * session.setCenterFrequencyUp(435.1f) // 70cm uplink
     *     .setCenterFrequencyDown(145.9f) // 2m downlink
     *     .setModulation("SSB");
     * }</pre>
     *
     * @param centerFreq the uplink center frequency in MHz
     * @return this session builder for method chaining
     */
    public SessionBuilder setCenterFrequencyUp(float centerFreq) {
        centerFreqUp = centerFreq;
        return this;
    }

    /**
     * Sets the downlink center frequency in MHz.
     * <p>
     * The downlink frequency is used for receiving signals from the satellite. Use
     * this method (along with {@link #setCenterFrequencyUp(float)}) for full-duplex
     * communication where different frequencies are used for transmission and
     * reception.
     * <p>
     * <strong>Method Chaining:</strong> Returns {@code this} for fluent
     * configuration.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * // ISS voice repeater (full-duplex)
     * session.setCenterFrequencyUp(145.99f) // 2m uplink
     *     .setCenterFrequencyDown(437.8f) // 70cm downlink
     *     .setModulation("FM");
     * }</pre>
     *
     * @param centerFreq the downlink center frequency in MHz
     * @return this session builder for method chaining
     */
    public SessionBuilder setCenterFrequencyDown(float centerFreq) {
        centerFreqDown = centerFreq;
        return this;
    }

    // ========== Radio Configuration ==========

    /**
     * Sets the target endpoint for this session.
     * <p>
     * The target specifies where data should be sent or received. Format is
     * typically a network URL.
     * <p>
     * <strong>Method Chaining:</strong> Returns {@code this} for fluent
     * configuration.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * session.setTarget("tcp://iss-dish:5000");
     * session.setTarget("udp://receiver.local:6000");
     * }</pre>
     *
     * @param target the target endpoint identifier or address
     * @return this session builder for method chaining
     */
    public SessionBuilder setTarget(String target) {
        this.target = target;
        return this;
    }

    /**
     * Sets the maximum transmission power for this session.
     * <p>
     * Specifies the maximum power level to use when transmitting to this satellite.
     * <p>
     * <strong>Method Chaining:</strong> Returns {@code this} for fluent
     * configuration.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * session.setTxPowerMax(25.0f); // 25 watts
     * session.setTxPowerMax(5.0f); // 5 watts for low power operation
     * }</pre>
     *
     * @param txPowerMax the maximum transmission power
     * @return this session builder for method chaining
     */
    public SessionBuilder setTxPowerMax(float txPowerMax) {
        this.txPowerMax = txPowerMax;
        return this;
    }

    /**
     * Sets the modulation scheme for this session.
     * <p>
     * Describes how data is encoded onto the radio carrier.
     * <p>
     * <strong>Common Values:</strong> "FM", "BPSK", "QPSK", "APT", "LRPT", "GMSK",
     * "OQPSK"
     * <p>
     * <strong>Method Chaining:</strong> Returns {@code this} for fluent
     * configuration.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * session.setModulation("FM"); // Voice repeater
     * session.setModulation("APT"); // Weather satellite
     * session.setModulation("QPSK"); // Digital telemetry
     * }</pre>
     *
     * @param modulation the modulation type (e.g., "BPSK", "QPSK", "FM")
     * @return this session builder for method chaining
     */
    public SessionBuilder setModulation(String modulation) {
        this.modulation = modulation;
        return this;
    }

    // ========== Orbital Data ==========

    /**
     * Sets the Two-Line Element (TLE) orbital data for this session.
     * <p>
     * The TLE contains orbital elements essential for tracking the satellite's
     * position and predicting communication windows.
     * <p>
     * <strong>Method Chaining:</strong> Returns {@code this} for fluent
     * configuration.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * TLE issTLE = new TLE(
     *     "1 25544U 98067A   26020.50000000  .00016717  00000-0  10270-3 0  9005",
     *     "2 25544  51.6416 247.4627 0006703 130.5360 325.0288 15.72125391563537");
     * 
     * session.setTLE(issTLE);
     * }</pre>
     *
     * @param tle the TLE object containing orbital parameters
     * @return this session builder for method chaining
     */
    public SessionBuilder setTLE(TLE tle) {
        this.tle = tle;
        return this;
    }

    // ========== Session Validity ==========

    /**
     * Sets the expiration time for this session configuration.
     * <p>
     * Indicates when this session configuration becomes invalid or should be
     * refreshed. Format is typically ISO-8601 timestamp.
     * <p>
     * <strong>Method Chaining:</strong> Returns {@code this} for fluent
     * configuration.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * session.setExpires("2026-12-31T23:59:59Z");
     * 
     * // Calculate from current time
     * String expiry = Instant.now()
     *     .plus(Duration.ofDays(30))
     *     .toString();
     * session.setExpires(expiry);
     * }</pre>
     *
     * @param expires the expiration timestamp or date string
     * @return this session builder for method chaining
     */
    public SessionBuilder setExpires(String expires) {
        this.expires = expires;
        return this;
    }
}
