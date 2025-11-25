/*
 * @(#)Packet.java 1.0 2025/11/19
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
package data.packet;

import java.util.Arrays;

import data.eventinterfaces.Overwritable;
import data.eventinterfaces.ReadOnlyObservableList;
import data.eventinterfaces.ReadOnlyObservableValue;
import data.eventinterfaces.ObservableList;
import data.eventinterfaces.ObservableValue;
import data.session.Session;

/**
 * Class that abstractly models the properties of a packet sent over the
 * network.
 *
 * @version 1.0 19 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class Packet implements PacketDataExtractable, Overwritable<PacketData> {

    private final long sessionID;
    private final long requestID;
    private final ObservableValue<Integer> sequenceID;
    private final ObservableList<Integer> after;
    private final ObservableValue<String> contents;
    private final ObservableValue<String> date;
    private final ObservableValue<String> sendBefore;
    private final ObservableValue<Long> wait;
    private Session session;

    public Packet(Session session, PacketData data) {
        this.session = session;
        sessionID = data.sessionID;
        requestID = data.requestID;
        sequenceID = new ObservableValue<>(data.sequenceID);
        after = new ObservableList<>();
        after.overrideValues(Arrays.stream(data.after).boxed().toList());
        contents = new ObservableValue<>(data.contents);
        date = new ObservableValue<>(data.date);
        sendBefore = new ObservableValue<>(data.sendBefore);
        wait = new ObservableValue<>(data.wait);
    }

    public void initialize(Session session) { this.session = session; }

    // Getters
    public long getSessionID() { return sessionID; }
    public long getRequestID() { return requestID; }
    public ReadOnlyObservableValue<Integer> getSequenceID() { return sequenceID; }
    public ReadOnlyObservableList<Integer> getAfter() { return after; }
    public ReadOnlyObservableValue<String> getContents() { return contents; }
    public ReadOnlyObservableValue<String> getDate() { return date; }
    public ReadOnlyObservableValue<String> getSendBefore() { return sendBefore; }
    public ReadOnlyObservableValue<Long> getWait() { return wait; }
    public Session getSession() { return session; }

    /**
     * Updates this packet's observable fields from the given data object.
     *
     * @param data source of new field values
     * @return {@code true} if at least one field value changed; {@code false}
     *         otherwise
     */
    @Override
    public boolean overwrite(PacketData data) {
        return sequenceID.set(data.sequenceID)
            | after.overrideValues(Arrays.stream(data.after).boxed().toList())
            | contents.set(data.contents)
            | date.set(data.date)
            | sendBefore.set(data.sendBefore)
            | wait.set(data.wait);
    }

    @Override
    public PacketData extractData() {
        return new PacketData(sessionID, requestID, sequenceID.get(),
            after.stream().mapToInt(value -> value).toArray(),
            contents.get(), date.get(), sendBefore.get());
    }

    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (o instanceof Packet packet)
            return PacketData.equals(this, packet);
        if (o instanceof PacketData data)
            return PacketData.equals(this, data);
        return false;
    }

    @Override
    public int hashCode() {
        final int prime = 31;
        int result = 1;
        result = prime * result + ((contents == null) ? 0 : contents.hashCode());
        result = prime * result + (int) (sessionID ^ (sessionID >>> 32));
        result = prime * result + ((date == null) ? 0 : date.hashCode());
        result = prime * result + (int) (requestID ^ (requestID >>> 32));
        result = prime * result + ((sequenceID == null) ? 0 : sequenceID.hashCode());
        result = prime * result + ((after == null) ? 0 : after.hashCode());
        result = prime * result + ((contents == null) ? 0 : contents.hashCode());
        result = prime * result + ((date == null) ? 0 : date.hashCode());
        return prime * result + ((sendBefore == null) ? 0 : sendBefore.hashCode());
    }
}
