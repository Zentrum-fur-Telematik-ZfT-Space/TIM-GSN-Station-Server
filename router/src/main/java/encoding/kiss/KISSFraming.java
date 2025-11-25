/*
 * @(#)KISSFraming.java 1.0 2025/11/21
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
import encoding.reusable.GenericPayload;

/**
 * Class for parsing kiss specific data.
 *
 * @version 1.0 23 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class KISSFraming {

    public static final byte KISS_FLAG = (byte) 0xC0;
    public static final byte DATAFRAME = (byte) 0x00;
    public static final byte ESCAPE_FLAG = (byte) 0xDB;
    protected static final byte[] ESCAPED_KISS_FLAG = { ESCAPE_FLAG, (byte) 0xDC };
    protected static final byte[] ESCAPED_ESCAPE_FLAG = { ESCAPE_FLAG, (byte) 0xDD };

    // runtime
    private enum DecodeState {
        NOTHING, JUST_BEGIN, JUST_ESCAPE
    }

    private ByteArrayOutputStream result = new ByteArrayOutputStream();
    private DecodeState special = DecodeState.NOTHING;
    private boolean reading = false;

    /** Makes use of default, implicit constructor. */

    /**
     * Encodes from class implementing the generic payload interface to KISS.
     * 
     * @param payload data to be sent in some specific format, which is abstracted
     *                here
     * @return KISS encoded data as bytes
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
     * Decodes KISS data to provided format/protocol.
     * 
     * @param <T>     specific format to decode into, which is implementing the
     *                generic payload interface
     * @param data    data to be decoded
     * @param payload class of the format to decode into
     * @return a list containing decoded data
     * @throws Exception if the creation of/operation on the list of elements is
     *                   faulty or if the decoding goes wrong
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
     * Decodes a single byte and signal decoding state.
     * 
     * @param <T>     the specific format to decode into
     * @param data    byte to be decoded
     * @param payload class of the specific format
     * @return final result of the decoding process or null, if the last byte of the
     *         decoding packet has not been reached yet
     * @throws Exception finalizing packet goes wrong or if the escape sequence is
     *                   malformed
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
     * Creates packet of the specified format of all bytes have been processed.
     * 
     * @param <T>     the specific format
     * @param payload the class of the specific format
     * @return the final packet
     * @throws Exception if it is not possible to create an instance of the
     *                   specified format
     */
    private <T extends GenericPayload> T finalizePacket(Class<T> payload) throws Exception {
        T pack = payload.getDeclaredConstructor().newInstance();
        pack.decode(result.toByteArray(), new Pointer());
        reset();
        return pack;
    }

    /**
     * Clears the KISS framing to have a fresh start.
     */
    private void reset() {
        result = new ByteArrayOutputStream();
        special = DecodeState.NOTHING;
        reading = false;
    }
}
