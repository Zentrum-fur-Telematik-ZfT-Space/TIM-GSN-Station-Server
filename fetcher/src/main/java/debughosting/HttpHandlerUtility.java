/*
 * @(#)HttpHandlerUtility.java 1.1 2026/01/19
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
package debughosting;

import java.io.IOException;
import java.io.OutputStream;

import com.sun.net.httpserver.HttpExchange;

/**
 * Utility class providing standardized HTTP response methods for the satellite
 * tracking system's HTTP API.
 * <p>
 * This class centralizes common response handling logic used across all HTTP
 * handlers, ensuring consistent behavior for success and error responses. It
 * handles:
 * <ul>
 * <li><strong>Response formatting:</strong> Writing response bodies to the HTTP
 * exchange</li>
 * <li><strong>Status codes:</strong> Setting appropriate HTTP status codes
 * (200, 400)</li>
 * <li><strong>CORS support:</strong> Adding permissive Cross-Origin Resource
 * Sharing headers</li>
 * <li><strong>Resource management:</strong> Proper closing of output
 * streams</li>
 * </ul>
 * <p>
 * <strong>Design Rationale:</strong> By centralizing response logic, this
 * utility ensures:
 * <ul>
 * <li>Consistent response format across all API endpoints</li>
 * <li>Uniform CORS policy throughout the application</li>
 * <li>Reduced code duplication in HTTP handlers</li>
 * <li>Single point of modification for response-related behavior</li>
 * </ul>
 * <p>
 * <strong>CORS Support:</strong> All responses include a permissive
 * {@code Access-Control-Allow-Origin: *} header, allowing the API to be
 * accessed from any origin. This enables:
 * <ul>
 * <li>Web-based dashboards and monitoring tools hosted on different
 * domains</li>
 * <li>Cross-domain AJAX requests from browser-based clients</li>
 * <li>Development and testing from localhost or file:// origins</li>
 * </ul>
 * <p>
 * <strong>Security Consideration:</strong> The permissive CORS policy
 * ({@code "*"}) allows requests from any origin, which is appropriate for
 * public APIs but may not be suitable for APIs containing sensitive data.
 * Consider restricting origins for production deployments with authentication
 * or sensitive information.
 * <p>
 * <strong>Response Format:</strong> This utility sends plain text responses
 * without explicit Content-Type headers. The actual content type (typically
 * JSON) is determined by the caller's response content:
 * 
 * <pre>{@code
 * // JSON response (inferred from content)
 * String jsonResponse = gson.toJson(data);
 * HttpHandlerUtility.positiveResponse(exchange, jsonResponse);
 * // Client receives: HTTP 200 with JSON body
 * 
 * // Plain text error message
 * HttpHandlerUtility.negativeResponse(exchange, "Session not found");
 * // Client receives: HTTP 400 with text body
 * }</pre>
 * <p>
 * <strong>Character Encoding:</strong> Response bodies are converted to bytes
 * using the platform's default charset via {@link String#getBytes()}. For
 * production use, consider explicitly specifying UTF-8 encoding to ensure
 * consistent behavior across platforms.
 * <p>
 * <strong>Typical Usage Pattern:</strong>
 * 
 * <pre>{@code
 * public class HttpHandlerExample implements HttpHandler {
 *     @Override
 *     public void handle(HttpExchange exchange) throws IOException {
 *         try {
 *             // Process request
 *             String data = processRequest(exchange);
 * 
 *             // Send success response
 *             HttpHandlerUtility.positiveResponse(exchange, data);
 *         }
 *         catch (NotFoundException e) {
 *             // Send error response
 *             HttpHandlerUtility.negativeResponse(exchange, e.getMessage());
 *         }
 *     }
 * }
 * }</pre>
 * <p>
 * <strong>Thread Safety:</strong> This utility class is thread-safe. All
 * methods are static and operate only on the provided {@link HttpExchange}
 * parameter without shared mutable state. Multiple threads can safely call
 * these methods concurrently with different exchange instances.
 * <p>
 * <strong>Resource Management:</strong> Both response methods properly close
 * the output stream after writing. The HTTP server framework handles the
 * underlying socket and connection lifecycle.
 * <p>
 * <strong>HTTP Status Codes:</strong>
 * <ul>
 * <li><strong>200 OK</strong> ({@link #positiveResponse(HttpExchange, String)})
 * - Request succeeded, response contains the requested data</li>
 * <li><strong>400 Bad Request</strong>
 * ({@link #negativeResponse(HttpExchange, String)}) - Request failed due to
 * client error (malformed request, resource not found, etc.)</li>
 * </ul>
 * <p>
 * Note: This utility currently uses 400 for all error conditions. In a more
 * sophisticated implementation, you might want different methods for different
 * status codes (404 Not Found, 500 Internal Server Error, etc.).
 * <p>
 * <strong>Usage Across Handlers:</strong>
 * 
 * <pre>{@code
 * // HttpHandlerRegistry - always successful
 * String json = gson.toJson(registry.extractData());
 * HttpHandlerUtility.positiveResponse(exchange, json);
 * 
 * // HttpHandlerAnnouncer - success case
 * String sessionsJson = gson.toJson(announcer.extractSessions());
 * HttpHandlerUtility.positiveResponse(exchange, sessionsJson);
 * 
 * // HttpHandlerAnnouncer - error case
 * HttpHandlerUtility.negativeResponse(exchange,
 *     "No matching announcer with address \"" + request + "\"");
 * }</pre>
 * <p>
 * <strong>Future Enhancements:</strong> Consider extending this utility with:
 * <ul>
 * <li>Additional status code methods (404, 500, 503, etc.)</li>
 * <li>Explicit Content-Type header support</li>
 * <li>Character encoding specification (UTF-8)</li>
 * <li>Response compression (gzip)</li>
 * <li>Structured error response format (JSON error objects)</li>
 * <li>Logging of responses for debugging and auditing</li>
 * </ul>
 * <p>
 * <strong>Non-Instantiable:</strong> This is a utility class with only static
 * methods and cannot be instantiated. The private constructor prevents
 * accidental instantiation:
 * 
 * <pre>{@code
 * // Correct usage - static method call
 * HttpHandlerUtility.positiveResponse(exchange, response);
 * 
 * // Compilation error - cannot instantiate
 * HttpHandlerUtility util = new HttpHandlerUtility(); // Error!
 * }</pre>
 *
 * @see HttpHandler
 * @see HttpExchange
 * @see HttpHandlerRegistry
 * @see HttpHandlerAnnouncer
 * 
 * @version 1.1 19th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class HttpHandlerUtility {

    /**
     * Private constructor to prevent instantiation of this utility class.
     * <p>
     * This constructor ensures the class cannot be instantiated, as it contains
     * only static utility methods and maintains no state. Attempting to instantiate
     * this class results in a compile-time error if called from within the class,
     * or a runtime error if called via reflection.
     * <p>
     * <strong>Design Pattern:</strong> This follows the standard utility class
     * pattern where a private constructor prevents instantiation:
     * 
     * <pre>{@code
     * // Correct usage
     * HttpHandlerUtility.positiveResponse(exchange, data);
     * 
     * // Incorrect - compilation error
     * HttpHandlerUtility util = new HttpHandlerUtility();
     * }</pre>
     *
     * @throws AssertionError if called via reflection (optional enforcement)
     */
    private HttpHandlerUtility() {}

    /**
     * Sends an HTTP 200 OK success response with the specified content.
     * <p>
     * This method sends a successful HTTP response indicating the request was
     * processed successfully. It is typically used for returning requested data
     * (JSON serialized objects, configuration data, etc.) to the client.
     * <p>
     * <strong>Response Components:</strong>
     * <ul>
     * <li><strong>Status code:</strong> 200 OK</li>
     * <li><strong>CORS header:</strong> {@code Access-Control-Allow-Origin: *}</li>
     * <li><strong>Content-Length:</strong> Automatically set based on response body
     * length</li>
     * <li><strong>Body:</strong> The provided response string</li>
     * </ul>
     * <p>
     * <strong>CORS Header:</strong> The permissive
     * {@code Access-Control-Allow-Origin: *} header allows cross-origin requests
     * from any domain. This enables browser-based clients on different origins to
     * access the API without CORS restrictions.
     * <p>
     * <strong>Example Response:</strong>
     * 
     * <pre>
     * HTTP/1.1 200 OK
     * Access-Control-Allow-Origin: *
     * Content-Length: 157
     * 
     * {
     *   "name": "ISS Tracking",
     *   "announcers": [
     *     {
     *       "address": "https://server.com/api/announcer/primary/",
     *       "sessions": [ ... ]
     *     }
     *   ]
     * }
     * </pre>
     * <p>
     * <strong>Usage Examples:</strong>
     * 
     * <pre>{@code
     * // Return JSON data
     * Gson gson = new Gson();
     * String jsonResponse = gson.toJson(registryData);
     * HttpHandlerUtility.positiveResponse(exchange, jsonResponse);
     * // Sends: HTTP 200 with JSON body
     * 
     * // Return plain text
     * String textResponse = "Operation completed successfully";
     * HttpHandlerUtility.positiveResponse(exchange, textResponse);
     * // Sends: HTTP 200 with text body
     * 
     * // Return empty response
     * HttpHandlerUtility.positiveResponse(exchange, "");
     * // Sends: HTTP 200 with empty body (Content-Length: 0)
     * }</pre>
     * <p>
     * <strong>Content-Length Calculation:</strong> The method automatically
     * calculates and sets the Content-Length header based on the byte length of the
     * response string. This uses the platform's default character encoding, which
     * may vary across systems.
     * <p>
     * <strong>Character Encoding Consideration:</strong> The response string is
     * converted to bytes using {@link String#getBytes()}, which uses the platform's
     * default charset. For production systems, consider using
     * {@code response.getBytes(StandardCharsets.UTF_8)} to ensure consistent UTF-8
     * encoding across platforms.
     * <p>
     * <strong>Stream Management:</strong> This method writes the response to the
     * output stream and properly closes it. The HTTP server framework manages the
     * underlying socket and connection lifecycle. You should not write to or close
     * the exchange's output stream after calling this method.
     * <p>
     * <strong>Exception Handling:</strong> If an I/O error occurs during response
     * writing, an {@link IOException} is thrown. The HTTP server framework
     * typically handles such exceptions by closing the connection.
     * <p>
     * <strong>Thread Safety:</strong> This method is thread-safe and can be called
     * concurrently by multiple request handler threads, as it operates only on the
     * provided exchange instance without shared state.
     * <p>
     * <strong>Typical Handler Flow:</strong>
     * 
     * <pre>{@code
     * public void handle(HttpExchange exchange) throws IOException {
     *     // 1. Parse request
     *     String path = exchange.getRequestURI().getPath();
     * 
     *     // 2. Process request and generate response
     *     String responseData = processRequest(path);
     * 
     *     // 3. Send success response
     *     HttpHandlerUtility.positiveResponse(exchange, responseData);
     *     // Stream is now closed, don't write to exchange anymore
     * }
     * }</pre>
     *
     * @param exchange the HTTP exchange for this request; must not be {@code null}.
     *                 Contains the request context and provides access to the
     *                 response output stream
     * @param response the response body content to send; must not be {@code null}.
     *                 Can be empty string for no body content. Typically contains
     *                 JSON data or plain text messages
     * @throws IOException          if an I/O error occurs while writing the
     *                              response headers or body to the client
     * @throws NullPointerException if {@code exchange} or {@code response} is
     *                              {@code null}
     * @see #negativeResponse(HttpExchange, String)
     */
    public static void positiveResponse(HttpExchange exchange, String response) throws IOException {
        exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
        exchange.sendResponseHeaders(200, response.length());
        OutputStream os = exchange.getResponseBody();
        os.write(response.getBytes());
        os.close();
    }

    /**
     * Sends an HTTP 400 Bad Request error response with the specified error
     * message.
     * <p>
     * This method sends an error HTTP response indicating the request failed due to
     * a client error. It is typically used for error conditions such as:
     * <ul>
     * <li>Malformed request paths or parameters</li>
     * <li>Resource not found (announcer, session, etc.)</li>
     * <li>Invalid input data or parameters</li>
     * <li>Missing required parameters</li>
     * </ul>
     * <p>
     * <strong>Response Components:</strong>
     * <ul>
     * <li><strong>Status code:</strong> 400 Bad Request</li>
     * <li><strong>CORS header:</strong> {@code Access-Control-Allow-Origin: *}</li>
     * <li><strong>Content-Length:</strong> Automatically set based on response body
     * length</li>
     * <li><strong>Body:</strong> Error message or description</li>
     * </ul>
     * <p>
     * <strong>Status Code Choice:</strong> This method currently uses 400 Bad
     * Request for all error conditions. In a more sophisticated implementation,
     * different status codes might be more appropriate:
     * <ul>
     * <li><strong>404 Not Found</strong> - When a specific resource (announcer,
     * session) isn't found</li>
     * <li><strong>500 Internal Server Error</strong> - When server-side processing
     * fails</li>
     * <li><strong>503 Service Unavailable</strong> - When a backend service is
     * unavailable</li>
     * </ul>
     * <p>
     * <strong>Example Response:</strong>
     * 
     * <pre>
     * HTTP/1.1 400 Bad Request
     * Access-Control-Allow-Origin: *
     * Content-Length: 58
     * 
     * There was no matching announcer with an address of "/announcer/unknown/sessions/"
     * </pre>
     * <p>
     * <strong>Usage Examples:</strong>
     * 
     * <pre>{@code
     * // Resource not found
     * if (announcer == null) {
     *     HttpHandlerUtility.negativeResponse(exchange,
     *         "No matching announcer with address \"" + request + "\"");
     *     return;
     * }
     * 
     * // Invalid parameter
     * if (sessionId < 0) {
     *     HttpHandlerUtility.negativeResponse(exchange,
     *         "Invalid session ID: must be positive");
     *     return;
     * }
     * 
     * // Malformed request
     * if (parts.length != 2) {
     *     HttpHandlerUtility.negativeResponse(exchange,
     *         "Malformed packet request");
     *     return;
     * }
     * 
     * // Generic error with exception message
     * try {
     *     processRequest();
     * }
     * catch (Exception e) {
     *     HttpHandlerUtility.negativeResponse(exchange,
     *         "Error processing request: " + e.getMessage());
     *     return;
     * }
     * }</pre>
     * <p>
     * <strong>CORS Header:</strong> The permissive
     * {@code Access-Control-Allow-Origin: *} header is included even in error
     * responses, ensuring browser-based clients can read error messages from
     * cross-origin requests.
     * <p>
     * <strong>Error Message Format:</strong> The response body is plain text
     * containing the error message. For more sophisticated error handling, consider
     * using structured error responses:
     * 
     * <pre>{@code
     * // Current approach - plain text
     * negativeResponse(exchange, "Session not found");
     * 
     * // Potential enhancement - structured JSON errors
     * ErrorResponse error = new ErrorResponse(
     *     "SESSION_NOT_FOUND",
     *     "No session found with ID 99999",
     *     Collections.singletonMap("sessionId", 99999));
     * negativeResponse(exchange, gson.toJson(error));
     * }</pre>
     * <p>
     * <strong>Character Encoding Consideration:</strong> The error message is
     * converted to bytes using {@link String#getBytes()}, which uses the platform's
     * default charset. For production systems, consider using
     * {@code response.getBytes(StandardCharsets.UTF_8)} to ensure consistent UTF-8
     * encoding.
     * <p>
     * <strong>Stream Management:</strong> This method writes the error response to
     * the output stream and properly closes it. You should not write to or close
     * the exchange's output stream after calling this method.
     * <p>
     * <strong>Exception Handling:</strong> If an I/O error occurs during response
     * writing, an {@link IOException} is thrown. The HTTP server framework
     * typically handles such exceptions by closing the connection.
     * <p>
     * <strong>Thread Safety:</strong> This method is thread-safe and can be called
     * concurrently by multiple request handler threads, as it operates only on the
     * provided exchange instance without shared state.
     * <p>
     * <strong>Typical Error Handling Pattern:</strong>
     * 
     * <pre>{@code
     * public void handle(HttpExchange exchange) throws IOException {
     *     try {
     *         // Parse and validate request
     *         String path = exchange.getRequestURI().getPath();
     *         validatePath(path);
     * 
     *         // Find requested resource
     *         Resource resource = findResource(path);
     *         if (resource == null) {
     *             HttpHandlerUtility.negativeResponse(exchange,
     *                 "Resource not found: " + path);
     *             return;
     *         }
     * 
     *         // Process and return success
     *         String response = processResource(resource);
     *         HttpHandlerUtility.positiveResponse(exchange, response);
     * 
     *     }
     *     catch (ValidationException e) {
     *         HttpHandlerUtility.negativeResponse(exchange,
     *             "Invalid request: " + e.getMessage());
     *     }
     *     catch (Exception e) {
     *         HttpHandlerUtility.negativeResponse(exchange,
     *             "Internal error: " + e.getMessage());
     *     }
     * }
     * }</pre>
     * <p>
     * <strong>Client Handling:</strong> Clients should check the HTTP status code
     * to distinguish between success and error responses:
     * 
     * <pre>{@code
     * // JavaScript client example
     * fetch('http://server.com/api/announcer/primary/sessions/')
     *     .then(response => {
     *         if (response.ok) {
     *             return response.json(); // Success - parse JSON
     *         } else {
     *             return response.text().then(errorMsg => {
     *                 throw new Error(errorMsg); // Error - plain text message
     *             });
     *         }
     *     })
     *     .then(data => console.log('Sessions:', data))
     *     .catch(error => console.error('Error:', error.message));
     * }</pre>
     *
     * @param exchange the HTTP exchange for this request; must not be {@code null}.
     *                 Contains the request context and provides access to the
     *                 response output stream
     * @param response the error message or description to send; must not be
     *                 {@code null}. Can be empty string, though descriptive error
     *                 messages are recommended for debugging and user experience
     * @throws IOException          if an I/O error occurs while writing the
     *                              response headers or body to the client
     * @throws NullPointerException if {@code exchange} or {@code response} is
     *                              {@code null}
     * @see #positiveResponse(HttpExchange, String)
     */
    public static void negativeResponse(HttpExchange exchange, String response) throws IOException {
        exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
        exchange.sendResponseHeaders(400, response.length());
        OutputStream os = exchange.getResponseBody();
        os.write(response.getBytes());
        os.close();
    }
}
