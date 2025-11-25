/*
 * @(#)AX25AddressField.java 1.0 2025/11/21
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
 * Class parsing ax25 specific address data.
 *
 * @version 1.0 20 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class AX25AddressField {
    private String address;
    private int ssid;
    private boolean isCommand;

    /**
     * Default constructor of this class.
     */
    public AX25AddressField() {
        this.address = padAddress("");
        this.ssid = 0;
        this.isCommand = false;
    }

    /**
     * Additional constructor of this class with distinct arguments.
     * 
     * @param address   recipient of the AX25 packet
     * @param ssid      unique station identifier if there are multiple known ground
     *                  stations with the same name
     * @param isCommand flag wether the AX25 is telecommand or telemetry (up- or
     *                  downlink)
     */
    public AX25AddressField(String address, int ssid, boolean isCommand) {
        this.address = padAddress(address);
        this.ssid = ssid;
        this.isCommand = isCommand;
    }

    /**
     * Constructor function of this class using its own decode function on the
     * provided data.
     * 
     * @param frame   the raw data to be decoded to an instance of this class
     * @param pointer indicator which bytes are to be used in the process
     */
    public AX25AddressField(byte[] frame, Pointer pointer) { decode(frame, pointer); }

    /**
     * Pads the provided string with whitespaces on the right side, if its length is
     * less than 6. Otherwise, it is returned as it is.
     * 
     * @param address the string to be padded if it is too short
     * @return the string itself or its padded version if too short
     */
    private String padAddress(String address) {
        if (address.length() >= 6)
            return address;
        return String.format("%-6s", address);
    }

    /**
     * Encodes an address known as a string to an array of bytes.
     * 
     * @param isLast indicates if this is the last address
     * @return the byte array of the encoded address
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
     * Decodes address from bytes to string using a pointer indicating which bytes
     * are to be used.
     * 
     * @param frame   the encoded byte data
     * @param pointer indicator which is shifted over the data in the process
     */
    public void decode(byte[] frame, Pointer pointer) {
        StringBuilder builder = new StringBuilder();
        address = ""; // reset
        for (int i = 0; i < 6; i++) {
            builder.append((pointer.consumeElement(frame) & 0xFF) >>> 1);
        }

        byte last = pointer.consumeElement(frame);
        ssid = (last & 0x0F) >>> 1;
        isCommand = (last & 0x80) != 0;
        address = builder.toString();
    }

    // Getters
    public String getAddress() { return address; }
    public int getSsid() { return ssid; }
    public boolean isCommand() { return isCommand; }

    // Setters
    public void setAddress(String address) { this.address = padAddress(address); }
    public void setSsid(int ssid) { this.ssid = ssid; }
    public void setCommand(boolean command) { isCommand = command; }
}
