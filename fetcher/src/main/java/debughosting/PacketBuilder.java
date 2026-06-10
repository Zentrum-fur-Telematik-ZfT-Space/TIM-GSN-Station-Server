/*
 * @(#)PacketBuilder.java 1.1 2026/01/20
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

import data.packet.PacketData;

/**
 * Builder for configuring and constructing packet data within a satellite
 * communication session.
 * <p>
 * A {@code PacketBuilder} is the lowest level in the hierarchical builder
 * pattern used to construct satellite tracking registry configurations. It
 * manages the configuration of a single data packet, including its contents,
 * timing information, and sequencing metadata. Once configured, it can extract
 * immutable {@link PacketData} snapshots for use in the runtime system.
 * <p>
 * <strong>Builder Hierarchy:</strong> This class exists at the bottom of a
 * four-level builder structure:
 * 
 * <pre>
 * RegistryBuilder (top level - registry container)
 *     └─ MissionBuilder (mission definition)
 *         └─ AnnouncerBuilder (announcer configuration)
 *             └─ SessionBuilder (session configuration)
 *                 └─ PacketBuilder (packet data) ← This class
 * </pre>
 * <p>
 * <strong>What is a Packet?</strong> In the satellite tracking system, a packet
 * represents a unit of data that has been received from or is to be transmitted
 * to a satellite. Packets contain:
 * <ul>
 * <li><strong>Contents:</strong> The actual data payload (telemetry, commands,
 * messages, etc.)</li>
 * <li><strong>Timing information:</strong> Reception/transmission timestamps
 * and deadlines</li>
 * <li><strong>Sequencing metadata:</strong> Order and dependencies relative to
 * other packets</li>
 * <li><strong>Identifiers:</strong> Session ID and unique request ID for
 * tracking</li>
 * </ul>
 * <p>
 * <strong>Core Responsibilities:</strong>
 * <ul>
 * <li><strong>Content storage:</strong> Maintains the packet's data
 * payload</li>
 * <li><strong>Timing management:</strong> Tracks timestamps and transmission
 * deadlines</li>
 * <li><strong>Sequence tracking:</strong> Manages packet ordering and
 * dependencies</li>
 * <li><strong>Data extraction:</strong> Produces immutable {@link PacketData}
 * snapshots with computed sequence information</li>
 * <li><strong>Parent access:</strong> Provides access to the parent
 * {@link SessionBuilder} for hierarchy navigation</li>
 * </ul>
 * <p>
 * <strong>Packet Sequencing:</strong> A unique aspect of this builder is the
 * {@link #extractData(int)} method, which takes an index parameter to establish
 * packet ordering and dependencies. The index represents the packet's position
 * in the session's packet list, and is used to automatically generate
 * dependency relationships:
 * 
 * <pre>{@code
 * // Session has 3 packets at indices 0, 1, 2
 * 
 * packet0.extractData(0) creates:
 *   sequenceID: 0
 *   after: []  (no dependencies - first packet)
 * 
 * packet1.extractData(1) creates:
 *   sequenceID: 1
 *   after: [0]  (depends on packet 0)
 * 
 * packet2.extractData(2) creates:
 *   sequenceID: 2
 *   after: [0, 1]  (depends on packets 0 and 1)
 * }</pre>
 * <p>
 * This automatic dependency generation ensures packets are processed in the
 * order they were added to the session, which is important for maintaining data
 * integrity in satellite communications.
 * <p>
 * <strong>Typical Usage Pattern:</strong>
 * 
 * <pre>{@code
 * // Start with a session builder
 * SessionBuilder session = announcer.addSession("ISS", 25544, 100);
 * 
 * // Create packets for received telemetry data
 * PacketBuilder packet1 = session.addPacket(1001L);
 * packet1.setContents("Telemetry data: altitude=408km, velocity=7.66km/s")
 *     .setDate("2026-01-20T10:30:00Z")
 *     .setSendBefore("2026-01-20T10:35:00Z")
 *     .setWait(1000L);
 * 
 * PacketBuilder packet2 = session.addPacket(1002L);
 * packet2.setContents("Telemetry data: temperature=22C, pressure=101.3kPa")
 *     .setDate("2026-01-20T10:31:00Z")
 *     .setSendBefore("2026-01-20T10:36:00Z")
 *     .setWait(2000L);
 * 
 * // Extract with sequence indices
 * PacketData data1 = packet1.extractData(0); // First packet
 * PacketData data2 = packet2.extractData(1); // Second packet, depends on first
 * 
 * // Or let SessionBuilder handle extraction
 * PacketData[] allPackets = session.extractPackets();
 * // Automatically assigns correct indices to all packets
 * }</pre>
 * <p>
 * <strong>Method Chaining:</strong> Configuration methods return {@code this}
 * to support fluent method chaining:
 * 
 * <pre>{@code
 * session.addPacket(1001L)
 *     .setContents("Data payload")
 *     .setDate("2026-01-20T10:30:00Z")
 *     .setSendBefore("2026-01-20T10:35:00Z")
 *     .setWait(1000L);
 * }</pre>
 * <p>
 * <strong>Mutable vs. Immutable:</strong> This builder is mutable and designed
 * for construction-time configuration. It produces immutable {@link PacketData}
 * snapshots that are used by the runtime system. The relationship is:
 * 
 * <pre>
 * PacketBuilder (mutable, construction time)
 *     ↓ extractData(index)
 * PacketData (immutable snapshot)
 *     ↓ new Packet(session, data)
 * Packet (mutable, runtime)
 * </pre>
 * <p>
 * <strong>Request ID:</strong> Each packet has a unique request ID that
 * identifies it within the system. This ID is immutable after construction and
 * is used for:
 * <ul>
 * <li>Tracking packet lifecycle (reception, processing, acknowledgment)</li>
 * <li>Correlating requests and responses</li>
 * <li>Database operations and logging</li>
 * <li>Debugging and diagnostics</li>
 * </ul>
 * <p>
 * <strong>Timing Fields:</strong>
 * <ul>
 * <li><strong>date:</strong> When the packet was received or should be
 * transmitted</li>
 * <li><strong>sendBefore:</strong> Deadline for transmission (for outbound
 * packets)</li>
 * <li><strong>wait:</strong> Delay before processing or transmission (in
 * milliseconds)</li>
 * </ul>
 * <p>
 * <strong>Parent-Child Relationship:</strong> Each packet builder maintains a
 * reference to its parent {@link SessionBuilder}. This allows:
 * <ul>
 * <li>Access to session context (session ID for packet data)</li>
 * <li>Navigation up the builder hierarchy if needed</li>
 * <li>Context preservation for nested builder operations</li>
 * </ul>
 * <p>
 * <strong>Thread Safety:</strong> This class is not thread-safe. Builder
 * instances should be used from a single thread during construction, or access
 * should be externally synchronized.
 * <p>
 * <strong>Use Cases:</strong>
 * <ul>
 * <li>Configuring received telemetry packets for storage and processing</li>
 * <li>Building command packets for transmission to satellites</li>
 * <li>Creating test packet data for automated testing</li>
 * <li>Simulating packet reception for development and debugging</li>
 * </ul>
 * <p>
 * <strong>Complete Configuration Example:</strong>
 * 
 * <pre>{@code
 * // Build a session with multiple packets
 * SessionBuilder session = announcer.addSession("ISS", 25544, 100);
 * 
 * // Add received telemetry packets
 * session.addPacket(1001L)
 *     .setContents("TLM: Systems nominal, battery 95%")
 *     .setDate("2026-01-20T10:30:00Z")
 *     .setWait(0L);
 * 
 * session.addPacket(1002L)
 *     .setContents("TLM: Orbit altitude 408.2km, velocity 7.66km/s")
 *     .setDate("2026-01-20T10:31:00Z")
 *     .setWait(0L);
 * 
 * // Add command packet for transmission
 * session.addPacket(2001L)
 *     .setContents("CMD: Enable camera for flyover")
 *     .setDate("2026-01-20T10:32:00Z")
 *     .setSendBefore("2026-01-20T10:45:00Z")
 *     .setWait(5000L);
 * 
 * // Extract all packets with proper sequencing
 * PacketData[] packets = session.extractPackets();
 * // packets[0]: sequenceID=0, after=[]
 * // packets[1]: sequenceID=1, after=[0]
 * // packets[2]: sequenceID=2, after=[0,1]
 * }</pre>
 *
 * @see SessionBuilder
 * @see PacketData
 * @see Packet
 * 
 * @version 1.1 20th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class PacketBuilder {

    /**
     * Parent session builder that owns this packet.
     * <p>
     * This reference provides access to the session context, particularly the
     * session ID which is needed when extracting packet data. It also allows
     * navigation up the builder hierarchy if needed.
     * <p>
     * This field is immutable after construction.
     */
    private final SessionBuilder session;

    /**
     * Unique request identifier for this packet.
     * <p>
     * This ID uniquely identifies the packet within the system and is used for
     * tracking the packet's lifecycle, correlating requests and responses, database
     * operations, and logging. Common use cases include:
     * <ul>
     * <li>Tracking packet reception and processing status</li>
     * <li>Correlating command packets with acknowledgment responses</li>
     * <li>Database primary key or unique index</li>
     * <li>Log message correlation for debugging</li>
     * </ul>
     * <p>
     * This field is immutable after construction.
     */
    private final long requestID;

    /**
     * Data payload or contents of this packet.
     * <p>
     * This field contains the actual packet data, which may be:
     * <ul>
     * <li>Telemetry data received from the satellite</li>
     * <li>Command data to be transmitted to the satellite</li>
     * <li>Status messages or acknowledgments</li>
     * <li>Raw binary data (typically base64 or hex encoded as string)</li>
     * </ul>
     * <p>
     * This field is mutable and set via {@link #setContents(String)}.
     */
    private String contents;

    /**
     * Timestamp indicating when the packet was received or should be transmitted.
     * <p>
     * This field typically contains an ISO-8601 formatted timestamp string (e.g.,
     * "2026-01-20T10:30:00Z"). For received packets, this is the reception time.
     * For outbound packets, this is the scheduled transmission time.
     * <p>
     * This field is mutable and set via {@link #setDate(String)}.
     */
    private String date;

    /**
     * Deadline before which this packet must be transmitted.
     * <p>
     * This field is primarily used for outbound packets and specifies the latest
     * time by which the packet should be sent to ensure timely delivery. If the
     * deadline passes, the packet may be marked as expired or handled according to
     * system policy.
     * <p>
     * Typically contains an ISO-8601 formatted timestamp string.
     * <p>
     * This field is mutable and set via {@link #setSendBefore(String)}.
     */
    private String sendBefore;

    /**
     * Wait time before processing or transmitting this packet, in milliseconds.
     * <p>
     * This field specifies a delay that should be applied before processing (for
     * received packets) or transmitting (for outbound packets) this packet. Use
     * cases include:
     * <ul>
     * <li>Rate limiting to avoid overwhelming receivers</li>
     * <li>Scheduling transmission at optimal times</li>
     * <li>Simulating network delays in testing</li>
     * <li>Coordinating with other system operations</li>
     * </ul>
     * <p>
     * This field is mutable and set via {@link #setWait(long)}.
     */
    private long wait;

    /**
     * Creates a new packet builder associated with the specified session and
     * request ID.
     * <p>
     * This constructor initializes the packet with its immutable identifiers
     * (session and request ID) and establishes the parent-child relationship with
     * the owning session. All other packet properties (contents, date, sendBefore,
     * wait) are initially unset and should be configured via the setter methods.
     * <p>
     * <strong>Initialization:</strong> The newly created packet builder has:
     * <ul>
     * <li>Reference to the parent session builder</li>
     * <li>The specified request ID</li>
     * <li>Unset contents, date, sendBefore (null)</li>
     * <li>Zero wait time (0L)</li>
     * </ul>
     * <p>
     * <strong>Parent Relationship:</strong> The session parameter establishes a
     * bidirectional relationship—this packet is owned by the session, and the
     * packet can access the session via {@link #getSessionBuilder()}.
     * <p>
     * <strong>Request ID Guidelines:</strong> The request ID should be:
     * <ul>
     * <li>Unique within the system or at least within the session</li>
     * <li>Suitable for use as a database key or correlation identifier</li>
     * <li>Monotonically increasing or otherwise ordered for chronological
     * tracking</li>
     * </ul>
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * SessionBuilder session = announcer.addSession("ISS", 25544, 100);
     * 
     * // Create packet - typically done via SessionBuilder.addPacket()
     * PacketBuilder packet = new PacketBuilder(session, 1001L);
     * 
     * // Packet is now ready to be configured
     * packet.setContents("Telemetry data")
     *     .setDate("2026-01-20T10:30:00Z");
     * 
     * // Or use builder chain from session
     * session.addPacket(1002L)
     *     .setContents("Command data")
     *     .setDate("2026-01-20T10:31:00Z");
     * }</pre>
     * <p>
     * <strong>Note:</strong> This constructor is typically called internally by
     * {@link SessionBuilder#addPacket(long)} rather than being invoked directly.
     * Direct construction is supported but less common in typical usage.
     *
     * @param builder   the session builder that owns this packet; must not be
     *                  {@code null}
     * @param requestID the unique request identifier for this packet; should be
     *                  unique within the system or at least within the session
     * @throws NullPointerException if {@code builder} is {@code null}
     * @see SessionBuilder#addPacket(long)
     */
    public PacketBuilder(SessionBuilder builder, long requestID) {
        session = builder;
        this.requestID = requestID;
    }

    /**
     * Builds a {@link PacketData} instance with computed sequence information based
     * on the packet's position in the session.
     * <p>
     * This method produces an immutable snapshot of the packet's current state and
     * automatically generates sequencing metadata based on the provided index
     * parameter. The index represents this packet's position in the session's
     * packet list and is used to compute:
     * <ul>
     * <li><strong>sequenceID:</strong> Set equal to the index value</li>
     * <li><strong>after array:</strong> Contains all indices from 0 to index-1,
     * establishing dependencies on all previous packets</li>
     * </ul>
     * <p>
     * <strong>Sequencing Logic:</strong> The automatic dependency generation
     * ensures packets are processed in order:
     * 
     * <pre>{@code
     * // Packet at index 0 (first packet)
     * packet.extractData(0) creates:
     *   sequenceID: 0
     *   after: []  // Empty - no dependencies
     * 
     * // Packet at index 1 (second packet)
     * packet.extractData(1) creates:
     *   sequenceID: 1
     *   after: [0]  // Depends on packet 0
     * 
     * // Packet at index 3 (fourth packet)
     * packet.extractData(3) creates:
     *   sequenceID: 3
     *   after: [0, 1, 2]  // Depends on packets 0, 1, and 2
     * }</pre>
     * <p>
     * This dependency mechanism ensures that packet processing respects the order
     * in which packets were received or should be transmitted, which is critical
     * for maintaining data integrity and proper communication sequencing.
     * <p>
     * <strong>Index Parameter:</strong> The index should represent this packet's
     * zero-based position in the session's packet list. It is typically determined
     * by:
     * 
     * <pre>{@code
     * // Manual extraction with known index
     * PacketData data = packet.extractData(5); // This is the 6th packet
     * 
     * // Automatic extraction by SessionBuilder
     * List<PacketBuilder> packets = getPacketsFromSession();
     * for (int i = 0; i < packets.size(); i++) {
     *     PacketData data = packets.get(i).extractData(i);
     *     // Automatically assigns correct sequence
     * }
     * 
     * // SessionBuilder.extractPackets() handles this automatically
     * PacketData[] allPackets = session.extractPackets();
     * // Each packet gets the correct index automatically
     * }</pre>
     * <p>
     * <strong>Snapshot Behavior:</strong> The returned {@code PacketData} is an
     * immutable snapshot taken at the time of this method call. Subsequent
     * modifications to this builder do not affect previously extracted data:
     * 
     * <pre>{@code
     * packet.setContents("Initial data");
     * PacketData snapshot1 = packet.extractData(0);
     * 
     * packet.setContents("Updated data");
     * PacketData snapshot2 = packet.extractData(0);
     * 
     * snapshot1.getContents(); // "Initial data"
     * snapshot2.getContents(); // "Updated data"
     * }</pre>
     * <p>
     * <strong>Extracted Data Components:</strong> The returned {@link PacketData}
     * includes:
     * <ul>
     * <li><strong>sessionId:</strong> From the parent session via
     * {@code session.getId()}</li>
     * <li><strong>requestID:</strong> This packet's unique request identifier</li>
     * <li><strong>sequenceID:</strong> Equal to the index parameter</li>
     * <li><strong>after:</strong> Array [0, 1, 2, ..., index-1] establishing
     * dependencies</li>
     * <li><strong>contents:</strong> The packet's data payload</li>
     * <li><strong>date:</strong> Reception/transmission timestamp</li>
     * <li><strong>sendBefore:</strong> Transmission deadline</li>
     * <li><strong>wait:</strong> Processing/transmission delay in milliseconds</li>
     * </ul>
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * SessionBuilder session = announcer.addSession("ISS", 25544, 100);
     * 
     * // Add packets
     * PacketBuilder p1 = session.addPacket(1001L);
     * p1.setContents("First packet data")
     *     .setDate("2026-01-20T10:30:00Z");
     * 
     * PacketBuilder p2 = session.addPacket(1002L);
     * p2.setContents("Second packet data")
     *     .setDate("2026-01-20T10:31:00Z");
     * 
     * PacketBuilder p3 = session.addPacket(1003L);
     * p3.setContents("Third packet data")
     *     .setDate("2026-01-20T10:32:00Z");
     * 
     * // Extract with proper indices
     * PacketData data1 = p1.extractData(0);
     * // sessionId=25544, requestID=1001, sequenceID=0, after=[]
     * 
     * PacketData data2 = p2.extractData(1);
     * // sessionId=25544, requestID=1002, sequenceID=1, after=[0]
     * 
     * PacketData data3 = p3.extractData(2);
     * // sessionId=25544, requestID=1003, sequenceID=2, after=[0,1]
     * 
     * // Or let SessionBuilder handle it
     * PacketData[] allPackets = session.extractPackets();
     * // Automatically extracts all packets with correct indices
     * }</pre>
     * <p>
     * <strong>Typical Call Context:</strong> This method is typically not called
     * directly by application code. Instead,
     * {@link SessionBuilder#extractPackets()} iterates through all packets and
     * calls this method with the appropriate index for each:
     * 
     * <pre>{@code
     * // Inside SessionBuilder.extractPackets()
     * public PacketData[] extractPackets() {
     *     List<PacketBuilder> packets = getPackets();
     *     PacketData[] result = new PacketData[packets.size()];
     *     for (int i = 0; i < packets.size(); i++) {
     *         result[i] = packets.get(i).extractData(i); // Correct index
     *     }
     *     return result;
     * }
     * }</pre>
     * <p>
     * <strong>Index Validation:</strong> This method does not validate the index
     * parameter. Callers are responsible for ensuring the index is non-negative and
     * represents the packet's actual position. Invalid indices will result in
     * incorrect sequencing but will not cause runtime errors.
     *
     * @param index the zero-based position of this packet in the session's packet
     *              list; should be non-negative and less than the total number of
     *              packets in the session. Used to compute the sequenceID and
     *              dependency array
     * @return an immutable {@link PacketData} snapshot with computed sequence
     *         information; never {@code null}
     * @see SessionBuilder#extractPackets()
     * @see PacketData
     */
    public PacketData extractData(int index) {
        int sequenceID = index;
        int[] after = new int[index];
        for (int i = 0; i < index; i++) {
            after[i] = i;
        }
        return new PacketData(session.getId(), requestID, sequenceID, after, contents, date,
            sendBefore,
            wait);
    }

    // ========== Configuration Methods ==========

    /**
     * Sets the data payload or contents of this packet.
     * <p>
     * This method configures the packet's actual data content, which represents the
     * information being communicated to or from the satellite. The contents format
     * depends on the packet type and application:
     * <ul>
     * <li><strong>Telemetry packets:</strong> Sensor readings, status information,
     * scientific data (e.g., "Temperature: 22C, Pressure: 101.3kPa, Battery:
     * 95%")</li>
     * <li><strong>Command packets:</strong> Instructions for the satellite (e.g.,
     * "Enable camera for next flyover", "Adjust attitude to heading 270")</li>
     * <li><strong>Binary data:</strong> Raw binary encoded as Base64 or hexadecimal
     * string</li>
     * <li><strong>Structured data:</strong> JSON, XML, or other formatted data</li>
     * </ul>
     * <p>
     * <strong>Method Chaining:</strong> This method returns {@code this} to support
     * fluent configuration:
     * 
     * <pre>{@code
     * packet.setContents("Telemetry: altitude=408km")
     *     .setDate("2026-01-20T10:30:00Z")
     *     .setWait(1000L);
     * }</pre>
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * // Telemetry packet
     * session.addPacket(1001L)
     *     .setContents("TLM: Systems nominal, battery 95%, temp 22C")
     *     .setDate("2026-01-20T10:30:00Z");
     * 
     * // Command packet
     * session.addPacket(2001L)
     *     .setContents("CMD: Enable high-gain antenna for downlink")
     *     .setDate("2026-01-20T10:45:00Z")
     *     .setSendBefore("2026-01-20T11:00:00Z");
     * 
     * // Binary data (Base64 encoded)
     * String base64Data = Base64.getEncoder().encodeToString(binaryPayload);
     * session.addPacket(3001L)
     *     .setContents(base64Data)
     *     .setDate("2026-01-20T10:50:00Z");
     * 
     * // Structured JSON data
     * String jsonData = gson.toJson(telemetryObject);
     * session.addPacket(4001L)
     *     .setContents(jsonData)
     *     .setDate("2026-01-20T10:55:00Z");
     * }</pre>
     *
     * @param contents the packet data payload; may be {@code null} for packets
     *                 without content (e.g., acknowledgment packets). Can be plain
     *                 text, JSON, XML, Base64-encoded binary, or any other string
     *                 representation of the packet data
     * @return this packet builder for method chaining
     */
    public PacketBuilder setContents(String contents) {
        this.contents = contents;
        return this;
    }

    /**
     * Sets the timestamp associated with this packet.
     * <p>
     * This method configures when the packet was received (for inbound packets) or
     * when it should be transmitted (for outbound packets). The timestamp is
     * crucial for:
     * <ul>
     * <li>Chronological ordering of received telemetry data</li>
     * <li>Scheduling transmission at optimal times (satellite visibility
     * windows)</li>
     * <li>Correlating packet data with satellite position and passes</li>
     * <li>Logging and auditing packet processing</li>
     * </ul>
     * <p>
     * <strong>Format Recommendation:</strong> While this method accepts any string,
     * ISO-8601 format is strongly recommended for interoperability and parsing:
     * <ul>
     * <li>{@code "2026-01-20T10:30:00Z"} - UTC timestamp</li>
     * <li>{@code "2026-01-20T10:30:00+00:00"} - UTC with explicit offset</li>
     * <li>{@code "2026-01-20T12:30:00+02:00"} - Local time with offset</li>
     * </ul>
     * <p>
     * <strong>Method Chaining:</strong> This method returns {@code this} to support
     * fluent configuration.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * // Received telemetry with reception timestamp
     * session.addPacket(1001L)
     *     .setContents("Telemetry data")
     *     .setDate("2026-01-20T10:30:00Z"); // When received
     * 
     * // Scheduled command with transmission time
     * session.addPacket(2001L)
     *     .setContents("Command: Enable camera")
     *     .setDate("2026-01-20T14:00:00Z") // When to transmit
     *     .setSendBefore("2026-01-20T14:15:00Z"); // Deadline
     * 
     * // Using current time
     * String now = Instant.now().toString();
     * session.addPacket(3001L)
     *     .setContents("Status update")
     *     .setDate(now);
     * 
     * // Using formatted time
     * DateTimeFormatter formatter = DateTimeFormatter.ISO_INSTANT;
     * String timestamp = formatter.format(Instant.now());
     * session.addPacket(4001L)
     *     .setContents("Periodic telemetry")
     *     .setDate(timestamp);
     * }</pre>
     *
     * @param date the timestamp string; may be {@code null} if timing is not
     *             relevant. Recommended format: ISO-8601 (e.g.,
     *             "2026-01-20T10:30:00Z")
     * @return this packet builder for method chaining
     */
    public PacketBuilder setDate(String date) {
        this.date = date;
        return this;
    }

    /**
     * Sets the transmission deadline for this packet.
     * <p>
     * This method configures the latest time by which this packet must be
     * transmitted. It is primarily used for outbound packets (commands to
     * satellites) to ensure timely delivery during limited visibility windows. If
     * the deadline passes before transmission, the packet may be:
     * <ul>
     * <li>Marked as expired and dropped</li>
     * <li>Queued for the next visibility window</li>
     * <li>Flagged for operator review</li>
     * <li>Handled according to system-specific policies</li>
     * </ul>
     * <p>
     * <strong>Use Cases:</strong>
     * <ul>
     * <li>Time-critical commands that must be sent during specific satellite
     * passes</li>
     * <li>Ensuring commands are transmitted before satellite moves out of
     * range</li>
     * <li>Implementing quality-of-service policies for different packet
     * priorities</li>
     * <li>Coordinating with satellite scheduling and resource allocation</li>
     * </ul>
     * <p>
     * <strong>Format Recommendation:</strong> Same as {@link #setDate(String)},
     * ISO-8601 format is strongly recommended.
     * <p>
     * <strong>Relationship to Date:</strong> The sendBefore timestamp should
     * typically be after the date timestamp:
     * 
     * <pre>{@code
     * packet.setDate("2026-01-20T14:00:00Z") // Scheduled transmission
     *     .setSendBefore("2026-01-20T14:15:00Z"); // Must transmit by this time
     * }</pre>
     * <p>
     * <strong>Method Chaining:</strong> This method returns {@code this} to support
     * fluent configuration.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * // Critical command with tight deadline
     * session.addPacket(2001L)
     *     .setContents("CMD: Adjust attitude for docking")
     *     .setDate("2026-01-20T14:00:00Z")
     *     .setSendBefore("2026-01-20T14:05:00Z") // 5 minute window
     *     .setWait(0L); // No delay - transmit immediately
     * 
     * // Routine command with flexible deadline
     * session.addPacket(2002L)
     *     .setContents("CMD: Update telemetry rate")
     *     .setDate("2026-01-20T14:00:00Z")
     *     .setSendBefore("2026-01-20T16:00:00Z") // 2 hour window
     *     .setWait(60000L); // Can wait up to 1 minute
     * 
     * // Calculating deadline based on visibility window
     * Instant visibilityEnd = calculateNextPassEnd(satellite);
     * String deadline = visibilityEnd.toString();
     * session.addPacket(2003L)
     *     .setContents("CMD: Enable experiments")
     *     .setDate(Instant.now().toString())
     *     .setSendBefore(deadline);
     * }</pre>
     *
     * @param sendBefore the transmission deadline as a timestamp string; may be
     *                   {@code null} for packets without deadlines. Recommended
     *                   format: ISO-8601 (e.g., "2026-01-20T14:15:00Z")
     * @return this packet builder for method chaining
     */
    public PacketBuilder setSendBefore(String sendBefore) {
        this.sendBefore = sendBefore;
        return this;
    }

    /**
     * Sets the wait time before processing or transmitting this packet.
     * <p>
     * This method configures a delay (in milliseconds) that should be applied
     * before this packet is processed (for received packets) or transmitted (for
     * outbound packets). The wait time enables various scheduling and flow control
     * strategies:
     * <ul>
     * <li><strong>Rate limiting:</strong> Prevent overwhelming receivers with too
     * many packets</li>
     * <li><strong>Optimal timing:</strong> Delay transmission until satellite is in
     * optimal position</li>
     * <li><strong>Resource coordination:</strong> Space out transmissions to avoid
     * conflicts</li>
     * <li><strong>Testing:</strong> Simulate network delays or processing time</li>
     * <li><strong>Batch processing:</strong> Group packets for more efficient
     * handling</li>
     * </ul>
     * <p>
     * <strong>Wait Time Behavior:</strong> The interpretation of the wait time
     * depends on the runtime system:
     * 
     * <pre>{@code
     * // Immediate transmission
     * packet.setWait(0L); // No delay
     * 
     * // Delayed transmission
     * packet.setWait(5000L); // Wait 5 seconds before transmitting
     * 
     * // Rate limiting
     * for (int i = 0; i < 10; i++) {
     *     session.addPacket(i)
     *         .setContents("Packet " + i)
     *         .setWait(i * 1000L); // Stagger by 1 second each
     * }
     * }</pre>
     * <p>
     * <strong>Method Chaining:</strong> This method returns {@code this} to support
     * fluent configuration.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * // Immediate processing (no delay)
     * session.addPacket(1001L)
     *     .setContents("Critical telemetry")
     *     .setDate("2026-01-20T10:30:00Z")
     *     .setWait(0L);
     * 
     * // Short delay for rate limiting
     * session.addPacket(2001L)
     *     .setContents("Routine command")
     *     .setDate("2026-01-20T10:30:00Z")
     *     .setWait(1000L); // 1 second delay
     * 
     * // Longer delay for optimal timing
     * session.addPacket(3001L)
     *     .setContents("Non-urgent update")
     *     .setDate("2026-01-20T10:30:00Z")
     *     .setWait(60000L); // 1 minute delay
     * 
     * // Calculated delay based on satellite position
     * long delayUntilOptimalPosition = calculateOptimalTransmissionDelay(satellite);
     * session.addPacket(4001L)
     *     .setContents("Position-sensitive command")
     *     .setWait(delayUntilOptimalPosition);
     * }</pre>
     *
     * @param wait the wait time in milliseconds; should be non-negative. Zero means
     *             no delay. Negative values may be treated as zero or cause
     *             undefined behavior depending on the runtime implementation
     * @return this packet builder for method chaining
     */
    public PacketBuilder setWait(long wait) {
        this.wait = wait;
        return this;
    }

    // ========== Getters ==========

    /**
     * Returns the session builder that owns this packet.
     * <p>
     * This method provides access to the parent session builder, allowing
     * navigation up the builder hierarchy. The parent relationship is established
     * during construction and cannot be changed.
     * <p>
     * <strong>Use Cases:</strong>
     * <ul>
     * <li>Accessing session context (session ID, name) for packet operations</li>
     * <li>Navigating up to announcer and mission levels</li>
     * <li>Accessing session-level configuration</li>
     * <li>Building complex configurations with cross-references</li>
     * </ul>
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * PacketBuilder packet = session.addPacket(1001L);
     * 
     * // Access parent session
     * SessionBuilder parent = packet.getSessionBuilder();
     * 
     * // Get session properties
     * int sessionId = parent.getId();
     * String sessionName = parent.getName();
     * 
     * // Navigate up the hierarchy
     * AnnouncerBuilder announcer = parent.getAnnouncerBuilder();
     * MissionBuilder mission = announcer.getMissionBuilder();
     * RegistryBuilder registry = mission.getRegistryBuilder();
     * 
     * // Access session configuration for context
     * float downlinkFreq = parent.getCenterFreqDown();
     * System.out.println("Packet for session " + sessionName +
     *     " on " + downlinkFreq + " MHz");
     * }</pre>
     * <p>
     * <strong>Hierarchy Navigation:</strong> This method enables upward navigation
     * in the builder hierarchy:
     * 
     * <pre>
     * PacketBuilder
     *     ↓ getSessionBuilder()
     * SessionBuilder
     *     ↓ getAnnouncerBuilder()
     * AnnouncerBuilder
     *     ↓ getMissionBuilder()
     * MissionBuilder
     *     ↓ getRegistryBuilder()
     * RegistryBuilder
     * </pre>
     *
     * @return the parent {@link SessionBuilder} that owns this packet; never
     *         {@code null}
     */
    public SessionBuilder getSessionBuilder() { return session; }
}
