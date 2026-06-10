/*
 * @(#)SessionProvider.java 1.1 2026/01/19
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

/**
 * Provides lookup access to satellite communication sessions.
 * <p>
 * Implementations of this interface act as a registry or catalog for
 * {@link SessionDataExtractable} instances, enabling efficient retrieval of
 * sessions by satellite identifier and iteration over all known sessions.
 * <p>
 * <strong>Typical Usage Pattern:</strong>
 * 
 * <pre>{@code
 * SessionProvider provider = // ... obtain provider (e.g., registry or mission)
 * 
 * // Lookup by NORAD ID
 * SessionDataExtractable issSession = provider.getSession(25544);
 * if (issSession != null) {
 *     System.out.println("Found ISS session: " + issSession.getName());
 * }
 * 
 * // Lookup by TLE
 * TLE satelliteTLE = // ... obtain TLE
 * SessionDataExtractable session = provider.getSession(satelliteTLE);
 * 
 * // Iterate all sessions
 * for (SessionDataExtractable session : provider.getSessions()) {
 *     System.out.println(session.getName() + " - NORAD " + session.getNoradID());
 * }
 * }</pre>
 * <p>
 * <strong>Null Handling:</strong> The {@link #getSession(int)} and
 * {@link #getSession(TLE)} methods return {@code null} when no session exists
 * for the specified satellite. Callers should always check for null before
 * using the returned session.
 * <p>
 * <strong>Implementation Notes:</strong> Implementations may optimize lookups
 * using hash tables or other data structures for O(1) average-case retrieval.
 * The {@link #getSessions()} method should return a live view when possible,
 * though this is not strictly required.
 *
 * @see SessionDataExtractable
 * @see ReadOnlySessionList
 * 
 * @version 1.1 19th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public interface SessionProvider {
    
    /**
     * Returns the session associated with the given NORAD satellite ID.
     * <p>
     * This method performs a direct lookup by NORAD catalog number (SATCAT). The
     * NORAD ID is the internationally recognized identifier for satellites in orbit
     * and is derived from the session's TLE.
     * <p>
     * <strong>Null Result:</strong> If no session is configured for the specified
     * satellite, this method returns {@code null}. Callers must check for null
     * before using the result.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * // Lookup ISS (NORAD ID 25544)
     * SessionDataExtractable iss = provider.getSession(25544);
     * if (iss != null) {
     *     float downlink = iss.getCenterFreqDown().get();
     *     System.out.println("ISS downlink: " + downlink + " MHz");
     * } else {
     *     System.out.println("No session configured for ISS");
     * }
     * }</pre>
     *
     * @param noradId the NORAD satellite catalog number
     * @return the corresponding session, or {@code null} if no session exists for
     *         this satellite
     * @see SessionDataExtractable#getNoradID()
     */
    SessionDataExtractable getSession(int noradId);
    
    /**
     * Returns the session associated with the satellite described by the given TLE.
     * <p>
     * This is a convenience method that extracts the NORAD ID from the TLE and
     * delegates to {@link #getSession(int)}. It is functionally equivalent to:
     * 
     * <pre>{@code
     * getSession(tle.getSatelliteNumber())
     * }</pre>
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * TLE satelliteTLE = // ... obtained from tracking service
     * SessionDataExtractable session = provider.getSession(satelliteTLE);
     * if (session != null) {
     *     System.out.println("Found session for " + satelliteTLE.getName());
     * }
     * }</pre>
     *
     * @param tle the Two-Line Element set describing the satellite's orbit
     * @return the corresponding session, or {@code null} if no session exists for
     *         this satellite
     * @throws NullPointerException if {@code tle} is {@code null}
     * @see #getSession(int)
     */
    default SessionDataExtractable getSession(TLE tle) {
        return getSession(tle.getSatelliteNumber());
    }
    
    /**
     * Returns all sessions currently known to this provider.
     * <p>
     * This method provides access to the complete collection of sessions managed
     * by this provider. The returned iterable allows callers to enumerate all
     * sessions, which is useful for aggregation, reporting, and bulk operations.
     * <p>
     * <strong>Iteration Behavior:</strong> The iteration order is implementation-
     * specific. Some implementations may return sessions in insertion order, while
     * others may use a different ordering.
     * <p>
     * <strong>Live vs. Snapshot:</strong> Implementations may return either a live
     * view that reflects changes to the session collection, or a snapshot taken at
     * the time of the call. Callers should not assume either behavior unless
     * documented by the specific implementation.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * // Count sessions
     * int count = 0;
     * for (SessionDataExtractable session : provider.getSessions()) {
     *     count++;
     * }
     * System.out.println("Total sessions: " + count);
     * 
     * // Collect specific sessions
     * List<SessionDataExtractable> highPriority = new ArrayList<>();
     * for (SessionDataExtractable session : provider.getSessions()) {
     *     if (session.getPriority().get() > 100) {
     *         highPriority.add(session);
     *     }
     * }
     * }</pre>
     *
     * @return an iterable over all sessions managed by this provider, never
     *         {@code null}; may be empty if no sessions are available
     */
    Iterable<SessionDataExtractable> getSessions();
}
