/*
 * @(#)RegistryDataExtractable.java 1.1 2026/01/19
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
package data.registry;

import org.orekit.propagation.analytical.tle.TLE;

import data.eventinterfaces.Extractable;
import data.eventinterfaces.ReadOnlyObservableList;
import data.session.ReadOnlySessionList;
import data.session.SessionProvider;

/**
 * Defines read-only access to registry data and provides unified session
 * lookup.
 * <p>
 * This interface represents the observable, read-only contract for registry
 * domain objects. It combines three key capabilities:
 * <ul>
 * <li><strong>Data extraction:</strong> Ability to create immutable
 * {@link RegistryData} snapshots via {@link Extractable}</li>
 * <li><strong>Session lookup:</strong> Satellite session retrieval via
 * {@link SessionProvider}</li>
 * <li><strong>Observable state:</strong> Real-time observation of registry
 * missions, sessions, and TLEs through JavaFX observable collections</li>
 * </ul>
 * <p>
 * <strong>Typical Usage Pattern:</strong>
 * 
 * <pre>{@code
 * RegistryDataExtractable registry = // ... obtain registry
 * 
 * // Observe missions
 * ReadOnlyObservableList<MissionDataExtractable> missions = registry.getMissions();
 * missions.addListener((ListChangeListener<MissionDataExtractable>) c -> {
 *     System.out.println("Missions changed!");
 * });
 * 
 * // Lookup session by satellite ID
 * SessionDataExtractable session = registry.getSession(25544); // ISS
 * 
 * // Get all sessions across all missions
 * ReadOnlySessionList allSessions = registry.getAllSessions();
 * 
 * // Extract immutable snapshot for serialization
 * RegistryData snapshot = registry.extractData();
 * }</pre>
 * <p>
 * <strong>Read-Only Contract:</strong> This interface intentionally provides no
 * mutation methods. While the underlying implementation (typically
 * {@link Registry}) may be mutable, this interface exposes only read and
 * observation capabilities, promoting safe sharing across components and
 * reducing coupling.
 * <p>
 * <strong>Thread Safety:</strong> Implementations are not guaranteed to be
 * thread-safe. Observable collections returned by this interface should be
 * accessed and observed only from the JavaFX Application Thread unless the
 * implementation explicitly documents otherwise.
 * <p>
 * <strong>Relationship with Registry and RegistryData:</strong>
 * 
 * <pre>
 * RegistryData (immutable snapshot)
 *     ↓ constructor or overwrite()
 * Registry (mutable, implements RegistryDataExtractable)
 *     ↓ this interface
 * RegistryDataExtractable (read-only observable view)
 *     ↓ extractData()
 * RegistryData (new immutable snapshot)
 * </pre>
 *
 * @see RegistryData
 * @see Registry
 * @see SessionProvider
 * @see Extractable
 * @see MissionDataExtractable
 * 
 * @version 1.1 19th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public interface RegistryDataExtractable extends Extractable<RegistryData>, SessionProvider {

    /**
     * Returns the name of this registry.
     * <p>
     * The registry name serves as the unique identifier within the system and is
     * used for equality comparisons in both {@link RegistryData} and
     * {@link Registry}. This name remains constant throughout the registry's
     * lifetime.
     *
     * @return the registry name, never {@code null}
     */
    String getName();

    /**
     * Returns a read-only observable list of missions in this registry.
     * <p>
     * Missions are exposed through their {@link MissionDataExtractable} interface,
     * providing read-only access while preserving the ability to observe changes.
     * The returned list automatically reflects structural changes such as mission
     * additions, removals, or reordering.
     * <p>
     * <strong>Observable Behavior:</strong> Callers can attach listeners to observe
     * changes to the mission list. Listeners will be notified when missions are
     * added, removed, or the list is modified in any way.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * ReadOnlyObservableList<MissionDataExtractable> missions = registry.getMissions();
     * 
     * // Add listener for changes
     * missions.addListener((ListChangeListener<MissionDataExtractable>) change -> {
     *     while (change.next()) {
     *         if (change.wasAdded()) {
     *             System.out.println("Missions added: " + change.getAddedSubList());
     *         }
     *     }
     * });
     * 
     * // Access current missions
     * for (MissionDataExtractable mission : missions) {
     *     System.out.println(mission.getName());
     * }
     * }</pre>
     *
     * @return a read-only observable list of missions, never {@code null}; may be
     *         empty if this registry contains no missions
     */
    ReadOnlyObservableList<MissionDataExtractable> getMissions();

    /**
     * Returns a unified, read-only view of all sessions across all missions in this
     * registry.
     * <p>
     * This method aggregates sessions from all missions and their announcers into a
     * single consolidated list. The returned list automatically updates when
     * sessions are added, removed, or modified in any mission.
     * <p>
     * <strong>Aggregation:</strong> The session list flattens the hierarchical
     * structure:
     * 
     * <pre>
     * Registry
     *   └─ Mission 1
     *       ├─ Announcer A → Sessions [S1, S2]
     *       └─ Announcer B → Sessions [S3]
     *   └─ Mission 2
     *       └─ Announcer C → Sessions [S4, S5]
     * 
     * getAllSessions() → [S1, S2, S3, S4, S5]
     * </pre>
     * <p>
     * <strong>Dynamic Updates:</strong> The returned list is live and reflects
     * changes as they occur. When a mission is added or removed, or when sessions
     * within a mission change, the aggregated list updates automatically.
     * <p>
     * This method provides the same functionality as the {@link #getSessions()}
     * method inherited from {@link SessionProvider}, but returns a more specific
     * {@link ReadOnlySessionList} type with additional capabilities.
     *
     * @return a read-only session list containing all sessions from all missions,
     *         never {@code null}; may be empty if no sessions exist
     * @see SessionProvider#getSessions()
     */
    ReadOnlySessionList getAllSessions();

    /**
     * Returns a read-only observable list of all TLEs associated with sessions in
     * this registry.
     * <p>
     * This method aggregates Two-Line Element sets from all sessions across all
     * missions, providing a unified view of satellite orbital data. The returned
     * list automatically updates when sessions are added, removed, or when TLEs
     * within sessions change.
     * <p>
     * <strong>TLE Aggregation:</strong> TLEs are collected from all sessions in the
     * registry:
     * 
     * <pre>
     * Registry
     *   └─ Mission 1 → Session(Sat 25544) → TLE_ISS
     *   └─ Mission 2 → Session(Sat 43013) → TLE_STARLINK
     * 
     * getAllTLEs() → [TLE_ISS, TLE_STARLINK]
     * </pre>
     * <p>
     * <strong>Observable Updates:</strong> The list is observable and will notify
     * listeners when:
     * <ul>
     * <li>Sessions are added or removed from any mission</li>
     * <li>TLEs are updated within existing sessions</li>
     * <li>The registry structure changes in ways that affect TLE availability</li>
     * </ul>
     * <p>
     * <strong>Use Cases:</strong> This is useful for applications that need to:
     * <ul>
     * <li>Monitor all tracked satellites across multiple missions</li>
     * <li>Propagate orbits for all satellites in the registry</li>
     * <li>Export or synchronize orbital data</li>
     * <li>Display comprehensive satellite tracking information</li>
     * </ul>
     *
     * @return a read-only observable list of TLEs, never {@code null}; may be empty
     *         if no sessions exist or no sessions have associated TLEs
     */
    ReadOnlyObservableList<TLE> getAllTLEs();
}
