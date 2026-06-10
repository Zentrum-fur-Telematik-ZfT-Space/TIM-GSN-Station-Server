/*
 * @(#)OverwritableValue.java 1.1 2026/01/14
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

import java.util.LinkedList;

/**
 * An observable wrapper around an {@link Overwritable} value.
 * <p>
 * {@code OverwritableValue} combines the concepts of an observable value and an
 * overwritable element, providing a powerful abstraction for managing stateful
 * objects that can be synchronized with external data. Unlike
 * {@link ObservableValue} which replaces the entire value instance, this class
 * updates the wrapped value in-place by applying data objects via
 * {@link Overwritable#overwrite(Object)}.
 * <p>
 * <strong>Key Benefits:</strong>
 * <ul>
 * <li><strong>Identity preservation:</strong> The wrapped value instance
 * remains constant, maintaining references and any internal state not
 * represented in the data object</li>
 * <li><strong>Smart notifications:</strong> Listeners are notified only when
 * the wrapped value reports an actual change via its {@code overwrite()}
 * method</li>
 * <li><strong>Separation of concerns:</strong> Synchronization logic is
 * delegated to the wrapped value's {@code overwrite()} implementation</li>
 * <li><strong>Composability:</strong> Can be used as a building block in
 * reactive architectures where data flows from external sources</li>
 * </ul>
 * <p>
 * <strong>Typical Usage:</strong>
 * 
 * <pre>{@code
 * // Create a wrapped session
 * Session session = new Session(announcer, initialData);
 * OverwritableValue<Session, SessionData> sessionValue = new OverwritableValue<>(session);
 * 
 * // Subscribe to changes
 * sessionValue.subscribe(updatedSession -> {
 *     System.out.println("Session changed: " + updatedSession.getName());
 * });
 * 
 * // Update from server data (only notifies if session state changes)
 * SessionData newData = fetchFromServer();
 * boolean changed = sessionValue.set(newData);
 * if (changed) {
 *     System.out.println("Session was updated");
 * }
 * }</pre>
 * <p>
 * <strong>Comparison with ObservableValue:</strong>
 * <ul>
 * <li>{@link ObservableValue}: Replaces the entire value instance on
 * change</li>
 * <li>{@code OverwritableValue}: Updates the same instance in-place via
 * {@code overwrite()}</li>
 * </ul>
 * <p>
 * <strong>Change Detection:</strong> Change detection is delegated entirely to
 * the wrapped value's {@link Overwritable#overwrite(Object)} implementation. If
 * that method returns {@code true}, listeners are notified. This allows the
 * wrapped object to define its own change semantics.
 * <p>
 * <strong>Thread Safety:</strong> This class is <strong>not
 * thread-safe</strong>. External synchronization is required if accessed from
 * multiple threads concurrently. Notifications are delivered synchronously on
 * the thread that calls {@link #overwrite(Object)}.
 * <p>
 * <strong>Null Values:</strong> This class requires a non-null wrapped value to
 * be provided at construction. The {@link #equals(Object)} and
 * {@link #hashCode()} methods will throw {@link NullPointerException} if called
 * when the value is {@code null} (though this should not happen in normal
 * usage).
 *
 * @param <T> the wrapped value type; must implement {@link Overwritable}
 * @param <S> the data type used to overwrite the value; should properly
 *            implement {@link Object#equals(Object)} for meaningful change
 *            detection
 * @see Overwritable
 * @see ObservableValue
 * @see ReadOnlyObservableValue
 * 
 * @version 1.1 14th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class OverwritableValue<T extends Overwritable<S>, S>
    implements ReadOnlyObservableValue<T>, Overwritable<S> {

    /**
     * The wrapped value.
     * <p>
     * This value is updated in-place via {@link Overwritable#overwrite(Object)}
     * rather than being replaced. Direct access is protected to allow subclasses to
     * customize value management.
     */
    protected T value;

    /**
     * Registered listeners notified when the value changes.
     * <p>
     * Listeners are notified in the order they were subscribed, and only when the
     * wrapped value's {@link Overwritable#overwrite(Object)} method returns
     * {@code true}.
     */
    private LinkedList<EventHandler<T>> listeners = new LinkedList<>();

    /**
     * Creates a new {@code OverwritableValue} wrapping the given value.
     * <p>
     * The provided value is stored and will be updated in-place when
     * {@link #overwrite(Object)} is called. No change notifications are fired
     * during construction since no listeners can be registered yet.
     *
     * @param initialValue the value to wrap (must not be {@code null})
     * @throws NullPointerException if {@code initialValue} is {@code null}
     */
    public OverwritableValue(T initialValue) {
        if (initialValue == null) {
            throw new NullPointerException("Initial value must not be null");
        }
        this.value = initialValue;
    }

    /**
     * Registers a listener to be notified when the value changes.
     * <p>
     * The listener will be notified of all future changes until it is unsubscribed
     * via {@link #unsubscribe(EventHandler)}. Listeners are invoked synchronously
     * in the order they were subscribed, on the same thread that calls
     * {@link #overwrite(Object)}.
     * <p>
     * A change is detected when the wrapped value's
     * {@link Overwritable#overwrite(Object)} method returns {@code true}. The
     * listener receives the wrapped value (not the data object) as the event
     * context.
     * <p>
     * The same listener instance can be subscribed multiple times, and will receive
     * multiple notifications for each change.
     *
     * @param listener the listener to subscribe (must not be {@code null})
     * @throws NullPointerException if {@code listener} is {@code null}
     * @see #unsubscribe(EventHandler)
     * @see #overwrite(Object)
     */
    public void subscribe(EventHandler<T> listener) { listeners.add(listener); }

    /**
     * Unregisters a previously subscribed listener.
     * <p>
     * Removes the first occurrence of the specified listener from the subscription
     * list. If the listener was subscribed multiple times, only one instance is
     * removed. If the listener was never subscribed, this method has no effect.
     *
     * @param listener the listener to unsubscribe (must not be {@code null})
     * @throws NullPointerException if {@code listener} is {@code null}
     * @see #subscribe(EventHandler)
     */
    public void unsubscribe(EventHandler<T> listener) { listeners.remove(listener); }

    /**
     * Overwrites the wrapped value using the provided data.
     * <p>
     * This method is functionally equivalent to calling {@link #overwrite(Object)}
     * and provides a convenient alternative API that matches the pattern of
     * {@link ObservableValue#set(Object)}.
     * <p>
     * The wrapped value's {@link Overwritable#overwrite(Object)} method is invoked
     * with the provided data. If that method returns {@code true} (indicating a
     * change occurred), all registered listeners are notified with the wrapped
     * value as the event context.
     *
     * @param data the data used to overwrite the value (must not be {@code null}
     *             unless the wrapped value's {@code overwrite()} supports null)
     * @return {@code true} if the wrapped value changed, {@code false} otherwise
     * @throws NullPointerException if {@code data} is {@code null} and the wrapped
     *                              value does not support null data
     * @see #overwrite(Object)
     */
    public boolean set(S data) { return overwrite(data); }

    /**
     * Returns the wrapped value.
     * <p>
     * This method provides read-only access to the current wrapped value. To update
     * the value and trigger notifications, use {@link #overwrite(Object)} or
     * {@link #set(Object)}.
     * <p>
     * The returned value is the same instance that was provided at construction
     * (assuming {@code overwrite()} doesn't replace it), updated in-place with any
     * data applied via {@code overwrite()}.
     *
     * @return the current wrapped value, never {@code null} (assuming proper
     *         initialization)
     */
    public T get() { return value; }

    /**
     * Compares this wrapper's value to another object for equality.
     * <p>
     * Equality is delegated to the wrapped value using
     * {@link Object#equals(Object)}. The comparison is based on the wrapped value
     * itself, not the wrapper container.
     * <p>
     * <strong>Warning:</strong> This method will throw {@link NullPointerException}
     * if the wrapped value is {@code null}. However, this should not occur in
     * normal usage since the constructor requires a non-null value.
     *
     * @param obj the object to compare with; may be {@code null}
     * @return {@code true} if the wrapped value is equal to {@code obj}
     * @throws NullPointerException if the wrapped value is {@code null}
     */
    @Override
    public boolean equals(Object obj) { return value.equals(obj); }

    /**
     * Returns the hash code of the wrapped value.
     * <p>
     * The hash code is computed by the wrapped value using
     * {@link Object#hashCode()}. This ensures consistency with
     * {@link #equals(Object)} when both wrappers contain equal values.
     * <p>
     * <strong>Warning:</strong> This method will throw {@link NullPointerException}
     * if the wrapped value is {@code null}. However, this should not occur in
     * normal usage since the constructor requires a non-null value.
     *
     * @return the hash code of the wrapped value
     * @throws NullPointerException if the wrapped value is {@code null}
     */
    @Override
    public int hashCode() { return value.hashCode(); }

    /**
     * Overwrites the wrapped value using the provided data and notifies listeners
     * if a change occurred.
     * <p>
     * This method delegates to the wrapped value's
     * {@link Overwritable#overwrite(Object)} method to perform the actual state
     * update. If that method returns {@code true} (indicating the state changed),
     * all registered listeners are notified synchronously on the calling thread.
     * Each listener receives the wrapped value (not the data object) as the event
     * context.
     * <p>
     * The wrapped value's {@code overwrite()} implementation is responsible for
     * detecting changes and returning the appropriate boolean value. This class
     * trusts that return value to determine whether to notify listeners.
     * <p>
     *
     * @param data the data used to overwrite the wrapped value's state (must not be
     *             {@code null} unless the wrapped value's {@code overwrite()}
     *             supports null)
     * @return {@code true} if the wrapped value changed, {@code false} otherwise
     * @throws NullPointerException     if {@code data} is {@code null} and the
     *                                  wrapped value does not support null data
     * @throws IllegalArgumentException if the data contains invalid values that the
     *                                  wrapped value cannot apply
     * @see Overwritable#overwrite(Object)
     */
    @Override
    public boolean overwrite(S data) {
        boolean changed = value.overwrite(data);
        if (changed)
            listeners.forEach(listener -> listener.onEventOccurred(value));
        return changed;
    }

    /**
     * Extracts the current data representation of the wrapped value.
     * <p>
     * This method delegates to the wrapped value's
     * {@link Extractable#extractData()} method, providing a snapshot of the wrapped
     * value's current state as a data object.
     * <p>
     * The returned data object is independent of this wrapper and can be used for
     * serialization, comparison, or creating new instances.
     *
     * @return the extracted data representation of the wrapped value, never
     *         {@code null} (assuming the wrapped value's {@code extractData()}
     *         returns non-null)
     * @see Extractable#extractData()
     */
    @Override
    public S extractData() { return value.extractData(); }
}
