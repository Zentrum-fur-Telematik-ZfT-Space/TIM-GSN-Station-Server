/*
 * @(#)Config.java 1.1 2026/01/20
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
package utility.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;

import utility.debug.DebugLogger;
import utility.WebRequestUtility;

/**
 * Configuration management system for the TIMGSN (Telecommunications Interface
 * for Managing Ground Station Networks) system.
 * <p>
 * This class handles loading, parsing, and validating system configuration from
 * a JSON file ({@code config.json}) in the working directory. It provides
 * structured access to all system settings including ground station location,
 * network addresses, timing parameters, routing options, and debug settings.
 * <p>
 * <strong>Configuration Structure:</strong> The configuration is organized into
 * logical sections:
 * <ul>
 * <li><strong>{@link ConfigGroundStation}:</strong> Physical location and
 * hardware specifications</li>
 * <li><strong>{@link ConfigGSNSystem}:</strong> Network addresses and system
 * parameters</li>
 * <li><strong>{@link ConfigFetcher}:</strong> Data fetch rates and polling
 * intervals</li>
 * <li><strong>{@link ConfigRouter}:</strong> Signal routing and doppler
 * correction</li>
 * <li><strong>{@link ConfigDebug}:</strong> Debug output options</li>
 * </ul>
 * <p>
 * <strong>Typical Usage Pattern:</strong>
 * 
 * <pre>{@code
 * // Load configuration (reads config.json from working directory)
 * Config config = Config.get();
 * 
 * // Access ground station location
 * double lat = config.getGroundStation().getLatitude();
 * double lon = config.getGroundStation().getLongitude();
 * String callsign = config.getGroundStation().getCallsign();
 * 
 * // Access network settings
 * String registryUrl = config.getGsnSystem().getRegistryAddress();
 * boolean testMode = config.getGsnSystem().getTestMode();
 * 
 * // Access fetch rates
 * double registryRate = config.getFetcher().getRates().getRegistry();
 * 
 * // Access debug settings
 * boolean debugTx = config.getDebug().getTx();
 * }</pre>
 * <p>
 * <strong>JSON Configuration Format:</strong>
 * 
 * <pre>
 * {
 *   "ground_station": {
 *     "lat": 49.7913,
 *     "long": 9.9534,
 *     "altitude": 180.0,
 *     "callsign": "DL0ABC",
 *     "hardware_id": "RTL-SDR-v3",
 *     "minimum_elevation": 10.0,
 *     "az": 0.0,
 *     "el": 0.0
 *   },
 *   "gsn_system": {
 *     "registry_address": "http://server.com:9000",
 *     "announcer_address": null,
 *     "timing_offset": 0,
 *     "test_mode": false
 *   },
 *   "fetcher": {
 *     "rates": {
 *       "registry": 30.0,
 *       "announcer": 10.0,
 *       "active_session": 0.1
 *     }
 *   },
 *   "router": {
 *     "tuning_offset": 0.0,
 *     "managed_flowgraphs": true,
 *     "doppler_update_rate": 5.0,
 *     "mirror_uplink_to_downlink": true
 *   },
 *   "debug": {
 *     "tx": false,
 *     "rx": false,
 *     "trace": false,
 *     "silent": false
 *   },
 *   "override": null
 * }
 * </pre>
 * <p>
 * <strong>Required Fields:</strong> The following fields are mandatory and will
 * cause configuration validation to fail if missing:
 * <ul>
 * <li>{@code ground_station} section (entire object)</li>
 * <li>{@code ground_station/lat} - Ground station latitude</li>
 * <li>{@code ground_station/long} - Ground station longitude</li>
 * <li>{@code ground_station/callsign} - Station callsign identifier</li>
 * <li>{@code ground_station/hardware_id} - Hardware identifier</li>
 * <li>Either {@code gsn_system/registry_address} OR
 * {@code gsn_system/announcer_address} (exactly one must be present)</li>
 * </ul>
 * <p>
 * <strong>Mutual Exclusivity:</strong> The configuration must specify EITHER a
 * registry address OR an announcer address, but not both. This determines the
 * system's operation mode:
 * <ul>
 * <li><strong>Registry mode:</strong> Connect to a registry server for full
 * mission/announcer discovery</li>
 * <li><strong>Announcer mode:</strong> Connect directly to a specific announcer
 * endpoint</li>
 * </ul>
 * <p>
 * <strong>Default Values:</strong> Many fields have sensible defaults and are
 * optional:
 * <ul>
 * <li>{@code minimum_elevation}: 0.0 degrees</li>
 * <li>{@code az}, {@code el}: 0.0 degrees</li>
 * <li>{@code timing_offset}: 0 milliseconds</li>
 * <li>{@code test_mode}: false</li>
 * <li>{@code fetcher/rates/registry}: 30.0 seconds</li>
 * <li>{@code fetcher/rates/announcer}: 10.0 seconds</li>
 * <li>{@code fetcher/rates/active_session}: 0.1 seconds</li>
 * <li>{@code router/tuning_offset}: 0.0 Hz</li>
 * <li>{@code router/managed_flowgraphs}: true</li>
 * <li>{@code router/doppler_update_rate}: 5.0 Hz</li>
 * <li>{@code router/mirror_uplink_to_downlink}: true</li>
 * <li>All {@code debug} flags: false</li>
 * </ul>
 * <p>
 * <strong>Loading and Validation:</strong> Configuration loading via
 * {@link #get()} performs:
 * <ol>
 * <li>Read {@code config.json} from the current working directory</li>
 * <li>Parse JSON using Gson</li>
 * <li>Validate required fields are present</li>
 * <li>Validate mutual exclusivity constraints</li>
 * <li>Log configuration summary (first successful load only)</li>
 * <li>Return validated configuration object</li>
 * </ol>
 * <p>
 * <strong>Error Handling:</strong> Loading failures throw
 * {@link RuntimeException} with descriptive messages:
 * <ul>
 * <li><strong>File not found:</strong> "A Config is required to run TIMGSN, the
 * file "config.json" was not found!"</li>
 * <li><strong>Malformed numbers:</strong> "Config was malformed for
 * [field]"</li>
 * <li><strong>Invalid JSON:</strong> "Config JSON was malformed and failed
 * parsing"</li>
 * <li><strong>Missing fields:</strong> "The required field "[field]" is missing
 * or malformed in the config!"</li>
 * <li><strong>Constraint violations:</strong> Detailed message about mutual
 * exclusivity</li>
 * </ul>
 * <p>
 * <strong>Example - Complete Application Setup:</strong>
 * 
 * <pre>{@code
 * public class GroundStationApp {
 *     public static void main(String[] args) {
 *         try {
 *             // Load and validate configuration
 *             Config config = Config.get();
 * 
 *             // Initialize ground station with location
 *             GroundStation station = new GroundStation(
 *                 config.getGroundStation().getLatitude(),
 *                 config.getGroundStation().getLongitude(),
 *                 config.getGroundStation().getAltitude());
 * 
 *             // Configure minimum elevation for satellite tracking
 *             station.setMinimumElevation(
 *                 config.getGroundStation().getMinimumElevation());
 * 
 *             // Connect to network (registry or announcer mode)
 *             NetworkClient client;
 *             if (config.getGsnSystem().getRegistryAddress() != null) {
 *                 // Registry mode - full discovery
 *                 client = new RegistryClient(
 *                     config.getGsnSystem().getRegistryAddress());
 *             }
 *             else {
 *                 // Announcer mode - direct connection
 *                 client = new AnnouncerClient(
 *                     config.getGsnSystem().getAnnouncerAddress());
 *             }
 * 
 *             // Configure fetch rates
 *             client.setRegistryFetchRate(
 *                 config.getFetcher().getRates().getRegistry());
 * 
 *             // Configure router
 *             SignalRouter router = new SignalRouter();
 *             router.setDopplerUpdateRate(
 *                 config.getRouter().getDopplerUpdateRate());
 *             router.setManagedFlowgraphs(
 *                 config.getRouter().getManagedFlowgraphs());
 * 
 *             // Configure debugging
 *             if (config.getDebug().getTx()) {
 *                 DebugLogger.enableTransmitDebug();
 *             }
 * 
 *             // Start system
 *             System.out.println("Ground station " +
 *                 config.getGroundStation().getCallsign() + " initialized");
 *             station.start();
 * 
 *         }
 *         catch (RuntimeException e) {
 *             System.err.println("Configuration error: " + e.getMessage());
 *             System.err.println("Please check config.json and try again");
 *             System.exit(1);
 *         }
 *     }
 * }
 * }</pre>
 * <p>
 * <strong>Thread Safety:</strong> Configuration loading is not thread-safe. The
 * {@link #get()} method should be called once during application startup from a
 * single thread. Once loaded, the configuration object is effectively immutable
 * and safe to share across threads.
 * <p>
 * <strong>Singleton Pattern:</strong> While not enforced, the typical usage
 * pattern treats configuration as a singleton - load once at startup and pass
 * to components that need it.
 * <p>
 * <strong>Testing Considerations:</strong> For testing, you may need to:
 * <ul>
 * <li>Ensure {@code config.json} exists in the test working directory</li>
 * <li>Use test-specific configuration files with appropriate values</li>
 * <li>Mock configuration for unit tests to avoid file I/O</li>
 * <li>Use {@code test_mode: true} for test configurations</li>
 * </ul>
 *
 * @see ConfigGroundStation
 * @see ConfigGSNSystem
 * @see ConfigFetcher
 * @see ConfigRouter
 * @see ConfigDebug
 * 
 * @version 1.1 20th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class Config {

    /**
     * Configuration for ground station physical location and hardware
     * specifications.
     * <p>
     * This inner class contains all settings related to the ground station's
     * geographic position, antenna orientation, and hardware identification. These
     * settings are used for:
     * <ul>
     * <li>Satellite pass prediction and tracking calculations</li>
     * <li>Doppler shift correction based on station-satellite geometry</li>
     * <li>Minimum elevation filtering for satellite visibility</li>
     * <li>Station identification in network protocols</li>
     * <li>Hardware-specific configuration and capabilities</li>
     * </ul>
     * <p>
     * <strong>JSON Mapping:</strong> This class maps to the {@code ground_station}
     * section of {@code config.json}:
     * 
     * <pre>
     * "ground_station": {
     *   "lat": 49.7913,           // Latitude in decimal degrees (required)
     *   "long": 9.9534,           // Longitude in decimal degrees (required)
     *   "altitude": 180.0,        // Altitude in meters above sea level (optional)
     *   "callsign": "DL0ABC",     // Station callsign (required)
     *   "hardware_id": "RTL-SDR-v3",  // Hardware identifier (required)
     *   "minimum_elevation": 10.0,    // Minimum elevation in degrees (optional, default: 0)
     *   "az": 0.0,                // Initial azimuth in degrees (optional, default: 0)
     *   "el": 0.0                 // Initial elevation in degrees (optional, default: 0)
     * }
     * </pre>
     * <p>
     * <strong>Coordinate System:</strong>
     * <ul>
     * <li><strong>Latitude:</strong> -90 to +90 degrees (negative = South, positive
     * = North)</li>
     * <li><strong>Longitude:</strong> -180 to +180 degrees (negative = West,
     * positive = East)</li>
     * <li><strong>Altitude:</strong> Meters above sea level</li>
     * <li><strong>Azimuth:</strong> 0-360 degrees (0 = North, 90 = East, 180 =
     * South, 270 = West)</li>
     * <li><strong>Elevation:</strong> 0-90 degrees (0 = horizon, 90 = zenith)</li>
     * </ul>
     * <p>
     * <strong>Example Values:</strong>
     * 
     * <pre>{@code
     * // Ground station in Würzburg, Germany
     * Latitude: 49.7913°N (49.7913)
     * Longitude: 9.9534°E (9.9534)
     * Altitude: 180m
     * Callsign: DL0ZFT
     * Hardware: RTL-SDR v3
     * Min Elevation: 10° (ignore satellites below 10 degrees)
     * 
     * // Ground station in California, USA
     * Latitude: 34.0522°N (34.0522)
     * Longitude: 118.2437°W (-118.2437)
     * Altitude: 100m
     * Callsign: W6ABC
     * Hardware: LimeSDR
     * Min Elevation: 5°
     * }</pre>
     */
    public class ConfigGroundStation {
        private Double latitude;
        private Double longitude;
        private Double altitude;
        private String callsign;
        private String hardware;
        private double minimumElevation = 0;
        private double az = 0.0;
        private double el = 0.0;

        /**
         * Formats the latitude with cardinal direction (N/S) for display.
         * <p>
         * Converts the numeric latitude to a human-readable string with the appropriate
         * cardinal direction. Positive values get 'N' suffix, negative values get 'S'
         * suffix with absolute value.
         * <p>
         * <strong>Example Output:</strong>
         * 
         * <pre>{@code
         * latitude = 49.7913  → "49.7913N"
         * latitude = -34.0522 → "34.0522S"
         * latitude = 0.0      → "0.0N"
         * }</pre>
         *
         * @return formatted latitude string with cardinal direction (e.g., "49.7913N"
         *         or "34.0522S")
         */
        public String getFormatLatitude() {
            if (latitude > 0)
                return latitude + "N";
            else
                return Math.abs(latitude) + "S";
        }

        /**
         * Formats the longitude with cardinal direction (E/W) for display.
         * <p>
         * Converts the numeric longitude to a human-readable string with the
         * appropriate cardinal direction. Positive values get 'E' suffix, negative
         * values get 'W' suffix with absolute value.
         * <p>
         * <strong>Example Output:</strong>
         * 
         * <pre>{@code
         * longitude = 9.9534    → "9.9534E"
         * longitude = -118.2437 → "118.2437W"
         * longitude = 0.0       → "0.0E"
         * }</pre>
         *
         * @return formatted longitude string with cardinal direction (e.g., "9.9534E"
         *         or "118.2437W")
         */
        public String getFormatLongitude() {
            if (longitude > 0)
                return longitude + "E";
            else
                return Math.abs(longitude) + "W";
        }

        // Getters

        /**
         * Returns the ground station latitude in decimal degrees.
         * <p>
         * Range: -90 to +90 degrees (negative = South, positive = North). This is a
         * required field and will not be null after successful validation.
         *
         * @return latitude in decimal degrees; never null after validation
         */
        public Double getLatitude() { return latitude; }

        /**
         * Returns the ground station longitude in decimal degrees.
         * <p>
         * Range: -180 to +180 degrees (negative = West, positive = East). This is a
         * required field and will not be null after successful validation.
         *
         * @return longitude in decimal degrees; never null after validation
         */
        public Double getLongitude() { return longitude; }

        /**
         * Returns the ground station altitude in meters above sea level.
         * <p>
         * Used for accurate satellite range and elevation calculations. May be null if
         * not specified in configuration.
         *
         * @return altitude in meters, or null if not configured
         */
        public Double getAltitude() { return altitude; }

        /**
         * Returns the callsign identifier for the ground station.
         * <p>
         * Typically a ham radio callsign or station identifier. Used for station
         * identification in network protocols and logging. This is a required field and
         * will not be null after successful validation.
         *
         * @return callsign string (e.g., "DL0ABC"); never null after validation
         */
        public String getCallsign() { return callsign; }

        /**
         * Returns the hardware identifier for the ground station.
         * <p>
         * Identifies the SDR hardware or receiver type. Used for hardware-specific
         * configuration and capabilities reporting. This is a required field and will
         * not be null after successful validation.
         *
         * @return hardware ID string (e.g., "RTL-SDR-v3", "LimeSDR"); never null after
         *         validation
         */
        public String getHardware() { return hardware; }

        /**
         * Returns the minimum elevation angle for satellite tracking.
         * <p>
         * Satellites below this elevation angle are ignored to avoid low-quality
         * reception due to obstacles, atmospheric effects, or antenna limitations.
         * Typical values range from 0° (track to horizon) to 15° (require clear view).
         *
         * @return minimum elevation in degrees; default is 0.0 if not configured
         */
        public double getMinimumElevation() { return minimumElevation; }

        /**
         * Returns the azimuth angle setting.
         * <p>
         * May represent initial antenna position or fixed azimuth for non-rotatable
         * antennas. Range: 0-360 degrees (0 = North, 90 = East, 180 = South, 270 =
         * West).
         *
         * @return azimuth in degrees; default is 0.0 if not configured
         */
        public double getAz() { return az; }

        /**
         * Returns the elevation angle setting.
         * <p>
         * May represent initial antenna position or fixed elevation for non-rotatable
         * antennas. Range: 0-90 degrees (0 = horizon, 90 = zenith).
         *
         * @return elevation in degrees; default is 0.0 if not configured
         */
        public double getEl() { return el; }
    }

    /**
     * Configuration for Ground Station Network (GSN) system connectivity and
     * operation mode.
     * <p>
     * This inner class specifies how the ground station connects to the satellite
     * tracking network and operates. The system supports two mutually exclusive
     * modes:
     * <ul>
     * <li><strong>Registry mode:</strong> Connect to a registry server for full
     * mission and announcer discovery</li>
     * <li><strong>Announcer mode:</strong> Connect directly to a specific announcer
     * endpoint for single-mission operation</li>
     * </ul>
     * <p>
     * <strong>JSON Mapping:</strong> This class maps to the {@code gsn_system}
     * section:
     * 
     * <pre>
     * "gsn_system": {
     *   "registry_address": "http://server.com:9000",  // OR announcer_address (required)
     *   "announcer_address": null,                     // OR registry_address (required)
     *   "timing_offset": 0,                            // Optional, default: 0
     *   "test_mode": false                             // Optional, default: false
     * }
     * </pre>
     * <p>
     * <strong>Exactly one of {@code registry_address} or {@code announcer_address}
     * must be set, but not both.</strong>
     */
    public class ConfigGSNSystem {
        private String registryAddress;
        private String announcerAddress;
        private long timingOffset;
        private boolean testMode;

        // Getters

        /**
         * Returns the registry server address for full network discovery.
         * <p>
         * When set, the system operates in registry mode, connecting to a registry
         * server to discover available missions and announcers. The registry provides
         * the complete satellite tracking network topology.
         * <p>
         * <strong>Mutual Exclusivity:</strong> If this is set,
         * {@link #getAnnouncerAddress()} must be null.
         * <p>
         * <strong>URL Format:</strong> {@code "http://hostname:port"} or
         * {@code "https://hostname:port"}
         * <p>
         * <strong>Example:</strong> {@code "http://registry.example.com:9000"}
         *
         * @return registry address URL, or null if announcer mode is used
         */
        public String getRegistryAddress() { return registryAddress; }

        /**
         * Returns the announcer server address for direct connection mode.
         * <p>
         * When set, the system operates in announcer mode, connecting directly to a
         * specific announcer endpoint. This mode is useful for single-mission
         * operations or when the registry is unavailable.
         * <p>
         * <strong>Mutual Exclusivity:</strong> If this is set,
         * {@link #getRegistryAddress()} must be null.
         * <p>
         * <strong>URL Format:</strong> {@code "http://hostname:port/announcer/id/"} or
         * similar
         * <p>
         * <strong>Example:</strong>
         * {@code "http://announcer.example.com:9000/announcer/primary/"}
         *
         * @return announcer address URL, or null if registry mode is used
         */
        public String getAnnouncerAddress() { return announcerAddress; }

        /**
         * Returns the timing offset for system clock synchronization.
         * <p>
         * Adjusts for clock skew between the ground station and network servers.
         * Positive values add delay, negative values subtract delay. Used for precise
         * timing in packet reception and transmission scheduling.
         *
         * @return timing offset in milliseconds; default is 0
         */
        public long getTimingOffset() { return timingOffset; }

        /**
         * Returns whether the system is running in test mode.
         * <p>
         * Test mode may enable synthetic TLEs, simulated data, or other testing
         * features depending on system implementation.
         *
         * @return true if test mode is enabled, false for normal operation; default is
         *         false
         */
        public boolean getTestMode() { return testMode; }
    }

    /**
     * Configuration for data fetching rates from network sources.
     * <p>
     * Specifies how frequently the system should poll various endpoints for
     * updates. Fetch rates balance between data freshness and network/CPU load.
     * <p>
     * <strong>JSON Mapping:</strong> Maps to the {@code fetcher} section:
     * 
     * <pre>
     * "fetcher": {
     *   "rates": {
     *     "registry": 30.0,        // Optional, default: 30.0 seconds
     *     "announcer": 10.0,       // Optional, default: 10.0 seconds
     *     "active_session": 0.1    // Optional, default: 0.1 seconds
     *   }
     * }
     * </pre>
     */
    public class ConfigFetcher {

        /**
         * Timing configuration for registry, announcer, and active session updates.
         * <p>
         * Specifies polling intervals for different data sources. Lower values provide
         * fresher data but increase network traffic and CPU load.
         * <p>
         * <strong>Recommended Values:</strong>
         * <ul>
         * <li><strong>Registry:</strong> 30-60 seconds (slow-changing mission/announcer
         * topology)</li>
         * <li><strong>Announcer:</strong> 10-30 seconds (session configurations)</li>
         * <li><strong>Active session:</strong> 0.1-1.0 seconds (real-time packet
         * data)</li>
         * </ul>
         */
        public class FetchRates {
            private double registry = 30.0;
            private double announcer = 10.0;
            private double activeSession = 0.1;

            // Getters

            /**
             * Returns the registry fetch rate in seconds.
             * <p>
             * How often to poll the registry server for mission and announcer updates.
             * Registry data changes infrequently, so longer intervals are appropriate.
             *
             * @return fetch interval in seconds; default is 30.0
             */
            public double getRegistry() { return registry; }

            /**
             * Returns the announcer fetch rate in seconds.
             * <p>
             * How often to poll announcers for session configuration updates. Session
             * configurations change more frequently than registry topology but less
             * frequently than packet data.
             *
             * @return fetch interval in seconds; default is 10.0
             */
            public double getAnnouncer() { return announcer; }

            /**
             * Returns the active session update rate in seconds.
             * <p>
             * How often to poll active sessions for new packet data. This should be fast
             * for real-time data reception but not so fast as to overwhelm the system.
             *
             * @return fetch interval in seconds; default is 0.1 (100ms)
             */
            public double getActiveSession() { return activeSession; }
        }

        private FetchRates rates = new FetchRates();

        // Getters

        /**
         * Returns the fetch rates configuration.
         *
         * @return FetchRates instance with timing settings; never null
         */
        public FetchRates getRates() { return rates; }
    }

    /**
     * Configuration for signal routing and doppler correction.
     * <p>
     * Controls how signals are processed, routed, and corrected for doppler shift
     * caused by satellite motion.
     * <p>
     * <strong>JSON Mapping:</strong> Maps to the {@code router} section:
     * 
     * <pre>
     * "router": {
     *   "tuning_offset": 0.0,                 // Optional, default: 0.0 Hz
     *   "managed_flowgraphs": true,           // Optional, default: true
     *   "doppler_update_rate": 5.0,           // Optional, default: 5.0 Hz
     *   "mirror_uplink_to_downlink": true     // Optional, default: true
     * }
     * </pre>
     */
    public class ConfigRouter {
        private float tuningOffset = 0f;
        private boolean managedFlowgraphs = true;
        private double dopplerUpdateRate = 5.0;
        private boolean mirrorUplinkToDownlink = true;

        // Getters

        /**
         * Returns the tuning frequency offset in Hz.
         * <p>
         * Compensates for SDR oscillator inaccuracies or intentional frequency shifts.
         * Positive values shift the tuning frequency higher, negative values lower.
         *
         * @return tuning offset in Hz; default is 0.0
         */
        public float getTuningOffset() { return tuningOffset; }

        /**
         * Returns whether flowgraphs are managed automatically by the system.
         * <p>
         * When true, the system automatically creates and configures signal processing
         * flowgraphs for active sessions. When false, flowgraphs must be managed
         * manually.
         *
         * @return true if managed automatically, false for manual management; default
         *         is true
         */
        public boolean getManagedFlowgraphs() { return managedFlowgraphs; }

        /**
         * Returns the doppler correction update rate in Hz.
         * <p>
         * How frequently doppler shift corrections are recalculated and applied. Higher
         * rates provide smoother tracking but increase CPU load. Typical range: 1-10
         * Hz.
         *
         * @return update rate in Hz; default is 5.0
         */
        public double getDopplerUpdateRate() { return dopplerUpdateRate; }

        /**
         * Returns whether uplink doppler corrections are mirrored to downlink.
         * <p>
         * When true, uplink doppler corrections are automatically applied to downlink
         * frequencies assuming symmetric doppler shift. When false, uplink and downlink
         * corrections are calculated independently.
         *
         * @return true if mirroring is enabled, false otherwise; default is true
         */
        public boolean getMirrorUplinkToDownlink() { return mirrorUplinkToDownlink; }
    }

    /**
     * Configuration for debug output options.
     * <p>
     * Controls what debug information is logged during system operation. Useful for
     * troubleshooting and development.
     * <p>
     * <strong>JSON Mapping:</strong> Maps to the {@code debug} section:
     * 
     * <pre>
     * "debug": {
     *   "tx": false,      // Optional, default: false
     *   "rx": false,      // Optional, default: false
     *   "trace": false,   // Optional, default: false
     *   "silent": false   // Optional, default: false
     * }
     * </pre>
     * <p>
     * <strong>Debug Levels:</strong>
     * <ul>
     * <li><strong>silent:</strong> No output (overrides other flags)</li>
     * <li><strong>normal:</strong> All flags false (standard logging only)</li>
     * <li><strong>tx/rx:</strong> Detailed transmit/receive logging</li>
     * <li><strong>trace:</strong> Verbose trace-level logging (very detailed)</li>
     * </ul>
     */
    public class ConfigDebug {
        private boolean tx;
        private boolean rx;
        private boolean trace;
        private boolean silent;

        // Getters

        /**
         * Returns whether transmit (TX) debug output is enabled.
         * <p>
         * When enabled, logs detailed information about outbound transmissions
         * including timing, power levels, and data content.
         *
         * @return true if TX debugging is enabled, false otherwise; default is false
         */
        public boolean getTx() { return tx; }

        /**
         * Returns whether receive (RX) debug output is enabled.
         * <p>
         * When enabled, logs detailed information about received signals including
         * signal strength, demodulation, and packet decoding.
         *
         * @return true if RX debugging is enabled, false otherwise; default is false
         */
        public boolean getRx() { return rx; }

        /**
         * Returns whether trace-level debug output is enabled.
         * <p>
         * When enabled, logs very detailed trace information about all system
         * operations. This generates significant log volume and may impact performance.
         *
         * @return true if trace debugging is enabled, false otherwise; default is false
         */
        public boolean getTrace() { return trace; }

        /**
         * Returns whether silent mode (no debug output) is enabled.
         * <p>
         * When enabled, suppresses all debug output regardless of other debug flag
         * settings. Useful for production deployments where logging overhead should be
         * minimized.
         *
         * @return true if silent mode is enabled, false otherwise; default is false
         */
        public boolean getSilent() { return silent; }
    }

    private ConfigGSNSystem gsnSystem = new ConfigGSNSystem();
    private ConfigGroundStation groundStation;
    private ConfigFetcher fetcher = new ConfigFetcher();
    private ConfigRouter router = new ConfigRouter();
    private ConfigDebug debug = new ConfigDebug();
    private int[] override;

    /**
     * Loads, parses, and validates the system configuration from
     * {@code config.json}.
     * <p>
     * This is the primary entry point for configuration loading. It performs the
     * following operations:
     * <ol>
     * <li>Reads {@code config.json} from the current working directory</li>
     * <li>Parses JSON content using Gson</li>
     * <li>Validates all required fields are present</li>
     * <li>Validates mutual exclusivity constraints</li>
     * <li>Logs configuration summary (on first successful load only)</li>
     * <li>Returns the validated configuration object</li>
     * </ol>
     * <p>
     * <strong>File Location:</strong> The configuration file must be named
     * {@code config.json} and located in the current working directory (the
     * directory from which the application is launched).
     * <p>
     * <strong>Typical Usage:</strong>
     * 
     * <pre>{@code
     * public static void main(String[] args) {
     *     try {
     *         // Load configuration (throws RuntimeException on error)
     *         Config config = Config.get();
     * 
     *         // Use configuration
     *         initializeSystem(config);
     * 
     *     }
     *     catch (RuntimeException e) {
     *         System.err.println("Configuration error: " + e.getMessage());
     *         System.exit(1);
     *     }
     * }
     * }</pre>
     * <p>
     * <strong>Validation Checks:</strong>
     * <ul>
     * <li>{@code ground_station} object must be present</li>
     * <li>{@code ground_station/lat} must be present</li>
     * <li>{@code ground_station/long} must be present</li>
     * <li>{@code ground_station/callsign} must be present</li>
     * <li>{@code ground_station/hardware_id} must be present</li>
     * <li>Either {@code gsn_system/registry_address} OR
     * {@code gsn_system/announcer_address} must be present</li>
     * <li>Both registry_address and announcer_address cannot be present
     * simultaneously</li>
     * </ul>
     * <p>
     * <strong>Error Messages:</strong>
     * 
     * <pre>
     * File not found:
     *   "A Config is required to run TIMGSN, the file "config.json" was not found!"
     * 
     * Malformed numbers:
     *   "Config was malformed for [field description]"
     * 
     * Invalid JSON:
     *   "Config JSON was malformed and failed parsing"
     * 
     * Missing field:
     *   "The required field "ground_station/lat" is missing or malformed in the config!"
     * 
     * Mutual exclusivity:
     *   "The config must at least contain one of "gsn_system/registry_address" or
     *    "gsn_system/announcer_address", both are missing or malformed"
     *   
     *   "The config can not contain both "gsn_system/registry_address" and
     *    "gsn_system/announcer_address""
     * </pre>
     * <p>
     * <strong>First Load Logging:</strong> On the first successful configuration
     * load, the system logs a summary of the loaded configuration including
     * location, callsign, network addresses, and key settings. Subsequent loads (if
     * any) do not log to avoid log spam.
     * <p>
     * <strong>Character Encoding:</strong> The configuration file is read as UTF-8.
     * Ensure the file is saved with UTF-8 encoding to avoid parsing errors with
     * special characters.
     *
     * @return loaded and validated {@link Config} instance; never null
     * @throws RuntimeException if the configuration file is missing, malformed, or
     *                          fails validation. The exception message provides
     *                          detailed information about the specific error
     * @see #validateConfig(Config)
     */
    public static Config get() {
        String path = "config.json";
        try {
            String json = new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8);
            Gson gson = WebRequestUtility.createDefaultGson();
            Config config = gson.fromJson(json, Config.class);
            validateConfig(config);
            return config;
        }
        catch (IOException e) {
            throw new RuntimeException(
                "A Config is required to run TIMGSN, the file \"" + path + "\" was not found!");
        }
        catch (NumberFormatException e) {
            throw new RuntimeException(
                "Config was malformed " + e.getMessage().replace("For input", "for"));
        }
        catch (JsonSyntaxException e) {
            throw new RuntimeException("Config JSON was malformed and failed parsing");
        }
    }

    private static boolean printConfig = true;

    /**
     * Validates that all mandatory configuration fields are present and constraints
     * are satisfied.
     * <p>
     * This private method is called by {@link #get()} after parsing to ensure the
     * configuration is complete and internally consistent. On first successful
     * validation, logs a configuration summary.
     * <p>
     * <strong>Validation Rules:</strong>
     * <ol>
     * <li>ground_station section must exist</li>
     * <li>Required ground station fields must be present: lat, long, callsign,
     * hardware_id</li>
     * <li>Exactly one of registry_address or announcer_address must be set</li>
     * </ol>
     * <p>
     * <strong>First Load Logging:</strong> Uses a static flag to ensure
     * configuration is logged only once, preventing duplicate log entries if
     * {@link #get()} is called multiple times.
     *
     * @param config configuration instance to validate; must not be null
     * @throws RuntimeException if validation fails with a descriptive error message
     * @see #throwFieldMissing(String)
     * @see #throwAtLeastOne(String, String)
     * @see #throwNotBoth(String, String)
     */
    private static void validateConfig(Config config) {
        if (config.groundStation == null)
            throwFieldMissing("ground_station");
        if (config.groundStation.getLatitude() == null)
            throwFieldMissing("ground_station/lat");
        if (config.groundStation.getLongitude() == null)
            throwFieldMissing("ground_station/long");
        if (config.groundStation.getCallsign() == null)
            throwFieldMissing("ground_station/callsign");
        if (config.groundStation.getHardware() == null)
            throwFieldMissing("ground_station/hardware_id");

        if (config.gsnSystem.getRegistryAddress() == null
            && config.gsnSystem.getAnnouncerAddress() == null)
            throwAtLeastOne("gsn_system/registry_address", "gsn_system/announcer_address");
        if (config.gsnSystem.getRegistryAddress() != null
            && config.gsnSystem.getAnnouncerAddress() != null)
            throwNotBoth("gsn_system/registry_address", "gsn_system/announcer_address");
        if (printConfig) {
            printConfig = false;
            config.printConfig();
        }
    }

    /**
     * Throws a runtime exception indicating a required configuration field is
     * missing.
     * <p>
     * This utility method provides consistent error messaging for missing field
     * validation failures. Use forward slashes to indicate nested fields (e.g.,
     * "ground_station/latitude").
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * if (config.groundStation.getLatitude() == null)
     *     throwFieldMissing("ground_station/lat");
     * 
     * // Throws: "The required field "ground_station/lat" is missing or malformed
     * // in the config!"
     * }</pre>
     *
     * @param fieldName the name of the missing field using "/" for nested paths
     *                  (e.g., "ground_station/lat")
     * @throws RuntimeException always thrown with descriptive error message
     */
    public static void throwFieldMissing(String fieldName) {
        throw new RuntimeException(
            "The required field \"" + fieldName + "\" is missing or malformed in the config!");
    }

    /**
     * Throws a runtime exception indicating at least one of two fields must be
     * present.
     * <p>
     * This utility method is used for validation of mutually required fields where
     * at least one must be specified. Used for the
     * registry_address/announcer_address validation.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * if (address1 == null && address2 == null)
     *     throwAtLeastOne("gsn_system/registry_address", "gsn_system/announcer_address");
     * 
     * // Throws: "The config must at least contain one of
     * // "gsn_system/registry_address"
     * // or "gsn_system/announcer_address", both are missing or malformed"
     * }</pre>
     *
     * @param field1 the name of the first field
     * @param field2 the name of the second field
     * @throws RuntimeException always thrown with descriptive error message
     */
    public static void throwAtLeastOne(String field1, String field2) {
        throw new RuntimeException("The config must at least contain one of \"" + field1
            + "\" or \"" + field2 + "\", both are missing or malformed");
    }

    /**
     * Throws a runtime exception indicating both fields cannot be present
     * simultaneously.
     * <p>
     * This utility method is used for validation of mutually exclusive fields where
     * only one can be specified. Used for the registry_address/announcer_address
     * validation.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * if (address1 != null && address2 != null)
     *     throwNotBoth("gsn_system/registry_address", "gsn_system/announcer_address");
     * 
     * // Throws: "The config can not contain both "gsn_system/registry_address"
     * // and "gsn_system/announcer_address""
     * }</pre>
     *
     * @param field1 the name of the first field
     * @param field2 the name of the second field
     * @throws RuntimeException always thrown with descriptive error message
     */
    public static void throwNotBoth(String field1, String field2) {
        throw new RuntimeException(
            "The config can not contain both \"" + field1 + "\" and \"" + field2 + "\"");
    }

    /**
     * Logs a human-readable summary of the loaded and validated configuration.
     * <p>
     * Called automatically by {@link #validateConfig(Config)} on first successful
     * configuration load. Outputs key configuration values including location,
     * callsign, network addresses, and system settings.
     * <p>
     * <strong>Example Output:</strong>
     * 
     * <pre>
     * Loaded and validated config: 
     * Ground station location: 49.7913N 9.9534E 180.0
     * Min. Elevation: 10.0
     * Callsign: DL0ABC
     * Hardware: RTL-SDR-v3
     * RegistryAddress: http://registry.example.com:9000
     * AnnouncerAddress: null
     * TimingOffset: 0
     * TestMode: false
     * </pre>
     */
    public void printConfig() {
        var info = "Loaded and validated config: \n" +
            "Ground station location: " +
            this.groundStation.getFormatLatitude() + " " +
            this.groundStation.getFormatLongitude() + " " + this.groundStation.getAltitude() + "\n"
            +
            "Min. Elevation: " + this.groundStation.getMinimumElevation() + "\n" +
            "Callsign: " + this.groundStation.getCallsign() + "\n" +
            "Hardware: " + this.groundStation.getHardware() + "\n" +
            "RegistryAddress: " + this.gsnSystem.getRegistryAddress() + "\n" +
            "AnnouncerAddress: " + this.gsnSystem.getAnnouncerAddress() + "\n" +
            "TimingOffset: " + this.gsnSystem.getTimingOffset() + "\n" +
            "TestMode: " + this.gsnSystem.getTestMode() + "\n";
        DebugLogger.printLogString(info);
    }

    // Getters

    /**
     * Returns the GSN system configuration section.
     *
     * @return ConfigGSNSystem instance with network settings; never null
     */
    public ConfigGSNSystem getGsnSystem() { return gsnSystem; }

    /**
     * Returns the ground station configuration section.
     *
     * @return ConfigGroundStation instance with location and hardware settings;
     *         never null after successful validation
     */
    public ConfigGroundStation getGroundStation() { return groundStation; }

    /**
     * Returns the fetcher configuration section.
     *
     * @return ConfigFetcher instance with fetch rate settings; never null
     */
    public ConfigFetcher getFetcher() { return fetcher; }

    /**
     * Returns the router configuration section.
     *
     * @return ConfigRouter instance with routing and doppler settings; never null
     */
    public ConfigRouter getRouter() { return router; }

    /**
     * Returns the debug configuration section.
     *
     * @return ConfigDebug instance with debug output settings; never null
     */
    public ConfigDebug getDebug() { return debug; }

    /**
     * Returns the override configuration array.
     * <p>
     * Purpose and format of override values are implementation-specific.
     *
     * @return array of override values, or null if not configured
     */
    public int[] getOverride() { return override; }
}
