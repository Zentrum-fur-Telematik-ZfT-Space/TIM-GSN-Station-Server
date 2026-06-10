/*
 * @(#)TestDoublicateUploads.java 1.1 2026/02/03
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
package controlrmi;

import java.util.Base64;
import java.util.LinkedList;
import java.util.Queue;

import org.junit.jupiter.api.Test;

import org.orekit.propagation.analytical.tle.TLE;

import data.announcer.AnnouncerDataExtractable;
import data.eventinterfaces.Overwritable;
import data.eventinterfaces.ReadOnlyObservableList;
import data.eventinterfaces.ReadOnlyObservableValue;
import data.eventinterfaces.ObservableValue;
import data.eventinterfaces.OverwritableList;
import data.packet.PacketDataExtractable;
import data.session.SessionDataExtractable;
import data.session.SessionData;
import encoding.ax25.AX25AddressField;
import encoding.ax25.AX25Simplified;
import encoding.reusable.StringPayload;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TestDoublicateUploads {
    
    @Test
    void TestDoubles() {
        Queue<byte[]> uplinkQueue = new LinkedList<byte[]>();
        Queue<byte[]> downlinkQueue = new LinkedList<byte[]>();
        SessionUplink uplink = new SessionUplink(uplinkQueue, downlinkQueue);

        ImposterSession session = new ImposterSession("Spam Bro");
        session.packets.add(new ImposterPacket("Packet 1"));

        uplink.updateSession(session);
        assertEquals(1, uplinkQueue.size(), "The first packet which was in the queue was not properly pushed");

        session.packets.add(new ImposterPacket("Packet 2"));
        session.packets.add(new ImposterPacket("Packet 3"));
        assertEquals(3, uplinkQueue.size(), "The Events were not thrown correctly");
    }

    private class ImposterSession implements SessionDataExtractable {

        private String name;
        private OverwritableList<ImposterPacket, String> packets;

        public ImposterSession(String name) {
            this.name = name;
            packets = new OverwritableList<>();
        }

        @Override public String getName() { return name; }
        @Override public SessionData extractData() { return null; }
        @Override public int compareTo(SessionDataExtractable o) { return o.getName().compareTo(getName()); }
        @Override public int getId() { return -1; }
        @Override public ReadOnlyObservableValue<Float> getCenterFreqUp() { return null; }
        @Override public ReadOnlyObservableValue<Float> getCenterFreqDown() { return null; }
        @Override public ReadOnlyObservableValue<String> getTarget() { return null; }
        @Override public ReadOnlyObservableValue<Float> getTxPowerMax() { return null; }
        @Override public ReadOnlyObservableValue<String> getModulation() { return null; }
        @Override public ReadOnlyObservableValue<TLE> getTle() { return null; }
        @Override public int getNoradID() { return -1; }
        @Override public ReadOnlyObservableValue<String> getExpires() { return null; }
        @Override public ReadOnlyObservableList<String> getIngest() { return null; }
        @Override public ReadOnlyObservableValue<Integer> getPriority() { return null; }
        @Override public AnnouncerDataExtractable getAnnouncer() { return null; }

        @SuppressWarnings("unchecked") // this might seem major sus, but trust me its the only way to cast this shit, i love java
        public ReadOnlyObservableList<PacketDataExtractable> getPackets() { return (ReadOnlyObservableList<PacketDataExtractable>)(ReadOnlyObservableList<?>) packets; }
    }

    private class ImposterPacket implements PacketDataExtractable, Overwritable<String> {

        private ObservableValue<String> content;

        public ImposterPacket(String content) {
            this.content = new ObservableValue<String>(EncodeToBase64AX25(content));
        }

        private String EncodeToBase64AX25(String content) {
            AX25Simplified ax25 = new AX25Simplified(new AX25AddressField(), new AX25AddressField(), new StringPayload(content));
            return Base64.getEncoder().encodeToString(ax25.encode());

        }

        @Override public ReadOnlyObservableValue<String> getContents() { return content; }
        @Override public long getSessionID() { return 0; }
        @Override public long getRequestID() { return 0; }
        @Override public ReadOnlyObservableValue<Integer> getSequenceID() { return null; }
        @Override public ReadOnlyObservableList<Integer> getAfter() { return null; }
        @Override public ReadOnlyObservableValue<String> getDate() { return null; }
        @Override public ReadOnlyObservableValue<String> getSendBefore() { return null; }
        @Override public ReadOnlyObservableValue<Long> getWait() { return new ObservableValue<Long>(0L); }

        @Override public String extractData() { return ""; }
        @Override public boolean overwrite(String data) { content.set(EncodeToBase64AX25(data)); return true; }

    }
}
