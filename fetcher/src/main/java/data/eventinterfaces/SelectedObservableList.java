/*
 * @(#)SelectedObservableList.java 1.0 2025/11/19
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
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.ListIterator;
import java.util.function.Function;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

/**
 * Class defining a read-only list, which has mapper/transformer to forward
 * selected data to listeners.
 *
 * @version 1.0 19 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class SelectedObservableList<TTarget, TElement> implements ReadOnlyObservableList<TElement> {

    private final ReadOnlyObservableList<TTarget> target;
    private final Function<TTarget, TElement> transformer;

    private LinkedList<ArrayEvent<TElement>> listeners = new LinkedList<>();

    /**
     * Creates a read-only observable list that mirrors {@code target} and exposes
     * each element transformed with the given mapper. Change events on the target
     * list are forwarded to this list's listeners.
     *
     * @param target source list to observe
     * @param mapper function used to transform each source element
     */
    public SelectedObservableList(ReadOnlyObservableList<TTarget> target,
        Function<TTarget, TElement> mapper) {
        this.target = target;
        transformer = mapper;
        ArrayEvent<TTarget> handler = new ArrayEvent<TTarget>() {
            @Override
            public void onAnyChange() { invokeAny(); }

            @Override
            public void onElementAdded(TTarget newListItem) {
                invokeAdd(transformer.apply(newListItem));
            }

            @Override
            public void onElementRemoved(TTarget newListItem) {
                invokeRemove(transformer.apply(newListItem));
            }

            @Override
            public void onOrderChanged() { invokeOrderChanged(); }
        };

        for (TTarget element : target) {
            handler.onElementAdded(element);
        }
        target.subscribe(handler);
    }

    public void invokeAny() { listeners.forEach(ArrayEvent::onAnyChange); }

    public void invokeAdd(TElement t) {
        if (t != null)
            listeners.forEach(listener -> listener.onElementAdded(t));
    }

    protected void invokeAdd(Iterable<? extends TElement> e) {
        if (e != null)
            e.forEach(this::invokeAdd);
    }

    protected void invokeRemove(TElement t) {
        if (t != null)
            listeners.forEach(listener -> listener.onElementRemoved(t));
    }

    protected void invokeRemove(Iterable<? extends TElement> e) {
        if (e != null)
            e.forEach(this::invokeRemove);
    }

    protected void invokeOrderChanged() { listeners.forEach(ArrayEvent::onOrderChanged); }

    public void subscribe(ArrayEvent<TElement> listener) { listeners.add(listener); }

    public void unsubscribe(ArrayEvent<TElement> listener) { listeners.remove(listener); }

    @Override
    public int size() { return target == null ? 0 : target.size(); }

    @Override
    public boolean isEmpty() { return target == null || target.isEmpty(); }

    @Override
    public boolean contains(Object o) { return stream().anyMatch(element -> element.equals(o)); }

    @Override
    public Iterator<TElement> iterator() {
        if (target == null || target.isEmpty()) {
            return Collections.emptyIterator();
        }

        if (target.contains(null)) {
            return Collections.emptyIterator();
        }

        return stream().iterator();
    }

    @Override
    public Object[] toArray() { return stream().toArray(); }

    @Override
    public <T1> T1[] toArray(T1[] a) { return stream().toList().toArray(a); }

    @Override
    public boolean containsAll(Collection<?> c) { return stream().toList().containsAll(c); }

    @Override
    public TElement get(int index) { return transformer.apply(target.get(index)); }

    @Override
    public int indexOf(Object o) { return stream().toList().indexOf(o); }

    @Override
    public int lastIndexOf(Object o) { return stream().toList().lastIndexOf(o); }

    @Override
    public ListIterator<TElement> listIterator() { return stream().toList().listIterator(); }

    @Override
    public ListIterator<TElement> listIterator(int index) {
        return stream().toList().listIterator(index);
    }

    @Override
    public List<TElement> subList(int fromIndex, int toIndex) {
        return stream().toList().subList(fromIndex, toIndex);
    }

    @Override
    public Stream<TElement> stream() {
        return StreamSupport.stream(target.spliterator(), false).map(transformer);
    }
}
