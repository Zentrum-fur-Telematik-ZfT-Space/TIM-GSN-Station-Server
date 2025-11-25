/*
 * @(#)SatelliteUtility.java 1.0 2025/11/20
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
package utility;

import java.io.File;
import java.time.Instant;

import org.hipparchus.util.FastMath;

import org.orekit.bodies.GeodeticPoint;
import org.orekit.data.DataContext;
import org.orekit.data.DataProvidersManager;
import org.orekit.data.DirectoryCrawler;
import org.orekit.estimation.measurements.GroundStation;
import org.orekit.estimation.measurements.ObservableSatellite;
import org.orekit.estimation.measurements.RangeRate;
import org.orekit.estimation.measurements.generation.Generator;
import org.orekit.propagation.Propagator;
import org.orekit.propagation.SpacecraftState;
import org.orekit.propagation.analytical.tle.TLEPropagator;
import org.orekit.time.AbsoluteDate;
import org.orekit.time.TimeScale;
import org.orekit.time.TimeScalesFactory;
import org.orekit.utils.Constants;
import org.orekit.utils.ParameterDriver;

import tracking.PropagatorFactory;
import tracking.computation.SatelliteTracker;
import utility.config.Config;
import utility.debug.DebugLogger;

/**
 * Utility class for propagation, overpasses and doppler correction.
 * 
 * @version 1.0 20 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class SatelliteUtility {

    private static boolean orekitInitialized = false;

    /**
     * Private constructor to hide implicit default constructor since all methods
     * are static.
     */
    private SatelliteUtility() {}

    /** Setup orekit, so it can do the smart calculation stuff */

    /**
     * Setup Orekit by providing it with the path its data folder.
     * 
     * @param orekitPath path to the space data folder
     */
    public static void setupOrekit(String orekitPath) {
        if (orekitInitialized)
            return;
        File orekitData = new File(orekitPath);
        DataProvidersManager manager = DataContext.getDefault().getDataProvidersManager();
        manager.addProvider(new DirectoryCrawler(orekitData));
        orekitInitialized = true;
    }

    /** Get our current timestamp as an absolute date */

    /**
     * Gets current timestamp as an AbsoluteDate.
     * 
     * @return current point in time as AbsoluteDate
     */
    public static AbsoluteDate now() {
        Instant timestep = Instant.now().plusSeconds(Config.get().getGsnSystem().getTimingOffset());
        TimeScale scale = TimeScalesFactory.getUTC();
        return new AbsoluteDate(timestep, scale);
    }

    /**
     * Simple utility method to map the position of a satellite onto the Earth.
     * 
     * @param state the state of the satellite, from which we will extract the
     *              position
     * @return state as GeodeticPoint
     */
    public static GeodeticPoint stateToPoint(SpacecraftState state) {
        return PropagatorFactory.createEarthModel()
            .transform(state.getPVCoordinates().getPosition(), state.getFrame(), state.getDate());
    }

    /**
     * Calculates current doppler shift.
     * 
     * @param tracker         the tracker, that knows about the satellite tle,
     *                        orbit, etc
     * @param targetSatellite the noradID of the satellite we will calculate the
     *                        state for
     * @return the doppler in m/s
     */
    public static double calculateCurrentDoppler(SatelliteTracker tracker, int targetSatellite,
        double baseFrequency) {
        return calculateDoppler(tracker, targetSatellite, baseFrequency, now());
    }

    /**
     * Calculates doppler shift.
     * 
     * @param tracker         the tracker, that knows about the satellite tle,
     *                        orbit, etc
     * @param targetSatellite the noradID of the satellite we'll calculate the
     *                        position for
     * @param baseFrequency   the frequency we would normally use for transmission
     * @param date            the point in time we want the doppler for
     * @return 0 if we don't know the propagator, else the doppler in m/s
     */
    public static double calculateDoppler(SatelliteTracker tracker, int targetSatellite,
        double baseFrequency, AbsoluteDate date) {
        TLEPropagator propagator = tracker.getPropagator(targetSatellite);
        return propagator == null ? 0 : calculateDoppler(tracker, propagator, baseFrequency, date);
    }

    /**
     * Calculates doppler shift.
     * 
     * @param tracker       the tracker, that knows about the satellite tle, orbit,
     *                      etc
     * @param propagator    the propagator that we'll use to calculate the position
     *                      of our satellite
     * @param baseFrequency the frequency we would normally use for transmission
     * @param date          the point in time we want the doppler for
     * @return the doppler in m/s
     */
    public static double calculateDoppler(SatelliteTracker tracker, Propagator propagator,
        double baseFrequency, AbsoluteDate date) {
        double rangeRate = calculateRangeRate(tracker, propagator, date);
        return calculateDoppler(rangeRate, baseFrequency);
    }

    /**
     * Calculates doppler shift based on range rate and transmission frequency.
     * 
     * @param rangeRate     the rate with which the distance between ground station
     *                      and satellite changes
     * @param baseFrequency the frequency we would normally use for transmission
     * @return the doppler in m/s
     */
    public static double calculateDoppler(double rangeRate, double baseFrequency) {
        double waveLength = (Constants.SPEED_OF_LIGHT + rangeRate) / baseFrequency;
        double actualFrequency = Constants.SPEED_OF_LIGHT / waveLength;
        return actualFrequency - baseFrequency;
    }

    /**
     * Calculates range rate between ground station and satellite.
     * 
     * @param tracker         the tracker, that knows about the satellite tle,
     *                        orbit, etc
     * @param targetSatellite satellite we want to transmit to
     * @param date            the point in time we want the range rate for
     * @return range rate in m/s, zero if we do not know the propagator
     */
    public static double calculateRangeRate(SatelliteTracker tracker, int targetSatellite,
        AbsoluteDate date) {
        TLEPropagator propagator = tracker.getPropagator(targetSatellite);
        return propagator == null ? 0 : calculateRangeRate(tracker, propagator, date);
    }

    /**
     * Calculates range rate between ground station and satellite.
     * 
     * @param tracker    the tracker, that knows about the satellite tle, orbit, etc
     * @param propagator the propagator that we'll use to calculate the position of
     *                   our satellite
     * @param date       the point in time we want the range rate for
     * @return range rate in m/s
     */
    public static double calculateRangeRate(SatelliteTracker tracker, Propagator propagator,
        AbsoluteDate date) {
        GroundStation station = new GroundStation(tracker.getFactory().groundStationFrame);
        return calculateRangeRate(station, propagator, date);
    }

    /**
     * Calculates range rate between ground station and satellite.
     * 
     * @param station    the ground station we want to use for the link
     * @param propagator the propagator that we'll use to calculate the position of
     *                   our satellite
     * @param date       the point in time we want the range rate for
     * @return range rate in m/s
     */
    private static double calculateRangeRate(GroundStation station, Propagator propagator,
        AbsoluteDate date) {
        Generator generator = new Generator();
        ObservableSatellite satellite = generator.addPropagator(propagator);
        RangeRate dummy = new RangeRate(station, date, Double.NaN, 0, 1, false, satellite);
        for (final ParameterDriver driver : dummy.getParametersDrivers()) {
            if (driver.getReferenceDate() == null)
                driver.setReferenceDate(date);
        }
        var relevant = new SpacecraftState[] { propagator.propagate(date) };
        return dummy.estimateWithoutDerivatives(0, 0, relevant).getEstimatedValue()[0];
    }

    /**
     * Utility method which converts spacecraft state to geodetic point and outputs
     * it to the console/the logs.
     * 
     * @param state SpacecraftState to be logged
     * @param color color of the point on the map
     */
    public static void logPoint(SpacecraftState state, String color) {
        logPoint(stateToPoint(state), color);
    }

    /**
     * Simple Utility Method to log the data to the console, this is formatted, so
     * it can be easily looked at using:
     * <a href="https://mobisoftinfotech.com/tools/plot-multiple-points-on-map/"> MI
     * Map Tools: GeoPlotter </a>
     * 
     * @param point the actual position on the globe
     * @param color the color this will have when looked at with the tool
     */
    public static void logPoint(GeodeticPoint point, String color) {
        DebugLogger.printLogString(FastMath.toDegrees(point.getLatitude()) + ","
            + FastMath.toDegrees(point.getLongitude()) + "," + color + ",circle,");
    }
}
