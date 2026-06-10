/*
 * @(#)StringPayload.java 1.1 2026/02/03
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

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import encoding.Pointer;
import encoding.ax25.AX25Simplified;

/**
 * Payload implementation for text data encoded in UTF-8 format.
 * <p>
 * This class provides a convenient wrapper for transmitting text strings within
 * protocol layers. Unlike {@link BytePayload} which treats data as opaque
 * binary, StringPayload interprets the bytes as UTF-8 encoded text, providing
 * automatic conversion between Java strings and wire format.
 * <p>
 * Common use cases:
 * <ul>
 * <li>Human-readable telemetry messages (e.g., status reports, beacon
 * text)</li>
 * <li>Command strings in text-based protocols</li>
 * <li>Debug and diagnostic messages</li>
 * <li>CSV or JSON data transmitted as text</li>
 * </ul>
 * <p>
 * <strong>Character Encoding:</strong> All conversions use UTF-8 encoding,
 * which:
 * <ul>
 * <li>Is backward compatible with ASCII for basic English text</li>
 * <li>Supports international characters and symbols</li>
 * <li>Uses variable-length encoding (1-4 bytes per character)</li>
 * <li>Is the standard encoding for internet protocols</li>
 * </ul>
 * <p>
 * <strong>Note:</strong> For purely binary data or data with unknown encoding,
 * use {@link BytePayload} instead to avoid potential encoding issues.
 *
 * @see GenericPayload
 * @see BytePayload
 * @see AX25Simplified
 * 
 * @version 1.1 3rd Feb 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class StringPayload implements GenericPayload {

    private String payload;

    /**
     * Constructs an empty StringPayload with an empty string.
     * <p>
     * The payload can be set later via {@link #setPayload(String)} or populated
     * through {@link #decode(byte[], Pointer)}.
     */
    public StringPayload() { payload = ""; }

    /**
     * Constructs a StringPayload with the specified text content.
     * <p>
     * The provided string will be encoded to UTF-8 bytes when {@link #encode()} is
     * called.
     * 
     * @param payload the text content to store; may contain any valid Unicode
     *                characters
     */
    public StringPayload(String payload) { this.payload = payload; }

    /**
     * Constructs a StringPayload by decoding from a byte array.
     * <p>
     * This constructor is useful when parsing received frames where the payload
     * needs to be extracted and interpreted as text.
     * 
     * @param frame   the complete byte array containing protocol headers and
     *                payload data
     * @param pointer position tracker indicating where the text payload begins;
     *                automatically advanced to the end of the frame during decoding
     */
    public StringPayload(byte[] frame, Pointer pointer) { decode(frame, pointer); }

    /**
     * Encodes the string payload into UTF-8 bytes for transmission.
     * <p>
     * Converts the stored text string to its UTF-8 byte representation. Each
     * character is encoded according to UTF-8 rules:
     * <ul>
     * <li>ASCII characters (0-127): 1 byte</li>
     * <li>Latin extended, Greek, Cyrillic, etc.: 2 bytes</li>
     * <li>Most other languages (Chinese, Japanese, Arabic): 3 bytes</li>
     * <li>Rare characters and emoji: 4 bytes</li>
     * </ul>
     * <p>
     * The resulting byte array can be embedded in protocol frames (e.g., AX.25
     * information field) or further wrapped in transport layers (e.g., KISS
     * framing).
     * 
     * @return UTF-8 encoded byte array representing the text content; empty array
     *         if the payload string is empty
     */
    @Override
    public byte[] encode() {
        byte[] payloadBytes = payload.getBytes(StandardCharsets.UTF_8);
        ByteArrayOutputStream encodedPayload = new ByteArrayOutputStream();
        for (byte b : payloadBytes) {
            encodedPayload.write(b);
        }
        return encodedPayload.toByteArray();
    }

    /**
     * Decodes UTF-8 bytes from a frame into the text payload.
     * <p>
     * Extracts all remaining bytes from the current pointer position to the end of
     * the frame and interprets them as a UTF-8 encoded string. The pointer is
     * advanced through all consumed bytes.
     * <p>
     * This is typically used as the final decoding step in a protocol stack, after
     * all headers have been parsed:
     * <ol>
     * <li>Protocol headers are decoded (address, control, PID fields)</li>
     * <li>StringPayload.decode() extracts remaining bytes as UTF-8 text</li>
     * </ol>
     * <p>
     * <strong>Error Handling:</strong> If the byte sequence contains invalid UTF-8
     * encoding, the Java String constructor will replace invalid sequences with the
     * Unicode replacement character (U+FFFD, �). The decoding will not fail but the
     * resulting string may contain replacement characters.
     * 
     * @param frame   the complete byte array containing headers and UTF-8 text
     *                payload
     * @param pointer position tracker indicating where the text payload begins;
     *                advanced to the end of the frame during extraction
     */
    public void decode(byte[] frame, Pointer pointer) {
        byte[] payloadBytes = new byte[frame.length - pointer.getIndex()];
        for (int i = 0; pointer.getIndex() < frame.length; i++) {
            payloadBytes[i] = pointer.consumeElement(frame);
        }
        payload = new String(payloadBytes, StandardCharsets.UTF_8);
    }

    // Getters

    /**
     * Gets the text content of this payload.
     * 
     * @return the stored text string; never {@code null} but may be empty
     */
    public String getPayload() { return payload; }

    // Setters

    /**
     * Sets the text content of this payload.
     * <p>
     * The string will be encoded to UTF-8 bytes when {@link #encode()} is
     * subsequently called.
     * 
     * @param payload the text content to store; should not be {@code null} (use
     *                empty string instead)
     */
    public void setPayload(String payload) { this.payload = payload; }
}
