/*
 * @(#)OverwritableList.java 1.0 2025/11/19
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

import java.util.Collection;
import java.util.LinkedList;
import java.util.List;
import java.util.function.IntFunction;

/**
 * Class defining list which can be manipulated, its content can be overwritten
 * & it signals such changes to maintainable list of listeners.
 *
 * @version 1.0 19 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class OverwritableList<T extends Overwritable<S>, S> extends ObservableList<T> {

    private final LinkedList<EventHandler<T>> listeners = new LinkedList<>();

    public OverwritableList() {}

    public OverwritableList(Collection<? extends T> initialElements) {
        elements.addAll(initialElements);
    }

    public OverwritableList(Collection<? extends S> initialElements,
        InstanceCreator<T, S> delegate) {
        elements.addAll(initialElements.stream().map(delegate::createElement).toList());
    }

    @Override
    public boolean equals(Object obj) { return super.equals(obj); }

    @Override
    public int hashCode() { return super.hashCode(); }

    private void invokeOverride(T overwrittenElement) {
        listeners.forEach(listener -> listener.onEventOccurred(overwrittenElement));
    }

    private List<S> extractData(List<T> elements) {
        List<S> data = new LinkedList<>();
        for (T element : elements) {
            data.add(element.extractData());
        }
        return data;
    }

    public interface InstanceCreator<T, S> { public T createElement(S data); }

    /**
     * Updates this list to reflect the given data: removes elements whose data
     * disappeared, lets existing elements overwrite their state from matching data,
     * adds elements for new data and reorders elements to follow the data order.
     *
     * @param c        new data items to apply
     * @param delegate used to create new list elements from data items in {@code c}
     * @return {@code true} if the list structure or any element changed;
     *         {@code false} otherwise
     */
    public boolean overrideFromData(List<S> c, InstanceCreator<T, S> delegate) {
        ListUpdateInfo<S> change = ListUpdateInfo.compareArrays(extractData(getElements()), c);
        final boolean wasModified = change.wasModified();

        if (wasModified)
            invokeAny();

        if (change.wasRemoved()) {
            List<T> removed = change.getRemovedElements().stream()
                .map(data -> getElements().remove(getElements().indexOf(data)))
                .toList();
            invokeRemove(removed);
        }

        boolean anyModifications = false;
        for (T element : getElements()) {
            S match = c.get(c.indexOf(element));
            if (element.overwrite(match)) {
                anyModifications = true;
                invokeOverride(element);
            }
        }

        // check for WasModified false to only call InvokeAny() once, see first if
        if (!wasModified && anyModifications)
            invokeAny();

        if (change.wasAdded()) {
            List<T> newElements = change.getNewElements().stream()
                .map(delegate::createElement)
                .toList();
            getElements().addAll(newElements);
            invokeAdd(newElements);
        }

        if (change.wasReordered()) {
            getElements().sort((o1, o2) -> {
                int index1 = c.indexOf(o1);
                int index2 = c.indexOf(o2);
                return Integer.compare(index1, index2);
            });
            invokeOrderChanged();
        }

        return change.wasModified() || anyModifications;
    }

    public S[] toExtractedArray(IntFunction<S[]> generator) {
        return getElements().stream().map(Extractable::extractData).toArray(generator);
    }

    @Override
    public boolean overrideValues(List<T> c) {
        return overrideFromData(extractData(c), data -> c.get(c.indexOf(data)));
    }
}
