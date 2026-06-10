/*
 * @(#)AX25AddressField.java 1.1 2026/02/03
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

/**
 * Represents an address field in an AX.25 packet header.
 * <p>
 * AX.25 is a data link layer protocol used extensively in amateur radio packet
 * communications and satellite telemetry. Each packet contains source and
 * destination address fields that include:
 * <ul>
 * <li>A callsign (up to 6 characters, padded with spaces if shorter)</li>
 * <li>An SSID (Secondary Station Identifier, 0-15) for multiple stations
 * sharing a callsign</li>
 * <li>A command/response bit indicating packet direction or type</li>
 * </ul>
 * <p>
 * The address field encoding follows the AX.25 v2.2 specification where:
 * <ul>
 * <li>Each character is left-shifted by 1 bit</li>
 * <li>The 7th byte contains SSID, command bit, and end-of-address marker</li>
 * <li>The LSB of the 7th byte marks the last address field in a chain</li>
 * </ul>
 * <p>
 * This class handles both encoding (Java objects to bytes) and decoding (bytes
 * to Java objects) of AX.25 address fields.
 *
 * @see AX25Simplified
 * 
 * @version 1.1 3rd Feb 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class AX25AddressField {

    private String address;
    private int ssid;
    private boolean isCommand;

    /**
     * Constructs an empty AX.25 address field with default values.
     * <p>
     * Creates an address field with:
     * <ul>
     * <li>Empty callsign (padded to 6 spaces)</li>
     * <li>SSID of 0</li>
     * <li>Command flag set to false</li>
     * </ul>
     */
    public AX25AddressField() {
        this.address = padAddress("");
        this.ssid = 0;
        this.isCommand = false;
    }

    /**
     * Constructs an AX.25 address field with specified values.
     * <p>
     * The callsign is automatically padded to 6 characters with trailing spaces if
     * needed. Callsigns longer than 6 characters are not truncated but may cause
     * protocol violations.
     * 
     * @param address   the station callsign (typically 3-6 alphanumeric characters,
     *                  will be padded to 6 characters with spaces if shorter)
     * @param ssid      Secondary Station Identifier (0-15) used when multiple
     *                  stations share the same callsign; commonly 0 for primary
     *                  station
     * @param isCommand {@code true} if this is a command frame
     *                  (uplink/telecommand), {@code false} if this is a response
     *                  frame (downlink/telemetry)
     */
    public AX25AddressField(String address, int ssid, boolean isCommand) {
        this.address = padAddress(address);
        this.ssid = ssid;
        this.isCommand = isCommand;
    }

    /**
     * Constructs an AX.25 address field by decoding from raw bytes.
     * <p>
     * Decodes an address field from the provided byte array starting at the
     * position indicated by the pointer. The pointer is automatically advanced by 7
     * bytes (the standard AX.25 address field length) during decoding.
     * 
     * @param frame   the raw AX.25 frame data containing the encoded address field
     * @param pointer position tracker that indicates the current read position and
     *                is advanced by 7 bytes during decoding
     */
    public AX25AddressField(byte[] frame, Pointer pointer) { decode(frame, pointer); }

    /**
     * Pads a callsign to exactly 6 characters by adding trailing spaces.
     * <p>
     * AX.25 addresses must be exactly 6 characters. Shorter callsigns are padded
     * with spaces on the right. Callsigns of 6 or more characters are returned
     * unchanged (though callsigns longer than 6 characters violate the AX.25
     * specification).
     * 
     * @param address the callsign to pad (may be empty or any length)
     * @return the callsign padded to at least 6 characters with trailing spaces, or
     *         the original string if already 6+ characters
     */
    private String padAddress(String address) {
        if (address.length() >= 6)
            return address;
        return String.format("%-6s", address);
    }

    /**
     * Encodes this address field into AX.25 wire format.
     * <p>
     * Produces a 7-byte array according to AX.25 v2.2 specification:
     * <ul>
     * <li>Bytes 0-5: Each character of the callsign, left-shifted by 1 bit</li>
     * <li>Byte 6: SSID byte containing:
     * <ul>
     * <li>Bits 1-4: SSID value (0-15)</li>
     * <li>Bits 5-6: Reserved (set to 11b = 0x60)</li>
     * <li>Bit 7: Command/Response bit (1 if command, 0 if response)</li>
     * <li>Bit 0 (LSB): End-of-address marker (1 if last address, 0 otherwise)</li>
     * </ul>
     * </li>
     * </ul>
     * <p>
     * The {@code isLast} parameter is critical in multi-address scenarios (e.g.,
     * digipeater paths) where multiple address fields appear consecutively. Only
     * the final address should have {@code isLast = true}.
     * 
     * @param isLast {@code true} if this is the last address field in a chain (sets
     *               the LSB of byte 6 to 1), {@code false} if more address fields
     *               follow
     * @return 7-byte array containing the encoded address field in AX.25 wire
     *         format
     */
    public byte[] encode(boolean isLast) {
        ByteArrayOutputStream encodedAddress = new ByteArrayOutputStream();
        for (char c : address.toCharArray()) {
            encodedAddress.write((byte) (((byte) (c & 0xFF)) << 1));
        }
        byte ssidByte = (byte) (0x60 + ((ssid & 0x0F) << 1));
        if (isCommand)
            ssidByte |= (byte) 0x80;
        if (isLast)
            ssidByte |= (byte) 0x01;
        encodedAddress.write(ssidByte);
        return encodedAddress.toByteArray();
    }

    /**
     * Decodes an AX.25 address field from raw bytes into this object.
     * <p>
     * Extracts the address field from the provided byte array according to AX.25
     * v2.2 specification:
     * <ol>
     * <li>Reads 6 bytes for the callsign (each byte right-shifted by 1 bit)</li>
     * <li>Reads the 7th byte to extract SSID, command bit, and end marker</li>
     * </ol>
     * <p>
     * The pointer is automatically advanced by 7 bytes during this operation. Any
     * previous values in this address field are overwritten.
     * <p>
     * Byte 6 (SSID byte) decoding:
     * <ul>
     * <li>Bits 1-4: SSID value (extracted by masking with 0x0F and right-shifting
     * 1)</li>
     * <li>Bit 7: Command/Response bit (extracted by checking 0x80 mask)</li>
     * <li>Bit 0: End-of-address marker (not stored, used only during parsing)</li>
     * </ul>
     * 
     * @param frame   the raw AX.25 frame data containing the encoded address field
     * @param pointer position tracker indicating where to read from; automatically
     *                advanced by 7 bytes after decoding
     */
    public void decode(byte[] frame, Pointer pointer) {
        address = ""; // reset
        for (int i = 0; i < 6; i++) {
            address += (char) ((pointer.consumeElement(frame) & 0xFF) >>> 1);
        }

        byte last = pointer.consumeElement(frame);
        ssid = (last & 0x0F) >>> 1;
        isCommand = (last & 0x80) != 0;
    }

    // Getters

    /**
     * Gets the station callsign from this address field.
     * <p>
     * The callsign is always 6 characters (padded with trailing spaces if the
     * original was shorter).
     * 
     * @return the station callsign, exactly 6 characters with trailing spaces if
     *         padded
     */
    public String getAddress() { return address; }

    /**
     * Gets the Secondary Station Identifier (SSID) from this address field.
     * 
     * @return the SSID value (0-15)
     */
    public int getSsid() { return ssid; }

    /**
     * Checks if this address field represents a command frame.
     * 
     * @return {@code true} if this is a command frame (uplink/telecommand),
     *         {@code false} if this is a response frame (downlink/telemetry)
     */
    public boolean isCommand() { return isCommand; }

    // Setters

    /**
     * Sets the station callsign for this address field.
     * <p>
     * The callsign is automatically padded to 6 characters with trailing spaces if
     * needed.
     * 
     * @param address the station callsign to set (will be padded to 6 characters)
     */
    public void setAddress(String address) { this.address = padAddress(address); }

    /**
     * Sets the Secondary Station Identifier (SSID) for this address field.
     * 
     * @param ssid the SSID value to set (should be 0-15 for protocol compliance)
     */
    public void setSsid(int ssid) { this.ssid = ssid; }

    /**
     * Sets the command/response flag for this address field.
     * 
     * @param command {@code true} for command frames (uplink/telecommand),
     *                {@code false} for response frames (downlink/telemetry)
     */
    public void setCommand(boolean command) { isCommand = command; }
}
