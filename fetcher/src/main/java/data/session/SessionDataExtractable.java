/*
 * @(#)SessionDataExtractable.java 1.1 2026/01/19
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

import org.orekit.propagation.analytical.tle.TLE;

import data.announcer.AnnouncerDataExtractable;
import data.eventinterfaces.Extractable;
import data.eventinterfaces.ReadOnlyObservableList;
import data.eventinterfaces.ReadOnlyObservableValue;
import data.packet.PacketDataExtractable;

/**
 * Provides read-only, observable access to satellite communication session
 * data.
 * <p>
 * A session represents a configured communication opportunity with a specific
 * satellite, including radio frequency parameters, orbital data (TLE),
 * transmission settings, and associated data packets. This interface exposes
 * session state as observable properties that automatically notify listeners of
 * changes, enabling reactive UI and business logic.
 * <p>
 * <strong>Core Capabilities:</strong>
 * <ul>
 * <li><strong>Observable properties:</strong> All session attributes
 * (frequencies, TLE, priority, etc.) are exposed as
 * {@link ReadOnlyObservableValue} instances</li>
 * <li><strong>Data extraction:</strong> Ability to create immutable
 * {@link SessionData} snapshots via {@link Extractable}</li>
 * <li><strong>Natural ordering:</strong> Sessions can be compared and sorted
 * via {@link Comparable}, typically by priority and announcer priority</li>
 * </ul>
 * <p>
 * <strong>Typical Usage Pattern:</strong>
 * 
 * <pre>{@code
 * SessionDataExtractable session = registry.getSession(25544); // ISS
 * 
 * // Observe property changes
 * session.getTle().addListener((observable, oldTLE, newTLE) -> {
 *     System.out.println("TLE updated for " + session.getName());
 *     System.out.println("New orbital elements: " + newTLE);
 * });
 * 
 * session.getPriority().addListener((observable, oldPriority, newPriority) -> {
 *     System.out.println("Priority changed from " + oldPriority + " to " + newPriority);
 * });
 * 
 * // Access current values
 * float uplinkFreq = session.getCenterFreqUp().get();
 * TLE currentTLE = session.getTle().get();
 * int priority = session.getPriority().get();
 * 
 * // Extract immutable snapshot
 * SessionData snapshot = session.extractData();
 * 
 * // Compare sessions by priority
 * List<SessionDataExtractable> sorted = new ArrayList<>(sessions);
 * Collections.sort(sorted); // Uses compareTo() - higher priority first
 * }</pre>
 * <p>
 * <strong>Property Observability:</strong> All properties returned by this
 * interface are observable, meaning they can be bound to UI components or
 * monitored via listeners. Changes to the underlying session state
 * automatically propagate to all observers.
 * <p>
 * <strong>Natural Ordering:</strong> The
 * {@link #compareTo(SessionDataExtractable)} method defines a natural ordering
 * typically based on:
 * <ol>
 * <li>Session priority (higher priority sessions come first)</li>
 * <li>Announcer priority (if session priorities are equal)</li>
 * <li>Additional tie-breaking criteria as defined by the implementation</li>
 * </ol>
 * This ordering is commonly used for scheduling and display purposes.
 * <p>
 * <strong>Thread Safety:</strong> Implementations are not guaranteed to be
 * thread-safe. Observable properties should be accessed and observed only from
 * the JavaFX Application Thread unless the implementation explicitly documents
 * otherwise.
 * <p>
 * <strong>Relationship with Session and SessionData:</strong>
 * 
 * <pre>
 * SessionData (immutable snapshot)
 *     ↓ constructor
 * Session (mutable, implements SessionDataExtractable)
 *     ↓ this interface
 * SessionDataExtractable (read-only observable view)
 *     ↓ extractData()
 * SessionData (new immutable snapshot)
 * </pre>
 *
 * @see SessionData
 * @see Session
 * @see Extractable
 * @see AnnouncerDataExtractable
 * @see PacketDataExtractable
 * 
 * @version 1.1 19th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public interface SessionDataExtractable
    extends Extractable<SessionData>, Comparable<SessionDataExtractable> {

    // ========== Identification ==========

    /**
     * Returns the human-readable name of this session.
     * <p>
     * The session name typically identifies the satellite or mission (e.g., "ISS",
     * "NOAA-19", "STARLINK-1234") and serves as a user-facing identifier.
     *
     * @return the session name, never {@code null}
     */
    String getName();

    /**
     * Returns the unique identifier of this session within the system.
     * <p>
     * This ID uniquely identifies the session within the registry and is typically
     * used for database operations, logging, and internal references. The ID is
     * distinct from the NORAD satellite ID.
     *
     * @return the session identifier, unique within the system
     * @see #getNoradID()
     */
    int getId();

    /**
     * Returns the NORAD satellite catalog number (SATCAT) for this session.
     * <p>
     * This is the internationally recognized identifier for the satellite, derived
     * from the current TLE. The NORAD ID is used for satellite tracking, orbit
     * propagation, and cross-referencing with other satellite databases.
     * <p>
     * <strong>Note:</strong> This value is derived from the current TLE and will
     * change if the TLE is updated to reference a different satellite. For the
     * session's internal identifier, use {@link #getId()} instead.
     *
     * @return the NORAD satellite number from the current TLE
     * @see #getTle()
     * @see #getId()
     */
    int getNoradID();

    // ========== Radio Frequency Configuration ==========

    /**
     * Returns an observable view of the uplink center frequency in MHz.
     * <p>
     * The uplink frequency is the carrier frequency used for transmitting signals
     * to the satellite. This value can change if the session configuration is
     * updated, and observers will be notified of changes.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * ReadOnlyObservableValue<Float> uplinkFreq = session.getCenterFreqUp();
     * 
     * // Get current value
     * float currentFreq = uplinkFreq.get();
     * System.out.println("Uplink: " + currentFreq + " MHz");
     * 
     * // Observe changes
     * uplinkFreq.addListener((obs, oldFreq, newFreq) -> {
     *     System.out.println("Uplink changed from " + oldFreq + " to " + newFreq);
     * });
     * }</pre>
     *
     * @return read-only observable uplink center frequency in MHz, never
     *         {@code null}
     */
    ReadOnlyObservableValue<Float> getCenterFreqUp();

    /**
     * Returns an observable view of the downlink center frequency in MHz.
     * <p>
     * The downlink frequency is the carrier frequency used for receiving signals
     * from the satellite. This value can change if the session configuration is
     * updated, and observers will be notified of changes.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * ReadOnlyObservableValue<Float> downlinkFreq = session.getCenterFreqDown();
     * 
     * // Get current value
     * float currentFreq = downlinkFreq.get();
     * System.out.println("Downlink: " + currentFreq + " MHz");
     * 
     * // Observe changes
     * downlinkFreq.addListener((obs, oldFreq, newFreq) -> {
     *     System.out.println("Downlink changed from " + oldFreq + " to " + newFreq);
     * });
     * }</pre>
     *
     * @return read-only observable downlink center frequency in MHz, never
     *         {@code null}
     */
    ReadOnlyObservableValue<Float> getCenterFreqDown();

    /**
     * Returns an observable view of the modulation scheme used for this session.
     * <p>
     * The modulation scheme describes how data is encoded onto the radio carrier
     * (e.g., "QPSK", "BPSK", "GMSK", "OQPSK"). This information is essential for
     * configuring receivers and demodulators.
     *
     * @return read-only observable modulation scheme, never {@code null}
     */
    ReadOnlyObservableValue<String> getModulation();

    // ========== Transmission Configuration ==========

    /**
     * Returns an observable view of the maximum transmit power in watts or dBm.
     * <p>
     * This value represents the maximum power level that should be used when
     * transmitting to this satellite. The actual units and interpretation may
     * depend on the system configuration.
     *
     * @return read-only observable maximum transmit power, never {@code null}
     */
    ReadOnlyObservableValue<Float> getTxPowerMax();

    /**
     * Returns an observable view of the target endpoint or resource identifier.
     * <p>
     * The target typically represents a URL, address, or resource identifier that
     * specifies where data should be sent or received for this session. This could
     * be a network endpoint, file path, or other resource locator.
     *
     * @return read-only observable target endpoint or resource, never {@code null}
     */
    ReadOnlyObservableValue<String> getTarget();

    // ========== Orbital Data ==========

    /**
     * Returns an observable view of the Two-Line Element (TLE) set for this
     * satellite.
     * <p>
     * The TLE contains orbital elements that describe the satellite's current orbit
     * and are essential for predicting satellite position and pass times. TLEs are
     * periodically updated as they age and lose accuracy, and observers will be
     * notified when new orbital elements are available.
     * <p>
     * <strong>TLE Updates:</strong> TLEs should be updated regularly (typically
     * daily or weekly) to maintain tracking accuracy. Applications should monitor
     * this property to ensure they're using current orbital data.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * ReadOnlyObservableValue<TLE> tleProperty = session.getTle();
     * 
     * // Get current TLE
     * TLE currentTLE = tleProperty.get();
     * System.out.println("Satellite: " + currentTLE.getName());
     * System.out.println("Epoch: " + currentTLE.getDate());
     * 
     * // Observe TLE updates
     * tleProperty.addListener((obs, oldTLE, newTLE) -> {
     *     System.out.println("TLE updated!");
     *     System.out.println("Old epoch: " + oldTLE.getDate());
     *     System.out.println("New epoch: " + newTLE.getDate());
     *     // Recompute passes with new orbital elements
     *     recomputePasses(newTLE);
     * });
     * }</pre>
     *
     * @return read-only observable TLE, never {@code null}; the observable value
     *         itself is never null, though the TLE it contains may be null if not
     *         yet set
     * @see #getNoradID()
     */
    ReadOnlyObservableValue<TLE> getTle();

    // ========== Session Management ==========

    /**
     * Returns an observable view of the session expiration information.
     * <p>
     * This property indicates when the session expires or becomes invalid. The
     * format and interpretation of this value are implementation-specific and may
     * represent a timestamp, duration, or other expiration indicator.
     *
     * @return read-only observable expiration information, never {@code null}
     */
    ReadOnlyObservableValue<String> getExpires();

    /**
     * Returns an observable view of the session priority.
     * <p>
     * The priority value determines the importance or precedence of this session
     * relative to others. Higher priority sessions are typically scheduled first
     * and used in the {@link #compareTo(SessionDataExtractable)} natural ordering.
     * <p>
     * Priority values are implementation-specific, but higher numbers typically
     * indicate higher priority.
     *
     * @return read-only observable session priority, never {@code null}
     * @see #compareTo(SessionDataExtractable)
     */
    ReadOnlyObservableValue<Integer> getPriority();

    // ========== Data Ingest Configuration ==========

    /**
     * Returns an observable list of ingest endpoints or identifiers.
     * <p>
     * Ingest endpoints specify where received data should be forwarded or stored.
     * These could be URLs, file paths, queue identifiers, or other resource
     * locators. The list is observable and will notify listeners when endpoints are
     * added, removed, or modified.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * ReadOnlyObservableList<String> ingests = session.getIngest();
     * 
     * // Access current endpoints
     * for (String endpoint : ingests) {
     *     System.out.println("Ingest: " + endpoint);
     * }
     * 
     * // Observe changes
     * ingests.addListener((ListChangeListener<String>) change -> {
     *     while (change.next()) {
     *         if (change.wasAdded()) {
     *             System.out.println("New ingest endpoints: " + change.getAddedSubList());
     *         }
     *     }
     * });
     * }</pre>
     *
     * @return read-only observable list of ingest endpoints, never {@code null};
     *         may be empty if no ingest endpoints are configured
     */
    ReadOnlyObservableList<String> getIngest();

    // ========== Relationships ==========

    /**
     * Returns the announcer associated with this session.
     * <p>
     * An announcer represents the source or provider of this session configuration.
     * Multiple sessions may share the same announcer. The announcer contains
     * additional metadata about the configuration source, priority, and authority.
     *
     * @return the session's announcer, never {@code null}
     * @see AnnouncerDataExtractable
     */
    AnnouncerDataExtractable getAnnouncer();

    /**
     * Returns an observable list of data packets associated with this session.
     * <p>
     * Packets represent received or transmitted data units for this satellite
     * session. The list is observable and automatically updates as new packets
     * arrive or existing packets are modified or removed.
     * <p>
     * Packets are exposed through their {@link PacketDataExtractable} interface,
     * allowing observation without direct modification.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * ReadOnlyObservableList<PacketDataExtractable> packets = session.getPackets();
     * 
     * // Access current packets
     * System.out.println("Total packets: " + packets.size());
     * for (PacketDataExtractable packet : packets) {
     *     System.out.println("Packet: " + packet.getId());
     * }
     * 
     * // Observe new packets
     * packets.addListener((ListChangeListener<PacketDataExtractable>) change -> {
     *     while (change.next()) {
     *         if (change.wasAdded()) {
     *             for (PacketDataExtractable newPacket : change.getAddedSubList()) {
     *                 System.out.println("New packet received: " + newPacket.getId());
     *             }
     *         }
     *     }
     * });
     * }</pre>
     *
     * @return read-only observable list of packet data, never {@code null}; may be
     *         empty if no packets have been received or transmitted
     * @see PacketDataExtractable
     */
    ReadOnlyObservableList<PacketDataExtractable> getPackets();
}
