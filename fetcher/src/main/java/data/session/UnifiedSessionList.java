/*
 * @(#)UnifiedSessionList.java 1.1 2026/01/19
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

import data.eventinterfaces.ReadOnlyObservableList;
import data.eventinterfaces.UnifiedObservableList;

/**
 * Aggregated, read-only view combining sessions from multiple source objects
 * into a single unified observable list.
 * <p>
 * This class solves the common problem of needing to work with sessions
 * scattered across multiple containers (missions, announcers, registries) as if
 * they were in a single unified collection. It automatically aggregates
 * sessions from all source objects and keeps the unified view synchronized as
 * sources are added, removed, or modified.
 * <p>
 * <strong>Key Capabilities:</strong>
 * <ul>
 * <li><strong>Automatic aggregation:</strong> Combines session lists from
 * multiple sources into one observable list</li>
 * <li><strong>Live synchronization:</strong> Automatically updates when source
 * lists change or when sources are added/removed</li>
 * <li><strong>Dual access patterns:</strong> Supports both sequential iteration
 * (via {@link ReadOnlyObservableList}) and direct lookup (via
 * {@link SessionProvider})</li>
 * <li><strong>Observable changes:</strong> Fires change notifications when the
 * unified collection changes due to any source modification</li>
 * </ul>
 * <p>
 * <strong>Generic Type Parameter:</strong> The type parameter {@code <T>}
 * represents the type of source objects that contain session lists. Common
 * examples include:
 * <ul>
 * <li>{@code UnifiedSessionList<Mission>} - aggregates sessions from multiple
 * missions</li>
 * <li>{@code UnifiedSessionList<Announcer>} - aggregates sessions from multiple
 * announcers</li>
 * <li>{@code UnifiedSessionList<MissionDataExtractable>} - aggregates from
 * mission interfaces</li>
 * </ul>
 * <p>
 * <strong>How It Works:</strong> The unified list maintains references to:
 * <ol>
 * <li>A source list of {@code T} objects (e.g., list of missions)</li>
 * <li>A transformer function that extracts sessions from each {@code T}
 * object</li>
 * </ol>
 * When a source object is added to the source list, the transformer extracts
 * its sessions and adds them to the unified view. When a source object's
 * sessions change, those changes automatically propagate to the unified list.
 * <p>
 * <strong>Aggregation Pattern:</strong>
 * 
 * <pre>
 * Source List: [Mission1, Mission2, Mission3]
 *                  ↓         ↓         ↓
 * Transformer extracts sessions from each mission:
 *              [S1, S2]  [S3]    [S4, S5, S6]
 *                  ↓         ↓         ↓
 * Unified List: [S1, S2, S3, S4, S5, S6]
 * 
 * If Mission2 adds S7:
 * Source List: [Mission1, Mission2, Mission3]
 *                  ↓      [S3, S7]     ↓
 * Unified List: [S1, S2, S3, S7, S4, S5, S6]
 *               (automatically updated!)
 * </pre>
 * <p>
 * <strong>Typical Usage Pattern:</strong>
 * 
 * <pre>{@code
 * // Scenario: Registry contains multiple missions, each with sessions
 * ReadOnlyObservableList<MissionDataExtractable> missions = registry.getMissions();
 * 
 * // Create unified session list from all missions
 * UnifiedSessionList<MissionDataExtractable> allSessions = 
 *     new UnifiedSessionList<>(
 *         missions,
 *         mission -> mission.getMissions()  // Extract sessions from each mission
 *     );
 * 
 * // Use as observable list
 * System.out.println("Total sessions: " + allSessions.size());
 * for (SessionDataExtractable session : allSessions) {
 *     System.out.println(session.getName());
 * }
 * 
 * // Observe changes from any mission
 * allSessions.addListener((ListChangeListener<SessionDataExtractable>) change -> {
 *     System.out.println("Sessions changed across all missions!");
 * });
 * 
 * // Use direct lookup by NORAD ID
 * SessionDataExtractable issSession = allSessions.getSession(25544);
 * if (issSession != null) {
 *     System.out.println("Found ISS in missions");
 * }
 * 
 * // Changes in any mission automatically propagate
 * Mission newMission = new Mission(...);
 * missions.add(newMission);  // allSessions automatically includes new mission's sessions
 * }</pre>
 * <p>
 * <strong>Real-World Example - Multiple Announcers:</strong>
 * 
 * <pre>{@code
 * // Multiple announcers, each providing different sessions
 * ReadOnlyObservableList<Announcer> announcers = mission.getAnnouncers();
 * 
 * UnifiedSessionList<Announcer> allSessions = new UnifiedSessionList<>(
 *     announcers,
 *     announcer -> announcer.getSessions());
 * 
 * // Now can work with all sessions from all announcers as one list
 * // Updates automatically when any announcer adds/removes sessions
 * }</pre>
 * <p>
 * <strong>Observable Behavior:</strong> This list is fully observable and fires
 * change notifications in the following scenarios:
 * <ul>
 * <li>A source object is added to the source list (all its sessions appear in
 * unified list)</li>
 * <li>A source object is removed from the source list (all its sessions
 * disappear)</li>
 * <li>A session is added to any source object's session list</li>
 * <li>A session is removed from any source object's session list</li>
 * <li>Sessions are reordered within any source object</li>
 * </ul>
 * <p>
 * <strong>Iteration Order:</strong> The unified list's iteration order follows
 * the order of source objects in the source list, with each source's sessions
 * appearing in the order they appear in that source's session list:
 * 
 * <pre>
 * Source order: [Source1, Source2, Source3]
 * Source1 sessions: [S1, S2]
 * Source2 sessions: [S3]
 * Source3 sessions: [S4, S5]
 * 
 * Unified iteration order: [S1, S2, S3, S4, S5]
 * </pre>
 * <p>
 * <strong>Lookup Performance:</strong> The {@link #getSession(int)} method
 * performs a sequential search through the unified list in O(n) time, where n
 * is the total number of sessions across all sources. For large numbers of
 * sessions or frequent lookups, consider maintaining a separate index if
 * performance is critical.
 * <p>
 * <strong>Duplicate Handling:</strong> If the same session appears in multiple
 * source objects, it will appear multiple times in the unified list. The list
 * does not perform deduplication. Callers should ensure source objects don't
 * contain duplicate sessions if this is undesirable.
 * <p>
 * <strong>Thread Safety:</strong> This class inherits thread safety
 * characteristics from {@link UnifiedObservableList} and JavaFX observable
 * collections. All access and observation should occur on the JavaFX
 * Application Thread.
 * <p>
 * <strong>Relationship Diagram:</strong>
 * 
 * <pre>
 * ReadOnlyObservableList&lt;T&gt; (source objects)
 *     ↓
 * Transformer&lt;T, ReadOnlyObservableList&lt;SessionDataExtractable&gt;&gt;
 *     ↓
 * UnifiedObservableList (aggregation mechanism)
 *     ↓
 * UnifiedSessionList (adds SessionProvider lookup)
 *     ├─ ReadOnlyObservableList&lt;SessionDataExtractable&gt; (iteration)
 *     └─ SessionProvider (lookup by NORAD ID)
 * </pre>
 *
 * @param <T> the type of source objects that provide session lists; typically
 *            {@link Mission}, {@link Announcer},
 *            {@link MissionDataExtractable}, or similar container types
 * @see UnifiedObservableList
 * @see ReadOnlySessionList
 * @see SessionProvider
 * @see SessionDataExtractable
 * @see ReadOnlyObservableList
 * 
 * @version 1.1 19th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class UnifiedSessionList<T> extends UnifiedObservableList<T, SessionDataExtractable>
    implements ReadOnlySessionList {

    /**
     * Creates a unified, read-only session list by aggregating sessions from
     * multiple source objects.
     * <p>
     * This constructor sets up automatic aggregation and synchronization. Each
     * element in the {@code target} list is passed through the {@code transformer}
     * function to extract its session list. All extracted session lists are then
     * merged into a single unified observable list that automatically updates when:
     * <ul>
     * <li>Elements are added to or removed from the {@code target} list</li>
     * <li>Sessions are added to or removed from any source object's session
     * list</li>
     * <li>Sessions are reordered within any source object</li>
     * </ul>
     * <p>
     * <strong>Transformer Function:</strong> The transformer must extract a
     * {@link ReadOnlyObservableList} of sessions from each source object. The
     * extracted list should be observable so changes can be detected and
     * propagated.
     * <p>
     * <strong>Common Usage Patterns:</strong>
     * 
     * <pre>{@code
     * // Pattern 1: Aggregate sessions from missions
     * ReadOnlyObservableList<MissionDataExtractable> missions = registry.getMissions();
     * UnifiedSessionList<MissionDataExtractable> allSessions = new UnifiedSessionList<>(missions,
     *     m -> m.getMissions());
     * 
     * // Pattern 2: Aggregate sessions from announcers
     * ReadOnlyObservableList<Announcer> announcers = mission.getAnnouncers();
     * UnifiedSessionList<Announcer> allSessions = new UnifiedSessionList<>(announcers,
     *     a -> a.getSessions());
     * 
     * // Pattern 3: Custom transformation
     * UnifiedSessionList<Mission> highPrioritySessions = new UnifiedSessionList<>(missions,
     *     mission -> {
     *         // Could filter or transform sessions here
     *         return mission.getMissions();
     *     });
     * 
     * // Pattern 4: Using method references
     * UnifiedSessionList<MissionDataExtractable> sessions = new UnifiedSessionList<>(missions,
     *     MissionDataExtractable::getMissions);
     * }</pre>
     * <p>
     * <strong>Initial Population:</strong> Upon construction, the unified list is
     * immediately populated with all sessions from all current source objects. For
     * example:
     * 
     * <pre>{@code
     * // Assume missions already contains 3 missions with sessions
     * UnifiedSessionList<Mission> allSessions = new UnifiedSessionList<>(missions,
     *     Mission::getMissions);
     * 
     * // allSessions immediately contains all sessions from all 3 missions
     * System.out.println(allSessions.size()); // Total number of sessions
     * }</pre>
     * <p>
     * <strong>Live Updates Example:</strong>
     * 
     * <pre>{@code
     * ReadOnlyObservableList<Mission> missions = // ... some mission list
     * UnifiedSessionList<Mission> allSessions = 
     *     new UnifiedSessionList<>(missions, Mission::getMissions);
     * 
     * // Observe unified list changes
     * allSessions.addListener((ListChangeListener<SessionDataExtractable>) change -> {
     *     while (change.next()) {
     *         if (change.wasAdded()) {
     *             System.out.println("Sessions added: " + change.getAddedSubList());
     *         }
     *         if (change.wasRemoved()) {
     *             System.out.println("Sessions removed: " + change.getRemoved());
     *         }
     *     }
     * });
     * 
     * // Adding a mission automatically adds its sessions to unified list
     * Mission newMission = new Mission(...);
     * missions.add(newMission);  // Triggers change notification in allSessions
     * 
     * // Adding a session to any mission automatically updates unified list
     * newMission.addSession(someSession);  // Also triggers change notification
     * }</pre>
     * <p>
     * <strong>Memory Management:</strong> The unified list maintains references to
     * the source list and all session lists extracted from source objects. These
     * references are automatically managed as sources are added and removed. When a
     * source object is removed from the target list, its sessions are removed from
     * the unified list and the reference to its session list is released.
     *
     * @param target      the source list whose elements provide session lists; must
     *                    not be {@code null}. This list is observed for changes,
     *                    and each element is transformed to extract its sessions
     * @param transformer function that extracts a session list from each source
     *                    object; must not be {@code null}. This function is called
     *                    once for each element in the target list and should return
     *                    an observable list of sessions
     * @throws NullPointerException if {@code target} or {@code transformer} is
     *                              {@code null}
     */
    public UnifiedSessionList(ReadOnlyObservableList<T> target,
        Transformer<T, ReadOnlyObservableList<SessionDataExtractable>> transformer) {
        super(target, transformer);
    }

    /**
     * Returns the first session in this unified list whose NORAD satellite ID
     * matches the given value.
     * <p>
     * This method implements the {@link SessionProvider#getSession(int)} contract
     * by performing a sequential search through the aggregated sessions. The
     * unified list is searched in iteration order (which follows the order of
     * source objects and their sessions).
     * <p>
     * <strong>Search Behavior:</strong> The method iterates through the unified
     * list sequentially, comparing each session's NORAD ID with the requested
     * value. As soon as a match is found, that session is returned immediately
     * without searching further.
     * <p>
     * <strong>Performance Characteristics:</strong>
     * <ul>
     * <li><strong>Time complexity:</strong> O(n) where n is the total number of
     * sessions across all sources</li>
     * <li><strong>Best case:</strong> O(1) if the matching session is first in the
     * list</li>
     * <li><strong>Worst case:</strong> O(n) if the matching session is last or
     * absent</li>
     * <li><strong>Average case:</strong> O(n/2) for random distribution</li>
     * </ul>
     * <p>
     * <strong>First Match Behavior:</strong> If multiple source objects contain
     * sessions for the same satellite (same NORAD ID), this method returns the
     * first one encountered in iteration order. For example:
     * 
     * <pre>{@code
     * // Mission1 has session for NORAD 25544 with priority 100
     * // Mission2 has session for NORAD 25544 with priority 50
     * // Unified list order: [Mission1's sessions..., Mission2's sessions...]
     * 
     * SessionDataExtractable found = allSessions.getSession(25544);
     * // Returns Mission1's session (priority 100) - it appears first
     * }</pre>
     * <p>
     * <strong>Null Result:</strong> If no session in the unified list has the
     * specified NORAD ID, this method returns {@code null}. Callers should always
     * check for null:
     * 
     * <pre>{@code
     * SessionDataExtractable session = allSessions.getSession(25544);
     * if (session != null) {
     *     System.out.println("Found: " + session.getName());
     * }
     * else {
     *     System.out.println("No session found for NORAD 25544");
     * }
     * }</pre>
     * <p>
     * <strong>Usage Examples:</strong>
     * 
     * <pre>{@code
     * UnifiedSessionList<Mission> allSessions = 
     *     new UnifiedSessionList<>(missions, Mission::getMissions);
     * 
     * // Lookup ISS session (NORAD 25544)
     * SessionDataExtractable iss = allSessions.getSession(25544);
     * if (iss != null) {
     *     float downlink = iss.getCenterFreqDown().get();
     *     System.out.println("ISS downlink: " + downlink + " MHz");
     * }
     * 
     * // Lookup by TLE
     * TLE satelliteTLE = // ... obtained from tracking service
     * SessionDataExtractable session = allSessions.getSession(satelliteTLE);
     * 
     * // Check if any mission has a session for a satellite
     * if (allSessions.getSession(43013) != null) {
     *     System.out.println("At least one mission tracks this satellite");
     * }
     * }</pre>
     * <p>
     * <strong>Performance Note:</strong> For applications that perform frequent
     * lookups or work with large numbers of sessions, consider maintaining a
     * separate index (e.g., {@code Map<Integer, SessionDataExtractable>}) for O(1)
     * lookup performance.
     *
     * @param noradId the NORAD satellite catalog number to search for
     * @return the first matching session, or {@code null} if no session in the
     *         unified list has this NORAD ID
     * @see SessionProvider#getSession(int)
     * @see SessionDataExtractable#getNoradID()
     */
    @Override
    public SessionDataExtractable getSession(int noradId) {
        for (SessionDataExtractable element : this) {
            if (element.getNoradID() == noradId)
                return element;
        }
        return null;
    }

    /**
     * Returns an iterable over all sessions in this unified list.
     * <p>
     * This method implements the {@link SessionProvider#getSessions()} contract by
     * returning the unified list itself, which implements {@link Iterable}. This
     * provides a convenient way to enumerate all sessions from all source objects.
     * <p>
     * <strong>Iteration Behavior:</strong> The returned iterable produces sessions
     * in the same order as the unified list: following source object order, with
     * each source's sessions appearing in their original order.
     * <p>
     * <strong>Live View:</strong> The returned iterable is a live view of the
     * unified list. If the unified list changes during iteration (sessions
     * added/removed by another thread or event), the iteration may throw
     * {@link ConcurrentModificationException} or may reflect the changes, depending
     * on JavaFX implementation details.
     * <p>
     * <strong>Usage Examples:</strong>
     * 
     * <pre>{@code
     * UnifiedSessionList<Mission> allSessions = new UnifiedSessionList<>(missions,
     *     Mission::getMissions);
     * 
     * // Iterate all sessions
     * for (SessionDataExtractable session : allSessions.getSessions()) {
     *     System.out.println(session.getName() + " - NORAD " + session.getNoradID());
     * }
     * 
     * // Count sessions
     * int count = 0;
     * for (SessionDataExtractable session : allSessions.getSessions()) {
     *     count++;
     * }
     * System.out.println("Total sessions: " + count);
     * 
     * // Filter sessions
     * List<SessionDataExtractable> highPriority = new ArrayList<>();
     * for (SessionDataExtractable session : allSessions.getSessions()) {
     *     if (session.getPriority().get() > 100) {
     *         highPriority.add(session);
     *     }
     * }
     * 
     * // Can also use directly since UnifiedSessionList implements Iterable
     * for (SessionDataExtractable session : allSessions) {
     *     // Same as using getSessions()
     * }
     * }</pre>
     * <p>
     * <strong>Alternative Access:</strong> Since {@code UnifiedSessionList}
     * implements {@link ReadOnlyObservableList}, you can also use list methods like
     * {@code get(int)}, {@code size()}, {@code stream()}, etc. for more flexible
     * access patterns.
     *
     * @return an iterable view of all sessions in the unified list; never
     *         {@code null}
     * @see SessionProvider#getSessions()
     */
    @Override
    public Iterable<SessionDataExtractable> getSessions() { return this; }
}
