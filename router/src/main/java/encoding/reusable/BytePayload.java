/*
 * @(#)BytePayload.java 1.0 2025/11/21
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

/**
 * Class for parsing payload data to bytes.
 *
 * @version 1.0 20 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class BytePayload implements GenericPayload {
    private byte[] data;

    /** Uses default, implicit constructor. */

    /**
     * Decodes data to array of bytes, essentially distributing it into different
     * arrays (copy & paste).
     * 
     * @param frame data to be copied and distributed to various byte arrays
     * @param pointer indicator for iterating over bytes
     */
    @Override
    public void decode(byte[] frame, Pointer pointer) {
        data = new byte[frame.length - pointer.getIndex()];

        for (int i = 0; pointer.getIndex() < frame.length; i++) {
            data[i] = pointer.consumeElement(frame);
        }
    }

    /**
     * Encodes data by just returning stored data.
     * @return its stored data as byte array 
     */
    @Override
    public byte[] encode() { return data; }
}
