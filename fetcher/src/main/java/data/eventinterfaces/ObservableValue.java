/*
 * @(#)ObservableValue.java 1.1 2026/01/14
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
 * An observable container for a single value.
 * <p>
 * {@code ObservableValue} allows listeners to subscribe to changes of a value.
 * Whenever the value is updated via {@link #set(Object)}, all registered
 * {@link EventHandler} listeners are notified with the new value. This enables
 * reactive programming patterns where components can automatically respond to
 * state changes without tight coupling.
 * <p>
 * This class implements {@link ReadOnlyObservableValue} to allow safe exposure
 * of read-only access to consumers. This supports the principle of least
 * privilege by enabling consumers to observe values without the ability to
 * modify them.
 * <p>
 * <strong>Change Detection:</strong> A value change is detected when the new
 * value is neither the same instance (reference equality) nor equal according
 * to {@link Object#equals(Object)}. If no change is detected, listeners are not
 * notified.
 * <p>
 * <strong>Typical Usage:</strong>
 * 
 * <pre>{@code
 * // Create an observable value
 * ObservableValue<String> status = new ObservableValue<>("idle");
 * 
 * // Subscribe to changes
 * status.subscribe(newStatus -> {
 *     System.out.println("Status changed to: " + newStatus);
 * });
 * 
 * // Update the value (triggers notification)
 * status.set("running"); // Prints: "Status changed to: running"
 * 
 * // No notification if value doesn't change
 * status.set("running"); // No output - value unchanged
 * }</pre>
 * <p>
 * <strong>Thread Safety:</strong> This class is <strong>not
 * thread-safe</strong>. External synchronization is required if accessed from
 * multiple threads concurrently. Notifications are delivered synchronously on
 * the thread that calls {@link #set(Object)}.
 * <p>
 * <strong>Null Values:</strong> This class supports {@code null} values.
 * However, note that {@link #equals(Object)} and {@link #hashCode()} will throw
 * {@link NullPointerException} if the current value is {@code null}.
 *
 * @param <T> the type of the stored value
 * @see ReadOnlyObservableValue
 * @see EventHandler
 * @see ObservableList
 * 
 * @version 1.1 14th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class ObservableValue<T> implements ReadOnlyObservableValue<T> {

    /**
     * The current value held by this observable.
     * <p>
     * May be {@code null} if null values are supported by the application. Direct
     * access is protected to allow subclasses to override value storage behavior.
     */
    protected T value;

    /**
     * Registered listeners that are notified when the value changes.
     * <p>
     * Listeners are notified in the order they were subscribed. All listeners
     * receive notifications even if earlier listeners throw exceptions.
     */
    private LinkedList<EventHandler<T>> listeners = new LinkedList<>();

    /**
     * Creates a new {@code ObservableValue} with the given initial value.
     * <p>
     * No change notifications are fired during construction since no listeners can
     * be registered yet. Use {@link #subscribe(EventHandler)} after construction to
     * start receiving change notifications.
     *
     * @param initialValue the initial value; may be {@code null}
     */
    public ObservableValue(T initialValue) { value = initialValue; }

    /**
     * Registers a listener to be notified when the value changes.
     * <p>
     * The listener will be notified of all future value changes until it is
     * unsubscribed via {@link #unsubscribe(EventHandler)}. Listeners are invoked
     * synchronously in the order they were subscribed, on the same thread that
     * calls {@link #set(Object)}.
     * <p>
     * The same listener instance can be subscribed multiple times, and will receive
     * multiple notifications for each change.
     *
     * @param listener the listener to subscribe (must not be {@code null})
     * @throws NullPointerException if {@code listener} is {@code null}
     * @see #unsubscribe(EventHandler)
     * @see #set(Object)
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
     * Sets a new value and notifies listeners if the value has changed.
     * <p>
     * A change is detected using a two-step comparison:
     * <ol>
     * <li>Reference equality check: if {@code newValue == value}, no change</li>
     * <li>Object equality check: if {@code newValue.equals(value)}, no change</li>
     * </ol>
     * <p>
     * If a change is detected, the value is updated and all registered listeners
     * are notified synchronously on the calling thread. Each listener receives the
     * new value as the event context via
     * {@link EventHandler#onEventOccurred(Object)}.
     * <p>
     * <strong>Edge Cases:</strong>
     * <ul>
     * <li>Setting {@code null} when the current value is {@code null}: no
     * notification (reference equality)</li>
     * <li>Setting {@code null} when the current value is non-null: notification
     * sent</li>
     * <li>Setting a non-null value when the current value is {@code null}:
     * notification sent</li>
     * </ul>
     * <p>
     * <strong>Exception Handling:</strong> If any listener throws an exception, it
     * does not prevent subsequent listeners from being notified. However, the
     * exception will propagate to the caller after all listeners have been invoked.
     *
     * @param newValue the new value to set; may be {@code null}
     * @return {@code true} if the value changed and listeners were notified;
     *         {@code false} if the value was unchanged and no notifications were
     *         sent
     */
    public boolean set(T newValue) {
        if (newValue == value)
            return false;
        if (newValue != null && newValue.equals(value))
            return false;
        value = newValue;
        listeners.forEach(listener -> listener.onEventOccurred(value));
        return true;
    }

    /**
     * Returns the current value.
     * <p>
     * This method provides read-only access to the current value. To change the
     * value and trigger notifications, use {@link #set(Object)}.
     *
     * @return the current value; may be {@code null}
     */
    public T get() { return value; }

    /**
     * Compares this observable's value to another object for equality.
     * <p>
     * Equality is delegated to the underlying value using
     * {@link Object#equals(Object)}. The comparison is based on the value itself,
     * not the observable container.
     * <p>
     * <strong>Warning:</strong> This method will throw {@link NullPointerException}
     * if the current value is {@code null}. Consider checking for null before
     * calling this method, or handle the potential exception.
     *
     * @param obj the object to compare with; may be {@code null}
     * @return {@code true} if the underlying value is equal to {@code obj}
     * @throws NullPointerException if the current value is {@code null}
     */
    @Override
    public boolean equals(Object obj) { return value.equals(obj); }

    /**
     * Returns the hash code of the underlying value.
     * <p>
     * The hash code is computed by the stored value using
     * {@link Object#hashCode()}. This ensures consistency with
     * {@link #equals(Object)} when both observables contain the same value.
     * <p>
     * <strong>Warning:</strong> This method will throw {@link NullPointerException}
     * if the current value is {@code null}. Consider checking for null before
     * calling this method, or handle the potential exception.
     *
     * @return the hash code of the current value
     * @throws NullPointerException if the current value is {@code null}
     */
    public int hashCode() { return value.hashCode(); }
}
