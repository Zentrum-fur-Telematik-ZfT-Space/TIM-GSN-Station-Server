/*
 * @(#)AX25PID.java 1.0 2025/11/21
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
 * Class parsing ax25 specific protocol identifier.
 *
 * @version 1.0 20 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class AX25PID {

    private int pid;

    /**
     * Default constructor of this class.
     */
    public AX25PID() { this.pid = 0x00; }

    /**
     * Constructor of this class with distinct argument.
     * 
     * @param pid the protocol identifier
     */
    public AX25PID(int pid) { this.pid = pid; }

    /**
     * Constructor using its decode function to return an instance of this class.
     * 
     * @param controlByte encoded PID as byte
     */
    public AX25PID(byte controlByte) { decode(controlByte); }

    /**
     * Encodes PID from int to byte.
     * 
     * @return encoded PID byte
     */
    public byte encode() { return (byte) (pid); }

    /**
     * Decodes PID from byte to int.
     * 
     * @param pid decoded PID byte
     */
    public void decode(byte pid) { this.pid = pid; }

    // Getter
    public int getPid() { return pid; }

    // Setter
    public void setPid(int pid) { this.pid = pid; }
}
