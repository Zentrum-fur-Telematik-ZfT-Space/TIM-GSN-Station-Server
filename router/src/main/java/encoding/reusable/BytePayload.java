/*
 * @(#)BytePayload.java 1.1 2026/02/03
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

/**
 * Simple payload implementation that stores and transmits raw byte data without
 * interpretation.
 * <p>
 * This class provides a generic container for arbitrary binary data within
 * protocol layers. Unlike specialized payload types that parse and interpret
 * their contents (e.g., parsing specific telemetry formats or command
 * structures), BytePayload treats all data as opaque bytes to be preserved and
 * transmitted as-is.
 * <p>
 * Common use cases:
 * <ul>
 * <li>Raw satellite telemetry that will be parsed later</li>
 * <li>Binary data of unknown format</li>
 * <li>Pass-through data that doesn't require interpretation at this protocol
 * layer</li>
 * <li>Testing and debugging protocol implementations with arbitrary data</li>
 * </ul>
 * <p>
 * This class is particularly useful when working with AX.25 frames where the
 * information field content varies or is application-specific. It acts as a
 * "catch-all" payload handler that preserves data integrity without imposing
 * structure.
 *
 * @see GenericPayload
 * @see AX25Simplified
 * 
 * @version 1.1 3rd Feb 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class BytePayload implements GenericPayload {

    private byte[] data;

    /**
     * Constructs an empty BytePayload with no data.
     * <p>
     * Data can be populated later via {@link #decode(byte[], Pointer)} or by
     * directly setting the internal byte array (if a setter were provided).
     */
    public BytePayload() {
        // Uses default, implicit constructor.
    }

    /**
     * Decodes (extracts) all remaining bytes from a frame into this payload.
     * <p>
     * This method copies all bytes from the current pointer position to the end of
     * the frame array into the internal data buffer. The pointer is advanced
     * through all consumed bytes, leaving it positioned at the end of the frame.
     * <p>
     * This is typically used as the final decoding step in a protocol stack, where
     * all higher-layer headers have been parsed and only the raw payload data
     * remains.
     * <p>
     * <strong>Example:</strong> When decoding an AX.25 frame:
     * <ol>
     * <li>Address fields are decoded (pointer advances 14 bytes)</li>
     * <li>Control field is decoded (pointer advances 1 byte)</li>
     * <li>PID field is decoded if present (pointer advances 1 byte)</li>
     * <li>BytePayload.decode() extracts all remaining bytes as raw data</li>
     * </ol>
     * 
     * @param frame   the complete frame byte array containing headers and payload
     * @param pointer position tracker indicating where payload data begins;
     *                advanced to the end of the frame during extraction
     */
    @Override
    public void decode(byte[] frame, Pointer pointer) {
        data = new byte[frame.length - pointer.getIndex()];

        for (int i = 0; pointer.getIndex() < frame.length; i++) {
            data[i] = pointer.consumeElement(frame);
        }
    }

    /**
     * Encodes (returns) the raw byte data for transmission.
     * <p>
     * Simply returns the stored byte array without any transformation or
     * formatting. This data will be appended to protocol headers (e.g., AX.25
     * address and control fields) by higher layers before transmission.
     * <p>
     * If no data has been decoded or set, this may return {@code null} or an empty
     * array depending on initialization state.
     * 
     * @return the stored raw byte data, ready to be included in a protocol frame
     */
    @Override
    public byte[] encode() { return data; }
}
