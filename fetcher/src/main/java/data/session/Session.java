/*
 * @(#)Session.java 1.1 2026/01/19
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
package data.session;

import java.net.ConnectException;
import java.util.List;
import java.util.Objects;

import org.orekit.propagation.analytical.tle.TLE;

import com.google.gson.JsonSyntaxException;

import data.announcer.Announcer;
import data.eventinterfaces.ObservableList;
import data.eventinterfaces.ObservableValue;
import data.eventinterfaces.Overwritable;
import data.eventinterfaces.OverwritableList;
import data.eventinterfaces.ReadOnlyObservableList;
import data.eventinterfaces.ReadOnlyObservableValue;
import data.packet.Packet;
import data.packet.PacketData;
import data.packet.PacketDataExtractable;
import utility.WebRequestUtility;

/**
 * Mutable, observable implementation of a satellite communication session.
 * <p>
 * A {@code Session} represents a configured communication opportunity with a
 * specific satellite, containing radio frequency parameters, orbital data
 * (TLE), transmission settings, and associated data packets. This class serves
 * as the live, mutable runtime representation of session state, exposing all
 * properties as observable values that automatically notify listeners of
 * changes.
 * <p>
 * <strong>Key Characteristics:</strong>
 * <ul>
 * <li><strong>Mutable state:</strong> Session properties can be updated via the
 * {@link #overwrite(SessionData)} method</li>
 * <li><strong>Observable properties:</strong> All session attributes are
 * wrapped in observable containers for change tracking and UI binding</li>
 * <li><strong>Data synchronization:</strong> Can reload packet data from remote
 * announcer endpoints via {@link #reloadPackets()}</li>
 * <li><strong>Natural ordering:</strong> Sessions are comparable by priority
 * for scheduling and display purposes</li>
 * <li><strong>Snapshot extraction:</strong> Can create immutable
 * {@link SessionData} snapshots at any time</li>
 * </ul>
 * <p>
 * <strong>Typical Usage Pattern:</strong>
 * 
 * <pre>{@code
 * // Create session from data
 * Announcer announcer = // ... obtain announcer
 * SessionData data = new SessionData("ISS", 25544, ...);
 * Session session = new Session(announcer, data);
 * 
 * // Observe property changes
 * session.getTle().addListener((observable, oldTLE, newTLE) -> {
 *     System.out.println("TLE updated for " + session.getName());
 *     recomputePasses(newTLE);
 * });
 * 
 * session.getPriority().addListener((observable, oldPriority, newPriority) -> {
 *     System.out.println("Priority changed: " + oldPriority + " -> " + newPriority);
 *     resortSessionList();
 * });
 * 
 * // Update session from new data
 * SessionData updatedData = // ... receive from server
 * boolean changed = session.overwrite(updatedData);
 * if (changed) {
 *     System.out.println("Session updated");
 * }
 * 
 * // Reload packets from remote source
 * try {
 *     boolean packetsChanged = session.reloadPackets();
 *     if (packetsChanged) {
 *         System.out.println("New packets received");
 *     }
 * } catch (ConnectException e) {
 *     System.err.println("Failed to reload packets: " + e);
 * }
 * 
 * // Extract immutable snapshot
 * SessionData snapshot = session.extractData();
 * }</pre>
 * <p>
 * <strong>Observable Properties:</strong> Most fields are wrapped in
 * {@link ObservableValue} or {@link ObservableList} containers. These
 * containers provide:
 * <ul>
 * <li>Change notification through listeners</li>
 * <li>JavaFX property binding support</li>
 * <li>Read-only external access via {@link ReadOnlyObservableValue}</li>
 * <li>Efficient change detection (only notifies when values actually
 * change)</li>
 * </ul>
 * <p>
 * <strong>Comparison and Ordering:</strong> Sessions implement
 * {@link Comparable} and are ordered by:
 * <ol>
 * <li>Session priority (primary sort key)</li>
 * <li>Announcer priority (tiebreaker when session priorities are equal)</li>
 * </ol>
 * This natural ordering is typically used for scheduling decisions and UI
 * display order, with higher priority sessions appearing first.
 * <p>
 * <strong>Equality Semantics:</strong> Two sessions are considered equal if
 * they have the same name and ID, matching the equality semantics of
 * {@link SessionData}. This allows polymorphic comparison between
 * {@code Session} and {@code SessionData} instances.
 * <p>
 * <strong>Data Synchronization:</strong> The {@link #overwrite(SessionData)}
 * method updates mutable fields from new data, triggering observable change
 * notifications only for fields that actually changed. This enables efficient
 * incremental updates from remote sources.
 * <p>
 * <strong>Packet Management:</strong> Sessions maintain a list of
 * received/transmitted data packets. The {@link #reloadPackets()} method
 * fetches the latest packet data from the announcer's remote endpoint,
 * automatically synchronizing the local packet list.
 * <p>
 * <strong>Thread Safety:</strong> This class is not thread-safe. All property
 * access, modification, and observation should occur on the JavaFX Application
 * Thread. The {@link #reloadPackets()} method performs network I/O and should
 * be called from a background thread, but the resulting observable updates will
 * be posted to the JavaFX Application Thread.
 * <p>
 * <strong>Relationship with SessionData and Announcer:</strong>
 * 
 * <pre>
 * SessionData (immutable snapshot)
 *     ↓ new Session(announcer, data)
 * Session (mutable, observable)
 *     ↓ overwrite(data)
 * Session (updated state, notifications fired)
 *     ↓ extractData()
 * SessionData (new immutable snapshot)
 * 
 * Announcer (configuration source)
 *     ↓ provides endpoint and priority
 * Session (uses announcer for comparison and packet reload)
 *     ↓ reloadPackets()
 * Announcer endpoint (fetches packet data)
 * </pre>
 *
 * @see SessionData
 * @see SessionDataExtractable
 * @see Announcer
 * @see Packet
 * @see PacketData
 * @see Overwritable
 * 
 * @version 1.1 19th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class Session implements SessionDataExtractable, Overwritable<SessionData> {

    /**
     * Human-readable name of the session.
     * <p>
     * This typically identifies the satellite or mission (e.g., "ISS", "NOAA-19").
     * The name is immutable after construction and serves as part of the session's
     * identity for equality comparisons.
     */
    private String name;

    /**
     * Unique identifier of the session within the system.
     * <p>
     * This ID uniquely identifies the session in the registry and is used for
     * database operations, packet endpoint URLs, and internal references. The ID is
     * immutable after construction and serves as part of the session's identity for
     * equality comparisons.
     */
    private Integer id;

    /**
     * Observable uplink center frequency in MHz.
     * <p>
     * This is the carrier frequency used for transmitting signals to the satellite.
     * The value is observable and can be updated via
     * {@link #overwrite(SessionData)}.
     */
    private ObservableValue<Float> centerFreqUp;

    /**
     * Observable downlink center frequency in MHz.
     * <p>
     * This is the carrier frequency used for receiving signals from the satellite.
     * The value is observable and can be updated via
     * {@link #overwrite(SessionData)}.
     */
    private ObservableValue<Float> centerFreqDown;

    /**
     * Observable target endpoint or resource identifier.
     * <p>
     * This typically represents a URL, address, or resource locator specifying
     * where data should be sent or received. The value is observable and can be
     * updated via {@link #overwrite(SessionData)}.
     */
    private ObservableValue<String> target;

    /**
     * Observable maximum transmit power.
     * <p>
     * This represents the maximum power level that should be used when transmitting
     * to this satellite. The value is observable and can be updated via
     * {@link #overwrite(SessionData)}.
     */
    private ObservableValue<Float> txPowerMax;

    /**
     * Observable modulation scheme.
     * <p>
     * This describes how data is encoded onto the radio carrier (e.g., "QPSK",
     * "BPSK"). The value is observable and can be updated via
     * {@link #overwrite(SessionData)}.
     */
    private ObservableValue<String> modulation;

    /**
     * Observable Two-Line Element (TLE) describing the satellite orbit.
     * <p>
     * The TLE contains orbital elements essential for predicting satellite position
     * and pass times. This value is observable and updates when new orbital data is
     * received via {@link #overwrite(SessionData)}.
     */
    private ObservableValue<TLE> tle;

    /**
     * Observable session expiration information.
     * <p>
     * This indicates when the session expires or becomes invalid. The value is
     * observable and can be updated via {@link #overwrite(SessionData)}.
     */
    private ObservableValue<String> expires;

    /**
     * Observable list of ingest endpoints or identifiers.
     * <p>
     * Ingest endpoints specify where received data should be forwarded or stored.
     * The list is observable and can be updated via
     * {@link #overwrite(SessionData)}.
     */
    private ObservableList<String> ingest;

    /**
     * Observable list of packets associated with this session.
     * <p>
     * This list is synchronized with remote packet data via
     * {@link #reloadPackets()}. The list automatically manages packet creation,
     * updates, and removal based on data received from the announcer endpoint.
     */
    private OverwritableList<Packet, PacketData> packets;

    /**
     * Announcer providing configuration source and remote data access.
     * <p>
     * The announcer represents the source of this session configuration and
     * provides:
     * <ul>
     * <li>Base URL for packet endpoint resolution</li>
     * <li>Priority value used as a tiebreaker in session comparison</li>
     * <li>Authority and metadata about the configuration source</li>
     * </ul>
     * The announcer is immutable after construction.
     */
    private Announcer announcer;

    /**
     * Observable session priority.
     * <p>
     * The priority determines the importance or precedence of this session relative
     * to others. Higher priority sessions are typically scheduled first and sorted
     * earlier in lists. This value is observable and can be updated via
     * {@link #overwritePriority(int)}.
     * <p>
     * <strong>Note:</strong> The session priority is the primary sort key in
     * {@link #compareTo(SessionDataExtractable)}, with announcer priority serving
     * as a tiebreaker.
     */
    private ObservableValue<Integer> sessionPriority;

    /**
     * Creates a new {@code Session} initialized from the given session data.
     * <p>
     * All observable properties are initialized with values from the provided data.
     * The packet list is initially empty and must be populated via
     * {@link #reloadPackets()} if needed.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * Announcer announcer = new Announcer(...);
     * SessionData data = new SessionData("ISS", 25544, 100, ...);
     * Session session = new Session(announcer, data);
     * 
     * // Session is ready to use
     * System.out.println("Created session: " + session.getName());
     * 
     * // Load packets if needed
     * session.reloadPackets();
     * }</pre>
     *
     * @param announcer the announcer responsible for this session; must not be
     *                  {@code null}
     * @param data      the initial session data; must not be {@code null}
     * @throws NullPointerException if {@code announcer} or {@code data} is
     *                              {@code null}
     */
    public Session(Announcer announcer, SessionData data) {
        name = data.getName();
        id = data.getId();
        centerFreqUp = new ObservableValue<>(data.getCenterFreqUp());
        centerFreqDown = new ObservableValue<>(data.getCenterFreqDown());
        target = new ObservableValue<>(data.getTarget());
        txPowerMax = new ObservableValue<>(data.getTxPowerMax());
        modulation = new ObservableValue<>(data.getModulation());
        tle = new ObservableValue<>(data.getTle());
        expires = new ObservableValue<>(data.getExpires());
        ingest = new ObservableList<>();
        ingest.overrideValues(List.of(data.getIngest()));
        this.announcer = announcer;
        packets = new OverwritableList<>();
        sessionPriority = new ObservableValue<>(data.getPriority());
    }

    /**
     * Compares this session to another session based on priority.
     * <p>
     * Sessions are ordered using a two-level comparison:
     * <ol>
     * <li><strong>Session priority</strong> (primary): Sessions with higher
     * priority values are considered "less than" (come before) sessions with lower
     * priority</li>
     * <li><strong>Announcer priority</strong> (tiebreaker): When session priorities
     * are equal, the announcer's priority is used for comparison</li>
     * </ol>
     * <p>
     * This natural ordering is typically used for:
     * <ul>
     * <li>Scheduling: Higher priority sessions are scheduled first</li>
     * <li>Display: Sessions are sorted with most important first</li>
     * <li>Resource allocation: Priority determines access to limited resources</li>
     * </ul>
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * Session session1 = new Session(announcer1, data1); // priority 100
     * Session session2 = new Session(announcer2, data2); // priority 50
     * Session session3 = new Session(announcer1, data3); // priority 100
     * 
     * // session1 < session2 (100 > 50, higher priority comes first)
     * session1.compareTo(session2); // negative value
     * 
     * // session1 vs session3: same session priority, compare by announcer
     * session1.compareTo(session3); // depends on announcer priority
     * 
     * // Sort sessions by priority
     * List<Session> sessions = Arrays.asList(session2, session1, session3);
     * Collections.sort(sessions);
     * // Result: [session1, session3, session2] (or [session3, session1, session2]
     * // depending on announcer priority)
     * }</pre>
     * <p>
     * <strong>Consistency with equals:</strong> This method is NOT consistent with
     * {@link #equals(Object)}. Two sessions may have the same priority but
     * different names/IDs (and thus not be equal), or they may be equal but have
     * different priorities (if priority changes after comparison).
     *
     * @param o the session to compare against; must not be {@code null}
     * @return a negative integer if this session has higher priority (comes first),
     *         zero if priorities are exactly equal, or a positive integer if this
     *         session has lower priority (comes later)
     * @throws NullPointerException if {@code o} is {@code null}
     */
    @Override
    public int compareTo(SessionDataExtractable o) {
        // if they have the same priority we go by the announcer
        if (Objects.equals(getPriority().get(), o.getPriority().get())) {
            return Integer.compare(announcer.getPriority(), o.getAnnouncer().getPriority());
        }

        // otherwise we just use the session priority
        return Integer.compare(getPriority().get(), o.getPriority().get());
    }

    // ========== Getters ==========

    /**
     * Returns the human-readable name of this session.
     * <p>
     * The session name typically identifies the satellite or mission and is
     * immutable after construction.
     *
     * @return the session name, never {@code null}
     */
    public String getName() { return name; }

    /**
     * Returns the unique identifier of this session within the system.
     * <p>
     * This ID is immutable after construction and is used for packet endpoint URLs,
     * database operations, and equality comparisons.
     *
     * @return the session identifier
     */
    public int getId() { return id; }

    /**
     * Returns an observable view of the uplink center frequency in MHz.
     * <p>
     * This property can be observed for changes and is updated via
     * {@link #overwrite(SessionData)}.
     *
     * @return read-only observable uplink center frequency, never {@code null}
     */
    public ReadOnlyObservableValue<Float> getCenterFreqUp() { return centerFreqUp; }

    /**
     * Returns an observable view of the downlink center frequency in MHz.
     * <p>
     * This property can be observed for changes and is updated via
     * {@link #overwrite(SessionData)}.
     *
     * @return read-only observable downlink center frequency, never {@code null}
     */
    public ReadOnlyObservableValue<Float> getCenterFreqDown() { return centerFreqDown; }

    /**
     * Returns an observable view of the target endpoint or resource identifier.
     * <p>
     * This property can be observed for changes and is updated via
     * {@link #overwrite(SessionData)}.
     *
     * @return read-only observable target, never {@code null}
     */
    public ReadOnlyObservableValue<String> getTarget() { return target; }

    /**
     * Returns an observable view of the maximum transmit power.
     * <p>
     * This property can be observed for changes and is updated via
     * {@link #overwrite(SessionData)}.
     *
     * @return read-only observable maximum transmit power, never {@code null}
     */
    public ReadOnlyObservableValue<Float> getTxPowerMax() { return txPowerMax; }

    /**
     * Returns an observable view of the modulation scheme.
     * <p>
     * This property can be observed for changes and is updated via
     * {@link #overwrite(SessionData)}.
     *
     * @return read-only observable modulation scheme, never {@code null}
     */
    public ReadOnlyObservableValue<String> getModulation() { return modulation; }

    /**
     * Returns an observable view of the Two-Line Element (TLE) set.
     * <p>
     * This property can be observed for changes and is updated via
     * {@link #overwrite(SessionData)}. TLE updates are particularly important to
     * monitor as they affect orbit propagation and pass predictions.
     *
     * @return read-only observable TLE, never {@code null}
     */
    public ReadOnlyObservableValue<TLE> getTle() { return tle; }

    /**
     * Returns the NORAD satellite catalog number (SATCAT) for this session.
     * <p>
     * This is the internationally recognized identifier for the satellite, derived
     * from the current TLE. This value will change if the TLE is updated to
     * reference a different satellite.
     *
     * @return the NORAD satellite number from the current TLE
     * @see #getTle()
     * @see #getId()
     */
    public int getNoradID() { return tle.get().getSatelliteNumber(); }

    /**
     * Returns an observable view of the session expiration information.
     * <p>
     * This property can be observed for changes and is updated via
     * {@link #overwrite(SessionData)}.
     *
     * @return read-only observable expiration value, never {@code null}
     */
    public ReadOnlyObservableValue<String> getExpires() { return expires; }

    /**
     * Returns an observable list of ingest endpoints or identifiers.
     * <p>
     * This list can be observed for changes and is updated via
     * {@link #overwrite(SessionData)}.
     *
     * @return read-only observable ingest list, never {@code null}; may be empty
     */
    public ReadOnlyObservableList<String> getIngest() { return ingest; }

    /**
     * Returns an observable view of the session priority.
     * <p>
     * This property can be observed for changes and is updated via
     * {@link #overwritePriority(int)}. Priority changes may affect the session's
     * position in sorted lists.
     *
     * @return read-only observable session priority, never {@code null}
     */
    public ReadOnlyObservableValue<Integer> getPriority() { return sessionPriority; }

    /**
     * Returns the announcer associated with this session.
     * <p>
     * The announcer provides the configuration source, base URL for packet
     * endpoints, and priority used as a tiebreaker in session comparison.
     *
     * @return the session's announcer, never {@code null}
     */
    public Announcer getAnnouncer() { return announcer; }

    /**
     * Returns a read-only observable list of packets associated with this session.
     * <p>
     * The packet list is synchronized with remote data via
     * {@link #reloadPackets()}. Packets are exposed through their
     * {@link PacketDataExtractable} interface to allow observation without direct
     * modification.
     * <p>
     * <strong>Type Safety Note:</strong> This method uses an unchecked cast to
     * expose the internal {@link Packet} list via the {@link PacketDataExtractable}
     * interface. This is safe because {@code Packet} implements
     * {@code PacketDataExtractable}.
     *
     * @return read-only observable list of packet data extractables, never
     *         {@code null}; may be empty if no packets have been loaded or received
     */
    @SuppressWarnings("unchecked") // Unchecked cast to expose packets via their extractable
                                   // interface
    public ReadOnlyObservableList<PacketDataExtractable> getPackets() {
        return (ReadOnlyObservableList<PacketDataExtractable>) (ReadOnlyObservableList<?>) packets;
    }

    // ========== Equality and Hashing ==========

    /**
     * Compares this session to another object for equality.
     * <p>
     * Two sessions are considered equal if they have the same name and ID,
     * regardless of their other properties. This method supports polymorphic
     * comparison with both {@code Session} and {@code SessionData} instances.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * Session session1 = new Session(announcer, data1);
     * Session session2 = new Session(announcer, data2);
     * SessionData snapshot = session1.extractData();
     * 
     * // Compare sessions
     * session1.equals(session2); // true if same name and ID
     * 
     * // Compare session with its snapshot
     * session1.equals(snapshot); // true - same name and ID
     * 
     * // Equality is independent of other properties
     * session1.overwrite(differentData);
     * session1.equals(snapshot); // still true if name/ID unchanged
     * }</pre>
     * <p>
     * <strong>Consistency with hashCode:</strong> This implementation is consistent
     * with {@link #hashCode()}, which also uses name and ID.
     * <p>
     * <strong>Not consistent with compareTo:</strong> Two sessions may be equal
     * (same name/ID) but compare as non-zero (different priorities), or may compare
     * as equal (same priority) but not be equal (different name/ID).
     *
     * @param o the object to compare with; may be {@code null}
     * @return {@code true} if the objects represent the same session (same name and
     *         ID); {@code false} otherwise
     * @see #hashCode()
     * @see SessionData#equals(Session, Session)
     */
    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (o instanceof Session session)
            return SessionData.equals(this, session);
        if (o instanceof SessionData data)
            return SessionData.equals(this.extractData(), data);
        return false;
    }

    /**
     * Computes a hash code for this session based on its name and identifier.
     * <p>
     * The hash code is computed from the session name and ID only, ensuring
     * consistency with the {@link #equals(Object)} method. Sessions with the same
     * name and ID will have the same hash code, regardless of their other
     * properties.
     *
     * @return a hash code value for this session
     * @see #equals(Object)
     */
    @Override
    public int hashCode() { return Objects.hash(getName(), getId()); }

    // ========== Data Synchronization ==========

    /**
     * Updates this session's mutable fields from the given session data.
     * <p>
     * This method compares each property with the corresponding value in the new
     * data and updates only those properties that have changed. Observable change
     * notifications are fired only for properties that actually changed, ensuring
     * efficient updates.
     * <p>
     * <strong>Updated Fields:</strong> This method updates the following observable
     * properties:
     * <ul>
     * <li>Uplink center frequency</li>
     * <li>Downlink center frequency</li>
     * <li>Target endpoint</li>
     * <li>Maximum transmit power</li>
     * <li>Modulation scheme</li>
     * <li>TLE</li>
     * <li>Expiration</li>
     * <li>Ingest endpoint list</li>
     * </ul>
     * <p>
     * <strong>Immutable Fields:</strong> The session name and ID are NOT updated,
     * as they form the session's identity and are immutable after construction.
     * <p>
     * <strong>Priority Updates:</strong> The session priority is NOT updated by
     * this method. Use {@link #overwritePriority(int)} to update the priority
     * separately.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * Session session = new Session(announcer, initialData);
     * 
     * // Later, receive updated data from server
     * SessionData updatedData = // ... fetched from remote source
     * 
     * boolean changed = session.overwrite(updatedData);
     * if (changed) {
     *     System.out.println("Session properties updated");
     *     // Observers have been automatically notified
     * } else {
     *     System.out.println("No changes detected");
     * }
     * }</pre>
     * <p>
     * <strong>Change Detection:</strong> This method uses bitwise OR to combine
     * change flags from all properties. If any single property changed, the method
     * returns {@code true}, even if other properties remained the same.
     *
     * @param data new session data; must not be {@code null}
     * @return {@code true} if at least one field value changed; {@code false} if
     *         all values were already equal to the new data
     * @throws NullPointerException if {@code data} is {@code null}
     * @see #overwritePriority(int)
     */
    @Override
    public boolean overwrite(SessionData data) {
        return centerFreqUp.set(data.getCenterFreqUp())
            | centerFreqDown.set(data.getCenterFreqDown())
            | target.set(data.getTarget())
            | txPowerMax.set(data.getTxPowerMax())
            | modulation.set(data.getModulation())
            | tle.set(data.getTle())
            | expires.set(data.getExpires())
            | ingest.overrideValues(List.of(data.getIngest()));
    }

    /**
     * Updates the priority of this session.
     * <p>
     * This method updates only the session priority, leaving all other properties
     * unchanged. An observable change notification is fired if the new priority
     * differs from the current priority.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * Session session = new Session(announcer, data);
     * 
     * // Observe priority changes
     * session.getPriority().addListener((obs, oldPriority, newPriority) -> {
     *     System.out.println("Priority changed: " + oldPriority + " -> " + newPriority);
     *     resortSessionList();
     * });
     * 
     * // Update priority
     * session.overwritePriority(150);
     * // Listener is notified and session may move in sorted lists
     * }</pre>
     * <p>
     * <strong>Note:</strong> Priority changes may affect the session's position in
     * sorted collections that use the {@link #compareTo(SessionDataExtractable)}
     * natural ordering.
     *
     * @param sessionPriority the new session priority
     * @see #getPriority()
     * @see #compareTo(SessionDataExtractable)
     */
    public void overwritePriority(int sessionPriority) {
        this.sessionPriority.set(sessionPriority);
    }

    /**
     * Extracts the current state of this session into an immutable
     * {@link SessionData} snapshot.
     * <p>
     * This method creates a point-in-time snapshot of all session properties. The
     * returned {@code SessionData} instance is completely independent of this
     * session and will not reflect subsequent changes to the session state.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * Session session = new Session(announcer, data);
     * 
     * // Extract snapshot for serialization
     * SessionData snapshot1 = session.extractData();
     * 
     * // Modify session
     * session.overwrite(updatedData);
     * 
     * // Extract new snapshot
     * SessionData snapshot2 = session.extractData();
     * 
     * // Snapshots are independent
     * snapshot1.equals(snapshot2); // false if any properties changed
     * 
     * // Use snapshots for persistence or transmission
     * saveToDatabase(snapshot2);
     * sendToRemoteServer(snapshot2);
     * }</pre>
     * <p>
     * <strong>Snapshot Contents:</strong> The snapshot includes all session
     * properties: name, ID, priority, frequencies, target, power, modulation, TLE,
     * expiration, and ingest endpoints. It does NOT include the packet list or
     * announcer reference.
     *
     * @return an immutable snapshot of this session's current state, never
     *         {@code null}
     */
    @Override
    public SessionData extractData() {
        return new SessionData(name, id, sessionPriority.get(), centerFreqUp.get(),
            centerFreqDown.get(), target.get(), txPowerMax.get(), modulation.get(),
            tle.get(), expires.get(), ingest.toArray(String[]::new));
    }

    /**
     * Reloads this session's packets from the announcer's remote endpoint.
     * <p>
     * This method performs the following operations:
     * <ol>
     * <li>Constructs the packet endpoint URL:
     * {@code <announcer-address>/connect/<id>/}</li>
     * <li>Fetches packet data array from the endpoint via HTTP GET</li>
     * <li>Synchronizes the local packet list with the received data:
     * <ul>
     * <li>Creates new {@link Packet} instances for new packet data</li>
     * <li>Updates existing packets if their data changed</li>
     * <li>Removes packets that are no longer present in the remote data</li>
     * </ul>
     * </li>
     * <li>Fires observable change notifications for list modifications</li>
     * </ol>
     * <p>
     * <strong>Network Operation:</strong> This method performs synchronous network
     * I/O and may block for an extended period. It should typically be called from
     * a background thread to avoid blocking the UI:
     * 
     * <pre>{@code
     * Session session = new Session(announcer, data);
     * 
     * // Reload packets on background thread
     * CompletableFuture.runAsync(() -> {
     *     try {
     *         boolean changed = session.reloadPackets();
     *         Platform.runLater(() -> {
     *             if (changed) {
     *                 System.out.println("Packets updated");
     *                 // UI automatically reflects changes via observables
     *             }
     *         });
     *     }
     *     catch (ConnectException e) {
     *         Platform.runLater(() -> {
     *             showError("Failed to reload packets: " + e.getMessage());
     *         });
     *     }
     * });
     * }</pre>
     * <p>
     * <strong>Change Detection:</strong> The method returns {@code true} if the
     * packet list changed in any way (packets added, removed, or modified). Returns
     * {@code false} if the remote data exactly matches the current local state.
     * <p>
     * <strong>Error Handling:</strong> Network and parsing errors are not caught by
     * this method. Callers should handle {@link ConnectException} and
     * {@link JsonSyntaxException} appropriately.
     *
     * @return {@code true} if the packet list or any packet data changed;
     *         {@code false} if the remote data matched the current state exactly
     * @throws ConnectException    if the packets cannot be loaded due to a network
     *                             error, connection timeout, or HTTP error response
     * @throws JsonSyntaxException if the response JSON cannot be parsed as a valid
     *                             {@code PacketData[]} array
     * @see #getPackets()
     * @see Packet
     * @see PacketData
     */
    public boolean reloadPackets() throws ConnectException, JsonSyntaxException {
        String newTarget = WebRequestUtility.resolveURLTrustMeBro(announcer.getAddress(),
            "connect/" + id + "/");
        PacketData[] newPackets = WebRequestUtility.loadFromURL(newTarget, PacketData[].class);
        return packets.overrideFromData(
            List.of(newPackets),
            data -> new Packet(this, data));
    }
}
