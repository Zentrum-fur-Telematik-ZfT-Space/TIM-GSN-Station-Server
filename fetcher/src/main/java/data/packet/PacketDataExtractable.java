/*
 * @(#)PacketDataExtractable.java 1.1 2026/01/14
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
package data.packet;

import data.eventinterfaces.ReadOnlyObservableList;
import data.eventinterfaces.ReadOnlyObservableValue;

/**
 * Defines read-only access to packet-related data exposed through observable
 * values and lists.
 * <p>
 * This interface provides a contract for accessing packet information in a
 * reactive, observable manner. It enables clients to query packet state and
 * subscribe to changes without being able to modify the packet directly. This
 * follows the observer pattern and supports reactive programming paradigms
 * where UI components or other subsystems automatically respond to packet state
 * changes.
 * <p>
 * <strong>Design Pattern:</strong> This interface serves as a read-only facade
 * for packet data, exposing mutable fields through observable wrappers while
 * providing direct access to immutable identifiers. This design enables:
 * <ul>
 * <li><strong>Observation:</strong> Clients can subscribe to field changes
 * without coupling to the concrete packet implementation</li>
 * <li><strong>Encapsulation:</strong> Modification is prevented through the
 * read-only observable types</li>
 * <li><strong>Reactivity:</strong> UI and business logic can automatically
 * update when packet state changes</li>
 * <li><strong>Abstraction:</strong> Clients work with the interface, not
 * concrete packet implementations</li>
 * </ul>
 * <p>
 * <strong>Implementation Classes:</strong> The primary implementation is
 * {@link Packet}, which wraps {@link PacketData} and exposes its fields as
 * observables. While {@code PacketData} is an immutable snapshot,
 * {@code Packet} is a mutable, observable wrapper that can be updated via
 * {@link Overwritable#overwrite(Object)}.
 * <p>
 * <strong>Typical Usage Pattern:</strong>
 * 
 * <pre>{@code
 * public class PacketDisplayController {
 *     private Label contentLabel;
 *     private Label statusLabel;
 * 
 *     public void bindToPacket(PacketDataExtractable packet) {
 *         // Subscribe to contents changes
 *         packet.getContents().subscribe(newContents -> {
 *             contentLabel.setText(newContents);
 *         });
 * 
 *         // Subscribe to deadline changes
 *         packet.getSendBefore().subscribe(deadline -> {
 *             statusLabel.setText("Send before: " + deadline);
 *         });
 * 
 *         // Subscribe to prerequisite changes
 *         packet.getAfter().subscribe(new ArrayEvent<Integer>() {
 *             @Override
 *             public void onElementAdded(Integer prereqId) {
 *                 System.out.println("New prerequisite: " + prereqId);
 *             }
 *         });
 * 
 *         // Access immutable identifiers directly
 *         long sessionId = packet.getSessionID();
 *         long requestId = packet.getRequestID();
 *     }
 * }
 * }</pre>
 * <p>
 * <strong>Field Categories:</strong> This interface exposes two categories of
 * data:
 * <ul>
 * <li><strong>Immutable Identifiers:</strong> {@link #getSessionID()} and
 * {@link #getRequestID()} return primitive values that never change. These
 * uniquely identify the packet within the system.</li>
 * <li><strong>Mutable Observables:</strong> All other getters return observable
 * wrappers that allow subscription to changes. These fields can be updated when
 * the underlying packet is modified.</li>
 * </ul>
 * <p>
 * <strong>Relationship with PacketData:</strong> This interface represents the
 * "live" observable view of packet data, while {@link PacketData} represents an
 * immutable snapshot. The relationship is:
 * 
 * <pre>
 * PacketData (immutable snapshot)
 *     ↓ constructor
 * Packet (mutable, implements PacketDataExtractable)
 *     ↓ extractData()
 * PacketData (new immutable snapshot)
 * </pre>
 * <p>
 * <strong>Modification:</strong> This interface is read-only. To modify packet
 * data:
 * <ol>
 * <li>Cast to the concrete {@link Packet} class (if you have write access)</li>
 * <li>Call {@link Overwritable#overwrite(PacketData)} with new data</li>
 * <li>Observable fields will automatically notify their subscribers of
 * changes</li>
 * </ol>
 * <p>
 * <strong>Thread Safety:</strong> Thread safety depends on the implementation.
 * {@link Packet} is not thread-safe and requires external synchronization for
 * concurrent access. Observable notifications occur synchronously on the thread
 * that modifies the packet.
 * <p>
 * <strong>Null Values:</strong> Observable values may contain {@code null}
 * depending on the packet's state. Subscribers should handle null values
 * appropriately. The immutable identifiers (session ID, request ID) are never
 * null.
 *
 * @see Packet
 * @see PacketData
 * @see ReadOnlyObservableValue
 * @see ReadOnlyObservableList
 * @see Overwritable
 * 
 * @version 1.1 14th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public interface PacketDataExtractable {

    /**
     * Returns the identifier of the session this packet belongs to.
     * <p>
     * This is an immutable identifier that uniquely identifies the packet's parent
     * session within the system. The session ID never changes after packet creation
     * and is used for routing, organization, and linking packets to their owning
     * session.
     * <p>
     * Unlike the other getters in this interface, this method returns a primitive
     * value rather than an observable wrapper because the session ID is immutable
     * and never changes.
     *
     * @return the session identifier; always returns the same value for the
     *         lifetime of the packet
     */
    long getSessionID();

    /**
     * Returns the identifier of the request associated with this packet.
     * <p>
     * This is an immutable identifier that uniquely identifies the request or
     * transaction this packet belongs to within its session. The request ID never
     * changes after packet creation.
     * <p>
     * Unlike the other getters in this interface, this method returns a primitive
     * value rather than an observable wrapper because the request ID is immutable
     * and never changes.
     *
     * @return the request identifier; always returns the same value for the
     *         lifetime of the packet
     */
    long getRequestID();

    /**
     * Returns an observable sequence number of the packet.
     * <p>
     * The sequence ID determines the ordering of this packet relative to others in
     * the same session. Lower sequence numbers typically indicate packets that
     * should be processed or sent earlier.
     * <p>
     * <strong>Observable Behavior:</strong> The returned observable allows clients
     * to subscribe to changes in the sequence ID. When the packet is updated (via
     * {@link Overwritable#overwrite(Object)}), the observable will notify
     * subscribers if the sequence ID changes.
     * <p>
     * <strong>Usage Example:</strong>
     * 
     * <pre>{@code
     * packet.getSequenceID().subscribe(newSeqId -> {
     *     System.out.println("Sequence ID changed to: " + newSeqId);
     * });
     * }</pre>
     * <p>
     * The returned observable is read-only to prevent external modification. To
     * change the sequence ID, use {@link Overwritable#overwrite(Object)} on the
     * concrete packet implementation.
     *
     * @return a read-only observable wrapping the sequence ID, never {@code null};
     *         the contained value is never {@code null}
     */
    ReadOnlyObservableValue<Integer> getSequenceID();

    /**
     * Returns an observable list of packet sequence IDs that must precede this
     * packet.
     * <p>
     * This list defines dependency constraints - packets with these sequence IDs
     * must be sent or processed before this packet can be sent. An empty list
     * indicates that this packet has no prerequisites and can be sent immediately.
     * <p>
     * <strong>Observable Behavior:</strong> The returned list allows clients to
     * subscribe to changes in the prerequisite set. When the packet is updated, the
     * list will notify subscribers of additions, removals, or reordering of
     * prerequisite IDs.
     * <p>
     * <strong>Usage Example:</strong>
     * 
     * <pre>
     * {@code
     * packet.getAfter().subscribe(new ArrayEvent<Integer>() {
     *     &#64;Override
     *     public void onElementAdded(Integer prereqId) {
     *         System.out.println("New prerequisite: " + prereqId);
     *     }
     *     
     *     @Override
     *     public void onElementRemoved(Integer prereqId) {
     *         System.out.println("Prerequisite removed: " + prereqId);
     *     }
     * });
     * }
     * </pre>
     * <p>
     * The returned list is read-only to prevent external modification. To change
     * the prerequisites, use {@link Overwritable#overwrite(Object)} on the concrete
     * packet implementation.
     * @return a read-only observable list of prerequisite sequence IDs, never
     *         {@code null}; may be empty if this packet has no prerequisites
     */
    ReadOnlyObservableList<Integer> getAfter();

    /**
     * Returns an observable representation of the packet contents.
     * <p>
     * The contents field contains the actual data or message payload carried by
     * this packet. This is the primary information that the packet is designed to
     * transmit.
     * <p>
     * <strong>Observable Behavior:</strong> The returned observable allows clients
     * to subscribe to changes in the packet contents. When the packet is updated,
     * the observable will notify subscribers if the contents change.
     * <p>
     * <strong>Usage Example:</strong>
     * 
     * <pre>{@code
     * packet.getContents().subscribe(newContents -> {
     *     if (newContents != null) {
     *         displayContent(newContents);
     *     }
     * });
     * }</pre>
     * <p>
     * The returned observable is read-only to prevent external modification. To
     * change the contents, use {@link Overwritable#overwrite(Object)} on the
     * concrete packet implementation.
     *
     * @return a read-only observable wrapping the packet contents, never
     *         {@code null}; the contained value may be {@code null}
     */
    ReadOnlyObservableValue<String> getContents();

    /**
     * Returns an observable representation of the packet's date or timestamp.
     * <p>
     * This field typically represents when the packet was created, when it should
     * be processed, or another relevant timestamp. The exact format and
     * interpretation depend on the application's requirements.
     * <p>
     * <strong>Observable Behavior:</strong> The returned observable allows clients
     * to subscribe to changes in the date value. When the packet is updated, the
     * observable will notify subscribers if the date changes.
     * <p>
     * <strong>Usage Example:</strong>
     * 
     * <pre>{@code
     * packet.getDate().subscribe(newDate -> {
     *     if (newDate != null) {
     *         updateTimestamp(newDate);
     *     }
     * });
     * }</pre>
     * <p>
     * The returned observable is read-only to prevent external modification. To
     * change the date, use {@link Overwritable#overwrite(Object)} on the concrete
     * packet implementation.
     *
     * @return a read-only observable wrapping the date, never {@code null}; the
     *         contained value may be {@code null}
     */
    ReadOnlyObservableValue<String> getDate();

    /**
     * Returns an observable send-before constraint for this packet.
     * <p>
     * This field specifies a deadline before which the packet should be sent.
     * Packets not sent before this deadline may be considered expired, invalid, or
     * lower priority. The exact format and interpretation depend on the
     * application's requirements.
     * <p>
     * <strong>Observable Behavior:</strong> The returned observable allows clients
     * to subscribe to changes in the deadline. When the packet is updated, the
     * observable will notify subscribers if the deadline changes.
     * <p>
     * <strong>Usage Example:</strong>
     * 
     * <pre>{@code
     * packet.getSendBefore().subscribe(deadline -> {
     *     if (deadline != null) {
     *         scheduleDeadlineCheck(deadline);
     *     }
     * });
     * }</pre>
     * <p>
     * The returned observable is read-only to prevent external modification. To
     * change the deadline, use {@link Overwritable#overwrite(Object)} on the
     * concrete packet implementation.
     *
     * @return a read-only observable wrapping the send-before deadline, never
     *         {@code null}; the contained value may be {@code null} if no deadline
     *         applies
     */
    ReadOnlyObservableValue<String> getSendBefore();

    /**
     * Returns an observable wait time before the packet should be sent.
     * <p>
     * This value specifies a delay in milliseconds that should elapse before this
     * packet is sent. A value of {@code null} or 0 indicates no delay - the packet
     * should be sent immediately. This can be used to implement rate limiting,
     * scheduling, or other timing-based transmission strategies.
     * <p>
     * <strong>Observable Behavior:</strong> The returned observable allows clients
     * to subscribe to changes in the wait time. When the packet is updated, the
     * observable will notify subscribers if the wait time changes.
     * <p>
     * <strong>Usage Example:</strong>
     * 
     * <pre>{@code
     * packet.getWait().subscribe(waitMs -> {
     *     if (waitMs != null && waitMs > 0) {
     *         scheduleDelayedSend(waitMs);
     *     }
     *     else {
     *         sendImmediately();
     *     }
     * });
     * }</pre>
     * <p>
     * The returned observable is read-only to prevent external modification. To
     * change the wait time, use {@link Overwritable#overwrite(Object)} on the
     * concrete packet implementation.
     *
     * @return a read-only observable wrapping the wait time in milliseconds, never
     *         {@code null}; the contained value may be {@code null} or 0 to
     *         indicate no delay
     */
    ReadOnlyObservableValue<Long> getWait();
}
