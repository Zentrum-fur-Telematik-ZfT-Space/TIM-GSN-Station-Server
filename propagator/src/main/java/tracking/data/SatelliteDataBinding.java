/*
 * @(#)SatelliteDataBinding.java 1.0 2025/11/20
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
package tracking.data;

import java.util.HashMap;
import java.util.Iterator;
import java.util.stream.Stream;

import org.orekit.propagation.analytical.tle.TLE;

import data.eventinterfaces.ArrayEvent;
import data.eventinterfaces.ReadOnlyObservableList;

/**
 * Class mapping data to its corresponding satellite.
 * 
 * @version 1.0 20 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class SatelliteDataBinding<T> implements ArrayEvent<TLE>, ReadOnlySatelliteDataBinding<T> {

    private ReadOnlyObservableList<TLE> root;
    private HashMap<Integer, T> data;

    /**
     * Constructor of this class.
     * 
     * @param root list of tles
     */
    public SatelliteDataBinding(ReadOnlyObservableList<TLE> root) {
        this.root = root;
        this.data = new HashMap<>();
        this.root.subscribe(this);
    }

    /**
     * Event handler function listening to 'TLE removed' event and deleting provided
     * tle entry from internal map.
     * 
     * @param tle tle to be removed
     */
    @Override
    public void onElementRemoved(TLE tle) { clear(tle); }

    // Getters
    public T get(TLE target) { return data.get(target.getSatelliteNumber()); }
    public T get(int noradID) { return data.get(noradID); }
    public int getCount() { return data.size(); }
    public boolean hasAnyData() { return data.size() > 0; }

    // Setters
    public void set(TLE target, T data) { this.data.put(target.getSatelliteNumber(), data); }
    public void set(int noradID, T data) { this.data.put(noradID, data); }
    public void clear(TLE tle) { data.remove(tle.getSatelliteNumber()); }
    public void clear(int noradID) { data.remove(noradID); }

    /** Gets iterator of internal map. */
    @Override
    public Iterator<T> iterator() { return data.values().iterator(); }

    /** Gets stream of internal map. */
    public Stream<T> stream() { return data.values().stream(); }
}
