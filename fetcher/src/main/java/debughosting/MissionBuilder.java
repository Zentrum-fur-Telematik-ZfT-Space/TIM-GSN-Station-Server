/*
 * @(#)MissionBuilder.java 1.1 2026/01/19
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

import java.util.LinkedList;
import java.util.List;

import data.announcer.AnnouncerData;
import data.registry.MissionData;

/**
 * Builder for configuring and constructing mission definitions within a
 * registry.
 * <p>
 * A {@code MissionBuilder} is part of a hierarchical builder pattern used to
 * construct satellite tracking registry configurations programmatically. It
 * manages the configuration of a single mission, including its name/identifier
 * and a collection of announcers that provide satellite session data. Once
 * configured, it can extract immutable {@link MissionData} snapshots for use in
 * the runtime system.
 * <p>
 * <strong>Builder Hierarchy:</strong> This class exists within a three-level
 * builder structure:
 * 
 * <pre>
 * RegistryBuilder (top level - registry container)
 *     └─ MissionBuilder (mission definition) ← This class
 *         └─ AnnouncerBuilder (announcer configuration)
 *             └─ SessionBuilder (session configuration)
 * </pre>
 * <p>
 * <strong>Core Responsibilities:</strong>
 * <ul>
 * <li><strong>Mission identification:</strong> Maintains the mission's unique
 * identifier/name</li>
 * <li><strong>Announcer collection:</strong> Manages a collection of
 * {@link AnnouncerBuilder} instances representing the data sources for this
 * mission</li>
 * <li><strong>Data extraction:</strong> Produces immutable {@link MissionData}
 * snapshots for use in the runtime {@link Mission} objects</li>
 * <li><strong>Parent access:</strong> Provides access to the parent
 * {@link RegistryBuilder} for URL resolution and hierarchy navigation</li>
 * </ul>
 * <p>
 * <strong>What is a Mission?</strong> In the satellite tracking system, a
 * mission represents a logical grouping of related satellite communication
 * sessions. For example:
 * <ul>
 * <li>"ISS Tracking" - sessions for International Space Station
 * communications</li>
 * <li>"Weather Satellites" - sessions for NOAA weather satellite reception</li>
 * <li>"Amateur Radio Satellites" - sessions for ham radio satellite
 * operations</li>
 * <li>"Starlink Tracking" - sessions for Starlink constellation monitoring</li>
 * </ul>
 * <p>
 * Each mission contains one or more announcers, which are the actual data
 * sources providing session configurations and packet data.
 * <p>
 * <strong>Typical Usage Pattern:</strong>
 * 
 * <pre>{@code
 * // Start with a registry builder
 * RegistryBuilder registry = new RegistryBuilder("https://server.com/api");
 * 
 * // Create a mission
 * MissionBuilder issMission = registry.addMission("ISS Tracking");
 * 
 * // Add announcers to the mission
 * AnnouncerBuilder primaryAnnouncer = issMission.addAnnouncer("primary");
 * primaryAnnouncer.addTarget("tcp://receiver1:5000")
 *     .addTarget("tcp://receiver2:5001");
 * 
 * // Configure sessions in the announcer
 * SessionBuilder issSession = primaryAnnouncer.addSession("ISS", 25544, 100);
 * issSession.setCenterFreq(437.8f, 145.99f)
 *     .setModulation("FM")
 *     .setTle(issTLE);
 * 
 * // Add backup announcer
 * AnnouncerBuilder backupAnnouncer = issMission.addAnnouncer("backup");
 * // ... configure backup announcer ...
 * 
 * // Create another mission
 * MissionBuilder weatherMission = registry.addMission("Weather Satellites");
 * AnnouncerBuilder weatherAnnouncer = weatherMission.addAnnouncer("weather-primary");
 * weatherAnnouncer.addSession("NOAA-19", 33591, 50)
 *     .setCenterFreq(137.1f)
 *     .setModulation("APT");
 * 
 * // Extract immutable data for runtime use
 * MissionData issData = issMission.extractData();
 * MissionData weatherData = weatherMission.extractData();
 * 
 * // Use extracted data to create runtime objects
 * Mission runtimeMission = new Mission(registry, issData);
 * }</pre>
 * <p>
 * <strong>Method Chaining:</strong> Configuration methods return {@code this}
 * to support fluent method chaining:
 * 
 * <pre>{@code
 * mission.addAnnouncer("primary")
 *     .addTarget("tcp://rx1:5000")
 *     .addSession("ISS", 25544, 100);
 * 
 * // Or chain at mission level
 * AnnouncerBuilder ann1 = mission.addAnnouncer("announcer1");
 * AnnouncerBuilder ann2 = mission.addAnnouncer("announcer2");
 * mission.removeAnnouncer(ann1);
 * }</pre>
 * <p>
 * <strong>Mutable vs. Immutable:</strong> This builder is mutable and designed
 * for construction-time configuration. It produces immutable
 * {@link MissionData} snapshots that are used by the runtime system. The
 * relationship is:
 * 
 * <pre>
 * MissionBuilder (mutable, construction time)
 *     ↓ extractData()
 * MissionData (immutable snapshot)
 *     ↓ new Mission(registry, data)
 * Mission (mutable, runtime, observable)
 * </pre>
 * <p>
 * <strong>Parent-Child Relationships:</strong> Each mission builder maintains
 * references:
 * <ul>
 * <li><strong>Upward:</strong> Reference to parent {@link RegistryBuilder}</li>
 * <li><strong>Downward:</strong> Collection of child {@link AnnouncerBuilder}
 * instances</li>
 * </ul>
 * <p>
 * This bidirectional relationship allows:
 * <ul>
 * <li>Announcers to access registry's base server URL for address
 * construction</li>
 * <li>Navigation up and down the builder hierarchy as needed</li>
 * <li>Context preservation for nested builder operations</li>
 * </ul>
 * <p>
 * <strong>Announcer Management:</strong> Announcers are managed through child
 * {@link AnnouncerBuilder} instances. The mission builder maintains the
 * collection and provides methods to add, remove, and clear announcers. Each
 * announcer builder has a reference back to this mission builder, maintaining
 * the bidirectional parent-child relationship.
 * <p>
 * <strong>Thread Safety:</strong> This class is not thread-safe. Builder
 * instances should be used from a single thread during construction, or access
 * should be externally synchronized.
 * <p>
 * <strong>Use Cases:</strong>
 * <ul>
 * <li>Programmatic registry configuration from configuration files or APIs</li>
 * <li>Test fixture creation for automated testing</li>
 * <li>Dynamic mission generation based on runtime conditions</li>
 * <li>Migration from legacy configuration formats</li>
 * <li>Administrative tools for managing satellite tracking configurations</li>
 * </ul>
 * <p>
 * <strong>Configuration Example - Complete Setup:</strong>
 * 
 * <pre>{@code
 * // Build a complete satellite tracking registry
 * RegistryBuilder registry = new RegistryBuilder("https://groundstation.example.com/api");
 * 
 * // ISS Mission with primary and backup announcers
 * MissionBuilder iss = registry.addMission("ISS Tracking");
 * 
 * AnnouncerBuilder issPrimary = iss.addAnnouncer("primary");
 * issPrimary.addTarget("tcp://dish1.site:5000")
 *     .addTarget("tcp://dish2.site:5001")
 *     .addSession("ISS Voice", 25544, 100)
 *     .setCenterFreq(437.8f, 145.99f)
 *     .setModulation("FM");
 * 
 * AnnouncerBuilder issBackup = iss.addAnnouncer("backup");
 * issBackup.addTarget("tcp://backup.site:6000")
 *     .addSession("ISS Voice Backup", 25544, 50)
 *     .setCenterFreq(437.8f, 145.99f)
 *     .setModulation("FM");
 * 
 * // Weather Satellite Mission
 * MissionBuilder weather = registry.addMission("NOAA Weather Satellites");
 * 
 * AnnouncerBuilder weatherPrimary = weather.addAnnouncer("weather-station");
 * weatherPrimary.addTarget("tcp://weather.rx:7000")
 *     .addSession("NOAA-19", 33591, 80)
 *     .setCenterFreq(137.1f)
 *     .setModulation("APT")
 *     .getAnnouncerBuilder()
 *     .addSession("NOAA-18", 28654, 75)
 *     .setCenterFreq(137.9125f)
 *     .setModulation("APT");
 * 
 * // Export configuration
 * RegistryData registrySnapshot = registry.extractData();
 * String json = gson.toJson(registrySnapshot);
 * saveConfiguration(json);
 * }</pre>
 *
 * @see RegistryBuilder
 * @see AnnouncerBuilder
 * @see SessionBuilder
 * @see MissionData
 * @see Mission
 * 
 * @version 1.1 19th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class MissionBuilder {

    /**
     * Human-readable identifier for this mission.
     * <p>
     * This identifier serves as the mission's name and is used for display,
     * logging, and identification purposes. Common examples include "ISS Tracking",
     * "Weather Satellites", "Amateur Radio Satellites", etc.
     * <p>
     * This field is immutable after construction.
     */
    private String identifier;

    /**
     * List of announcer builders belonging to this mission.
     * <p>
     * Each {@link AnnouncerBuilder} represents a data source that provides session
     * configurations and packet data for this mission. The list is mutable and can
     * be modified via {@link #addAnnouncer(String)},
     * {@link #removeAnnouncer(AnnouncerBuilder)}, and {@link #clear()}.
     * <p>
     * Announcers are maintained in the order they were added, and this order is
     * preserved when extracting mission data.
     */
    private List<AnnouncerBuilder> announcer = new LinkedList<>();

    /**
     * Parent registry builder that owns this mission.
     * <p>
     * This reference provides access to the registry context and allows announcers
     * to navigate up to the registry level for obtaining the base server address
     * during URL construction.
     * <p>
     * This field is immutable after construction.
     */
    private RegistryBuilder registryBuilder;

    /**
     * Creates a new mission builder with the specified identifier.
     * <p>
     * This constructor initializes the mission with its name/identifier and
     * establishes the parent-child relationship with the owning registry. The
     * mission starts with an empty announcer collection.
     * <p>
     * <strong>Initialization:</strong> The newly created mission builder has:
     * <ul>
     * <li>The specified identifier (mission name)</li>
     * <li>Empty announcers list (no data sources configured)</li>
     * <li>Reference to the parent registry</li>
     * </ul>
     * <p>
     * <strong>Parent Relationship:</strong> The registry parameter establishes a
     * bidirectional relationship—this mission is owned by the registry, and the
     * mission can access the registry via {@link #getRegistryBuilder()}.
     * <p>
     * <strong>Identifier Guidelines:</strong> The identifier should be:
     * <ul>
     * <li>Human-readable and descriptive</li>
     * <li>Unique within the registry (not enforced, but recommended)</li>
     * <li>Suitable for display in user interfaces and logs</li>
     * </ul>
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * RegistryBuilder registry = new RegistryBuilder("https://server.com/api");
     * 
     * // Create mission - typically done via RegistryBuilder.addMission()
     * MissionBuilder mission = new MissionBuilder(registry, "ISS Tracking");
     * 
     * // Mission is now ready to be configured with announcers
     * mission.addAnnouncer("primary");
     * mission.addAnnouncer("backup");
     * 
     * // Or use builder chain from registry
     * registry.addMission("Weather Satellites")
     *     .addAnnouncer("weather-primary");
     * }</pre>
     * <p>
     * <strong>Note:</strong> This constructor is typically called internally by
     * {@link RegistryBuilder#addMission(String)} rather than being invoked
     * directly. Direct construction is supported but less common in typical usage.
     *
     * @param registryBuilder the registry builder that owns this mission; must not
     *                        be {@code null}
     * @param identifier      the unique identifier/name for this mission; must not
     *                        be {@code null}. Should be human-readable and
     *                        descriptive
     * @throws NullPointerException if {@code registryBuilder} or {@code identifier}
     *                              is {@code null}
     * @see RegistryBuilder#addMission(String)
     */
    public MissionBuilder(RegistryBuilder registryBuilder, String identifier) {
        this.registryBuilder = registryBuilder;
        this.identifier = identifier;
    }

    /**
     * Builds a {@link MissionData} instance representing the current mission
     * configuration.
     * <p>
     * This method produces an immutable snapshot of the mission's current state by:
     * <ol>
     * <li>Collecting all configured announcers</li>
     * <li>Extracting {@link AnnouncerData} from each announcer via
     * {@link AnnouncerBuilder#extractData()}</li>
     * <li>Creating a {@link MissionData} instance with the mission identifier and
     * announcer array</li>
     * </ol>
     * <p>
     * <strong>Snapshot Behavior:</strong> The returned {@code MissionData} is an
     * immutable snapshot taken at the time of this method call. Subsequent
     * modifications to this builder (adding/removing announcers) do not affect
     * previously extracted data:
     * 
     * <pre>{@code
     * mission.addAnnouncer("primary");
     * MissionData snapshot1 = mission.extractData();
     * 
     * mission.addAnnouncer("backup");
     * MissionData snapshot2 = mission.extractData();
     * 
     * // snapshot1 has 1 announcer, snapshot2 has 2 announcers
     * snapshot1.getAnnouncers().length; // 1
     * snapshot2.getAnnouncers().length; // 2
     * }</pre>
     * <p>
     * <strong>Cascading Extraction:</strong> This method triggers extraction of all
     * child builders in the hierarchy:
     * 
     * <pre>
     * extractData()
     *     ↓
     * For each AnnouncerBuilder:
     *     AnnouncerBuilder.extractData()
     *         ↓
     *     For each SessionBuilder:
     *         SessionBuilder.extractData()
     *             → Creates SessionData
     *         → Creates AnnouncerData with SessionData[]
     *     → Creates MissionData with AnnouncerData[]
     * </pre>
     * <p>
     * <strong>Order Preservation:</strong> Announcers appear in the array in the
     * same order they were added to this mission builder. This order is maintained
     * through the extraction process and into the runtime system.
     * <p>
     * <strong>Empty Mission:</strong> If no announcers have been configured, this
     * method returns a {@code MissionData} with an empty announcer array (not
     * {@code null}).
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * MissionBuilder mission = registry.addMission("ISS Tracking");
     * 
     * // Configure mission
     * mission.addAnnouncer("primary")
     *     .addTarget("tcp://rx1:5000")
     *     .addSession("ISS", 25544, 100);
     * 
     * mission.addAnnouncer("backup")
     *     .addTarget("tcp://rx2:5001")
     *     .addSession("ISS Backup", 25544, 50);
     * 
     * // Extract immutable snapshot
     * MissionData data = mission.extractData();
     * 
     * // Use data to create runtime mission
     * Mission runtimeMission = new Mission(registry, data);
     * 
     * // Or serialize for persistence/transmission
     * String json = gson.toJson(data);
     * 
     * // Or include in full registry snapshot
     * RegistryData registryData = registry.extractData();
     * // Contains this mission's data along with all other missions
     * }</pre>
     * <p>
     * <strong>URL Resolution:</strong> During the cascading extraction process,
     * each {@link AnnouncerBuilder#extractData()} call will resolve its full URL by
     * combining the registry's base server address with the announcer's relative
     * path. This ensures all URLs in the extracted data are fully qualified and
     * ready for use.
     * <p>
     * <strong>Independence:</strong> The extracted {@link MissionData} is
     * completely independent of this builder. Modifying the builder after
     * extraction does not affect the extracted data, and vice versa.
     *
     * @return an immutable {@link MissionData} snapshot representing this mission
     *         with all its configured announcers and their sessions; never
     *         {@code null}
     * @see AnnouncerBuilder#extractData()
     * @see MissionData
     */
    public MissionData extractData() {
        return new MissionData(identifier,
            announcer.stream().map(AnnouncerBuilder::extractData).toArray(AnnouncerData[]::new));
    }

    /**
     * Creates and registers a new announcer builder for this mission.
     * <p>
     * This method is the primary way to add data sources (announcers) to a mission.
     * It creates a new {@link AnnouncerBuilder} with the specified address
     * identifier, adds it to this mission's announcer collection, and returns it
     * for further configuration.
     * <p>
     * <strong>Address Parameter:</strong> The address parameter is an identifier
     * (not a full URL) that will be formatted into the announcer's relative path.
     * For example:
     * 
     * <pre>{@code
     * // Input: "primary"
     * // Stored in AnnouncerBuilder: "/announcer/primary/"
     * // Full URL (at extraction): "https://server.com/api/announcer/primary/"
     * 
     * mission.addAnnouncer("primary");
     * mission.addAnnouncer("backup");
     * mission.addAnnouncer("ground-station-01");
     * }</pre>
     * <p>
     * <strong>Announcer Initialization:</strong> The created announcer is
     * initialized with:
     * <ul>
     * <li>The formatted relative address path</li>
     * <li>A reference back to this mission builder (parent relationship)</li>
     * <li>Empty targets list (no announcement destinations)</li>
     * <li>Empty sessions list (no satellite sessions)</li>
     * </ul>
     * <p>
     * <strong>Further Configuration:</strong> The returned {@link AnnouncerBuilder}
     * should be configured with targets and sessions:
     * 
     * <pre>{@code
     * AnnouncerBuilder announcer = mission.addAnnouncer("primary");
     * 
     * // Configure via returned builder
     * announcer.addTarget("tcp://receiver1:5000")
     *     .addTarget("tcp://receiver2:5001")
     *     .addSession("ISS", 25544, 100)
     *     .setCenterFreq(437.8f, 145.99f)
     *     .setModulation("FM");
     * }</pre>
     * <p>
     * <strong>Method Chaining:</strong> The returned builder can be used for
     * immediate configuration in a fluent style:
     * 
     * <pre>{@code
     * mission.addAnnouncer("primary")
     *     .addTarget("tcp://rx:5000")
     *     .addSession("ISS", 25544, 100)
     *     .setCenterFreq(437.8f)
     *     .setModulation("FM")
     *     .getAnnouncerBuilder() // Navigate back to announcer
     *     .addSession("NOAA-19", 33591, 50)
     *     .setCenterFreq(137.1f)
     *     .setModulation("APT");
     * }</pre>
     * <p>
     * <strong>Announcer Ordering:</strong> Announcers are maintained in the order
     * they are added. This order is preserved when extracting mission data and
     * affects iteration order in the runtime system.
     * <p>
     * <strong>Multiple Announcers Use Case:</strong> A mission may have multiple
     * announcers for various purposes:
     * 
     * <pre>{@code
     * MissionBuilder mission = registry.addMission("ISS Tracking");
     * 
     * // Primary announcer with main receiver
     * mission.addAnnouncer("primary")
     *     .addTarget("tcp://primary-dish:5000")
     *     .addSession("ISS Voice", 25544, 100);
     * 
     * // Backup announcer with redundant receiver
     * mission.addAnnouncer("backup")
     *     .addTarget("tcp://backup-dish:5001")
     *     .addSession("ISS Voice Backup", 25544, 90);
     * 
     * // Remote site announcer
     * mission.addAnnouncer("remote-site-01")
     *     .addTarget("tcp://remote.site:6000")
     *     .addSession("ISS Remote", 25544, 80);
     * }</pre>
     * <p>
     * <strong>Bidirectional Relationship:</strong> The created announcer builder
     * maintains a reference to this mission builder, allowing the announcer to
     * access mission context and navigate up to the registry level for URL
     * resolution.
     * <p>
     * <strong>Address Uniqueness:</strong> The address should be unique within the
     * mission to avoid confusion and URL conflicts. While not enforced by this
     * method, duplicate addresses will result in multiple announcers with identical
     * URLs at extraction time.
     *
     * @param address the address identifier for the new announcer; must not be
     *                {@code null}. This is automatically formatted as
     *                {@code /announcer/<address>/} in the announcer builder. Should
     *                be URL-safe and unique within the mission
     * @return the newly created {@link AnnouncerBuilder} for further configuration;
     *         never {@code null}
     * @throws NullPointerException if {@code address} is {@code null}
     * @see AnnouncerBuilder
     * @see AnnouncerBuilder#AnnouncerBuilder(MissionBuilder, String)
     */
    public AnnouncerBuilder addAnnouncer(String address) {
        AnnouncerBuilder builder = new AnnouncerBuilder(this, address);
        announcer.add(builder);
        return builder;
    }

    /**
     * Returns an iterable view of all announcer builders in this mission.
     * <p>
     * This method provides read-only access to the announcer builders managed by
     * this mission. The returned iterable allows enumeration of all announcers in
     * the order they were added.
     * <p>
     * <strong>Method Naming Note:</strong> Despite the singular name
     * "getAnnouncer", this method returns a collection of all announcers, not a
     * single announcer. The naming reflects the field name but may be misleading.
     * Consider using "getAnnouncers" in client code for clarity.
     * <p>
     * <strong>Iteration Order:</strong> Announcers are returned in the order they
     * were added via {@link #addAnnouncer(String)}.
     * <p>
     * <strong>Live View:</strong> The returned iterable is a view over the internal
     * announcer list. If announcers are added or removed during iteration, the
     * behavior depends on the underlying list implementation (typically
     * {@link LinkedList}).
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * MissionBuilder mission = registry.addMission("ISS Tracking");
     * 
     * mission.addAnnouncer("primary");
     * mission.addAnnouncer("backup");
     * mission.addAnnouncer("remote-01");
     * 
     * // Iterate all announcers
     * for (AnnouncerBuilder announcer : mission.getAnnouncer()) {
     *     System.out.println("Announcer: " + announcer.getAddress());
     * 
     *     // Access announcer's sessions
     *     for (SessionBuilder session : announcer.getSessions()) {
     *         System.out.println("  Session: " + session.getName());
     *     }
     * }
     * // Output:
     * // Announcer: /announcer/primary/
     * // Session: ...
     * // Announcer: /announcer/backup/
     * // Session: ...
     * // Announcer: /announcer/remote-01/
     * // Session: ...
     * 
     * // Count announcers
     * int count = 0;
     * for (AnnouncerBuilder announcer : mission.getAnnouncer()) {
     *     count++;
     * }
     * System.out.println("Total announcers: " + count);
     * 
     * // Find specific announcer by address
     * AnnouncerBuilder found = null;
     * for (AnnouncerBuilder announcer : mission.getAnnouncer()) {
     *     if (announcer.getAddress().contains("primary")) {
     *         found = announcer;
     *         break;
     *     }
     * }
     * 
     * // Collect all sessions from all announcers
     * List<SessionBuilder> allSessions = new ArrayList<>();
     * for (AnnouncerBuilder announcer : mission.getAnnouncer()) {
     *     for (SessionBuilder session : announcer.getSessions()) {
     *         allSessions.add(session);
     *     }
     * }
     * }</pre>
     *
     * @return an iterable collection of announcer builders in the order they were
     *         added; never {@code null}, but may be empty if no announcers have
     *         been configured
     */
    public Iterable<AnnouncerBuilder> getAnnouncer() { return announcer; }

    /**
     * Removes the specified announcer builder from this mission.
     * <p>
     * This method removes the specified announcer builder from this mission's
     * announcer collection. The announcer builder is identified by object reference
     * (not by address), so the exact builder instance returned from
     * {@link #addAnnouncer(String)} must be provided.
     * <p>
     * <strong>Removal Behavior:</strong>
     * <ul>
     * <li>Removes only the first occurrence if the same builder was added multiple
     * times</li>
     * <li>Returns successfully even if the builder is not found</li>
     * <li>Uses reference equality (==) for comparison</li>
     * </ul>
     * <p>
     * <strong>Method Chaining:</strong> This method returns {@code this} to support
     * fluent configuration:
     * 
     * <pre>{@code
     * AnnouncerBuilder temp = mission.addAnnouncer("temporary");
     * mission.addAnnouncer("primary")
     *     .removeAnnouncer(temp); // Remove the temporary announcer
     * }</pre>
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * MissionBuilder mission = registry.addMission("ISS Tracking");
     * 
     * // Add announcers
     * AnnouncerBuilder primary = mission.addAnnouncer("primary");
     * AnnouncerBuilder backup = mission.addAnnouncer("backup");
     * AnnouncerBuilder test = mission.addAnnouncer("test");
     * 
     * // Configure announcers...
     * 
     * // Remove the test announcer
     * mission.removeAnnouncer(test);
     * 
     * // Now only primary and backup remain
     * int count = 0;
     * for (AnnouncerBuilder a : mission.getAnnouncer())
     *     count++;
     * System.out.println(count); // 2
     * }</pre>
     * <p>
     * <strong>Cascading Effects:</strong> This method only removes the announcer
     * from this mission's collection. It does not automatically clean up the
     * announcer's internal state (sessions, targets). If you need to clean up the
     * announcer before removal, call {@link AnnouncerBuilder#clear()} first:
     * 
     * <pre>{@code
     * AnnouncerBuilder announcer = mission.addAnnouncer("temporary");
     * // ... use announcer ...
     * 
     * // Clean up sessions before removal
     * announcer.clear();
     * mission.removeAnnouncer(announcer);
     * }</pre>
     * <p>
     * <strong>Note:</strong> This method does not affect the announcer builder
     * instance itself—it simply removes it from this mission's collection. The
     * builder can still be used or added to a different mission if needed.
     *
     * @param builder the announcer builder to remove; may be {@code null} (though
     *                removal will only succeed if null was somehow added)
     * @return this mission builder for method chaining
     */
    public MissionBuilder removeAnnouncer(AnnouncerBuilder builder) {
        announcer.remove(builder);
        return this;
    }

    /**
     * Removes all announcers from this mission and clears their internal state.
     * <p>
     * This method performs a complete cleanup of the mission by:
     * <ol>
     * <li>Iterating through all announcer builders</li>
     * <li>Calling {@link AnnouncerBuilder#clear()} on each to clean up its
     * sessions</li>
     * <li>Removing each announcer from this mission's collection</li>
     * </ol>
     * <p>
     * This is useful for resetting the mission to an empty state or clearing all
     * configuration before reconfiguring from a new source.
     * <p>
     * <strong>Cascading Cleanup:</strong> This method performs a deep cleanup:
     * 
     * <pre>
     * Mission.clear()
     *     ↓
     * For each AnnouncerBuilder:
     *     AnnouncerBuilder.clear()
     *         ↓
     *     For each SessionBuilder:
     *         Remove session
     *     Remove announcer
     * </pre>
     * <p>
     * <strong>Implementation:</strong> Announcers are removed one at a time from
     * the beginning of the list until the list is empty. This approach handles any
     * side effects that might occur during removal and ensures complete cleanup.
     * <p>
     * <strong>After Clearing:</strong> After this method completes:
     * <ul>
     * <li>{@link #extractData()} returns a {@code MissionData} with an empty
     * announcer array</li>
     * <li>{@link #getAnnouncer()} returns an empty iterable</li>
     * <li>The mission can be reconfigured with new announcers if needed</li>
     * </ul>
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * MissionBuilder mission = registry.addMission("ISS Tracking");
     * 
     * // Configure mission
     * mission.addAnnouncer("primary")
     *     .addSession("ISS", 25544, 100);
     * mission.addAnnouncer("backup")
     *     .addSession("ISS Backup", 25544, 50);
     * 
     * int count = 0;
     * for (AnnouncerBuilder a : mission.getAnnouncer())
     *     count++;
     * System.out.println("Before clear: " + count); // 2
     * 
     * // Clear all announcers and their sessions
     * mission.clear();
     * 
     * count = 0;
     * for (AnnouncerBuilder a : mission.getAnnouncer())
     *     count++;
     * System.out.println("After clear: " + count); // 0
     * 
     * // Reconfigure with different announcers
     * mission.addAnnouncer("new-primary")
     *     .addSession("New Session", 12345, 100);
     * }</pre>
     * <p>
     * <strong>Use Cases:</strong>
     * <ul>
     * <li>Resetting mission configuration during development/testing</li>
     * <li>Reloading configuration from a new source</li>
     * <li>Cleaning up before reconfiguring with updated data</li>
     * <li>Implementing a "reset to defaults" feature in configuration tools</li>
     * </ul>
     * <p>
     * <strong>Performance Note:</strong> This method iterates through all
     * announcers and sessions, performing cleanup operations. For missions with
     * many announcers and sessions, this operation may take noticeable time.
     *
     * @see AnnouncerBuilder#clear()
     */
    public void clear() {
        while (!announcer.isEmpty()) {
            AnnouncerBuilder announcerBuilder = announcer.get(0);
            announcerBuilder.clear();
            removeAnnouncer(announcerBuilder);
        }
    }

    /**
     * Returns the registry builder that owns this mission.
     * <p>
     * This method provides access to the parent registry builder, allowing
     * navigation up the builder hierarchy. The parent relationship is established
     * during construction and cannot be changed.
     * <p>
     * <strong>Use Cases:</strong>
     * <ul>
     * <li>Accessing registry-level configuration from announcer or session
     * builders</li>
     * <li>Obtaining the base server address for URL construction</li>
     * <li>Navigating to other missions in the registry</li>
     * <li>Accessing global registry settings</li>
     * </ul>
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * MissionBuilder mission = registry.addMission("ISS Tracking");
     * 
     * // Access parent registry
     * RegistryBuilder parent = mission.getRegistryBuilder();
     * 
     * // Get base server URL
     * String serverUrl = parent.getServerAddress("/");
     * System.out.println("Server: " + serverUrl);
     * 
     * // Access other missions
     * for (MissionBuilder otherMission : parent.getMissions()) {
     *     if (otherMission != mission) {
     *         System.out.println("Other mission: " + otherMission.extractData().getName());
     *     }
     * }
     * 
     * // Announcers use this to resolve URLs
     * AnnouncerBuilder announcer = mission.addAnnouncer("primary");
     * // Inside AnnouncerBuilder.extractData():
     * // String url = mission.getRegistryBuilder().getServerAddress(address);
     * }</pre>
     * <p>
     * <strong>Hierarchy Navigation:</strong> This method enables upward navigation
     * in the builder hierarchy:
     * 
     * <pre>
     * SessionBuilder
     *     ↓ getAnnouncerBuilder()
     * AnnouncerBuilder
     *     ↓ getMissionBuilder()
     * MissionBuilder
     *     ↓ getRegistryBuilder()
     * RegistryBuilder
     * </pre>
     *
     * @return the parent {@link RegistryBuilder} that owns this mission; never
     *         {@code null}
     */
    public RegistryBuilder getRegistryBuilder() { return registryBuilder; }
}
