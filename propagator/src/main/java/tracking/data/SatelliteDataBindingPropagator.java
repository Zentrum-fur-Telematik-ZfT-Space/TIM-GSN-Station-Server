/*
 * @(#)SatelliteDataBindingPropagator.java 1.0 2025/11/20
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

import org.orekit.propagation.analytical.tle.TLE;
import org.orekit.propagation.analytical.tle.TLEPropagator;

import data.eventinterfaces.ReadOnlyObservableList;
import tracking.PropagatorFactory;
import utility.debug.DebugLogger;

/**
 * Class mapping tle to its corresponding Orekit TLEPropagator.
 * 
 * @version 1.0 20 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class SatelliteDataBindingPropagator extends SatelliteDataBinding<TLEPropagator> {

    private PropagatorFactory factory;

    /**
     * Constructor of this class.
     * 
     * @param factory factory object creating unified TLEPropagators
     * @param root    list of tles
     */
    public SatelliteDataBindingPropagator(PropagatorFactory factory,
        ReadOnlyObservableList<TLE> root) {
        super(root);
        this.factory = factory;

        for (TLE tle : root) {
            onElementAdded(tle);
        }
    }

    /**
     * Event handler function listening to 'TLE added' event and and adding tle -
     * TLEPropagator mapping for provided tle.
     */
    @Override
    public void onElementAdded(TLE tle) {
        set(tle, factory.createPropagator(tle));
        DebugLogger
            .printLogString("Updated TLE Propagation for satellite: " + tle.getSatelliteNumber());
    }
}
