/*
 * @(#)Config.java 1.0 2025/11/19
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

import utility.WebRequestUtility;
import utility.debug.DebugLogger;

/**
 * Class providing the data-driven representation of the config file in code.
 *
 * @version 1.0 19 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class Config {
    public class ConfigGroundStation {
        private Double latitude;
        private Double longitude;
        private Double altitude;
        private String callsign;
        private String hardware;
        private double minimumElevation = 0;
        private double az = 0.0;
        private double el = 0.0;

        public String getFormatLatitude() {
            if (latitude > 0)
                return latitude + "N";
            else
                return Math.abs(latitude) + "S";
        }

        public String getFormatLongitude() {
            if (longitude > 0)
                return longitude + "E";
            else
                return Math.abs(longitude) + "W";
        }

        // Getters
        public Double getLatitude() { return latitude; }
        public Double getLongitude() { return longitude; }
        public Double getAltitude() { return altitude; }
        public String getCallsign() { return callsign; }
        public String getHardware() { return hardware; }
        public double getMinimumElevation() { return minimumElevation; }
        public double getAz() { return az; }
        public double getEl() { return el; }
    }

    public class ConfigGSNSystem {
        private String registryAddress;
        private String announcerAddress;
        private long timingOffset;
        private boolean testMode;

        // Getters
        public String getRegistryAddress() { return registryAddress; }
        public String getAnnouncerAddress() { return announcerAddress; }
        public long getTimingOffset() { return timingOffset; }
        public boolean getTestMode() { return testMode; }
    }

    public class ConfigFetcher {

        /**
         * Fetch timing configuration for registry, announcer and active session
         * updates.
         */
        public class FetchRates {
            private double registry = 30.0;
            private double announcer = 10.0;
            private double activeSession = 0.1;

            // Getters
            public double getRegistry() { return registry; }
            public double getAnnouncer() { return announcer; }
            public double getActiveSession() { return activeSession; }
        }

        private FetchRates rates = new FetchRates();

        // Getters
        public FetchRates getRates() { return rates; }
    }

    public class ConfigRouter {
        private float tuningOffset = 0f;
        private boolean managedFlowgraphs = true;
        private double dopplerUpdateRate = 5.0;
        private boolean mirrorUplinkToDownlink = true;

        // Getters
        public float getTuningOffset() { return tuningOffset; }
        public boolean getManagedFlowgraphs() { return managedFlowgraphs; }
        public double getDopplerUpdateRate() { return dopplerUpdateRate; }
        public boolean getMirrorUplinkToDownlink() { return mirrorUplinkToDownlink; }
    }

    public class ConfigDebug {
        private boolean tx;
        private boolean rx;
        private boolean trace;
        private boolean silent;

        // Getters
        public boolean getTx() { return tx; }
        public boolean getRx() { return rx; }
        public boolean getTrace() { return trace; }
        public boolean getSilent() { return silent; }
    }

    private ConfigGSNSystem gsnSystem = new ConfigGSNSystem();
    private ConfigGroundStation groundStation;
    private ConfigFetcher fetcher = new ConfigFetcher();
    private ConfigRouter router = new ConfigRouter();
    private ConfigDebug debug = new ConfigDebug();
    private int[] override;

    /**
     * Loads {@code config.json} from the working directory, parses it into a
     * {@code Config}, validates required fields and returns the result.
     *
     * @return loaded and validated configuration
     * @throws RuntimeException if the file is missing or malformed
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
     * Checks that mandatory config fields are present and that exactly one of
     * {@code registryAddress} or {@code announcerAddress} is set. On first
     * successful validation, the configuration is logged.
     *
     * @param config configuration instance to validate
     * @throws RuntimeException if required fields are missing or inconsistent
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

    public static void throwFieldMissing(String fieldName) {
        throw new RuntimeException(
            "The required field \"" + fieldName + "\" is missing or malformed in the config!");
    }

    public static void throwAtLeastOne(String field1, String field2) {
        throw new RuntimeException("The config must at least contain one of \"" + field1
            + "\" or \"" + field2 + "\", both are missing or malformed");
    }

    public static void throwNotBoth(String field1, String field2) {
        throw new RuntimeException(
            "The config can not contain both \"" + field1 + "\" and \"" + field2 + "\"");
    }

    /**
     * Logs a human-readable summary of the loaded and validated configuration.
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
    public ConfigGSNSystem getGsnSystem() { return gsnSystem; }
    public ConfigGroundStation getGroundStation() { return groundStation; }
    public ConfigFetcher getFetcher() { return fetcher; }
    public ConfigRouter getRouter() { return router; }
    public ConfigDebug getDebug() { return debug; }
    public int[] getOverride() { return override; }
}
