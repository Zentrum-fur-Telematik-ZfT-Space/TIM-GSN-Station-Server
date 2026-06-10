/*
 * @(#)Registry.java 1.1 2026/01/19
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

import java.net.ConnectException;
import java.rmi.Remote;
import java.util.ConcurrentModificationException;
import java.util.List;
import java.util.Objects;

import org.orekit.propagation.analytical.tle.TLE;

import com.google.gson.JsonSyntaxException;

import data.announcer.Announcer;
import data.eventinterfaces.Overwritable;
import data.eventinterfaces.OverwritableList;
import data.eventinterfaces.ReadOnlyObservableList;
import data.eventinterfaces.SelectedObservableList;
import data.session.ReadOnlySessionList;
import data.session.SessionDataExtractable;
import data.session.UnifiedSessionList;
import utility.debug.DebugLogger;
import utility.WebRequestUtility;

/**
 * Central access point for missions, announcers, and sessions retrieved from a
 * remote registry service.
 * <p>
 * The {@code Registry} serves as the domain root of the system, providing a
 * unified view of all missions, announcers, and sessions available from a
 * remote registry server. It maintains observable, read-only views at multiple
 * levels of granularity and supports both incremental updates via
 * {@link #overwrite(RegistryData)} and explicit reloads from the server via
 * {@link #reloadRegistry()}.
 * <p>
 * <strong>Hierarchical Structure:</strong> The registry organizes data in a
 * four-level hierarchy:
 * 
 * <pre>
 * Registry (this class - domain root)
 *    ↓ manages
 * Missions (observable list)
 *    ↓ each contains
 * Announcers (per mission)
 *    ↓ each provides
 * Sessions (per announcer)
 * </pre>
 * 
 * Additionally, the registry provides flattened, aggregated views:
 * <ul>
 * <li><strong>All Sessions:</strong> Unified view of all sessions from all
 * announcers across all missions</li>
 * <li><strong>All TLEs:</strong> Derived view extracting TLE data from all
 * sessions</li>
 * </ul>
 * <p>
 * <strong>Key Capabilities:</strong>
 * <ul>
 * <li><strong>Remote Synchronization:</strong> Fetches mission and announcer
 * data from a remote server endpoint</li>
 * <li><strong>Observable Views:</strong> Provides reactive, observable
 * collections that automatically update when underlying data changes</li>
 * <li><strong>Automatic Aggregation:</strong> Maintains unified views that
 * automatically reflect changes at multiple hierarchy levels</li>
 * <li><strong>Lookup Services:</strong> Provides fast lookup of sessions by
 * NORAD ID</li>
 * <li><strong>Priority Management:</strong> Automatically assigns and maintains
 * priority values for all announcers across all missions</li>
 * </ul>
 * <p>
 * <strong>Typical Usage Pattern:</strong>
 * 
 * <pre>{@code
 * // Create registry connected to remote server
 * Registry registry = new Registry("https://registry.example.com/api");
 * 
 * // Access missions
 * ReadOnlyObservableList<MissionDataExtractable> missions = registry.getMissions();
 * 
 * // Access all sessions across all missions
 * ReadOnlySessionList allSessions = registry.getAllSessions();
 * 
 * // Subscribe to session changes
 * allSessions.subscribe(new ArrayEvent<SessionDataExtractable>() {
 *     @Override
 *     public void onElementAdded(SessionDataExtractable session) {
 *         System.out.println("New session: " + session.getName());
 *     }
 * });
 * 
 * // Look up session by NORAD ID
 * SessionDataExtractable session = registry.getSession(25544);
 * 
 * // Reload data from server
 * boolean success = registry.reloadRegistry();
 * 
 * // Access all TLEs
 * ReadOnlyObservableList<TLE> tles = registry.getAllTLEs();
 * }</pre>
 * <p>
 * <strong>Automatic Updates:</strong> The registry's aggregated views (all
 * sessions, all TLEs) automatically reflect changes at multiple levels:
 * <ol>
 * <li>When missions are added/removed (via {@code overwrite()})</li>
 * <li>When announcers are added/removed within missions</li>
 * <li>When sessions are added/removed within announcers (via
 * {@code reloadAnnouncers()})</li>
 * <li>When TLE data changes within sessions</li>
 * </ol>
 * This multi-level observation enables reactive UI patterns where changes
 * anywhere in the hierarchy trigger appropriate updates.
 * <p>
 * <strong>Priority Assignment:</strong> The registry maintains a global
 * priority ordering of all announcers across all missions. Priorities are
 * zero-based sequential integers assigned in the order announcers appear when
 * iterating through missions. This ordering is recalculated whenever
 * {@link #overwrite(RegistryData)} is called.
 * <p>
 * <strong>Remote Communication:</strong> The registry communicates with a
 * remote server at the URL specified in the constructor. The server must
 * provide:
 * <ul>
 * <li>Registry metadata at the base URL (returns {@link RegistryData})</li>
 * <li>Mission and announcer information within the registry data</li>
 * <li>Session endpoints for each announcer (accessed via
 * {@link Announcer#reloadSessions(boolean)})</li>
 * </ul>
 * <p>
 * <strong>Error Handling:</strong> Network errors during reloading operations
 * are caught and logged, but do not throw exceptions. Instead, reload methods
 * return {@code false} to indicate failure, allowing the application to
 * continue with stale data rather than crashing.
 * <p>
 * <strong>Identity and Equality:</strong> Equality is defined in terms of
 * {@link RegistryData} equivalence rather than object identity. This allows
 * registries to be compared based on their logical content (name and missions)
 * rather than their memory addresses.
 * <p>
 * <strong>Thread Safety:</strong> This class is <strong>not
 * thread-safe</strong>. It inherits thread safety characteristics from
 * {@link OverwritableList} and {@link UnifiedObservableList}, which are not
 * thread-safe. External synchronization is required for concurrent access from
 * multiple threads.
 * <p>
 * <strong>Performance Considerations:</strong> The unified session list and TLE
 * list use lazy rebuilding. The first access after changes may trigger rebuild
 * operations with O(n*m*k) complexity, where n is the number of missions, m is
 * the average number of announcers per mission, and k is the average number of
 * sessions per announcer.
 *
 * @see RegistryData
 * @see RegistryDataExtractable
 * @see Mission
 * @see Announcer
 * @see Remote
 * 
 * @version 1.1 19th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class Registry implements RegistryDataExtractable, Overwritable<RegistryData>, Remote {

    /**
     * Human-readable name of the registry.
     * <p>
     * This serves as the primary identifier for the registry and is used for
     * display purposes in user interfaces. It is also the sole field used in
     * {@link #hashCode()} computation and equality comparisons.
     */
    private final String name;

    /**
     * Editable list of missions belonging to this registry.
     * <p>
     * Missions are managed using overwrite semantics based on {@link MissionData},
     * enabling efficient synchronization with remote data. When updated via
     * {@link #overwrite(RegistryData)}, the list intelligently adds, removes, or
     * updates missions while preserving object identity for unchanged missions.
     * <p>
     * The list is observable, allowing external components to subscribe to changes
     * in the mission collection.
     */
    private final OverwritableList<Mission, MissionData> missions;

    /**
     * Unified, read-only view of all sessions across all missions.
     * <p>
     * This list provides automatic aggregation of sessions from all announcers
     * across all missions. It observes changes at three levels:
     * <ul>
     * <li><strong>Mission level:</strong> When missions are added/removed</li>
     * <li><strong>Announcer level:</strong> When announcers are added/removed
     * within missions</li>
     * <li><strong>Session level:</strong> When sessions are added/removed within
     * announcers</li>
     * </ul>
     * This three-level observation enables comprehensive reactive behavior.
     */
    private final UnifiedSessionList<Mission> allSessions;

    /**
     * Derived, read-only observable list of all TLEs associated with all sessions.
     * <p>
     * This list is a transformed view of {@link #allSessions}, extracting TLE data
     * from each session via {@link SessionDataExtractable#getTle()}. It
     * automatically reflects changes when:
     * <ul>
     * <li>Sessions are added or removed (reflected from {@code allSessions})</li>
     * <li>TLE data changes within existing sessions</li>
     * </ul>
     * The transformation is lazy - TLEs are extracted on-demand during access.
     */
    private final SelectedObservableList<SessionDataExtractable, TLE> allTLEs;

    /**
     * Base URL of the remote registry endpoint.
     * <p>
     * This URL is used for fetching registry metadata and serves as the root for
     * constructing announcer and session URLs. The server at this URL must respond
     * with {@link RegistryData} when accessed.
     */
    private final String serverRoot;

    /**
     * Creates a registry backed by a remote server and initializes missions,
     * sessions, and derived views from the server's registry data.
     * <p>
     * This constructor performs the following initialization sequence:
     * <ol>
     * <li>Stores the server root URL</li>
     * <li>Fetches initial registry data from the server</li>
     * <li>Extracts and stores the registry name</li>
     * <li>Creates an empty missions list</li>
     * <li>Populates missions via {@link #overwrite(RegistryData)}</li>
     * <li>Reloads registry data again via {@link #reloadRegistry()} (potentially
     * redundant)</li>
     * <li>Creates the unified session view (three-level aggregation)</li>
     * <li>Creates the TLE view (transformation of session list)</li>
     * </ol>
     * <p>
     * <strong>Initial Data Loading:</strong> The constructor makes two calls to
     * fetch registry data: once directly via {@code fetchData()}, and once via
     * {@code reloadRegistry()}. This appears potentially redundant and may be a
     * design choice to ensure consistency, or it may be an oversight.
     * <p>
     * <strong>Network Dependency:</strong> This constructor requires network access
     * to the registry server. If the server is unreachable or returns invalid data,
     * construction will fail with an exception.
     * <p>
     * <strong>Observable Initialization:</strong> The unified session and TLE views
     * are created after missions are loaded, so they will immediately reflect the
     * initial state of all missions and their sessions. Listeners subscribed
     * immediately after construction will see add events for existing data.
     *
     * @param serverRoot base URL of the remote registry endpoint (must not be
     *                   {@code null})
     * @throws ConnectException     if the initial registry data cannot be fetched
     *                              from the server due to network issues or server
     *                              unavailability
     * @throws JsonSyntaxException  if the server response cannot be parsed as valid
     *                              {@link RegistryData}
     * @throws NullPointerException if {@code serverRoot} is {@code null}
     */
    public Registry(String serverRoot) throws ConnectException {
        this.serverRoot = serverRoot;
        RegistryData data = fetchData();
        name = data.getName();
        missions = new OverwritableList<>();
        overwrite(data);
        reloadRegistry(); // Note: Potentially redundant - data was just fetched above
        allSessions = new UnifiedSessionList<>(missions, Mission::getAllSessions);
        allTLEs = new SelectedObservableList<>(allSessions, session -> session.getTle().get());
    }

    /**
     * Returns the name of this registry.
     * <p>
     * The registry name serves as the primary identifier and is used for display
     * purposes in user interfaces. It is also the sole field used in
     * {@link #hashCode()} computation and equality comparisons via
     * {@link RegistryData#equals(Object)}.
     *
     * @return the registry name, never {@code null}
     */
    public String getName() { return name; }

    /**
     * Returns a read-only observable view of the missions in this registry.
     * <p>
     * The returned list exposes missions via their {@link MissionDataExtractable}
     * interface, providing read-only access to mission data without allowing
     * structural modification of the missions list. This follows the principle of
     * least privilege by restricting consumers to observation only.
     * <p>
     * <strong>Observable Behavior:</strong> The returned list is observable and
     * will notify subscribers when missions are added, removed, or reordered.
     * Changes typically occur when the registry is synchronized with the server via
     * {@link #reloadRegistry()}.
     * <p>
     * <strong>Type Safety Note:</strong> This method performs an unchecked cast to
     * expose missions through their extractable interface. This is safe because
     * {@link Mission} implements {@link MissionDataExtractable}, and the cast only
     * changes the compile-time type, not the runtime objects.
     * <p>
     * <strong>Usage Example:</strong>
     * 
     * <pre>{@code
     * ReadOnlyObservableList<MissionDataExtractable> missions = registry.getMissions();
     * 
     * missions.subscribe(new ArrayEvent<MissionDataExtractable>() {
     *     @Override
     *     public void onElementAdded(MissionDataExtractable mission) {
     *         System.out.println("New mission: " + mission.getName());
     *     }
     * });
     * }</pre>
     *
     * @return a read-only observable list of missions exposed via their
     *         {@link MissionDataExtractable} interface, never {@code null}; may be
     *         empty if the registry has no missions
     */
    @SuppressWarnings("unchecked") // Unchecked cast to expose missions via their extractable
                                   // interface
    public ReadOnlyObservableList<MissionDataExtractable> getMissions() {
        return (ReadOnlyObservableList<MissionDataExtractable>) (ReadOnlyObservableList<?>) missions;
    }

    /**
     * Returns a unified, read-only view of all sessions across all missions.
     * <p>
     * This method provides access to a live, automatically-updating aggregation of
     * all sessions from all announcers across all missions. This is a powerful
     * three-level observation that reflects changes at the mission, announcer, and
     * session levels.
     * <p>
     * <strong>Three-Level Aggregation:</strong> The returned list automatically
     * includes/excludes sessions based on changes at multiple levels:
     * <ol>
     * <li><strong>Mission level:</strong> When missions are added/removed via
     * {@link #overwrite(RegistryData)}, all their sessions are automatically
     * included/excluded</li>
     * <li><strong>Announcer level:</strong> When announcers are added/removed
     * within missions, their sessions are automatically included/excluded</li>
     * <li><strong>Session level:</strong> When sessions are added/removed within
     * announcers (via {@link #reloadAnnouncers(boolean)}), the changes are
     * immediately visible</li>
     * </ol>
     * <p>
     * <strong>Performance:</strong> The unified list uses lazy rebuilding. The
     * first access after changes may trigger a rebuild with O(n*m*k) complexity,
     * where n is the number of missions, m is the average number of announcers per
     * mission, and k is the average number of sessions per announcer.
     *
     * @return a read-only observable list of all sessions from all announcers
     *         across all missions, never {@code null}; may be empty if there are no
     *         missions, announcers, or sessions
     * @see #reloadAnnouncers(boolean)
     */
    public ReadOnlySessionList getAllSessions() { return allSessions; }

    /**
     * Returns a read-only observable view of all TLEs associated with sessions in
     * this registry.
     * <p>
     * This method provides access to a derived, transformed view that extracts TLE
     * (Two-Line Element) data from all sessions. The list is automatically updated
     * when sessions are added/removed or when TLE data changes within sessions.
     * <p>
     * <strong>Transformation:</strong> For each session in
     * {@link #getAllSessions()}, this list extracts the TLE via
     * {@link SessionDataExtractable#getTle()}.get(). The transformation is applied
     * lazily during access.
     * <p>
     * <strong>Observable Behavior:</strong> The list reflects changes from the
     * underlying session list, including:
     * <ul>
     * <li>Sessions added → corresponding TLE added</li>
     * <li>Sessions removed → corresponding TLE removed</li>
     * <li>TLE data changes within sessions → updated in this list</li>
     * </ul>
     * <p>
     * <strong>Performance Note:</strong> The TLE extraction is performed on-demand
     * during iteration or access. For large session counts, consider caching
     * results if you need to access the same TLE data multiple times.
     *
     * @return a read-only observable list of TLEs derived from all sessions, never
     *         {@code null}; may be empty if there are no sessions or if sessions
     *         have no TLE data
     */
    public ReadOnlyObservableList<TLE> getAllTLEs() { return allTLEs; }

    /**
     * Fetches registry data from the remote server.
     * <p>
     * This private method retrieves {@link RegistryData} from the server endpoint
     * specified by {@link #serverRoot}. The data includes the registry name and
     * metadata for all missions.
     * <p>
     * <strong>Network Dependency:</strong> This method requires network access and
     * will fail if the server is unreachable or returns invalid data.
     *
     * @return the fetched registry data, never {@code null}
     * @throws ConnectException    if the server cannot be reached or returns an
     *                             error
     * @throws JsonSyntaxException if the server response cannot be parsed as valid
     *                             JSON representing {@link RegistryData}
     */
    private RegistryData fetchData() throws ConnectException, JsonSyntaxException {
        return WebRequestUtility.loadFromURL(serverRoot, RegistryData.class);
    }

    /**
     * Refetches registry data from the remote server and applies it to this
     * instance.
     * <p>
     * This method provides a convenient way to refresh the registry's mission data
     * from the server. It fetches the latest {@link RegistryData} and applies it
     * via {@link #overwrite(RegistryData)}, which updates the missions list and
     * recalculates announcer priorities.
     * <p>
     * <strong>Error Handling:</strong> Unlike {@link #fetchData()}, this method
     * catches all exceptions and returns a boolean success indicator rather than
     * throwing exceptions. This allows the application to continue with stale data
     * if the reload fails, rather than crashing.
     * <p>
     * <strong>Logging:</strong> If the reload fails, an error message is logged via
     * {@link DebugLogger}, but no exception is thrown to the caller.
     * <p>
     * <strong>Note:</strong> This method only reloads mission metadata from the
     * registry server. To reload session data from announcers, use
     * {@link #reloadAnnouncers(boolean)}.
     *
     * @return {@code true} if the registry data was successfully fetched and
     *         applied; {@code false} if an error occurred (network failure, parse
     *         error, etc.)
     * @see #reloadAnnouncers(boolean)
     * @see #overwrite(RegistryData)
     */
    public boolean reloadRegistry() {
        try {
            overwrite(fetchData());
            return true;
        }
        catch (Exception e) {
            DebugLogger.printErrorString("Failed to reload Registry");
            return false;
        }
    }

    /**
     * Reloads sessions for all announcers of all missions.
     * <p>
     * This method iterates through all missions, then through all announcers within
     * each mission, and calls {@link Announcer#reloadSessions(boolean)} on each
     * announcer. This refreshes the session data from each announcer's remote
     * endpoint.
     * <p>
     * <strong>Comprehensive Reload:</strong> This operation touches every announcer
     * in the registry, potentially making many network requests. For registries
     * with many missions and announcers, this can be a time-consuming operation.
     * <p>
     * <strong>Test Mode:</strong> The {@code inTestMode} parameter is passed to
     * each announcer's reload operation. In test mode, announcers create
     * {@link SessionTestMode} instances instead of regular {@link Session}
     * instances, enabling testing with mock or synthetic data.
     * <p>
     * <strong>Error Handling:</strong> If any announcer fails to reload, the error
     * is logged but the method continues to reload other announcers. This ensures
     * that a failure in one announcer doesn't prevent updates from others.
     * <p>
     * <strong>Priority Logging:</strong> As each announcer is processed, its
     * address and priority are logged via {@link DebugLogger}. This can be useful
     * for debugging priority assignment issues.
     * <p>
     * <strong>Observable Effects:</strong> When sessions are reloaded, the changes
     * automatically propagate to {@link #getAllSessions()} and
     * {@link #getAllTLEs()}, triggering appropriate notifications to subscribers.
     * <p>
     * <strong>Performance:</strong> This method makes O(n*m) network requests,
     * where n is the number of missions and m is the average number of announcers
     * per mission. Consider calling this method on a background thread to avoid
     * blocking the UI.
     *
     * @param inTestMode if {@code true}, announcers create {@link SessionTestMode}
     *                   instances; if {@code false}, they create regular
     *                   {@link Session} instances
     * @see Announcer#reloadSessions(boolean)
     * @see SessionTestMode
     */
    public void reloadAnnouncers(boolean inTestMode) {
        for (Mission mission : missions) {
            for (Announcer announcer : mission.getEditableAnnouncers()) {
                DebugLogger.printLogString(
                    "Announcer " + announcer.getAddress() + " has prio:" + announcer.getPriority());
                try {
                    announcer.reloadSessions(inTestMode);
                }
                catch (ConcurrentModificationException | ConnectException e) {
                    DebugLogger
                        .printErrorString("Failed to reload Announcer " + announcer.getAddress());
                    DebugLogger.printErrorString(" -> " + e.getMessage());
                    e.printStackTrace();
                }
            }
        }
    }

    /**
     * Updates the missions in this registry from the given registry data and
     * recalculates announcer priorities.
     * <p>
     * This method synchronizes the registry's mission collection with the provided
     * data and assigns global priority values to all announcers across all
     * missions. The operation consists of two phases:
     * <ol>
     * <li><strong>Mission Synchronization:</strong> Updates the missions list via
     * {@link OverwritableList#overrideFromData(List, InstanceCreator)}, which adds,
     * removes, or updates missions as needed</li>
     * <li><strong>Priority Assignment:</strong> Assigns sequential zero-based
     * priority values to all announcers across all missions in iteration order</li>
     * </ol>
     * <p>
     * <strong>Priority Assignment Algorithm:</strong> Priorities are assigned by
     * iterating through missions in order, then through announcers within each
     * mission in order, assigning 0, 1, 2, ... sequentially. This creates a global
     * ordering of all announcers in the system:
     * 
     * <pre>
     * Mission 1, Announcer 1 → priority 0
     * Mission 1, Announcer 2 → priority 1
     * Mission 2, Announcer 1 → priority 2
     * Mission 2, Announcer 2 → priority 3
     * etc.
     * </pre>
     * <p>
     * <strong>Automatic Propagation:</strong> Changes to the mission list
     * automatically propagate to dependent views:
     * <ul>
     * <li>{@link #getAllSessions()} reflects the new set of missions and their
     * sessions</li>
     * <li>{@link #getAllTLEs()} reflects TLEs from the updated session set</li>
     * <li>Subscribers to the missions list receive add/remove/reorder
     * notifications</li>
     * </ul>
     * <p>
     * <strong>Object Identity Preservation:</strong> Existing missions that match
     * entries in the new data are updated in-place rather than replaced, preserving
     * object identity and listener connections.
     * <p>
     * <strong>Note:</strong> The registry name is not updated by this method. The
     * name is set during construction and remains constant.
     *
     * @param data new registry data containing updated mission information (must
     *             not be {@code null})
     * @return {@code true} if the mission list structure changed (missions
     *         added/removed/reordered) or if any mission's state was modified;
     *         {@code false} if the missions already matched the provided data
     * @throws NullPointerException if {@code data} is {@code null}
     * @see OverwritableList#overrideFromData(List, InstanceCreator)
     */
    @Override
    public boolean overwrite(RegistryData data) {
        boolean result = missions.overrideFromData(List.of(data.getMissions()),
            missionData -> new Mission(this, missionData));

        // Assign global priority ordering to all announcers
        int index = 0;
        for (Mission mission : missions) {
            for (Announcer announcer : mission.getEditableAnnouncers()) {
                announcer.overwritePriority(index);
                index++;
            }
        }

        return result;
    }

    /**
     * Extracts an immutable {@link RegistryData} snapshot representing the current
     * state of this registry.
     * <p>
     * This method creates a new {@link RegistryData} object containing the registry
     * name and an array of {@link MissionData} extracted from each mission. The
     * returned snapshot is independent of this registry - subsequent changes to
     * this registry will not affect the extracted data.
     * <p>
     * <strong>Use Cases:</strong>
     * <ul>
     * <li>Serialization for network transmission or persistence</li>
     * <li>Creating immutable snapshots for comparison or history tracking</li>
     * <li>Preparing data for external APIs that expect {@link RegistryData}</li>
     * </ul>
     * <p>
     * <strong>Thread Safety:</strong> This method is not thread-safe. If the
     * registry is modified concurrently while extracting data, the returned
     * snapshot may contain an inconsistent mix of old and new values.
     *
     * @return a new {@code RegistryData} instance representing the current state,
     *         never {@code null}
     * @see Mission#extractData()
     */
    @Override
    public RegistryData extractData() {
        return new RegistryData(name, missions.toExtractedArray(MissionData[]::new));
    }

    /**
     * Compares this registry with another object for equality.
     * <p>
     * Equality is defined by {@link RegistryData} equivalence rather than object
     * identity. This method supports polymorphic comparison with both
     * {@link Registry} and {@link RegistryData} instances, delegating to
     * {@link RegistryData#equals} for the actual comparison logic.
     * <p>
     * <strong>Comparison Strategy:</strong>
     * <ul>
     * <li>Reference equality ({@code this == o}) returns {@code true}
     * immediately</li>
     * <li>If {@code o} is a {@code Registry}, delegates to
     * {@link RegistryData#equals(RegistryDataExtractable, Object)}</li>
     * <li>If {@code o} is a {@code RegistryData}, delegates to the same method</li>
     * <li>Otherwise returns {@code false}</li>
     * </ul>
     * <p>
     * <strong>Variable Name Issue:</strong> The instanceof check uses the variable
     * name {@code session}, which is a copy-paste error. While this works
     * correctly, it would be clearer as {@code registry}.
     *
     * @param o the object to compare with; may be {@code null}
     * @return {@code true} if the objects represent the same registry data based on
     *         field values, {@code false} otherwise
     * @see RegistryData#equals(RegistryDataExtractable, Object)
     * @see #hashCode()
     */
    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (o instanceof Registry registry)
            return RegistryData.equals(this, registry);
        if (o instanceof RegistryData data)
            return RegistryData.equals(this, data);
        return false;
    }

    /**
     * Computes a hash code consistent with {@link #equals(Object)}.
     * <p>
     * The hash code is computed from the registry name only. This is consistent
     * with {@link #equals(Object)} as long as {@link RegistryData#equals} also uses
     * name-based comparison.
     * <p>
     * <strong>Collection Behavior:</strong> Registries with the same name will hash
     * to the same bucket in hash-based collections, even if they have different
     * missions.
     *
     * @return a hash code value based on the registry name
     * @see #equals(Object)
     */
    @Override
    public int hashCode() { return Objects.hash(name); }

    /**
     * Returns the session with the given NORAD ID, if present.
     * <p>
     * This method provides lookup functionality for finding sessions by their NORAD
     * (North American Aerospace Defense Command) catalog number, which is a unique
     * identifier for satellites and space objects.
     * <p>
     * <strong>Search Scope:</strong> This method searches through all sessions
     * across all announcers across all missions using {@link #getAllSessions()}.
     * <p>
     * <strong>Performance:</strong> This is a linear search with O(n) complexity,
     * where n is the total number of sessions in the registry. For frequent
     * lookups, consider maintaining a separate index mapping NORAD IDs to sessions.
     * <p>
     * <strong>First Match:</strong> If multiple sessions have the same NORAD ID
     * (which would be unusual), this method returns the first one encountered
     * during iteration.
     *
     * @param noradId the NORAD catalog number to search for
     * @return the matching session, or {@code null} if no session with the given
     *         NORAD ID exists in this registry
     * @see SessionDataExtractable#getNoradID()
     */
    @Override
    public SessionDataExtractable getSession(int noradId) {
        for (SessionDataExtractable session : allSessions) {
            if (session.getNoradID() == noradId)
                return session;
        }
        return null;
    }

    /**
     * Returns an iterable view of all sessions in this registry.
     * <p>
     * This method provides access to all sessions across all announcers across all
     * missions. It delegates to {@link #getAllSessions()}, which returns a live,
     * observable aggregated view.
     * <p>
     * <strong>Live View:</strong> The returned iterable reflects the current state
     * of the registry. Changes to missions, announcers, or sessions will be visible
     * in subsequent iterations.
     * <p>
     * <strong>Usage:</strong> This method is part of the {@link Remote} interface
     * and is typically used when the registry is accessed as a remote data source.
     *
     * @return an iterable view of all sessions, never {@code null}; may be empty if
     *         there are no sessions
     * @see #getAllSessions()
     */
    @Override
    public Iterable<SessionDataExtractable> getSessions() { return allSessions; }
}
