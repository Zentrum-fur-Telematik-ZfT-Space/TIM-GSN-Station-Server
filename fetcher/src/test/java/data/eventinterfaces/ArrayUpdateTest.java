/*
 * @(#)ArrayUpdateTest.java 1.0 2025/11/19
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

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ArrayUpdateTest {

    @Test
    @DisplayName("Test Add")
    void TestAdd() {

        List<Integer> first = new ArrayList<>() {{ add(5); add(3); add(1); }};
        List<Integer> second = new ArrayList<>() {{ add(5); add(3); add(1); add(69); add(420);}};

        ListUpdateInfo<Integer> result = ListUpdateInfo.compareArrays(first, second);

        Assertions.assertEquals(2, result.getNewElements().size());
        Assertions.assertEquals(69, result.getNewElements().get(0));
        Assertions.assertEquals(420, result.getNewElements().get(1));
    }

    @Test
    @DisplayName("Test Remove")
    void TestRemove() {

        List<Integer> first = new ArrayList<>() {{ add(5); add(3); add(1); add(69); add(420);}};
        List<Integer> second = new ArrayList<>() {{ add(5); add(3); add(1); }};

        ListUpdateInfo<Integer> result = ListUpdateInfo.compareArrays(first, second);

        Assertions.assertEquals(2, result.getRemovedElements().size());
        Assertions.assertEquals(69, result.getRemovedElements().get(0));
        Assertions.assertEquals(420, result.getRemovedElements().get(1));
    }

    @Test
    @DisplayName("Test Reorder")
    void TestReorder() {

        List<Integer> first = new ArrayList<>() {{ add(5); add(3); add(1); }};
        List<Integer> second = new ArrayList<>() {{ add(1); add(5); add(3); }};

        List<Integer> inserted = new ArrayList<>() {{ add(5); add(3); add(69); add(1); }};

        ListUpdateInfo<Integer> result1 = ListUpdateInfo.compareArrays(first, second);
        ListUpdateInfo<Integer> result2 = ListUpdateInfo.compareArrays(first, inserted);

        Assertions.assertEquals(true, result1.wasReordered());
        Assertions.assertEquals(false, result2.wasReordered());
    }

    @Test
    @DisplayName("Test Remove")
    void TestAll() {

        List<Integer> first = new ArrayList<>() {{ add(5); add(3); add(1); add(69); add(420);}};
        List<Integer> second = new ArrayList<>() {{ add(1); add(5); add(3); add(42); }};

        ListUpdateInfo<Integer> result = ListUpdateInfo.compareArrays(first, second);

        Assertions.assertEquals(2, result.getRemovedElements().size());
        Assertions.assertEquals(69, result.getRemovedElements().get(0));
        Assertions.assertEquals(420, result.getRemovedElements().get(1));

        Assertions.assertEquals(1, result.getNewElements().size());
        Assertions.assertEquals(42, result.getNewElements().get(0));

        Assertions.assertEquals(true, result.wasReordered());
    }
}
