/*
 * @(#)SatelliteDataBinding.java 1.1 2026/01/30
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

import java.util.ConcurrentModificationException;
import java.util.HashMap;
import java.util.Iterator;
import java.util.stream.Stream;

import org.orekit.propagation.analytical.tle.TLE;
import org.orekit.propagation.analytical.tle.TLEPropagator;

import data.eventinterfaces.ArrayEvent;
import data.eventinterfaces.ReadOnlyObservableList;
import tracking.OverpassEvent;

/**
 * Mutable data binding that associates satellite-specific data with TLEs, with
 * automatic cleanup.
 * <p>
 * This class implements a bidirectional mapping between satellites (identified
 * by TLE or NORAD ID) and associated data of type {@code T}. It extends
 * {@link ReadOnlySatelliteDataBinding} to provide modification capabilities
 * while maintaining automatic synchronization with a source TLE list.
 * </p>
 * <p>
 * <b>Key Features:</b>
 * <ul>
 * <li><b>Dual indexing:</b> Data can be accessed or modified using either TLE
 * objects or NORAD IDs</li>
 * <li><b>Automatic cleanup:</b> When a TLE is removed from the source list, its
 * associated data is automatically removed from this binding via the observer
 * pattern (when the binding is attached to a source list)</li>
 * <li><b>Observable integration:</b> Subscribes to TLE list changes to maintain
 * synchronization (only when constructed with or bound to a non-null
 * {@code ReadOnlyObservableList<TLE>})</li>
 * <li><b>Flexible storage:</b> Can store any type of satellite-specific data
 * (propagators, events, tracking states, etc.)</li>
 * </ul>
 * </p>
 * <p>
 * <b>Common Use Cases:</b>
 * <ul>
 * <li>Storing {@link OverpassEvent} data for each tracked satellite</li>
 * <li>Maintaining satellite-specific tracking state in modules</li>
 * <li>Associating computed results with satellites</li>
 * <li>Caching propagation data per satellite</li>
 * </ul>
 * </p>
 * <p>
 * <b>Thread Safety:</b> This class is not inherently thread-safe. If accessed
 * from multiple threads, external synchronization is required. The underlying
 * {@code HashMap} may throw {@code ConcurrentModificationException} if modified
 * during iteration.
 * </p>
 * <p>
 * <b>Binding modes:</b>
 * <ul>
 * <li><i>Bound:</i> Constructed with a non-null
 * {@code ReadOnlyObservableList<TLE>}
 * — the binding subscribes to the list and automatically clears entries when
 * TLEs are removed.</li>
 * <li><i>Unbound:</i> Constructed with the no-argument constructor — the
 * binding stores data independently and will not receive automatic cleanup
 * notifications until {@link #bind} is used to attach a TLE list.</li>
 * </ul>
 * </p>
 *
 * <p>
 * <b>Usage Examples:</b>
 *
 * <pre>{@code
 * // Preferred: create a bound binding that auto-cleans when TLEs are removed
 * ReadOnlyObservableList<TLE> satellites = ...; // satellite catalog
 * SatelliteDataBinding<OverpassEvent> events = new SatelliteDataBinding<>(satellites);
 *
 * // Store and retrieve
 * TLE tle = satellites.get(0);
 * OverpassEvent event = new OverpassEvent(tle, enterState, leaveState);
 * events.set(tle, event);
 * OverpassEvent retrieved = events.get(tle.getSatelliteNumber());
 *
 * // Unbound usage (no automatic cleanup)
 * SatelliteDataBinding<OverpassEvent> unbound = new SatelliteDataBinding<>();
 * unbound.set(tle.getSatelliteNumber(), event);
 * // later attach to a root list to enable automatic cleanup
 * unbound.bind(satellites);
 * }</pre>
 * </p>
 * <p>
 * <b>Memory Management:</b> This binding only stores data explicitly set via
 * {@link #set} methods. It does not automatically create entries for all TLEs
 * in the root list, allowing sparse storage.
 * </p>
 *
 * @param <T> the type of data associated with each satellite; commonly
 *            {@link OverpassEvent}, {@link TLEPropagator}, or custom tracking
 *            state objects
 * @see ReadOnlySatelliteDataBinding
 * @see SatelliteDataBindingPropagator
 * @see ArrayEvent
 * @see TLE
 *
 * @version 1.1 30th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class SatelliteDataBinding<T> implements ArrayEvent<TLE>, ReadOnlySatelliteDataBinding<T> {

    /**
     * The source observable TLE list that this binding is synchronized with.
     * <p>
     * This binding subscribes to this list and automatically removes data entries
     * when corresponding TLEs are removed from the list. This ensures the binding
     * doesn't retain stale data for satellites no longer being tracked.
     * </p>
     * <p>
     * May be {@code null} for an "unbound" binding created with the no-arg
     * constructor.
     * </p>
     */
    private ReadOnlyObservableList<TLE> root;

    /**
     * Internal storage mapping NORAD IDs to associated satellite data.
     * <p>
     * Uses NORAD catalog numbers as keys for efficient O(1) lookup and
     * modification. Entries are only created when explicitly set via {@link #set}
     * methods, allowing sparse storage where only satellites with data occupy
     * memory.
     * </p>
     */
    private final HashMap<Integer, T> data;

    /**
     * Constructs a new satellite data binding synchronized with the specified TLE
     * list.
     *
     * @param root the observable list of TLEs to synchronize with; must not be
     *             null. This binding will automatically track changes to this list
     * @throws NullPointerException if root is null
     * @see ArrayEvent#onElementRemoved(Object)
     */
    public SatelliteDataBinding(ReadOnlyObservableList<TLE> root) {
        if (root == null)
            throw new NullPointerException("root must not be null");
        this.root = root;
        this.data = new HashMap<>();
        this.root.subscribe(this);
    }

    /**
     * Constructs an unbound SatelliteDataBinding. No subscription to an observable
     * TLE list is made. Use {@link #bind(ReadOnlyObservableList)} to attach a
     * TLE list later. This constructor is handy for tests or scenarios where
     * automatic cleanup is not desired.
     */
    public SatelliteDataBinding() {
        this.root = null;
        this.data = new HashMap<>();
    }

    /**
     * Attach (bind) this binding to a {@code ReadOnlyObservableList<TLE>} so that
     * automatic cleanup is enabled. This may only be called once when the
     * binding is unbound; calling when already bound throws
     * {@link IllegalStateException}.
     *
     * @param newRoot non-null observable TLE list to bind to
     * @throws NullPointerException  if newRoot is null
     * @throws IllegalStateException if this binding is already bound to a
     *                               root list
     */
    public void bind(ReadOnlyObservableList<TLE> newRoot) {
        if (newRoot == null)
            throw new NullPointerException("newRoot must not be null");
        if (this.root != null)
            throw new IllegalStateException("Binding is already attached to a root list");
        this.root = newRoot;
        this.root.subscribe(this);
    }

    /**
     * Returns {@code true} if this binding is currently attached to an observable
     * TLE list and will receive automatic cleanup notifications.
     */
    public boolean isBound() {
        return this.root != null;
    }

    /**
     * Handles removal of a TLE from the source list by deleting its associated
     * data.
     *
     * This callback method is automatically invoked by the observable TLE list
     * when a satellite is removed. It ensures that the binding doesn't retain
     * orphaned data for satellites no longer being tracked, preventing memory
     * leaks and stale data issues.
     *
     * Note: This method will only be called when this binding is subscribed to a
     * root list.
     *
     * @param tle the TLE that was removed from the source list; its associated data
     *            will be deleted from this binding. Must not be null
     * @see ArrayEvent#onElementRemoved(Object)
     * @see #clear(TLE)
     */
    @Override
    public void onElementRemoved(TLE tle) {
        clear(tle);
    }

    // Getters

    /**
     * Retrieves the data associated with a specific satellite identified by its
     * TLE.
     * <p>
     * This method looks up data using the NORAD catalog number embedded in the TLE.
     * It provides read access to data previously stored via
     * {@link #set(TLE, Object)}.
     * </p>
     * 
     * @param target the Two Line Element set identifying the satellite; must not be
     *               null. Lookup is performed using the embedded NORAD catalog
     *               number
     * @return the data associated with the specified satellite, or {@code null} if:
     *         <ul>
     *         <li>No data has been set for this satellite</li>
     *         <li>The satellite's data was cleared via {@link #clear(TLE)}</li>
     *         <li>The TLE was removed from the source list (triggering automatic
     *         cleanup)</li>
     *         </ul>
     * @throws NullPointerException if target is null
     * @see #get(int)
     * @see #set(TLE, Object)
     */
    public T get(TLE target) { return data.get(target.getSatelliteNumber()); }

    /**
     * Retrieves the data associated with a specific satellite identified by its
     * NORAD ID.
     * <p>
     * This method provides a convenient alternative to {@link #get(TLE)} when you
     * have the satellite's NORAD catalog number but not the complete TLE object.
     * </p>
     * 
     * @param noradID the NORAD catalog number uniquely identifying the satellite
     * @return the data associated with the specified satellite, or {@code null} if:
     *         <ul>
     *         <li>No data has been set for this satellite</li>
     *         <li>The satellite's data was cleared via {@link #clear(int)}</li>
     *         <li>No satellite with this NORAD ID exists in the source list</li>
     *         </ul>
     * @see #get(TLE)
     * @see #set(int, Object)
     */
    public T get(int noradID) { return data.get(noradID); }

    /**
     * Returns the number of satellites that currently have associated data in this
     * binding.
     * <p>
     * This count represents satellites with explicitly set data, not the total
     * number of satellites in the source TLE list. The count may be less than the
     * TLE list size if not all satellites have been assigned data.
     * </p>
     * 
     * @return the number of data entries in this binding; zero if no data has been
     *         set. Always non-negative
     * @see #hasAnyData()
     */
    public int getCount() { return data.size(); }

    /**
     * Checks whether this binding contains any data entries.
     * <p>
     * This is a convenience method equivalent to {@code getCount() > 0}, useful for
     * quick checks before iteration or processing operations.
     * </p>
     * 
     * @return {@code true} if at least one satellite has associated data in this
     *         binding; {@code false} if the binding is empty
     * @see #getCount()
     */
    public boolean hasAnyData() { return data.size() > 0; }

    // Setters

    /**
     * Associates data with a specific satellite identified by its TLE.
     * <p>
     * This method stores or updates the data for the specified satellite. If data
     * already exists for this satellite, it is replaced with the new value. The
     * lookup key is the NORAD catalog number embedded in the TLE.
     * </p>
     * <p>
     * <b>Nullability:</b> The data parameter can be {@code null}, effectively
     * serving as another way to clear the entry. However, using {@link #clear(TLE)}
     * is more explicit for that purpose.
     * </p>
     * <p>
     * <b>Usage Example:</b>
     * 
     * <pre>{@code
     * TLE tle = ...;
     * OverpassEvent event = new OverpassEvent(tle, enterState, leaveState);
     * binding.set(tle, event);  // Store the event
     * 
     * // Update with new event
     * OverpassEvent updatedEvent = new OverpassEvent(tle, newEnter, newLeave);
     * binding.set(tle, updatedEvent);  // Replaces previous event
     * }</pre>
     * </p>
     * 
     * @param target the Two Line Element set identifying the satellite; must not be
     *               null. The embedded NORAD catalog number is used as the storage
     *               key
     * @param data   the data to associate with this satellite; may be {@code null}
     *               to clear the entry (though {@link #clear(TLE)} is preferred for
     *               clarity)
     * @throws NullPointerException if target is null
     * @see #set(int, Object)
     * @see #get(TLE)
     * @see #clear(TLE)
     */
    public void set(TLE target, T data) { this.data.put(target.getSatelliteNumber(), data); }

    /**
     * Associates data with a specific satellite identified by its NORAD ID.
     * <p>
     * This method provides a convenient alternative to {@link #set(TLE, Object)}
     * when you have the satellite's NORAD catalog number but not the complete TLE
     * object. If data already exists for this satellite, it is replaced.
     * </p>
     * <p>
     * <b>Note:</b> Using this method doesn't validate that the NORAD ID corresponds
     * to a satellite in the source TLE list. You can store data for any NORAD ID,
     * though it's typically only meaningful for satellites actually being tracked.
     * </p>
     * 
     * @param noradID the NORAD catalog number uniquely identifying the satellite
     * @param data    the data to associate with this satellite; may be {@code null}
     *                to clear the entry (though {@link #clear(int)} is preferred
     *                for clarity)
     * @see #set(TLE, Object)
     * @see #get(int)
     * @see #clear(int)
     */
    public void set(int noradID, T data) { this.data.put(noradID, data); }

    /**
     * Removes the data associated with a specific satellite identified by its TLE.
     * <p>
     * This method explicitly deletes the data entry for the specified satellite.
     * After clearing, {@link #get(TLE)} will return {@code null} for this satellite
     * until new data is set.
     * </p>
     * <p>
     * <b>Automatic Cleanup:</b> This method is also called automatically by
     * {@link #onElementRemoved(TLE)} when a satellite is removed from the source
     * TLE list, ensuring orphaned data is cleaned up.
     * </p>
     * <p>
     * <b>Idempotent:</b> Calling this method multiple times or on a satellite
     * without data has no effect and does not throw an exception.
     * </p>
     * 
     * @param tle the Two Line Element set identifying the satellite whose data
     *            should be removed; must not be null. Uses the embedded NORAD
     *            catalog number
     * @throws NullPointerException if tle is null
     * @see #clear(int)
     * @see #set(TLE, Object)
     * @see #onElementRemoved(TLE)
     */
    public void clear(TLE tle) { data.remove(tle.getSatelliteNumber()); }

    /**
     * Removes the data associated with a specific satellite identified by its NORAD
     * ID.
     * <p>
     * This method provides a convenient alternative to {@link #clear(TLE)} when you
     * have the satellite's NORAD catalog number but not the complete TLE object.
     * After clearing, {@link #get(int)} will return {@code null} for this
     * satellite.
     * </p>
     * <p>
     * <b>Idempotent:</b> Calling this method multiple times or on a NORAD ID
     * without data has no effect and does not throw an exception.
     * </p>
     * 
     * @param noradID the NORAD catalog number identifying the satellite whose data
     *                should be removed
     * @see #clear(TLE)
     * @see #set(int, Object)
     */
    public void clear(int noradID) { data.remove(noradID); }

    /**
     * Returns an iterator over all data values in this binding.
     * <p>
     * The iterator provides access to all stored data values (not the
     * keys/satellites). This enables for-each loop syntax and stream operations
     * over the data.
     * </p>
     * <p>
     * <b>Order:</b> The iteration order is undefined and may change between calls,
     * as it depends on the internal {@code HashMap} ordering.
     * </p>
     * <p>
     * <b>Concurrent Modification:</b> The iterator will throw
     * {@code ConcurrentModificationException} if the binding is modified during
     * iteration (except via the iterator's own remove method).
     * </p>
     * <p>
     * <b>Usage Example:</b>
     * 
     * <pre>{@code
     * for (OverpassEvent event : binding) {
     *     System.out.println("Event: " + event);
     * }
     * }</pre>
     * </p>
     * 
     * @return an iterator over all data values stored in this binding; never
     *         {@code null}. The iterator may be empty if no data has been set
     * @throws ConcurrentModificationException if the binding is modified during
     *                                         iteration
     * @see Iterable#iterator()
     * @see #stream()
     */
    @Override
    public Iterator<T> iterator() { return data.values().iterator(); }

    /**
     * Returns a sequential stream over all data values in this binding.
     * <p>
     * This method provides access to Java 8+ stream operations for functional-style
     * processing of the stored data. The stream operates on data values, not
     * keys/satellites.
     * </p>
     * <p>
     * <b>Usage Example:</b>
     * 
     * <pre>{@code
     * // Collect all events into a list
     * List<OverpassEvent> events = binding.stream().collect(Collectors.toList());
     * 
     * // Filter and process events
     * binding.stream()
     *     .filter(event -> event.getDuration() > 300)
     *     .forEach(event -> System.out.println("Long pass: " + event));
     * 
     * // Count events
     * long count = binding.stream().count();
     * }</pre>
     * </p>
     * <p>
     * <b>Thread Safety:</b> The stream is not thread-safe if the binding is
     * modified during stream operations. For concurrent access, external
     * synchronization is required.
     * </p>
     * 
     * @return a sequential stream over all data values stored in this binding;
     *         never {@code null}. The stream may be empty if no data has been set
     * @see Stream
     * @see #iterator()
     */
    public Stream<T> stream() { return data.values().stream(); }
}
