/*
 * @(#)ReadOnlyObservableList.java 1.0 2025/11/19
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
import java.util.Iterator;
import java.util.List;
import java.util.ListIterator;
import java.util.stream.Stream;

/**
 * Interface specifying feature set for read-only lists, which can have
 * listeners/handlers subscribed to themselves.
 *
 * @version 1.0 19 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public interface ReadOnlyObservableList<T> extends Iterable<T> {

    public void subscribe(ArrayEvent<T> listener);

    public void unsubscribe(ArrayEvent<T> listener);

    public default T find(Object o) {
        int index = indexOf(o);
        if (index == -1)
            return null;
        return get(index);
    }

    public int size();

    public boolean isEmpty();

    public boolean contains(Object o);

    public Iterator<T> iterator();

    public Object[] toArray();

    public <T> T[] toArray(T[] a);

    public boolean containsAll(Collection<?> c);

    public T get(int index);

    public int indexOf(Object o);

    public int lastIndexOf(Object o);

    public ListIterator<T> listIterator();

    public ListIterator<T> listIterator(int index);

    public List<T> subList(int fromIndex, int toIndex);

    public Stream<T> stream();
}
