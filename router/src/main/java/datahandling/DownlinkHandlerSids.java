/*
 * @(#)DownlinkHandlerSids.java 1.2 2026/03/16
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
package datahandling;

import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;

import data.session.SessionDataExtractable;
import utility.WebRequestUtility;
import utility.config.Config;
import utility.debug.DebugLogger;

/**
 * Downlink handler that forwards received satellite data to SIDS (Satellite
 * Information Database System) endpoints.
 * <p>
 * This implementation of {@link DownlinkHandler} processes received satellite
 * packets by:
 * <ul>
 * <li>Parsing the raw data</li>
 * <li>Adding metadata (timestamp, ground station location, satellite ID)</li>
 * <li>Formatting the data as hexadecimal</li>
 * <li>Forwarding via HTTP GET requests to configured SIDS ingest endpoints</li>
 * </ul>
 * <p>
 * SIDS endpoints are discovered and validated when a session is activated. Only
 * endpoints that respond correctly to test connections are used for data
 * forwarding. If multiple ingest endpoints are configured, data is sent to all
 * of them for redundancy.
 * <p>
 * The handler attaches comprehensive metadata to each forwarded packet
 * including: ground station identification, precise timestamps in ISO 8601
 * format, geographic coordinates, and satellite NORAD ID.
 * <p>
 * This class can be extended to add additional metadata fields via the
 * {@link #appendOptionalData(Map)} hook method.
 *
 * @see DownlinkHandler
 * @see DownlinkHandlerSidsOptional
 * @see SessionDataExtractable
 * 
 * @version 1.2 16th Mar 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class DownlinkHandlerSids implements DownlinkHandler {

    private List<String> targetURLs = new LinkedList<>();
    protected SessionDataExtractable session;

    /** Reusable HTTP client with connection pooling. Created once, used for
     *  all SIDS submissions. */
    private final HttpClient httpClient = HttpClient.newHttpClient();

    /**
     * Constructs a new SIDS downlink handler with no active session.
     * <p>
     * Uses the default implicit constructor. Call
     * {@link #setActiveSession(SessionDataExtractable)} to configure the handler
     * for a specific satellite pass.
     */
    public DownlinkHandlerSids() {
        // Makes use of default, implicit constructor.
    }

    /**
     * Configures the handler for a new satellite session and validates SIDS
     * endpoints.
     * <p>
     * When a new session is activated, this method:
     * <ol>
     * <li>Clears any previously configured SIDS endpoints</li>
     * <li>Resolves each ingest endpoint address relative to the announcer's base
     * URL</li>
     * <li>Tests connectivity to each endpoint via HTTP request</li>
     * <li>Adds successfully validated endpoints to the active target list</li>
     * </ol>
     * <p>
     * Only endpoints that pass the connection test (respond with HTTP 400) are
     * used. This validation ensures that data forwarding will succeed before
     * attempting to send actual satellite data.
     * <p>
     * If the provided session is the same as the current session, no action is
     * taken. This optimization avoids redundant endpoint validation.
     * 
     * @param target the session containing satellite information and SIDS endpoint
     *               configuration
     * @see #testConnection(String)
     */
    public void setActiveSession(SessionDataExtractable target) {
        // there will only be one session active at a time
        if (session == target)
            return;
        session = target;
        String rootAddress = target.getAnnouncer().getAddress();

        targetURLs.clear();
        for (String address : target.getIngest()) {
            try {
                String combined = WebRequestUtility.resolveURL(rootAddress, address);
                if (testConnection(combined)) {
                    targetURLs.add(combined);
                }
                else {
                    DebugLogger.printErrorString("Could not reach " + combined);
                }
            }
            catch (URISyntaxException exception) {
                DebugLogger.printWarnString("Unable to handle the URL \"" + address
                    + "\", SIDS endpoint was not connected");
            }
        }
    }

    /**
     * Clears the active session and all validated SIDS endpoint URLs.
     * <p>
     * After calling this method, no data will be forwarded until a new session is
     * configured via {@link #setActiveSession(SessionDataExtractable)}.
     */
    public void clearSession() {
        session = null;
        targetURLs.clear();
    }

    /**
     * Tests connectivity to a SIDS endpoint by sending an HTTP GET request.
     * <p>
     * A successful connection test expects an HTTP 400 (Bad Request) response,
     * which indicates that the SIDS server is running and correctly rejecting
     * requests with missing parameters. This validates that the endpoint is
     * configured correctly and ready to receive properly formatted data
     * submissions.
     * <p>
     * Any other status code, network error, or timeout is considered a failed test.
     * 
     * @param address the complete URL of the SIDS ingest endpoint to test
     * @return {@code true} if the endpoint responds with HTTP 400 (indicating it's
     *         ready to receive data), {@code false} if the endpoint is unreachable,
     *         malformed, or responds with any other status code
     */
    public boolean testConnection(String address) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                .uri(new URI(address))
                .build();

            HttpResponse<String> response = httpClient
                .send(request, HttpResponse.BodyHandlers.ofString());
            DebugLogger.printLogString("Setup Sids for \"" + address + "\"");
            // The server should complain since there are all parameters missing
            return response.statusCode() == 400;
        }
        catch (URISyntaxException e) {
            DebugLogger.printErrorString("Sids Server URL \"" + address + "\" was malformed");
            return false;
        }
        catch (IOException | InterruptedException ex) {
            DebugLogger.printErrorString("Sids Server \"" + address + "\" was not reachable");
            DebugLogger.printErrorString("Error is: " + ex);
            return false;
        }
    }

    /**
     * Processes received satellite data by forwarding it to all validated SIDS
     * endpoints.
     * <p>
     * For each successfully validated endpoint from the current session, this
     * method calls {@link #handleRawData(byte[], String)} to format and transmit
     * the data. Data is sent to all endpoints in parallel (conceptually) to ensure
     * redundancy and maximize the chance of successful data archival.
     * <p>
     * If no endpoints are configured (no active session or all endpoints failed
     * validation), this method silently returns without forwarding data.
     * 
     * @param data the raw received satellite data packet to forward, as decoded by
     *             the GNU Radio flowgraph
     */
    @Override
    public void handleRawData(byte[] data) {
        for (String address : targetURLs) {
            handleRawData(data, address);
        }
    }

    /**
     * Formats and forwards a satellite data packet to a specific SIDS endpoint via
     * HTTP GET.
     * <p>
     * This method constructs a complete SIDS submission by:
     * <ol>
     * <li>Extracting satellite and ground station metadata from the current session
     * and configuration</li>
     * <li>Converting the raw data to hexadecimal format</li>
     * <li>Generating a precise ISO 8601 timestamp</li>
     * <li>Encoding all parameters for URL safety</li>
     * <li>Sending an HTTP GET request with parameters as query string</li>
     * </ol>
     * <p>
     * Standard parameters included in every request:
     * <ul>
     * <li><strong>noradID:</strong> Satellite NORAD catalog number</li>
     * <li><strong>source:</strong> Ground station callsign</li>
     * <li><strong>timestamp:</strong> UTC timestamp in ISO 8601 format
     * (yyyy-MM-dd'T'HH:mm:ss.SSS'Z')</li>
     * <li><strong>locator:</strong> Location format type (always "longLat")</li>
     * <li><strong>longitude:</strong> Ground station longitude with cardinal
     * direction (e.g., "13.4E")</li>
     * <li><strong>latitude:</strong> Ground station latitude with cardinal
     * direction (e.g., "52.5N")</li>
     * <li><strong>frame:</strong> Received data in hexadecimal format</li>
     * </ul>
     * <p>
     * Subclasses can add additional parameters via
     * {@link #appendOptionalData(Map)}.
     * <p>
     * If the HTTP request fails due to network errors, malformed URLs, or
     * interruption, the error is logged but no exception is thrown to avoid
     * disrupting continuous packet reception.
     * 
     * @param data    the raw received satellite data packet to forward
     * @param address the complete SIDS endpoint URL to send the data to
     */
    private void handleRawData(byte[] data, String address) {
        Config config = Config.get();
        Map<String, String> parameters = new HashMap<>();

        try {
            // Prepare all needed data
            parameters.put("noradID", String.valueOf(session.getNoradID()));
            parameters.put("source", config.getGroundStation().getCallsign());
            parameters.put("timestamp", captureTimestamp());
            parameters.put("locator", "longLat");
            parameters.put("longitude", config.getGroundStation().getFormatLongitude());
            parameters.put("latitude", config.getGroundStation().getFormatLatitude());
            parameters.put("frame", HexFormat.of().formatHex(data));
            appendOptionalData(parameters);

            // Formulate the http request with our params from above
            HttpRequest request = HttpRequest.newBuilder()
                .uri(new URI(address + buildParamsString(parameters)))
                .build();

            // Execute the request while reusing the client
            httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        }
        catch (IOException | URISyntaxException | InterruptedException e) {
            DebugLogger.printErrorString(
                "Error while sending HTTP request to SIDS endpoint: " + e.getMessage());
        }
    }

    /**
     * Extension hook for subclasses to add custom metadata to SIDS submissions.
     * <p>
     * This method is called after standard parameters are added but before the HTTP
     * request is constructed. Subclasses can override this method to include
     * additional data fields specific to their use case (e.g., signal strength,
     * frequency offset, satellite elevation).
     * <p>
     * The base implementation is a no-op (does nothing).
     * <p>
     * Example override:
     * 
     * <pre>
     * {@code @Override}
     * protected void appendOptionalData(Map&lt;String, String&gt; parameters) {
     *     parameters.put("signalStrength", String.valueOf(rssi));
     *     parameters.put("elevation", String.valueOf(currentElevation));
     * }
     * </pre>
     * 
     * @param parameters mutable map of parameter names to values that will be sent
     *                   to SIDS; subclasses may add additional entries
     */
    protected void appendOptionalData(Map<String, String> parameters) {
        // intentionally no-op
    }

    /**
     * Constructs a URL query string from parameter map with proper encoding.
     * <p>
     * Converts a map of parameter names and values into a properly formatted and
     * URL-encoded query string. All parameter names and values are encoded using
     * UTF-8 to ensure special characters are safely transmitted.
     * <p>
     * Example output: {@code "?noradID=25544&source=MYSTATION&frame=ABCD1234"}
     * <p>
     * The query string always starts with "?" and parameters are separated by "&".
     * The trailing "&" is removed from the final result.
     * 
     * @param params map of parameter names to values to encode in the query string
     * @return properly formatted and URL-encoded query string starting with "?", or
     *         "?" if the map is empty
     * @throws UnsupportedEncodingException if UTF-8 encoding is not available
     *                                      (should never occur on standard JVMs)
     */
    private static String buildParamsString(Map<String, String> params)
        throws UnsupportedEncodingException {
        StringBuilder result = new StringBuilder();
        result.append("?");
        for (Map.Entry<String, String> entry : params.entrySet()) {
            result.append(URLEncoder.encode(entry.getKey(), "UTF-8"));
            result.append("=");
            result.append(URLEncoder.encode(entry.getValue(), "UTF-8"));
            result.append("&");
        }

        // remove the last &
        if (!result.isEmpty())
            result.deleteCharAt(result.length() - 1);
        return result.toString();
    }

    /**
     * Generates a current timestamp in ISO 8601 format for SIDS submissions.
     * <p>
     * The timestamp format is: {@code yyyy-MM-dd'T'HH:mm:ss.SSS'Z'}
     * <p>
     * Example: {@code "2024-01-08T14:30:45.123Z"}
     * <p>
     * The timestamp is always in UTC timezone (indicated by the 'Z' suffix) to
     * ensure consistency across ground stations in different time zones.
     * Millisecond precision is included to enable accurate temporal correlation of
     * data from multiple stations.
     * 
     * @return current UTC timestamp in ISO 8601 format with millisecond precision
     */
    private String captureTimestamp() {
        DateFormat format = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'");
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        return format.format(new Date());
    }
}
