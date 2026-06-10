/*
 * @(#)Announcer.java 1.1 2026/01/14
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
package data.announcer;

import java.net.ConnectException;
import java.util.List;
import java.util.Objects;

import com.google.gson.JsonSyntaxException;

import data.eventinterfaces.ObservableList;
import data.eventinterfaces.Overwritable;
import data.eventinterfaces.OverwritableList;
import data.eventinterfaces.ReadOnlyObservableList;
import data.registry.Registry;
import data.session.Session;
import data.session.SessionData;
import data.session.SessionDataExtractable;
import data.session.SessionTestMode;
import utility.debug.DebugLogger;
import utility.WebRequestUtility;

/**
 * Represents an announcer registered in the system.
 * <p>
 * An {@code Announcer} provides sessions via a remote endpoint and is
 * responsible for loading and maintaining those sessions locally. Each
 * announcer has a unique address, maintains a list of target identifiers, and
 * manages a collection of sessions that are periodically synchronized with the
 * remote endpoint.
 * <p>
 * Instances can be updated (overwritten) using {@link AnnouncerData} and expose
 * read-only views for external consumers. The announcer maintains observable
 * collections that allow listeners to track changes to targets and sessions in
 * real-time.
 * <p>
 * Announcers are managed by a {@link Registry} and are assigned priority values
 * that can be used for ordering or filtering operations.
 *
 * @version 1.1 14th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class Announcer implements AnnouncerDataExtractable, Overwritable<AnnouncerData> {

    /**
     * Base address of the announcer's remote endpoint.
     * <p>
     * This address is used to construct URLs for fetching session data and other
     * announcer-related information.
     */
    private String address;

    /**
     * List of target identifiers provided by this announcer.
     * <p>
     * The list is observable, allowing external components to track changes to the
     * available targets.
     */
    private ObservableList<String> targets;

    /**
     * List of sessions announced by this announcer.
     * <p>
     * The list supports overwrite operations based on {@link SessionData}, enabling
     * efficient synchronization with remote session data. Sessions are maintained
     * in priority order based on their position in the list.
     */
    private OverwritableList<Session, SessionData> sessions;

    /**
     * Reference to the registry this announcer belongs to.
     * <p>
     * This back-reference allows sessions and other components to access
     * registry-level information and functionality.
     */
    private Registry registry;

    /**
     * Priority value assigned by the registry.
     * <p>
     * Lower values typically indicate higher priority. This value is set by the
     * registry and can be updated via {@link #overwritePriority(int)}.
     */
    private int priority;

    /**
     * Creates a new {@code Announcer} instance from extracted announcer data.
     * <p>
     * The announcer is initialized with the provided address and targets from the
     * data object. The session list starts empty and will be populated through
     * subsequent calls to {@link #reloadSessions(boolean)}.
     *
     * @param registry the registry managing this announcer (must not be
     *                 {@code null})
     * @param data     the initial announcer data containing address and targets
     *                 (must not be {@code null})
     * @throws NullPointerException if {@code registry} or {@code data} is
     *                              {@code null}
     */
    public Announcer(Registry registry, AnnouncerData data) {
        this.registry = registry;
        address = data.getAddress();
        targets = new ObservableList<>(List.of(data.getTargets()));
        sessions = new OverwritableList<>();
    }

    /**
     * Compares this announcer with another object for equality.
     * <p>
     * Equality is based on {@link AnnouncerData} semantics, which typically
     * compares announcer addresses. This method supports comparison with both
     * {@code Announcer} and {@code AnnouncerData} instances, allowing flexible
     * equality checks across different representations of announcer data.
     *
     * @param o the object to compare with; may be {@code null}
     * @return {@code true} if the objects represent the same announcer (same
     *         address), {@code false} otherwise
     * @see AnnouncerData#equals(AnnouncerDataExtractable, AnnouncerDataExtractable)
     */
    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (o instanceof Announcer announcer)
            return AnnouncerData.equals(this, announcer);
        if (o instanceof AnnouncerData data)
            return AnnouncerData.equals(this, data);
        return false;
    }

    /**
     * Returns the hash code for this announcer.
     * <p>
     * The hash code is derived from the announcer's address, ensuring consistency
     * with the {@link #equals(Object)} method. Announcers with the same address
     * will have the same hash code.
     *
     * @return the hash code based on the announcer's address
     */
    @Override
    public int hashCode() { return Objects.hash(getAddress()); }

    /**
     * Reloads sessions from this announcer's remote endpoint and updates the local
     * session list.
     * <p>
     * This method fetches the current session list from the announcer's
     * {@code sessions/} endpoint and synchronizes the local session collection. The
     * operation performs the following steps:
     * <ol>
     * <li>Constructs the session endpoint URL from the announcer's address</li>
     * <li>Fetches session data as JSON from the remote endpoint</li>
     * <li>Updates the local session list, creating new sessions or updating
     * existing ones</li>
     * <li>Sets each session's priority based on its position in the list
     * (0-indexed)</li>
     * <li>Attempts to reload packets for each session</li>
     * </ol>
     * <p>
     * Session creation behavior depends on the {@code inTestMode} parameter:
     * <ul>
     * <li>If {@code true}, creates {@link SessionTestMode} instances for
     * testing</li>
     * <li>If {@code false}, creates standard {@link Session} instances</li>
     * </ul>
     * <p>
     * If packet reloading fails for any session, an error is logged but the
     * operation continues for remaining sessions. This ensures that temporary
     * network issues with individual sessions don't prevent the entire reload.
     *
     * @param inTestMode if {@code true}, creates {@link SessionTestMode} instances;
     *                   otherwise creates {@link Session} instances
     * @return {@code true} if the session list changed as a result of the reload
     *         (sessions added, removed, or reordered); {@code false} if the list
     *         remained unchanged
     * @throws ConnectException    if a connection error occurs while loading
     *                             session data from the remote endpoint
     * @throws JsonSyntaxException if the received JSON cannot be parsed into
     *                             {@link SessionData} objects
     * @see Session#reloadPackets()
     * @see SessionTestMode
     */
    public boolean reloadSessions(boolean inTestMode) throws ConnectException, JsonSyntaxException {
        String target = WebRequestUtility.resolveURLTrustMeBro(address, "sessions/");
        SessionData[] newSessions = WebRequestUtility.loadFromURL(target, SessionData[].class);

        boolean result;
        if (inTestMode)
            result = sessions.overrideFromData(List.of(newSessions),
                data -> new SessionTestMode(this, data));
        else
            result = sessions.overrideFromData(List.of(newSessions),
                data -> new Session(this, data));

        int index = 0;
        for (Session session : sessions) {
            session.overwritePriority(index);
            try {
                session.reloadPackets();
            }
            catch (Exception e) {
                DebugLogger
                    .printErrorString("Failed to reload Packages for Session " + session.getName());
                DebugLogger.printErrorString(" -> " + e.getMessage());
            }
            index++;
        }
        return result;
    }

    /**
     * Overwrites this announcer's mutable data using the provided
     * {@link AnnouncerData}.
     * <p>
     * Currently, this method only updates the list of target identifiers. The
     * announcer's address and other immutable properties are not changed. This
     * allows the announcer to be refreshed with updated target information from the
     * registry without recreating the entire object.
     *
     * @param data the new announcer data containing updated targets (must not be
     *             {@code null})
     * @return {@code true} if the target list changed as a result of this
     *         operation, {@code false} if the targets remained the same
     * @throws NullPointerException if {@code data} is {@code null}
     */
    @Override
    public boolean overwrite(AnnouncerData data) {
        return targets.overrideValues(List.of(data.getTargets()));
    }

    /**
     * Sets the priority value for this announcer.
     * <p>
     * This method is typically called by the {@link Registry} to assign or update
     * the announcer's priority based on its position in the registry's announcer
     * list.
     *
     * @param priority the new priority value; lower values typically indicate
     *                 higher priority
     */
    public void overwritePriority(int priority) { this.priority = priority; }

    /**
     * Extracts the current state of this announcer as {@link AnnouncerData}.
     * <p>
     * This creates a data transfer object containing the announcer's address and
     * current target list. The returned object is independent of this announcer and
     * can be used for serialization or comparison.
     *
     * @return a data representation of this announcer containing address and
     *         targets, never {@code null}
     */
    @Override
    public AnnouncerData extractData() {
        return new AnnouncerData(address, targets.toArray(new String[] {}));
    }

    // Getters

    /**
     * Returns the registry managing this announcer.
     * <p>
     * This provides access to registry-level information and allows navigation from
     * announcer to registry in the object graph.
     *
     * @return the registry, never {@code null}
     */
    public Registry getRegistry() { return registry; }

    /**
     * Returns the announcer's base address.
     * <p>
     * This address is used to construct URLs for fetching sessions and other
     * announcer-related data from the remote endpoint.
     *
     * @return the address as a string, never {@code null}
     */
    @Override
    public String getAddress() { return address; }

    /**
     * Returns the priority of this announcer.
     * <p>
     * The priority is assigned by the registry and typically reflects the
     * announcer's position in the registry's announcer list. Lower values generally
     * indicate higher priority.
     *
     * @return the priority value
     */
    @Override
    public int getPriority() { return priority; }

    /**
     * Returns a read-only observable view of the sessions provided by this
     * announcer.
     * <p>
     * The returned list allows external components to observe changes to the
     * session collection without being able to modify it directly. Changes occur
     * through {@link #reloadSessions(boolean)} operations.
     * <p>
     * The sessions are ordered by priority, with lower indices indicating higher
     * priority.
     *
     * @return a read-only observable list of session data extractables, never
     *         {@code null}
     */
    @Override @SuppressWarnings("unchecked") // Unchecked cast required to expose the underlying
                                             // sessions
    public ReadOnlyObservableList<SessionDataExtractable> getSessions() {
        return (ReadOnlyObservableList<SessionDataExtractable>) (ReadOnlyObservableList<?>) sessions;
    }
}
