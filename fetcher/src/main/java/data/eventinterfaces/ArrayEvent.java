/*
 * @(#)ArrayEvent.java 1.1 2026/01/14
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
package data.eventinterfaces;

/**
 * Event listener interface for observing changes to an array-like structure.
 * <p>
 * This interface provides a flexible callback mechanism for monitoring
 * modifications to collections that behave like arrays. Listeners can be
 * notified of specific change types (additions, removals, reordering) or can
 * receive generic change notifications when detailed information is
 * unavailable.
 * <p>
 * Implementations may override any subset of the provided callback methods
 * based on their specific requirements. All methods have default no-op
 * implementations, allowing listeners to selectively handle only the events
 * they care about.
 * <p>
 * <strong>Callback Semantics:</strong>
 * <ul>
 * <li>{@link #onAnyChange()} may be called independently or in addition to
 * specific callbacks, depending on the implementation</li>
 * <li>Multiple callbacks may be invoked for a single logical change
 * operation</li>
 * <li>The order of callback invocations is implementation-dependent</li>
 * </ul>
 * <p>
 * <strong>Thread Safety:</strong> Implementations should be prepared to handle
 * callbacks on any thread, depending on the observable collection's threading
 * model.
 * 
 * @param <T> the type of elements contained in the array
 * @see ObservableList
 * 
 * @version 1.1 14th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public interface ArrayEvent<T> {

    /**
     * Called when the array changes in an unspecified way.
     * <p>
     * This callback serves as a catch-all notification when detailed change
     * information is not available or when the change is too complex to describe
     * with the specific callbacks. It may be invoked:
     * <ul>
     * <li>As the only notification for a change</li>
     * <li>In addition to specific callbacks like
     * {@link #onElementAdded(Object)}</li>
     * <li>When multiple elements are modified simultaneously</li>
     * <li>When the underlying structure is completely replaced</li>
     * </ul>
     * <p>
     * Listeners that need to respond to any modification, regardless of type,
     * should implement this method. Those requiring detailed change information
     * should rely on the specific callback methods instead.
     * <p>
     * The default implementation does nothing.
     */
    default void onAnyChange() {}

    /**
     * Called when an element is added to the array.
     * <p>
     * This callback is invoked when a new element is inserted into the collection.
     * The exact position of insertion is not specified by this interface, though
     * implementations may provide this information through other means.
     * <p>
     * Note that this callback may be invoked multiple times if several elements are
     * added in a single operation, with one invocation per element.
     *
     * @param element the element that was added; may be {@code null} if the
     *                collection permits null elements
     */
    default void onElementAdded(T element) {}

    /**
     * Called when an element is removed from the array.
     * <p>
     * This callback is invoked when an element is deleted from the collection. The
     * exact position from which the element was removed is not specified by this
     * interface, though implementations may provide this information through other
     * means.
     * <p>
     * Note that this callback may be invoked multiple times if several elements are
     * removed in a single operation, with one invocation per element.
     *
     * @param element the element that was removed; may be {@code null} if the
     *                collection permits null elements
     */
    default void onElementRemoved(T element) {}

    /**
     * Called when the order of elements in the array changes.
     * <p>
     * This callback is invoked when elements are rearranged within the collection
     * without any elements being added or removed. The total number of elements
     * remains constant, but their relative positions have been modified.
     * <p>
     * Common scenarios that trigger this callback include:
     * <ul>
     * <li>Explicit sorting operations</li>
     * <li>Manual reordering by moving elements to different indices</li>
     * <li>Swapping elements</li>
     * <li>Reversing the array</li>
     * </ul>
     * <p>
     * This callback does not provide information about which elements moved or
     * their new positions. Listeners requiring this detail should query the
     * collection's current state directly.
     * <p>
     * The default implementation does nothing.
     */
    default void onOrderChanged() {}
}
