/*
 * @(#)MissionData.java 1.1 2026/01/19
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
package data.registry;

import java.util.Objects;

import data.announcer.AnnouncerData;

/**
 * Immutable data holder representing the serialized or transferable form of a
 * {@link Mission}.
 * <p>
 * {@code MissionData} contains the minimal information required to describe a
 * mission and its announcers. This class serves as a data transfer object (DTO)
 * that is suitable for serialization, network transmission, persistence, and
 * synchronization with external data sources.
 * <p>
 * <strong>Immutability:</strong> This class is fully immutable. All fields are
 * declared {@code final}, and the {@code announcers} array is defensively
 * copied during construction to prevent external modification. This guarantees
 * thread-safety and allows safe sharing of instances across multiple threads
 * without synchronization.
 * <p>
 * <strong>Equality Semantics:</strong> Two {@code MissionData} instances are
 * considered equal if they have the same mission name, regardless of their
 * announcer contents. This design choice reflects the business logic where
 * mission names serve as unique identifiers within the system.
 * <p>
 * <strong>Rationale for Name-Based Equality:</strong>
 * <ul>
 * <li>Mission names are expected to be unique identifiers in the domain
 * model</li>
 * <li>Simplifies lookups and comparisons in mission management scenarios</li>
 * <li>Enables efficient deduplication in collections (e.g.,
 * {@code Set<MissionData>})</li>
 * <li>Matches the equality semantics of {@link Mission#equals(Object)}</li>
 * </ul>
 * <p>
 * <strong>Important Implications:</strong> Two {@code MissionData} instances
 * with the same name but different announcers will be considered equal. This
 * means collections like {@code HashSet} or {@code HashMap} will treat them as
 * duplicates:
 * 
 * <pre>{@code
 * AnnouncerData[] announcers1 = { announcer1, announcer2 };
 * AnnouncerData[] announcers2 = { announcer3, announcer4 };
 * 
 * MissionData a = new MissionData("Alpha", announcers1);
 * MissionData b = new MissionData("Alpha", announcers2);
 * 
 * a.equals(b); // true - same name
 * 
 * Set<MissionData> missions = new HashSet<>();
 * missions.add(a);
 * missions.add(b);
 * missions.size(); // 1 - treated as duplicate
 * }</pre>
 * <p>
 * <strong>Typical Usage Pattern:</strong>
 * 
 * <pre>{@code
 * // Create mission data
 * AnnouncerData[] announcers = {
 *     new AnnouncerData("http://announcer1", "target1"),
 *     new AnnouncerData("http://announcer2", "target2")
 * };
 * MissionData data = new MissionData("Reconnaissance Mission", announcers);
 * 
 * // Create mission from data
 * Mission mission = new Mission(registry, data);
 * 
 * // Extract data snapshot
 * MissionData snapshot = mission.extractData();
 * 
 * // Compare by name
 * if (data.equals(snapshot)) {
 *     System.out.println("Same mission!");
 * }
 * }</pre>
 * <p>
 * <strong>Thread Safety:</strong> This class is fully immutable and therefore
 * thread-safe. Multiple threads can safely read from the same
 * {@code MissionData} instance without synchronization. The defensive copying
 * of the {@code announcers} array ensures that external modifications cannot
 * affect the instance.
 * <p>
 * <strong>Relationship with Mission:</strong> This represents an immutable
 * snapshot of mission data, while {@link Mission} is a mutable, observable
 * runtime object:
 * 
 * <pre>
 * MissionData (immutable snapshot)
 *     ↓ constructor
 * Mission (mutable, implements MissionDataExtractable)
 *     ↓ extractData()
 * MissionData (new immutable snapshot)
 * </pre>
 *
 * @see Mission
 * @see MissionDataExtractable
 * @see AnnouncerData
 * 
 * @version 1.1 19th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class MissionData {

    /**
     * Human-readable name of the mission.
     * <p>
     * This serves as the unique identifier for the mission within the system and is
     * the sole field used for equality comparison and hash code computation. The
     * name is set during construction and cannot be changed.
     */
    public final String name;

    /**
     * Announcer data belonging to this mission.
     * <p>
     * This array contains {@link AnnouncerData} instances representing all
     * announcers that are part of this mission. The array may be empty if the
     * mission has no announcers.
     * <p>
     * <strong>Immutability:</strong> This array is defensively copied during
     * construction and when accessed via {@link #getAnnouncers()}, ensuring that
     * external modifications cannot affect this immutable instance.
     */
    private final AnnouncerData[] announcers;

    /**
     * Creates a {@code MissionData} instance with no announcers.
     * <p>
     * This convenience constructor is useful for creating missions that will have
     * announcers added later, or for representing missions that are defined but not
     * yet populated with announcer information.
     *
     * @param name the mission name (must not be {@code null})
     * @throws NullPointerException if {@code name} is {@code null}
     */
    public MissionData(String name) {
        this.name = name;
        this.announcers = new AnnouncerData[0];
    }

    /**
     * Creates a {@code MissionData} instance with the given announcers.
     * <p>
     * This is the primary constructor that initializes the mission with both a name
     * and a collection of announcers. The announcer array is defensively copied to
     * ensure immutability, preventing external modifications from affecting this
     * instance.
     * <p>
     * <strong>Defensive Copying:</strong> The {@code announcers} array is cloned
     * during construction. This ensures that subsequent modifications to the
     * original array do not affect this immutable instance.
     * <p>
     * <strong>Varargs:</strong> This constructor uses varargs, allowing flexible
     * invocation with individual announcers or an array:
     * 
     * <pre>{@code
     * // Individual announcers
     * new MissionData("Mission", announcer1, announcer2, announcer3);
     * 
     * // Array
     * AnnouncerData[] array = { announcer1, announcer2 };
     * new MissionData("Mission", array);
     * }</pre>
     *
     * @param name       the mission name (must not be {@code null})
     * @param announcers announcers belonging to the mission (defensively copied;
     *                   must not be {@code null}, but may be empty)
     * @throws NullPointerException if {@code name} or {@code announcers} is
     *                              {@code null}
     */
    public MissionData(String name, AnnouncerData... announcers) {
        this.name = name;
        this.announcers = announcers.clone(); // Defensive copy for immutability
    }

    /**
     * Returns a defensive copy of the announcer data array.
     * <p>
     * This method returns a copy of the internal {@code announcers} array to
     * maintain immutability and encapsulation. Modifications to the returned array
     * will not affect this {@code MissionData} instance.
     * <p>
     * <strong>Performance Note:</strong> This method creates a new array on each
     * call. If you need to access the array multiple times, consider caching the
     * result in a local variable.
     *
     * @return a copy of the announcer data array, never {@code null}; may be empty
     *         if this mission has no announcers
     */
    public AnnouncerData[] getAnnouncers() { return announcers.clone(); }

    /**
     * Compares two {@code MissionData} instances by their mission name.
     * <p>
     * This static utility method provides polymorphic equality checking across
     * different mission representations. Only the mission name is compared;
     * announcer arrays are ignored.
     * <p>
     * <strong>Null Handling:</strong> Two missions with {@code null} names are
     * considered equal. A mission with a {@code null} name is not equal to one with
     * a non-null name.
     *
     * @param data1 the first mission data; may be {@code null}
     * @param data2 the second mission data; may be {@code null}
     * @return {@code true} if both have the same mission name (or both are
     *         {@code null}), {@code false} otherwise
     */
    public static boolean equals(MissionData data1, MissionData data2) {
        if (data1 == data2)
            return true;
        if (data1 == null || data2 == null)
            return false;
        return Objects.equals(data1.name, data2.name);
    }

    /**
     * Compares two {@link Mission} instances by their mission name.
     * <p>
     * This static utility method extracts names from both missions and compares
     * them. Only the mission name is compared; announcers and other state are
     * ignored.
     *
     * @param mission1 the first mission; may be {@code null}
     * @param mission2 the second mission; may be {@code null}
     * @return {@code true} if both missions have the same name; {@code false}
     *         otherwise
     * @throws NullPointerException if either mission is {@code null} (when
     *                              accessing {@code getName()})
     */
    public static boolean equals(Mission mission1, Mission mission2) {
        if (mission1 == mission2)
            return true;
        if (mission1 == null || mission2 == null)
            return false;
        return Objects.equals(mission1.getName(), mission2.getName());
    }

    /**
     * Compares a {@link Mission} and a {@code MissionData} instance by their
     * mission name.
     * <p>
     * This static utility method enables polymorphic equality checking between the
     * runtime {@link Mission} representation and the data transfer object
     * representation. Only the mission name is compared.
     *
     * @param mission the mission; may be {@code null}
     * @param data    the mission data; may be {@code null}
     * @return {@code true} if both represent the same mission name; {@code false}
     *         otherwise
     * @throws NullPointerException if {@code mission} is {@code null} (when
     *                              accessing {@code getName()})
     */
    public static boolean equals(Mission mission, MissionData data) {
        if (mission == null && data == null)
            return true;
        if (mission == null || data == null)
            return false;
        return Objects.equals(mission.getName(), data.name);
    }

    /**
     * Indicates whether some other object is equal to this one.
     * <p>
     * Two {@code MissionData} instances are considered equal if and only if they
     * have the same mission name. The announcer array is not considered in the
     * equality comparison.
     * <p>
     * This method supports polymorphic comparison with both {@link Mission} and
     * {@code MissionData} instances, delegating to the appropriate static equality
     * method.
     * <p>
     * <strong>Name-Based Equality:</strong> Because equality is based solely on the
     * mission name, two mission data instances with different announcers will be
     * considered equal if they have the same name. This affects behavior in
     * collections:
     * 
     * <pre>{@code
     * MissionData a = new MissionData("Alpha", announcer1);
     * MissionData b = new MissionData("Alpha", announcer2, announcer3);
     * 
     * a.equals(b); // true - same name
     * 
     * Set<MissionData> missions = new HashSet<>();
     * missions.add(a);
     * missions.add(b);
     * missions.size(); // 1 - b replaces a due to equal names
     * }</pre>
     * <p>
     * <strong>Consistency with hashCode:</strong> This implementation is consistent
     * with {@link #hashCode()}, which also uses only the mission name.
     *
     * @param o the object to compare with; may be {@code null}
     * @return {@code true} if the objects represent the same mission name,
     *         {@code false} otherwise
     * @see #hashCode()
     * @see #equals(MissionData, MissionData)
     */
    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (o instanceof Mission mission)
            return equals(mission, this);
        if (o instanceof MissionData data)
            return equals(data, this);
        return false;
    }

    /**
     * Computes a hash code consistent with {@link #equals(Object)}.
     * <p>
     * The hash code is computed from the mission name only, ensuring consistency
     * with the name-based equality semantics. Missions with the same name will have
     * the same hash code, regardless of their announcer contents.
     * <p>
     * <strong>Collection Behavior:</strong> Missions with the same name will hash
     * to the same bucket in hash-based collections like {@link java.util.HashSet}
     * or {@link java.util.HashMap}, and will be treated as duplicates based on the
     * equality check.
     * <p>
     * <strong>Consistency:</strong> This implementation satisfies the general
     * contract of {@link Object#hashCode()}: equal objects (same name) will always
     * have equal hash codes.
     *
     * @return a hash code value based on the mission name
     * @see #equals(Object)
     */
    @Override
    public int hashCode() { return Objects.hash(name); }
}
