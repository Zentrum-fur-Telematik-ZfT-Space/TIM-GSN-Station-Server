/*
 * @(#)TestConversion.java 1.1 2026/02/03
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
package encoding;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import org.junit.jupiter.api.Test;

import junit.framework.Assert;

class TestConversion {

    String original = "I am a very important message";
    String data = "4920616d2061207665727920696d706f7274616e74206d657373616765";
    String dataSpace = "49 20 61 6d 20 61 20 76 65 72 79 20 69 6d 70 6f 72 74 61 6e 74 20 6d 65 73 73 61 67 65";
    String dataPrefix = "0x490x200x610x6d0x200x610x200x760x650x720x790x200x690x6d0x700x6f0x720x740x610x6e0x740x200x6d0x650x730x730x610x670x65";
    String dataPrefixSpace = "0x49 0x20 0x61 0x6d 0x20 0x61 0x20 0x76 0x65 0x72 0x79 0x20 0x69 0x6d 0x70 0x6f 0x72 0x74 0x61 0x6e 0x74 0x20 0x6d 0x65 0x73 0x73 0x61 0x67 0x65";

    @Test
    void TestOneWay() {
        TestSingleSetOneWay(data);
        TestSingleSetOneWay(dataSpace);
        TestSingleSetOneWay(dataPrefix);
        TestSingleSetOneWay(dataPrefixSpace);
    }

    void TestSingleSetOneWay(String data) {
        byte[] converted = DataConversion.hexToByte(data);
        String toReadable = new String(converted, StandardCharsets.UTF_8);
        Assert.assertEquals(toReadable, original);
    }

    @Test
    void TestTwoWay() {
        byte[] converted = DataConversion.hexToByte(data);
        String returned = DataConversion.byteToHex(converted);
        Assert.assertEquals(data, returned.toLowerCase().replace(" ", ""));
    }

    @Test
    void TestSingleSetBytes() {
        String ax25 = "F0 48 4C 30 00 21 9A AD 27 1C 01 01 00 A3 A8 6E 71 8B 01 25 00 68 00 71 69 00 72 29 FF 73 01 FF 1C 07 01 FF 1C 08 01 FF 1C 09 01 FF 1C 0A 01 FF 1C 0C 01 FF 17 18 79 09 50 92 DE 40 A5 A8 32";
        byte[] test  = DataConversion.hexToByte(ax25);
        byte[] expected = {(byte) 0xF0, (byte) 0x48, (byte) 0x4C, (byte) 0x30, (byte) 0x00, (byte) 0x21, (byte) 0x9A, (byte) 0xAD, (byte) 0x27, (byte) 0x1C, (byte) 0x01, (byte) 0x01, (byte) 0x00, (byte) 0xA3, (byte) 0xA8, (byte) 0x6E, (byte) 0x71, (byte) 0x8B, (byte) 0x01, (byte) 0x25, (byte) 0x00, (byte) 0x68, (byte) 0x00, (byte) 0x71, (byte) 0x69, (byte) 0x00, (byte) 0x72, (byte) 0x29, (byte) 0xFF, (byte) 0x73, (byte) 0x01, (byte) 0xFF, (byte) 0x1C, (byte) 0x07, (byte) 0x01, (byte) 0xFF, (byte) 0x1C, (byte) 0x08, (byte) 0x01, (byte) 0xFF, (byte) 0x1C, (byte) 0x09, (byte) 0x01, (byte) 0xFF, (byte) 0x1C, (byte) 0x0A, (byte) 0x01, (byte) 0xFF, (byte) 0x1C, (byte) 0x0C, (byte) 0x01, (byte) 0xFF, (byte) 0x17, (byte) 0x18, (byte) 0x79, (byte) 0x09, (byte) 0x50, (byte) 0x92, (byte) 0xDE, (byte) 0x40, (byte) 0xA5, (byte) 0xA8, (byte) 0x32};
        Assert.assertTrue(Arrays.equals(test, expected));
    }
}
