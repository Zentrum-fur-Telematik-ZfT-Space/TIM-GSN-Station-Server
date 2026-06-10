/*
 * @(#)PacketData.java 1.1 2026/01/14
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
package data.packet;

import java.util.Objects;

import data.eventinterfaces.Extractable;

/**
 * Immutable data holder representing the serialized or transferable form of a
 * {@link Packet}.
 * <p>
 * {@code PacketData} contains no observable state and is intended to be used as
 * a snapshot, data transfer object (DTO), or persistence-friendly
 * representation of a packet. It serves as a simple, immutable container for
 * packet information that can be easily serialized, transmitted over a network,
 * or stored in a database.
 * <p>
 * <strong>Equality Semantics:</strong> Instances are considered equal based on
 * their {@code contents} field alone, rather than full structural equality.
 * This design choice reflects the domain model where packet identity is
 * determined by its content payload, not by metadata like session IDs or
 * timestamps.
 * <p>
 * <strong>Rationale for Content-Based Equality:</strong>
 * <ul>
 * <li>Allows duplicate detection based on actual message content</li>
 * <li>Enables deduplication in collections (e.g., {@code Set<PacketData>})</li>
 * <li>Simplifies comparison with {@link Packet} instances using the same
 * semantics</li>
 * <li>Reflects business logic where content uniquely identifies a packet</li>
 * </ul>
 * <p>
 * <strong>Important Implications:</strong> Two {@code PacketData} instances
 * with different session IDs, request IDs, timestamps, etc. will be considered
 * equal if they have the same {@code contents} value. This means collections
 * like {@code HashSet} or {@code HashMap} will treat them as duplicates.
 * <p>
 * <strong>Typical Usage:</strong>
 * 
 * <pre>{@code
 * // Create packet data
 * PacketData data = new PacketData(
 *     sessionId, requestId, sequenceId,
 *     new int[] { 1, 2, 3 }, // prerequisites
 *     "Hello, World!", // contents
 *     "2026-01-16T10:00:00",
 *     "2026-01-16T11:00:00",
 *     500L // wait 500ms
 * );
 * 
 * // Create packet from data
 * Packet packet = new Packet(session, data);
 * 
 * // Extract data snapshot
 * PacketData snapshot = packet.extractData();
 * 
 * // Compare packets by content
 * if (data.equals(snapshot)) {
 *     System.out.println("Same content!");
 * }
 * }</pre>
 * <p>
 * <strong>Thread Safety:</strong> This class is immutable (assuming the
 * {@code after} array is not modified externally) and therefore thread-safe.
 * Multiple threads can safely read from the same {@code PacketData} instance
 * without synchronization.
 *
 * @see Packet
 * @see PacketDataExtractable
 * @see Extractable
 * 
 * @version 1.1 14th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class PacketData {

    /**
     * Identifier of the session this packet belongs to.
     * <p>
     * This value links the packet to its parent session and is used for routing and
     * organization. It is set during construction and cannot be changed.
     */
    public final long sessionID;

    /**
     * Identifier of the request associated with this packet.
     * <p>
     * This value uniquely identifies the request or transaction this packet belongs
     * to within the session. It is set during construction and cannot be changed.
     */
    public final long requestID;

    /**
     * Sequence number of the packet within its session or request.
     * <p>
     * This determines the ordering of this packet relative to others. Lower
     * sequence numbers typically indicate packets that should be sent earlier.
     */
    public final int sequenceID;

    /**
     * Sequence IDs of packets that must precede this packet.
     * <p>
     * This array defines dependency constraints - packets with these sequence IDs
     * must be sent before this packet can be sent. An empty array indicates no
     * prerequisites.
     * <p>
     * <strong>Immutability:</strong> This array is defensively copied during
     * construction, ensuring that external modifications cannot affect this
     * instance. The array should be accessed via a getter that returns a copy to
     * maintain encapsulation.
     */
    private final int[] after;

    /**
     * Packet payload or contents.
     * <p>
     * This string contains the actual data or message carried by this packet.
     * <strong>This field is the sole determinant of equality.</strong> Two
     * {@code PacketData} instances with the same contents are considered equal,
     * regardless of other field values.
     */
    public final String contents;

    /**
     * Timestamp or date associated with this packet.
     * <p>
     * This field typically represents when the packet was created or when it should
     * be processed. The exact format and interpretation depend on the application.
     * May be {@code null} if not applicable.
     */
    public final String date;

    /**
     * Deadline before which this packet should be sent.
     * <p>
     * This field specifies a time constraint for packet transmission. Packets not
     * sent before this deadline may be considered expired or invalid. May be
     * {@code null} if no deadline applies.
     */
    public final String sendBefore;

    /**
     * Optional wait time before sending the packet (in milliseconds).
     * <p>
     * This value specifies a delay that should elapse before this packet is sent. A
     * value of 0 indicates no delay. Negative values should not be used but are not
     * explicitly validated.
     */
    public final long wait;

    /**
     * Creates a {@code PacketData} instance with no wait time.
     * <p>
     * This convenience constructor delegates to the full constructor with
     * {@code wait} set to 0, indicating the packet should be sent immediately with
     * no delay.
     * <p>
     * <strong>Defensive Copying:</strong> The {@code after} array is defensively
     * copied to ensure immutability. Modifications to the original array after
     * construction will not affect this instance.
     *
     * @param sessionID  the session identifier
     * @param requestID  the request identifier
     * @param sequenceID the packet sequence number
     * @param after      sequence IDs that must precede this packet (defensively
     *                   copied; must not be {@code null})
     * @param contents   packet contents (may be {@code null})
     * @param date       packet timestamp or date (may be {@code null})
     * @param sendBefore send-before constraint (may be {@code null})
     * @throws NullPointerException if {@code after} is {@code null}
     */
    public PacketData(long sessionID, long requestID, int sequenceID, int[] after, String contents,
        String date, String sendBefore) {
        this(sessionID, requestID, sequenceID, after, contents, date, sendBefore, 0);
    }

    /**
     * Creates a {@code PacketData} instance with all fields specified.
     * <p>
     * This is the primary constructor that initializes all packet data fields. The
     * {@code after} array is defensively copied to ensure immutability, preventing
     * external modifications from affecting this instance.
     * <p>
     * <strong>Field Requirements:</strong>
     * <ul>
     * <li>{@code sessionID}, {@code requestID}, {@code sequenceID} - any valid
     * long/int values</li>
     * <li>{@code after} - must not be {@code null}; may be empty array (defensively
     * copied)</li>
     * <li>{@code contents}, {@code date}, {@code sendBefore} - may be
     * {@code null}</li>
     * <li>{@code wait} - typically 0 or positive; negative values not
     * validated</li>
     * </ul>
     * <p>
     * <strong>Defensive Copying:</strong> The {@code after} array is cloned during
     * construction. This ensures that subsequent modifications to the original
     * array do not affect this immutable instance.
     *
     * @param sessionID  the session identifier
     * @param requestID  the request identifier
     * @param sequenceID the packet sequence number
     * @param after      sequence IDs that must precede this packet (defensively
     *                   copied; must not be {@code null})
     * @param contents   packet contents (may be {@code null})
     * @param date       packet timestamp or date (may be {@code null})
     * @param sendBefore send-before constraint (may be {@code null})
     * @param wait       wait time before sending in milliseconds (0 or positive
     *                   recommended)
     * @throws NullPointerException if {@code after} is {@code null}
     */
    public PacketData(long sessionID, long requestID, int sequenceID, int[] after, String contents,
        String date, String sendBefore, long wait) {
        this.sessionID = sessionID;
        this.requestID = requestID;
        this.sequenceID = sequenceID;
        this.after = after.clone(); // Defensive copy for immutability
        this.contents = contents;
        this.date = date;
        this.sendBefore = sendBefore;
        this.wait = wait;
    }

    /**
     * Returns a defensive copy of the prerequisite sequence IDs.
     * <p>
     * This method returns a copy of the internal {@code after} array to maintain
     * immutability and encapsulation. Modifications to the returned array will not
     * affect this {@code PacketData} instance.
     * <p>
     * <strong>Performance Note:</strong> This method creates a new array on each
     * call. If you need to access the array multiple times, consider caching the
     * result in a local variable.
     *
     * @return a copy of the prerequisite sequence IDs array, never {@code null};
     *         may be empty if this packet has no prerequisites
     */
    public int[] getAfter() { return after.clone(); }

    /**
     * Compares two {@code PacketData} instances by their {@code contents} field.
     * <p>
     * This static utility method provides polymorphic equality checking across
     * different packet representations. Only the {@code contents} field is
     * compared; all other fields are ignored.
     * <p>
     * <strong>Null Handling:</strong> Two packets with {@code null} contents are
     * considered equal. A packet with {@code null} contents is not equal to one
     * with non-null contents.
     *
     * @param data1 the first packet data; may be {@code null}
     * @param data2 the second packet data; may be {@code null}
     * @return {@code true} if both have equal {@code contents} values (or both are
     *         {@code null}); {@code false} otherwise
     */
    public static boolean equals(PacketData data1, PacketData data2) {
        return Objects.equals(data1.contents, data2.contents);
    }

    /**
     * Compares two {@link Packet} instances by their {@code contents} value.
     * <p>
     * This static utility method extracts the contents from both packets and
     * compares them. Only the {@code contents} field is compared; all other fields
     * are ignored.
     *
     * @param data1 the first packet; may be {@code null}
     * @param data2 the second packet; may be {@code null}
     * @return {@code true} if both have equal {@code contents} values;
     *         {@code false} otherwise
     * @throws NullPointerException if either packet is {@code null} (when accessing
     *                              {@code getContents()})
     */
    public static boolean equals(Packet data1, Packet data2) {
        return Objects.equals(
            data1.getContents().get(),
            data2.getContents().get());
    }

    /**
     * Compares a {@link Packet} and a {@code PacketData} instance by their
     * {@code contents} value.
     * <p>
     * This static utility method enables polymorphic equality checking between the
     * runtime {@link Packet} representation and the data transfer object
     * representation. Only the {@code contents} field is compared.
     *
     * @param data1 the packet; may be {@code null}
     * @param data2 the packet data; may be {@code null}
     * @return {@code true} if both have equal {@code contents} values;
     *         {@code false} otherwise
     * @throws NullPointerException if {@code data1} is {@code null} (when accessing
     *                              {@code getContents()})
     */
    public static boolean equals(Packet data1, PacketData data2) {
        return Objects.equals(
            data1.getContents().get(),
            data2.contents);
    }

    /**
     * Indicates whether some other object is equal to this one.
     * <p>
     * Equality is defined by {@code contents} equivalence alone. Two packet data
     * instances are considered equal if and only if they have the same contents,
     * regardless of session IDs, request IDs, timestamps, or any other fields.
     * <p>
     * This method supports polymorphic comparison with both {@link Packet} and
     * {@code PacketData} instances, allowing flexible equality checks across
     * different packet representations.
     * <p>
     * <strong>Important:</strong> This content-based equality means that two
     * packets with completely different metadata (session ID, request ID,
     * timestamps, etc.) will be considered equal if they have the same content
     * string. This affects behavior in collections:
     * 
     * <pre>{@code
     * Set<PacketData> packets = new HashSet<>();
     * packets.add(new PacketData(1, 1, 0, new int[] {}, "hello", null, null, 0));
     * packets.add(new PacketData(2, 2, 5, new int[] { 1 }, "hello", "now", "later", 1000));
     * // Set contains only 1 element - both have content "hello"
     * }</pre>
     *
     * @param o the object to compare with; may be {@code null}
     * @return {@code true} if the objects represent equivalent packet contents,
     *         {@code false} otherwise
     * @see #hashCode()
     * @see #equals(PacketData, PacketData)
     */
    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (o instanceof Packet packet)
            return equals(packet, this);
        if (o instanceof PacketData data)
            return equals(data, this);
        return false;
    }

    /**
     * Computes a hash code consistent with {@link #equals(Object)}.
     * <p>
     * Since equality is based solely on the {@code contents} field, the hash code
     * must also be based solely on contents to satisfy the
     * {@link Object#hashCode()} contract: equal objects must have equal hash codes.
     * <p>
     * <strong>Implementation:</strong> Uses {@link Objects#hash(Object...)} for
     * clean, reliable hashing.
     * <p>
     * 
     * @return a hash code value for this packet data; equal objects (same contents)
     *         produce the same hash code
     * @see #equals(Object)
     */
    @Override
    public int hashCode() { return Objects.hash(contents); }
}
