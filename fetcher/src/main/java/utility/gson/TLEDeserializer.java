/*
 * @(#)TLEDeserializer.java 1.0 2025/11/19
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
 * Class defining how TLEs are JSON deserialized.
 *
 * @version 1.0 19 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class TLEDeserializer implements JsonDeserializer<TLE> {

    /**
     * Parses a JSON string with TLE lines into a TLE. Returns {@code null}
     * and logs an error if parsing fails.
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
