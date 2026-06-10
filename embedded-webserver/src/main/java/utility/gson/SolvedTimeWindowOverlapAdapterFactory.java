/*
 * @(#)SolvedTimeWindowOverlapAdapterFactory.java 1.0 2026/01/13
 * 
 * Copyright (C) 2026 Zentrum für Telematik e.V.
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

import java.io.IOException;

import com.google.gson.*;
import com.google.gson.reflect.TypeToken;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonWriter;

import scheduling.SolvedTimeWindowOverlap;

/**
 * A {@link TypeAdapterFactory} that customizes JSON serialization for
 * {@link SolvedTimeWindowOverlap} objects.
 *
 * <p>This factory intercepts GSON's default serialization process and injects
 * a custom transformation for the {@code availableSolutions} map inside
 * {@link SolvedTimeWindowOverlap}. Since GSON cannot serialize complex objects
 * as JSON map keys in a meaningful way, this adapter replaces each map key
 * (a {@code SessionDataExtractable} instance) with its {@code getName()}
 * string representation.</p>
 *
 * <p>All other fields of {@link SolvedTimeWindowOverlap} are serialized using
 * GSON's default adapter. Deserialization remains unchanged.</p>
 * 
 * @version 1.0 13 Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class SolvedTimeWindowOverlapAdapterFactory implements TypeAdapterFactory {

    /**
     * Creates a custom {@link TypeAdapter} for {@link SolvedTimeWindowOverlap}
     * if the requested type matches. Otherwise, returns {@code null} so GSON
     * falls back to its default behavior.
     *
     * @param gson the GSON instance requesting the adapter
     * @param type the type token representing the target type
     * @param <T>  the generic type being serialized or deserialized
     * @return a custom adapter for {@link SolvedTimeWindowOverlap}, or {@code null}
     *         if the type does not match
     */
    @Override
    public <T> TypeAdapter<T> create(Gson gson, TypeToken<T> type) {
        // Only handle SolvedTimeWindowOverlap or its subclasses
        if (!SolvedTimeWindowOverlap.class.isAssignableFrom(type.getRawType())) {
            return null;
        }

        // Delegate handles default serialization/deserialization
        TypeAdapter<T> delegate = gson.getDelegateAdapter(this, type);
        TypeAdapter<JsonElement> elementAdapter = gson.getAdapter(JsonElement.class);

        return new TypeAdapter<T>() {

            /**
             * Serializes a {@link SolvedTimeWindowOverlap} instance into JSON.
             *
             * <p>The method first delegates to GSON's default serialization to
             * produce a JSON tree. It then replaces the {@code availableSolutions}
             * map with a version where each key is converted to the session name
             * (via {@code getName()}) instead of serializing the full object.</p>
             *
             * @param out   the JSON writer
             * @param value the object to serialize
             * @throws IOException if writing fails
             */
            @Override
            public void write(JsonWriter out, T value) throws IOException {
                // Default serialization
                JsonElement tree = delegate.toJsonTree(value);

                if (tree.isJsonObject()) {
                    JsonObject jsonObject = tree.getAsJsonObject();
                    SolvedTimeWindowOverlap src = (SolvedTimeWindowOverlap) value;

                    // Custom serialization for availableSolutions
                    if (src.getAvailableSolutions() != null) {
                        JsonObject solutionsJson = new JsonObject();

                        src.getAvailableSolutions().forEach((k, v) -> {
                            // Replace object key with its name
                            solutionsJson.add(k.getName(), gson.toJsonTree(v));
                        });

                        jsonObject.add("available_solutions", solutionsJson);
                    }
                }

                // Write modified JSON tree
                elementAdapter.write(out, tree);
            }

            /**
             * Deserializes JSON into a {@link SolvedTimeWindowOverlap} instance.
             *
             * <p>Deserialization is delegated entirely to GSON's default adapter.
             * The custom key transformation is not reversed automatically.</p>
             *
             * @param in the JSON reader
             * @return the deserialized object
             * @throws IOException if reading fails
             */
            @Override
            public T read(JsonReader in) throws IOException {
                return delegate.read(in);
            }
        };
    }
}
