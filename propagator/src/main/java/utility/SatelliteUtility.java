/*
 * @(#)SatelliteUtility.java 1.1 2026/01/13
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
import org.orekit.estimation.measurements.generation.Generator;
import org.orekit.estimation.measurements.GroundStation;
import org.orekit.estimation.measurements.ObservableSatellite;
import org.orekit.estimation.measurements.RangeRate;
import org.orekit.propagation.analytical.tle.TLEPropagator;
import org.orekit.propagation.Propagator;
import org.orekit.propagation.SpacecraftState;
import org.orekit.time.AbsoluteDate;
import org.orekit.time.TimeScale;
import org.orekit.time.TimeScalesFactory;
import org.orekit.utils.Constants;
import org.orekit.utils.ParameterDriver;

import tracking.computation.SatelliteTracker;
import tracking.PropagatorFactory;
import utility.config.Config;
import utility.debug.DebugLogger;

/**
 * Collection of static helper methods related to satellite tracking and
 * radio-link calculations using the Orekit library.
 * <p>
 * This utility class provides methods for:
 * <ul>
 * <li>initializing Orekit data,</li>
 * <li>obtaining the current time as an {@link AbsoluteDate},</li>
 * <li>converting spacecraft states to geodetic positions,</li>
 * <li>computing range rate and Doppler shift between a satellite and a ground
 * station, and</li>
 * <li>logging satellite positions for visualization.</li>
 * </ul>
 * <p>
 * This class is not intended to be instantiated.
 * </p>
 * 
 * @version 1.1 13th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class SatelliteUtility {

    /**
     * Flag indicating whether Orekit has already been initialized. Ensures that the
     * data providers are only registered once.
     */
    private static boolean orekitInitialized = false;

    /**
     * Private constructor to prevent instantiation. All methods in this class are
     * static.
     */
    private SatelliteUtility() {}

    /**
     * Initializes the Orekit library by registering the directory that contains
     * Orekit space-data files.
     * <p>
     * This method is idempotent; subsequent calls after successful initialization
     * have no effect.
     * </p>
     *
     * @param orekitPath path to the Orekit data directory (e.g. containing Earth
     *                   orientation parameters, leap seconds, etc.)
     */
    public static void setupOrekit(String orekitPath) {
        if (orekitInitialized)
            return;
        File orekitData = new File(orekitPath);
        DataProvidersManager manager = DataContext.getDefault().getDataProvidersManager();
        manager.addProvider(new DirectoryCrawler(orekitData));
        orekitInitialized = true;
    }

    /**
     * Returns the current time as an {@link AbsoluteDate}.
     * <p>
     * The returned time is based on the system clock and adjusted by the configured
     * timing offset (if any), using the UTC time scale.
     * </p>
     *
     * @return the current point in time as an {@link AbsoluteDate}
     */
    public static AbsoluteDate now() {
        Instant timestep = Instant.now().plusSeconds(Config.get().getGsnSystem().getTimingOffset());
        TimeScale scale = TimeScalesFactory.getUTC();
        return new AbsoluteDate(timestep, scale);
    }

    /**
     * Converts a spacecraft state into a geodetic point on the Earth.
     * <p>
     * The satellite position is projected onto the WGS-84 Earth model at the epoch
     * of the provided state.
     * </p>
     *
     * @param state spacecraft state from which the position is extracted
     * @return the corresponding {@link GeodeticPoint} on the Earth
     */
    public static GeodeticPoint stateToPoint(SpacecraftState state) {
        return PropagatorFactory.createEarthModel()
            .transform(state.getPVCoordinates().getPosition(), state.getFrame(), state.getDate());
    }

    /**
     * Calculates the current Doppler shift for a satellite.
     * <p>
     * This is a convenience method that uses the current time ({@link #now()}).
     * </p>
     *
     * @param tracker         tracker providing access to satellite propagators
     * @param targetSatellite NORAD ID of the satellite
     * @param baseFrequency   nominal transmission frequency in Hz
     * @return Doppler shift in Hz
     */
    public static double calculateCurrentDoppler(SatelliteTracker tracker, int targetSatellite,
        double baseFrequency) {
        return calculateDoppler(tracker, targetSatellite, baseFrequency, now());
    }

    /**
     * Calculates the Doppler shift for a satellite at a specific time.
     *
     * @param tracker         tracker providing access to satellite propagators
     * @param targetSatellite NORAD ID of the satellite
     * @param baseFrequency   nominal transmission frequency in Hz
     * @param date            epoch for which the Doppler shift is computed
     * @return Doppler shift in Hz, or {@code 0} if no propagator is available
     */
    public static double calculateDoppler(SatelliteTracker tracker, int targetSatellite,
        double baseFrequency, AbsoluteDate date) {
        TLEPropagator propagator = tracker.getPropagator(targetSatellite);
        return propagator == null ? 0 : calculateDoppler(tracker, propagator, baseFrequency, date);
    }

    /**
     * Calculates the Doppler shift using a specific propagator.
     *
     * @param tracker       tracker providing access to the ground station
     * @param propagator    propagator used to compute the satellite state
     * @param baseFrequency nominal transmission frequency in Hz
     * @param date          epoch for which the Doppler shift is computed
     * @return Doppler shift in Hz
     */
    public static double calculateDoppler(SatelliteTracker tracker, Propagator propagator,
        double baseFrequency, AbsoluteDate date) {
        double rangeRate = calculateRangeRate(tracker, propagator, date);
        return calculateDoppler(rangeRate, baseFrequency);
    }

    /**
     * Calculates the Doppler shift from a range rate and transmission frequency.
     * <p>
     * A positive range rate indicates increasing distance between ground station
     * and satellite.
     * </p>
     *
     * @param rangeRate     rate of change of distance in m/s
     * @param baseFrequency nominal transmission frequency in Hz
     * @return Doppler shift in Hz
     */
    public static double calculateDoppler(double rangeRate, double baseFrequency) {
        double waveLength = (Constants.SPEED_OF_LIGHT + rangeRate) / baseFrequency;
        double actualFrequency = Constants.SPEED_OF_LIGHT / waveLength;
        return actualFrequency - baseFrequency;
    }

    /**
     * Calculates the range rate between the ground station and a satellite.
     *
     * @param tracker         tracker providing access to satellite propagators
     * @param targetSatellite NORAD ID of the satellite
     * @param date            epoch for which the range rate is computed
     * @return range rate in m/s, or {@code 0} if no propagator is available
     */
    public static double calculateRangeRate(SatelliteTracker tracker, int targetSatellite,
        AbsoluteDate date) {
        TLEPropagator propagator = tracker.getPropagator(targetSatellite);
        return propagator == null ? 0 : calculateRangeRate(tracker, propagator, date);
    }

    /**
     * Calculates the range rate between the ground station and a satellite.
     *
     * @param tracker    tracker providing access to the ground station
     * @param propagator propagator used to compute the satellite state
     * @param date       epoch for which the range rate is computed
     * @return range rate in m/s
     */
    public static double calculateRangeRate(SatelliteTracker tracker, Propagator propagator,
        AbsoluteDate date) {
        GroundStation station = new GroundStation(tracker.getFactory().getGroundStationFrame());
        return calculateRangeRate(station, propagator, date);
    }

    /**
     * Calculates the range rate between a ground station and a satellite.
     *
     * @param station    ground station used for the link
     * @param propagator propagator used to compute the satellite state
     * @param date       epoch for which the range rate is computed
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
     * Logs the geodetic position of a spacecraft state.
     *
     * @param state spacecraft state to be logged
     * @param color display color identifier used by the visualization tool
     */
    public static void logPoint(SpacecraftState state, String color) {
        logPoint(stateToPoint(state), color);
    }

    /**
     * Logs a geodetic point to the console in a format compatible with online
     * map-plotting tools such as
     * <a href="https://mobisoftinfotech.com/tools/plot-multiple-points-on-map/"> MI
     * Map Tools: GeoPlotter</a>.
     *
     * @param point geodetic location to be logged
     * @param color display color identifier used by the visualization tool
     */
    public static void logPoint(GeodeticPoint point, String color) {
        DebugLogger.printLogString(FastMath.toDegrees(point.getLatitude()) + ","
            + FastMath.toDegrees(point.getLongitude()) + "," + color + ",circle,");
    }
}
