/*
 * @(#)WebRequestUtility.java 1.1 2026/01/21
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
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.URI;
import java.net.URISyntaxException;

import org.orekit.propagation.analytical.tle.TLE;

import com.google.gson.FieldNamingPolicy;
import com.google.gson.FieldNamingStrategy;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;

import utility.debug.DebugLogger;
import utility.gson.TLEDeserializer;

/**
 * Utility class for HTTP requests and JSON processing with custom field naming
 * conventions.
 * <p>
 * Provides methods for:
 * <ul>
 * <li>Making HTTP GET requests and deserializing JSON responses</li>
 * <li>Creating configured Gson instances with custom naming strategies</li>
 * <li>Resolving and comparing URLs with proper URI semantics</li>
 * </ul>
 * <p>
 * This class uses a custom field naming strategy to bridge the gap between
 * Java's lowerCamelCase convention and the server's snake_case convention, with
 * special handling for ID fields to match server expectations.
 * <p>
 * This class cannot be instantiated and all methods are static.
 *
 * @version 1.1 21st Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class WebRequestUtility {

    /**
     * Private constructor to prevent instantiation of this utility class.
     * 
     * @throws AssertionError always, to prevent instantiation even via reflection
     */
    private WebRequestUtility() {
        throw new AssertionError("Utility class cannot be instantiated");
    }

    /**
     * Field naming strategy for JSON serialization and deserialization.
     * <p>
     * Converts Java field names from lowerCamelCase to snake_case for server
     * compatibility, with special handling for identifier fields. The
     * transformation process:
     * <ol>
     * <li>Applies {@link FieldNamingPolicy#LOWER_CASE_WITH_UNDERSCORES} to convert
     * camelCase to snake_case (e.g., {@code myFieldName} →
     * {@code my_field_name})</li>
     * <li>Replaces all occurrences of {@code "_id"}, {@code "_i_d"}, and
     * {@code "id"} patterns with {@code "ID"} (case-sensitive)</li>
     * <li>Removes a leading underscore if present (cleanup from step 2)</li>
     * </ol>
     * <p>
     * Transformation examples:
     * <ul>
     * <li>{@code userId} → {@code userID}</li>
     * <li>{@code hardwareId} → {@code hardwareID}</li>
     * <li>{@code sessionId} → {@code sessionID}</li>
     * <li>{@code myFieldName} → {@code my_field_name}</li>
     * <li>{@code apiEndpoint} → {@code api_endpoint}</li>
     * </ul>
     * <p>
     * <strong>Note:</strong> The replacement order matters. Since "id" replacement
     * occurs last, standalone "id" fields will be transformed to "ID", while "id"
     * within compound words is already handled by the "_id" replacement.
     *
     * @see FieldNamingPolicy#LOWER_CASE_WITH_UNDERSCORES
     * @see #createDefaultGson()
     */
    public static class ResolveName implements FieldNamingStrategy {

        /**
         * Translates a Java field name to the server's naming convention.
         * <p>
         * Applies the transformation rules defined in the class documentation to
         * convert from Java's lowerCamelCase to the server's snake_case with special ID
         * handling.
         *
         * @param field the field to translate; must not be {@code null}
         * @return the translated field name in snake_case with ID special handling;
         *         never {@code null} or empty
         */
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
     * Sends an HTTP GET request to the specified URL and deserializes the JSON
     * response into the requested type.
     * <p>
     * Uses the default Gson configuration (obtained via
     * {@link #createDefaultGson()}) with custom field naming strategy and TLE
     * deserialization support. The request uses the default {@link HttpClient} with
     * no custom timeouts or headers.
     * <p>
     * Only successful responses (HTTP status codes 200-299) are processed and
     * deserialized. Any other status code (including redirects, client errors, and
     * server errors) results in a {@link ConnectException}.
     * <p>
     * <strong>Thread Safety:</strong> This method creates a new HttpClient for each
     * request. For high-frequency requests, consider creating a shared HttpClient
     * instance instead.
     *
     * @param <T>      the type to deserialize the response into
     * @param url      the target URL to request; must be a valid HTTP or HTTPS URL
     * @param classOfT the class object representing the type {@code T} to
     *                 deserialize into; must not be {@code null}
     * @return the deserialized response body as an instance of type {@code T};
     *         never {@code null} if the method completes successfully
     * @throws ConnectException     if the request fails due to network issues,
     *                              timeouts, interruption, or if the server returns
     *                              a non-2xx status code. The exception message
     *                              includes the target URL.
     * @throws JsonSyntaxException  if the response body cannot be parsed as valid
     *                              JSON for the specified type. The exception
     *                              message includes both the URL and the response
     *                              body for debugging.
     * @throws NullPointerException if {@code url} or {@code classOfT} is
     *                              {@code null}
     * @see #createDefaultGson()
     * @see HttpClient#send(HttpRequest, HttpResponse.BodyHandler)
     */
    public static <T> T loadFromURL(String url, Class<T> classOfT)
        throws ConnectException, JsonSyntaxException {
        String responseBody = "";
        try {
            HttpRequest request = HttpRequest.newBuilder()
                .uri(new URI(url))
                .build();

            try (HttpClient httpClient = HttpClient.newHttpClient()) {
                HttpResponse<String> response = httpClient.send(request,
                    HttpResponse.BodyHandlers.ofString());
                responseBody = response.body();

                boolean responseSuccess = 200 <= response.statusCode()
                    && response.statusCode() < 300;
                if (!responseSuccess) {
                    throw new ConnectException("Error when connecting to \"" + url + "\"");
                }

                Gson gson = createDefaultGson();
                return gson.fromJson(responseBody, classOfT);
            }
        }
        catch (JsonSyntaxException jsonSyntaxException) {
            throw new JsonSyntaxException(
                "The provided JSON from \"" + url + "\" wasn't valid: " + responseBody);
        }
        catch (URISyntaxException | IOException | InterruptedException e) {
            DebugLogger
                .printErrorString("Error occurred while sending a request to \"" + url + "\"");
            DebugLogger.printErrorString("Error is: " + e);
            throw new ConnectException("Couldn't connect to \"" + url + "\"");
        }
    }

    /**
     * Creates a Gson instance configured with the project's default settings.
     * <p>
     * The returned Gson instance includes:
     * <ul>
     * <li>Custom field naming strategy ({@link ResolveName}) for automatic
     * lowerCamelCase to snake_case conversion with ID handling</li>
     * <li>Custom TLE deserializer ({@link TLEDeserializer}) for parsing Two-Line
     * Element orbital data from JSON strings</li>
     * </ul>
     * <p>
     * This configuration should be used consistently throughout the project to
     * ensure compatible JSON serialization and deserialization with the server API.
     * <p>
     * <strong>Note:</strong> This method creates a new Gson instance on each call.
     * For performance-critical code that makes frequent
     * serialization/deserialization calls, consider caching the returned instance.
     *
     * @return a newly configured Gson instance ready for use; never {@code null}
     * @see ResolveName
     * @see TLEDeserializer
     * @see GsonBuilder
     */
    public static Gson createDefaultGson() {
        return new GsonBuilder()
            .setFieldNamingStrategy(new ResolveName())
            .registerTypeAdapter(TLE.class, new TLEDeserializer())
            .create();
    }

    /**
     * Resolves a target path against a base URL, suppressing exceptions and
     * returning an empty string on error.
     * <p>
     * This is a convenience wrapper around {@link #resolveURL(String, String)} that
     * handles {@link URISyntaxException} by logging an error message via
     * {@link DebugLogger}, printing the stack trace, and returning an empty string.
     * The humorous method name serves as a reminder that exception suppression
     * should be used cautiously and only when failure can be safely ignored.
     * <p>
     * <strong>Warning:</strong> This method swallows exceptions and may hide URL
     * formation errors. Use {@link #resolveURL(String, String)} when proper error
     * handling is required or when the resolved URL is critical to application
     * flow.
     *
     * @param serverRoot the base URL (e.g., {@code "https://example.com/api/"})
     * @param target     the path or relative URL to resolve against the base (e.g.,
     *                   {@code "satellites/123"})
     * @return the resolved absolute URL string, or an empty string ({@code ""}) if
     *         resolution fails due to malformed URI syntax
     * @see #resolveURL(String, String)
     * @see DebugLogger#printErrorString(String)
     */
    public static String resolveURLTrustMeBro(String serverRoot, String target) {
        try {
            return resolveURL(serverRoot, target);
        }
        catch (URISyntaxException e) {
            DebugLogger
                .printErrorString("Never trust no one, not even the ResolveURLTrustMeBro method");
            e.printStackTrace();
            return "";
        }
    }

    /**
     * Compares two URLs for equality, normalizing trailing slashes before
     * comparison.
     * <p>
     * Both URLs are normalized by ensuring they end with a trailing slash before
     * comparison. If both URLs can be parsed as valid URIs, they are compared using
     * {@link URI#equals(Object)} semantics (which includes scheme, authority, path,
     * query, and fragment comparison). If URI parsing fails for either URL, the
     * method falls back to normalized string comparison.
     * <p>
     * Comparison examples:
     * <ul>
     * <li>{@code "https://example.com"} equals {@code "https://example.com/"} →
     * {@code true}</li>
     * <li>{@code "https://example.com/api"} equals
     * {@code "https://example.com/api/"} → {@code true}</li>
     * <li>{@code "http://example.com/"} equals {@code "https://example.com/"} →
     * {@code false} (different schemes)</li>
     * <li>{@code "example.com/"} equals {@code "example.com/"} → {@code true}
     * (string fallback)</li>
     * </ul>
     * <p>
     * <strong>Note:</strong> URI comparison is case-sensitive for the path
     * component but case-insensitive for the scheme and host.
     *
     * @param url1 the first URL to compare; must not be {@code null}
     * @param url2 the second URL to compare; must not be {@code null}
     * @return {@code true} if the URLs are equivalent after normalization,
     *         {@code false} otherwise
     * @throws NullPointerException if either {@code url1} or {@code url2} is
     *                              {@code null}
     * @see URI#equals(Object)
     */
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

    /**
     * Resolves a target path against a base URL to create an absolute URL.
     * <p>
     * Uses {@link URI#resolve(String)} semantics to combine the base URL with the
     * target path according to RFC 3986. The target can be:
     * <ul>
     * <li>A relative path (e.g., {@code "satellites/123"}) - appended to the base
     * path</li>
     * <li>An absolute path (e.g., {@code "/api/satellites"}) - replaces the base
     * path</li>
     * <li>An absolute URL (e.g., {@code "https://other.com/api"}) - replaces the
     * entire base URL</li>
     * <li>A path with query parameters (e.g., {@code "satellites?id=123"}) -
     * appended with query string</li>
     * </ul>
     * <p>
     * Resolution examples:
     * 
     * <pre>
     * resolveURL("https://example.com/api/", "satellites/123")
     * // Returns: "https://example.com/api/satellites/123"
     * 
     * resolveURL("https://example.com/api/v1/", "/satellites")
     * // Returns: "https://example.com/satellites"
     * 
     * resolveURL("https://example.com/api/", "https://other.com/data")
     * // Returns: "https://other.com/data"
     * </pre>
     *
     * @param serverRoot the base URL (e.g., {@code "https://example.com/api/"});
     *                   must be a valid URI
     * @param target     the path or URL to resolve against the base; may be
     *                   relative or absolute
     * @return the resolved absolute URL as a string; never {@code null}
     * @throws URISyntaxException   if either the base URL or target is malformed
     *                              and cannot be parsed as a valid URI
     * @throws NullPointerException if either parameter is {@code null}
     * @see URI#resolve(String)
     */
    public static String resolveURL(String serverRoot, String target) throws URISyntaxException {
        return new URI(serverRoot).resolve(target).toString();
    }

    /**
     * Resolves a two-level path hierarchy against a base URL.
     * <p>
     * First resolves {@code target} against {@code serverRoot}, then resolves
     * {@code append} against that intermediate result. This is useful for building
     * nested API paths programmatically without manual string concatenation.
     * <p>
     * This method is equivalent to:
     * 
     * <pre>
     * resolveURL(serverRoot, resolveURL(target, append))
     * </pre>
     * <p>
     * Resolution example:
     * 
     * <pre>
     * resolveURL("https://api.example.com/", "satellites", "123")
     * // Step 1: resolve "satellites" against base →
     * // "https://api.example.com/satellites"
     * // Step 2: resolve "123" against result →
     * // "https://api.example.com/satellites/123"
     * // Returns: "https://api.example.com/satellites/123"
     * </pre>
     * <p>
     * <strong>Note:</strong> If {@code target} is an absolute path (starts with
     * {@code /}), it will replace the base path, potentially leading to unexpected
     * results. For example:
     * 
     * <pre>
     * resolveURL("https://api.example.com/v1/", "/satellites", "123")
     * // Returns: "https://api.example.com/satellites/123" (not
     * // "/v1/satellites/123")
     * </pre>
     *
     * @param serverRoot the base URL (e.g., {@code "https://example.com/api/"})
     * @param target     the first path segment to resolve against the base
     * @param append     the second path segment to append to the first resolution
     *                   result
     * @return the resolved absolute URL with both path segments applied; never
     *         {@code null}
     * @throws URISyntaxException   if any of the URL components are malformed or
     *                              cannot be parsed during either resolution step
     * @throws NullPointerException if any parameter is {@code null}
     * @see #resolveURL(String, String)
     */
    public static String resolveURL(String serverRoot, String target, String append)
        throws URISyntaxException {
        return resolveURL(serverRoot, resolveURL(target, append));
    }
}
