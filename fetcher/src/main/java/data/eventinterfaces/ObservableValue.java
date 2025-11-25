/*
 * @(#)ObservableValue.java 1.0 2025/11/19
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
 * Class defining value which can be manipulated & signals change to
 * maintainable listeners.
 *
 * @version 1.0 19 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class ObservableValue<T> implements ReadOnlyObservableValue<T> {

    protected T value;
    private LinkedList<EventHandler<T>> listeners = new LinkedList<>();

    public ObservableValue(T initialValue) { value = initialValue; }

    public void subscribe(EventHandler<T> listener) { listeners.add(listener); }

    public void unsubscribe(EventHandler<T> listener) { listeners.remove(listener); }

    /**
     * Sets the value and notifies listeners if the new value is not equal to the
     * current value.
     *
     * @param newValue new value to set
     * @return {@code true} if the value changed and listeners were notified;
     *         {@code false} otherwise
     */
    public boolean set(T newValue) {
        if (newValue == value)
            return false;
        if (newValue != null && newValue.equals(value))
            return false;
        value = newValue;
        listeners.forEach(listener -> listener.onEventOccurred(value));
        return true;
    }

    public T get() { return value; }

    @Override
    public boolean equals(Object obj) { return value.equals(obj); }

    public int hashCode() { return value.hashCode(); }
}
