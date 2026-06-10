/*
 * @(#)ObservableList.java 1.1 2026/01/14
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

import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.ListIterator;
import java.util.stream.Stream;

/**
 * A {@link List} implementation that allows observers to be notified about
 * changes to its contents.
 * <p>
 * {@code ObservableList} supports subscribing {@link ArrayEvent} listeners
 * which are notified when elements are added, removed, reordered, or when the
 * list changes in an unspecified way. This enables reactive programming
 * patterns where UI components or other subsystems can automatically update in
 * response to data changes.
 * <p>
 * This class implements both {@link List} and {@link ReadOnlyObservableList},
 * allowing read-only access to be exposed where mutation should be restricted.
 * This dual implementation supports the principle of least privilege by
 * enabling consumers to work with a restricted interface when modification is
 * not needed.
 * <p>
 * <strong>Event Notification Pattern:</strong> When the list is modified,
 * listeners are notified in the following order:
 * <ol>
 * <li>{@link ArrayEvent#onAnyChange()} - always called first for any
 * modification</li>
 * <li>Specific callbacks ({@link ArrayEvent#onElementAdded(Object)},
 * {@link ArrayEvent#onElementRemoved(Object)}) for each affected element</li>
 * <li>{@link ArrayEvent#onOrderChanged()} - called if reordering occurred</li>
 * </ol>
 * <p>
 * <strong>Iterator Behavior:</strong> Iterators returned by
 * {@link #iterator()}, {@link #listIterator()}, and {@link #listIterator(int)}
 * operate on snapshots of the list taken at the time of iterator creation. This
 * prevents {@link java.util.ConcurrentModificationException} but means changes
 * made during iteration won't be reflected in the iterator and iterator
 * modifications won't affect the underlying list.
 * <p>
 * <strong>Thread Safety:</strong> This class is <strong>not fully
 * thread-safe</strong>. While {@link #getElements()} is synchronized, most
 * operations are not. External synchronization is required for concurrent
 * access from multiple threads.
 * <p>
 * <strong>Null Elements:</strong> This list supports null elements. However,
 * notification methods skip null elements to prevent
 * {@link NullPointerException} in listeners.
 * <p>
 * <strong>Performance Characteristics:</strong> Uses {@link LinkedList} as
 * backing storage, providing O(1) insertion/removal at both ends but O(n)
 * random access.
 *
 * @param <T> the type of elements held in this list
 * @see ArrayEvent
 * @see ReadOnlyObservableList
 * @see ObservableValue
 * 
 * @version 1.1 14th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class ObservableList<T> implements List<T>, ReadOnlyObservableList<T> {

    /**
     * Internal storage of list elements.
     * <p>
     * A {@link LinkedList} is used to provide efficient insertion and removal at
     * arbitrary positions, which is common in observable list scenarios.
     */
    protected LinkedList<T> elements = new LinkedList<>();

    /**
     * Registered listeners receiving change notifications.
     * <p>
     * Listeners are notified in the order they were subscribed. All listeners are
     * invoked for each change event, even if earlier listeners throw exceptions.
     */
    private LinkedList<ArrayEvent<T>> listeners = new LinkedList<>();

    /**
     * Creates an empty {@code ObservableList}.
     * <p>
     * The list is initialized with no elements and no listeners. Use
     * {@link #subscribe(ArrayEvent)} to register change listeners.
     */
    public ObservableList() {}

    /**
     * Creates an {@code ObservableList} initialized with the given elements.
     * <p>
     * The elements are added to the list in iteration order. No change
     * notifications are fired during construction since no listeners can be
     * registered yet.
     *
     * @param initialElements initial elements to populate the list (must not be
     *                        {@code null})
     * @throws NullPointerException if {@code initialElements} is {@code null}
     */
    public ObservableList(Collection<? extends T> initialElements) {
        elements.addAll(initialElements);
    }

    /**
     * Registers a listener to receive change notifications.
     * <p>
     * The listener will be notified of all future changes to this list until it is
     * unsubscribed via {@link #unsubscribe(ArrayEvent)}. Listeners are invoked in
     * the order they were subscribed.
     * <p>
     * The same listener instance can be subscribed multiple times, and will receive
     * multiple notifications for each change.
     *
     * @param listener the listener to subscribe (must not be {@code null})
     * @throws NullPointerException if {@code listener} is {@code null}
     * @see #unsubscribe(ArrayEvent)
     */
    public void subscribe(ArrayEvent<T> listener) { listeners.add(listener); }

    /**
     * Unregisters a previously subscribed listener.
     * <p>
     * Removes the first occurrence of the specified listener from the subscription
     * list. If the listener was subscribed multiple times, only one instance is
     * removed. If the listener was never subscribed, this method has no effect.
     *
     * @param listener the listener to unsubscribe (must not be {@code null})
     * @throws NullPointerException if {@code listener} is {@code null}
     * @see #subscribe(ArrayEvent)
     */
    public void unsubscribe(ArrayEvent<T> listener) { listeners.remove(listener); }

    /**
     * Notifies listeners that the list changed in an unspecified way.
     * <p>
     * This method invokes {@link ArrayEvent#onAnyChange()} on all registered
     * listeners. It is called as part of every modification operation, typically
     * before more specific notifications.
     */
    protected void invokeAny() { listeners.forEach(ArrayEvent::onAnyChange); }

    /**
     * Notifies listeners that a single element was added.
     * <p>
     * Invokes {@link ArrayEvent#onElementAdded(Object)} on all registered
     * listeners. If the element is {@code null}, no notifications are fired to
     * prevent potential {@link NullPointerException} in listeners.
     *
     * @param t the added element; if {@code null}, notifications are skipped
     */
    protected void invokeAdd(T t) {
        if (t != null)
            listeners.forEach(listener -> listener.onElementAdded(t));
    }

    /**
     * Notifies listeners that multiple elements were added.
     * <p>
     * Invokes {@link #invokeAdd(Object)} for each element in the collection. If the
     * collection is {@code null} or empty, no notifications are fired. Null
     * elements within the collection are skipped.
     *
     * @param e the added elements; may be {@code null} or empty
     */
    protected void invokeAdd(Collection<? extends T> e) {
        if (e != null && e.size() > 0)
            e.forEach(this::invokeAdd);
    }

    /**
     * Notifies listeners that a single element was removed.
     * <p>
     * Invokes {@link ArrayEvent#onElementRemoved(Object)} on all registered
     * listeners. If the element is {@code null}, no notifications are fired to
     * prevent potential {@link NullPointerException} in listeners.
     *
     * @param t the removed element; if {@code null}, notifications are skipped
     */
    protected void invokeRemove(T t) {
        if (t != null)
            listeners.forEach(listener -> listener.onElementRemoved(t));
    }

    /**
     * Notifies listeners that multiple elements were removed.
     * <p>
     * Invokes {@link #invokeRemove(Object)} for each element in the collection. If
     * the collection is {@code null} or empty, no notifications are fired. Null
     * elements within the collection are skipped.
     *
     * @param e the removed elements; may be {@code null} or empty
     */
    protected void invokeRemove(Collection<? extends T> e) {
        if (e != null && e.size() > 0)
            e.forEach(this::invokeRemove);
    }

    /**
     * Notifies listeners that the order of elements changed.
     * <p>
     * Invokes {@link ArrayEvent#onOrderChanged()} on all registered listeners. This
     * notification indicates that elements were rearranged without any additions or
     * removals (though it may accompany such changes).
     */
    protected void invokeOrderChanged() { listeners.forEach(ArrayEvent::onOrderChanged); }

    /**
     * Returns the underlying element list.
     * <p>
     * This method provides synchronized access to the internal element storage,
     * preventing concurrent modifications during read operations. However, note
     * that modifications to the returned list bypass event notifications and should
     * be avoided.
     *
     * @return the internal element list, never {@code null}
     * @implNote Subclasses can override this method to provide custom storage or
     *           additional synchronization logic
     */
    protected synchronized LinkedList<T> getElements() { return elements; }

    /**
     * Replaces this list's contents with the given values if they differ.
     * <p>
     * This method compares the current list contents with the provided collection
     * and updates the list only if differences are detected. When changes occur,
     * appropriate event notifications are fired:
     * <ul>
     * <li>{@link ArrayEvent#onAnyChange()} - always fired first</li>
     * <li>{@link ArrayEvent#onElementAdded(Object)} - for each new element</li>
     * <li>{@link ArrayEvent#onElementRemoved(Object)} - for each removed
     * element</li>
     * <li>{@link ArrayEvent#onOrderChanged()} - if reordering occurred</li>
     * </ul>
     * <p>
     * This method is particularly useful for synchronizing the list with external
     * data sources, as it intelligently determines what changed and notifies
     * listeners accordingly.
     *
     * @param c the new list contents (must not be {@code null})
     * @return {@code true} if the list was modified (elements added, removed, or
     *         reordered), {@code false} if the list already matched the provided
     *         contents
     * @throws NullPointerException if {@code c} is {@code null}
     * @see ListUpdateInfo#compareArrays(List, List)
     */
    public boolean overrideValues(List<T> c) {
        ListUpdateInfo<T> change = ListUpdateInfo.compareArrays(getElements(), c);

        if (!change.wasModified())
            return false;
        getElements().clear();
        getElements().addAll(c);
        invokeAny();
        invokeAdd(change.getNewElements());
        invokeRemove(change.getRemovedElements());
        if (change.wasReordered())
            invokeOrderChanged();
        return true;
    }

    /**
     * Creates a shallow copy of the current list elements.
     * <p>
     * This method is used internally to provide snapshot iterators that won't throw
     * {@link java.util.ConcurrentModificationException}. The elements themselves
     * are not cloned, only the list structure is copied.
     *
     * @return a snapshot of the current elements as a new list, never {@code null}
     */
    private List<T> cloneObservableList() {
        List<T> newList = new LinkedList<>();
        for (T element : getElements()) {
            newList.add(element);
        }
        return newList;
    }

    /**
     * Compares this list to another object for equality.
     * <p>
     * Delegates comparison to the underlying element list. Two
     * {@code ObservableList} instances are equal if their element lists are equal
     * according to {@link List#equals(Object)} semantics.
     *
     * @param obj the object to compare with; may be {@code null}
     * @return {@code true} if the objects are equal, {@code false} otherwise
     */
    @Override
    public boolean equals(Object obj) { return getElements().equals(obj); }

    /**
     * Returns the hash code of the underlying element list.
     * <p>
     * The hash code is computed by the backing {@link LinkedList} and is consistent
     * with {@link #equals(Object)}.
     *
     * @return the hash code value for this list
     */
    public int hashCode() { return getElements().hashCode(); }

    // Mutating List operations with event notifications

    /**
     * Appends the specified element to the end of this list.
     * <p>
     * If the element is successfully added, listeners are notified via
     * {@link #invokeAny()} and {@link #invokeAdd(Object)}.
     *
     * @param t element to be appended to this list; may be {@code null}
     * @return {@code true} (as specified by {@link Collection#add(Object)})
     */
    @Override
    public boolean add(T t) {
        boolean result = getElements().add(t);
        if (result) {
            invokeAny();
            invokeAdd(t);
        }
        return result;
    }

    /**
     * Removes the first occurrence of the specified element from this list.
     * <p>
     * If the element is found and removed, listeners are notified via
     * {@link #invokeAny()} and {@link #invokeRemove(Object)}.
     *
     * @param o element to be removed from this list, if present
     * @return {@code true} if this list contained the specified element
     */
    @Override
    public boolean remove(Object o) {
        boolean result = getElements().remove(o);
        if (result) {
            invokeAny();
            invokeRemove((T) o);
        }
        return result;
    }

    /**
     * Appends all elements in the specified collection to the end of this list.
     * <p>
     * If any elements are added, listeners are notified via {@link #invokeAny()}
     * and {@link #invokeAdd(Collection)} (which calls {@link #invokeAdd(Object)}
     * for each element).
     *
     * @param c collection containing elements to be added to this list
     * @return {@code true} if this list changed as a result of the call
     * @throws NullPointerException if the specified collection is {@code null}
     */
    @Override
    public boolean addAll(Collection<? extends T> c) {
        boolean result = getElements().addAll(c);
        if (result) {
            invokeAny();
            invokeAdd(c);
        }
        return result;
    }

    /**
     * Inserts all elements in the specified collection into this list at the
     * specified position.
     * <p>
     * If any elements are added, listeners are notified via {@link #invokeAny()}
     * and {@link #invokeAdd(Collection)}.
     *
     * @param index index at which to insert the first element from the specified
     *              collection
     * @param c     collection containing elements to be added to this list
     * @return {@code true} if this list changed as a result of the call
     * @throws IndexOutOfBoundsException if the index is out of range
     * @throws NullPointerException      if the specified collection is {@code null}
     */
    @Override
    public boolean addAll(int index, Collection<? extends T> c) {
        boolean result = getElements().addAll(index, c);
        if (result) {
            invokeAny();
            invokeAdd(c);
        }
        return result;
    }

    /**
     * Removes from this list all of its elements that are contained in the
     * specified collection.
     * <p>
     * If any elements are removed, listeners are notified via {@link #invokeAny()}
     * and {@link #invokeRemove(Collection)}.
     *
     * @param c collection containing elements to be removed from this list
     * @return {@code true} if this list changed as a result of the call
     * @throws NullPointerException if the specified collection is {@code null}
     */
    @Override
    public boolean removeAll(Collection<?> c) {
        boolean result = getElements().removeAll(c);
        if (result) {
            invokeAny();
            invokeRemove((Collection<? extends T>) c);
        }
        return result;
    }

    /**
     * Retains only the elements in this list that are contained in the specified
     * collection.
     * <p>
     * If any elements are removed, listeners are notified via {@link #invokeAny()}
     * and {@link #invokeRemove(Collection)} with the collection of removed
     * elements.
     * <p>
     *
     * @param c collection containing elements to be retained in this list
     * @return {@code result} flag indicating if elements have been removed
     * @throws NullPointerException if the specified collection is {@code null}
     */
    @Override
    public boolean retainAll(Collection<?> c) {
        List<T> old = new ArrayList<>(getElements().size());
        old.addAll(getElements());
        boolean result = getElements().retainAll(c);
        if (result) {
            // we remove all elements that remain, so we get the ones that were removed
            old.removeAll(getElements());
            invokeAny();
            invokeRemove(old);
        }
        return result;
    }

    /**
     * Removes all elements from this list.
     * <p>
     * Listeners are notified via {@link #invokeAny()} and
     * {@link #invokeRemove(Collection)} with the collection of all previously
     * contained elements.
     */
    @Override
    public void clear() {
        List<T> old = new ArrayList<>(getElements().size());
        old.addAll(getElements());
        getElements().clear();
        invokeAny();
        invokeRemove(old);
    }

    /**
     * Replaces the element at the specified position in this list with the
     * specified element.
     * <p>
     * Listeners are notified via {@link #invokeAny()},
     * {@link #invokeRemove(Object)} for the old element, and
     * {@link #invokeAdd(Object)} for the new element.
     *
     * @param index   index of the element to replace
     * @param element element to be stored at the specified position
     * @return the element previously at the specified position
     * @throws IndexOutOfBoundsException if the index is out of range
     */
    @Override
    public T set(int index, T element) {
        T old = getElements().set(index, element);
        invokeAny();
        invokeRemove(old);
        invokeAdd(element);
        return old;
    }

    /**
     * Inserts the specified element at the specified position in this list.
     * <p>
     * Shifts the element currently at that position (if any) and any subsequent
     * elements to the right. Listeners are notified via {@link #invokeAny()} and
     * {@link #invokeAdd(Object)}.
     *
     * @param index   index at which the specified element is to be inserted
     * @param element element to be inserted
     * @throws IndexOutOfBoundsException if the index is out of range
     */
    @Override
    public void add(int index, T element) {
        getElements().add(index, element);
        invokeAny();
        invokeAdd(element);
    }

    /**
     * Removes the element at the specified position in this list.
     * <p>
     * Shifts any subsequent elements to the left. Listeners are notified via
     * {@link #invokeAny()} and {@link #invokeRemove(Object)}.
     *
     * @param index the index of the element to be removed
     * @return the element previously at the specified position
     * @throws IndexOutOfBoundsException if the index is out of range
     */
    @Override
    public T remove(int index) {
        T element = getElements().remove(index);
        invokeAny();
        invokeRemove(element);
        return element;
    }

    // Read-only List operations

    /**
     * Returns the number of elements in this list.
     *
     * @return the number of elements in this list
     */
    @Override
    public int size() { return getElements().size(); }

    /**
     * Returns {@code true} if this list contains no elements.
     *
     * @return {@code true} if this list contains no elements
     */
    @Override
    public boolean isEmpty() { return getElements().isEmpty(); }

    /**
     * Returns {@code true} if this list contains the specified element.
     *
     * @param o element whose presence in this list is to be tested
     * @return {@code true} if this list contains the specified element
     */
    @Override
    public boolean contains(Object o) { return getElements().contains(o); }

    /**
     * Returns an iterator over a snapshot of the current elements.
     * <p>
     * The iterator operates on a copy of the list taken at the time this method is
     * called. Changes to the original list after iterator creation are not
     * reflected in the iterator, and modifications via the iterator (if supported)
     * do not affect the underlying observable list.
     * <p>
     * This snapshot approach prevents
     * {@link java.util.ConcurrentModificationException} but means the iterator may
     * represent stale data if the list is modified during iteration.
     *
     * @return an iterator over a snapshot of the elements in this list
     */
    @Override
    public Iterator<T> iterator() { return cloneObservableList().iterator(); }

    /**
     * Returns an array containing all elements in this list in proper sequence.
     *
     * @return an array containing all elements in this list
     */
    @Override
    public Object[] toArray() { return getElements().toArray(); }

    /**
     * Returns an array containing all elements in this list in proper sequence.
     *
     * @param a the array into which the elements of this list are to be stored
     * @return an array containing the elements of this list
     * @throws ArrayStoreException  if the runtime type of the specified array is
     *                              not a supertype of the runtime type of every
     *                              element in this list
     * @throws NullPointerException if the specified array is {@code null}
     */
    @Override
    public <TOther> TOther[] toArray(TOther[] a) { return getElements().toArray(a); }

    /**
     * Returns {@code true} if this list contains all elements of the specified
     * collection.
     *
     * @param c collection to be checked for containment in this list
     * @return {@code true} if this list contains all elements of the specified
     *         collection
     * @throws NullPointerException if the specified collection is {@code null}
     */
    @Override
    public boolean containsAll(Collection<?> c) { return getElements().containsAll(c); }

    /**
     * Returns the element at the specified position in this list.
     *
     * @param index index of the element to return
     * @return the element at the specified position
     * @throws IndexOutOfBoundsException if the index is out of range
     */
    @Override
    public T get(int index) { return getElements().get(index); }

    /**
     * Returns the index of the first occurrence of the specified element.
     *
     * @param o element to search for
     * @return the index of the first occurrence, or -1 if not found
     */
    @Override
    public int indexOf(Object o) { return getElements().indexOf(o); }

    /**
     * Returns the index of the last occurrence of the specified element.
     *
     * @param o element to search for
     * @return the index of the last occurrence, or -1 if not found
     */
    @Override
    public int lastIndexOf(Object o) { return getElements().lastIndexOf(o); }

    /**
     * Returns a list iterator over a snapshot of the current elements.
     * <p>
     * The iterator operates on a copy of the list taken at the time this method is
     * called. See {@link #iterator()} for details on snapshot behavior.
     *
     * @return a list iterator over a snapshot of the elements in this list
     */
    @Override
    public ListIterator<T> listIterator() { return cloneObservableList().listIterator(); }

    /**
     * Returns a list iterator over a snapshot of the current elements, starting at
     * the specified position.
     * <p>
     * The iterator operates on a copy of the list taken at the time this method is
     * called. See {@link #iterator()} for details on snapshot behavior.
     *
     * @param index index of the first element to be returned from the list iterator
     * @return a list iterator over a snapshot of the elements in this list,
     *         starting at the specified position
     * @throws IndexOutOfBoundsException if the index is out of range
     */
    @Override
    public ListIterator<T> listIterator(int index) {
        return cloneObservableList().listIterator(index);
    }

    /**
     * Returns a view of the portion of this list between the specified indices.
     * <p>
     * <strong>Warning:</strong> Unlike the iterators, this returns a live view of
     * the underlying list, not a snapshot. Modifications to the sublist will affect
     * the main list, but will bypass event notifications.
     *
     * @param fromIndex low endpoint (inclusive) of the subList
     * @param toIndex   high endpoint (exclusive) of the subList
     * @return a view of the specified range within this list
     * @throws IndexOutOfBoundsException for an illegal endpoint index value
     */
    @Override
    public List<T> subList(int fromIndex, int toIndex) {
        return getElements().subList(fromIndex, toIndex);
    }

    /**
     * Returns a sequential stream with this list as its source.
     *
     * @return a sequential stream over the elements in this list
     */
    @Override
    public Stream<T> stream() { return getElements().stream(); }
}
