/*
 * @(#)AX25ControlField.java 1.0 2025/11/21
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

/**
 * Class parsing ax25 specific control data.
 *
 * @version 1.0 20 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class AX25ControlField {
    
    private int control;

    /**
     * Default constructor of this class.
     */
    public AX25ControlField() { this.control = 0x00; }

    /**
     * Constructor with distinct argument.
     * 
     * @param control the control byte as integer
     */
    public AX25ControlField(int control) { this.control = control; }

    /**
     * Encodes the control integer as byte.
     * 
     * @return control byte
     */
    public byte encode() { return (byte) control; }

    /**
     * Decodes control byte to integer.
     * 
     * @param controlByte byte to decode
     */
    public void decode(byte controlByte) { control = controlByte; }

    /**
     * Compare the last bit to check if it's an I-Frame which have a PID
     * (http://www.tapr.org/pdf/AX25.2.2.pdf, page 17).
     * 
     * @return true if it is an I-Frame, false otherwise
     */
    public boolean hasPID() { return (control & 0x01) == 0x01; }
}
