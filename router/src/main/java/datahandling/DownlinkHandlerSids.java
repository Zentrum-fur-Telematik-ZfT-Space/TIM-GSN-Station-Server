/*
 * @(#)DownlinkHandlerSids.java 1.0 2025/11/21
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
 * Class handling data via SiDS endpoint.
 *
 * @version 1.0 20 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class DownlinkHandlerSids implements DownlinkHandler {

    private List<String> targetURLs = new LinkedList<>();
    protected SessionDataExtractable session;

    /** Makes use of default, implicit constructor. */

    /**
     * Changes the currently used session associated with a satellite.
     * 
     * @param target session storing satellite-specific information about the link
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
     * Clear list of target urls and active session.
     */
    public void clearSession() {
        session = null;
        targetURLs.clear();
    }

    /**
     * Tries to reach the specified url.
     * 
     * @param address the url of the remote sids endpoint
     * @return if the endpoint could be reached and if the response is as expected
     */
    public boolean testConnection(String address) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                .uri(new URI(address))
                .build();

            try (HttpClient client = HttpClient.newHttpClient()) {
                HttpResponse<String> response = client
                    .send(request, HttpResponse.BodyHandlers.ofString());
                DebugLogger.printLogString("Setup Sids for \"" + address + "\"");

                return response.statusCode() == 400; // the server should complain since there are
                                                     // all parameters missing
            }
        }
        catch (IOException | InterruptedException e) {
            DebugLogger.printWarnString("Sids Server \"" + address + "\" was not reachable");
            return false;
        }
        catch (URISyntaxException e) {
            DebugLogger.printErrorString("Sids Server URL \"" + address + "\" was malformed");
            return false;
        }
    }

    /**
     * Implements downlink handler function by calling own handle function on all
     * known addresses for the provided data in bytes
     * 
     * @param data the received data in bytes
     */
    @Override
    public void handleRawData(byte[] data) {
        for (String address : targetURLs) {
            handleRawData(data, address);
        }
    }

    /**
     * Parsing the received data and sending it to remote sids endpoint.
     * 
     * @param data    the received data, which will be parsed and forwarded
     * @param address url to where the http request is formulated
     */
    private void handleRawData(byte[] data, String address) {
        Config config = Config.get();
        Map<String, String> parameters = new HashMap<>();

        try {
            // prepare all needed data
            parameters.put("noradID", String.valueOf(session.getNoradID()));
            parameters.put("source", config.getGroundStation().getCallsign());
            parameters.put("timestamp", captureTimestamp());
            parameters.put("locator", "longLat");
            parameters.put("longitude", config.getGroundStation().getFormatLongitude());
            parameters.put("latitude", config.getGroundStation().getFormatLatitude());
            parameters.put("frame", HexFormat.of().formatHex(data));
            appendOptionalData(parameters);

            // formulate the http request with our params from above
            HttpRequest request = HttpRequest.newBuilder()
                .uri(new URI(address + buildParamsString(parameters)))
                .build();

            // execute the request
            try (HttpClient client = HttpClient.newHttpClient()) {
                client.send(request, HttpResponse.BodyHandlers.ofString());
            }
        }
        catch (IOException | URISyntaxException | InterruptedException e) {
            DebugLogger.printErrorString(
                "Error while sending http request to sids endpoint, error is " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * Defines a method for child classes to inherit and implement. Can be used to
     * append additional data.
     * 
     * @param parameters the data to be extended by additional info
     */
    protected void appendOptionalData(Map<String, String> parameters) {
        // intentionally no-op
    }

    /**
     * Creates a string that can be attached to an url to provide data via http
     * request
     * 
     * @param params all params that will be added
     * @return the created string, ready to rumble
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
     * Formats the current time in the format ISO 8601 used by sids.
     */
    private String captureTimestamp() {
        DateFormat format = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'");
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        return format.format(new Date());
    }
}
