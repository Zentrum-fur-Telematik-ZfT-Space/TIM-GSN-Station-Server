/*
 * @(#)UnifiedObservableList.java 1.0 2025/11/19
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
import java.util.Hashtable;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.ListIterator;
import java.util.stream.Stream;

/**
 * Class defining unified access to elements from multiple lists and notifies
 * listeners about modifications.
 *
 * @version 1.0 19 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class UnifiedObservableList<TTarget, TElement> implements ReadOnlyObservableList<TElement> {

    private final ReadOnlyObservableList<TTarget> targets;
    private final Transformer<TTarget, ReadOnlyObservableList<TElement>> transformer;

    private boolean rebuildNeeded;
    private List<TElement> unified = new LinkedList<>();
    private LinkedList<ArrayEvent<TElement>> listeners = new LinkedList<>();

    /**
     * Creates a read-only observable list that flattens all element lists obtained
     * from each target via the given transformer. Change events on the target list
     * and on each extracted list are forwarded to this list's listeners.
     *
     * @param target      list of sources whose element lists are to be unified
     * @param transformer function extracting a list of elements from each source
     */
    public UnifiedObservableList(ReadOnlyObservableList<TTarget> target,
        Transformer<TTarget, ReadOnlyObservableList<TElement>> transformer) {
        this.targets = target;
        this.transformer = transformer;
        ArrayEvent<TTarget> handler = new ArrayEvent<TTarget>() {
            private Hashtable<ReadOnlyObservableList<TElement>, ArrayEvent<TElement>> subListener = new Hashtable<>();

            @Override
            public void onElementAdded(TTarget newListItem) {
                rebuildNeeded = true;
                ReadOnlyObservableList<TElement> elements = transformer.extract(newListItem);
                ArrayEvent<TElement> subSubListener = new ArrayEvent<TElement>() {
                    @Override
                    public void onAnyChange() {
                        rebuildNeeded = true;
                        invokeAny();
                    }

                    @Override
                    public void onElementAdded(TElement element) {
                        rebuildNeeded = true;
                        invokeAdd(element);
                    }

                    @Override
                    public void onElementRemoved(TElement element) {
                        rebuildNeeded = true;
                        invokeRemove(element);
                    }

                    @Override
                    public void onOrderChanged() {
                        rebuildNeeded = true;
                        invokeOrderChanged();
                    }
                };

                elements.subscribe(subSubListener);
                subListener.put(elements, subSubListener);
                invokeAdd(elements);
            }

            @Override
            public void onElementRemoved(TTarget newListItem) {
                rebuildNeeded = true;
                ReadOnlyObservableList<TElement> elements = transformer.extract(newListItem);
                ArrayEvent<TElement> listener = subListener.remove(elements);
                if (listener != null)
                    elements.unsubscribe(listener);
                invokeRemove(elements);
            }

            @Override
            public void onOrderChanged() {
                rebuildNeeded = true;
                invokeOrderChanged();
            }

            @Override
            public void onAnyChange() {
                rebuildNeeded = true;
                invokeAny();
            }
        };

        for (TTarget element : target) {
            handler.onElementAdded(element);
        }

        target.subscribe(handler);
    }

    public interface Transformer<TTarget, TElement> { public TElement extract(TTarget target); }

    protected void invokeAny() { listeners.forEach(ArrayEvent::onAnyChange); }

    protected void invokeAdd(TElement t) {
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

    /** Retrieves our Unified List and rebuilds it in the process if needed */
    private List<TElement> getUnifiedList() {
        if (rebuildNeeded) {
            unified.clear();
            for (TTarget target : targets) {
                ReadOnlyObservableList<TElement> extract = transformer.extract(target);
                for (TElement element : extract) {
                    unified.add(element);
                }
            }
            rebuildNeeded = false;
        }
        return unified;
    }

    @Override
    public int size() { return getUnifiedList().size(); }

    @Override
    public boolean isEmpty() { return getUnifiedList().isEmpty(); }

    @Override
    public boolean contains(Object o) { return getUnifiedList().contains(o); }

    @Override
    public Iterator<TElement> iterator() { return getUnifiedList().iterator(); }

    @Override
    public Object[] toArray() { return getUnifiedList().toArray(); }

    @Override
    public <T1> T1[] toArray(T1[] a) { return getUnifiedList().toArray(a); }

    @Override
    public boolean containsAll(Collection<?> c) { return getUnifiedList().containsAll(c); }

    @Override
    public TElement get(int index) { return getUnifiedList().get(index); }

    @Override
    public int indexOf(Object o) { return getUnifiedList().indexOf(o); }

    @Override
    public int lastIndexOf(Object o) { return getUnifiedList().lastIndexOf(o); }

    @Override
    public ListIterator<TElement> listIterator() { return getUnifiedList().listIterator(); }

    @Override
    public ListIterator<TElement> listIterator(int index) {
        return getUnifiedList().listIterator(index);
    }

    @Override
    public List<TElement> subList(int fromIndex, int toIndex) {
        return getUnifiedList().subList(fromIndex, toIndex);
    }

    @Override
    public Stream<TElement> stream() { return getUnifiedList().stream(); }
}
