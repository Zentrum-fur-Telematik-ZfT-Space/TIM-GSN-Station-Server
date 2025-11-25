/*
 * @(#)AX25Simplified.java 1.0 2025/11/21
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
import encoding.reusable.GenericPayload;

/**
 * Class for parsing simplified ax25 specific data.
 *
 * @version 1.0 23 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class AX25Simplified implements GenericPayload {

    private AX25AddressField src;
    private AX25AddressField dst;
    private AX25ControlField control;
    private AX25PID pid;
    private GenericPayload payload;

    /**
     * Constructor of this class using generic payload as a starting point.
     * 
     * @param payload information provided on the basis of which AX25-specific data
     *                can be created
     */
    public AX25Simplified(GenericPayload payload) {
        this.dst = new AX25AddressField();
        this.src = new AX25AddressField();
        this.control = new AX25ControlField();
        this.pid = new AX25PID();
        this.payload = payload;
    }

    /**
     * Constructor of this class provided with all relevant, already parsed Ax25
     * data.
     * 
     * @param dst     destination address
     * @param src     source address
     * @param control control byte
     * @param pid     protocol identifier
     * @param payload payload or information to send
     */
    public AX25Simplified(AX25AddressField dst, AX25AddressField src, AX25ControlField control,
        AX25PID pid, GenericPayload payload) {
        this.dst = dst;
        this.src = src;
        this.control = control;
        this.pid = pid;
        this.payload = payload;
    }

    /**
     * Constructor of this class provided with incomplete relevant, already parsed
     * Ax25 data.
     * 
     * @param dst     destination address
     * @param src     source address
     * @param control control byte
     * @param payload payload or information to send
     */
    public AX25Simplified(AX25AddressField dst, AX25AddressField src, AX25ControlField control,
        GenericPayload payload) {
        this.dst = dst;
        this.src = src;
        this.control = control;
        this.pid = null;
        this.payload = payload;
    }

    /**
     * Constructor of this class provided with byte array and generic data.
     * 
     * @param frame          array of encoded byte data
     * @param payloadHandler payload or information to send
     */
    public AX25Simplified(byte[] frame, GenericPayload payloadHandler) {
        this.dst = new AX25AddressField();
        this.src = new AX25AddressField();
        this.control = new AX25ControlField();
        this.pid = new AX25PID();
        this.payload = payloadHandler;
        decode(frame, new Pointer());
    }

    /**
     * Encodes data for AX25 specific information.
     */
    public byte[] encode() {
        ByteArrayOutputStream frame = new ByteArrayOutputStream();
        frame.writeBytes(dst.encode(false));
        frame.writeBytes(src.encode(true));
        frame.write(control.encode());
        if (pid != null)
            frame.write(pid.encode());
        frame.writeBytes(payload.encode());
        return frame.toByteArray();
    }

    /**
     * Decodes data into format of class implementing generic payload interface.
     */
    public void decode(byte[] frame, Pointer pointer) {
        dst.decode(frame, pointer);
        src.decode(frame, pointer);
        control.decode(pointer.consumeElement(frame));
        if (control.hasPID())
            pid.decode(pointer.consumeElement(frame));
        payload.decode(frame, pointer);
    }

    // Getters
    public AX25AddressField getSrc() { return src; }
    public AX25AddressField getDst() { return dst; }
    public AX25ControlField getControl() { return control; }
    public AX25PID getPID() { return control.hasPID() ? pid : null; }
    public GenericPayload getPayload() { return payload; }

    // Setters
    public void setSrc(AX25AddressField src) { this.src = src; }
    public void setDst(AX25AddressField dst) { this.dst = dst; }
    public void setControl(AX25ControlField control) { this.control = control; }
    public boolean setPID(AX25PID pid) {
        if (!control.hasPID())
            return false;
        this.pid = pid;
        return true;
    }
    public void setPayload(GenericPayload payload) { this.payload = payload; }
}
