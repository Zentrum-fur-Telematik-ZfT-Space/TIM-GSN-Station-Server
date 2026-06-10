/*
 * @(#)KISSFraming.java 1.1 2026/02/03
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
package encoding.kiss;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;

import encoding.Pointer;
import encoding.ax25.AX25Simplified;
import encoding.reusable.GenericPayload;

/**
 * Encoder and decoder for KISS (Keep It Simple Stupid) protocol framing.
 * <p>
 * KISS is a simplified protocol for communicating with Terminal Node
 * Controllers (TNCs) used in amateur radio packet communications. It provides a
 * simple framing mechanism to encapsulate AX.25 packets for transmission over
 * serial connections or USB interfaces.
 * <p>
 * KISS frame structure:
 * 
 * <pre>
 * [FEND] [Command] [Data...] [FEND]
 * </pre>
 * <ul>
 * <li><strong>FEND (0xC0):</strong> Frame End marker, appears at start and end
 * of frame</li>
 * <li><strong>Command (0x00):</strong> Data frame indicator (port 0)</li>
 * <li><strong>Data:</strong> Payload with special byte escaping</li>
 * </ul>
 * <p>
 * <strong>Byte Stuffing (Escape Sequences):</strong>
 * <p>
 * To prevent confusion with frame delimiters, special bytes in the data are
 * escaped:
 * <ul>
 * <li><strong>0xC0</strong> (FEND) is encoded as <strong>0xDB
 * 0xDC</strong></li>
 * <li><strong>0xDB</strong> (FESC) is encoded as <strong>0xDB
 * 0xDD</strong></li>
 * </ul>
 * <p>
 * This class maintains internal state during decoding to handle streaming
 * input, automatically detecting frame boundaries and assembling complete
 * packets. Multiple frames can be decoded from a single byte stream.
 * <p>
 * <strong>Usage Example:</strong>
 * 
 * <pre>
 * // Encoding
 * KISSFraming kiss = new KISSFraming();
 * AX25Simplified ax25 = new AX25Simplified(...);
 * byte[] kissFrame = kiss.encode(ax25);
 * 
 * // Decoding
 * List&lt;AX25Simplified&gt; packets = kiss.decode(receivedBytes, AX25Simplified.class);
 * </pre>
 *
 * @see GenericPayload
 * @see AX25Simplified
 * @see <a href="http://www.ax25.net/kiss.aspx">KISS Protocol Specification</a>
 * 
 * @version 1.1 3rd Feb 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class KISSFraming {

    /** Frame End marker (0xC0) - marks the beginning and end of KISS frames */
    public static final byte KISS_FLAG = (byte) 0xC0;

    /** Data frame command byte (0x00) - indicates a data frame on TNC port 0 */
    public static final byte DATAFRAME = (byte) 0x00;

    /**
     * Escape flag (0xDB) - initiates an escape sequence for special byte encoding
     */
    public static final byte ESCAPE_FLAG = (byte) 0xDB;

    /**
     * Escaped representation of KISS_FLAG: 0xDB 0xDC (used when 0xC0 appears in
     * data)
     */
    protected static final byte[] ESCAPED_KISS_FLAG = { ESCAPE_FLAG, (byte) 0xDC };

    /**
     * Escaped representation of ESCAPE_FLAG: 0xDB 0xDD (used when 0xDB appears in
     * data)
     */
    protected static final byte[] ESCAPED_ESCAPE_FLAG = { ESCAPE_FLAG, (byte) 0xDD };

    /**
     * Internal state machine states for streaming KISS frame decoding.
     * <p>
     * Tracks the current position in the decoding process to handle escape
     * sequences and frame boundaries correctly.
     */
    private enum DecodeState {
        /** Normal data reading state - no special processing needed */
        NOTHING,
        /** Just received FEND byte - expecting command byte next */
        JUST_BEGIN,
        /** Just received escape flag - expecting escaped byte next */
        JUST_ESCAPE
    }

    private ByteArrayOutputStream result = new ByteArrayOutputStream();
    private DecodeState special = DecodeState.NOTHING;
    private boolean reading = false;

    /**
     * Constructs a new KISS framing handler with empty state.
     * <p>
     * The handler is ready to encode frames immediately or decode streaming input
     * as bytes arrive.
     */
    public KISSFraming() {
        // Makes use of default, implicit constructor.
    }

    /**
     * Encodes a payload into a KISS frame with proper framing and byte stuffing.
     * <p>
     * The encoding process:
     * <ol>
     * <li>Writes FEND byte (0xC0) - frame start marker</li>
     * <li>Writes command byte (0x00) - indicates data frame</li>
     * <li>Writes payload data with escape sequences:
     * <ul>
     * <li>0xC0 → 0xDB 0xDC</li>
     * <li>0xDB → 0xDB 0xDD</li>
     * </ul>
     * </li>
     * <li>Writes FEND byte (0xC0) - frame end marker</li>
     * </ol>
     * <p>
     * The resulting byte array is ready for transmission to a TNC via serial or
     * USB.
     * 
     * @param payload the data to encode (typically an AX25Simplified packet or
     *                other protocol that implements GenericPayload)
     * @return complete KISS frame as a byte array with framing and escape sequences
     *         applied
     */
    public byte[] encode(GenericPayload payload) {
        result.write(KISS_FLAG);
        result.write(DATAFRAME);

        for (byte b : payload.encode()) {
            switch (b) {
            case KISS_FLAG -> result.writeBytes(ESCAPED_KISS_FLAG);
            case ESCAPE_FLAG -> result.writeBytes(ESCAPED_ESCAPE_FLAG);
            default -> result.write(b);
            }
        }
        result.write(KISS_FLAG);
        return result.toByteArray();
    }

    /**
     * Decodes KISS-framed data from a byte stream into a list of payload objects.
     * <p>
     * This method processes an entire byte array that may contain multiple KISS
     * frames, automatically detecting frame boundaries and extracting each complete
     * packet. The internal state machine handles:
     * <ul>
     * <li>Frame boundary detection (FEND bytes)</li>
     * <li>Escape sequence processing (0xDB 0xDC and 0xDB 0xDD)</li>
     * <li>Command byte validation (expecting 0x00 for data frames)</li>
     * <li>Multi-frame extraction from streaming data</li>
     * </ul>
     * <p>
     * Each complete frame is instantiated as the specified payload type and added
     * to the returned list. Incomplete frames at the end of the input are buffered
     * internally and will be completed when more data is provided in subsequent
     * calls.
     * 
     * @param <T>     the payload type that implements GenericPayload (e.g.,
     *                AX25Simplified)
     * @param data    raw byte stream from TNC containing one or more KISS frames
     * @param payload class object for the payload type to instantiate and decode
     *                into
     * @return list of decoded payload objects, one per complete KISS frame found;
     *         may be empty if no complete frames were found
     * @throws Exception if payload instantiation fails, decoding fails, or escape
     *                   sequences are malformed
     */
    public <T extends GenericPayload> List<T> decode(byte[] data, Class<T> payload)
        throws Exception {
        List<T> elements = new ArrayList<>(3);
        for (byte b : data) {
            T packet = decodeSingle(b, payload);
            if (packet != null)
                elements.add(packet);
        }
        return elements;
    }

    /**
     * Processes a single byte in the KISS decoding state machine.
     * <p>
     * This method implements the core KISS decoding logic using a state machine
     * that tracks:
     * <ul>
     * <li><strong>Frame boundaries:</strong> FEND bytes (0xC0) mark start and
     * end</li>
     * <li><strong>Command validation:</strong> Expects 0x00 after initial FEND</li>
     * <li><strong>Escape sequences:</strong> 0xDB followed by 0xDC or 0xDD</li>
     * <li><strong>Normal data:</strong> All other bytes are accumulated</li>
     * </ul>
     * <p>
     * The state transitions are:
     * <ol>
     * <li>FEND received → JUST_BEGIN state, expect command byte</li>
     * <li>Command (0x00) received → Start reading data</li>
     * <li>ESCAPE (0xDB) received → JUST_ESCAPE state, expect escaped byte</li>
     * <li>Escaped byte received → Write unescaped value, return to normal</li>
     * <li>FEND received while reading → Finalize and return complete packet</li>
     * </ol>
     * <p>
     * This method is typically called repeatedly for each byte in a stream. Most
     * calls return null as bytes are accumulated; only when a complete frame is
     * detected does it return a decoded packet.
     * 
     * @param <T>     the payload type that implements GenericPayload
     * @param data    a single byte from the KISS stream to process
     * @param payload class object for the payload type to instantiate when frame is
     *                complete
     * @return a complete decoded packet when frame end is reached, or {@code null}
     *         if more bytes are needed to complete the current frame
     * @throws Exception if packet instantiation fails, decoding fails, or an
     *                   invalid escape sequence is encountered (escape flag not
     *                   followed by 0xDC or 0xDD)
     */
    public <T extends GenericPayload> T decodeSingle(byte data, Class<T> payload) throws Exception {
        if (data == KISS_FLAG) {
            if (reading) {
                return finalizePacket(payload);
            }
            special = DecodeState.JUST_BEGIN;
            return null;
        }
        if (special == DecodeState.JUST_BEGIN && data == DATAFRAME) {
            reading = true;
            special = DecodeState.NOTHING;
            return null;
        }
        if (!reading)
            return null;
        if (data == ESCAPE_FLAG) {
            special = DecodeState.JUST_ESCAPE;
            return null;
        }
        if (special == DecodeState.JUST_ESCAPE) {
            if (data == ESCAPED_KISS_FLAG[1])
                result.write(KISS_FLAG);
            else if (data == ESCAPED_ESCAPE_FLAG[1])
                result.write(ESCAPE_FLAG);
            else
                throw new Exception("Malformed Escape Sequence");
            special = DecodeState.NOTHING;
            return null;
        }

        result.write(data);
        return null;
    }

    /**
     * Finalizes a complete KISS frame by instantiating and decoding the payload.
     * <p>
     * Called when a frame-ending FEND byte is encountered. This method:
     * <ol>
     * <li>Creates a new instance of the specified payload class using
     * reflection</li>
     * <li>Decodes the accumulated bytes into the payload object</li>
     * <li>Resets internal state to prepare for the next frame</li>
     * </ol>
     * <p>
     * The payload class must have a no-argument constructor accessible via
     * reflection.
     * 
     * @param <T>     the payload type that implements GenericPayload
     * @param payload class object for the payload type to instantiate
     * @return the fully decoded payload object containing the frame data
     * @throws Exception if the payload class cannot be instantiated (missing no-arg
     *                   constructor, not accessible, etc.) or if decoding fails
     */
    private <T extends GenericPayload> T finalizePacket(Class<T> payload) throws Exception {
        T pack = payload.getDeclaredConstructor().newInstance();
        pack.decode(result.toByteArray(), new Pointer());
        reset();
        return pack;
    }

    /**
     * Resets the internal decoding state to prepare for a new frame.
     * <p>
     * Clears:
     * <ul>
     * <li>Accumulated byte buffer</li>
     * <li>State machine position (returns to NOTHING state)</li>
     * <li>Reading flag (stops accepting data bytes)</li>
     * </ul>
     * <p>
     * This method is called automatically after each complete frame is finalized.
     */
    private void reset() {
        result = new ByteArrayOutputStream();
        special = DecodeState.NOTHING;
        reading = false;
    }
}
