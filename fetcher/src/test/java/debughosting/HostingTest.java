/*
 * @(#)HostingTest.java 1.1 2026/01/14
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

import java.io.IOException;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import data.eventinterfaces.ReadOnlyObservableList;
import data.registry.MissionDataExtractable;
import data.registry.Registry;
import data.session.SessionDataExtractable;
import data.announcer.AnnouncerDataExtractable;

class HostingTest {

    private static RegistryBuilder builder;
    private static Registry registry;

    @BeforeAll
    static void Setup() throws IOException {
        builder = new RegistryBuilder("Debug Registry");
        registry = new Registry(builder.getServerAddress(""));
    }

    @BeforeEach
    void clear() {
        builder.clear();
        registry.reloadRegistry();
        registry.reloadAnnouncers(false);
    }

    @AfterAll
    static void clearAtEnd() {
        builder.shutdownServer();
    }

    @Test
    @DisplayName("Test Packets")
    void TestPackets() {
        SessionBuilder session = builder.addMission("Test")
                .addAnnouncer("Anouncer")
                .addSession("Test", 0, 1);

        registry.reloadRegistry();
        registry.reloadAnnouncers(false);
        ReadOnlyObservableList<MissionDataExtractable> missions = registry.getMissions();
        Assertions.assertEquals(1, missions.size());
        ReadOnlyObservableList<AnnouncerDataExtractable> announcers = missions.get(0).getAnnouncers();
        Assertions.assertEquals(1, announcers.size());
        ReadOnlyObservableList<SessionDataExtractable> sessions = announcers.get(0).getSessions();
        Assertions.assertEquals(1, sessions.size());
        Assertions.assertEquals(1, registry.getAllSessions().size());

        session.addPacket(0).setContents("Hello, World!");
        registry.reloadAnnouncers(false);
        Assertions.assertEquals(1, registry.getAllSessions().get(0).getPackets().size());
    }

    @Test
    @DisplayName("Packets get removed properly")
    void TestPacketCleanUp() {
        AnnouncerBuilder announcer = builder.addMission("Test")
                .addAnnouncer("Anouncer");

        registry.reloadRegistry();
        registry.reloadAnnouncers(false);
        Assertions.assertEquals(0, registry.getAllSessions().size());

        SessionBuilder session = announcer.addSession("Session 1", 0, 2);
        registry.reloadAnnouncers(false);
        Assertions.assertEquals(1, registry.getAllSessions().size());

        announcer.removeSession(session);
        registry.reloadAnnouncers(false);
        Assertions.assertEquals(0, registry.getAllSessions().size());
    }
}
