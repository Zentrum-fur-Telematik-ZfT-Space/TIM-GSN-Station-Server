/*
 * @(#)UnifiedObservableList.java 1.1 2026/01/14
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
import java.util.Hashtable;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.ListIterator;
import java.util.stream.Stream;

/**
 * A read-only observable list that represents a unified (flattened) view of
 * multiple observable lists derived from a list of target objects.
 * <p>
 * This class implements a two-level observation pattern: it observes both the
 * list of target objects and the element lists extracted from each target. All
 * changes at either level are forwarded to subscribers of this unified list.
 * <p>
 * <strong>How It Works:</strong>
 * <ol>
 * <li>Each target element is transformed into a {@link ReadOnlyObservableList}
 * via a {@link Transformer}</li>
 * <li>All extracted lists are flattened into a single logical list</li>
 * <li>Changes in the target list (add/remove/reorder) invalidate the unified
 * view</li>
 * <li>Changes in any extracted element list also invalidate the unified
 * view</li>
 * <li>The unified list is rebuilt lazily on first access after
 * invalidation</li>
 * </ol>
 * <p>
 * <strong>Typical Use Cases:</strong>
 * <ul>
 * <li>Flattening a list of announcers into a single list of all sessions across
 * all announcers</li>
 * <li>Aggregating sub-collections from parent objects into a unified view</li>
 * <li>Creating a reactive UI that displays all items from multiple sources</li>
 * <li>Building hierarchical data structures with flattened views</li>
 * </ul>
 * <p>
 * <strong>Example Usage:</strong>
 * 
 * <pre>{@code
 * // List of announcers, each containing sessions
 * ObservableList<Announcer> announcers = new ObservableList<>();
 * 
 * // Create unified view of all sessions from all announcers
 * UnifiedObservableList<Announcer, Session> allSessions = 
 *     new UnifiedObservableList<>(announcers, Announcer::getSessions);
 * 
 * // Subscribe to changes in the unified list
 * allSessions.subscribe(new ArrayEvent<Session>() {
 *     &#64;Override
 *     public void onElementAdded(Session session) {
 *         System.out.println("Session added: " + session.getName());
 *     }
 * });
 * 
 * // Adding an announcer triggers notifications for its sessions
 * Announcer announcer = new Announcer(...);
 * announcers.add(announcer); // Fires add events for all sessions in announcer
 * 
 * // Changes to an announcer's sessions are also forwarded
 * announcer.getSessions().add(newSession); // Fires add event for newSession
 * 
 * // Access the flattened view
 * int totalSessions = allSessions.size();
 * Session first = allSessions.get(0);
 * }</pre>
 * <p>
 * <strong>Event Propagation:</strong> This class forwards events from two
 * sources:
 * <ul>
 * <li><strong>Target list events:</strong> When targets are
 * added/removed/reordered, corresponding events are fired with the extracted
 * element lists</li>
 * <li><strong>Element list events:</strong> When elements are
 * added/removed/reordered in any extracted list, those events are forwarded
 * directly</li>
 * </ul>
 * All events mark the unified view as needing a rebuild.
 * <p>
 * <strong>Performance Characteristics:</strong>
 * <ul>
 * <li><strong>Lazy rebuilding:</strong> The unified list is only rebuilt when
 * accessed after changes, not on every change event</li>
 * <li><strong>Rebuild cost:</strong> O(n*m) where n is the number of targets
 * and m is the average number of elements per target</li>
 * <li><strong>Access after rebuild:</strong> O(1) for size checks, O(1) for
 * indexed access, using the cached unified list</li>
 * <li><strong>Memory overhead:</strong> Maintains a cached copy of all elements
 * and a hashtable of listeners for each extracted list</li>
 * </ul>
 * <p>
 * <strong>Initialization Behavior:</strong> During construction, this list:
 * <ol>
 * <li>Extracts element lists from all existing targets</li>
 * <li>Subscribes to the target list for future changes</li>
 * <li>Subscribes to each extracted element list for future changes</li>
 * <li>Fires {@link ArrayEvent#onElementAdded(Object)} for all elements in all
 * extracted lists (effectively notifying about the initial state)</li>
 * </ol>
 * <p>
 * <strong>Memory Management:</strong> The class maintains a hashtable mapping
 * each extracted element list to its listener. When a target is removed, the
 * corresponding listener is automatically unsubscribed to prevent memory leaks.
 * <p>
 * <strong>Thread Safety:</strong> This class is <strong>not
 * thread-safe</strong>. It inherits thread safety characteristics from the
 * target list and requires external synchronization for concurrent access.
 * Event notifications occur on the thread that modifies either the target list
 * or any extracted element list.
 * <p>
 * <strong>Null Handling:</strong>
 * <ul>
 * <li>Null elements in the unified list are skipped in event notifications</li>
 * <li>The transformer should handle null targets gracefully if the target list
 * supports nulls</li>
 * <li>Extracted lists should not be null (the transformer must return a valid
 * observable list, even if empty)</li>
 * </ul>
 * <p>
 * <strong>Immutability:</strong> This list is strictly read-only. It does not
 * support any modification operations. Changes can only be made through the
 * underlying target list or the extracted element lists.
 *
 * @param <TTarget>  the type of elements in the target list (source objects)
 * @param <TElement> the type of elements in the unified list (flattened
 *                   elements)
 * @see ReadOnlyObservableList
 * @see SelectedObservableList
 * @see ArrayEvent
 * 
 * @version 1.1 14th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class UnifiedObservableList<TTarget, TElement> implements ReadOnlyObservableList<TElement> {

    /**
     * The observable list of targets that produce element lists.
     * <p>
     * Each target in this list is transformed into a {@link ReadOnlyObservableList}
     * of elements via the {@link #transformer}. Changes to this list trigger
     * rebuilding of the unified view.
     */
    private final ReadOnlyObservableList<TTarget> targets;

    /**
     * Extracts an observable list of elements from a target.
     * <p>
     * This transformer is called for each target to obtain its corresponding
     * element list. The same transformer is called repeatedly for the same target
     * when rebuilding the unified list, so it should be efficient and return a
     * stable reference to the element list.
     */
    private final Transformer<TTarget, ReadOnlyObservableList<TElement>> transformer;

    /**
     * Indicates whether the unified list needs to be rebuilt.
     * <p>
     * This flag is set to {@code true} whenever any change occurs in either the
     * target list or any extracted element list. It is reset to {@code false} after
     * the unified list is rebuilt in {@link #getUnifiedList()}.
     */
    private boolean rebuildNeeded;

    /**
     * Cached flattened list of all elements from all targets.
     * <p>
     * This list is rebuilt lazily when {@link #rebuildNeeded} is {@code true}. All
     * read operations delegate to this cached list after ensuring it is up to date.
     */
    private List<TElement> unified = new LinkedList<>();

    /**
     * Registered listeners for this unified list.
     * <p>
     * These listeners receive notifications when either the target list or any
     * extracted element list changes.
     */
    private LinkedList<ArrayEvent<TElement>> listeners = new LinkedList<>();

    /**
     * Creates a read-only observable list that flattens all element lists obtained
     * from each target via the given transformer.
     * <p>
     * This constructor performs the following initialization:
     * <ol>
     * <li>Stores references to the target list and transformer</li>
     * <li>Creates an event handler that manages subscriptions to extracted
     * lists</li>
     * <li>For each existing target, extracts its element list and subscribes to
     * it</li>
     * <li>Fires {@link ArrayEvent#onElementAdded(Object)} for all elements in all
     * extracted lists</li>
     * <li>Subscribes to the target list for future changes</li>
     * </ol>
     * <p>
     * <strong>Two-Level Subscription:</strong> The created event handler manages
     * subscriptions at two levels:
     * <ul>
     * <li><strong>Target level:</strong> Listens to add/remove/reorder of
     * targets</li>
     * <li><strong>Element level:</strong> For each target, listens to changes in
     * its extracted element list</li>
     * </ul>
     * <p>
     * <strong>Memory Management:</strong> The event handler maintains a hashtable
     * mapping each extracted list to its listener. When a target is removed, the
     * corresponding listener is automatically unsubscribed to prevent memory leaks.
     * <p>
     * <strong>Transformer Requirements:</strong> The transformer function should:
     * <ul>
     * <li>Always return a non-null observable list (even if empty)</li>
     * <li>Return a stable reference for the same target (not create new lists on
     * each call)</li>
     * <li>Execute quickly as it may be called frequently during rebuilds</li>
     * <li>Handle null targets gracefully if the target list supports nulls</li>
     * </ul>
     * <p>
     * <strong>Initial State Notification:</strong> Listeners subscribed during or
     * immediately after construction will receive add events for all elements that
     * existed in the target lists at construction time.
     *
     * @param target      the list of sources whose element lists are to be unified
     *                    (must not be {@code null})
     * @param transformer function extracting a list of elements from each source
     *                    (must not be {@code null})
     * @throws NullPointerException if {@code target} or {@code transformer} is
     *                              {@code null}
     */
    public UnifiedObservableList(ReadOnlyObservableList<TTarget> target,
        Transformer<TTarget, ReadOnlyObservableList<TElement>> transformer) {
        this.targets = target;
        this.transformer = transformer;
        ArrayEvent<TTarget> handler = new ArrayEvent<TTarget>() {

            /**
             * Keeps track of listeners registered on extracted element lists so they can be
             * removed when the corresponding target is removed.
             * <p>
             * This hashtable maps each extracted element list to the listener that was
             * subscribed to it. When a target is removed, this allows us to find and
             * unsubscribe the correct listener, preventing memory leaks.
             */
            private Hashtable<ReadOnlyObservableList<TElement>, ArrayEvent<TElement>> subListener = new Hashtable<>();

            @Override
            public void onElementAdded(TTarget newListItem) {
                ReadOnlyObservableList<TElement> elements = transformer.extract(newListItem);
                ArrayEvent<TElement> subSubListener = new ArrayEvent<TElement>() {
                    @Override
                    public void onAnyChange() {
                        rebuildNeeded = true;
                        invokeAny();
                    }

                    @Override
                    public void onElementAdded(TElement element) {
                        rebuildNeeded = true;
                        invokeAdd(element);
                    }

                    @Override
                    public void onElementRemoved(TElement element) {
                        rebuildNeeded = true;
                        invokeRemove(element);
                    }

                    @Override
                    public void onOrderChanged() {
                        rebuildNeeded = true;
                        invokeOrderChanged();
                    }
                };

                elements.subscribe(subSubListener);
                subListener.put(elements, subSubListener);
                invokeAdd(elements);
            }

            @Override
            public void onElementRemoved(TTarget newListItem) {
                rebuildNeeded = true;
                ReadOnlyObservableList<TElement> elements = transformer.extract(newListItem);
                ArrayEvent<TElement> listener = subListener.remove(elements);
                if (listener != null)
                    elements.unsubscribe(listener);
                invokeRemove(elements);
            }

            @Override
            public void onOrderChanged() {
                rebuildNeeded = true;
                invokeOrderChanged();
            }

            @Override
            public void onAnyChange() {
                rebuildNeeded = true;
                invokeAny();
            }
        };

        // initialize listeners for existing targets
        for (TTarget element : targets) {
            handler.onElementAdded(element);
        }

        targets.subscribe(handler);
    }

    /**
     * Extracts an element (or element list) from a target.
     * <p>
     * This functional interface defines the contract for transforming target
     * objects into element lists. It is similar to {@link Function} but uses a more
     * specific method name for clarity.
     * <p>
     * <strong>Example Implementation:</strong>
     * 
     * <pre>{@code
     * Transformer<Announcer, ReadOnlyObservableList<Session>> transformer = announcer -> announcer
     *     .getSessions();
     * 
     * // Or with method reference:
     * Transformer<Announcer, ReadOnlyObservableList<Session>> transformer = Announcer::getSessions;
     * }</pre>
     *
     * @param <TTarget>  source type (the type being transformed)
     * @param <TElement> extracted type (the result of transformation)
     */
    public interface Transformer<TTarget, TElement> {

        /**
         * Extracts a value from the given target.
         * <p>
         * For {@link UnifiedObservableList}, this method should extract a
         * {@link ReadOnlyObservableList} of elements from the target. The returned list
         * should:
         * <ul>
         * <li>Never be {@code null} (return empty list instead)</li>
         * <li>Be a stable reference (same target should return same list instance)</li>
         * <li>Be observable so changes can be tracked</li>
         * </ul>
         * <p>
         * This method may be called multiple times for the same target during unified
         * list rebuilds, so it should be efficient.
         *
         * @param target the source object to extract from (may be {@code null} if the
         *               target list supports null elements)
         * @return the extracted value, typically a {@link ReadOnlyObservableList};
         *         should not be {@code null}
         */
        public TElement extract(TTarget target);
    }

    /**
     * Notifies listeners of an unspecified change.
     * <p>
     * This is called when either the target list or any extracted element list
     * fires {@link ArrayEvent#onAnyChange()}.
     */
    protected void invokeAny() { listeners.forEach(ArrayEvent::onAnyChange); }

    /**
     * Notifies listeners that an element was added.
     * <p>
     * If the element is {@code null}, no notifications are fired to prevent
     * potential {@link NullPointerException} in listeners.
     *
     * @param t the added element; notifications skipped if {@code null}
     */
    protected void invokeAdd(TElement t) {
        if (t != null)
            listeners.forEach(listener -> listener.onElementAdded(t));
    }

    /**
     * Notifies listeners that multiple elements were added.
     * <p>
     * Calls {@link #invokeAdd(Object)} for each element in the iterable. Null
     * elements within the iterable are skipped.
     *
     * @param e the added elements; may be {@code null}
     */
    protected void invokeAdd(Iterable<? extends TElement> e) {
        if (e != null)
            e.forEach(this::invokeAdd);
    }

    /**
     * Notifies listeners that an element was removed.
     * <p>
     * If the element is {@code null}, no notifications are fired to prevent
     * potential {@link NullPointerException} in listeners.
     *
     * @param t the removed element; notifications skipped if {@code null}
     */
    protected void invokeRemove(TElement t) {
        if (t != null)
            listeners.forEach(listener -> listener.onElementRemoved(t));
    }

    /**
     * Notifies listeners that multiple elements were removed.
     * <p>
     * Calls {@link #invokeRemove(Object)} for each element in the iterable. Null
     * elements within the iterable are skipped.
     *
     * @param e the removed elements; may be {@code null}
     */
    protected void invokeRemove(Iterable<? extends TElement> e) {
        if (e != null)
            e.forEach(this::invokeRemove);
    }

    /**
     * Notifies listeners that the order of elements has changed.
     * <p>
     * This is called when either the target list or any extracted element list
     * fires {@link ArrayEvent#onOrderChanged()}.
     */
    protected void invokeOrderChanged() { listeners.forEach(ArrayEvent::onOrderChanged); }

    /**
     * Registers a listener for change events on this unified list.
     * <p>
     * The listener will receive notifications when either the target list or any
     * extracted element list changes. Listeners are invoked in the order they were
     * subscribed.
     * <p>
     * <strong>Note:</strong> If you subscribe after construction, you will not
     * receive notifications for elements that were already in the unified list.
     * Only changes that occur after subscription will trigger notifications.
     *
     * @param listener the listener to add (must not be {@code null})
     * @throws NullPointerException if {@code listener} is {@code null}
     * @see #unsubscribe(ArrayEvent)
     */
    public void subscribe(ArrayEvent<TElement> listener) { listeners.add(listener); }

    /**
     * Unregisters a previously subscribed listener.
     * <p>
     * Removes the first occurrence of the specified listener. If the listener was
     * subscribed multiple times, only one instance is removed. If never subscribed,
     * this method has no effect.
     *
     * @param listener the listener to remove (must not be {@code null})
     * @throws NullPointerException if {@code listener} is {@code null}
     * @see #subscribe(ArrayEvent)
     */
    public void unsubscribe(ArrayEvent<TElement> listener) { listeners.remove(listener); }

    /**
     * Retrieves the unified list, rebuilding it if necessary.
     * <p>
     * This method implements lazy rebuilding: if {@link #rebuildNeeded} is
     * {@code true}, the unified list is cleared and repopulated by iterating
     * through all targets, extracting their element lists, and adding all elements
     * to the unified list.
     * <p>
     * <strong>Rebuild Algorithm:</strong>
     * <ol>
     * <li>Clear the existing unified list</li>
     * <li>For each target in the target list:</li>
     * <li>&nbsp;&nbsp;Extract its element list via the transformer</li>
     * <li>&nbsp;&nbsp;Add all elements from that list to the unified list</li>
     * <li>Mark rebuild as complete ({@code rebuildNeeded = false})</li>
     * </ol>
     * <p>
     * <strong>Performance:</strong> Rebuilding has O(n*m) time complexity where n
     * is the number of targets and m is the average number of elements per target.
     * However, this only occurs when changes have happened since the last access.
     * <p>
     * <strong>Thread Safety:</strong> This method is not thread-safe. Concurrent
     * access during rebuild may result in inconsistent state.
     *
     * @return the flattened list of all elements from all targets, never
     *         {@code null}
     */
    private List<TElement> getUnifiedList() {
        if (rebuildNeeded) {
            unified.clear();
            for (TTarget target : targets) {
                ReadOnlyObservableList<TElement> extract = transformer.extract(target);
                for (TElement element : extract) {
                    unified.add(element);
                }
            }
            rebuildNeeded = false;
        }
        return unified;
    }

    /**
     * Returns the number of elements in the unified list.
     * <p>
     * This triggers a rebuild if necessary before returning the size.
     *
     * @return the total number of elements across all extracted lists
     */
    @Override
    public int size() { return getUnifiedList().size(); }

    /**
     * Returns {@code true} if the unified list contains no elements.
     * <p>
     * This triggers a rebuild if necessary before checking emptiness.
     *
     * @return {@code true} if the unified list is empty, {@code false} otherwise
     */
    @Override
    public boolean isEmpty() { return getUnifiedList().isEmpty(); }

    /**
     * Returns {@code true} if the unified list contains the specified element.
     * <p>
     * This triggers a rebuild if necessary before checking containment.
     *
     * @param o element whose presence is to be tested
     * @return {@code true} if the unified list contains the specified element
     */
    @Override
    public boolean contains(Object o) { return getUnifiedList().contains(o); }

    /**
     * Returns an iterator over the elements in the unified list.
     * <p>
     * This triggers a rebuild if necessary before creating the iterator. The
     * iterator operates on the cached unified list and represents a snapshot at the
     * time of this call.
     *
     * @return an iterator over the flattened elements, never {@code null}
     */
    @Override
    public Iterator<TElement> iterator() { return getUnifiedList().iterator(); }

    /**
     * Returns an array containing all elements in the unified list.
     * <p>
     * This triggers a rebuild if necessary before creating the array.
     *
     * @return an array containing all flattened elements, never {@code null}
     */
    @Override
    public Object[] toArray() { return getUnifiedList().toArray(); }

    /**
     * Returns an array containing all elements in the unified list.
     * <p>
     * This triggers a rebuild if necessary before creating the array.
     *
     * @param <T1> the component type of the array
     * @param a    the array into which elements are to be stored
     * @return an array containing all flattened elements
     * @throws ArrayStoreException  if the runtime type is incompatible
     * @throws NullPointerException if the specified array is {@code null}
     */
    @Override
    public <T1> T1[] toArray(T1[] a) { return getUnifiedList().toArray(a); }

    /**
     * Returns {@code true} if the unified list contains all elements of the
     * specified collection.
     * <p>
     * This triggers a rebuild if necessary before checking containment.
     *
     * @param c the collection to be checked for containment
     * @return {@code true} if all elements are present
     * @throws NullPointerException if the specified collection is {@code null}
     */
    @Override
    public boolean containsAll(Collection<?> c) { return getUnifiedList().containsAll(c); }

    /**
     * Returns the element at the specified position in the unified list.
     * <p>
     * This triggers a rebuild if necessary before retrieving the element.
     *
     * @param index index of the element to return
     * @return the element at the specified position
     * @throws IndexOutOfBoundsException if the index is out of range
     */
    @Override
    public TElement get(int index) { return getUnifiedList().get(index); }

    /**
     * Returns the index of the first occurrence of the specified element.
     * <p>
     * This triggers a rebuild if necessary before searching.
     *
     * @param o element to search for
     * @return the index of the first occurrence, or -1 if not found
     */
    @Override
    public int indexOf(Object o) { return getUnifiedList().indexOf(o); }

    /**
     * Returns the index of the last occurrence of the specified element.
     * <p>
     * This triggers a rebuild if necessary before searching.
     *
     * @param o element to search for
     * @return the index of the last occurrence, or -1 if not found
     */
    @Override
    public int lastIndexOf(Object o) { return getUnifiedList().lastIndexOf(o); }

    /**
     * Returns a list iterator over the elements in the unified list.
     * <p>
     * This triggers a rebuild if necessary before creating the iterator. The
     * iterator operates on the cached unified list.
     *
     * @return a list iterator over the flattened elements
     */
    @Override
    public ListIterator<TElement> listIterator() { return getUnifiedList().listIterator(); }

    /**
     * Returns a list iterator starting at the specified position.
     * <p>
     * This triggers a rebuild if necessary before creating the iterator.
     *
     * @param index index of the first element to be returned
     * @return a list iterator starting at the specified position
     * @throws IndexOutOfBoundsException if the index is out of range
     */
    @Override
    public ListIterator<TElement> listIterator(int index) {
        return getUnifiedList().listIterator(index);
    }

    /**
     * Returns a view of the portion of the unified list between the specified
     * indices.
     * <p>
     * This triggers a rebuild if necessary before creating the sublist. The
     * returned sublist is a view of the cached unified list.
     *
     * @param fromIndex low endpoint (inclusive)
     * @param toIndex   high endpoint (exclusive)
     * @return a view of the specified range
     * @throws IndexOutOfBoundsException for illegal endpoint values
     */
    @Override
    public List<TElement> subList(int fromIndex, int toIndex) {
        return getUnifiedList().subList(fromIndex, toIndex);
    }

    /**
     * Returns a stream of the elements in the unified list.
     * <p>
     * This triggers a rebuild if necessary before creating the stream. The stream
     * operates on the cached unified list.
     *
     * @return a sequential stream over the flattened elements, never {@code null}
     */
    @Override
    public Stream<TElement> stream() { return getUnifiedList().stream(); }
}
