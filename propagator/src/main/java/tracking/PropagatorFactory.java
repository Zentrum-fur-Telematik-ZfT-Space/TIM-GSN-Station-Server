/*
 * @(#)PropagatorFactory.java 1.1 2026/01/13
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
 * Factory that creates Orekit propagators and common objects used when tracking
 * satellites from a single ground station.
 * <p>
 * This class builds:
 * <ul>
 * <li>a {@link OneAxisEllipsoid} Earth model (ITRF / WGS-84),</li>
 * <li>a {@link TopocentricFrame} representing a ground station at the given
 * geodetic location, and</li>
 * <li>an {@link ElevationDetector} configured with a constant minimum elevation
 * and an optional event handler.</li>
 * </ul>
 * <p>
 * Inputs are provided in human-friendly units (degrees for latitude / longitude
 * / elevation angles; meters for altitude).
 * </p>
 * 
 * @see Tracking.Computation.SatelliteTracker
 * 
 * @version 1.1 13th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class PropagatorFactory {

    /**
     * Field-of-view detector that triggers enter/exit events when a satellite
     * crosses the configured minimum elevation for the {@link #groundStationFrame}.
     * <p>
     * May be {@code null} if the factory was constructed with a {@code null}
     * {@code eventHandler} (no detection/handling requested).
     * </p>
     */
    private ElevationDetector fovDetector;

    /** The earth shape, saved for logging points */
    private final OneAxisEllipsoid earth;

    /**
     * Topocentric frame centered at the configured ground station location. Use
     * this as the local point of view when computing elevation/azimuth or
     * line-of-sight geometry.
     */
    private final TopocentricFrame groundStationFrame;

    private double minimumElevation;

    /**
     * Create a PropagatorFactory for a single ground station.
     *
     * @param latitude         ground station geodetic latitude in <b>degrees</b>
     * @param longitude        ground station geodetic longitude in <b>degrees</b>
     * @param altitude         ground station altitude above the ellipsoid in
     *                         <b>meters</b>
     * @param minimumElevation minimum elevation angle for the station's
     *                         field-of-view, in <b>degrees</b>. Used to configure
     *                         the {@link ElevationDetector}.
     * @param eventHandler     optional {@link EventHandler} to be registered with
     *                         the {@link ElevationDetector}. If {@code null}, no
     *                         detector is created and {@link #fovDetector} will be
     *                         {@code null}.
     * @implNote The constructor converts the provided latitude/longitude/elevation
     *           from degrees to radians where required by Orekit APIs.
     */
    public PropagatorFactory(double latitude, double longitude, double altitude,
            double minimumElevation, EventHandler eventHandler) {

        this.minimumElevation = minimumElevation;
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
            createElevationFovDetector(eventHandler);
        else
            fovDetector = null;
    }

    /**
     * Create a OneAxisEllipsoid Earth model using the ITRF frame and WGS-84
     * constants.
     *
     * @return a configured {@link OneAxisEllipsoid} (ITRF frame, WGS84 equatorial
     *         radius and flattening).
     */
    public static OneAxisEllipsoid createEarthModel() {
        Frame earthFrame = FramesFactory.getITRF(IERSConventions.IERS_2010, true);
        return new OneAxisEllipsoid(Constants.WGS84_EARTH_EQUATORIAL_RADIUS,
                Constants.WGS84_EARTH_FLATTENING, earthFrame);
    }

    /**
     * Create a TLE-based propagator for the supplied TLE.
     * <p>
     * This method chooses an appropriate Orekit {@link TLEPropagator}
     * implementation using {@link TLEPropagator#selectExtrapolator(TLE)}.
     * </p>
     *
     * @param tle the Two-Line Element set describing the satellite orbit (must not
     *            be {@code null})
     * @return a new {@link TLEPropagator} configured for the provided TLE
     * @throws NullPointerException if {@code tle} is {@code null}
     */
    public TLEPropagator createPropagator(TLE tle) {
        return TLEPropagator.selectExtrapolator(tle);
    }

    public ElevationDetector createElevationFovDetector(EventHandler eventHandler) {
        this.fovDetector = new ElevationDetector(1.0, 1e-6, this.groundStationFrame)
                .withConstantElevation(FastMath.toRadians(this.minimumElevation))
                .withHandler(eventHandler);
        return this.fovDetector;
    }

    public ElevationDetector getElevationFovDetector() {
        return this.fovDetector;
    }

    public OneAxisEllipsoid getEarth() {
        return this.earth;
    }

    public TopocentricFrame getGroundStationFrame() { return this.groundStationFrame; }
}
