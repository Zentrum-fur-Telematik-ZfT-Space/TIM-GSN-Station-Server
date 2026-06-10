/*
 * @(#)ReadOnlyObservableValue.java 1.1 2026/01/14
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
 * A read-only observable value interface.
 * <p>
 * This interface represents a value that can be observed for changes but cannot
 * be modified directly by consumers. It supports the observer pattern by
 * allowing {@link EventHandler} listeners to be notified when the underlying
 * value changes through the mutable implementation.
 * <p>
 * <strong>Design Purpose:</strong> This interface enables the principle of
 * least privilege by allowing components to observe a value without being able
 * to modify it. The actual value can still be changed through its concrete
 * implementation (e.g., {@link ObservableValue} or {@link OverwritableValue}),
 * but consumers holding only this interface cannot perform mutations.
 * <p>
 * <strong>Observable Behavior:</strong> When the underlying value changes
 * (through the mutable interface), all registered listeners are notified. Each
 * listener receives the new value as the event context via
 * {@link EventHandler#onEventOccurred(Object)}.
 * <p>
 * <strong>Typical Usage Pattern:</strong>
 * 
 * <pre>{@code
 * public class SessionManager {
 *     private ObservableValue<Session> activeSession = new ObservableValue<>(null);
 * 
 *     // Expose read-only view to consumers
 *     public ReadOnlyObservableValue<Session> getActiveSession() { return activeSession; }
 * 
 *     // Internal methods can modify through the ObservableValue reference
 *     public void setActiveSession(Session session) { activeSession.set(session); }
 * }
 * 
 * // Consumer code
 * ReadOnlyObservableValue<Session> activeSession = sessionManager.getActiveSession();
 * 
 * activeSession.subscribe(session -> {
 *     if (session != null) {
 *         System.out.println("Active session changed to: " + session.getName());
 *     }
 * });
 * }</pre>
 * <p>
 * <strong>Comparison with Implementations:</strong>
 * <ul>
 * <li>{@link ObservableValue}: Replaces the entire value instance when
 * changed</li>
 * <li>{@link OverwritableValue}: Updates the wrapped value in-place via
 * {@link Overwritable#overwrite(Object)}</li>
 * </ul>
 * Both implement this interface, providing different change semantics while
 * maintaining the same observable contract.
 * <p>
 * <strong>Change Notification Timing:</strong> Listeners are notified
 * synchronously on the thread that modifies the value (typically the thread
 * that calls {@code set()} or {@code overwrite()} on the underlying
 * implementation). This means listener code should execute quickly to avoid
 * blocking the modification thread.
 * <p>
 * <strong>Thread Safety:</strong> Thread safety guarantees depend on the
 * implementation. Most implementations (like {@link ObservableValue}) are not
 * thread-safe and require external synchronization for concurrent access from
 * multiple threads.
 * <p>
 * <strong>Null Values:</strong> Whether null values are supported depends on
 * the implementation. Many implementations support null values, but some
 * operations (like {@code equals()} or {@code hashCode()} on the implementation
 * class) may throw {@link NullPointerException} if the value is null. Consult
 * the implementation's documentation for specific null handling behavior.
 * <p>
 * <strong>Value Stability:</strong> The value returned by {@link #get()}
 * reflects the state at the time of the call. If the value is modified
 * concurrently (by code with access to the mutable interface), subsequent calls
 * to {@code get()} may return different values.
 *
 * @param <T> the value type
 * @see ObservableValue
 * @see OverwritableValue
 * @see EventHandler
 * @see ReadOnlyObservableList
 * 
 * @version 1.1 14th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public interface ReadOnlyObservableValue<T> {

    /**
     * Subscribes a listener to be notified when the value changes.
     * <p>
     * The listener will be notified of all future changes to the value until it is
     * unsubscribed via {@link #unsubscribe(EventHandler)}. Listeners are typically
     * invoked in the order they were subscribed, though this depends on the
     * implementation.
     * <p>
     * <strong>Notification Timing:</strong> Listeners are invoked synchronously on
     * the thread that modifies the value. This typically occurs when:
     * <ul>
     * <li>{@link ObservableValue#set(Object)} is called and detects a change</li>
     * <li>{@link OverwritableValue#overwrite(Object)} is called and the wrapped
     * value reports a change</li>
     * </ul>
     * <p>
     * <strong>Event Context:</strong> The listener receives the new value (not the
     * old value) as the event context parameter in
     * {@link EventHandler#onEventOccurred(Object)}. If you need to track both old
     * and new values, maintain that state in your listener implementation.
     * <p>
     * <strong>Listener Execution:</strong> Listener code should execute quickly to
     * avoid blocking the modification thread. For long-running operations, consider
     * dispatching work to a background thread from within the listener.
     * <p>
     * The same listener instance can be subscribed multiple times (implementation
     * permitting), and will receive multiple notifications for each change.
     *
     * @param listener the listener to subscribe (must not be {@code null})
     * @throws NullPointerException if {@code listener} is {@code null}
     * @see #unsubscribe(EventHandler)
     * @see EventHandler#onEventOccurred(Object)
     */
    public void subscribe(EventHandler<T> listener);

    /**
     * Unsubscribes a previously registered listener.
     * <p>
     * Removes the listener from the subscription list so it will no longer receive
     * change notifications. If the listener was subscribed multiple times,
     * typically only one instance is removed. If the listener was never subscribed,
     * this method should have no effect.
     * <p>
     * After unsubscribing, the listener will not receive notifications for changes
     * that occur after this method returns. However, if a change notification is in
     * progress when this method is called, the listener may still receive that
     * notification depending on the implementation.
     *
     * @param listener the listener to unsubscribe (must not be {@code null})
     * @throws NullPointerException if {@code listener} is {@code null}
     * @see #subscribe(EventHandler)
     */
    public void unsubscribe(EventHandler<T> listener);

    /**
     * Returns the current value.
     * <p>
     * This method provides read-only access to the current value at the time of the
     * call. The value may change immediately after this method returns if the
     * underlying implementation is modified concurrently.
     * <p>
     * <strong>Value Stability:</strong> There is no guarantee that multiple calls
     * to this method will return the same value if modifications can occur between
     * calls. For operations requiring a stable value, consider caching the result
     * of {@code get()} in a local variable.
     * <p>
     * <strong>Null Handling:</strong> This method may return {@code null} if the
     * implementation supports null values and the current value is null. Callers
     * should be prepared to handle null returns when appropriate.
     * <p>
     * <strong>Performance:</strong> This operation is typically very fast (O(1)) as
     * it simply returns the current value without computation or copying. However,
     * the exact performance characteristics depend on the implementation.
     *
     * @return the current value; may be {@code null} if the implementation supports
     *         null values and the current value is null
     */
    public T get();
}
