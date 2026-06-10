/*
 * @(#)ListUpdateInfo.java 1.1 2026/01/14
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
 * Represents the result of comparing two lists.
 * <p>
 * A {@code ListUpdateInfo} instance classifies elements into three categories
 * based on their presence in an original list versus an updated list:
 * <ul>
 * <li><strong>New elements:</strong> present only in the updated list</li>
 * <li><strong>Matching elements:</strong> present in both lists</li>
 * <li><strong>Removed elements:</strong> present only in the original list</li>
 * </ul>
 * Additionally, it tracks whether the relative order of elements present in
 * both lists has changed.
 * <p>
 * This class is particularly useful for:
 * <ul>
 * <li>Efficiently updating observable collections by identifying minimal
 * changes</li>
 * <li>Triggering appropriate event notifications based on change type</li>
 * <li>Synchronizing local state with remote data sources</li>
 * <li>Implementing optimistic UI updates with change detection</li>
 * </ul>
 * <p>
 * <strong>Typical Usage:</strong>
 * 
 * <pre>{@code
 * List<Session> oldSessions = getSessionsFromCache();
 * List<Session> newSessions = fetchSessionsFromServer();
 * 
 * ListUpdateInfo<Session> diff = ListUpdateInfo.compareArrays(oldSessions, newSessions);
 * 
 * if (diff.wasModified()) {
 *     // Process changes
 *     for (Session added : diff.getNewElements()) {
 *         notifySessionAdded(added);
 *     }
 *     for (Session removed : diff.getRemovedElements()) {
 *         notifySessionRemoved(removed);
 *     }
 *     if (diff.wasReordered()) {
 *         notifyOrderChanged();
 *     }
 * }
 * }</pre>
 * <p>
 * <strong>Element Comparison:</strong> Elements are compared using their
 * {@link Object#equals(Object)} method. Lists containing elements that do not
 * properly implement {@code equals()} may produce unexpected results.
 *
 * @param <T> the element type; should properly implement
 *            {@link Object#equals(Object)} for accurate comparison
 * @see OverwritableList
 * 
 * @version 1.1 14th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class ListUpdateInfo<T> {

    /**
     * Elements that are present only in the updated list.
     * <p>
     * These represent additions that occurred when transitioning from the original
     * list to the updated list.
     */
    private List<T> newElements;

    /**
     * Elements that are present in both the original and updated lists.
     * <p>
     * These elements persisted across the update, though their relative order may
     * have changed (see {@link #reordered}).
     */
    private List<T> matchingElements;

    /**
     * Elements that are present only in the original list.
     * <p>
     * These represent deletions that occurred when transitioning from the original
     * list to the updated list.
     */
    private List<T> deletedElements;

    /**
     * Indicates whether the relative order of matching elements changed.
     * <p>
     * This flag is {@code true} if elements present in both lists appear in a
     * different relative order in the updated list compared to the original list.
     */
    private boolean reordered;

    /**
     * Creates a new {@code ListUpdateInfo} instance.
     * <p>
     * This constructor is typically not called directly. Instead, use the static
     * factory method {@link #compareArrays(List, List)} to compute the differences
     * between two lists.
     *
     * @param newElements      elements newly added in the updated list (must not be
     *                         {@code null})
     * @param matchingElements elements present in both lists (must not be
     *                         {@code null})
     * @param deletedElements  elements removed from the original list (must not be
     *                         {@code null})
     * @param reordered        {@code true} if the relative order of matching
     *                         elements changed between the two lists
     * @throws NullPointerException if any list parameter is {@code null}
     */
    public ListUpdateInfo(List<T> newElements, List<T> matchingElements, List<T> deletedElements,
        boolean reordered) {
        this.newElements = newElements;
        this.matchingElements = matchingElements;
        this.deletedElements = deletedElements;
        this.reordered = reordered;
    }

    /**
     * Compares two lists and computes their differences.
     * <p>
     * This method analyzes the differences between an original list and an updated
     * list, classifying each element into one of three categories:
     * <ul>
     * <li><strong>New:</strong> present in {@code secondList} but not in
     * {@code firstList}</li>
     * <li><strong>Matching:</strong> present in both lists</li>
     * <li><strong>Removed:</strong> present in {@code firstList} but not in
     * {@code secondList}</li>
     * </ul>
     * <p>
     * The {@code reordered} flag is set to {@code true} if any element that appears
     * in both lists has a different relative position in {@code secondList}
     * compared to {@code firstList}. Specifically, if element A appears before
     * element B in {@code firstList}, but after element B in {@code secondList},
     * reordering has occurred.
     * <p>
     * <strong>Algorithm Details:</strong>
     * <ol>
     * <li>Iterates through {@code secondList} to identify new and matching
     * elements</li>
     * <li>Iterates through {@code firstList} to identify removed elements</li>
     * <li>Checks the relative order of matching elements to detect reordering</li>
     * </ol>
     * <p>
     * <strong>Performance Characteristics:</strong>
     * <ul>
     * <li>Time Complexity: O(n²) in the worst case, where n is the list size, due
     * to {@code contains()} and {@code indexOf()} calls</li>
     * <li>Space Complexity: O(n) for storing the classification results</li>
     * <li>For large lists or frequent comparisons, consider using {@link Set} or
     * {@link Map} based approaches for better performance</li>
     * </ul>
     * <p>
     * <strong>Element Comparison:</strong> Elements are compared using
     * {@link List#contains(Object)} and {@link List#indexOf(Object)}, which rely on
     * the element's {@link Object#equals(Object)} implementation. Ensure that the
     * element type properly implements {@code equals()} for accurate results.
     * <p>
     * <strong>Null Handling:</strong> If either list is {@code null}, a
     * {@link NullPointerException} will be thrown. Null elements within the lists
     * are supported if the element type's {@code equals()} implementation handles
     * them.
     * <p>
     * <strong>Duplicate Elements:</strong> If lists contain duplicate elements,
     * each occurrence is treated independently. The comparison is based on element
     * equality, not identity.
     *
     * @param firstList  the original list to compare from (must not be
     *                   {@code null})
     * @param secondList the updated list to compare to (must not be {@code null})
     * @param <T>        the element type; should properly implement
     *                   {@link Object#equals(Object)}
     * @return a {@code ListUpdateInfo} describing the differences between the
     *         lists, never {@code null}
     * @throws NullPointerException if {@code firstList} or {@code secondList} is
     *                              {@code null}
     * @see #wasModified()
     * @see #getNewElements()
     * @see #getRemovedElements()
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

    /**
     * Returns the elements that were newly added in the updated list.
     * <p>
     * These are elements present in the updated list but not in the original list.
     * This method is useful for triggering add notifications or updating UI
     * elements to reflect new data.
     *
     * @return a list of newly added elements; may be empty but never {@code null}
     */
    public List<T> getNewElements() { return newElements; }

    /**
     * Returns the elements present in both the original and updated lists.
     * <p>
     * These are elements that persisted across the update. Note that while these
     * elements exist in both lists, their relative order may have changed (check
     * {@link #wasReordered()} for order changes).
     *
     * @return a list of matching elements; may be empty but never {@code null}
     */
    public List<T> getMatchingElements() { return matchingElements; }

    /**
     * Returns the elements that were removed from the original list.
     * <p>
     * These are elements present in the original list but not in the updated list.
     * This method is useful for triggering remove notifications or cleaning up
     * resources associated with removed elements.
     *
     * @return a list of removed elements; may be empty but never {@code null}
     */
    public List<T> getRemovedElements() { return deletedElements; }

    /**
     * Indicates whether the relative order of elements was changed.
     * <p>
     * Returns {@code true} if elements present in both lists appear in a different
     * relative order in the updated list compared to the original list. This does
     * not account for elements that were added or removed, only the ordering of
     * elements that persisted.
     * <p>
     * This is particularly useful for triggering order-change notifications in
     * observable collections.
     *
     * @return {@code true} if matching elements were reordered, {@code false}
     *         otherwise
     */
    public boolean wasReordered() { return reordered; }

    /**
     * Indicates whether any elements were removed.
     * <p>
     * This is a convenience method equivalent to checking if
     * {@link #getRemovedElements()} is non-empty.
     *
     * @return {@code true} if at least one element was removed, {@code false}
     *         otherwise
     */
    public boolean wasRemoved() { return !deletedElements.isEmpty(); }

    /**
     * Indicates whether any elements were added.
     * <p>
     * This is a convenience method equivalent to checking if
     * {@link #getNewElements()} is non-empty.
     *
     * @return {@code true} if at least one element was added, {@code false}
     *         otherwise
     */
    public boolean wasAdded() { return !newElements.isEmpty(); }

    /**
     * Indicates whether the list was modified in any way.
     * <p>
     * A list is considered modified if any of the following occurred:
     * <ul>
     * <li>Elements were added ({@link #wasAdded()} returns {@code true})</li>
     * <li>Elements were removed ({@link #wasRemoved()} returns {@code true})</li>
     * <li>Elements were reordered ({@link #wasReordered()} returns
     * {@code true})</li>
     * </ul>
     * <p>
     * This method provides a convenient way to check if any changes occurred
     * between the two lists, avoiding the need to check each condition separately.
     *
     * @return {@code true} if the list was modified in any way, {@code false} if
     *         the lists are identical (same elements in the same order)
     */
    public boolean wasModified() { return (wasRemoved() || wasAdded() || reordered); }
}
