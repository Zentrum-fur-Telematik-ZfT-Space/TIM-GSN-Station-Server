/*
 * @(#)OrekitUtility.java 1.1 2026/01/21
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

import org.orekit.data.DataContext;
import org.orekit.data.DataProvidersManager;
import org.orekit.data.DirectoryCrawler;

/**
 * Utility class for initializing and configuring the Orekit astrodynamics
 * library.
 * <p>
 * Orekit is a space dynamics library that requires auxiliary data files (such
 * as Earth Orientation Parameters, leap seconds, UTC-TAI history, and
 * geopotential models) to perform accurate orbital calculations. This utility
 * handles the configuration of Orekit's data providers to load these essential
 * files from the file system.
 * <p>
 * The Orekit data files are typically obtained from the official Orekit data
 * archive available at <a href="https://gitlab.orekit.org/orekit/orekit-data">
 * https://gitlab.orekit.org/orekit/orekit-data</a>.
 * <p>
 * This class cannot be instantiated and all methods are static.
 *
 * @see org.orekit.data.DataProvidersManager
 * @see org.orekit.data.DirectoryCrawler
 * @see org.orekit.data.DataContext
 * 
 * @version 1.1 21st Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class OrekitUtility {
    /**
     * Private constructor to prevent instantiation of this utility class.
     * 
     * @throws AssertionError always, to prevent instantiation even via reflection
     */
    private OrekitUtility() { throw new AssertionError("Utility class cannot be instantiated"); }

    /**
     * Initializes Orekit with the required auxiliary data files from a specified
     * directory.
     * <p>
     * Configures Orekit's default data context to load necessary data files (such
     * as Earth Orientation Parameters, UTC-TAI history, leap seconds, and planetary
     * ephemerides) from the specified directory path. The directory is crawled
     * recursively to locate all supported data files in standard Orekit formats.
     * <p>
     * This method registers a {@link DirectoryCrawler} with the default
     * {@link DataProvidersManager}, which will search the specified directory and
     * all subdirectories for compatible data files. Multiple data providers can be
     * added by calling this method multiple times with different paths.
     * <p>
     * <strong>Important:</strong> This method must be called before performing any
     * Orekit calculations that require time-dependent or Earth-related data, such
     * as:
     * <ul>
     * <li>Orbit propagation with atmospheric drag or solar radiation pressure</li>
     * <li>Coordinate frame transformations (GCRF, ITRF, TOD, etc.)</li>
     * <li>Ground station visibility and access calculations</li>
     * <li>Doppler shift and range rate computations</li>
     * <li>Eclipse detection and solar/lunar position calculations</li>
     * </ul>
     * <p>
     * If called multiple times, each call adds an additional data provider to the
     * manager's search path without removing previously registered providers.
     *
     * @param orekitPath the file system path to the directory containing Orekit
     *                   data files; must point to an accessible directory. The path
     *                   can be absolute or relative to the current working
     *                   directory. Must not be {@code null}.
     * @throws org.orekit.errors.OrekitException if the data directory cannot be
     *                                           accessed, is not a valid directory,
     *                                           or if required data files are
     *                                           missing or malformed when first
     *                                           accessed
     * @throws NullPointerException              if {@code orekitPath} is
     *                                           {@code null}
     * @throws IllegalArgumentException          if the path does not point to a
     *                                           directory (thrown by
     *                                           {@link DirectoryCrawler}
     *                                           constructor)
     * @see DataProvidersManager#addProvider(org.orekit.data.DataProvider)
     * @see DirectoryCrawler
     * @see DataContext#getDefault()
     */
    public static void setup(String orekitPath) {
        File orekitData = new File(orekitPath);
        DataProvidersManager manager = DataContext.getDefault().getDataProvidersManager();
        manager.addProvider(new DirectoryCrawler(orekitData));
    }
}
