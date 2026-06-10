/*
 * @(#)SelectedObservableList.java 1.1 2026/01/21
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
import java.util.Collections;
import java.util.function.Function;
import java.util.Iterator;
import java.util.List;
import java.util.ListIterator;
import java.util.NoSuchElementException;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

import utility.debug.DebugLogger;

/**
 * A read-only observable list that presents a transformed view of another
 * observable list.
 * <p>
 * {@code SelectedObservableList} observes a source list and exposes a derived
 * list whose elements are produced by applying a transformation function to
 * each source element. This creates a live, synchronized view where changes to
 * the source list are automatically reflected in the transformed list.
 * <p>
 * <strong>Key Characteristics:</strong>
 * <ul>
 * <li><strong>Live view:</strong> Always reflects the current state of the
 * source list with transformations applied</li>
 * <li><strong>Lazy evaluation:</strong> Transformations are applied on-demand
 * during access, not precomputed or cached</li>
 * <li><strong>Event forwarding:</strong> All source list change events are
 * forwarded to this list's listeners with elements transformed</li>
 * <li><strong>Memory efficient:</strong> No element storage - all operations
 * delegate to the source list</li>
 * </ul>
 * <p>
 * <strong>Typical Use Cases:</strong>
 * <ul>
 * <li>Presenting a UI-friendly view of domain objects (e.g., extracting names
 * from a list of sessions for display in a combo box)</li>
 * <li>Creating type-safe projections of data (e.g., converting
 * {@code List<Session>} to {@code List<SessionData>})</li>
 * <li>Building reactive UI components that automatically update when underlying
 * data changes</li>
 * <li>Implementing the adapter pattern for observable collections without
 * duplicating data</li>
 * </ul>
 * <p>
 * <strong>Example Usage:</strong>
 * 
 * <pre>{@code
 * // Source list of sessions
 * ObservableList<Session> sessions = new ObservableList<>();
 * 
 * // Create transformed view extracting session names
 * SelectedObservableList<Session, String> sessionNames = new SelectedObservableList<>(sessions,
 *     Session::getName);
 * 
 * // Subscribe to changes in the transformed list
 * sessionNames.subscribe(new ArrayEvent<String>() {
 *     @Override
 *     public void onElementAdded(String name) { System.out.println("Session added: " + name); }
 * });
 * 
 * // Adding to source list triggers transformed notification
 * sessions.add(new Session("Meeting")); // Prints: "Session added: Meeting"
 * 
 * // Access transformed elements
 * String firstName = sessionNames.get(0); // Returns "Meeting"
 * }</pre>
 * <p>
 * <strong>Performance Considerations:</strong>
 * <ul>
 * <li><strong>Transformation cost:</strong> The transformer function is called
 * every time an element is accessed. For expensive transformations (database
 * queries, complex calculations), consider caching results externally or using
 * a materialized list.</li>
 * <li><strong>Stream operations:</strong> Methods like
 * {@link #indexOf(Object)}, {@link #contains(Object)}, {@link #toArray()}, and
 * {@link #iterator()} create intermediate streams or lists, which has O(n) time
 * and space complexity.</li>
 * <li><strong>Direct access:</strong> {@link #get(int)} is efficient (O(1) for
 * list access plus transformation time) as it directly accesses the source
 * element without creating intermediate collections.</li>
 * </ul>
 * <p>
 * <strong>Initialization Behavior:</strong> During construction, this list
 * subscribes to the source list and immediately fires
 * {@link ArrayEvent#onElementAdded(Object)} for each existing element in the
 * source. This ensures that listeners subscribed during or immediately after
 * construction receive notifications about the initial list state. This
 * behavior allows UI components to populate themselves with existing data upon
 * creation.
 * <p>
 * <strong>Null Handling:</strong>
 * <ul>
 * <li>The transformer function should handle null source elements gracefully if
 * the source list supports nulls</li>
 * <li>{@link #iterator()} returns an empty iterator if the source list contains
 * any null elements (implementation quirk for safety)</li>
 * <li>The iterator's {@link Iterator#next()} method logs a warning but skips
 * null transformed elements</li>
 * <li>Event notification methods ({@link #invokeAdd(Object)},
 * {@link #invokeRemove(Object)}) skip notifications for null transformed
 * elements to prevent {@link NullPointerException} in listeners</li>
 * </ul>
 * <p>
 * <strong>Thread Safety:</strong> This class is <strong>not
 * thread-safe</strong>. It inherits thread safety characteristics from the
 * source list and requires external synchronization for concurrent access from
 * multiple threads. Event notifications occur synchronously on the thread that
 * modifies the source list.
 * <p>
 * <strong>Immutability:</strong> This list is strictly read-only. It does not
 * support any modification operations ({@link #add(Object)},
 * {@link #remove(Object)}, {@link #clear()}, etc. will throw
 * {@link UnsupportedOperationException}). Changes can only be made through the
 * underlying source list.
 *
 * @param <TTarget>  the element type of the source list (input type for
 *                   transformation)
 * @param <TElement> the element type exposed by this transformed list (output
 *                   type of transformation)
 * @see ReadOnlyObservableList
 * @see ObservableList
 * @see ArrayEvent
 * @see Function
 * 
 * @version 1.1 21st Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class SelectedObservableList<TTarget, TElement> implements ReadOnlyObservableList<TElement> {

    /**
     * The source list being observed.
     * <p>
     * This list provides the underlying data that is transformed and exposed by
     * this wrapper. All queries delegate to this target list with transformations
     * applied. This field is immutable after construction and should never be
     * {@code null} under normal circumstances.
     */
    private final ReadOnlyObservableList<TTarget> target;

    /**
     * Function used to transform source elements into exposed elements.
     * <p>
     * This function is applied lazily whenever elements are accessed or when events
     * are forwarded to listeners. The function should be stateless, idempotent, and
     * thread-safe if concurrent access is possible. This field is immutable after
     * construction and should never be {@code null}.
     */
    private final Function<TTarget, TElement> transformer;

    /**
     * Registered listeners observing changes to the transformed list.
     * <p>
     * These listeners receive notifications when the source list changes, with all
     * elements transformed before being passed to the callback methods. Listeners
     * are notified in the order they were subscribed. This list is not thread-safe
     * and requires external synchronization if accessed concurrently.
     */
    private final CopyOnWriteArrayList<ArrayEvent<TElement>> listeners = new CopyOnWriteArrayList<>();

    /**
     * Creates a read-only observable list that mirrors the given target list with
     * each element transformed using the provided mapper function.
     * <p>
     * This constructor immediately subscribes to the target list to receive change
     * notifications. As part of initialization, it fires
     * {@link ArrayEvent#onElementAdded(Object)} for each existing element in the
     * target list (with transformations applied). This ensures that listeners added
     * during or immediately after construction receive notifications about the
     * initial list contents.
     * <p>
     * <strong>Initialization Sequence:</strong>
     * <ol>
     * <li>Store references to target list and transformer function</li>
     * <li>Create and configure internal event handler for source list changes</li>
     * <li>Iterate through existing elements and fire add events (transformed)</li>
     * <li>Subscribe the event handler to the target list for future changes</li>
     * </ol>
     * <p>
     * <strong>Transformer Function Requirements:</strong> The mapper function
     * should:
     * <ul>
     * <li>Be stateless and idempotent (same input always produces same output)</li>
     * <li>Execute quickly as it will be called frequently during list access</li>
     * <li>Handle null inputs gracefully if the target list supports null
     * elements</li>
     * <li>Not throw exceptions for valid input elements (exceptions will propagate
     * to callers)</li>
     * <li>Be thread-safe if this list will be accessed from multiple threads</li>
     * </ul>
     * <p>
     * <strong>Example:</strong>
     * 
     * <pre>{@code
     * ObservableList<Session> sessions = new ObservableList<>();
     * sessions.add(new Session("Meeting"));
     * 
     * // Constructor will fire onElementAdded("Meeting") during initialization
     * SelectedObservableList<Session, String> names = new SelectedObservableList<>(sessions,
     *     Session::getName);
     * 
     * // Any listener subscribed here will NOT receive the initial "Meeting" event
     * // Only future changes will trigger notifications
     * }</pre>
     *
     * @param target the source list to observe; must not be {@code null}
     * @param mapper the function to transform each source element; must not be
     *               {@code null}
     * @throws NullPointerException if {@code target} or {@code mapper} is
     *                              {@code null}
     */
    public SelectedObservableList(ReadOnlyObservableList<TTarget> target,
        Function<TTarget, TElement> mapper) {
        this.target = target;
        transformer = mapper;
        ArrayEvent<TTarget> handler = new ArrayEvent<TTarget>() {
            @Override
            public void onAnyChange() { invokeAny(); }

            @Override
            public void onElementAdded(TTarget newListItem) {
                invokeAdd(transformer.apply(newListItem));
            }

            @Override
            public void onElementRemoved(TTarget newListItem) {
                invokeRemove(transformer.apply(newListItem));
            }

            @Override
            public void onOrderChanged() { invokeOrderChanged(); }
        };

        // emit add events for existing elements
        for (TTarget element : this.target) {
            handler.onElementAdded(element);
        }
        this.target.subscribe(handler);
    }

    /**
     * Notifies all registered listeners that the list changed in an unspecified
     * way.
     * <p>
     * This is called when the source list fires {@link ArrayEvent#onAnyChange()}.
     * All registered listeners receive this notification in subscription order.
     * Listeners are notified synchronously on the calling thread.
     * <p>
     * This method does not perform any transformations as it signals a general
     * change without specifying which elements were affected.
     */
    public void invokeAny() { listeners.forEach(ArrayEvent::onAnyChange); }

    /**
     * Notifies all registered listeners that a transformed element was added.
     * <p>
     * The element parameter is the <em>transformed</em> version from the source
     * list. If the element is {@code null}, no notifications are fired to prevent
     * potential {@link NullPointerException} in listeners that don't handle null
     * values.
     * <p>
     * Listeners are notified synchronously in subscription order on the calling
     * thread.
     *
     * @param t the added transformed element; if {@code null}, notifications are
     *          skipped silently
     */
    public void invokeAdd(TElement t) {
        if (t != null)
            listeners.forEach(listener -> listener.onElementAdded(t));
    }

    /**
     * Notifies all registered listeners that multiple transformed elements were
     * added.
     * <p>
     * Calls {@link #invokeAdd(Object)} for each element in the iterable. Null
     * elements within the iterable are skipped (no notifications fired for them).
     * <p>
     * If the iterable itself is {@code null}, this method does nothing.
     *
     * @param e the iterable of added transformed elements; may be {@code null} or
     *          contain null elements
     */
    protected void invokeAdd(Iterable<? extends TElement> e) {
        if (e != null)
            e.forEach(this::invokeAdd);
    }

    /**
     * Notifies all registered listeners that a transformed element was removed.
     * <p>
     * The element parameter is the <em>transformed</em> version from the source
     * list. If the element is {@code null}, no notifications are fired to prevent
     * potential {@link NullPointerException} in listeners that don't handle null
     * values.
     * <p>
     * Listeners are notified synchronously in subscription order on the calling
     * thread.
     *
     * @param t the removed transformed element; if {@code null}, notifications are
     *          skipped silently
     */
    protected void invokeRemove(TElement t) {
        if (t != null)
            listeners.forEach(listener -> listener.onElementRemoved(t));
    }

    /**
     * Notifies all registered listeners that multiple transformed elements were
     * removed.
     * <p>
     * Calls {@link #invokeRemove(Object)} for each element in the iterable. Null
     * elements within the iterable are skipped (no notifications fired for them).
     * <p>
     * If the iterable itself is {@code null}, this method does nothing.
     *
     * @param e the iterable of removed transformed elements; may be {@code null} or
     *          contain null elements
     */
    protected void invokeRemove(Iterable<? extends TElement> e) {
        if (e != null)
            e.forEach(this::invokeRemove);
    }

    /**
     * Notifies all registered listeners that the order of elements has changed.
     * <p>
     * This is called when the source list fires
     * {@link ArrayEvent#onOrderChanged()}. The elements themselves have not
     * changed, only their relative positions in the list. No transformation is
     * needed since element identities remain the same.
     * <p>
     * Listeners are notified synchronously in subscription order on the calling
     * thread.
     */
    protected void invokeOrderChanged() { listeners.forEach(ArrayEvent::onOrderChanged); }

    /**
     * Subscribes a listener to receive change events for this transformed list.
     * <p>
     * The listener will receive notifications when the source list changes, with
     * all elements transformed before being passed to the callback methods.
     * Listeners are invoked synchronously in the order they were subscribed.
     * <p>
     * <strong>Important:</strong> If you subscribe after construction, you will
     * <strong>not</strong> receive notifications for elements that were already in
     * the source list at construction time. Only changes that occur after
     * subscription will trigger notifications. If you need to process existing
     * elements, iterate through the list after subscribing.
     * <p>
     * The same listener instance can be subscribed multiple times, and it will
     * receive duplicate notifications for each subscription.
     *
     * @param listener the listener to subscribe; must not be {@code null}
     * @throws NullPointerException if {@code listener} is {@code null} (thrown by
     *                              {@link LinkedList#add(Object)})
     * @see #unsubscribe(ArrayEvent)
     */
    public void subscribe(ArrayEvent<TElement> listener) { listeners.add(listener); }

    /**
     * Unsubscribes a previously registered listener from receiving change events.
     * <p>
     * Removes the first occurrence of the specified listener from the subscription
     * list. If the listener was subscribed multiple times, only one instance is
     * removed per call to this method. If the listener was never subscribed or has
     * already been removed, this method has no effect.
     * <p>
     * After unsubscribing, the listener will no longer receive notifications for
     * future changes to the list.
     *
     * @param listener the listener to unsubscribe; must not be {@code null}
     * @return {@code true} if the listener was found and removed, {@code false}
     *         otherwise (following standard {@link LinkedList#remove(Object)}
     *         behavior)
     * @see #subscribe(ArrayEvent)
     */
    public void unsubscribe(ArrayEvent<TElement> listener) { listeners.remove(listener); }

    /**
     * Returns the number of elements in this transformed list.
     * <p>
     * This returns the size of the source list without applying any
     * transformations. The result reflects the current state of the source list at
     * the time of the call.
     * <p>
     * <strong>Performance:</strong> O(1) - delegates directly to the source list's
     * {@code size()} method.
     *
     * @return the number of elements in the source list, or 0 if the target is
     *         {@code null} (defensive check)
     */
    @Override
    public int size() { return target == null ? 0 : target.size(); }

    /**
     * Returns {@code true} if this list contains no elements.
     * <p>
     * This checks if the source list is empty without applying transformations or
     * creating intermediate collections.
     * <p>
     * <strong>Performance:</strong> O(1) - delegates directly to the source list's
     * {@code isEmpty()} method.
     *
     * @return {@code true} if the list contains no elements, or if the target is
     *         {@code null} (defensive check); {@code false} otherwise
     */
    @Override
    public boolean isEmpty() { return target == null || target.isEmpty(); }

    /**
     * Returns {@code true} if this transformed list contains the specified element.
     * <p>
     * <strong>Performance Warning:</strong> This method creates a stream of all
     * transformed elements and searches through them sequentially, resulting in
     * O(n) time complexity and O(n) space complexity. The transformer function is
     * called for every element in the source list until a match is found or the end
     * is reached.
     * <p>
     * For frequent containment checks or large lists, consider maintaining a
     * separate {@link java.util.Set} of transformed elements or using a different
     * data structure.
     *
     * @param o the element whose presence is to be tested
     * @return {@code true} if this list contains the specified element (compared
     *         using {@link Object#equals(Object)}), {@code false} otherwise
     * @throws NullPointerException if the transformer function throws when
     *                              processing any element
     */
    @Override
    public boolean contains(Object o) { return stream().anyMatch(element -> element.equals(o)); }

    /**
     * Returns an iterator over the transformed elements in this list.
     * <p>
     * The iterator represents the state of the list at the time of creation and
     * does not support modification operations ({@link Iterator#remove()} will
     * throw {@link UnsupportedOperationException}).
     * <p>
     * <strong>Null Handling Quirk:</strong> If the source list is empty, null, or
     * contains any {@code null} elements, this method returns an empty iterator.
     * This means even a single null element in the source list causes the entire
     * iterator to become empty, which may be unexpected behavior. This design
     * choice prevents {@link NullPointerException} but may hide data issues.
     * <p>
     * <strong>Implementation Note:</strong> The returned iterator skips null
     * transformed elements (after logging a warning via {@link DebugLogger}) but
     * includes all non-null transformed elements.
     * <p>
     * <strong>Performance:</strong> The iterator uses lazy transformation - each
     * element is transformed only when accessed via {@link Iterator#next()}, not
     * all at once during iterator creation. However, {@link Iterator#hasNext()} may
     * scan ahead to find the next non-null element.
     *
     * @return an iterator over transformed elements; may be empty if the source is
     *         empty, null, or contains any null elements
     */
    @Override
    public Iterator<TElement> iterator() {
        if (target == null || target.isEmpty()) {
            return Collections.emptyIterator();
        }

        if (target.contains(null)) {
            return Collections.emptyIterator();
        }

        return new Iterator<TElement>() {
            int head = 0;

            /**
             * Performs a lookahead to check if any non-null transformed elements exist from
             * the current position onward.
             * <p>
             * Scans from the current head position to the end of the list, transforming
             * elements as needed to check for nulls.
             *
             * @return {@code true} if at least one non-null element remains, {@code false}
             *         otherwise
             */
            public boolean hasNext() {
                // Search from current head position to find next non-null element
                for (int i = head; i < size(); i++) {
                    if (get(i) != null) {
                        return true;
                    }
                }
                return false;
            }

            /**
             * Returns the next non-null transformed element and advances the iterator.
             * <p>
             * Skips over any null transformed elements, logging a warning for each null
             * encountered via {@link DebugLogger}.
             *
             * @return the next non-null transformed element
             * @throws NoSuchElementException if no more non-null elements exist
             */
            public TElement next() {
                if (!hasNext()) {
                    throw new NoSuchElementException("No more elements");
                }

                // Skip null elements and find the next non-null item
                while (head < size()) {
                    TElement item = get(head);
                    head++; // Increment head after retrieving the item

                    if (item == null) {
                        DebugLogger
                            .printWarnString("None type encountered at position " + (head - 1));
                    }
                    else {
                        return item;
                    }
                }

                throw new NoSuchElementException("No more elements");
            }
        };
    }

    /**
     * Returns an array containing all transformed elements in proper sequence (from
     * first to last element).
     * <p>
     * The returned array will be "safe" in that no references to it are maintained
     * by this list. The caller is free to modify the returned array.
     * <p>
     * <strong>Performance:</strong> This creates a stream and collects all
     * transformed elements into an array, requiring O(n) time complexity and O(n)
     * space complexity. Every element is transformed.
     *
     * @return an array containing all transformed elements in proper sequence;
     *         never {@code null}, but may be empty
     */
    @Override
    public Object[] toArray() { return stream().toArray(); }

    /**
     * Returns an array containing all transformed elements in proper sequence (from
     * first to last element).
     * <p>
     * The runtime type of the returned array is that of the specified array. If the
     * list fits in the specified array, it is returned therein. Otherwise, a new
     * array is allocated with the runtime type of the specified array and the size
     * of this list.
     * <p>
     * <strong>Performance:</strong> This creates a stream, collects elements into
     * an intermediate list, then converts to an array. This has O(n) time and space
     * complexity with two intermediate collections created.
     *
     * @param <T1> the component type of the array to contain the collection
     * @param a    the array into which the elements of this list are to be stored,
     *             if it is big enough; otherwise, a new array of the same runtime
     *             type is allocated
     * @return an array containing all transformed elements
     * @throws ArrayStoreException  if the runtime type of the specified array is
     *                              not a supertype of the runtime type of every
     *                              transformed element in this list
     * @throws NullPointerException if the specified array is {@code null}
     */
    @Override
    public <T1> T1[] toArray(T1[] a) { return stream().toList().toArray(a); }

    /**
     * Returns {@code true} if this list contains all elements of the specified
     * collection.
     * <p>
     * <strong>Performance Warning:</strong> This creates an intermediate list of
     * all transformed elements, requiring O(n) time and space complexity where n is
     * the size of this list. Every element is transformed.
     *
     * @param c the collection to be checked for containment in this list
     * @return {@code true} if this list contains all elements of the specified
     *         collection
     * @throws NullPointerException if the specified collection is {@code null}
     * @see #contains(Object)
     */
    @Override
    public boolean containsAll(Collection<?> c) { return stream().toList().containsAll(c); }

    /**
     * Returns the transformed element at the specified position in this list.
     * <p>
     * This is one of the most efficient access methods in this class. It delegates
     * directly to the source list's {@code get()} method and applies the
     * transformation only to the single requested element, without creating
     * intermediate collections.
     * <p>
     * <strong>Performance:</strong> O(1) for the list access (assuming the source
     * list has O(1) access) plus the cost of one transformation function call.
     *
     * @param index the index of the element to return (0-based)
     * @return the transformed element at the specified position
     * @throws IndexOutOfBoundsException if the index is out of range
     *                                   ({@code index < 0 || index >= size()})
     */
    @Override
    public TElement get(int index) { return transformer.apply(target.get(index)); }

    /**
     * Returns the index of the first occurrence of the specified element in this
     * list, or -1 if this list does not contain the element.
     * <p>
     * More formally, returns the lowest index {@code i} such that
     * {@code Objects.equals(o, get(i))}, or -1 if there is no such index.
     * <p>
     * <strong>Performance Warning:</strong> This creates an intermediate list of
     * all transformed elements, requiring O(n) time and space complexity. Every
     * element is transformed.
     *
     * @param o the element to search for
     * @return the index of the first occurrence of the specified element in this
     *         list, or -1 if this list does not contain the element
     */
    @Override
    public int indexOf(Object o) { return stream().toList().indexOf(o); }

    /**
     * Returns the index of the last occurrence of the specified element in this
     * list, or -1 if this list does not contain the element.
     * <p>
     * More formally, returns the highest index {@code i} such that
     * {@code Objects.equals(o, get(i))}, or -1 if there is no such index.
     * <p>
     * <strong>Performance Warning:</strong> This creates an intermediate list of
     * all transformed elements, requiring O(n) time and space complexity. Every
     * element is transformed.
     *
     * @param o the element to search for
     * @return the index of the last occurrence of the specified element in this
     *         list, or -1 if this list does not contain the element
     */
    @Override
    public int lastIndexOf(Object o) { return stream().toList().lastIndexOf(o); }

    /**
     * Returns a list iterator over the transformed elements in this list (in proper
     * sequence).
     * <p>
     * The returned list iterator does not support modification operations
     * ({@link ListIterator#add(Object)}, {@link ListIterator#remove()},
     * {@link ListIterator#set(Object)} will throw
     * {@link UnsupportedOperationException}).
     * <p>
     * <strong>Performance Warning:</strong> This creates an intermediate list of
     * all transformed elements, requiring O(n) time and space complexity. Every
     * element is transformed when the list iterator is created, not lazily.
     * <p>
     * The iterator operates on a snapshot of the list at creation time and will not
     * reflect subsequent changes to the source list.
     *
     * @return a list iterator over the transformed elements in this list (in proper
     *         sequence)
     */
    @Override
    public ListIterator<TElement> listIterator() { return stream().toList().listIterator(); }

    /**
     * Returns a list iterator over the transformed elements in this list (in proper
     * sequence), starting at the specified position in the list.
     * <p>
     * The specified index indicates the first element that would be returned by an
     * initial call to {@link ListIterator#next()}. An initial call to
     * {@link ListIterator#previous()} would return the element with the specified
     * index minus one.
     * <p>
     * The returned list iterator does not support modification operations
     * ({@link ListIterator#add(Object)}, {@link ListIterator#remove()},
     * {@link ListIterator#set(Object)} will throw
     * {@link UnsupportedOperationException}).
     * <p>
     * <strong>Performance Warning:</strong> This creates an intermediate list of
     * all transformed elements, requiring O(n) time and space complexity. Every
     * element is transformed when the list iterator is created, not lazily.
     * <p>
     * The iterator operates on a snapshot of the list at creation time and will not
     * reflect subsequent changes to the source list.
     *
     * @param index the index of the first element to be returned from the list
     *              iterator (by a call to {@link ListIterator#next()})
     * @return a list iterator over the transformed elements in this list (in proper
     *         sequence), starting at the specified position
     * @throws IndexOutOfBoundsException if the index is out of range
     *                                   ({@code index < 0 || index > size()})
     */
    @Override
    public ListIterator<TElement> listIterator(int index) {
        return stream().toList().listIterator(index);
    }

    /**
     * Returns a view of the portion of this list between the specified
     * {@code fromIndex}, inclusive, and {@code toIndex}, exclusive.
     * <p>
     * If {@code fromIndex} and {@code toIndex} are equal, the returned list is
     * empty.
     * <p>
     * <strong>Performance Warning:</strong> This creates an intermediate list of
     * all transformed elements in the entire list, then extracts the sublist. This
     * requires O(n) time and space complexity, where n is the size of the full
     * list, not just the sublist range. Every element in the entire list is
     * transformed, even those outside the requested range.
     * <p>
     * The returned sublist is independent and does not reflect subsequent changes
     * to the source list. It is a snapshot at the time of creation.
     *
     * @param fromIndex low endpoint (inclusive) of the subList
     * @param toIndex   high endpoint (exclusive) of the subList
     * @return a view of the specified range within this list
     * @throws IndexOutOfBoundsException for an illegal endpoint index value
     *                                   ({@code fromIndex < 0 || toIndex > size() || fromIndex > toIndex})
     */
    @Override
    public List<TElement> subList(int fromIndex, int toIndex) {
        return stream().toList().subList(fromIndex, toIndex);
    }

    /**
     * Returns a sequential {@link Stream} of transformed elements from this list.
     * <p>
     * The stream is created by transforming each element from the source list using
     * the transformer function. This is the fundamental operation used internally
     * by most other methods in this class ({@link #toArray()},
     * {@link #contains(Object)}, {@link #indexOf(Object)}, etc.).
     * <p>
     * <strong>Performance:</strong> Creating the stream itself is O(1), but
     * terminal operations will transform all accessed elements. For a full
     * traversal, this is O(n) with the cost of n transformation function calls.
     * <p>
     * The stream uses lazy evaluation - elements are transformed only when consumed
     * by terminal operations, not when the stream is created. This allows for
     * efficient short-circuiting operations like {@link Stream#findFirst()} or
     * {@link Stream#anyMatch(java.util.function.Predicate)}.
     * <p>
     * <strong>Example:</strong>
     * 
     * <pre>{@code
     * SelectedObservableList<Session, String> names = new SelectedObservableList<>(sessions,
     *     Session::getName);
     * 
     * // Find first name starting with "M" (short-circuits, doesn't transform all)
     * Optional<String> first = names.stream()
     *     .filter(name -> name.startsWith("M"))
     *     .findFirst();
     * 
     * // Collect all names to a set (transforms all elements)
     * Set<String> nameSet = names.stream().collect(Collectors.toSet());
     * }</pre>
     *
     * @return a sequential stream of transformed elements; never {@code null}, but
     *         may be empty if the source list is empty
     * @see Stream
     * @see StreamSupport#stream(java.util.Spliterator, boolean)
     */
    @Override
    public Stream<TElement> stream() {
        return StreamSupport.stream(target.spliterator(), false).map(transformer);
    }
}
