/*
 * @(#)ListUpdateInfo.java 1.0 2025/11/19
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

/**
 * Utility class storing info about modifications of provided lists.
 *
 * @version 1.0 19 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class ListUpdateInfo<T> {

    private List<T> newElements;
    private List<T> matchingElements;
    private List<T> deletedElements;
    private boolean reordered;

    public ListUpdateInfo(List<T> newElements, List<T> matchingElements, List<T> deletedElements,
        boolean reordered) {
        this.newElements = newElements;
        this.matchingElements = matchingElements;
        this.deletedElements = deletedElements;
        this.reordered = reordered;
    }

    /**
     * Compares two lists and classifies elements as new, matching or removed
     * relative to {@code firstList}. It also computes a {@code reordered} flag
     * based on the order of elements that appear in both lists.
     *
     * @param firstList  list treated as the original state
     * @param secondList list treated as the updated state
     * @param <T>        element type
     * @return a ListUpdateInfo containing the computed new, matching and
     *         deleted elements and the {@code reordered} flag
     */
    public static <T> ListUpdateInfo<T> compareArrays(List<T> firstList, List<T> secondList) {

        List<T> newElements = new ArrayList<>();
        List<T> matchingElements = new ArrayList<>();
        for (T element : secondList) {
            // element wasn't added
            if (firstList.contains(element))
                matchingElements.add(element);
            else
                newElements.add(element);
        }

        List<T> deletedElements = new ArrayList<>();
        for (T element : firstList) {
            // element wasn't deleted
            if (secondList.contains(element))
                continue;
            deletedElements.add(element);
        }

        boolean reordered = false;
        int lastIndex = 0;
        for (T element : firstList) {
            int i = secondList.indexOf(element);
            if (i != -1 && i < lastIndex)
                reordered = true;
            lastIndex = i;
        }

        return new ListUpdateInfo<>(newElements, matchingElements, deletedElements, reordered);
    }

    // Getters
    public List<T> getNewElements() { return newElements; }
    public List<T> getMatchingElements() { return matchingElements; }
    public List<T> getRemovedElements() { return deletedElements; }
    public boolean wasReordered() { return reordered; }
    public boolean wasRemoved() { return !deletedElements.isEmpty(); }
    public boolean wasAdded() { return !newElements.isEmpty(); }

    /**
     * Returns {@code true} if any elements were added, removed or reordered.
     */
    public boolean wasModified() { return (wasRemoved() || wasAdded() || reordered); }
}
