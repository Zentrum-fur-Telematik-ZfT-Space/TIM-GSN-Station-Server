/*
 * @(#)SpacecraftStateSerializer.java 1.0 2025/11/17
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

import org.hipparchus.util.FastMath;

import org.orekit.bodies.GeodeticPoint;
import org.orekit.propagation.SpacecraftState;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializationContext;
import com.google.gson.JsonSerializer;

import java.lang.reflect.Type;

import utility.SatelliteUtility;

/**
 * Converts Orekit's SpacecraftState into JSON.
 *
 * @version 1.0 17 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class SpacecraftStateSerializer implements JsonSerializer<SpacecraftState> {

    /** Makes use of default, implicit constructor. */

    /**
     * Defines how to serialize Orekit's SpcecraftState to gson's Json convertable
     * JsonElement class. At the end, there will be an object containing number
     * members and a string.
     * 
     * @param spacecraftState          state of the satellite in question
     * @param type                     actual type of the source object (not used)
     * @param jsonSerializationContext context for serialization (not used)
     * @return a JsonElement with the satellite's position in terrestrial reference
     *         frame plus its corresponding point in time
     */
    @Override
    public JsonElement serialize(SpacecraftState spacecraftState, Type type,
        JsonSerializationContext context) {
        GeodeticPoint point = SatelliteUtility.stateToPoint(spacecraftState);

        JsonObject object = new JsonObject();
        object.add("latitude", new JsonPrimitive(FastMath.toDegrees(point.getLatitude())));
        object.add("longitude", new JsonPrimitive(FastMath.toDegrees(point.getLongitude())));
        object.add("altitude", new JsonPrimitive(point.getAltitude()));
        object.add("date",
            new AbsoluteDateSerializer().serialize(spacecraftState.getDate(), type, context));
        return object;
    }
}
