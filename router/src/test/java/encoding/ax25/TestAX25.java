/*
 * @(#)TestAX25.java 1.0 2025/11/21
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

import java.util.Arrays;

import junit.framework.Assert;

import org.junit.jupiter.api.Test;

import encoding.reusable.BytePayload;
import encoding.reusable.StringPayload;
import encoding.DataConversion;

class TestAX25 {

    @Test
    void TestDecoding() {
        AX25Simplified ax25 = new AX25Simplified(
                new AX25AddressField("BEE", 0, false),
                new AX25AddressField("MOVIE", 0, true),
                new AX25ControlField(0x03),
                new AX25PID(0xF0),
                new StringPayload("According to all known laws of aviation")
        );
        String encoded = "0x84 0x8A 0x8A 0x40 0x40 0x40 0x60 0x9A 0x9E 0xAC 0x92 0x8A 0x40 0xE1 0x03 0xF0 0x41 0x63 0x63 0x6F 0x72 0x64 0x69 0x6E 0x67 0x20 0x74 0x6F 0x20 0x61 0x6C 0x6C 0x20 0x6B 0x6E 0x6F 0x77 0x6E 0x20 0x6C 0x61 0x77 0x73 0x20 0x6F 0x66 0x20 0x61 0x76 0x69 0x61 0x74 0x69 0x6F 0x6E";
        byte[] byteEncoded = DataConversion.hexToByte(encoded);
        byte[] pls = ax25.encode();
        System.out.println(DataConversion.byteToHex(byteEncoded));
        System.out.println(DataConversion.byteToHex(pls));
        Assert.assertTrue(Arrays.equals(byteEncoded, pls));
    }

    @Test
    void TestAddress() {
        String encoded = "0x84 0x8A 0x8A 0x40 0x40 0x40 0x60";
        AX25AddressField address =  new AX25AddressField("BEE", 0, false);
        Compare(encoded, address, false);

        encoded = "0x9A 0x9E 0xAC 0x92 0x8A 0x40 0xE1";
        address =  new AX25AddressField("MOVIE", 0, true);
        Compare(encoded, address, true);
    }

    @Test
    void TestInOut() {
        String encoded = "0x84 0x8A 0x8A 0x40 0x40 0x40 0x60 0x9A 0x9E 0xAC 0x92 0x8A 0x40 0xE1 0x03 0xF0 0x41 0x63 0x63 0x6F 0x72 0x64 0x69 0x6E 0x67 0x20 0x74 0x6F 0x20 0x61 0x6C 0x6C 0x20 0x6B 0x6E 0x6F 0x77 0x6E 0x20 0x6C 0x61 0x77 0x73 0x20 0x6F 0x66 0x20 0x61 0x76 0x69 0x61 0x74 0x69 0x6F 0x6E";
        byte[] byteEncoded = DataConversion.hexToByte(encoded);
        AX25Simplified ax25 = new AX25Simplified(byteEncoded, new BytePayload());
        byte[] weBack = ax25.encode();
        PrintComparison(byteEncoded, weBack);
        Assert.assertTrue(Arrays.equals(byteEncoded, weBack));
    }

    private void Compare(String encoded, AX25AddressField address, boolean isLast) {
        byte[] byteEncoded = DataConversion.hexToByte(encoded);
        byte[] pls = address.encode(isLast);
        PrintComparison(byteEncoded, pls);
        Assert.assertTrue(Arrays.equals(byteEncoded, pls));
    }

    private void PrintComparison(byte[] expected, byte[] actual) {
        if(Arrays.equals(expected, actual)) return;
        System.out.println(DataConversion.byteToHex(expected));
        System.out.println(DataConversion.byteToHex(actual));
        System.out.println();
        System.out.println(DataConversion.toBitString(expected));
        System.out.println(DataConversion.toBitString(actual));
    }
}
