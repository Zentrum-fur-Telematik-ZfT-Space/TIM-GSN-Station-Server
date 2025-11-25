/*
 * @(#)WebRequestUtility.java 1.0 2025/11/19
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

import java.io.IOException;
import java.lang.reflect.Field;
import java.net.ConnectException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.orekit.propagation.analytical.tle.TLE;

import com.google.gson.FieldNamingPolicy;
import com.google.gson.FieldNamingStrategy;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;

import utility.debug.DebugLogger;
import utility.gson.TLEDeserializer;

/**
 * Utility methods for HTTP requests and JSON (Gson) handling.
 *
 * @version 1.0 19 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class WebRequestUtility {

    private WebRequestUtility() {}

    /**
     * Field naming strategy used for JSON serialization/deserialization.
     * <p>
     * Starts from {@link FieldNamingPolicy#LOWER_CASE_WITH_UNDERSCORES}, then
     * replaces occurrences of {@code "id"} (including {@code "_id"} and
     * {@code "_i_d"}) with {@code "ID"} and removes a leading underscore if
     * present.
     */
    public static class ResolveName implements FieldNamingStrategy {
        @Override
        public String translateName(Field field) {
            // this project uses lowerCamelCase, while the webserver uses snake_case
            String adjusted = FieldNamingPolicy.LOWER_CASE_WITH_UNDERSCORES.translateName(field);
            adjusted = adjusted.replace("_id", "ID");
            adjusted = adjusted.replace("_i_d", "ID");
            adjusted = adjusted.replace("id", "ID");
            if (adjusted.startsWith("_"))
                return adjusted.substring(1);
            else
                return adjusted;
        }
    }

    /**
     * Sends an HTTP request to the given URL and parses the JSON response into the
     * requested type.
     *
     * @param url      target URL
     * @param classOfT type to deserialize into
     * @param <T>      result type
     * @return deserialized response body
     * @throws ConnectException    if the request fails or returns a non-2xx status
     * @throws JsonSyntaxException if the response body is not valid JSON for
     *                             {@code classOfT}
     */
    public static <T> T loadFromURL(String url, Class<T> classOfT)
        throws ConnectException, JsonSyntaxException {
        String responseBody = "";
        try {
            HttpRequest request = HttpRequest.newBuilder()
                .uri(new URI(url))
                .build();

            try (HttpClient httpClient = HttpClient.newHttpClient()) {
                // execute the request
                HttpResponse<String> response = httpClient.send(request,
                    HttpResponse.BodyHandlers.ofString());

                // convert the json data via gson to the requested Type
                Gson gson = createDefaultGson();

                responseBody = response.body();
                boolean responseSuccess = 200 <= response.statusCode()
                    && response.statusCode() < 300;
                if (!responseSuccess)
                    throw new ConnectException("Error when connecting to \"" + url + "\"");
                return gson.fromJson(responseBody, classOfT);
            }
        }
        catch (JsonSyntaxException jsonSyntaxException) {
            throw new JsonSyntaxException(
                "The provided JSON from \"" + url + "\" wasn't valid: " + responseBody);
        }
        catch (URISyntaxException | IOException | InterruptedException e) {
            throw new ConnectException("Couldn't connect to \"" + url + "\"");
        }
    }

    /**
     * Creates a Gson instance configured with the project's default settings:
     * custom field naming and TLE deserialization.
     *
     * @return configured Gson instance
     */
    public static Gson createDefaultGson() {
        return new GsonBuilder()
            .setFieldNamingStrategy(new ResolveName())
            .registerTypeAdapter(TLE.class, new TLEDeserializer())
            .create();
    }

    /**
     * Resolves {@code target} against {@code serverRoot}, logging an error and
     * returning an empty string if the URL is invalid.
     *
     * @param serverRoot base URL
     * @param target     path or relative target
     * @return resolved URL string, or {@code ""} on error
     */
    public static String resolveURLTrustMeBro(String serverRoot, String target) {
        try {
            return resolveURL(serverRoot, target);
        }
        catch (URISyntaxException e) {
            DebugLogger
                .printErrorString("Never trust no one, not even the ResolveURLTrustMeBro Method");
            e.printStackTrace();
            return "";
        }
    }

    public static boolean urlEqual(String url1, String url2) {
        if (!url1.endsWith("/"))
            url1 += "/";
        if (!url2.endsWith("/"))
            url2 += "/";
        try {
            return new URI(url1).equals(new URI(url2));
        }
        catch (URISyntaxException e) {
            return url1.equals(url2);
        }
    }

    public static String resolveURL(String serverRoot, String target) throws URISyntaxException {
        return new URI(serverRoot).resolve(target).toString();
    }

    public static String resolveURL(String serverRoot, String target, String append)
        throws URISyntaxException {
        return resolveURL(serverRoot, resolveURL(target, append));
    }
}
