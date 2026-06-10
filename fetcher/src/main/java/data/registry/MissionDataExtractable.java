/*
 * @(#)MissionDataExtractable.java 1.1 2026/01/19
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

import data.announcer.AnnouncerDataExtractable;
import data.eventinterfaces.Extractable;
import data.eventinterfaces.ReadOnlyObservableList;
import data.session.ReadOnlySessionList;

/**
 * Defines read-only access to mission-related data and derived views.
 * <p>
 * This interface provides a contract for accessing mission information in a
 * read-only, observable manner. It enables clients to query mission state,
 * access aggregated session data, and observe changes to announcers without
 * being able to modify the mission directly. This follows the observer pattern
 * and supports reactive programming paradigms where UI components or other
 * subsystems automatically respond to mission state changes.
 * <p>
 * <strong>Design Pattern:</strong> This interface serves as a read-only facade
 * for mission data, exposing the mission's hierarchical structure (Mission →
 * Announcers → Sessions) through observable collections. This design enables:
 * <ul>
 * <li><strong>Hierarchical Observation:</strong> Clients can observe changes at
 * multiple levels - the announcer list and the unified session list</li>
 * <li><strong>Encapsulation:</strong> Modification is prevented through the
 * read-only observable types and the extractable interface</li>
 * <li><strong>Reactivity:</strong> UI and business logic can automatically
 * update when mission state changes at any level of the hierarchy</li>
 * <li><strong>Abstraction:</strong> Clients work with the interface, not
 * concrete mission implementations</li>
 * </ul>
 * <p>
 * <strong>Implementation Classes:</strong> The primary implementation is
 * {@link Mission}, which maintains a mutable, observable collection of
 * {@link Announcer} instances and provides a unified view of all sessions
 * across those announcers. While {@link MissionData} is an immutable snapshot,
 * {@code Mission} is a mutable, observable wrapper that can be updated via
 * {@link Overwritable#overwrite(Object)}.
 * <p>
 * <strong>Hierarchical Structure:</strong> This interface exposes a three-level
 * hierarchy:
 * 
 * <pre>
 * Mission (this interface)
 *    ↓ contains
 * Announcers (observable list)
 *    ↓ each provides
 * Sessions (per announcer)
 *    ↓ aggregated into
 * All Sessions (unified observable list - automatic aggregation)
 * </pre>
 * <p>
 * <strong>Typical Usage Pattern:</strong>
 * 
 * <pre>
 * {
 *     &#64;code
 *     public class MissionViewController {
 *         private Label missionNameLabel;
 *         private ListView<SessionDataExtractable> sessionListView;
 *         private ListView<AnnouncerDataExtractable> announcerListView;
 * 
 *         public void bindToMission(MissionDataExtractable mission) {
 *             // Display mission name
 *             missionNameLabel.setText(mission.getName());
 * 
 *             // Subscribe to changes in the unified session list
 *             mission.getAllSessions().subscribe(new ArrayEvent<SessionDataExtractable>() {
 *                 &#64;Override
 *                 public void onElementAdded(SessionDataExtractable session) {
 *                     sessionListView.addItem(session);
 *                 }
 * 
 *                 &#64;Override
 *                 public void onElementRemoved(SessionDataExtractable session) {
 *                     sessionListView.removeItem(session);
 *                 }
 *             });
 * 
 *             // Subscribe to changes in announcers
 *             mission.getAnnouncers().subscribe(new ArrayEvent<AnnouncerDataExtractable>() {
 *                 @Override
 *                 public void onElementAdded(AnnouncerDataExtractable announcer) {
 *                     announcerListView.addItem(announcer);
 *                 }
 *             });
 *         }
 *     }
 * }
 * </pre>
 * <p>
 * <strong>Automatic Aggregation:</strong> The {@link #getAllSessions()} method
 * provides a particularly powerful feature - it returns a live,
 * automatically-updated aggregation of all sessions from all announcers. This
 * unified view observes changes at two levels:
 * <ul>
 * <li><strong>Announcer level:</strong> When announcers are added/removed,
 * their sessions are automatically included/excluded from the unified list</li>
 * <li><strong>Session level:</strong> When sessions are added/removed within
 * any announcer, the unified list automatically reflects those changes</li>
 * </ul>
 * This eliminates the need for manual aggregation logic and ensures the view is
 * always current.
 * <p>
 * <strong>Relationship with MissionData:</strong> This interface represents the
 * "live" observable view of mission data, while {@link MissionData} represents
 * an immutable snapshot. The relationship via {@link Extractable} allows
 * converting between representations:
 * 
 * <pre>
 * MissionData (immutable snapshot)
 *     ↓ constructor
 * Mission (mutable, implements MissionDataExtractable)
 *     ↓ extractData()
 * MissionData (new immutable snapshot)
 * </pre>
 * <p>
 * <strong>Modification:</strong> This interface is read-only. To modify mission
 * data:
 * <ol>
 * <li>Cast to the concrete {@link Mission} class (if you have write
 * access)</li>
 * <li>Call {@link Overwritable#overwrite(MissionData)} with new data</li>
 * <li>Observable collections will automatically notify their subscribers of
 * changes</li>
 * </ol>
 * <p>
 * <strong>Thread Safety:</strong> Thread safety depends on the implementation.
 * {@link Mission} is not thread-safe and requires external synchronization for
 * concurrent access. Observable notifications occur synchronously on the thread
 * that modifies the mission.
 * <p>
 * <strong>Performance Considerations:</strong> The unified session list uses
 * lazy rebuilding, so the first access after changes may trigger a rebuild
 * operation. The rebuilding cost is O(n*m) where n is the number of announcers
 * and m is the average number of sessions per announcer.
 * @see Mission
 * @see MissionData
 * @see AnnouncerDataExtractable
 * @see ReadOnlyObservableList
 * @see Extractable
 * 
 * @version 1.1 19th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public interface MissionDataExtractable extends Extractable<MissionData> {

    /**
     * Returns the name of the mission.
     * <p>
     * The mission name serves as the primary identifier for the mission within the
     * system and is used for display purposes in user interfaces. It is also the
     * sole field used in equality comparisons via
     * {@link MissionData#equals(Object)}.
     * <p>
     * Unlike the observable collection getters in this interface, this method
     * returns a direct value rather than an observable wrapper because mission
     * names are typically stable and don't change frequently. If mission names can
     * change dynamically, consider wrapping the mission name in an observable at
     * the implementation level.
     *
     * @return the mission name, never {@code null} (assuming proper initialization)
     */
    public String getName();

    /**
     * Returns a unified, read-only view of all sessions belonging to this mission.
     * <p>
     * This method provides access to a live, automatically-updating aggregation of
     * all sessions from all announcers associated with this mission. The returned
     * list is a powerful reactive view that reflects changes at two levels in the
     * mission hierarchy:
     * <ol>
     * <li><strong>Announcer level:</strong> When announcers are added to or removed
     * from the mission, their sessions are automatically included in or excluded
     * from the unified list</li>
     * <li><strong>Session level:</strong> When sessions are added to or removed
     * from any announcer, the unified list automatically reflects those
     * changes</li>
     * </ol>
     * <p>
     * <strong>Live View Characteristics:</strong>
     * <ul>
     * <li><strong>Automatic aggregation:</strong> Sessions from all announcers are
     * flattened into a single list</li>
     * <li><strong>Observable:</strong> Supports subscription to change events at
     * the unified session level</li>
     * <li><strong>Dynamic:</strong> Automatically includes sessions from newly
     * added announcers and excludes sessions from removed announcers</li>
     * <li><strong>Lazy rebuilding:</strong> The list is rebuilt only when accessed
     * after changes, not on every change event</li>
     * </ul>
     * <p>
     * <strong>Usage Example:</strong>
     * 
     * <pre>
     * {
     *     &#64;code
     *     MissionDataExtractable mission = getMission();
     *     ReadOnlySessionList allSessions = mission.getAllSessions();
     * 
     *     // Subscribe to session changes across all announcers
     *     allSessions.subscribe(new ArrayEvent<SessionDataExtractable>() {
     *         &#64;Override
     *         public void onElementAdded(SessionDataExtractable session) {
     *             System.out.println("New session: " + session.getName());
     *             // This fires when ANY announcer adds a session
     *         }
     * 
     *         @Override
     *         public void onElementRemoved(SessionDataExtractable session) {
     *             System.out.println("Session removed: " + session.getName());
     *             // This fires when ANY announcer removes a session
     *             // OR when an announcer is removed from the mission
     *         }
     *     });
     * 
     *     // Access all sessions
     *     for (SessionDataExtractable session : allSessions) {
     *         processSession(session);
     *     }
     * }
     * </pre>
     * <p>
     * <strong>Performance Considerations:</strong> The unified list uses lazy
     * rebuilding, so the first access after changes (at either the announcer or
     * session level) may trigger a rebuild operation with O(n*m) complexity, where
     * n is the number of announcers and m is the average number of sessions per
     * announcer. Subsequent accesses use the cached result until the next change
     * occurs.
     * <p>
     * <strong>Read-Only Guarantee:</strong> The returned list is strictly
     * read-only. Changes can only be made through the underlying announcers or via
     * {@link Overwritable#overwrite(Object)} on the concrete mission
     * implementation.
     * <p>
     * <strong>Order:</strong> Sessions appear in the order they are returned by
     * each announcer, with sessions from earlier announcers appearing before
     * sessions from later announcers in the mission's announcer list.
     * @return a read-only observable list containing all sessions from all
     *         announcers, never {@code null}; may be empty if the mission has no
     *         announcers or if all announcers have no sessions
     * @see UnifiedObservableList
     * @see #getAnnouncers()
     */
    public ReadOnlySessionList getAllSessions();

    /**
     * Returns a read-only observable view of the announcers associated with this
     * mission.
     * <p>
     * This method provides access to the collection of announcers belonging to this
     * mission. Announcers are exposed through their
     * {@link AnnouncerDataExtractable} interface, which provides read-only access
     * to announcer data while preventing direct modification. This follows the
     * principle of least privilege by restricting consumers to observation only.
     * <p>
     * <strong>Observable Behavior:</strong> The returned list is observable and
     * will notify subscribers when announcers are added, removed, or reordered.
     * Changes typically occur when the mission is synchronized with external data
     * via {@link Overwritable#overwrite(Object)} on the concrete mission
     * implementation.
     * <p>
     * <strong>Usage Example:</strong>
     * 
     * <pre>
     * {
     *     &#64;code
     *     MissionDataExtractable mission = getMission();
     *     ReadOnlyObservableList<AnnouncerDataExtractable> announcers = mission.getAnnouncers();
     * 
     *     // Subscribe to announcer changes
     *     announcers.subscribe(new ArrayEvent<AnnouncerDataExtractable>() {
     *         &#64;Override
     *         public void onElementAdded(AnnouncerDataExtractable announcer) {
     *             System.out.println("New announcer: " + announcer.getAddress());
     *             // Note: Sessions from this announcer are automatically
     *             // reflected in getAllSessions()
     *         }
     * 
     *         @Override
     *         public void onElementRemoved(AnnouncerDataExtractable announcer) {
     *             System.out.println("Announcer removed: " + announcer.getAddress());
     *         }
     *     });
     * 
     *     // Access announcer details
     *     for (AnnouncerDataExtractable announcer : announcers) {
     *         System.out.println("Announcer at: " + announcer.getAddress());
     *         System.out.println("Session count: " + announcer.getSessions().size());
     *     }
     * }
     * </pre>
     * <p>
     * <strong>Relationship with Sessions:</strong> Each announcer in this list
     * provides its own collection of sessions via
     * {@link AnnouncerDataExtractable#getSessions()}. All these sessions are also
     * included in the unified session list returned by {@link #getAllSessions()}.
     * Changes to any announcer's session list automatically propagate to the
     * unified view.
     * <p>
     * <strong>Read-Only Guarantee:</strong> While the returned list is technically
     * backed by a mutable collection in the concrete implementation, the type
     * system prevents consumers from modifying it through this reference. For
     * internal or privileged code that needs write access, cast to the concrete
     * {@link Mission} class and use {@link Mission#getEditableAnnouncers()}.
     * <p>
     * <strong>Order:</strong> Announcers appear in the order they were added to the
     * mission or in the order specified by the {@link MissionData} used to create
     * or update the mission.
     * @return a read-only observable list of announcers exposed via their
     *         {@link AnnouncerDataExtractable} interface, never {@code null}; may
     *         be empty if this mission has no announcers
     * @see AnnouncerDataExtractable
     * @see #getAllSessions()
     */
    public ReadOnlyObservableList<AnnouncerDataExtractable> getAnnouncers();
}
