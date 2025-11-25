/*
 * @(#)SusCastTest.java 1.0 2025/11/19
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
package data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.LinkedList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import data.eventinterfaces.ReadOnlyObservableList;
import data.eventinterfaces.OverwritableList;
import data.packet.PacketDataExtractable;
import data.packet.Packet;
import data.packet.PacketData;

class SusCastTest {

    @Test
    @DisplayName("Test cast with suppressed warning")
    void TestCastSuppressedWarning() {
        OverwritableList<Packet, PacketData> target = new OverwritableList<Packet, PacketData>();
        List<Packet> packetList = new LinkedList<Packet>();
        packetList.add(new Packet(null, new PacketData(420, 0, 0, new int[0], "dummy content", null, null)));
        target.overrideValues(packetList);
        ReadOnlyObservableList<PacketDataExtractable> casted = (ReadOnlyObservableList<PacketDataExtractable>)(ReadOnlyObservableList<?>) target;
        PacketDataExtractable element = casted.get(0);
        assertNotNull(element);
        assertEquals(420, element.getSessionID());
        assertEquals("dummy content", element.getContents().get());
    }
}
