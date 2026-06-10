/*
 * @(#)Mission.java 1.1 2026/01/19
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

import java.util.List;
import java.util.Objects;

import data.announcer.Announcer;
import data.announcer.AnnouncerData;
import data.announcer.AnnouncerDataExtractable;
import data.eventinterfaces.Overwritable;
import data.eventinterfaces.OverwritableList;
import data.eventinterfaces.ReadOnlyObservableList;
import data.session.ReadOnlySessionList;
import data.session.UnifiedSessionList;

/**
 * Represents a mission composed of one or more {@link Announcer} instances and
 * their associated sessions.
 * <p>
 * A {@code Mission} is a mutable, observable domain object that serves as a
 * logical grouping of announcers. Each mission maintains a collection of
 * announcers, and provides a unified view of all sessions across those
 * announcers. The mission can be synchronized with external data sources via
 * {@link #overwrite(MissionData)}, enabling efficient updates without
 * recreating the entire object graph.
 * <p>
 * <strong>Key Characteristics:</strong>
 * <ul>
 * <li><strong>Observable:</strong> Changes to the announcer list automatically
 * propagate to the unified session view</li>
 * <li><strong>Hierarchical:</strong> Mission → Announcers → Sessions forms a
 * three-level hierarchy</li>
 * <li><strong>Reactive:</strong> The unified session list automatically
 * reflects changes at the announcer level</li>
 * <li><strong>Synchronizable:</strong> Can be updated from {@link MissionData}
 * snapshots while preserving object identity</li>
 * </ul>
 * <p>
 * <strong>Object Graph Structure:</strong>
 * 
 * <pre>
 * Registry
 *    ↓ manages
 * Mission (this class)
 *    ↓ contains
 * Announcers (OverwritableList)
 *    ↓ each provides
 * Sessions (per announcer)
 *    ↓ unified into
 * All Sessions (UnifiedSessionList - read-only view)
 * </pre>
 * <p>
 * <strong>Typical Usage Pattern:</strong>
 * 
 * <pre>{@code
 * // Create mission from data
 * MissionData data = fetchMissionFromServer();
 * Mission mission = new Mission(registry, data);
 * 
 * // Access announcers
 * ReadOnlyObservableList<AnnouncerDataExtractable> announcers = mission.getAnnouncers();
 * 
 * // Access all sessions across all announcers
 * ReadOnlySessionList allSessions = mission.getAllSessions();
 * 
 * // Subscribe to changes in the unified session list
 * allSessions.subscribe(new ArrayEvent<SessionDataExtractable>() {
 *     @Override
 *     public void onElementAdded(SessionDataExtractable session) {
 *         System.out.println("Session added: " + session.getName());
 *     }
 * });
 * 
 * // Update from new data (preserves object identity)
 * MissionData updatedData = fetchUpdatedMissionFromServer();
 * boolean changed = mission.overwrite(updatedData);
 * // Unified session list automatically reflects changes
 * }</pre>
 * <p>
 * <strong>Automatic View Updates:</strong> The unified session list
 * ({@link #getAllSessions()}) is a live view that automatically reflects
 * changes at both the announcer level (announcers added/removed) and the
 * session level (sessions added/removed within announcers). This two-level
 * observation enables reactive UI patterns where changes anywhere in the
 * hierarchy trigger appropriate updates.
 * <p>
 * <strong>Identity and Equality:</strong> Equality is defined in terms of
 * {@link MissionData} equivalence rather than object identity. This allows
 * missions to be compared based on their logical content (name and announcers)
 * rather than their memory addresses. Two missions with the same data are
 * considered equal even if they are different object instances.
 * <p>
 * <strong>Synchronization Pattern:</strong> The {@link #overwrite(MissionData)}
 * method enables efficient synchronization with external data sources:
 * <ol>
 * <li>Fetch new {@link MissionData} from server/database</li>
 * <li>Call {@code overwrite()} on the existing mission instance</li>
 * <li>Only changed announcers are updated/added/removed</li>
 * <li>Object identity is preserved (same mission instance)</li>
 * <li>Listeners and references remain valid</li>
 * </ol>
 * <p>
 * <strong>Thread Safety:</strong> This class is <strong>not
 * thread-safe</strong>. It inherits thread safety characteristics from
 * {@link OverwritableList} and {@link UnifiedObservableList}, which are not
 * thread-safe. External synchronization is required for concurrent access from
 * multiple threads.
 * <p>
 * <strong>Relationship with Registry:</strong> Each mission maintains a
 * reference to its owning {@link Registry}. This bidirectional relationship
 * allows the mission to create new announcers with proper registry linkage
 * during updates.
 *
 * @see MissionData
 * @see MissionDataExtractable
 * @see Announcer
 * @see Registry
 * @see UnifiedObservableList
 * 
 * @version 1.1 19th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class Mission implements MissionDataExtractable, Overwritable<MissionData> {

    /**
     * Human-readable name of the mission.
     * <p>
     * This serves as the primary identifier for the mission in user interfaces and
     * is used for display purposes. It is also the sole field used in
     * {@link #hashCode()} computation.
     */
    private String name;

    /**
     * Editable list of announcers belonging to this mission.
     * <p>
     * This list supports overwrite semantics based on {@link AnnouncerData},
     * enabling efficient synchronization with external data sources. When updated
     * via {@link #overwrite(MissionData)}, the list intelligently adds, removes, or
     * updates announcers while preserving object identity for unchanged announcers.
     * <p>
     * The list is observable, allowing external components to subscribe to changes
     * in the announcer collection.
     */
    private OverwritableList<Announcer, AnnouncerData> announcers;

    /**
     * Unified, read-only view of all sessions from all announcers in this mission.
     * <p>
     * This list automatically reflects changes at two levels:
     * <ul>
     * <li><strong>Announcer level:</strong> When announcers are added, removed, or
     * reordered, the unified list updates to reflect the new set of sessions</li>
     * <li><strong>Session level:</strong> When sessions are added, removed, or
     * reordered within any announcer, those changes are immediately visible in the
     * unified list</li>
     * </ul>
     * <p>
     * This live aggregation view enables reactive programming patterns where UI
     * components can display all sessions from all announcers and automatically
     * update when changes occur anywhere in the hierarchy.
     */
    private UnifiedSessionList<Announcer> allSessions;

    /**
     * Registry responsible for creating and managing domain objects.
     * <p>
     * This back-reference allows the mission to create new announcers with proper
     * registry linkage during {@link #overwrite(MissionData)} operations. It also
     * enables navigation from mission to registry in the object graph.
     */
    private Registry registry;

    /**
     * Creates a mission from registry data by constructing its announcers and
     * building a unified view of all sessions from those announcers.
     * <p>
     * This constructor performs the following initialization:
     * <ol>
     * <li>Stores the registry reference for future announcer creation</li>
     * <li>Copies the mission name from the data</li>
     * <li>Creates an {@link OverwritableList} of announcers from the data,
     * instantiating each {@link Announcer} with registry linkage</li>
     * <li>Creates a {@link UnifiedObservableList} that aggregates all sessions from
     * all announcers into a single live view</li>
     * </ol>
     * <p>
     * <strong>Initial State Notifications:</strong> The unified session list will
     * fire add events for all existing sessions during construction. Listeners
     * subscribed immediately after construction will see the initial state.
     * <p>
     * <strong>Registry Linkage:</strong> Each created announcer receives the
     * registry reference, enabling proper object graph navigation and allowing
     * announcers to create sessions with registry context.
     *
     * @param registry owning registry instance (must not be {@code null})
     * @param data     mission data received from the registry (must not be
     *                 {@code null})
     * @throws NullPointerException if {@code registry} or {@code data} is
     *                              {@code null}
     */
    public Mission(Registry registry, MissionData data) {
        this.registry = registry;
        name = data.name;
        announcers = new OverwritableList<>(List.of(data.getAnnouncers()),
            announcerData -> new Announcer(registry, announcerData));
        allSessions = new UnifiedSessionList<>(announcers, announcer -> announcer.getSessions());
    }

    /**
     * Returns the name of this mission.
     * <p>
     * The mission name serves as the primary identifier in user interfaces and is
     * used for display purposes. It is also the sole field used in
     * {@link #hashCode()} computation.
     *
     * @return the mission name, never {@code null} (assuming proper initialization)
     */
    public String getName() { return name; }

    /**
     * Returns a unified, read-only view of all sessions across all announcers in
     * this mission.
     * <p>
     * This method provides access to a live, automatically-updating aggregation of
     * all sessions from all announcers. The returned list reflects changes at both
     * the announcer level (announcers added/removed) and the session level
     * (sessions added/removed within announcers).
     * <p>
     * <strong>Live View Characteristics:</strong>
     * <ul>
     * <li>Automatically includes sessions from newly added announcers</li>
     * <li>Automatically excludes sessions from removed announcers</li>
     * <li>Reflects session additions/removals within existing announcers</li>
     * <li>Observable - supports subscription to change events</li>
     * </ul>
     * <p>
     * <strong>Performance:</strong> The unified list uses lazy rebuilding, so the
     * first access after changes may trigger a rebuild operation. Subsequent
     * accesses use the cached result until the next change occurs.
     * <p>
     * <strong>Read-Only:</strong> The returned list is strictly read-only. Changes
     * can only be made through the underlying announcers or via
     * {@link #overwrite(MissionData)}.
     *
     * @return a read-only observable list of all sessions from all announcers,
     *         never {@code null}; may be empty if no announcers or no sessions
     *         exist
     * @see UnifiedObservableList
     */
    public ReadOnlySessionList getAllSessions() { return allSessions; }

    /**
     * Returns a read-only observable view of the announcers belonging to this
     * mission.
     * <p>
     * The returned list exposes announcers via their
     * {@link AnnouncerDataExtractable} interface, providing read-only access to
     * announcer data without allowing structural modification of the list. This
     * follows the principle of least privilege by restricting consumers to
     * observation only.
     * <p>
     * <strong>Observable Behavior:</strong> The returned list is observable and
     * will notify subscribers when announcers are added, removed, or reordered
     * (typically via {@link #overwrite(MissionData)}).
     * <p>
     * <strong>Type Safety Note:</strong> This method performs an unchecked cast to
     * expose the announcers through their extractable interface. This is safe
     * because {@link Announcer} implements {@link AnnouncerDataExtractable}, and
     * the cast only changes the compile-time type, not the runtime objects.
     * <p>
     * <strong>Read-Only Guarantee:</strong> While the returned list is technically
     * backed by the mutable {@link OverwritableList}, the type system prevents
     * consumers from modifying it through this reference. For internal or
     * privileged code that needs write access, use
     * {@link #getEditableAnnouncers()}.
     *
     * @return a read-only observable list of announcers exposed via their
     *         {@link AnnouncerDataExtractable} interface, never {@code null}; may
     *         be empty if this mission has no announcers
     */
    @SuppressWarnings("unchecked") // Unchecked cast to expose announcers via their extractable
                                   // interface
    public ReadOnlyObservableList<AnnouncerDataExtractable> getAnnouncers() {
        return (ReadOnlyObservableList<AnnouncerDataExtractable>) (ReadOnlyObservableList<?>) announcers;
    }

    /**
     * Returns the editable announcer list for this mission.
     * <p>
     * This method provides direct access to the mutable {@link OverwritableList} of
     * announcers, enabling structural modifications to the announcer collection.
     * This is intended for internal use within the registry system or privileged
     * code that needs write access to the announcer list.
     * <p>
     * <strong>Use With Caution:</strong> Unlike {@link #getAnnouncers()}, which
     * returns a read-only view, this method returns the actual mutable list.
     * Modifications made through this list will:
     * <ul>
     * <li>Trigger change notifications to all observers</li>
     * <li>Affect the unified session list returned by
     * {@link #getAllSessions()}</li>
     * <li>Potentially break invariants if not done carefully</li>
     * </ul>
     * <p>
     * <strong>Preferred Approach:</strong> For most use cases, modifications should
     * be performed via {@link #overwrite(MissionData)} rather than direct list
     * manipulation. This ensures proper synchronization and change detection.
     * <p>
     * <strong>When to Use:</strong>
     * <ul>
     * <li>Internal registry operations that need direct announcer access</li>
     * <li>Test code that needs to manipulate mission state</li>
     * <li>Advanced scenarios where {@code overwrite()} is insufficient</li>
     * </ul>
     *
     * @return the editable announcer list, never {@code null}
     */
    public OverwritableList<Announcer, AnnouncerData> getEditableAnnouncers() {
        return announcers;
    }

    /**
     * Updates this mission's announcers from the given mission data.
     * <p>
     * This method synchronizes the mission's state with the provided data by
     * intelligently updating the announcer list. The synchronization uses the
     * {@link OverwritableList#overrideFromData(List, InstanceCreator)} mechanism,
     * which:
     * <ol>
     * <li>Compares current announcers with the new data</li>
     * <li>Removes announcers no longer present in the data</li>
     * <li>Updates existing announcers that match entries in the data</li>
     * <li>Creates new announcers for data entries not matching existing
     * announcers</li>
     * <li>Reorders announcers to match the data order</li>
     * </ol>
     * <p>
     * <strong>Automatic Propagation:</strong> Changes to the announcer list
     * automatically propagate to dependent views:
     * <ul>
     * <li>The unified session list ({@link #getAllSessions()}) automatically
     * reflects the new set of announcers and their sessions</li>
     * <li>Subscribers to the announcer list receive appropriate add, remove, and
     * reorder notifications</li>
     * <li>Subscribers to the unified session list receive notifications for
     * affected sessions</li>
     * </ul>
     * <p>
     * <strong>Object Identity Preservation:</strong> Existing announcers that match
     * entries in the new data are updated in-place rather than replaced. This
     * preserves object identity, maintains listener connections, and avoids
     * unnecessary object churn.
     * <p>
     * <strong>Name Update:</strong> Currently, this implementation does NOT update
     * the mission name. The name is set during construction and remains constant.
     * If the mission name should be updateable, the implementation should be
     * modified to include:
     * 
     * <pre>{@code
     * boolean nameChanged = !Objects.equals(this.name, data.name);
     * this.name = data.name;
     * return announcers.overrideFromData(...) || nameChanged;
     * }</pre>
     *
     * @param data new mission data containing updated announcer information (must
     *             not be {@code null})
     * @return {@code true} if the announcer list structure changed (announcers
     *         added/removed/reordered) or if any announcer's state was modified;
     *         {@code false} if the announcers already matched the provided data
     * @throws NullPointerException if {@code data} is {@code null}
     * @see OverwritableList#overrideFromData(List, InstanceCreator)
     */
    @Override
    public boolean overwrite(MissionData data) {
        // Note: Mission name is not updated here.
        return announcers.overrideFromData(List.of(data.getAnnouncers()),
            announcerData -> new Announcer(registry, announcerData));
    }

    /**
     * Extracts an immutable {@link MissionData} snapshot representing the current
     * state of this mission.
     * <p>
     * This method creates a new {@link MissionData} object containing the mission
     * name and an array of {@link AnnouncerData} extracted from each announcer. The
     * returned snapshot is independent of this mission - subsequent changes to this
     * mission will not affect the extracted data.
     * <p>
     * <strong>Use Cases:</strong>
     * <ul>
     * <li>Serialization for network transmission or persistence</li>
     * <li>Creating immutable snapshots for comparison or history tracking</li>
     * <li>Preparing data for external APIs that expect {@link MissionData}</li>
     * <li>Comparing missions based on data equivalence</li>
     * </ul>
     * <p>
     * <strong>Extraction Process:</strong> The method uses
     * {@link OverwritableList#toExtractedArray(IntFunction)} to efficiently extract
     * data from all announcers. Each announcer's {@link Announcer#extractData()}
     * method is called to produce its {@link AnnouncerData} representation.
     * <p>
     * <strong>Thread Safety:</strong> This method is not thread-safe. If the
     * mission is modified concurrently while extracting data, the returned snapshot
     * may contain an inconsistent mix of old and new values.
     *
     * @return a new {@code MissionData} instance representing the current state,
     *         never {@code null}
     * @see Announcer#extractData()
     * @see OverwritableList#toExtractedArray(IntFunction)
     */
    @Override
    public MissionData extractData() {
        return new MissionData(name, announcers.toExtractedArray(AnnouncerData[]::new));
    }

    /**
     * Compares this mission with another object for equality.
     * <p>
     * Equality is defined by {@link MissionData} equivalence rather than object
     * identity. This method supports polymorphic comparison with both
     * {@link Mission} and {@link MissionData} instances, delegating to
     * {@link MissionData#equals} for the actual comparison logic.
     * <p>
     * <strong>Comparison Strategy:</strong>
     * <ul>
     * <li>Reference equality ({@code this == o}) returns {@code true}
     * immediately</li>
     * <li>If {@code o} is a {@code Mission}, delegates to
     * {@link MissionData#equals(MissionDataExtractable, Object)}</li>
     * <li>If {@code o} is a {@code MissionData}, delegates to the same method</li>
     * <li>Otherwise returns {@code false}</li>
     * </ul>
     * <p>
     * This design allows flexible comparison across different mission
     * representations while maintaining consistency with the {@link MissionData}
     * equality contract.
     * <p>
     * <strong>Variable Name Note:</strong> The instanceof check uses the variable
     * name {@code mission}, which appears to be a copy-paste error from a similar
     * class. While this works correctly, it would be clearer as {@code mission}.
     *
     * @param o the object to compare with; may be {@code null}
     * @return {@code true} if the objects represent the same mission data based on
     *         field values, {@code false} otherwise
     * @see MissionData#equals(MissionDataExtractable, Object)
     * @see #hashCode()
     */
    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (o instanceof Mission mission)
            return MissionData.equals(this, mission);
        if (o instanceof MissionData data)
            return MissionData.equals(this, data);
        return false;
    }

    /**
     * Computes a hash code consistent with {@link #equals(Object)}.
     * <p>
     * The hash code is computed from the mission name only. This is a simplified
     * implementation that provides reasonable distribution for most use cases where
     * mission names are unique.
     * <p>
     * <strong>Consistency Note:</strong> This implementation is consistent with
     * {@link #equals(Object)} as long as {@link MissionData#equals} also uses
     * name-based comparison. However, if {@code MissionData.equals} compares
     * additional fields (such as announcers), there could be a subtle inconsistency
     * where equal missions might have different hash codes if they have the same
     * name but different announcers.
     * <p>
     * <strong>Collection Behavior:</strong> Missions with the same name will hash
     * to the same bucket in hash-based collections, even if they have different
     * announcers. This is typically acceptable for mission objects where names are
     * expected to be unique identifiers.
     *
     * @return a hash code value based on the mission name
     * @see #equals(Object)
     */
    @Override
    public int hashCode() { return Objects.hash(name); }
}
