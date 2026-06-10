/*
 * @(#)SatelliteDataBindingPropagator.java 1.1 2026/01/30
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

import data.eventinterfaces.ArrayEvent;
import data.eventinterfaces.ReadOnlyObservableList;
import tracking.computation.SatelliteTracker;
import tracking.PropagatorFactory;
import utility.debug.DebugLogger;

/**
 * Specialized data binding that automatically creates and manages TLE
 * propagators for satellites.
 * <p>
 * This class extends {@link SatelliteDataBinding} to provide automatic
 * propagator lifecycle management. Unlike the base class which requires manual
 * data assignment, this binding automatically creates a {@link TLEPropagator}
 * for each satellite when it's added to the source TLE list, and automatically
 * removes propagators when satellites are removed.
 * </p>
 * <p>
 * <b>Key Features:</b>
 * <ul>
 * <li><b>Automatic creation:</b> Propagators are created immediately when TLEs
 * are added</li>
 * <li><b>Automatic cleanup:</b> Propagators are removed when TLEs are deleted
 * (inherited behavior)</li>
 * <li><b>Unified configuration:</b> All propagators share the same ground
 * station parameters and FOV detector configuration via the
 * {@link PropagatorFactory}</li>
 * <li><b>Complete synchronization:</b> The binding stays perfectly synchronized
 * with the source TLE list through the observer pattern</li>
 * </ul>
 * </p>
 * <p>
 * <b>Lifecycle:</b>
 * <ol>
 * <li>Construction: Creates propagators for all existing TLEs in the source
 * list</li>
 * <li>TLE added: Automatically creates propagator via
 * {@link #onElementAdded(TLE)}</li>
 * <li>TLE removed: Automatically removes propagator via
 * {@link #onElementRemoved(TLE)} (inherited)</li>
 * <li>TLE updated: Old propagator removed, new propagator created with updated
 * orbital elements</li>
 * </ol>
 * </p>
 * <p>
 * <b>Usage:</b> This binding is primarily used by {@link SatelliteTracker} to
 * maintain the master collection of propagators for all tracked satellites. It
 * ensures propagators are always available and up-to-date without requiring
 * manual management.
 * </p>
 * <p>
 * <b>Thread Safety:</b> Like its parent class, this binding is not thread-safe.
 * External synchronization is required if accessed from multiple threads or if
 * TLE list modifications occur concurrently with propagator access.
 * </p>
 * <p>
 * <b>Memory Efficiency:</b> Unlike the parent class which supports sparse
 * storage, this binding maintains a propagator for every TLE in the source
 * list. The binding size always equals the TLE list size.
 * </p>
 * <p>
 * <b>Example Usage:</b>
 * 
 * <pre>{@code
 * // Create factory with ground station parameters
 * PropagatorFactory factory = new PropagatorFactory(
 *     latitude, longitude, altitude, minElevation, eventHandler);
 * 
 * // Create observable TLE list
 * ReadOnlyObservableList<TLE> satellites = ...;
 * 
 * // Binding automatically creates propagators for all satellites
 * SatelliteDataBindingPropagator propagators = 
 *     new SatelliteDataBindingPropagator(factory, satellites);
 * 
 * // Access propagator by NORAD ID
 * TLEPropagator propagator = propagators.get(25544); // ISS
 * SpacecraftState state = propagator.propagate(date);
 * 
 * // When TLE is added to satellites list, propagator is created automatically
 * // When TLE is removed, propagator is cleaned up automatically
 * }</pre>
 * </p>
 * 
 * @see SatelliteDataBinding
 * @see TLEPropagator
 * @see PropagatorFactory
 * @see SatelliteTracker
 * @see ArrayEvent
 * 
 * @version 1.1 13th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class SatelliteDataBindingPropagator extends SatelliteDataBinding<TLEPropagator> {

    /**
     * Factory responsible for creating uniformly configured TLE propagators.
     * <p>
     * The factory encapsulates ground station parameters (latitude, longitude,
     * altitude, minimum elevation) and FOV detector configuration, ensuring all
     * propagators share the same tracking context. This provides consistency across
     * all satellite propagation operations.
     * </p>
     */
    private PropagatorFactory factory;

    /**
     * Constructs a new propagator binding and initializes propagators for all
     * existing satellites.
     * <p>
     * This constructor performs the following initialization sequence:
     * <ol>
     * <li>Calls the parent constructor to set up the binding infrastructure and
     * subscribe to the TLE list</li>
     * <li>Stores the propagator factory for creating uniformly configured
     * propagators</li>
     * <li>Iterates through all existing TLEs in the source list and creates a
     * propagator for each one via {@link #onElementAdded(TLE)}</li>
     * </ol>
     * </p>
     * <p>
     * <b>Initial State:</b> After construction, the binding contains a propagator
     * for every satellite in the root TLE list. The binding size equals the TLE
     * list size.
     * </p>
     * <p>
     * <b>Performance Note:</b> If the TLE list is large, construction may take
     * noticeable time as propagators are created synchronously for all satellites.
     * Each propagator creation involves parsing orbital elements and configuring
     * event detectors.
     * </p>
     * <p>
     * <b>Future Updates:</b> After construction, the binding automatically
     * maintains synchronization with the TLE list. When satellites are added,
     * {@link #onElementAdded(TLE)} creates propagators. When removed,
     * {@link #onElementRemoved(TLE)} (inherited) cleans them up.
     * </p>
     * 
     * @param factory the propagator factory that will create uniformly configured
     *                TLE propagators with shared ground station parameters and FOV
     *                detector settings; must not be null
     * @param root    the observable list of TLEs to synchronize with; must not be
     *                null. A propagator will be created for each TLE currently in
     *                this list, and the binding will track future additions and
     *                removals
     * @throws NullPointerException if factory or root is null
     * @see PropagatorFactory#createPropagator(TLE)
     * @see #onElementAdded(TLE)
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
     * Handles addition of a TLE to the source list by creating and storing its
     * propagator.
     * <p>
     * This callback method is automatically invoked by the observable TLE list when
     * a new satellite is added. It ensures that a propagator is immediately
     * available for the new satellite by:
     * <ol>
     * <li>Creating a new TLE propagator using the factory with the satellite's
     * orbital elements</li>
     * <li>Storing the propagator in the binding, indexed by the TLE's NORAD catalog
     * number</li>
     * <li>Logging the creation for debugging and monitoring purposes</li>
     * </ol>
     * </p>
     * <p>
     * <b>Automatic Synchronization:</b> This method is part of the observer pattern
     * implementation, maintaining automatic synchronization between the TLE list
     * and the propagator collection. Users typically don't call this method
     * directly; it's invoked by the observable list.
     * </p>
     * <p>
     * <b>Propagator Configuration:</b> The created propagator inherits all
     * configuration from the factory, including:
     * <ul>
     * <li>Ground station location (latitude, longitude, altitude)</li>
     * <li>Minimum elevation angle for visibility</li>
     * <li>FOV event detector configuration</li>
     * <li>Reference frame and coordinate system settings</li>
     * </ul>
     * </p>
     * <p>
     * <b>TLE Updates:</b> When a TLE is updated (orbital elements change), the
     * observable list typically fires a remove event followed by an add event. This
     * causes the old propagator to be removed and a new one created with the
     * updated elements, ensuring propagation accuracy.
     * </p>
     * <p>
     * <b>Performance:</b> Propagator creation is relatively fast (typically
     * milliseconds) as it primarily involves parsing orbital elements and
     * configuring event detectors, without performing actual propagation
     * calculations.
     * </p>
     * 
     * @param tle the Two Line Element set that was added to the source list; must
     *            not be null. A new propagator will be created for this satellite
     *            and stored in the binding
     * @throws NullPointerException if tle is null
     * @see ArrayEvent#onElementAdded(Object)
     * @see PropagatorFactory#createPropagator(TLE)
     * @see SatelliteDataBinding#set(TLE, Object)
     */
    @Override
    public void onElementAdded(TLE tle) {
        set(tle, factory.createPropagator(tle));
        DebugLogger
            .printLogString("Updated TLE Propagation for satellite: " + tle.getSatelliteNumber());
    }
}
