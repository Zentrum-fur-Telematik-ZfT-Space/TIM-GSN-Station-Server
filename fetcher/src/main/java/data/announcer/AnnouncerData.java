/*
 * @(#)AnnouncerData.java 1.1 2026/01/14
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
package data.announcer;

import java.util.Objects;

/**
 * Immutable data holder representing an announcer definition.
 * <p>
 * {@code AnnouncerData} contains only the identifying and configuration
 * information required to describe an announcer, independent of any runtime
 * behavior or state. This class serves as a data transfer object (DTO) for
 * announcer information, suitable for serialization, network transmission, and
 * comparison operations.
 * <p>
 * Equality is defined solely by the announcer address, allowing different
 * announcer instances with the same address to be recognized as equivalent even
 * if their target lists differ. This design choice reflects the fact that an
 * announcer's identity is determined by its network location.
 * <p>
 * This class is immutable and thread-safe.
 *
 * @see Announcer
 * @see AnnouncerDataExtractable
 * @version 1.1 14th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class AnnouncerData {

    /**
     * Base address of the announcer's remote endpoint.
     * <p>
     * This address serves as the unique identifier for the announcer and is used to
     * construct URLs for fetching announcer data. It is the sole determinant of
     * equality and hash code.
     */
    private final String address;

    /**
     * Target identifiers associated with this announcer.
     * <p>
     * These identifiers represent the targets or missions that this announcer
     * provides sessions for. The array may be empty if no specific targets are
     * defined.
     */
    private final String[] targets;

    /**
     * Creates a new {@code AnnouncerData} instance.
     * <p>
     * The constructor accepts a variable number of target identifiers, allowing
     * flexible initialization. If no targets are provided, an empty array is
     * stored.
     * <p>
     * <strong>Note:</strong> The provided target array, which the compiler creates
     * out of the Java varargs, is stored using defensive copying. This is done in
     * order to prevent modifications to be reflected by callers after passing it.
     *
     * @param address the base address of the announcer (must not be {@code null})
     * @param targets the target identifiers associated with the announcer; may be
     *                empty but individual elements should not be {@code null}
     * @throws NullPointerException if {@code address} is {@code null}
     */
    public AnnouncerData(String address, String... targets) {
        this.address = address;
        this.targets = targets.clone();
    }

    /**
     * Compares two {@code AnnouncerData} instances for equality based on address.
     * <p>
     * This static utility method provides polymorphic equality checking across
     * different announcer representations. Only the announcer addresses are
     * compared; target lists are not considered.
     *
     * @param data1 the first announcer data instance; may be {@code null}
     * @param data2 the second announcer data instance; may be {@code null}
     * @return {@code true} if both instances have the same address, or if both are
     *         {@code null}; {@code false} otherwise
     */
    public static boolean equals(AnnouncerData data1, AnnouncerData data2) {
        return Objects.equals(data1.getAddress(), data2.getAddress());
    }

    /**
     * Compares two {@link Announcer} instances for equality based on address.
     * <p>
     * This static utility method extracts addresses from both announcer instances
     * and compares them. Target lists and other announcer state are not considered
     * in the comparison.
     *
     * @param data1 the first announcer instance; may be {@code null}
     * @param data2 the second announcer instance; may be {@code null}
     * @return {@code true} if both instances have the same address, or if both are
     *         {@code null}; {@code false} otherwise
     * @see Announcer#getAddress()
     */
    public static boolean equals(Announcer data1, Announcer data2) {
        return Objects.equals(data1.getAddress(), data2.getAddress());
    }

    /**
     * Compares an {@link Announcer} and an {@code AnnouncerData} instance for
     * equality based on address.
     * <p>
     * This static utility method enables polymorphic equality checking between the
     * runtime {@link Announcer} representation and the data transfer object
     * representation. Only addresses are compared.
     *
     * @param data1 the announcer instance; may be {@code null}
     * @param data2 the announcer data instance; may be {@code null}
     * @return {@code true} if both represent the same announcer address, or if both
     *         are {@code null}; {@code false} otherwise
     * @see Announcer#getAddress()
     */
    public static boolean equals(Announcer data1, AnnouncerData data2) {
        return Objects.equals(data1.getAddress(), data2.getAddress());
    }

    /**
     * Compares this {@code AnnouncerData} instance to another object for equality.
     * <p>
     * This method supports comparison with both {@link Announcer} and
     * {@code AnnouncerData} instances, delegating to the appropriate static
     * equality method. Equality is based solely on the announcer address; target
     * lists are not considered.
     * <p>
     * The comparison is consistent with {@link #hashCode()}, ensuring that equal
     * objects have equal hash codes.
     *
     * @param o the object to compare with; may be {@code null}
     * @return {@code true} if the objects represent the same announcer (same
     *         address), {@code false} otherwise
     * @see #equals(AnnouncerData, AnnouncerData)
     * @see #equals(Announcer, AnnouncerData)
     * @see #hashCode()
     */
    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (o instanceof Announcer announcer)
            return equals(announcer, this);
        if (o instanceof AnnouncerData data)
            return equals(data, this);
        return false;
    }

    /**
     * Returns the hash code for this announcer data.
     * <p>
     * The hash code is derived from the announcer address and is consistent with
     * the {@link #equals(Object)} implementation. Announcer data objects with the
     * same address will have the same hash code, regardless of their target lists.
     * <p>
     * This implementation satisfies the general contract of
     * {@link Object#hashCode()}, ensuring that equal objects have equal hash codes.
     *
     * @return the hash code based on the announcer's address
     * @see #equals(Object)
     */
    @Override
    public int hashCode() { return Objects.hash(address); }

    // Getters

    /**
     * Returns the announcer's base address.
     * <p>
     * This address serves as the unique identifier for the announcer and is used to
     * construct URLs for fetching session data and other announcer-related
     * information.
     *
     * @return the address as a string, never {@code null}
     */
    public String getAddress() { return address; }

    /**
     * Returns the target identifiers associated with this announcer.
     * <p>
     * The returned array is a defensive copy to not violate the immutability
     * contract of this class. Therefore, it is safe of iteration or processing as
     * the internal representation will not be affected by it.
     *
     * @return the target identifiers as a string array; may be empty but never
     *         {@code null}
     */
    public String[] getTargets() { return targets.clone(); }
}
