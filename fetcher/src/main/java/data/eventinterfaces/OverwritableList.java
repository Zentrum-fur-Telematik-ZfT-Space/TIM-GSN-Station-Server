/*
 * @(#)OverwritableList.java 1.1 2026/01/14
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
import java.util.HashSet;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.IntFunction;

import data.session.Session;

import java.util.LinkedList;
import java.util.List;
import java.util.Set;

import utility.debug.DebugLogger;

/**
 * An {@link ObservableList} whose elements can be overwritten using
 * corresponding data objects.
 * <p>
 * {@code OverwritableList} maintains a list of elements that implement
 * {@link Overwritable}, enabling intelligent synchronization with external data
 * sources. This class is particularly useful for maintaining collections that
 * need to stay synchronized with remote data while preserving object identity
 * and listener connections.
 * <p>
 * <strong>Synchronization Strategy:</strong> When synchronizing with a data
 * list via {@link #overrideFromData(List, InstanceCreator)}, the following
 * operations are performed in order:
 * <ol>
 * <li><strong>Remove:</strong> Elements whose data no longer exists in the new
 * data list</li>
 * <li><strong>Overwrite:</strong> Existing elements are updated from matching
 * data objects</li>
 * <li><strong>Add:</strong> New elements are created for data that doesn't
 * match existing elements</li>
 * <li><strong>Reorder:</strong> Elements are sorted to match the order in the
 * data list</li>
 * </ol>
 * <p>
 * <strong>Key Features:</strong>
 * <ul>
 * <li><strong>Identity preservation:</strong> Existing elements are updated
 * in-place rather than replaced, maintaining references and listener
 * connections</li>
 * <li><strong>Smart change detection:</strong> Only modified elements trigger
 * overwrite notifications</li>
 * <li><strong>Efficient updates:</strong> Minimal object creation when data
 * hasn't changed</li>
 * <li><strong>Comprehensive events:</strong> Separate notifications for
 * additions, removals, overwrites, and reordering</li>
 * </ul>
 * <p>
 * <strong>Typical Use Case:</strong>
 * 
 * <pre>
 * {
 *     &#64;code
 *     // Create a list of sessions
 *     OverwritableList<Session, SessionData> sessions = new OverwritableList<>();
 * 
 *     // Subscribe to overwrite events (in addition to standard add/remove events)
 *     sessions.subscribe(new ArrayEvent<Session>() {
 *         &#64;Override
 *         public void onElementAdded(Session session) {
 *             System.out.println("New session: " + session.getName());
 *         }
 * 
 *         @Override
 *         public void onElementRemoved(Session session) {
 *             System.out.println("Session removed: " + session.getName());
 *         }
 *     });
 * 
 *     // Fetch new data from server and synchronize
 *     List<SessionData> serverData = fetchSessionsFromServer();
 *     boolean changed = sessions.overrideFromData(serverData,
 *             data -> new Session(announcer, data));
 * 
 *     if (changed) {
 *         System.out.println("Sessions updated!");
 *     }
 * }
 * </pre>
 * <p>
 * <strong>Element Matching:</strong> Elements are matched to data objects based
 * on equality of their {@link Extractable#extractData()} output. This means
 * elements must implement {@link Overwritable#extractData()} to return data
 * that can be meaningfully compared to the incoming data objects.
 * <p>
 * <strong>Event Notification Pattern:</strong> During
 * {@link #overrideFromData(List, InstanceCreator)}, events are fired in this
 * order:
 * <ol>
 * <li>{@link ArrayEvent#onAnyChange()} - if any structural change occurred</li>
 * <li>{@link ArrayEvent#onElementRemoved(Object)} - for each removed
 * element</li>
 * <li>Overwrite listeners - for each modified element</li>
 * <li>{@link ArrayEvent#onAnyChange()} - if only overwrites occurred (no
 * structural changes)</li>
 * <li>{@link ArrayEvent#onElementAdded(Object)} - for each added element</li>
 * <li>{@link ArrayEvent#onOrderChanged()} - if reordering occurred</li>
 * </ol>
 * <p>
 * <strong>Performance Considerations:</strong> The
 * {@link #overrideFromData(List, InstanceCreator)} method has O(n²) time
 * complexity in the worst case due to {@code indexOf} operations. For large
 * lists with frequent updates, consider using indexed data structures or
 * implementing custom synchronization logic.
 * <p>
 * <strong>Thread Safety:</strong> This class inherits the thread safety
 * characteristics of {@link ObservableList}, meaning it is <strong>not
 * thread-safe</strong>. External synchronization is required for concurrent
 * access.
 * @param <T> the element type stored in the list; must implement
 *            {@link Overwritable}
 * @param <S> the data type used to overwrite elements; should properly
 *            implement {@link Object#equals(Object)} for matching
 * @see ObservableList
 * @see Overwritable
 * @see Extractable
 * 
 * @version 1.1 14th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class OverwritableList<T extends Overwritable<S>, S> extends ObservableList<T> {

    /**
     * Listeners notified when an element is overwritten.
     * <p>
     * These listeners are invoked when an element's
     * {@link Overwritable#overwrite(Object)} method returns {@code true},
     * indicating the element's state was modified. This is separate from the
     * standard add/remove notifications inherited from {@link ObservableList}.
     */
    private final CopyOnWriteArrayList<EventHandler<T>> listeners = new CopyOnWriteArrayList<>();

    /**
     * Creates an empty {@code OverwritableList}.
     * <p>
     * The list is initialized with no elements and no listeners. Use
     * {@link #overrideFromData(List, InstanceCreator)} to populate the list with
     * synchronized data.
     */
    public OverwritableList() {
    }

    /**
     * Creates an {@code OverwritableList} initialized with the given elements.
     * <p>
     * The elements are added to the list in iteration order. No change
     * notifications are fired during construction since no listeners can be
     * registered yet.
     *
     * @param initialElements the initial list elements (must not be {@code null})
     * @throws NullPointerException if {@code initialElements} is {@code null}
     */
    public OverwritableList(Collection<? extends T> initialElements) {
        elements.addAll(initialElements);
    }

    /**
     * Creates an {@code OverwritableList} from extracted data elements.
     * <p>
     * This constructor is useful when you have data objects and want to create a
     * list of corresponding runtime objects. Each data object is passed to the
     * factory delegate to create an element instance.
     * <p>
     * No change notifications are fired during construction.
     *
     * @param initialElements the initial data elements (must not be {@code null})
     * @param delegate        factory used to create elements from data (must not be
     *                        {@code null})
     * @throws NullPointerException if {@code initialElements} or {@code delegate}
     *                              is {@code null}
     * @see InstanceCreator
     */
    public OverwritableList(Collection<? extends S> initialElements,
            InstanceCreator<T, S> delegate) {
        elements.addAll(initialElements.stream().map(delegate::createElement).toList());
    }

    /**
     * Compares this list to another object for equality.
     * <p>
     * Delegates to the superclass {@link ObservableList#equals(Object)}
     * implementation.
     *
     * @param obj the object to compare with; may be {@code null}
     * @return {@code true} if the objects are equal, {@code false} otherwise
     */
    @Override
    public boolean equals(Object obj) {
        return super.equals(obj);
    }

    /**
     * Returns the hash code of this list.
     * <p>
     * Delegates to the superclass {@link ObservableList#hashCode()} implementation.
     *
     * @return the hash code value for this list
     */
    @Override
    public int hashCode() {
        return super.hashCode();
    }

    /**
     * Notifies overwrite listeners that an element was overwritten.
     * <p>
     * This method is called when an element's state is successfully updated via
     * {@link Overwritable#overwrite(Object)}. It is separate from the standard
     * add/remove notifications and allows listeners to respond specifically to
     * state changes in existing elements.
     *
     * @param overwrittenElement the element that was overwritten (must not be
     *                           {@code null})
     */
    private void invokeOverride(T overwrittenElement) {
        listeners.forEach(listener -> listener.onEventOccurred(overwrittenElement));
    }

    /**
     * Extracts data objects from a list of overwritable elements.
     * <p>
     * This method iterates through the elements and calls
     * {@link Extractable#extractData()} on each one, collecting the results into a
     * new list. The order of data objects matches the order of elements.
     *
     * @param elements the elements to extract data from (must not be {@code null})
     * @return a list of extracted data objects, never {@code null}; may be empty if
     *         {@code elements} is empty
     * @throws NullPointerException if {@code elements} is {@code null} or if any
     *                              element's {@code extractData()} returns
     *                              {@code null}
     */
    private List<S> extractData(List<T> elements) {
        List<S> data = new LinkedList<>();
        if (elements == null)
            throw new NullPointerException();
        for (T element : elements) {
            data.add(element.extractData());
        }
        return data;
    }

    /**
     * Factory interface for creating list elements from data objects.
     * <p>
     * This functional interface defines the contract for creating runtime objects
     * from data objects. Implementations typically construct a new instance of the
     * element type, initialized with the provided data.
     * <p>
     * <strong>Example Implementation:</strong>
     * 
     * <pre>{@code
     * InstanceCreator<Session, SessionData> sessionFactory = data -> new Session(announcer, data);
     * }</pre>
     *
     * @param <T> the element type to create; must implement {@link Overwritable}
     * @param <S> the data type used to initialize the element
     */
    public interface InstanceCreator<T, S> {

        /**
         * Creates a new element from the given data object.
         * <p>
         * This method is called when new data is encountered during synchronization
         * that doesn't match any existing element. The implementation should construct
         * a new instance of the element type, initialized with the provided data.
         * <p>
         * The returned element should be fully initialized and ready to use, including
         * any necessary setup of internal state or references to other objects.
         *
         * @param data the data used to create the element (must not be {@code null})
         * @return the created element, never {@code null}
         * @throws NullPointerException     if {@code data} is {@code null}
         * @throws IllegalArgumentException if the data contains invalid values that
         *                                  prevent element creation
         */
        public T createElement(S data);
    }

    /**
     * Updates this list to reflect the given data.
     * <p>
     * This method performs intelligent synchronization between the current list
     * contents and the provided data list. It minimizes object creation by updating
     * existing elements in-place when possible, only creating new elements for
     * genuinely new data.
     * <p>
     * <strong>Synchronization Algorithm:</strong>
     * <ol>
     * <li><strong>Comparison:</strong> Compares current element data with new data
     * using {@link ListUpdateInfo#compareArrays(List, List)}</li>
     * <li><strong>Removal:</strong> Removes elements whose data no longer exists.
     * Fires {@link ArrayEvent#onElementRemoved(Object)} for each.</li>
     * <li><strong>Overwrite:</strong> For each remaining element, finds matching
     * data and calls {@link Overwritable#overwrite(Object)}. If the overwrite
     * returns {@code true}, fires overwrite notification.</li>
     * <li><strong>Addition:</strong> Creates new elements for data that doesn't
     * match existing elements. Fires {@link ArrayEvent#onElementAdded(Object)} for
     * each.</li>
     * <li><strong>Reordering:</strong> Sorts elements to match data list order.
     * Fires {@link ArrayEvent#onOrderChanged()} if needed.</li>
     * </ol>
     * <p>
     * <strong>Element Matching:</strong> An element matches a data object if
     * {@code element.extractData().equals(data)} returns {@code true}. This means:
     * <ul>
     * <li>Element classes must implement {@link Extractable#extractData()}
     * correctly</li>
     * <li>Data classes must implement {@link Object#equals(Object)} properly</li>
     * <li>The extracted data must be comparable to the incoming data objects</li>
     * </ul>
     * <p>
     * <strong>Performance Characteristics:</strong>
     * <ul>
     * <li>Time Complexity: O(n²) due to {@code indexOf} operations in matching
     * phase</li>
     * <li>Space Complexity: O(n) for temporary collections during comparison</li>
     * <li>For lists with 1000+ elements, consider optimizing with hash-based
     * matching</li>
     * </ul>
     * <p>
     * <strong>Event Notification Order:</strong>
     * <ol>
     * <li>{@link ArrayEvent#onAnyChange()} - if structural changes occurred</li>
     * <li>{@link ArrayEvent#onElementRemoved(Object)} - per removed element</li>
     * <li>Overwrite listeners - per modified element</li>
     * <li>{@link ArrayEvent#onAnyChange()} - if only overwrites occurred</li>
     * <li>{@link ArrayEvent#onElementAdded(Object)} - per added element</li>
     * <li>{@link ArrayEvent#onOrderChanged()} - if reordering occurred</li>
     * </ol>
     * <p>
     * <strong>Important Notes:</strong>
     * <ul>
     * <li>The method preserves object identity for matching elements, maintaining
     * references and listener connections</li>
     * <li>If no changes are detected, listeners are not notified</li>
     * <li>The delegate is only used to create genuinely new elements</li>
     * <li>Null elements or data may cause {@link NullPointerException}</li>
     * </ul>
     *
     * @param c        the new data items to synchronize with (must not be
     *                 {@code null})
     * @param delegate factory used to create new elements for added data (must not
     *                 be {@code null})
     * @return {@code true} if the list structure changed (elements
     *         added/removed/reordered) or if any element's state was modified via
     *         overwrite; {@code false} if the list and all elements already matched
     *         the provided data
     * @throws NullPointerException if {@code c} or {@code delegate} is
     *                              {@code null}, or if any data object or element
     *                              is {@code null}
     * @throws ClassCastException   if the data objects cannot be compared to
     *                              extracted element data
     * @see ListUpdateInfo#compareArrays(List, List)
     * @see Overwritable#overwrite(Object)
     * @see InstanceCreator#createElement(Object)
     */
    public boolean overrideFromData(List<S> c, InstanceCreator<T, S> delegate) {
        ListUpdateInfo<S> change;

        try {
            change = ListUpdateInfo.compareArrays(extractData(getElements()), c);
        } catch (NullPointerException e) {
            e.printStackTrace();
            DebugLogger.printErrorString("Elements list is null");
            DebugLogger.printErrorString("List c is " + c);
            DebugLogger.printErrorString("Delegate is " + delegate);
            return false;
        }

        final boolean wasModified = change.wasModified();
        if (wasModified)
            invokeAny();

        if (change.wasRemoved()) {
            Set<S> toRemove = new HashSet<>(change.getRemovedElements());
            List<T> removed = new ArrayList<>();

            synchronized (getElements()) {
                getElements().removeIf(element -> {
                    if (toRemove.contains(element)) {
                        removed.add(element);
                        return true;
                    }
                    return false;
                });
                invokeRemove(removed);
            }
        }

        boolean anyModifications = false;
        boolean sessionModification = false;
        for (T element : getElements()) {
            S match = c.get(c.indexOf(element));
            if (element.overwrite(match)) {
                anyModifications = true;
                invokeOverride(element);
                if (element instanceof Session)
                    sessionModification = true;
            }
        }

        // check for WasModified false to only call InvokeAny() once, see first if
        if (!wasModified && sessionModification)
            invokeAny();

        if (change.wasAdded()) {
            List<T> newElements = change.getNewElements().stream()
                    .map(delegate::createElement)
                    .toList();
            getElements().addAll(newElements);
            invokeAdd(newElements);
        }

        if (change.wasReordered()) {
            getElements().sort((o1, o2) -> {
                int index1 = c.indexOf(o1);
                int index2 = c.indexOf(o2);
                return Integer.compare(index1, index2);
            });
            invokeOrderChanged();
        }

        return change.wasModified() || anyModifications;
    }

    /**
     * Returns an array containing the extracted data of all elements.
     * <p>
     * This method provides a convenient way to get a snapshot of the list's state
     * as data objects. The array elements are in the same order as the list
     * elements.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * OverwritableList<Session, SessionData> sessions = ...;
     * SessionData[] dataArray = sessions.toExtractedArray(SessionData[]::new);
     * }</pre>
     *
     * @param generator array constructor reference (e.g.,
     *                  {@code SessionData[]::new}) used to create the array (must
     *                  not be {@code null})
     * @return an array of extracted data objects, never {@code null}; length
     *         matches the list size
     * @throws NullPointerException if {@code generator} is {@code null} or if any
     *                              element's {@code extractData()} returns
     *                              {@code null}
     * @see Extractable#extractData()
     */
    public S[] toExtractedArray(IntFunction<S[]> generator) {
        return getElements().stream().map(Extractable::extractData).toArray(generator);
    }

    /**
     * Overrides this list using the extracted data of the given elements.
     * <p>
     * This method provides compatibility with the superclass
     * {@link ObservableList#overrideValues(List)} method while leveraging the
     * overwritable synchronization capabilities. It extracts data from the provided
     * elements and then uses those data objects to synchronize the list.
     * <p>
     * <strong>Note:</strong> This implementation has a quirk - the
     * {@code InstanceCreator} delegate simply returns the matching element from
     * {@code c} rather than creating a new instance. This works because the
     * elements already exist in {@code c}.
     *
     * @param c the new list elements to synchronize with (must not be {@code null})
     * @return {@code true} if the list changed (elements added, removed, reordered,
     *         or overwritten), {@code false} otherwise
     * @throws NullPointerException if {@code c} is {@code null}
     * @see #overrideFromData(List, InstanceCreator)
     */
    @Override
    public boolean overrideValues(List<T> c) {
        return overrideFromData(extractData(c), data -> c.get(c.indexOf(data)));
    }
}
