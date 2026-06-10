/*
 * @(#)AbsoluteDateSerializer.java 1.0 2025/11/17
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

import org.orekit.time.AbsoluteDate;
import org.orekit.time.TimeScalesFactory;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializationContext;
import com.google.gson.JsonSerializer;

/**
 * Converts Orekit's AbsoluteDate into JSON.
 *
 * @version 1.0 17 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class AbsoluteDateSerializer implements JsonSerializer<AbsoluteDate> {

    /** Makes use of default, implicit constructor. */

    /**
     * Defines how to serialize Orekit's AbsoluteDate to gson's Json convertable
     * JsonPrimitive class. At the end, there will be an ISO 8601 string restricted
     * date and time in UTC. It includes timezone information recognizable by the
     * 'Z'.
     * 
     * @param absoluteDate             date and time
     * @param type                     actual type of the source object (not used)
     * @param jsonSerializationContext context for serialization (not used)
     * @return a JsonPrimitive just containing a string
     */
    @Override
    public JsonElement serialize(AbsoluteDate absoluteDate, Type type,
        JsonSerializationContext jsonSerializationContext) {
        return new JsonPrimitive(absoluteDate.toStringRfc3339(TimeScalesFactory.getUTC()));
    }
}
