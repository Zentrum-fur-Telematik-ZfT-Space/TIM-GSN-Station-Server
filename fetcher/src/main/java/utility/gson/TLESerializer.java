/*
 * @(#)TLESerializer.java 1.1 2026/01/21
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

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializationContext;
import com.google.gson.JsonSerializer;

/**
 * Custom Gson serializer for Two-Line Element (TLE) orbital data.
 * <p>
 * Converts TLE objects into a compact JSON string representation containing
 * both lines of TLE data separated by a newline character. This format is
 * compatible with the standard TLE text format and can be deserialized using
 * {@link TLEDeserializer}.
 * <p>
 * The serialized output contains only the two TLE data lines (Line 1 and Line
 * 2) without the optional satellite name, producing a two-line format that can
 * be parsed by standard TLE libraries and tools.
 * <p>
 * Example serialized output:
 * 
 * <pre>
 * "1 25544U 98067A   08264.51782528 -.00002182  00000-0 -11606-4 0  2927\n2 25544  51.6416 247.4627 0006703 130.5360 325.0288 15.72125391563537"
 * </pre>
 * <p>
 * The serializer is typically registered with a Gson instance using:
 * 
 * <pre>
 * new GsonBuilder()
 *     .registerTypeAdapter(TLE.class, new TLESerializer())
 *     .create();
 * </pre>
 *
 * @see TLE
 * @see TLE#getLine1()
 * @see TLE#getLine2()
 * @see TLEDeserializer
 * @see com.google.gson.JsonSerializer
 * 
 * @version 1.1 21st Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class TLESerializer implements JsonSerializer<TLE> {
    /**
     * Serializes a TLE object into a JSON string containing both TLE lines
     * separated by a newline character.
     * <p>
     * The resulting JSON primitive contains Line 1 and Line 2 of the TLE data in
     * standard NORAD/Space-Track format, concatenated with a newline ({@code \n})
     * separator. This produces a two-line format suitable for storage,
     * transmission, and parsing by standard TLE tools.
     * <p>
     * The satellite name is not included in the output; only the two data lines are
     * serialized. This matches the minimal TLE format accepted by most orbital
     * propagation libraries.
     *
     * @param tle     the TLE object to serialize; must not be {@code null}
     * @param type    the specific runtime type of the source object (typically
     *                {@code TLE.class}); not used in this implementation
     * @param context the Gson serialization context for recursive serialization;
     *                not used in this implementation as TLE serialization is
     *                non-recursive
     * @return a {@link JsonPrimitive} containing the concatenated TLE lines
     *         separated by a newline character ({@code \n}); never {@code null}
     * @throws NullPointerException if {@code tle} is {@code null}, or if
     *                              {@code getLine1()} or {@code getLine2()} return
     *                              {@code null}
     */
    @Override
    public JsonElement serialize(TLE tle, Type type, JsonSerializationContext context) {
        return new JsonPrimitive(tle.getLine1() + "\n" + tle.getLine2());
    }
}
