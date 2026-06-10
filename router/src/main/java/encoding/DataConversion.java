/*
 * @(#)DataConversion.java 1.1 2026/02/03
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
 * Utility class providing static methods for common data format conversions.
 * <p>
 * This class offers conversion utilities for working with binary data in
 * various representations:
 * <ul>
 * <li>Hexadecimal strings ↔ byte arrays</li>
 * <li>Byte lists ↔ byte arrays</li>
 * <li>Byte arrays → binary string representation</li>
 * </ul>
 * <p>
 * These conversions are particularly useful when:
 * <ul>
 * <li>Debugging protocol implementations by visualizing binary data</li>
 * <li>Parsing hexadecimal input from configuration files or user input</li>
 * <li>Logging and displaying binary data in human-readable formats</li>
 * <li>Converting between collection and array representations for different
 * APIs</li>
 * </ul>
 * <p>
 * This class cannot be instantiated and all methods are static.
 *
 * @see java.util.HexFormat
 * @version 1.1 3rd Feb 2026
 * 
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class DataConversion {

    /**
     * Private constructor to prevent instantiation of this utility class.
     * <p>
     * All methods are static and the class is designed to be used without creating
     * instances.
     */
    private DataConversion() {}

    /**
     * Converts a hexadecimal string to a byte array.
     * <p>
     * This method accepts hexadecimal strings in various formats:
     * <ul>
     * <li>With or without "0x" prefix: {@code "0xABCD"} or {@code "ABCD"}</li>
     * <li>With or without spaces: {@code "AB CD EF"} or {@code "ABCDEF"}</li>
     * <li>Upper or lowercase: {@code "ABCD"} or {@code "abcd"}</li>
     * </ul>
     * <p>
     * The string must contain an even number of hexadecimal digits (after removing
     * prefixes and spaces). Each pair of hex digits is converted to one byte.
     * <p>
     * <strong>Examples:</strong>
     * <ul>
     * <li>{@code hexToByte("ABCD")} → {@code [0xAB, 0xCD]}</li>
     * <li>{@code hexToByte("0x48 65 6C 6C 6F")} →
     * {@code [0x48, 0x65, 0x6C, 0x6C, 0x6F]} (ASCII "Hello")</li>
     * <li>{@code hexToByte("FF00")} → {@code [0xFF, 0x00]}</li>
     * </ul>
     * 
     * @param s the hexadecimal string to convert (e.g., "ABCD", "0xAB CD", "ab cd
     *          ef")
     * @return byte array containing the decoded binary data
     * @throws NumberFormatException           if the string contains invalid
     *                                         hexadecimal characters
     * @throws StringIndexOutOfBoundsException if the string has an odd number of
     *                                         hex digits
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
     * Converts a byte array to a space-separated hexadecimal string.
     * <p>
     * Each byte is formatted as a two-digit uppercase hexadecimal value, with
     * spaces between each byte for readability. This format is ideal for logging,
     * debugging, and displaying binary data to users.
     * <p>
     * <strong>Examples:</strong>
     * <ul>
     * <li>{@code byteToHex([0xAB, 0xCD])} → {@code "AB CD"}</li>
     * <li>{@code byteToHex([0x48, 0x65, 0x6C, 0x6C, 0x6F])} →
     * {@code "48 65 6C 6C 6F"} (ASCII "Hello")</li>
     * <li>{@code byteToHex([0xFF, 0x00, 0x01])} → {@code "FF 00 01"}</li>
     * <li>{@code byteToHex([])} → {@code ""} (empty string)</li>
     * </ul>
     * 
     * @param bytes the byte array to convert to hexadecimal representation
     * @return space-separated uppercase hexadecimal string (e.g., "AB CD EF"), or
     *         empty string if the input array is empty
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
     * Converts a List of Byte objects to a primitive byte array.
     * <p>
     * This utility is useful when working with APIs that require primitive arrays
     * but data has been collected in a List for dynamic sizing. The conversion
     * involves unboxing each Byte object to a primitive byte.
     * <p>
     * <strong>Example:</strong>
     * 
     * <pre>
     * List&lt;Byte&gt; list = Arrays.asList((byte) 0x01, (byte) 0x02, (byte) 0x03);
     * byte[] array = toByteArray(list); // [0x01, 0x02, 0x03]
     * </pre>
     * 
     * @param list the list of Byte objects to convert
     * @return primitive byte array containing the same values in the same order
     * @throws NullPointerException if the list is null or contains null elements
     */
    public static byte[] toByteArray(List<Byte> list) {
        byte[] array = new byte[list.size()];
        for (int i = 0; i < list.size(); i++)
            array[i] = list.get(i);
        return array;
    }

    /**
     * Converts a primitive byte array to a List of Byte objects.
     * <p>
     * This utility is useful when working with APIs that require collections or
     * when you need dynamic list operations (add, remove, etc.) on byte data. The
     * conversion involves boxing each primitive byte to a Byte object.
     * <p>
     * <strong>Example:</strong>
     * 
     * <pre>
     * byte[] array = { 0x01, 0x02, 0x03 };
     * List&lt;Byte&gt; list = toByteList(array); // [0x01, 0x02, 0x03]
     * list.add((byte) 0x04); // Now can use List operations
     * </pre>
     * 
     * @param array the primitive byte array to convert
     * @return ArrayList of Byte objects containing the same values in the same
     *         order
     * @throws NullPointerException if the array is null
     */
    public static List<Byte> toByteList(byte[] array) {
        List<Byte> list = new ArrayList<>(array.length);
        for (int i = 0; i < array.length; i++)
            list.add(array[i]);
        return list;
    }

    /**
     * Converts a byte array to a space-separated binary string representation.
     * <p>
     * Each byte is formatted as an 8-digit binary string (with leading zeros if
     * necessary), separated by spaces for readability. This format is useful for:
     * <ul>
     * <li>Debugging bit-level protocol implementations</li>
     * <li>Visualizing binary data structures and flags</li>
     * <li>Educational purposes to show actual bit patterns</li>
     * <li>Analyzing bit fields in encoded data</li>
     * </ul>
     * <p>
     * <strong>Examples:</strong>
     * <ul>
     * <li>{@code toBitString([0xFF, 0x00])} → {@code "11111111 00000000"}</li>
     * <li>{@code toBitString([0xAB, 0xCD])} → {@code "10101011 11001101"}</li>
     * <li>{@code toBitString([0x01, 0x02, 0x04])} →
     * {@code "00000001 00000010 00000100"}</li>
     * <li>{@code toBitString([])} → {@code ""} (empty string)</li>
     * </ul>
     * 
     * @param bytes the byte array to convert to binary representation
     * @return space-separated binary string with 8 digits per byte (e.g., "10101011
     *         11001101"), or empty string if the input array is empty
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
