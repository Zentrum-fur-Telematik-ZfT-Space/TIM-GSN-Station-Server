/*
 * @(#)SessionData.java 1.0 2025/11/19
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

import java.util.Objects;

import org.orekit.propagation.analytical.tle.TLE;

/**
 * Class defining the characteristics of session data.
 *
 * @version 1.0 19 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class SessionData {

    public final String name;
    public final int id;
    public final int priority;

    // the announcer can provide either one frequency or two seperate ones
    private final Float centerFreq;
    private final Float centerFreqUp;
    private final Float centerFreqDown;

    public final String target;
    public final float txPowerMax;
    public final String modulation;

    public final TLE tle;
    public final String expires;
    public final String[] ingest;

    public SessionData(String name, int id, int priority, float centerFreq, String target,
        float txPowerMax, String modulation, TLE tle, String expires, String[] ingest) {
        this.name = name;
        this.id = id;
        this.priority = priority;
        this.centerFreq = centerFreq;
        centerFreqUp = centerFreq;
        centerFreqDown = centerFreq;
        this.target = target;
        this.txPowerMax = txPowerMax;
        this.modulation = modulation;
        this.tle = tle;
        this.expires = expires;
        this.ingest = ingest;
    }

    public SessionData(String name, int id, int priority, float centerFreqUp, float centerFreqDown,
        String target, float txPowerMax, String modulation, TLE tle, String expires,
        String[] ingest) {
        this.name = name;
        this.id = id;
        this.priority = priority;
        centerFreq = null;
        this.centerFreqUp = centerFreqUp;
        this.centerFreqDown = centerFreqDown;
        this.target = target;
        this.txPowerMax = txPowerMax;
        this.modulation = modulation;
        this.tle = tle;
        this.expires = expires;
        this.ingest = ingest;
    }

    public static boolean equals(SessionData data1, SessionData data2) {
        return Objects.equals(data1.name, data2.name) && Objects.equals(data1.id, data2.id);
    }

    public static boolean equals(SessionDataExtractable session1, SessionDataExtractable session2) {
        return Objects.equals(session1.getName(), session2.getName())
            && Objects.equals(session1.getId(), session2.getId());
    }

    public static boolean equals(SessionDataExtractable session, SessionData data) {
        return Objects.equals(session.getName(), data.name)
            && Objects.equals(session.getId(), data.id);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (o instanceof SessionDataExtractable session)
            return equals(session, this);
        if (o instanceof SessionData data)
            return equals(data, this);
        return false;
    }

    @Override
    public int hashCode() { return Objects.hash(name, id); }

    // Getters
    public float getCenterFreqUp() { return centerFreqUp != null ? centerFreqUp : centerFreq; }
    public float getCenterFreqDown() {
        return centerFreqDown != null ? centerFreqDown : centerFreq;
    }

    @Override
    public String toString() {
        return "SessionData {" +
            "name='" + name + '\'' +
            ", id=" + id +
            ", priority=" + priority +
            ", centerFreq=" + (centerFreq != null ? centerFreq : "N/A") +
            ", centerFreqUp=" + (centerFreqUp != null ? centerFreqUp : "N/A") +
            ", centerFreqDown=" + (centerFreqDown != null ? centerFreqDown : "N/A") +
            ", target='" + target + '\'' +
            ", txPowerMax=" + txPowerMax +
            ", modulation='" + modulation + '\'' +
            ", tle=" + (tle != null ? tle.toString() : "N/A") +
            ", expires='" + expires + '\'' +
            ", ingest=" + (ingest != null ? String.join(", ", ingest) : "N/A") +
            '}';
    }
}
