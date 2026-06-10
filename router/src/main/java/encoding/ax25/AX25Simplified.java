/*
 * @(#)AX25Simplified.java 1.1 2026/02/03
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
package encoding.ax25;

import java.io.ByteArrayOutputStream;

import encoding.Pointer;
import encoding.reusable.GenericPayload;

/**
 * Simplified representation and encoder/decoder for AX.25 protocol packets.
 * <p>
 * AX.25 is a data link layer protocol widely used in amateur radio packet communications
 * and satellite telemetry. This class provides a streamlined implementation focusing on
 * the core AX.25 frame structure without full support for advanced features like digipeater
 * paths or extended addressing.
 * <p>
 * An AX.25 frame consists of:
 * <ol>
 *   <li><strong>Destination Address:</strong> 7 bytes (callsign + SSID)</li>
 *   <li><strong>Source Address:</strong> 7 bytes (callsign + SSID)</li>
 *   <li><strong>Control Field:</strong> 1 byte (frame type and sequence info)</li>
 *   <li><strong>Protocol ID (PID):</strong> 1 byte (optional, present only in I-frames and UI frames)</li>
 *   <li><strong>Information Field:</strong> Variable length payload</li>
 * </ol>
 * <p>
 * This class implements {@link GenericPayload}, allowing AX.25 frames to be nested within
 * other protocol layers (e.g., KISS framing for TNC communication).
 * <p>
 * <strong>Limitations:</strong> This simplified implementation does not support:
 * <ul>
 *   <li>Digipeater paths (repeater routing)</li>
 *   <li>Extended address fields beyond source and destination</li>
 *   <li>Modulo 128 extended sequence numbers</li>
 * </ul>
 *
 * @see GenericPayload
 * @see AX25AddressField
 * @see AX25ControlField
 * @see AX25PID
 * @see <a href="http://www.tapr.org/pdf/AX25.2.2.pdf">AX.25 v2.2 Specification</a>
 *
 * @version 1.1 3rd Feb 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class AX25Simplified implements GenericPayload {

    private AX25AddressField src;
    private AX25AddressField dst;
    private GenericPayload payload;

    /**
     * Constructs a complete AX.25 frame with all fields specified.
     * <p>
     * This constructor is used when all frame components are already parsed or known,
     * providing direct control over every field including the PID.
     * 
     * @param dst     destination address field (target station callsign)
     * @param src     source address field (originating station callsign)
     * @param payload information, control & pid fields including the actual data to transmit
     */
    public AX25Simplified(AX25AddressField dst, AX25AddressField src, GenericPayload payload) {
        this.dst = dst;
        this.src = src;
        this.payload = payload;
    }

    /**
     * Constructs an AX.25 frame by decoding from raw bytes.
     * <p>
     * Parses a complete AX.25 frame from the provided byte array, automatically detecting
     * and decoding:
     * <ul>
     *   <li>Destination address (7 bytes)</li>
     *   <li>Source address (7 bytes)</li>
     *   <li>Control field (1 byte)</li>
     *   <li>PID field (1 byte, if present based on control field)</li>
     *   <li>Information field (remaining bytes)</li>
     * </ul>
     * <p>
     * The payload handler determines how the information field is interpreted and stored.
     * 
     * @param frame          raw byte array containing the complete encoded AX.25 frame
     * @param payloadHandler handler that defines how to decode the information field
     *                       (e.g., BytePayload for raw data, or custom handlers for
     *                       specific protocols)
     */
    public AX25Simplified(byte[] frame, GenericPayload payloadHandler) {
        this.dst = new AX25AddressField();
        this.src = new AX25AddressField();
        this.payload = payloadHandler;
        decode(frame, new Pointer());
    }

    /**
     * Encodes this AX.25 frame into a byte array for transmission.
     * <p>
     * Serializes all frame fields in the correct AX.25 wire format:
     * <ol>
     *   <li>Destination address (7 bytes, with end-of-address bit clear)</li>
     *   <li>Source address (7 bytes, with end-of-address bit set)</li>
     *   <li>Control field (1 byte)</li>
     *   <li>PID field (1 byte, included only if not null and control field indicates presence)</li>
     *   <li>Information field (variable length payload)</li>
     * </ol>
     * <p>
     * The resulting byte array is ready to be wrapped in KISS framing for transmission
     * via a TNC or directly transmitted if already at the physical layer.
     * 
     * @return byte array containing the complete encoded AX.25 frame
     */
    public byte[] encode() {
        ByteArrayOutputStream frame = new ByteArrayOutputStream();
        frame.writeBytes(dst.encode(false));
        frame.writeBytes(src.encode(true));
        frame.writeBytes(payload.encode());
        return frame.toByteArray();
    }

    /**
     * Decodes an AX.25 frame from raw bytes into this object.
     * <p>
     * Parses the byte array sequentially:
     * <ol>
     *   <li>Destination address (7 bytes)</li>
     *   <li>Source address (7 bytes)</li>
     *   <li>Control field (1 byte)</li>
     *   <li>PID field (1 byte, only if control field indicates it should be present)</li>
     *   <li>Information field (remaining bytes, handled by payload decoder)</li>
     * </ol>
     * <p>
     * The pointer tracks the current read position and is automatically advanced as
     * each field is decoded. After this method completes, the pointer will be positioned
     * immediately after the last byte of the information field.
     * <p>
     * Any existing values in this object are overwritten by the decoded data.
     * 
     * @param frame   raw byte array containing the encoded AX.25 frame
     * @param pointer position tracker that marks where to begin decoding and is advanced
     *                as bytes are consumed
     */
    public void decode(byte[] frame, Pointer pointer) {
        dst.decode(frame, pointer);
        src.decode(frame, pointer);
        payload.decode(frame, pointer);
    }

    // Getters
    
    /**
     * Gets the source address field.
     * 
     * @return the source address containing originating station callsign and SSID
     */
    public AX25AddressField getSrc() { return src; }
    
    /**
     * Gets the destination address field.
     * 
     * @return the destination address containing target station callsign and SSID
     */
    public AX25AddressField getDst() { return dst; }
    
    /**
     * Gets the information field payload.
     * 
     * @return the payload handler containing the decoded information field data
     */
    public GenericPayload getPayload() { return payload; }

    // Setters
    
    /**
     * Sets the source address field.
     * 
     * @param src the source address to set (originating station callsign and SSID)
     */
    public void setSrc(AX25AddressField src) { this.src = src; }
    
    /**
     * Sets the destination address field.
     * 
     * @param dst the destination address to set (target station callsign and SSID)
     */
    public void setDst(AX25AddressField dst) { this.dst = dst; }
    
    /**
     * Sets the information field payload.
     * 
     * @param payload the payload handler to set (defines content and encoding of the
     *                information field)
     */
    public void setPayload(GenericPayload payload) { this.payload = payload; }
}
