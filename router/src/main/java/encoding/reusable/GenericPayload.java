/*
 * @(#)GenericPayload.java 1.1 2026/02/03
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
package encoding.reusable;

import encoding.Pointer;
import encoding.ax25.AX25Simplified;
import encoding.kiss.KISSFraming;

/**
 * Interface for objects that can be encoded to and decoded from byte arrays.
 * <p>
 * This interface defines a generic contract for protocol layers and data
 * structures that need bidirectional conversion between Java objects and wire
 * format (byte arrays). It enables a compositional approach to protocol
 * implementation where different layers can be stacked and nested within each
 * other.
 * <p>
 * <strong>Key Design Pattern:</strong>
 * <p>
 * GenericPayload supports protocol layering by allowing implementations to
 * contain other GenericPayload instances. For example:
 * <ul>
 * <li><strong>KISSFraming</strong> contains an <strong>AX25Simplified</strong>
 * payload</li>
 * <li><strong>AX25Simplified</strong> contains a <strong>BytePayload</strong>
 * (raw data)</li>
 * </ul>
 * This creates a protocol stack: {@code KISS -> AX.25 -> Raw Data}
 * <p>
 * <strong>Common Implementations:</strong>
 * <ul>
 * <li><strong>{@link BytePayload}:</strong> Raw byte container without
 * interpretation</li>
 * <li><strong>{@link AX25Simplified}:</strong> Amateur radio packet protocol
 * frames</li>
 * <li><strong>Custom telemetry formats:</strong> Application-specific data
 * structures</li>
 * </ul>
 * <p>
 * <strong>Thread Safety:</strong> Implementations are not required to be
 * thread-safe unless explicitly documented. External synchronization should be
 * used when accessing instances from multiple threads.
 *
 * @see BytePayload
 * @see AX25Simplified
 * @see KISSFraming
 * @see Pointer
 * 
 * @version 1.1 3rd Feb 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public interface GenericPayload {

    /**
     * Encodes this payload into a byte array suitable for transmission.
     * <p>
     * Converts the current state of this object into wire format - a sequence of
     * bytes that can be transmitted over a network, stored to disk, or embedded
     * within another protocol layer. The encoding should be deterministic and
     * reversible via {@link #decode(byte[], Pointer)}.
     * <p>
     * For protocol implementations, this typically involves:
     * <ol>
     * <li>Serializing fields in the correct order</li>
     * <li>Applying proper byte ordering (endianness)</li>
     * <li>Encoding any nested GenericPayload objects</li>
     * <li>Adding checksums, length fields, or other metadata as required</li>
     * </ol>
     * <p>
     * The returned byte array represents only this payload's data, excluding any
     * framing or headers from enclosing protocol layers (those are added by the
     * enclosing layer).
     * 
     * @return byte array containing the encoded representation of this payload,
     *         ready for transmission or embedding in a higher-layer protocol; never
     *         {@code null} but may be empty for payloads with no data
     */
    public byte[] encode();

    /**
     * Decodes a byte array into this payload object, starting at the pointer's
     * position.
     * <p>
     * Parses wire format bytes into the internal state of this object. The pointer
     * tracks the current read position and is automatically advanced as bytes are
     * consumed during decoding. This design enables sequential decoding of layered
     * protocols where each layer processes its portion of the byte array.
     * <p>
     * Typical decoding process:
     * <ol>
     * <li>Read fields from the frame array starting at pointer's current
     * position</li>
     * <li>Advance the pointer for each byte consumed (via
     * {@link Pointer#consumeElement(byte[])})</li>
     * <li>Recursively decode any nested GenericPayload objects</li>
     * <li>Validate data integrity (checksums, bounds, etc.)</li>
     * </ol>
     * <p>
     * After successful decoding, the pointer will be positioned immediately after
     * the last byte consumed by this payload. This allows the next protocol layer
     * (if any) to continue decoding from the correct position.
     * <p>
     * <strong>State Modification:</strong> This method overwrites any existing
     * state in the object with the decoded data. Previously stored values are lost.
     * <p>
     * <strong>Error Handling:</strong> Implementations may throw runtime exceptions
     * (e.g., {@link IllegalArgumentException}, {@link IndexOutOfBoundsException})
     * if the data is malformed, truncated, or violates protocol constraints. The
     * pointer position after a failed decode is undefined.
     * 
     * @param frame   the complete byte array containing the encoded data; typically
     *                includes data for multiple protocol layers, not just this
     *                payload
     * @param pointer position tracker indicating where to start reading;
     *                automatically advanced as bytes are consumed during decoding
     * @throws IllegalArgumentException  if the data is malformed or violates
     *                                   protocol rules
     * @throws IndexOutOfBoundsException if the pointer advances beyond the frame
     *                                   boundaries (indicates truncated or
     *                                   corrupted data)
     */
    public void decode(byte[] frame, Pointer pointer);
}
