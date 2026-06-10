/*
 * @(#)SessionSerializer.java 1.1 2026/01/21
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

import com.google.gson.JsonElement;
import com.google.gson.JsonSerializationContext;
import com.google.gson.JsonSerializer;

import data.session.SessionDataExtractable;

/**
 * Custom Gson serializer for objects implementing
 * {@link SessionDataExtractable}.
 * <p>
 * This serializer provides a consistent serialization strategy for session
 * objects by delegating to their {@code extractData()} method. This allows
 * complex session objects to control their own JSON representation by providing
 * a simplified data transfer object (DTO).
 * <p>
 * The serializer is typically registered with a Gson instance using:
 * 
 * <pre>
 * new GsonBuilder()
 *     .registerTypeAdapter(SessionDataExtractable.class, new SessionSerializer())
 *     .create();
 * </pre>
 * <p>
 * This approach provides several benefits:
 * <ul>
 * <li>Separates internal object structure from serialized representation</li>
 * <li>Allows exclusion of transient or sensitive data from JSON output</li>
 * <li>Enables consistent serialization across different session
 * implementations</li>
 * <li>Simplifies testing and version compatibility of serialized data</li>
 * </ul>
 *
 * @see SessionDataExtractable
 * @see SessionDataExtractable#extractData()
 * @see com.google.gson.JsonSerializer
 * 
 * @version 1.1 21st Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class SessionSerializer implements JsonSerializer<SessionDataExtractable> {
    /**
     * Serializes a session object by delegating to its {@code extractData()} method
     * and serializing the returned data object.
     * <p>
     * This two-step approach allows session objects to provide a clean data
     * representation for JSON serialization without exposing internal
     * implementation details, transient state, or circular references.
     * <p>
     * The method first calls {@link SessionDataExtractable#extractData()} to obtain
     * a simplified data object, then uses the provided context to recursively
     * serialize that object according to Gson's standard serialization rules.
     *
     * @param src       the session object to serialize; must not be {@code null}
     * @param typeOfSrc the specific runtime type of the source object (may be a
     *                  subtype of {@link SessionDataExtractable}); used by Gson for
     *                  type resolution but not utilized in this implementation
     * @param context   the Gson serialization context for recursive serialization
     *                  of the extracted data object; must not be {@code null}
     * @return a {@link JsonElement} representing the serialized session data; never
     *         {@code null}
     * @throws JsonParseException if the extracted data cannot be serialized (rare,
     *                            typically indicates circular references or
     *                            unsupported types in the data object)
     */
    @Override
    public JsonElement serialize(SessionDataExtractable src, Type typeOfSrc,
        JsonSerializationContext context) {
        return context.serialize(src.extractData());
    }
}
