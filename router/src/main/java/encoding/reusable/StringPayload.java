/*
 * @(#)StringPayload.java 1.0 2025/11/21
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

/**
 * Class characterizing parsing of string payloads.
 *
 * @version 1.0 23 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class StringPayload implements GenericPayload {

    private String payload;

    /**
     * Default constructor of this class.
     */
    public StringPayload() { payload = ""; }

    /**
     * Constructor provided with payload.
     * 
     * @param payload the payload as a string
     */
    public StringPayload(String payload) { this.payload = payload; }

    /**
     * Constructor of this class using its decode function for instanciation.
     * 
     * @param frame   the data containing the payload
     * @param pointer indicator to iterate of the bytes
     */
    public StringPayload(byte[] frame, Pointer pointer) { decode(frame, pointer); }

    /**
     * Encodes string payload into an array of bytes.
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
     * Decodes byte array into string payload by iterating over array using pointer.
     * 
     * @param frame   byte array to be decoded
     * @param pointer iterator for the byte array
     */
    public void decode(byte[] frame, Pointer pointer) {
        byte[] payloadBytes = new byte[frame.length - pointer.getIndex()];
        for (int i = 0; pointer.getIndex() < frame.length; i++) {
            payloadBytes[i] = pointer.consumeElement(frame);
        }
        payload = new String(payloadBytes, StandardCharsets.UTF_8);
    }

    // Getters
    public String getPayload() { return payload; }

    // Setters
    public void setPayload(String payload) { this.payload = payload; }
}
