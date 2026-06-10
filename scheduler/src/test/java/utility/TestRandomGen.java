/*
 * @(#)TestRandomGen.java 1.1 2026/01/14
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

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TestRandomGen {

    @BeforeAll static void Setup() {
        SatelliteUtility.setupOrekit("ext/orekit-data");
    }

    @Test
    @DisplayName("Test Random Generation")
    void TestRandomGeneration() {
        try {
            for (int i = 0; i < 10000; i++) {
                RandomUtility.GetRandomTLE();
            }
            Assertions.assertTrue(true);
        } catch (Exception e) {
            Assertions.fail();
        }
    }
}
