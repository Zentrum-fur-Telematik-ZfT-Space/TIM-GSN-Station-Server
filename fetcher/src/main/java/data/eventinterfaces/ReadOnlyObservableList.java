/*
 * @(#)ReadOnlyObservableList.java 1.1 2026/01/14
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

import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.ListIterator;
import java.util.stream.Stream;

/**
 * A read-only observable list interface.
 * <p>
 * This interface provides a subset of the {@link List} API for querying list
 * contents while preventing structural modification by consumers. It supports
 * the observer pattern by allowing {@link ArrayEvent} listeners to be notified
 * of changes made through the underlying mutable implementation.
 * <p>
 * <strong>Design Purpose:</strong> This interface enables the principle of
 * least privilege by allowing components to observe and query a list without
 * being able to modify it. The actual list can still be modified through its
 * concrete implementation (e.g., {@link ObservableList}), but consumers holding
 * only this interface cannot perform mutations.
 * <p>
 * <strong>Observable Behavior:</strong> Implementations allow observers to
 * subscribe to change events via {@link ArrayEvent} listeners. When the
 * underlying list is modified (through its mutable interface), all registered
 * listeners are notified with appropriate callbacks for additions, removals,
 * reordering, or general changes.
 * <p>
 * <strong>Typical Usage Pattern:</strong>
 * 
 * <pre>{@code
 * public class DataManager {
 *     private ObservableList<Session> sessions = new ObservableList<>();
 * 
 *     // Expose read-only view to consumers
 *     public ReadOnlyObservableList<Session> getSessions() { return sessions; }
 * 
 *     // Internal methods can modify through the ObservableList reference
 *     private void updateSessions(List<Session> newSessions) {
 *         sessions.overrideValues(newSessions);
 *     }
 * }
 * 
 * // Consumer code
 * ReadOnlyObservableList<Session> sessions = dataManager.getSessions();
 * sessions.subscribe(new ArrayEvent<Session>() {
 *     @Override
 *     public void onElementAdded(Session session) { updateUI(session); }
 * });
 * }</pre>
 * <p>
 * <strong>Iterator and View Behavior:</strong> The behavior of iterators and
 * subLists depends on the implementation:
 * <ul>
 * <li>{@link ObservableList} returns snapshot iterators that won't throw
 * {@link java.util.ConcurrentModificationException}</li>
 * <li>SubList views may be live or snapshots depending on implementation</li>
 * <li>Consult the implementation's documentation for specific guarantees</li>
 * </ul>
 * <p>
 * <strong>Iteration and Access:</strong> All query and access methods reflect
 * the current state of the list at the time they are called. The list may be
 * modified concurrently (by code with access to the mutable interface), so
 * multiple calls may return different results.
 * <p>
 * <strong>Thread Safety:</strong> Thread safety guarantees depend on the
 * implementation. Most implementations (like {@link ObservableList}) are not
 * thread-safe and require external synchronization for concurrent access.
 * <p>
 * <strong>Null Elements:</strong> Whether null elements are supported depends
 * on the implementation. Consult the implementation's documentation for null
 * handling behavior.
 *
 * @param <T> the element type
 * @see ObservableList
 * @see ArrayEvent
 * @see List
 * 
 * @version 1.1 14th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public interface ReadOnlyObservableList<T> extends Iterable<T> {

    /**
     * Subscribes a listener to receive notifications when the list changes.
     * <p>
     * The listener will be notified of all future changes to the list until it is
     * unsubscribed via {@link #unsubscribe(ArrayEvent)}. Listeners are typically
     * invoked in the order they were subscribed, though this depends on the
     * implementation.
     * <p>
     * The listener receives callbacks for:
     * <ul>
     * <li>{@link ArrayEvent#onAnyChange()} - for any modification</li>
     * <li>{@link ArrayEvent#onElementAdded(Object)} - when elements are added</li>
     * <li>{@link ArrayEvent#onElementRemoved(Object)} - when elements are
     * removed</li>
     * <li>{@link ArrayEvent#onOrderChanged()} - when elements are reordered</li>
     * </ul>
     * <p>
     * The same listener instance can be subscribed multiple times (implementation
     * permitting), and will receive multiple notifications for each change.
     *
     * @param listener the listener to subscribe (must not be {@code null})
     * @throws NullPointerException if {@code listener} is {@code null}
     * @see #unsubscribe(ArrayEvent)
     * @see ArrayEvent
     */
    public void subscribe(ArrayEvent<T> listener);

    /**
     * Unsubscribes a previously registered listener.
     * <p>
     * Removes the listener from the subscription list so it will no longer receive
     * change notifications. If the listener was subscribed multiple times,
     * typically only one instance is removed. If the listener was never subscribed,
     * this method should have no effect.
     *
     * @param listener the listener to unsubscribe (must not be {@code null})
     * @throws NullPointerException if {@code listener} is {@code null}
     * @see #subscribe(ArrayEvent)
     */
    public void unsubscribe(ArrayEvent<T> listener);

    /**
     * Finds and returns the first element equal to the given object.
     * <p>
     * This is a convenience method that searches for an element matching the
     * provided object and returns the actual element from the list. This is useful
     * when you have a partial object or identifier and want to retrieve the full
     * element.
     * <p>
     * Equality is determined using {@link Object#equals(Object)} via
     * {@link #indexOf(Object)}, which means the comparison depends on the element
     * type's {@code equals()} implementation.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * // Find a session by ID using a partial object
     * Session query = new Session(targetId);
     * Session actual = sessionList.find(query);
     * if (actual != null) {
     *     // Work with the full session object
     *     System.out.println(actual.getName());
     * }
     * }</pre>
     *
     * @param o the object to search for; may be {@code null} if the list supports
     *          null elements
     * @return the first matching element from the list, or {@code null} if no
     *         element equals {@code o}
     * @see #indexOf(Object)
     * @see #get(int)
     */
    public default T find(Object o) {
        int index = indexOf(o);
        if (index == -1)
            return null;
        return get(index);
    }

    /**
     * Returns the number of elements in this list.
     * <p>
     * This reflects the current size at the time of the call. The list may be
     * modified concurrently (by code with access to the mutable interface), so
     * subsequent calls may return different values.
     *
     * @return the number of elements in this list (0 or greater)
     */
    public int size();

    /**
     * Returns {@code true} if the list contains no elements.
     * <p>
     * This is equivalent to checking if {@code size() == 0}.
     *
     * @return {@code true} if this list contains no elements, {@code false}
     *         otherwise
     */
    public boolean isEmpty();

    /**
     * Returns {@code true} if this list contains the specified element.
     * <p>
     * More formally, returns {@code true} if and only if this list contains at
     * least one element {@code e} such that {@code Objects.equals(o, e)}.
     * <p>
     * This method reflects the list state at the time it is called. The list may
     * change immediately after this method returns.
     *
     * @param o element whose presence in this list is to be tested; may be
     *          {@code null} if the list supports null elements
     * @return {@code true} if this list contains the specified element,
     *         {@code false} otherwise
     */
    public boolean contains(Object o);

    /**
     * Returns an iterator over the elements in this list.
     * <p>
     * <strong>Iterator Behavior:</strong> The iterator's behavior depends on the
     * implementation. Common patterns include:
     * <ul>
     * <li><strong>Snapshot iterators:</strong> Operate on a copy of the list taken
     * at iterator creation time, preventing
     * {@link java.util.ConcurrentModificationException}</li>
     * <li><strong>Fail-fast iterators:</strong> Throw
     * {@link java.util.ConcurrentModificationException} if the list is modified
     * during iteration</li>
     * </ul>
     * <p>
     * {@link ObservableList} uses snapshot iterators for safe concurrent access.
     * Consult the implementation's documentation for specific guarantees.
     * <p>
     * The iterator does not support {@link Iterator#remove()} since this is a
     * read-only interface.
     *
     * @return an iterator over the elements in this list, never {@code null}
     */
    @Override
    public Iterator<T> iterator();

    /**
     * Returns an array containing all elements in this list in proper sequence
     * (from first to last element).
     * <p>
     * The returned array is independent of the list - modifications to the array do
     * not affect the list and vice versa.
     *
     * @return an array containing all elements in this list, never {@code null};
     *         may be empty if the list is empty
     */
    public Object[] toArray();

    /**
     * Returns an array containing all elements in this list in proper sequence.
     * <p>
     * If the list fits in the specified array, it is returned in that array.
     * Otherwise, a new array is allocated with the runtime type of the specified
     * array and the size of this list.
     * <p>
     * The returned array is independent of the list - modifications to the array do
     * not affect the list and vice versa.
     *
     * @param <T> the component type of the array to contain the collection
     * @param a   the array into which the elements of this list are to be stored,
     *            if it is big enough; otherwise, a new array of the same runtime
     *            type is allocated (must not be {@code null})
     * @return an array containing all elements in this list, never {@code null}
     * @throws ArrayStoreException  if the runtime type of the specified array is
     *                              not a supertype of the runtime type of every
     *                              element in this list
     * @throws NullPointerException if the specified array is {@code null}
     */
    public <T> T[] toArray(T[] a);

    /**
     * Returns {@code true} if this list contains all elements of the specified
     * collection.
     * <p>
     * More formally, returns {@code true} if and only if this list contains every
     * element {@code e} in the collection such that {@code contains(e)} returns
     * {@code true}.
     *
     * @param c the collection to be checked for containment in this list (must not
     *          be {@code null})
     * @return {@code true} if this list contains all elements of the specified
     *         collection, {@code false} otherwise
     * @throws NullPointerException if the specified collection is {@code null}
     */
    public boolean containsAll(Collection<?> c);

    /**
     * Returns the element at the specified position in this list.
     * <p>
     * This reflects the list state at the time of the call. The element at this
     * position may change if the list is modified concurrently.
     *
     * @param index index of the element to return (0-based)
     * @return the element at the specified position in this list
     * @throws IndexOutOfBoundsException if the index is out of range
     *                                   ({@code index < 0 || index >= size()})
     */
    public T get(int index);

    /**
     * Returns the index of the first occurrence of the specified element in this
     * list, or {@code -1} if this list does not contain the element.
     * <p>
     * More formally, returns the lowest index {@code i} such that
     * {@code Objects.equals(o, get(i))}, or {@code -1} if there is no such index.
     *
     * @param o element to search for; may be {@code null} if the list supports null
     *          elements
     * @return the index of the first occurrence of the specified element in this
     *         list, or {@code -1} if not found
     */
    public int indexOf(Object o);

    /**
     * Returns the index of the last occurrence of the specified element in this
     * list, or {@code -1} if this list does not contain the element.
     * <p>
     * More formally, returns the highest index {@code i} such that
     * {@code Objects.equals(o, get(i))}, or {@code -1} if there is no such index.
     *
     * @param o element to search for; may be {@code null} if the list supports null
     *          elements
     * @return the index of the last occurrence of the specified element in this
     *         list, or {@code -1} if not found
     */
    public int lastIndexOf(Object o);

    /**
     * Returns a list iterator over the elements in this list in proper sequence.
     * <p>
     * <strong>Iterator Behavior:</strong> The iterator's behavior (snapshot vs
     * fail-fast) depends on the implementation. See {@link #iterator()} for
     * details.
     * <p>
     * The iterator does not support modification operations
     * ({@link ListIterator#remove()}, {@link ListIterator#set(Object)},
     * {@link ListIterator#add(Object)}) since this is a read-only interface.
     * Calling these methods may throw {@link UnsupportedOperationException}.
     *
     * @return a list iterator over the elements in this list (in proper sequence),
     *         never {@code null}
     */
    public ListIterator<T> listIterator();

    /**
     * Returns a list iterator over the elements in this list, starting at the
     * specified position in the list.
     * <p>
     * The specified index indicates the first element that would be returned by an
     * initial call to {@link ListIterator#next()}. An initial call to
     * {@link ListIterator#previous()} would return the element with the specified
     * index minus one.
     * <p>
     * <strong>Iterator Behavior:</strong> The iterator's behavior (snapshot vs
     * fail-fast) depends on the implementation. See {@link #iterator()} for
     * details.
     * <p>
     * The iterator does not support modification operations since this is a
     * read-only interface.
     *
     * @param index index of the first element to be returned from the list iterator
     *              (by a call to {@link ListIterator#next()})
     * @return a list iterator over the elements in this list, starting at the
     *         specified position, never {@code null}
     * @throws IndexOutOfBoundsException if the index is out of range
     *                                   ({@code index < 0 || index > size()})
     */
    public ListIterator<T> listIterator(int index);

    /**
     * Returns a view of the portion of this list between the specified indices.
     * <p>
     * Returns a list containing the elements from {@code fromIndex} (inclusive) to
     * {@code toIndex} (exclusive). If {@code fromIndex} and {@code toIndex} are
     * equal, the returned list is empty.
     * <p>
     * <strong>View Behavior:</strong> Whether the returned list is a live view or a
     * snapshot depends on the implementation. Common patterns include:
     * <ul>
     * <li><strong>Live view:</strong> Changes to the returned list affect the
     * backing list and vice versa (standard {@link List#subList(int, int)}
     * behavior)</li>
     * <li><strong>Snapshot:</strong> The returned list is independent and doesn't
     * reflect subsequent changes to the original list</li>
     * </ul>
     * <p>
     * Consult the implementation's documentation for specific guarantees. Note that
     * even if a live view is returned, it typically cannot be modified through this
     * read-only interface.
     *
     * @param fromIndex low endpoint (inclusive) of the subList
     * @param toIndex   high endpoint (exclusive) of the subList
     * @return a view of the specified range within this list, never {@code null};
     *         may be empty if {@code fromIndex == toIndex}
     * @throws IndexOutOfBoundsException for an illegal endpoint index value
     *                                   ({@code fromIndex < 0 || toIndex > size() || fromIndex > toIndex})
     */
    public List<T> subList(int fromIndex, int toIndex);

    /**
     * Returns a sequential {@link Stream} over the elements in this list.
     * <p>
     * The stream operates on the list's state at the time the stream is created.
     * Subsequent modifications to the list may or may not be reflected in the
     * stream, depending on when the stream operations are executed and whether the
     * implementation uses snapshots.
     * <p>
     * The stream does not support modification operations since this is a read-only
     * interface.
     *
     * @return a sequential stream over the elements in this list, never
     *         {@code null}
     * @see Stream
     */
    public Stream<T> stream();
}
