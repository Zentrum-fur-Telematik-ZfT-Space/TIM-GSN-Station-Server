/*
 * @(#)AntennaPointing.java 1.1 2026/01/13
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

import org.orekit.time.AbsoluteDate;

/**
 * Class simply holding data about the ground station's antenna pointing while
 * providing:
 * 1. private, final field for each piece of data, 
 * 2. getter for each field,
 * 3. public constructor with a corresponding argument for each field,
 * 4. equals method that returns true for objects of the same class when all fields
 *    match
 * 5. hashCode method that returns the same value when all fields match and
 * 6. toString method that includes the name of the class and the name of each
 *    field and its corresponding value.
 * 
 * @version 1.1 13th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public record AntennaPointing(double azimuth, double elevation, AbsoluteDate date) {
}
