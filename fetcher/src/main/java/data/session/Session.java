/*
 * @(#)Session.java 1.0 2025/11/19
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
import data.eventinterfaces.Overwritable;
import data.eventinterfaces.ReadOnlyObservableList;
import data.eventinterfaces.ReadOnlyObservableValue;
import data.eventinterfaces.ObservableList;
import data.eventinterfaces.ObservableValue;
import data.eventinterfaces.OverwritableList;
import data.packet.PacketDataExtractable;
import data.packet.Packet;
import data.packet.PacketData;
import utility.WebRequestUtility;

/**
 * Class modelling the characteristics of a session, which can be overwritten.
 *
 * @version 1.0 19 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class Session implements SessionDataExtractable, Overwritable<SessionData> {

    private String name;
    private Integer id;
    private ObservableValue<Float> centerFreqUp;
    private ObservableValue<Float> centerFreqDown;
    private ObservableValue<String> target;
    private ObservableValue<Float> txPowerMax;
    private ObservableValue<String> modulation;

    private ObservableValue<TLE> tle;
    private ObservableValue<String> expires;
    private ObservableList<String> ingest;

    private OverwritableList<Packet, PacketData> packets;
    private Announcer announcer;

    /** The index of the session, the registry sorts them by priority */
    private ObservableValue<Integer> sessionPriority;

    public Session(Announcer announcer, SessionData data) {
        name = data.name;
        id = data.id;
        centerFreqUp = new ObservableValue<>(data.getCenterFreqUp());
        centerFreqDown = new ObservableValue<>(data.getCenterFreqDown());
        target = new ObservableValue<>(data.target);
        txPowerMax = new ObservableValue<>(data.txPowerMax);
        modulation = new ObservableValue<>(data.modulation);
        tle = new ObservableValue<>(data.tle);
        expires = new ObservableValue<>(data.expires);
        ingest = new ObservableList<>();
        ingest.overrideValues(List.of(data.ingest));
        this.announcer = announcer;
        packets = new OverwritableList<>();
        sessionPriority = new ObservableValue<>(data.priority);
    }

    /**
     * Compares sessions first by their session priority and, if equal, by the
     * priority of their announcers.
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

    // Getters
    public String getName() { return name; }
    public int getId() { return id; }
    public ReadOnlyObservableValue<Float> getCenterFreqUp() { return centerFreqUp; }
    public ReadOnlyObservableValue<Float> getCenterFreqDown() { return centerFreqDown; }
    public ReadOnlyObservableValue<String> getTarget() { return target; }
    public ReadOnlyObservableValue<Float> getTxPowerMax() { return txPowerMax; }
    public ReadOnlyObservableValue<String> getModulation() { return modulation; }
    public ReadOnlyObservableValue<TLE> getTle() { return tle; }
    public int getNoradID() { return tle.get().getSatelliteNumber(); }
    public ReadOnlyObservableValue<String> getExpires() { return expires; }
    public ReadOnlyObservableList<String> getIngest() { return ingest; }
    public ReadOnlyObservableValue<Integer> getPriority() { return sessionPriority; }
    public Announcer getAnnouncer() { return announcer; }

    /**
     * Returns a read-only observable view of this session's packets.
     */
    @SuppressWarnings("unchecked") // Unchecked cast to expose packets via their extractable
                                   // interface
    public ReadOnlyObservableList<PacketDataExtractable> getPackets() {
        return (ReadOnlyObservableList<PacketDataExtractable>) (ReadOnlyObservableList<?>) packets;
    }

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

    @Override
    public int hashCode() { return Objects.hash(getName(), getId()); }

    /**
     * Updates this session's mutable fields from the given data.
     *
     * @param data new session data
     * @return {@code true} if at least one field value changed; {@code false}
     *         otherwise
     */
    @Override
    public boolean overwrite(SessionData data) {
        return centerFreqUp.set(data.getCenterFreqUp())
            | centerFreqDown.set(data.getCenterFreqDown())
            | target.set(data.target)
            | txPowerMax.set(data.txPowerMax)
            | modulation.set(data.modulation)
            | tle.set(data.tle)
            | expires.set(data.expires)
            | ingest.overrideValues(List.of(data.ingest));
    }

    public void overwritePriority(int sessionPriority) {
        this.sessionPriority.set(sessionPriority);
    }

    public void overwriteTarget(String newTarget) { target.set(newTarget); }

    @Override
    public SessionData extractData() {
        return new SessionData(name, id, sessionPriority.get(), centerFreqUp.get(),
            centerFreqDown.get(), target.get(), txPowerMax.get(), modulation.get(),
            tle.get(), expires.get(), ingest.toArray(String[]::new));
    }

    /**
     * Reloads this session's packets from its announcer's {@code connect/<id>/}
     * endpoint, updates the session's target URL to that endpoint and synchronizes
     * the packet list with the loaded data.
     *
     * @return {@code true} if the packet list or any packet changed; {@code false}
     *         otherwise
     * @throws ConnectException    if the packets cannot be loaded due to a
     *                             connection error
     * @throws JsonSyntaxException if the response JSON cannot be parsed as
     *                             {@code PacketData[]}
     */
    public boolean reloadPackets() throws ConnectException, JsonSyntaxException {
        String newTarget = WebRequestUtility.resolveURLTrustMeBro(announcer.getAddress(),
            "connect/" + id + "/");
        PacketData[] newPackets = WebRequestUtility.loadFromURL(newTarget, PacketData[].class);
        overwriteTarget(newTarget);
        return packets.overrideFromData(List.of(newPackets), data -> new Packet(this, data));
    }
}
