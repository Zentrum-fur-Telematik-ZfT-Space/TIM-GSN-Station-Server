/*
 * @(#)SessionBuilder.java 1.0 2025/11/19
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
package debughosting;

import java.util.LinkedList;
import java.util.List;

import org.orekit.propagation.analytical.tle.TLE;

import data.packet.PacketData;
import data.session.SessionData;

/**
 * Class modelling session characteristics after the builder pattern for json
 * de-/serialization.
 *
 * @version 1.0 19 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class SessionBuilder {

    public final AnnouncerBuilder builder;
    public final String name;
    public final int id;
    public final int priority;

    private float centerFreqUp;
    private float centerFreqDown;

    private String target;
    private float txPowerMax;
    private String modulation;

    private TLE tle;
    private String expires;
    private List<String> ingest = new LinkedList<>();

    private List<PacketBuilder> packets = new LinkedList<>();

    public SessionBuilder(AnnouncerBuilder builder, String name, int id, int priority) {
        this.builder = builder;
        this.name = name;
        this.id = id;
        this.priority = priority;
    }

    public SessionBuilder setCenterFrequency(float centerFreq) {
        centerFreqUp = centerFreq;
        centerFreqDown = centerFreq;
        return this;
    }

    public SessionBuilder setCenterFrequencyUp(float centerFreq) {
        centerFreqUp = centerFreq;
        return this;
    }

    public SessionBuilder setCenterFrequencyDown(float centerFreq) {
        centerFreqDown = centerFreq;
        return this;
    }

    public SessionBuilder setTarget(String target) {
        this.target = target;
        return this;
    }

    public SessionBuilder setTxPowerMax(float txPowerMax) {
        this.txPowerMax = txPowerMax;
        return this;
    }

    public SessionBuilder etModulation(String modulation) {
        this.modulation = modulation;
        return this;
    }

    public SessionBuilder setTLE(TLE tle) {
        this.tle = tle;
        return this;
    }

    public SessionBuilder setExpires(String expires) {
        this.expires = expires;
        return this;
    }

    public SessionBuilder addIngest(String ingest) {
        this.ingest.add(ingest);
        return this;
    }

    public SessionBuilder removeIngest(String ingest) {
        this.ingest.remove(ingest);
        return this;
    }

    public Iterable<PacketBuilder> getPackets() { return packets; }

    public SessionBuilder addPacket(PacketBuilder pack) {
        packets.add(pack);
        return this;
    }

    public PacketBuilder addPacket(int requestID) {
        PacketBuilder newBuilder = new PacketBuilder(this, requestID);
        packets.add(newBuilder);
        return newBuilder;
    }

    public SessionBuilder removePacket(PacketBuilder pack) {
        packets.remove(pack);
        return this;
    }

    /**
     * Builds SessionData for this session using the currently configured fields and
     * centre frequencies.
     *
     * @return session data snapshot
     */
    public SessionData extractData() {
        return new SessionData(name, id, priority, centerFreqUp, centerFreqDown, target, txPowerMax,
            modulation, tle, expires, ingest.toArray(String[]::new));
    }

    /**
     * Converts all configured packets to a PacketData array.
     *
     * @return packet data built from the current packet list
     */
    public PacketData[] extractPackets() {
        PacketData[] data = new PacketData[packets.size()];
        for (int i = 0; i < packets.size(); i++) {
            data[i] = packets.get(i).extractData(i);
        }
        return data;
    }

    public AnnouncerBuilder getAnnouncerBuilder() { return builder; }
}
