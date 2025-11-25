/*
 * @(#)PropagatorFactory.java 1.0 2025/11/20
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
package tracking;

import org.hipparchus.util.FastMath;

import org.orekit.bodies.GeodeticPoint;
import org.orekit.bodies.OneAxisEllipsoid;
import org.orekit.frames.Frame;
import org.orekit.frames.FramesFactory;
import org.orekit.frames.TopocentricFrame;
import org.orekit.propagation.analytical.tle.TLE;
import org.orekit.propagation.analytical.tle.TLEPropagator;
import org.orekit.propagation.events.ElevationDetector;
import org.orekit.propagation.events.handlers.EventHandler;
import org.orekit.utils.Constants;
import org.orekit.utils.IERSConventions;

/**
 * A Utility class that handels the setup process for a tle propagator of the
 * SatelliteTracker
 * 
 * @see Tracking.Computation.SatelliteTracker
 * @version 1.0 20 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class PropagatorFactory {

    /**
     * The base detector for all propagator, which detects enter and leave events
     */
    public final ElevationDetector fovDetector;

    /** The earth shape, saved for logging points */
    public final OneAxisEllipsoid earth;
    public final TopocentricFrame groundStationFrame;

    /**
     * Constructor function of this class. It creates a ground station point and its
     * FOV by using the provided values.
     * 
     * @param latitude         latitude of the ground station
     * @param longitude        longitude of the ground station
     * @param altitude         altitude of the groundstation
     * @param minimumElevation min elevation of the ground station's FOV
     * @param eventHandler     handler to be registered with detector
     */
    public PropagatorFactory(double latitude, double longitude, double altitude,
        double minimumElevation, EventHandler eventHandler) {

        // we need a frame for Earth, itrf is the standard frame for earth centered
        // models
        earth = createEarthModel();

        /*
         * Create our own position as a point, be careful with radians and degree units
         * here. After that we create a model of the Earth and a frame for our point,
         * which will be the origin of our pov.
         */
        GeodeticPoint point = new GeodeticPoint(FastMath.toRadians(latitude),
            FastMath.toRadians(longitude), altitude);
        groundStationFrame = new TopocentricFrame(earth, point, "Ground Station");

        // we provide a constant min elevation which will determine the field of view
        if (eventHandler != null)
            fovDetector = new ElevationDetector(groundStationFrame)
                .withConstantElevation(FastMath.toRadians(minimumElevation))
                .withHandler(eventHandler);
        else
            fovDetector = null;
    }

    /**
     * Creates a model of Earth using Orekit's OneAxisEllipsoid.
     * 
     * @return the model of Earth
     */
    public static OneAxisEllipsoid createEarthModel() {
        Frame earthFrame = FramesFactory.getITRF(IERSConventions.IERS_2010, true);
        return new OneAxisEllipsoid(Constants.WGS84_EARTH_EQUATORIAL_RADIUS,
            Constants.WGS84_EARTH_FLATTENING, earthFrame);
    }

    /**
     * Creates a new TLEPropagator based on the settings of the factory.
     * 
     * @param tle tle of the satellite the propagator will track / be created for
     * @return a new tlePropagator, with the correct setup, freshly prepared and
     *         ready to rumble
     */
    public TLEPropagator createPropagator(TLE tle) {
        return TLEPropagator.selectExtrapolator(tle);
    }
}
