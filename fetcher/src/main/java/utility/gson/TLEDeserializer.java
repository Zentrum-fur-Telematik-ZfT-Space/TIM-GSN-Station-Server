/*
 * @(#)TLEDeserializer.java 1.1 2026/01/21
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
package utility.gson;

import java.lang.reflect.Type;

import org.orekit.propagation.analytical.tle.TLE;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;

import utility.debug.DebugLogger;

/**
 * Custom Gson deserializer for Two-Line Element (TLE) orbital data.
 * <p>
 * Parses JSON strings containing TLE data in standard two-line or three-line
 * format (with optional satellite name line). TLE data is used to describe
 * satellite orbits using Simplified General Perturbations (SGP) models and is
 * commonly distributed in a standardized text format defined by
 * NORAD/Space-Track.
 * <p>
 * Supported formats:
 * <ul>
 * <li>Two-line format: Line 1 and Line 2 of TLE data only</li>
 * <li>Three-line format: Satellite name followed by Line 1 and Line 2</li>
 * </ul>
 * <p>
 * Example TLE format:
 * 
 * <pre>
 * ISS (ZARYA)
 * 1 25544U 98067A   08264.51782528 -.00002182  00000-0 -11606-4 0  2927
 * 2 25544  51.6416 247.4627 0006703 130.5360 325.0288 15.72125391563537
 * </pre>
 * <p>
 * The deserializer is typically registered with a Gson instance using:
 * 
 * <pre>
 * new GsonBuilder()
 *     .registerTypeAdapter(TLE.class, new TLEDeserializer())
 *     .create();
 * </pre>
 *
 * @see TLE
 * @see com.google.gson.JsonDeserializer
 * 
 * @version 1.1 21st Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class TLEDeserializer implements JsonDeserializer<TLE> {
    /**
     * Deserializes a JSON string containing TLE data into a {@link TLE} object.
     * <p>
     * The input string is split by newline characters ({@code \r}, {@code \n}, or
     * {@code \r\n}) and parsed according to the number of resulting lines:
     * <ul>
     * <li>2 lines: Treated as TLE Line 1 and Line 2 directly</li>
     * <li>3 lines: First line is discarded (assumed to be satellite name), lines 2
     * and 3 are parsed as TLE Line 1 and Line 2</li>
     * <li>Other line counts: Parsing fails and {@code null} is returned</li>
     * </ul>
     * <p>
     * If parsing fails due to invalid format, malformed TLE data, or an unexpected
     * number of lines, error messages are logged via {@link DebugLogger} and
     * {@code null} is returned. The method does not throw exceptions for invalid
     * TLE data to allow graceful error handling during batch deserialization.
     *
     * @param jsonElement                the JSON element containing the TLE string
     *                                   data; must be a JSON primitive string
     * @param type                       the type of object to deserialize to
     *                                   (typically {@code TLE.class}); not used in
     *                                   this implementation
     * @param jsonDeserializationContext the Gson deserialization context for
     *                                   recursive deserialization; not used in this
     *                                   implementation
     * @return a parsed {@link TLE} object if successful, or {@code null} if parsing
     *         fails due to invalid format, wrong number of lines, or malformed TLE
     *         data
     * @throws JsonParseException    if the JSON element is not a string primitive
     *                               (e.g., if it's an object, array, or other
     *                               non-string type)
     * @throws IllegalStateException if the JSON element is not a valid JSON
     *                               primitive
     */
    @Override
    public TLE deserialize(JsonElement jsonElement, Type type,
        JsonDeserializationContext jsonDeserializationContext)
        throws JsonParseException {
        String combined = jsonElement.getAsJsonPrimitive().getAsString();
        String[] split = combined.split("(\r|\n|\r\n)");
        try {
            if (split.length == 2)
                return new TLE(split[0], split[1]);
            if (split.length == 3)
                return new TLE(split[1], split[2]);
        }
        catch (Exception e) {
            DebugLogger.printErrorString("Malformed TLE");
            DebugLogger.printErrorString(e.toString());
        }
        return null;
    }
}
