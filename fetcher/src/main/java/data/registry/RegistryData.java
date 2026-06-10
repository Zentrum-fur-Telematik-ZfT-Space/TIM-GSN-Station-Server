/*
 * @(#)RegistryData.java 1.1 2026/01/19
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

/**
 * Immutable data holder representing the serialized or transferable form of a
 * {@link Registry}.
 * <p>
 * {@code RegistryData} contains the minimal information required to describe a
 * registry and its missions. This class serves as a data transfer object (DTO)
 * that is suitable for serialization, network transmission, persistence, and
 * synchronization with remote registry servers.
 * <p>
 * <strong>Immutability:</strong> This class is fully immutable. All fields are
 * declared {@code final}, and the {@code missions} array is defensively copied
 * during construction and when accessed via the getter to prevent external
 * modification. This guarantees thread-safety and allows safe sharing of
 * instances across multiple threads without synchronization.
 * <p>
 * <strong>Equality Semantics:</strong> Two {@code RegistryData} instances are
 * considered equal if they have the same registry name, regardless of their
 * mission contents. This design choice reflects the business logic where
 * registry names serve as unique identifiers within the system.
 * <p>
 * <strong>Rationale for Name-Based Equality:</strong>
 * <ul>
 * <li>Registry names are expected to be unique identifiers in the domain
 * model</li>
 * <li>Simplifies lookups and comparisons in registry management scenarios</li>
 * <li>Enables efficient deduplication in collections (e.g.,
 * {@code Set<RegistryData>})</li>
 * <li>Matches the equality semantics of {@link Registry#equals(Object)}</li>
 * </ul>
 * <p>
 * <strong>Important Implications:</strong> Two {@code RegistryData} instances
 * with the same name but different missions will be considered equal. This
 * means collections like {@code HashSet} or {@code HashMap} will treat them as
 * duplicates:
 * 
 * <pre>{@code
 * MissionData[] missions1 = { mission1, mission2 };
 * MissionData[] missions2 = { mission3, mission4, mission5 };
 * 
 * RegistryData a = new RegistryData("Production", missions1);
 * RegistryData b = new RegistryData("Production", missions2);
 * 
 * a.equals(b); // true - same name
 * 
 * Set<RegistryData> registries = new HashSet<>();
 * registries.add(a);
 * registries.add(b);
 * registries.size(); // 1 - treated as duplicate
 * }</pre>
 * <p>
 * <strong>Typical Usage Pattern:</strong>
 * 
 * <pre>{@code
 * // Create registry data
 * MissionData[] missions = {
 *     new MissionData("Mission Alpha", announcer1, announcer2),
 *     new MissionData("Mission Beta", announcer3)
 * };
 * RegistryData data = new RegistryData("Production Registry", missions);
 * 
 * // Create registry from data
 * Registry registry = new Registry("https://server.com/api");
 * 
 * // Update registry with data
 * registry.overwrite(data);
 * 
 * // Extract data snapshot
 * RegistryData snapshot = registry.extractData();
 * 
 * // Compare by name
 * if (data.equals(snapshot)) {
 *     System.out.println("Same registry!");
 * }
 * }</pre>
 * <p>
 * <strong>Thread Safety:</strong> This class is fully immutable and therefore
 * thread-safe. Multiple threads can safely read from the same
 * {@code RegistryData} instance without synchronization. The defensive copying
 * of the {@code missions} array ensures that external modifications cannot
 * affect the instance.
 * <p>
 * <strong>Relationship with Registry:</strong> This represents an immutable
 * snapshot of registry data, while {@link Registry} is a mutable, observable
 * runtime object:
 * 
 * <pre>
 * RegistryData (immutable snapshot)
 *     ↓ constructor or overwrite()
 * Registry (mutable, implements RegistryDataExtractable)
 *     ↓ extractData()
 * RegistryData (new immutable snapshot)
 * </pre>
 *
 * @see Registry
 * @see RegistryDataExtractable
 * @see MissionData
 * 
 * @version 1.1 19th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class RegistryData {

    /**
     * Human-readable name of the registry.
     * <p>
     * This serves as the unique identifier for the registry within the system and
     * is the sole field used for equality comparison and hash code computation. The
     * name is set during construction and cannot be changed.
     */
    private final String name;

    /**
     * Missions belonging to this registry.
     * <p>
     * This array contains {@link MissionData} instances representing all missions
     * that are part of this registry. The array may be empty if the registry has no
     * missions.
     * <p>
     * <strong>Immutability:</strong> This array is defensively copied during
     * construction and when accessed via {@link #getMissions()}, ensuring that
     * external modifications cannot affect this immutable instance.
     */
    private final MissionData[] missions;

    /**
     * Creates a {@code RegistryData} instance with the given missions.
     * <p>
     * This is the primary constructor that initializes the registry with both a
     * name and a collection of missions. The missions array is defensively copied
     * to ensure immutability, preventing external modifications from affecting this
     * instance.
     * <p>
     * <strong>Defensive Copying:</strong> The {@code missions} array is cloned
     * during construction. This ensures that subsequent modifications to the
     * original array do not affect this immutable instance.
     * <p>
     * <strong>Varargs:</strong> This constructor uses varargs, allowing flexible
     * invocation with individual missions or an array:
     * 
     * <pre>{@code
     * // Individual missions
     * new RegistryData("Registry", mission1, mission2, mission3);
     * 
     * // Array
     * MissionData[] array = { mission1, mission2 };
     * new RegistryData("Registry", array);
     * 
     * // Empty (no missions)
     * new RegistryData("Registry");
     * }</pre>
     *
     * @param name     the registry name (must not be {@code null})
     * @param missions missions belonging to the registry (defensively copied; must
     *                 not be {@code null}, but may be empty)
     * @throws NullPointerException if {@code name} or {@code missions} is
     *                              {@code null}
     */
    public RegistryData(String name, MissionData... missions) {
        this.name = name;
        this.missions = missions.clone(); // Defensive copy for immutability
    }

    /**
     * Compares two {@code RegistryData} instances by their registry name.
     * <p>
     * This static utility method provides polymorphic equality checking across
     * different registry representations. Only the registry name is compared;
     * mission arrays are ignored.
     * <p>
     * <strong>Null Handling:</strong> Two registries with {@code null} names are
     * considered equal. A registry with a {@code null} name is not equal to one
     * with a non-null name.
     *
     * @param data1 the first registry data; may be {@code null}
     * @param data2 the second registry data; may be {@code null}
     * @return {@code true} if both have the same registry name (or both are
     *         {@code null}), {@code false} otherwise
     */
    public static boolean equals(RegistryData data1, RegistryData data2) {
        if (data1 == data2)
            return true;
        if (data1 == null || data2 == null)
            return false;
        return Objects.equals(data1.name, data2.name);
    }

    /**
     * Compares two {@link Registry} instances by their registry name.
     * <p>
     * This static utility method extracts names from both registries and compares
     * them. Only the registry name is compared; missions and other state are
     * ignored.
     *
     * @param registry1 the first registry; may be {@code null}
     * @param registry2 the second registry; may be {@code null}
     * @return {@code true} if both registries have the same name; {@code false}
     *         otherwise
     * @throws NullPointerException if either registry is {@code null} (when
     *                              accessing {@code getName()})
     */
    public static boolean equals(Registry registry1, Registry registry2) {
        if (registry1 == registry2)
            return true;
        if (registry1 == null || registry2 == null)
            return false;
        return Objects.equals(registry1.getName(), registry2.getName());
    }

    /**
     * Compares a {@link Registry} and a {@code RegistryData} instance by their
     * registry name.
     * <p>
     * This static utility method enables polymorphic equality checking between the
     * runtime {@link Registry} representation and the data transfer object
     * representation. Only the registry name is compared.
     *
     * @param registry the registry; may be {@code null}
     * @param data     the registry data; may be {@code null}
     * @return {@code true} if both represent the same registry name; {@code false}
     *         otherwise
     * @throws NullPointerException if {@code registry} is {@code null} (when
     *                              accessing {@code getName()})
     */
    public static boolean equals(Registry registry, RegistryData data) {
        if (registry == null && data == null)
            return true;
        if (registry == null || data == null)
            return false;
        return Objects.equals(registry.getName(), data.name);
    }

    /**
     * Indicates whether some other object is equal to this one.
     * <p>
     * Two {@code RegistryData} instances are considered equal if and only if they
     * have the same registry name. The mission array is not considered in the
     * equality comparison.
     * <p>
     * This method supports polymorphic comparison with both {@link Registry} and
     * {@code RegistryData} instances, delegating to the appropriate static equality
     * method.
     * <p>
     * <strong>Name-Based Equality:</strong> Because equality is based solely on the
     * registry name, two registry data instances with different missions will be
     * considered equal if they have the same name. This affects behavior in
     * collections:
     * 
     * <pre>{@code
     * RegistryData a = new RegistryData("Production", mission1);
     * RegistryData b = new RegistryData("Production", mission2, mission3);
     * 
     * a.equals(b); // true - same name
     * 
     * Set<RegistryData> registries = new HashSet<>();
     * registries.add(a);
     * registries.add(b);
     * registries.size(); // 1 - b replaces a due to equal names
     * }</pre>
     * <p>
     * <strong>Consistency with hashCode:</strong> This implementation is consistent
     * with {@link #hashCode()}, which also uses only the registry name.
     *
     * @param o the object to compare with; may be {@code null}
     * @return {@code true} if the objects represent the same registry name,
     *         {@code false} otherwise
     * @see #hashCode()
     * @see #equals(RegistryData, RegistryData)
     */
    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (o instanceof Registry registry)
            return equals(registry, this);
        if (o instanceof RegistryData data)
            return equals(data, this);
        return false;
    }

    /**
     * Computes a hash code consistent with {@link #equals(Object)}.
     * <p>
     * The hash code is computed from the registry name only, ensuring consistency
     * with the name-based equality semantics. Registries with the same name will
     * have the same hash code, regardless of their mission contents.
     * <p>
     * <strong>Collection Behavior:</strong> Registries with the same name will hash
     * to the same bucket in hash-based collections like {@link java.util.HashSet}
     * or {@link java.util.HashMap}, and will be treated as duplicates based on the
     * equality check.
     * <p>
     * <strong>Consistency:</strong> This implementation satisfies the general
     * contract of {@link Object#hashCode()}: equal objects (same name) will always
     * have equal hash codes.
     *
     * @return a hash code value based on the registry name
     * @see #equals(Object)
     */
    @Override
    public int hashCode() { return Objects.hash(name); }

    // Getters

    /**
     * Returns the name of the registry.
     * <p>
     * The registry name serves as the unique identifier for the registry within the
     * system and is the sole field used for equality comparison and hash code
     * computation.
     *
     * @return the registry name, never {@code null}
     */
    public String getName() { return name; }

    /**
     * Returns a defensive copy of the missions belonging to this registry.
     * <p>
     * This method returns a copy of the internal {@code missions} array to maintain
     * immutability and encapsulation. Modifications to the returned array will not
     * affect this {@code RegistryData} instance.
     * <p>
     * <strong>Performance Note:</strong> This method creates a new array on each
     * call. If you need to access the array multiple times, consider caching the
     * result in a local variable.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * RegistryData data = new RegistryData("Production", mission1, mission2);
     * MissionData[] missions = data.getMissions();
     * 
     * // Safe to modify - doesn't affect the RegistryData instance
     * missions[0] = someOtherMission;
     * 
     * // Original data unchanged
     * assert data.getMissions()[0] == mission1;
     * }</pre>
     *
     * @return a copy of the mission data array, never {@code null}; may be empty if
     *         this registry has no missions
     */
    public MissionData[] getMissions() {
        return missions.clone(); // Defensive copy to maintain immutability
    }
}
