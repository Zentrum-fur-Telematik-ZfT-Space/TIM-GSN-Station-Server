/*
 * @(#)Pointer.java 1.1 2026/02/03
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
 * Simple mutable pointer abstraction that tracks an integer index into a
 * sequential data structure (e.g. byte arrays or lists).
 * <p>
 * This class does <strong>not</strong> perform bounds checking. Callers are
 * responsible for ensuring that the pointer index remains within valid limits.
 * </p>
 *
 * @version 1.1 3rd Feb 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class Pointer {

    /**
     * Current index position of the pointer.
     */
    private int index = 0;

    /**
     * Advances the pointer by one position.
     */
    public void advance() { this.index++; }

    /**
     * Advances the pointer by the specified number of positions.
     *
     * @param amount number of positions to advance the pointer
     */
    public void advance(int amount) { this.index += amount; }

    /**
     * Moves the pointer backwards by the specified number of positions.
     *
     * @param amount number of positions to move the pointer backwards
     */
    public void goBack(int amount) { this.index -= amount; }

    /**
     * Returns the element at the current pointer position and advances the pointer
     * by one.
     *
     * @param target the byte array being accessed
     * @return the byte at the index pointed to at the time of the call
     * @throws ArrayIndexOutOfBoundsException if the current index is out of range
     */
    public byte consumeElement(byte[] target) {
        byte element = target[index];
        advance();
        return element;
    }

    // Getters

    /**
     * Returns the current index value of the pointer.
     *
     * @return the current index
     */
    public int getIndex() { return this.index; }

    /**
     * Returns the element at the current pointer position without modifying the
     * pointer.
     *
     * @param target the byte array being accessed
     * @return the byte at the current index
     * @throws ArrayIndexOutOfBoundsException if the current index is out of range
     */
    public byte getElement(byte[] target) { return target[index]; }

    /**
     * Indicates whether the pointer has not yet reached the end of the list.
     * <p>
     * Despite its name, this method returns {@code true} while the pointer is still
     * within bounds.
     * </p>
     *
     * @param target the list being traversed
     * @return {@code true} if {@code index < target.size()}, otherwise
     *         {@code false}
     */
    public boolean isDone(List<Byte> target) { return index < target.size(); }
}
