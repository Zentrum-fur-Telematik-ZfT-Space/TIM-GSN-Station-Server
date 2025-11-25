/*
 * @(#)OverwritableValue.java 1.0 2025/11/19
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

import java.util.LinkedList;

/**
 * Class defining value which can be manipulated, its content can be overwritten
 * & it signals such changes to maintainable list of listeners.
 *
 * @version 1.0 19 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class OverwritableValue<T extends Overwritable<S>, S>
    implements ReadOnlyObservableValue<T>, Overwritable<S> {

    protected T value;
    private LinkedList<EventHandler<T>> listeners = new LinkedList<>();

    public void subscribe(EventHandler<T> listener) { listeners.add(listener); }

    public void unsubscribe(EventHandler<T> listener) { listeners.remove(listener); }

    public boolean set(S data) { return overwrite(data); }

    public T get() { return value; }

    @Override
    public boolean equals(Object obj) { return value.equals(obj); }

    @Override
    public int hashCode() { return value.hashCode(); }

    @Override
    public boolean overwrite(S data) {
        boolean changed = value.overwrite(data);
        if (changed)
            listeners.forEach(listener -> listener.onEventOccurred(value));
        return true;
    }

    @Override
    public S extractData() { return value.extractData(); }
}
