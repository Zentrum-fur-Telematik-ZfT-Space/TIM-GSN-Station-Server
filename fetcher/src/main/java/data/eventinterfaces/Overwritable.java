/*
 * @(#)Overwritable.java 1.1 2026/01/14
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
 * Defines a contract for objects whose state can be overwritten using a data
 * representation.
 * <p>
 * This interface complements {@link Extractable} by enabling bidirectional
 * transformation between an object and its data representation. While
 * {@link Extractable#extractData()} produces a data snapshot of the object,
 * {@code overwrite()} applies data to update the object's state.
 * <p>
 * The combination of these two operations supports several important patterns:
 * <ul>
 * <li><strong>Synchronization:</strong> Updating local objects with remote
 * data</li>
 * <li><strong>State restoration:</strong> Reverting objects to previous
 * states</li>
 * <li><strong>Change detection:</strong> Identifying which fields changed
 * during updates</li>
 * <li><strong>Efficient updates:</strong> Modifying existing objects rather
 * than recreating them</li>
 * </ul>
 * <p>
 * <strong>Design Pattern:</strong> This interface is particularly useful in
 * scenarios where you need to maintain object identity while updating their
 * state from external sources, such as:
 * <ul>
 * <li>Updating observable objects without breaking listener connections</li>
 * <li>Refreshing cached data while preserving references</li>
 * <li>Implementing optimistic locking or version control</li>
 * <li>Synchronizing distributed state across network boundaries</li>
 * </ul>
 * <p>
 * <strong>Typical Implementation Pattern:</strong>
 * 
 * <pre>
 * {
 *     &#64;code
 *     public class Session implements Overwritable<SessionData> {
 *         private String name;
 *         private int priority;
 *         private ObservableValue<Status> status;
 * 
 *         &#64;Override
 *         public boolean overwrite(SessionData data) {
 *             boolean changed = false;
 *             if (!Objects.equals(this.name, data.getName())) {
 *                 this.name = data.getName();
 *                 changed = true;
 *             }
 *             if (this.priority != data.getPriority()) {
 *                 this.priority = data.getPriority();
 *                 changed = true;
 *             }
 *             return changed;
 *         }
 * 
 *         @Override
 *         public SessionData extractData() { return new SessionData(name, priority); }
 *     }
 * }
 * </pre>
 * <p>
 * <strong>Relationship with Extractable:</strong> For well-behaved
 * implementations, the following property should ideally hold (though it's not
 * strictly enforced):
 * 
 * <pre>{@code
 * T data = object.extractData();
 * boolean changed = object.overwrite(data);
 * // changed should be false - overwriting with own data doesn't change state
 * }</pre>
 * <p>
 * <strong>Selective Updates:</strong> Implementations typically update only the
 * mutable state that can be represented in the data object. Immutable
 * properties (like identifiers) and runtime state (like cached values,
 * listeners) are usually not modified by {@link #overwrite(Object)}.
 * <p>
 * <strong>Thread Safety:</strong> Unless otherwise documented, implementations
 * are not required to be thread-safe. Concurrent calls to
 * {@link #overwrite(Object)} should be externally synchronized.
 * @param <T> the type of data used to overwrite the object state; typically an
 *            immutable data class or record that represents the essential
 *            mutable state of the object
 * @see Extractable
 * @see Announcer
 * @see OverwritableList
 * 
 * @version 1.1 14th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public interface Overwritable<T> extends Extractable<T> {

    /**
     * Overwrites the mutable state of this object using the provided data.
     * <p>
     * This method updates the object's state to match the information contained in
     * the provided data object. The update is selective - typically only mutable
     * fields are modified, while immutable properties (such as unique identifiers)
     * and runtime state (such as listeners, cached values) remain unchanged.
     * <p>
     * The method returns {@code true} to indicate that at least one field was
     * modified, enabling callers to trigger appropriate change notifications or
     * side effects only when actual changes occur. This supports efficient change
     * detection and avoids unnecessary processing.
     * <p>
     * <strong>Change Detection Semantics:</strong> A "change" typically means that
     * at least one field's value differs from its previous value. The exact
     * comparison method depends on the field type:
     * <ul>
     * <li>Primitive fields: compared using {@code !=}</li>
     * <li>Object fields: compared using {@link Objects#equals(Object, Object)}</li>
     * <li>Collections: may use deep comparison or reference comparison depending on
     * implementation</li>
     * </ul>
     * <p>
     * <strong>Partial Updates:</strong> If the data object represents only a subset
     * of the object's state, only those fields should be updated. Other fields
     * should retain their current values.
     * <p>
     * <strong>Validation:</strong> Implementations may validate the provided data
     * before applying changes. If validation fails, the method should either:
     * <ul>
     * <li>Throw an appropriate exception (preferred for invalid data)</li>
     * <li>Return {@code false} without modifying state (for graceful handling)</li>
     * <li>Apply valid fields and skip invalid ones (document this behavior
     * clearly)</li>
     * </ul>
     * <p>
     * <strong>Side Effects:</strong> Implementations may trigger side effects such
     * as:
     * <ul>
     * <li>Firing change events to registered listeners</li>
     * <li>Invalidating cached computations</li>
     * <li>Updating dependent objects</li>
     * <li>Persisting changes to storage</li>
     * </ul>
     * Document these behaviors in the implementing class if they occur.
     * <p>
     * <strong>Idempotency:</strong> Calling this method multiple times with the
     * same data object should produce the same result. The first call may return
     * {@code true} (state changed), but subsequent calls with identical data should
     * return {@code false} (no further changes).
     * <p>
     * <strong>Null Handling:</strong> The behavior when {@code data} is
     * {@code null} is implementation-specific. Common approaches include:
     * <ul>
     * <li>Throwing {@link NullPointerException} (fail-fast)</li>
     * <li>Resetting to default values (clearing state)</li>
     * <li>Leaving state unchanged and returning {@code false}</li>
     * </ul>
     * Implementations should document their null handling behavior.
     *
     * @param data the data used to overwrite this object's mutable state
     * @return {@code true} if at least one field was modified as a result of the
     *         overwrite; {@code false} if the object's state already matched the
     *         provided data and no changes were necessary
     * @throws NullPointerException     if {@code data} is {@code null} and the
     *                                  implementation does not support null data
     *                                  (implementation-specific)
     * @throws IllegalArgumentException if the data contains invalid values that
     *                                  cannot be applied to this object
     *                                  (implementation-specific)
     * @see #extractData()
     */
    public boolean overwrite(T data);
}
