/*
 * @(#)Pointer.java 1.0 2025/11/21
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

import java.util.List;

/**
 * Class defining a pointer for collections of chunks of data.
 *
 * @version 1.0 23 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class Pointer {

    private int index = 0;

    /** Uses default, implicit constructor. */

    /**
     * Increases the index the pointer is pointing at by
     * one.
     */
    public void advance() {
        this.index++;
    }

    /**
     * Increases the index the pointer is pointing at by the provided amount.
     * 
     * @param amount number of times the pointer should be increased
     */
    public void advance(int amount) { this.index += amount; }

    /**
     * Decreases the index the pointer is pointing at by the provided amount.
     * 
     * @param amount number of times the pointer should be decreased
     */
    public void goBack(int amount) { this.index -= amount; }

    /**
     * Returns element the pointer is currently pointing at and increases index by
     * one.
     * 
     * @param target the instance pointing at
     * @return the element of target at the index pointed at by the pointer at
     *         function call
     */
    public byte consumeElement(byte[] target) {
        byte element = target[index];
        advance();
        return element;
    }

    // Getters
    public int getIndex() { return this.index; }
    public byte getElement(byte[] target) { return target[index]; }
    public boolean isDone(List<Byte> target) { return index < target.size(); }
}
