/*
 * @(#)GsonTests.java 1.0 2025/11/19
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
package utility;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.google.gson.Gson;

import data.packet.PacketData;
import data.session.SessionData;

class GsonTests {

    private String LoadFileSave(String path) {
        try {
            return Files.readString(Path.of(path), Charset.defaultCharset());
        }
        catch (IOException e) {
            Assertions.fail(e.getMessage());
            return "";
        }
    }

    @Test
    @DisplayName("Test Sessions")
    void TestSessions() {

        String sessions = LoadFileSave("fetcher/src/test/resources/sessions.json");
        Gson gson = WebRequestUtility.createDefaultGson();
        SessionData[] result = gson.fromJson(sessions, SessionData[].class);
        Assertions.assertEquals(145890000, result[0].getCenterFreqUp());
        Assertions.assertEquals(145890000, result[0].getCenterFreqDown());
        Assertions.assertEquals(420690000, result[1].getCenterFreqUp());
        Assertions.assertEquals(123450000, result[1].getCenterFreqDown());
    }

    @Test
    @DisplayName("Test Packets")
    void TestPackets() {

        String sessions = LoadFileSave("fetcher/fetcher/src/test/resources/packages.json");
        Gson gson = WebRequestUtility.createDefaultGson();
        PacketData[] result = gson.fromJson(sessions, PacketData[].class);
        Assertions.assertEquals(5, result[0].wait);
        Assertions.assertEquals(5, result[0].wait);
        Assertions.assertEquals(0, result[1].wait);
        Assertions.assertEquals(0, result[1].wait);
    }
}