/*
 * @(#)GeodeticPointSerializer.java 1.0 2025/11/17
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

import org.hipparchus.util.FastMath;

import org.orekit.bodies.GeodeticPoint;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializationContext;
import com.google.gson.JsonSerializer;

/**
 * Converts Orekit's GeodeticPoint into JSON.
 *
 * @version 1.0 17 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class GeodeticPointSerializer implements JsonSerializer<GeodeticPoint> {

    /** Makes use of default, implicit constructor. */

    /**
     * Defines how to serialize Orekit's GeodeticPoint to gson's Json convertable
     * JsonElement class. At the end, there will be an object containing floating
     * point number members.
     * 
     * @param point                    point on Earth defined by latitude -
     *                                 longitude - altitude
     * @param type                     actual type of the source object (not used)
     * @param jsonSerializationContext context for serialization (not used)
     * @return a JsonElement comprising latitude (deg), longitude (deg) and altitude
     *         (m)
     */
    @Override
    public JsonElement serialize(GeodeticPoint point, Type type,
        JsonSerializationContext jsonSerializationContext) {
        JsonObject object = new JsonObject();
        object.add("latitude", new JsonPrimitive(FastMath.toDegrees(point.getLatitude())));
        object.add("longitude", new JsonPrimitive(FastMath.toDegrees(point.getLongitude())));
        object.add("altitude", new JsonPrimitive(point.getAltitude()));
        return object;
    }
}
