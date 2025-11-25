/*
 * @(#)ObservableList.java 1.0 2025/11/19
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
import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.ListIterator;
import java.util.stream.Stream;

/**
 * Class defining list which can be manipulated & signals change to maintainable
 * listeners.
 *
 * @version 1.0 19 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class ObservableList<T> implements List<T>, ReadOnlyObservableList<T> {

    protected LinkedList<T> elements = new LinkedList<>();
    private LinkedList<ArrayEvent<T>> listeners = new LinkedList<>();

    public ObservableList() {}

    public ObservableList(Collection<? extends T> initialElements) {
        elements.addAll(initialElements);
    }

    public void subscribe(ArrayEvent<T> listener) { listeners.add(listener); }
    public void unsubscribe(ArrayEvent<T> listener) { listeners.remove(listener); }

    protected void invokeAny() { listeners.forEach(ArrayEvent::onAnyChange); }

    protected void invokeAdd(T t) {
        if (t != null)
            listeners.forEach(listener -> listener.onElementAdded(t));
    }

    protected void invokeAdd(Collection<? extends T> e) {
        if (e != null && e.size() > 0)
            e.forEach(this::invokeAdd);
    }

    protected void invokeRemove(T t) {
        if (t != null)
            listeners.forEach(listener -> listener.onElementRemoved(t));
    }

    protected void invokeRemove(Collection<? extends T> e) {
        if (e != null && e.size() > 0)
            e.forEach(this::invokeRemove);
    }

    protected void invokeOrderChanged() { listeners.forEach(ArrayEvent::onOrderChanged); }

    protected synchronized LinkedList<T> getElements() { return elements; }

    /**
     * Replaces this list's contents with the given values if they differ.
     *
     * @param c new list contents
     * @return {@code true} if the underlying list changed, {@code false} otherwise
     */
    public boolean overrideValues(List<T> c) {
        ListUpdateInfo<T> change = ListUpdateInfo.compareArrays(getElements(), c);

        if (!change.wasModified())
            return false;
        getElements().clear();
        getElements().addAll(c);
        invokeAny();
        invokeAdd(change.getNewElements());
        invokeRemove(change.getRemovedElements());
        if (change.wasReordered())
            invokeOrderChanged();
        return true;
    }

    private List<T> cloneObservableList() {
        List<T> newList = new LinkedList<>();
        for (T element : getElements()) {
            newList.add(element);
        }
        return newList;
    }

    @Override
    public boolean equals(Object obj) { return getElements().equals(obj); }

    public int hashCode() { return getElements().hashCode(); }

    @Override
    public boolean add(T t) {
        boolean result = getElements().add(t);
        if (result) {
            invokeAny();
            invokeAdd(t);
        }
        return result;
    }

    @Override
    public boolean remove(Object o) {
        boolean result = getElements().remove(o);
        if (result) {
            invokeAny();
            invokeRemove((T) o);
        }
        return result;
    }

    @Override
    public boolean addAll(Collection<? extends T> c) {
        boolean result = getElements().addAll(c);
        if (result) {
            invokeAny();
            invokeAdd(c);
        }
        return result;
    }

    @Override
    public boolean addAll(int index, Collection<? extends T> c) {
        boolean result = getElements().addAll(index, c);
        if (result) {
            invokeAny();
            invokeAdd(c);
        }
        return result;
    }

    @Override
    public boolean removeAll(Collection<?> c) {
        boolean result = getElements().removeAll(c);
        if (result) {
            invokeAny();
            invokeRemove((Collection<? extends T>) c);
        }
        return result;
    }

    @Override
    public boolean retainAll(Collection<?> c) {
        List<T> old = new ArrayList<>(getElements().size());
        old.addAll(getElements());
        boolean result = getElements().retainAll(c);
        if (result) {
            // we remove all elements that remain, so we get the ones that were removed
            old.removeAll(getElements());
            invokeAny();
            invokeRemove(old);
        }
        return false;
    }

    @Override
    public void clear() {
        List<T> old = new ArrayList<>(getElements().size());
        old.addAll(getElements());
        getElements().clear();
        invokeAny();
        invokeRemove(old);
    }

    @Override
    public T set(int index, T element) {
        T old = getElements().set(index, element);
        invokeAny();
        invokeRemove(old);
        invokeAdd(element);
        return old;
    }

    @Override
    public void add(int index, T element) {
        getElements().add(index, element);
        invokeAny();
        invokeAdd(element);
    }

    @Override
    public T remove(int index) {
        T element = getElements().remove(index);
        invokeAny();
        invokeRemove(element);
        return element;
    }

    // Getters
    @Override
    public int size() { return getElements().size(); }
    @Override
    public boolean isEmpty() { return getElements().isEmpty(); }
    @Override
    public boolean contains(Object o) { return getElements().contains(o); }
    /**
     * Returns an iterator over a snapshot of the current elements.
     */
    @Override
    public Iterator<T> iterator() { return cloneObservableList().iterator(); }
    @Override
    public Object[] toArray() { return getElements().toArray(); }
    @Override
    public <TOther> TOther[] toArray(TOther[] a) { return getElements().toArray(a); }
    @Override
    public boolean containsAll(Collection<?> c) { return getElements().containsAll(c); }
    @Override
    public T get(int index) { return getElements().get(index); }
    @Override
    public int indexOf(Object o) { return getElements().indexOf(o); }
    @Override
    public int lastIndexOf(Object o) { return getElements().lastIndexOf(o); }
    @Override
    public ListIterator<T> listIterator() { return cloneObservableList().listIterator(); }
    @Override
    public ListIterator<T> listIterator(int index) {
        return cloneObservableList().listIterator(index);
    }
    @Override
    public List<T> subList(int fromIndex, int toIndex) {
        return getElements().subList(fromIndex, toIndex);
    }
    @Override
    public Stream<T> stream() { return getElements().stream(); }
}
