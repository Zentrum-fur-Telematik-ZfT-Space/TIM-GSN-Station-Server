/*
 * @(#)Extractable.java 1.1 2026/01/14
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
 * Defines a contract for objects that can extract their state into a data
 * representation.
 * <p>
 * This interface establishes a pattern for separating runtime behavior from
 * data representation. Objects implementing {@code Extractable} maintain both
 * operational state and behavior, while providing a mechanism to export their
 * core data in a simplified, typically immutable form.
 * <p>
 * The extracted data representation serves multiple purposes:
 * <ul>
 * <li>Serialization and network transmission</li>
 * <li>Comparison and equality checking without coupling to implementation
 * details</li>
 * <li>Creating snapshots of object state at specific points in time</li>
 * <li>Decoupling data consumers from concrete implementation classes</li>
 * <li>Facilitating data transfer between layers (DTO pattern)</li>
 * </ul>
 * <p>
 * <strong>Design Pattern:</strong> This interface follows the Data Transfer
 * Object (DTO) pattern, where runtime objects with complex behavior can produce
 * lightweight data containers suitable for transport and storage.
 * <p>
 * <strong>Typical Implementation Pattern:</strong>
 * 
 * <pre>{@code
 * public class Session implements Extractable<SessionData> {
 *     private String name;
 *     private int priority;
 *     // ... complex runtime state and behavior ...
 * 
 *     @Override
 *     public SessionData extractData() { return new SessionData(name, priority); }
 * }
 * }</pre>
 * <p>
 * <strong>Immutability Expectation:</strong> While not strictly enforced by
 * this interface, extracted data objects are typically immutable to ensure that
 * modifications to the extracted data do not affect the source object, and vice
 * versa.
 *
 * @param <T> the type of data extracted from this object; typically an
 *            immutable data class or record that represents the essential state
 * @see AnnouncerDataExtractable
 * @see SessionDataExtractable
 * @see Overwritable
 * 
 * @version 1.1 14th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public interface Extractable<T> {

    /**
     * Extracts the current state of this object as a data representation.
     * <p>
     * This method creates a snapshot of the object's essential state at the time of
     * invocation, packaged in a data object that is independent of this source
     * object. Changes to the source object after extraction will not affect the
     * returned data, and modifications to the extracted data (if mutable) will not
     * affect the source object.
     * <p>
     * The extracted data typically contains only the core identifying and
     * configuration information, excluding:
     * <ul>
     * <li>Runtime state (cached values, temporary flags)</li>
     * <li>References to other runtime objects</li>
     * <li>Observable collections and properties</li>
     * <li>Behavior-related state (listeners, handlers)</li>
     * </ul>
     * <p>
     * <strong>Common Use Cases:</strong>
     * <ul>
     * <li>Comparing objects for equality without coupling to implementation</li>
     * <li>Serializing object state for network transmission</li>
     * <li>Creating immutable snapshots for history or audit trails</li>
     * <li>Preparing data for persistence or caching</li>
     * </ul>
     * <p>
     * Implementations should ensure that the extraction process is efficient and
     * does not trigger expensive operations like network calls or complex
     * computations. The method should simply package existing state.
     *
     * @return an extracted data object representing the current state; should never
     *         be {@code null}
     * @implSpec Implementations should return a fresh instance on each invocation
     *           or ensure the returned object is immutable. The extracted data
     *           should be independent of the source object's lifecycle.
     */
    public T extractData();
}
