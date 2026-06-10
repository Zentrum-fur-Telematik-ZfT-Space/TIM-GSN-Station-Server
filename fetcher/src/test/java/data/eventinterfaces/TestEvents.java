/*
 * @(#)TestEvents.java 1.1 2026/01/14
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
package data.eventinterfaces;

import java.io.IOException;
import java.util.LinkedList;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import data.registry.MissionDataExtractable;
import data.registry.MissionData;
import data.registry.Registry;
import data.session.SessionDataExtractable;
import debughosting.MissionBuilder;
import debughosting.RegistryBuilder;

class TestEvents {

    private static RegistryBuilder builder;
    private static Registry registry;

    @BeforeAll
    static void setup() throws IOException {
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

    private class EventCounter<T> implements ArrayEvent<T> {
        public int anyChange = 0;
        public int add = 0;
        public int remove = 0;
        public int shuffle = 0;

        @Override
        public void onAnyChange() {
            anyChange++;
        }

        @Override
        public void onElementAdded(T element) {
            add++;
        }

        @Override
        public void onElementRemoved(T element) {
            remove++;
        }

        @Override
        public void onOrderChanged() {
            shuffle++;
        }
    }

    @Test
    @DisplayName("Test Mission")
    void TestMission() {

        // setup
        EventCounter<MissionDataExtractable> handler = new EventCounter<MissionDataExtractable>();
        registry.getMissions().subscribe(handler);

        // test add
        MissionBuilder mission = builder.addMission("TestMission");
        registry.reloadRegistry();
        Assertions.assertEquals(1, handler.anyChange);
        Assertions.assertEquals(1, handler.add);
        Assertions.assertEquals(0, handler.remove);
        Assertions.assertEquals(0, handler.shuffle);

        // test remove
        builder.removeMission(mission);
        registry.reloadRegistry();
        Assertions.assertEquals(2, handler.anyChange);
        Assertions.assertEquals(1, handler.add);
        Assertions.assertEquals(1, handler.remove);
        Assertions.assertEquals(0, handler.shuffle);

        // test reorder
        MissionBuilder mission1 = builder.addMission("Mission1");
        MissionBuilder mission2 = builder.addMission("Mission2");
        registry.reloadRegistry();
        Assertions.assertEquals(3, handler.anyChange);
        Assertions.assertEquals(3, handler.add);
        Assertions.assertEquals(1, handler.remove);
        Assertions.assertEquals(0, handler.shuffle);

        builder.overwriteMissions(new LinkedList<>() {
            {
                add(mission2);
                add(mission1);
            }
        });
        registry.reloadRegistry();
        Assertions.assertEquals(4, handler.anyChange);
        Assertions.assertEquals(3, handler.add);
        Assertions.assertEquals(1, handler.remove);
        Assertions.assertEquals(1, handler.shuffle);
    }

    @Test
    @DisplayName("Test Unified Events")
    void TestUnifiedEvents() {

        // setup
        EventCounter<SessionDataExtractable> handler = new EventCounter<SessionDataExtractable>();
        registry.getAllSessions().subscribe(handler);

        // test add
        builder.addMission("Test Mission 1");
        builder.addMission("Test Mission 2");
        builder.addMission("Test Mission 3");
        EventCounter<SessionDataExtractable> handlerMission = new EventCounter<SessionDataExtractable>();
        registry.reloadRegistry();
        MissionDataExtractable missionFromTheOtherSide = registry.getMissions().find(new MissionData("Test Mission 1"));
        missionFromTheOtherSide.getAllSessions().subscribe(handlerMission);
        builder.getMissions()
                .forEach(mission -> mission.addAnnouncer("test-announcer").addSession("test-session", 1, 3));

        registry.reloadRegistry();
        registry.reloadAnnouncers(false);

        Assertions.assertEquals(7, handler.anyChange);
        Assertions.assertEquals(3, handler.add);
        Assertions.assertEquals(0, handler.remove);
        Assertions.assertEquals(0, handler.shuffle);

        Assertions.assertEquals(2, handlerMission.anyChange);
        Assertions.assertEquals(1, handlerMission.add);
        Assertions.assertEquals(0, handlerMission.remove);
        Assertions.assertEquals(0, handlerMission.shuffle);
    }
}
