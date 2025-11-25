/*
 * @(#)DataConversion.java 1.0 2025/11/21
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

import java.util.ArrayList;
import java.util.List;

/**
 * Utility class defining conversion of data between different formats/data
 * structures.
 *
 * @version 1.0 23 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class DataConversion {

    /**
     * Private constructor to hide the default, implicit one since all functions are
     * static.
     */
    private DataConversion() {}

    /**
     * Gets hex as string and converts it to byte array.
     * 
     * @param s the hex to be converted
     * @return result of conversion, the hex string as byte array
     */
    public static byte[] hexToByte(String s) {
        s = s.replace("0x", "");
        s = s.replace(" ", "");
        int len = s.length();
        byte[] data = new byte[len / 2];
        for (int i = 0; i < len; i += 2) {
            data[i / 2] = (byte) ((Character.digit(s.charAt(i), 16) << 4)
                + Character.digit(s.charAt(i + 1), 16));
        }
        return data;
    }

    /**
     * Gets byte array and converts it to a hex string.
     * 
     * @param s the byte array to be converted
     * @return result of conversion, the byte array as hex string
     */
    public static String byteToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            // formatted to have a space after each pair
            sb.append(String.format("%02X ", b));
        }
        // Remove the extra space at the end if necessary
        if (!sb.isEmpty())
            sb.deleteCharAt(sb.length() - 1);
        return sb.toString();
    }

    /**
     * Converts list of bytes to array of bytes.
     * 
     * @param list byte list
     * @return byte array
     */
    public static byte[] toByteArray(List<Byte> list) {
        byte[] array = new byte[list.size()];
        for (int i = 0; i < list.size(); i++)
            array[i] = list.get(i);
        return array;
    }

    /**
     * Converts array of bytes to list of bytes.
     * 
     * @param list byte array
     * @return byte list
     */
    public static List<Byte> toByteList(byte[] array) {
        List<Byte> list = new ArrayList<>(array.length);
        for (int i = 0; i < array.length; i++)
            list.add(array[i]);
        return list;
    }

    /**
     * Converts arry of bytes to bit string.
     * 
     * @param bytes byte array
     * @return bit string, containing only ones and zeros
     */
    public static String toBitString(byte[] bytes) {
        StringBuilder builder = new StringBuilder();
        for (byte t : bytes) {
            builder.append(
                String.format("%8s", Integer.toBinaryString(t & 0xFF))
                    .replace(' ', '0'));
            builder.append(" ");
        }
        if (!builder.isEmpty())
            builder.deleteCharAt(builder.length() - 1);
        return builder.toString();
    }
}
