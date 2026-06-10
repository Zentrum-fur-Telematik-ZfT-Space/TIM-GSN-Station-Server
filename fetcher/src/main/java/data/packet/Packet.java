/*
 * @(#)Packet.java 1.1 2026/01/14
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

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import data.eventinterfaces.ListUpdateInfo;
import data.eventinterfaces.ObservableList;
import data.eventinterfaces.ObservableValue;
import data.eventinterfaces.Overwritable;
import data.eventinterfaces.ReadOnlyObservableList;
import data.eventinterfaces.ReadOnlyObservableValue;
import data.session.Session;

/**
 * Represents a packet belonging to a {@link Session}.
 * <p>
 * A {@code Packet} is a mutable, observable wrapper around {@link PacketData}
 * that enables reactive programming patterns. All mutable fields are exposed as
 * observable values ({@link ObservableValue}) or lists
 * ({@link ObservableList}), allowing clients to subscribe to changes and update
 * UI or trigger actions in response to packet state modifications.
 * <p>
 * <strong>Immutable Identifiers:</strong> The {@code sessionID} and
 * {@code requestID} serve as permanent identifiers for this packet. These
 * values are set during construction and cannot be changed via
 * {@link #overwrite(PacketData)}. They uniquely identify the packet within the
 * system.
 * <p>
 * <strong>Mutable Observable Fields:</strong> All other fields (sequence ID,
 * prerequisites, contents, dates, timing constraints) are mutable and exposed
 * as observable properties. When updated via {@code overwrite()}, each modified
 * field triggers change notifications to its registered listeners.
 * <p>
 * <strong>Typical Usage Pattern:</strong>
 * 
 * <pre>{@code
 * // Create a packet from data
 * PacketData data = new PacketData(...);
 * Packet packet = new Packet(session, data);
 * 
 * // Subscribe to changes in packet contents
 * packet.getContents().subscribe(newContents -> {
 *     System.out.println("Packet contents changed: " + newContents);
 * });
 * 
 * // Subscribe to changes in prerequisites
 * packet.getAfter().subscribe(new ArrayEvent<Integer>() {
 *     &#64;Override
 *     public void onElementAdded(Integer prerequisiteId) {
 *         System.out.println("New prerequisite: " + prerequisiteId);
 *     }
 * });
 * 
 * // Update packet from new data (triggers notifications)
 * PacketData updatedData = fetchFromServer();
 * boolean changed = packet.overwrite(updatedData);
 * if (changed) {
 *     System.out.println("Packet was updated");
 * }
 * }</pre>
 * <p>
 * <strong>Identity and Equality:</strong> Equality is defined in terms of
 * {@link PacketData} equivalence rather than object identity. This allows
 * packets to be compared with both other {@code Packet} instances and
 * {@code PacketData} objects based on their logical content, not their memory
 * addresses. Two packets with the same field values are considered equal even
 * if they are different object instances.
 * <p>
 * <strong>Relationship with Session:</strong> Each packet maintains a reference
 * to its owning {@link Session}. This bidirectional relationship allows packets
 * to access session-level information and allows sessions to manage their
 * packet collections. The session reference can be updated via
 * {@link #initialize(Session)} if needed during deserialization or
 * reconstruction scenarios.
 * <p>
 * <strong>Thread Safety:</strong> This class is <strong>not
 * thread-safe</strong>. The observable fields inherit thread safety
 * characteristics from {@link ObservableValue} and {@link ObservableList},
 * which are not thread-safe. External synchronization is required for
 * concurrent access from multiple threads.
 * <p>
 * <strong>Dependency Ordering:</strong> The {@code after} field specifies
 * prerequisite packets that must be sent before this packet. This enables
 * complex packet ordering and dependency management in communication protocols.
 *
 * @see PacketData
 * @see PacketDataExtractable
 * @see Session
 * @see Overwritable
 * 
 * @version 1.1 14th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class Packet implements PacketDataExtractable, Overwritable<PacketData> {

    /**
     * Identifier of the owning session (immutable).
     * <p>
     * This value is set during construction and never changes. It links this packet
     * to its parent session and is used for routing and organization.
     */
    private final long sessionID;

    /**
     * Identifier of the associated request (immutable).
     * <p>
     * This value is set during construction and never changes. It uniquely
     * identifies the request or transaction this packet belongs to.
     */
    private final long requestID;

    /**
     * Sequence number of this packet (mutable, observable).
     * <p>
     * The sequence ID determines the order of this packet relative to others in the
     * same session. Changes to this value trigger notifications to subscribers.
     */
    private final ObservableValue<Integer> sequenceID;

    /**
     * List of packet sequence IDs that must precede this packet (mutable,
     * observable).
     * <p>
     * This list defines dependency constraints - packets with these sequence IDs
     * must be sent before this packet can be sent. Changes to this list (additions,
     * removals, reordering) trigger appropriate notifications to subscribers.
     */
    private final ObservableList<Integer> after;

    /**
     * Packet payload or contents (mutable, observable).
     * <p>
     * This string contains the actual data or message carried by this packet.
     * Changes to the contents trigger notifications to subscribers.
     */
    private final ObservableValue<String> contents;

    /**
     * Timestamp or date associated with this packet (mutable, observable).
     * <p>
     * This field typically represents when the packet was created or when it should
     * be processed. The exact format and interpretation depend on the application.
     * Changes trigger notifications to subscribers.
     */
    private final ObservableValue<String> date;

    /**
     * Deadline before which this packet should be sent (mutable, observable).
     * <p>
     * This field specifies a time constraint for packet transmission. Packets not
     * sent before this deadline may be considered expired or invalid. Changes
     * trigger notifications to subscribers.
     */
    private final ObservableValue<String> sendBefore;

    /**
     * Optional wait time before sending the packet (mutable, observable).
     * <p>
     * This value specifies a delay in milliseconds that should elapse before this
     * packet is sent. A value of {@code null} or 0 indicates no delay. Changes
     * trigger notifications to subscribers.
     */
    private final ObservableValue<Long> wait;

    /**
     * The session this packet belongs to.
     * <p>
     * This bidirectional reference allows the packet to access session-level
     * information and allows the session to manage this packet. The reference can
     * be updated via {@link #initialize(Session)} if needed.
     */
    private Session session;

    /**
     * Creates a new {@code Packet} initialized from the given {@link PacketData}.
     * <p>
     * This constructor initializes all fields from the provided data object:
     * <ul>
     * <li>Immutable identifiers ({@code sessionID}, {@code requestID}) are copied
     * directly and cannot be changed later</li>
     * <li>Mutable fields are wrapped in observable containers
     * ({@link ObservableValue} or {@link ObservableList})</li>
     * <li>The {@code after} array is converted to a list of boxed integers</li>
     * </ul>
     * <p>
     * No change notifications are fired during construction since no listeners can
     * be registered yet. Listeners subscribed after construction will only receive
     * notifications for subsequent changes.
     * <p>
     * <strong>Session Reference:</strong> The packet stores a reference to the
     * provided session, creating a bidirectional relationship. The session should
     * also maintain a reference to this packet in its packet collection.
     *
     * @param session the session this packet belongs to (must not be {@code null})
     * @param data    the initial packet data containing field values (must not be
     *                {@code null})
     * @throws NullPointerException if {@code session} or {@code data} is
     *                              {@code null}
     */
    public Packet(Session session, PacketData data) {
        this.session = session;
        sessionID = data.sessionID;
        requestID = data.requestID;
        sequenceID = new ObservableValue<>(data.sequenceID);
        after = new ObservableList<>();
        after.overrideValues(Arrays.stream(data.getAfter()).boxed().toList());
        contents = new ObservableValue<>(data.contents);
        date = new ObservableValue<>(data.date);
        sendBefore = new ObservableValue<>(data.sendBefore);
        wait = new ObservableValue<>(data.wait);
    }

    /**
     * Assigns or reassigns the session associated with this packet.
     * <p>
     * This method updates the session reference without affecting any other packet
     * fields, observable properties, or listeners. It does not trigger any change
     * notifications.
     * <p>
     * <strong>Use Cases:</strong>
     * <ul>
     * <li>Reassigning packets during session reconstruction or deserialization</li>
     * <li>Moving packets between sessions (though this is uncommon)</li>
     * <li>Fixing or updating session references after object graph restoration</li>
     * </ul>
     * <p>
     * <strong>Note:</strong> Changing the session reference does not change the
     * packet's identity or its immutable {@code sessionID} field. The
     * {@code sessionID} remains constant regardless of which {@link Session} object
     * this packet references.
     *
     * @param session the session to associate with this packet (must not be
     *                {@code null})
     * @throws NullPointerException if {@code session} is {@code null}
     */
    public void initialize(Session session) { this.session = session; }

    // Getters

    /**
     * Returns the session identifier.
     * <p>
     * This is an immutable identifier that uniquely identifies the session this
     * packet belongs to within the system.
     *
     * @return the session identifier
     */
    public long getSessionID() { return sessionID; }

    /**
     * Returns the request identifier.
     * <p>
     * This is an immutable identifier that uniquely identifies the request or
     * transaction this packet is associated with.
     *
     * @return the request identifier
     */
    public long getRequestID() { return requestID; }

    /**
     * Returns the observable sequence ID of this packet.
     * <p>
     * The sequence ID determines the ordering of this packet relative to others in
     * the same session. Clients can subscribe to this value to receive
     * notifications when the sequence ID changes.
     * <p>
     * The returned observable is read-only to prevent external modification.
     * Updates should be performed via {@link #overwrite(PacketData)}.
     *
     * @return read-only observable wrapping the sequence ID, never {@code null}
     */
    public ReadOnlyObservableValue<Integer> getSequenceID() { return sequenceID; }

    /**
     * Returns the observable list of prerequisite packet sequence IDs.
     * <p>
     * This list contains the sequence IDs of packets that must be sent before this
     * packet can be sent. Clients can subscribe to this list to receive
     * notifications when prerequisites are added, removed, or reordered.
     * <p>
     * The returned list is read-only to prevent external modification. Updates
     * should be performed via {@link #overwrite(PacketData)}.
     *
     * @return read-only observable list of prerequisite sequence IDs, never
     *         {@code null}; may be empty if this packet has no prerequisites
     */
    public ReadOnlyObservableList<Integer> getAfter() { return after; }

    /**
     * Returns the observable packet contents.
     * <p>
     * This contains the actual data or message payload carried by the packet.
     * Clients can subscribe to receive notifications when the contents change.
     * <p>
     * The returned observable is read-only to prevent external modification.
     * Updates should be performed via {@link #overwrite(PacketData)}.
     *
     * @return read-only observable wrapping the packet contents, never
     *         {@code null}; the contents value itself may be {@code null}
     */
    public ReadOnlyObservableValue<String> getContents() { return contents; }

    /**
     * Returns the observable date or timestamp of this packet.
     * <p>
     * This field typically represents when the packet was created or when it should
     * be processed. Clients can subscribe to receive notifications when the date
     * changes.
     * <p>
     * The returned observable is read-only to prevent external modification.
     * Updates should be performed via {@link #overwrite(PacketData)}.
     *
     * @return read-only observable wrapping the date, never {@code null}; the date
     *         value itself may be {@code null}
     */
    public ReadOnlyObservableValue<String> getDate() { return date; }

    /**
     * Returns the observable send-before constraint.
     * <p>
     * This field specifies a deadline before which the packet should be sent.
     * Clients can subscribe to receive notifications when the deadline changes.
     * <p>
     * The returned observable is read-only to prevent external modification.
     * Updates should be performed via {@link #overwrite(PacketData)}.
     *
     * @return read-only observable wrapping the send-before deadline, never
     *         {@code null}; the deadline value itself may be {@code null}
     */
    public ReadOnlyObservableValue<String> getSendBefore() { return sendBefore; }

    /**
     * Returns the observable wait time before sending.
     * <p>
     * This value specifies a delay in milliseconds that should elapse before this
     * packet is sent. A {@code null} or 0 value indicates no delay. Clients can
     * subscribe to receive notifications when the wait time changes.
     * <p>
     * The returned observable is read-only to prevent external modification.
     * Updates should be performed via {@link #overwrite(PacketData)}.
     *
     * @return read-only observable wrapping the wait time in milliseconds, never
     *         {@code null}; the wait time value itself may be {@code null}
     */
    public ReadOnlyObservableValue<Long> getWait() { return wait; }

    /**
     * Returns the session associated with this packet.
     * <p>
     * This provides access to the owning session object, enabling navigation from
     * packet to session in the object graph. The session reference can be updated
     * via {@link #initialize(Session)} if needed.
     *
     * @return the session this packet belongs to, never {@code null} (assuming
     *         proper initialization)
     */
    public Session getSession() { return session; }

    /**
     * Updates this packet's mutable observable fields from the given data object.
     * <p>
     * This method synchronizes the packet's state with the provided data by
     * updating each mutable field individually. For each field that changes, the
     * corresponding observable triggers change notifications to its registered
     * listeners.
     * <p>
     * <strong>What Changes:</strong>
     * <ul>
     * <li>Sequence ID - updated via {@link ObservableValue#set(Object)}</li>
     * <li>Prerequisites (after list) - updated via
     * {@link ObservableList#overrideValues(List)}</li>
     * <li>Contents - updated via {@code ObservableValue.set()}</li>
     * <li>Date - updated via {@code ObservableValue.set()}</li>
     * <li>Send-before deadline - updated via {@code ObservableValue.set()}</li>
     * <li>Wait time - updated via {@code ObservableValue.set()}</li>
     * </ul>
     * <p>
     * <strong>What Doesn't Change:</strong>
     * <ul>
     * <li>Session ID - immutable identifier</li>
     * <li>Request ID - immutable identifier</li>
     * <li>Session reference - use {@link #initialize(Session)} to update</li>
     * </ul>
     * <p>
     * <strong>Change Detection:</strong> Each observable field determines
     * independently whether its value actually changed. For
     * {@link ObservableValue}, this uses reference equality and
     * {@link Object#equals(Object)} comparison. For {@link ObservableList}, this
     * uses {@link ListUpdateInfo} to detect additions, removals, and reordering.
     * <p>
     * <strong>Event Notification:</strong> Listeners are notified synchronously on
     * the calling thread for each field that changes. Notifications occur as each
     * field is updated, not in a batch at the end.
     * <p>
     * <strong>Implementation Note:</strong> This method uses bitwise OR ({@code |})
     * rather than logical OR ({@code ||}) to combine results. This ensures all
     * fields are updated even if an earlier field returns {@code true}. With
     * logical OR, evaluation would short-circuit and skip later updates.
     *
     * @param data source of new field values (must not be {@code null})
     * @return {@code true} if at least one field value changed; {@code false} if
     *         all fields already matched the provided data and no changes or
     *         notifications occurred
     * @throws NullPointerException if {@code data} is {@code null}
     * @see ObservableValue#set(Object)
     * @see ObservableList#overrideValues(List)
     */
    @Override
    public boolean overwrite(PacketData data) {
        return sequenceID.set(data.sequenceID)
            | after.overrideValues(Arrays.stream(data.getAfter()).boxed().toList())
            | contents.set(data.contents)
            | date.set(data.date)
            | sendBefore.set(data.sendBefore)
            | wait.set(data.wait);
    }

    /**
     * Extracts an immutable {@link PacketData} snapshot of this packet's current
     * state.
     * <p>
     * This method creates a new {@code PacketData} object containing the current
     * values of all packet fields. The returned object is independent of this
     * packet - subsequent changes to this packet will not affect the extracted
     * data, and modifications to the returned data (if it were mutable) would not
     * affect this packet.
     * <p>
     * <strong>Field Extraction:</strong> All fields are read from their current
     * observable wrappers:
     * <ul>
     * <li>Immutable identifiers are copied directly</li>
     * <li>Observable values are unwrapped via {@link ObservableValue#get()}</li>
     * <li>The observable list is converted to a primitive int array</li>
     * </ul>
     * <p>
     * <strong>Completeness:</strong> This implementation includes all packet
     * fields, including session ID, request ID, sequence ID, prerequisites,
     * contents, date, send-before deadline, and wait time. The extracted data is a
     * complete representation of the packet's current state.
     * <p>
     * <strong>Thread Safety:</strong> This method is not thread-safe. If the packet
     * is modified concurrently while extracting data, the returned snapshot may
     * contain an inconsistent mix of old and new values.
     *
     * @return a new {@code PacketData} instance representing the current state,
     *         never {@code null}
     */
    @Override
    public PacketData extractData() {
        return new PacketData(
            sessionID,
            requestID,
            sequenceID.get(),
            after.stream().mapToInt(value -> value).toArray(),
            contents.get(),
            date.get(),
            sendBefore.get(),
            wait.get());
    }

    /**
     * Compares this packet to another object for equality.
     * <p>
     * Equality is based on {@link PacketData} semantics rather than object
     * identity, meaning two packets with the same field values are considered equal
     * even if they are different object instances. This method supports polymorphic
     * comparison with both {@code Packet} and {@code PacketData} instances.
     * <p>
     * <strong>Comparison Strategy:</strong>
     * <ul>
     * <li>Reference equality ({@code this == o}) returns {@code true}
     * immediately</li>
     * <li>If {@code o} is a {@code Packet}, delegates to
     * {@link PacketData#equals(PacketDataExtractable, Object)}</li>
     * <li>If {@code o} is a {@code PacketData}, delegates to the same equality
     * method</li>
     * <li>Otherwise returns {@code false}</li>
     * </ul>
     * <p>
     * This design allows flexible comparison across different packet
     * representations while maintaining consistency with the {@link PacketData}
     * equality contract.
     *
     * @param o the object to compare with; may be {@code null}
     * @return {@code true} if the objects represent the same packet data based on
     *         field values, {@code false} otherwise
     * @see PacketData#equals(PacketDataExtractable, Object)
     * @see #hashCode()
     */
    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (o instanceof Packet packet)
            return PacketData.equals(this, packet);
        if (o instanceof PacketData data)
            return PacketData.equals(this, data);
        return false;
    }

    /**
     * Computes a hash code consistent with {@link #equals(Object)}.
     * <p>
     * The hash code is computed solely from the {@code contents} field.
     *
     * @return a hash code value for this packet
     * @see #equals(Object)
     */
    @Override
    public int hashCode() { return Objects.hash(contents); }
}
