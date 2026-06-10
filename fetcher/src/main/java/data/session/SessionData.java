/*
 * @(#)SessionData.java 1.1 2026/01/19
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

import java.util.Objects;

import org.orekit.propagation.analytical.tle.TLE;

/**
 * Immutable data transfer object representing a satellite communication
 * session.
 * <p>
 * {@code SessionData} contains the complete configuration and metadata required
 * to describe a communication session with a specific satellite at a particular
 * point in time. This class serves as a lightweight, serializable snapshot that
 * is suitable for network transmission, persistence, initialization of mutable
 * {@link Session} instances, and synchronization with remote session servers.
 * <p>
 * <strong>Immutability:</strong> This class is fully immutable. All fields are
 * declared {@code final}, ensuring thread-safety and allowing safe sharing of
 * instances across multiple threads without synchronization. The {@code ingest}
 * array is stored directly without defensive copying, so callers should not
 * modify arrays passed to the constructor.
 * <p>
 * <strong>Dual Frequency Modes:</strong> Sessions may operate in one of two
 * frequency configurations:
 * <ul>
 * <li><strong>Single frequency mode:</strong> One center frequency used for
 * both uplink and downlink (simplex or half-duplex communication)</li>
 * <li><strong>Dual frequency mode:</strong> Separate uplink and downlink center
 * frequencies (full-duplex communication)</li>
 * </ul>
 * <p>
 * The constructor used determines the mode:
 * 
 * <pre>{@code
 * // Single frequency mode (e.g., amateur radio beacon)
 * SessionData simplex = new SessionData(
 *     "NOAA-19", 33591, 100,
 *     137.1f, // Single frequency for both directions
 *     "tcp://localhost:5000", 5.0f, "APT", tle, "2026-12-31", ingests);
 * 
 * // Dual frequency mode (e.g., satellite transponder)
 * SessionData duplex = new SessionData(
 *     "ISS", 25544, 100,
 *     145.99f, // Uplink frequency
 *     437.8f, // Downlink frequency
 *     "tcp://localhost:5001", 25.0f, "FM", tle, "2026-12-31", ingests);
 * 
 * // Getters handle both modes transparently
 * simplex.getCenterFreqUp(); // Returns 137.1
 * simplex.getCenterFreqDown(); // Returns 137.1 (same)
 * duplex.getCenterFreqUp(); // Returns 145.99
 * duplex.getCenterFreqDown(); // Returns 437.8 (different)
 * }</pre>
 * <p>
 * <strong>Equality Semantics:</strong> Two {@code SessionData} instances are
 * considered equal if they have the same session name and ID, regardless of
 * their other properties. This design choice reflects the business logic where
 * name and ID serve as the unique composite identifier for a session.
 * <p>
 * <strong>Rationale for Name+ID-Based Equality:</strong>
 * <ul>
 * <li>Name and ID together uniquely identify a session within the system</li>
 * <li>Simplifies lookups and comparisons in session management scenarios</li>
 * <li>Enables efficient deduplication in collections (e.g.,
 * {@code Set<SessionData>})</li>
 * <li>Matches the equality semantics of {@link Session#equals(Object)}</li>
 * </ul>
 * <p>
 * <strong>Important Implications:</strong> Two {@code SessionData} instances
 * with the same name and ID but different frequencies, TLEs, or other
 * properties will be considered equal:
 * 
 * <pre>{@code
 * SessionData session1 = new SessionData("ISS", 25544, 100, 145.99f, ...);
 * SessionData session2 = new SessionData("ISS", 25544, 50, 145.80f, ...);
 * 
 * session1.equals(session2); // true - same name and ID
 * 
 * Set<SessionData> sessions = new HashSet<>();
 * sessions.add(session1);
 * sessions.add(session2);
 * sessions.size(); // 1 - treated as duplicate
 * }</pre>
 * <p>
 * <strong>Typical Usage Pattern:</strong>
 * 
 * <pre>{@code
 * // Create session data
 * TLE tle = new TLE(...);
 * String[] ingests = {"tcp://receiver1:5000", "tcp://receiver2:5001"};
 * 
 * SessionData data = new SessionData(
 *     "ISS",           // name
 *     25544,           // NORAD ID
 *     100,             // priority
 *     145.99f,         // uplink frequency (MHz)
 *     437.8f,          // downlink frequency (MHz)
 *     "tcp://iss.com", // target endpoint
 *     25.0f,           // max TX power
 *     "FM",            // modulation
 *     tle,             // orbital elements
 *     "2026-12-31",    // expiration
 *     ingests          // data destinations
 * );
 * 
 * // Create mutable session from data
 * Announcer announcer = new Announcer(...);
 * Session session = new Session(announcer, data);
 * 
 * // Update session with new data
 * SessionData updatedData = // ... fetch from server
 * session.overwrite(updatedData);
 * 
 * // Extract data snapshot
 * SessionData snapshot = session.extractData();
 * 
 * // Compare by name and ID
 * if (data.equals(snapshot)) {
 *     System.out.println("Same session!");
 * }
 * 
 * // Serialize for transmission
 * String json = gson.toJson(snapshot);
 * }</pre>
 * <p>
 * <strong>Thread Safety:</strong> This class is fully immutable and therefore
 * thread-safe. Multiple threads can safely read from the same
 * {@code SessionData} instance without synchronization.
 * <p>
 * <strong>Relationship with Session:</strong> This represents an immutable
 * snapshot of session data, while {@link Session} is a mutable, observable
 * runtime object:
 * 
 * <pre>
 * SessionData (immutable snapshot)
 *     ↓ new Session(announcer, data)
 * Session (mutable, implements SessionDataExtractable)
 *     ↓ overwrite(data)
 * Session (updated state)
 *     ↓ extractData()
 * SessionData (new immutable snapshot)
 * </pre>
 *
 * @see Session
 * @see SessionDataExtractable
 * @see Announcer
 * @see TLE
 * 
 * @version 1.1 19th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class SessionData {

    /**
     * Human-readable name of the session.
     * <p>
     * This typically identifies the satellite or mission (e.g., "ISS", "NOAA-19",
     * "STARLINK-1234"). Together with {@link #id}, this forms the unique composite
     * identifier used for equality comparison and hash code computation.
     */
    private final String name;

    /**
     * Unique identifier of the session within the system.
     * <p>
     * This ID uniquely identifies the session in the registry and is used for
     * database operations, packet endpoint URLs, and internal references. Together
     * with {@link #name}, this forms the unique composite identifier used for
     * equality comparison and hash code computation.
     */
    private final int id;

    /**
     * Priority of the session used for scheduling and ordering.
     * <p>
     * Higher priority values typically indicate more important sessions that should
     * be scheduled first. The priority is used in the
     * {@link Session#compareTo(SessionDataExtractable)} natural ordering.
     */
    private final int priority;

    /**
     * Single center frequency in MHz used when uplink and downlink are identical.
     * <p>
     * This field is non-null only when the session uses a single frequency for both
     * transmission and reception (simplex or half-duplex mode). When separate
     * frequencies are used, this field is {@code null} and {@link #centerFreqUp}
     * and {@link #centerFreqDown} contain the distinct values.
     * <p>
     * The getter methods {@link #getCenterFreqUp()} and
     * {@link #getCenterFreqDown()} automatically fall back to this value when
     * separate frequencies are not defined.
     */
    private final Float centerFreq;

    /**
     * Uplink center frequency in MHz.
     * <p>
     * This is the carrier frequency used for transmitting signals to the satellite.
     * When using single frequency mode, this field is set equal to
     * {@link #centerFreq}. In dual frequency mode, this contains the
     * uplink-specific frequency.
     */
    private final Float centerFreqUp;

    /**
     * Downlink center frequency in MHz.
     * <p>
     * This is the carrier frequency used for receiving signals from the satellite.
     * When using single frequency mode, this field is set equal to
     * {@link #centerFreq}. In dual frequency mode, this contains the
     * downlink-specific frequency.
     */
    private final Float centerFreqDown;

    /**
     * Target endpoint or resource identifier associated with the session.
     * <p>
     * This typically represents a URL, address, or resource locator specifying
     * where data should be sent or received (e.g., "tcp://localhost:5000",
     * "udp://receiver:8000").
     */
    private final String target;

    /**
     * Maximum transmit power for the session.
     * <p>
     * This represents the maximum power level that should be used when transmitting
     * to this satellite. The units and interpretation may depend on the system
     * configuration.
     */
    private final float txPowerMax;

    /**
     * Modulation scheme used by the session.
     * <p>
     * This describes how data is encoded onto the radio carrier (e.g., "QPSK",
     * "BPSK", "FM", "APT", "LRPT").
     */
    private final String modulation;

    /**
     * Two-Line Element (TLE) set describing the satellite orbit.
     * <p>
     * The TLE contains orbital elements essential for predicting satellite position
     * and calculating pass times. TLEs should be updated regularly to maintain
     * tracking accuracy.
     */
    private final TLE tle;

    /**
     * Expiration timestamp or description of session validity.
     * <p>
     * This indicates when the session expires or becomes invalid. The format is
     * implementation-specific and may represent a timestamp, duration, or other
     * expiration indicator.
     */
    private final String expires;

    /**
     * List of ingest endpoints or identifiers.
     * <p>
     * Ingest endpoints specify where received data should be forwarded or stored
     * (e.g., URLs, file paths, queue identifiers).
     * <p>
     * <strong>Note:</strong> This array is stored directly without defensive
     * copying. Callers should not modify the array after passing it to the
     * constructor.
     */
    private final String[] ingest;

    /**
     * Creates a {@code SessionData} instance using a single center frequency for
     * both uplink and downlink.
     * <p>
     * This constructor is used for simplex or half-duplex communication where the
     * same frequency is used in both directions. Common use cases include:
     * <ul>
     * <li>Weather satellite APT transmissions (receive-only)</li>
     * <li>Amateur radio beacons (transmit-only)</li>
     * <li>Half-duplex communication systems</li>
     * </ul>
     * <p>
     * <strong>Frequency Mode:</strong> This constructor sets:
     * <ul>
     * <li>{@code centerFreq} = {@code centerFreq} parameter</li>
     * <li>{@code centerFreqUp} = {@code centerFreq} parameter</li>
     * <li>{@code centerFreqDown} = {@code centerFreq} parameter</li>
     * </ul>
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * // Weather satellite with APT downlink
     * TLE noaa19TLE = new TLE(...);
     * String[] ingests = {"tcp://demod:5000"};
     * 
     * SessionData noaa19 = new SessionData(
     *     "NOAA-19",          // name
     *     33591,              // NORAD ID
     *     100,                // priority
     *     137.1f,             // frequency (same for up/down)
     *     "tcp://rx:5000",    // target
     *     0.0f,               // no transmission
     *     "APT",              // modulation
     *     noaa19TLE,          // orbital elements
     *     "2026-12-31",       // expiration
     *     ingests             // data destinations
     * );
     * 
     * // Both getters return the same value
     * noaa19.getCenterFreqUp();   // 137.1
     * noaa19.getCenterFreqDown(); // 137.1
     * }</pre>
     *
     * @param name       the session name; must not be {@code null}
     * @param id         the unique session identifier
     * @param priority   the session priority (higher values = higher priority)
     * @param centerFreq the shared uplink/downlink center frequency in MHz
     * @param target     the target endpoint or resource; must not be {@code null}
     * @param txPowerMax the maximum transmit power
     * @param modulation the modulation scheme; must not be {@code null}
     * @param tle        the satellite TLE; must not be {@code null}
     * @param expires    expiration information; must not be {@code null}
     * @param ingest     ingest endpoints or identifiers; must not be {@code null}
     */
    public SessionData(String name, int id, int priority, float centerFreq, String target,
        float txPowerMax, String modulation, TLE tle, String expires, String[] ingest) {
        this.name = name;
        this.id = id;
        this.priority = priority;
        this.centerFreq = centerFreq;
        centerFreqUp = centerFreq;
        centerFreqDown = centerFreq;
        this.target = target;
        this.txPowerMax = txPowerMax;
        this.modulation = modulation;
        this.tle = tle;
        this.expires = expires;
        this.ingest = ingest;
    }

    /**
     * Creates a {@code SessionData} instance using separate uplink and downlink
     * center frequencies.
     * <p>
     * This constructor is used for full-duplex communication where different
     * frequencies are used for transmission and reception. Common use cases
     * include:
     * <ul>
     * <li>Satellite transponders (e.g., ISS voice repeater)</li>
     * <li>Amateur radio satellites with separate up/down links</li>
     * <li>Commercial communication satellites</li>
     * </ul>
     * <p>
     * <strong>Frequency Mode:</strong> This constructor sets:
     * <ul>
     * <li>{@code centerFreq} = {@code null}</li>
     * <li>{@code centerFreqUp} = {@code centerFreqUp} parameter</li>
     * <li>{@code centerFreqDown} = {@code centerFreqDown} parameter</li>
     * </ul>
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * // ISS voice repeater with separate frequencies
     * TLE issTLE = new TLE(...);
     * String[] ingests = {"tcp://receiver1:5000", "tcp://receiver2:5001"};
     * 
     * SessionData iss = new SessionData(
     *     "ISS",              // name
     *     25544,              // NORAD ID
     *     100,                // priority
     *     145.99f,            // uplink frequency (2m band)
     *     437.8f,             // downlink frequency (70cm band)
     *     "tcp://iss:5000",   // target
     *     25.0f,              // max TX power
     *     "FM",               // modulation
     *     issTLE,             // orbital elements
     *     "2026-12-31",       // expiration
     *     ingests             // data destinations
     * );
     * 
     * // Getters return different values
     * iss.getCenterFreqUp();   // 145.99
     * iss.getCenterFreqDown(); // 437.8
     * }</pre>
     *
     * @param name           the session name; must not be {@code null}
     * @param id             the unique session identifier
     * @param priority       the session priority (higher values = higher priority)
     * @param centerFreqUp   the uplink center frequency in MHz
     * @param centerFreqDown the downlink center frequency in MHz
     * @param target         the target endpoint or resource; must not be
     *                       {@code null}
     * @param txPowerMax     the maximum transmit power
     * @param modulation     the modulation scheme; must not be {@code null}
     * @param tle            the satellite TLE; must not be {@code null}
     * @param expires        expiration information; must not be {@code null}
     * @param ingest         ingest endpoints or identifiers; must not be
     *                       {@code null}
     */
    public SessionData(String name, int id, int priority, float centerFreqUp, float centerFreqDown,
        String target, float txPowerMax, String modulation, TLE tle, String expires,
        String[] ingest) {
        this.name = name;
        this.id = id;
        this.priority = priority;
        centerFreq = null;
        this.centerFreqUp = centerFreqUp;
        this.centerFreqDown = centerFreqDown;
        this.target = target;
        this.txPowerMax = txPowerMax;
        this.modulation = modulation;
        this.tle = tle;
        this.expires = expires;
        this.ingest = ingest;
    }

    // ========== Static Equality Methods ==========

    /**
     * Compares two {@code SessionData} instances for equality by name and ID.
     * <p>
     * This static utility method provides polymorphic equality checking. Only the
     * session name and ID are compared; all other fields are ignored.
     * <p>
     * <strong>Null Handling:</strong> Two sessions with {@code null} names are
     * considered equal if their IDs match. A session with a {@code null} name is
     * not equal to one with a non-null name.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * SessionData session1 = new SessionData("ISS", 25544, 100, ...);
     * SessionData session2 = new SessionData("ISS", 25544, 50, ...);
     * SessionData session3 = new SessionData("NOAA", 25544, 100, ...);
     * 
     * SessionData.equals(session1, session2); // true - same name and ID
     * SessionData.equals(session1, session3); // false - different name
     * SessionData.equals(null, null);         // true
     * SessionData.equals(session1, null);     // false
     * }</pre>
     *
     * @param data1 the first session data; may be {@code null}
     * @param data2 the second session data; may be {@code null}
     * @return {@code true} if both have the same name and ID (or both are
     *         {@code null}); {@code false} otherwise
     */
    public static boolean equals(SessionData data1, SessionData data2) {
        return Objects.equals(data1.name, data2.name) && Objects.equals(data1.id, data2.id);
    }

    /**
     * Compares two {@link SessionDataExtractable} instances for equality by name
     * and ID.
     * <p>
     * This static utility method extracts names and IDs from both sessions and
     * compares them. Only the session name and ID are compared; missions,
     * priorities, and other state are ignored.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * Session session1 = new Session(announcer1, data1);
     * Session session2 = new Session(announcer2, data2);
     * 
     * SessionData.equals(session1, session2); // true if same name and ID
     * }</pre>
     *
     * @param session1 the first session; may be {@code null}
     * @param session2 the second session; may be {@code null}
     * @return {@code true} if both sessions have the same name and ID;
     *         {@code false} otherwise
     * @throws NullPointerException if either session is {@code null} (when
     *                              accessing {@code getName()} or {@code getId()})
     */
    public static boolean equals(SessionDataExtractable session1, SessionDataExtractable session2) {
        return Objects.equals(session1.getName(), session2.getName())
            && Objects.equals(session1.getId(), session2.getId());
    }

    /**
     * Compares a {@link SessionDataExtractable} and a {@code SessionData} instance
     * for equality by name and ID.
     * <p>
     * This static utility method enables polymorphic equality checking between the
     * runtime {@link Session} representation and the data transfer object
     * representation. Only the session name and ID are compared.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * Session session = new Session(announcer, data);
     * SessionData snapshot = session.extractData();
     * 
     * SessionData.equals(session, snapshot); // true - same name and ID
     * 
     * // Useful for checking if data matches current session
     * SessionData newData = // ... fetch from server
     * if (SessionData.equals(session, newData)) {
     *     System.out.println("Data is for the same session");
     * }
     * }</pre>
     *
     * @param session the session; may be {@code null}
     * @param data    the session data; may be {@code null}
     * @return {@code true} if both represent the same session (same name and ID);
     *         {@code false} otherwise
     * @throws NullPointerException if {@code session} is {@code null} (when
     *                              accessing {@code getName()} or {@code getId()})
     */
    public static boolean equals(SessionDataExtractable session, SessionData data) {
        return Objects.equals(session.getName(), data.name)
            && Objects.equals(session.getId(), data.id);
    }

    // ========== Object Methods ==========

    /**
     * Indicates whether some other object is equal to this one.
     * <p>
     * Two {@code SessionData} instances are considered equal if and only if they
     * have the same session name and ID. All other fields (priority, frequencies,
     * TLE, etc.) are not considered in the equality comparison.
     * <p>
     * This method supports polymorphic comparison with both {@link Session} and
     * {@code SessionData} instances, delegating to the appropriate static equality
     * method.
     * <p>
     * <strong>Name+ID-Based Equality:</strong> Because equality is based solely on
     * name and ID, two session data instances with different frequencies, TLEs, or
     * other properties will be considered equal if they have the same name and ID.
     * This affects behavior in collections:
     * 
     * <pre>{@code
     * SessionData session1 = new SessionData("ISS", 25544, 100, 145.99f, ...);
     * SessionData session2 = new SessionData("ISS", 25544, 50, 145.80f, ...);
     * 
     * session1.equals(session2); // true - same name and ID
     * 
     * Set<SessionData> sessions = new HashSet<>();
     * sessions.add(session1);
     * sessions.add(session2);
     * sessions.size(); // 1 - session2 replaces session1 due to equal name/ID
     * }</pre>
     * <p>
     * <strong>Consistency with hashCode:</strong> This implementation is consistent
     * with {@link #hashCode()}, which also uses only the name and ID.
     *
     * @param o the object to compare with; may be {@code null}
     * @return {@code true} if the objects represent the same session (same name and
     *         ID); {@code false} otherwise
     * @see #hashCode()
     * @see #equals(SessionData, SessionData)
     */
    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (o instanceof SessionDataExtractable session)
            return equals(session, this);
        if (o instanceof SessionData data)
            return equals(data, this);
        return false;
    }

    /**
     * Computes a hash code consistent with {@link #equals(Object)}.
     * <p>
     * The hash code is computed from the session name and ID only, ensuring
     * consistency with the name+ID-based equality semantics. Sessions with the same
     * name and ID will have the same hash code, regardless of their other
     * properties.
     * <p>
     * <strong>Collection Behavior:</strong> Sessions with the same name and ID will
     * hash to the same bucket in hash-based collections like
     * {@link java.util.HashSet} or {@link java.util.HashMap}, and will be treated
     * as duplicates based on the equality check.
     * <p>
     * <strong>Consistency:</strong> This implementation satisfies the general
     * contract of {@link Object#hashCode()}: equal objects (same name and ID) will
     * always have equal hash codes.
     *
     * @return a hash code value based on the session name and ID
     * @see #equals(Object)
     */
    @Override
    public int hashCode() { return Objects.hash(name, id); }

    /**
     * Returns a human-readable string representation of this session data.
     * <p>
     * The string includes all session properties for debugging and logging
     * purposes. Properties that may be {@code null} display "N/A" when not set.
     * <p>
     * <strong>Example Output:</strong>
     * 
     * <pre>
     * SessionData {name='ISS', id=25544, priority=100, centerFreq=N/A,
     *   centerFreqUp=145.99, centerFreqDown=437.8, target='tcp://iss:5000',
     *   txPowerMax=25.0, modulation='FM', tle=ISS (ZARYA) ...,
     *   expires='2026-12-31', ingest=tcp://rx1:5000, tcp://rx2:5001}
     * </pre>
     *
     * @return a string describing this {@code SessionData}, never {@code null}
     */
    @Override
    public String toString() {
        return "SessionData {" +
            "name='" + name + '\'' +
            ", id=" + id +
            ", priority=" + priority +
            ", centerFreq=" + (centerFreq != null ? centerFreq : "N/A") +
            ", centerFreqUp=" + (centerFreqUp != null ? centerFreqUp : "N/A") +
            ", centerFreqDown=" + (centerFreqDown != null ? centerFreqDown : "N/A") +
            ", target='" + target + '\'' +
            ", txPowerMax=" + txPowerMax +
            ", modulation='" + modulation + '\'' +
            ", tle=" + (tle != null ? tle.toString() : "N/A") +
            ", expires='" + expires + '\'' +
            ", ingest=" + (ingest != null ? String.join(", ", ingest) : "N/A") +
            '}';
    }

    // ========== Getters ==========

    /**
     * Returns the human-readable name of this session.
     * <p>
     * The session name typically identifies the satellite or mission and serves as
     * part of the session's composite identifier for equality comparisons.
     *
     * @return the session name, never {@code null}
     */
    public String getName() { return name; }

    /**
     * Returns the unique identifier of this session within the system.
     * <p>
     * Together with the name, this forms the session's composite identifier for
     * equality comparisons.
     *
     * @return the session identifier
     */
    public int getId() { return id; }

    /**
     * Returns the session priority used for scheduling and ordering.
     * <p>
     * Higher priority values typically indicate more important sessions that should
     * be scheduled first.
     *
     * @return the session priority
     */
    public int getPriority() { return priority; }

    /**
     * Returns the single center frequency, if this session uses single-frequency
     * mode.
     * <p>
     * This method returns non-null only when the session was created using the
     * single-frequency constructor. For sessions using separate uplink/downlink
     * frequencies, this returns {@code null}.
     * <p>
     * <strong>Frequency Mode Detection:</strong> You can use this method to
     * determine which frequency mode is in use:
     * 
     * <pre>{@code
     * SessionData session = // ... obtained from somewhere
     * 
     * if (session.getCenterFreq() != null) {
     *     System.out.println("Single frequency mode: " + session.getCenterFreq());
     * } else {
     *     System.out.println("Dual frequency mode:");
     *     System.out.println("  Uplink: " + session.getCenterFreqUp());
     *     System.out.println("  Downlink: " + session.getCenterFreqDown());
     * }
     * }</pre>
     *
     * @return the shared center frequency in MHz if using single-frequency mode, or
     *         {@code null} if using separate uplink/downlink frequencies
     * @see #getCenterFreqUp()
     * @see #getCenterFreqDown()
     */
    public Float getCenterFreq() { return centerFreq; }

    /**
     * Returns the uplink center frequency in MHz.
     * <p>
     * This method handles both frequency modes transparently:
     * <ul>
     * <li><strong>Dual frequency mode:</strong> Returns the uplink-specific
     * frequency</li>
     * <li><strong>Single frequency mode:</strong> Falls back to
     * {@link #centerFreq}</li>
     * </ul>
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * // Single frequency mode
     * SessionData simplex = new SessionData("NOAA-19", 33591, 100, 137.1f, ...);
     * simplex.getCenterFreqUp(); // 137.1 (from centerFreq)
     * 
     * // Dual frequency mode
     * SessionData duplex = new SessionData("ISS", 25544, 100, 145.99f, 437.8f, ...);
     * duplex.getCenterFreqUp(); // 145.99 (uplink-specific)
     * }</pre>
     *
     * @return the uplink center frequency in MHz, never {@code null}
     */
    public Float getCenterFreqUp() { return centerFreqUp != null ? centerFreqUp : centerFreq; }

    /**
     * Returns the downlink center frequency in MHz.
     * <p>
     * This method handles both frequency modes transparently:
     * <ul>
     * <li><strong>Dual frequency mode:</strong> Returns the downlink-specific
     * frequency</li>
     * <li><strong>Single frequency mode:</strong> Falls back to
     * {@link #centerFreq}</li>
     * </ul>
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * // Single frequency mode
     * SessionData simplex = new SessionData("NOAA-19", 33591, 100, 137.1f, ...);
     * simplex.getCenterFreqDown(); // 137.1 (from centerFreq)
     * 
     * // Dual frequency mode
     * SessionData duplex = new SessionData("ISS", 25544, 100, 145.99f, 437.8f, ...);
     * duplex.getCenterFreqDown(); // 437.8 (downlink-specific)
     * }</pre>
     *
     * @return the downlink center frequency in MHz, never {@code null}
     */
    public Float getCenterFreqDown() {
        return centerFreqDown != null ? centerFreqDown : centerFreq;
    }

    /**
     * Returns the target endpoint or resource identifier.
     * <p>
     * This typically represents a URL, address, or resource locator specifying
     * where data should be sent or received.
     *
     * @return the target endpoint or resource, never {@code null}
     */
    public String getTarget() { return target; }

    /**
     * Returns the maximum transmit power.
     * <p>
     * This represents the maximum power level that should be used when transmitting
     * to this satellite.
     *
     * @return the maximum transmit power
     */
    public float getTxPowerMax() { return txPowerMax; }

    /**
     * Returns the modulation scheme.
     * <p>
     * This describes how data is encoded onto the radio carrier.
     *
     * @return the modulation scheme, never {@code null}
     */
    public String getModulation() { return modulation; }

    /**
     * Returns the Two-Line Element (TLE) set describing the satellite orbit.
     * <p>
     * The TLE contains orbital elements essential for predicting satellite position
     * and calculating pass times.
     *
     * @return the satellite TLE, never {@code null}
     */
    public TLE getTle() { return tle; }

    /**
     * Returns the session expiration information.
     * <p>
     * This indicates when the session expires or becomes invalid.
     *
     * @return expiration information, never {@code null}
     */
    public String getExpires() { return expires; }

    /**
     * Returns the array of ingest endpoints or identifiers.
     * <p>
     * Ingest endpoints specify where received data should be forwarded or stored.
     * <p>
     * <strong>Note:</strong> This method returns the internal array directly
     * without defensive copying. Callers should not modify the returned array.
     *
     * @return ingest endpoints or identifiers, never {@code null}; may be empty
     */
    public String[] getIngest() { return ingest; }
}
