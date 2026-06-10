/*
 * @(#)ReadOnlySatelliteDataBinding.java 1.1 2026/01/13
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
package tracking.data;

import org.orekit.propagation.analytical.tle.TLE;
import org.orekit.propagation.analytical.tle.TLEPropagator;

import tracking.OverpassEvent;

/**
 * Read-only interface for accessing satellite-related data indexed by TLE or
 * NORAD ID.
 * <p>
 * This interface provides a unified way to retrieve satellite-specific data
 * (such as propagators, overpass events, or tracking information) using either
 * a TLE object or NORAD catalog number as the lookup key. It supports iteration
 * over all stored values while preventing modification of the underlying data
 * structure.
 * </p>
 * <p>
 * <b>Dual Indexing:</b> The interface supports two lookup methods:
 * <ul>
 * <li><b>By TLE:</b> Direct lookup using the complete Two Line Element set</li>
 * <li><b>By NORAD ID:</b> Lookup using the unique NORAD catalog number
 * (satellite identifier)</li>
 * </ul>
 * Both methods should return the same data for a given satellite, as TLEs are
 * typically matched by their embedded NORAD ID.
 * </p>
 * <p>
 * <b>Common Use Cases:</b>
 * <ul>
 * <li>Accessing {@link TLEPropagator} instances by satellite identifier</li>
 * <li>Retrieving {@link OverpassEvent} data for specific satellites</li>
 * <li>Looking up tracking module state or computed results</li>
 * <li>Iterating over all satellites' data for batch processing</li>
 * </ul>
 * </p>
 * <p>
 * <b>Iteration:</b> As an {@code Iterable}, this interface allows for-each
 * loops over all stored values. The iteration order is implementation-dependent
 * but typically follows the order of satellites in the source TLE list.
 * </p>
 * <p>
 * <b>Null Handling:</b> Methods return {@code null} when the requested
 * satellite is not found in the data binding, allowing callers to distinguish
 * between "satellite not tracked" and "satellite tracked but has no data yet"
 * scenarios.
 * </p>
 * <p>
 * <b>Implementations:</b>
 * <ul>
 * <li>{@link SatelliteDataBinding}: Mutable version allowing data
 * modification</li>
 * <li>{@link SatelliteDataBindingPropagator}: Specialized binding for TLE
 * propagators</li>
 * </ul>
 * </p>
 * 
 * @param <T> the type of data associated with each satellite; commonly
 *            {@link TLEPropagator}, {@link OverpassEvent}, or other
 *            satellite-specific tracking data
 * @see SatelliteDataBinding
 * @see SatelliteDataBindingPropagator
 * @see TLE
 * @see TLEPropagator
 * @see Iterable
 * 
 * @version 1.1 13th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public interface ReadOnlySatelliteDataBinding<T> extends Iterable<T> {

    /**
     * Retrieves the data associated with a specific satellite identified by its
     * TLE.
     * <p>
     * This method performs a lookup using the complete Two Line Element set.
     * Matching is typically done by comparing NORAD IDs embedded in the TLE, rather
     * than exact TLE object equality, allowing lookup with equivalent but not
     * identical TLE instances.
     * </p>
     * <p>
     * <b>Performance:</b> Lookup performance depends on the implementation but is
     * typically O(1) for hash-based implementations or O(log n) for tree-based
     * implementations.
     * </p>
     * <p>
     * <b>Example Usage:</b>
     * 
     * <pre>{@code
     * TLE satelliteTLE = ...; // obtained from catalog
     * TLEPropagator propagator = propagators.get(satelliteTLE);
     * if (propagator != null) {
     *     SpacecraftState state = propagator.propagate(date);
     * }
     * }</pre>
     * </p>
     * 
     * @param target the Two Line Element set identifying the satellite; typically
     *               matched by the NORAD catalog number embedded in the TLE. Must
     *               not be null
     * @return the data associated with the specified satellite, or {@code null} if:
     *         <ul>
     *         <li>The satellite is not present in this data binding</li>
     *         <li>The satellite is tracked but has no associated data yet</li>
     *         <li>The TLE does not match any tracked satellite</li>
     *         </ul>
     * @throws NullPointerException if target is null (implementation-dependent)
     * @see TLE
     * @see #get(int)
     */
    public T get(TLE target);

    /**
     * Retrieves the data associated with a specific satellite identified by its
     * NORAD ID.
     * <p>
     * This method performs a lookup using the NORAD catalog number, which uniquely
     * identifies each satellite. This is often more convenient than TLE-based
     * lookup when you have the satellite identifier but not the complete TLE
     * object.
     * </p>
     * <p>
     * <b>Performance:</b> Lookup performance depends on the implementation but is
     * typically O(1) for hash-based implementations or O(log n) for tree-based
     * implementations.
     * </p>
     * <p>
     * <b>Equivalence:</b> For a given satellite, {@code get(tle)} and
     * {@code get(tle.getSatelliteNumber())} should return the same data, as both
     * methods identify the same satellite.
     * </p>
     * <p>
     * <b>Example Usage:</b>
     * 
     * <pre>{@code
     * int noradID = 25544; // International Space Station
     * TLEPropagator propagator = propagators.get(noradID);
     * if (propagator != null) {
     *     SpacecraftState state = propagator.propagate(date);
     * }
     * }</pre>
     * </p>
     * 
     * @param noradID the NORAD catalog number uniquely identifying the satellite;
     *                typically a 5-digit integer but can range from 1 to 99999
     * @return the data associated with the specified satellite, or {@code null} if:
     *         <ul>
     *         <li>No satellite with this NORAD ID is present in this data
     *         binding</li>
     *         <li>The satellite is tracked but has no associated data yet</li>
     *         <li>The NORAD ID is invalid or unknown</li>
     *         </ul>
     * @see #get(TLE)
     */
    public T get(int noradID);
}
