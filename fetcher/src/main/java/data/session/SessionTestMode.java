/*
 * @(#)SessionTestMode.java 1.1 2026/01/19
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
package data.session;

import org.orekit.propagation.analytical.tle.TLE;

import data.announcer.Announcer;
import data.eventinterfaces.ObservableValue;
import data.eventinterfaces.ReadOnlyObservableValue;
import utility.debug.DebugLogger;

/**
 * Test mode implementation of {@link Session} that provides synthetic orbital
 * data for simulation, development, and testing purposes.
 * <p>
 * This class extends {@link Session} to provide deterministic, repeatable test
 * scenarios without requiring real satellite orbital data. It overrides the TLE
 * (Two-Line Element) with a synthetically generated geostationary orbit based
 * on a fixed template, allowing developers to:
 * <ul>
 * <li>Test satellite tracking functionality without live TLE data</li>
 * <li>Simulate multiple sessions with consistent, predictable orbital
 * behavior</li>
 * <li>Develop and debug pass prediction algorithms in a controlled
 * environment</li>
 * <li>Create reproducible test scenarios for automated testing</li>
 * </ul>
 * <p>
 * <strong>Synthetic TLE Generation:</strong> The class uses a template based on
 * the geostationary satellite Eutelsat 7B. For each session, the NORAD
 * satellite ID from the session data is injected into the template to create a
 * session-specific TLE that maintains the geostationary orbital characteristics
 * while having a unique satellite identifier.
 * <p>
 * <strong>Geostationary Orbit Characteristics:</strong> The synthetic TLE
 * represents a satellite in geostationary orbit, which provides several
 * advantages for testing:
 * <ul>
 * <li>Predictable position (appears stationary from Earth)</li>
 * <li>Simple pass calculations (continuous visibility from appropriate
 * locations)</li>
 * <li>Stable orbital parameters (minimal propagation errors)</li>
 * <li>Consistent behavior across different sessions</li>
 * </ul>
 * <p>
 * <strong>NORAD ID Substitution:</strong> The template TLE contains placeholder
 * values for the satellite number. When {@link #getTle()} is called, the
 * session's actual NORAD ID (from the underlying session data) is substituted
 * into both TLE lines, creating a unique but deterministic TLE for each
 * session:
 * 
 * <pre>{@code
 * // Original template uses NORAD ID 39163 (Eutelsat 7B)
 * // Session with NORAD ID 25544 (ISS) gets modified TLE:
 * Line 1: "1 25544U 13022A   25145.66056667 ..." (ID substituted)
 * Line 2: "2 25544   0.0700   8.9103 ..." (ID substituted)
 * }</pre>
 * <p>
 * <strong>Graceful Fallback:</strong> If synthetic TLE generation fails for any
 * reason (invalid formatting, parsing errors, missing data), this class
 * automatically falls back to the original TLE from the underlying session
 * data. This ensures the session remains functional even in test mode if TLE
 * generation encounters problems.
 * <p>
 * <strong>Typical Usage Pattern:</strong>
 * 
 * <pre>{@code
 * // Create test mode sessions for development
 * Announcer announcer = new Announcer(...);
 * SessionData data = new SessionData("ISS", 25544, ...);
 * 
 * // Use test mode instead of regular Session
 * SessionTestMode testSession = new SessionTestMode(announcer, data);
 * 
 * // TLE is now synthetic geostationary orbit with ISS's NORAD ID
 * TLE syntheticTLE = testSession.getTle().get();
 * System.out.println("Test TLE satellite: " + syntheticTLE.getSatelliteNumber());
 * // Output: 25544 (ISS's NORAD ID in geostationary orbit)
 * 
 * // All other session properties remain unchanged
 * testSession.getName();           // "ISS"
 * testSession.getCenterFreqDown(); // Original frequency
 * 
 * // Use for testing pass prediction algorithms
 * PassPredictor predictor = new PassPredictor(testSession.getTle().get());
 * List<Pass> passes = predictor.predictPasses(...);
 * }</pre>
 * <p>
 * <strong>Behavior Differences from Session:</strong> This class behaves
 * identically to {@link Session} except for the {@link #getTle()} method, which
 * returns a synthetic TLE instead of the original. All other methods
 * ({@code getName()}, {@code getId()}, {@code getCenterFreqUp()}, etc.) return
 * the same values as the parent class.
 * <p>
 * <strong>Observable Behavior:</strong> Unlike the parent {@link Session} class
 * where the TLE is observable and can change via
 * {@link Session#overwrite(SessionData)}, the synthetic TLE in this test mode
 * is regenerated on each call to {@link #getTle()}. The returned
 * {@link ObservableValue} is a new instance each time, containing the current
 * synthetic TLE. This means:
 * <ul>
 * <li>Listeners cannot be attached to observe TLE changes</li>
 * <li>The TLE is always consistent with the current NORAD ID</li>
 * <li>Multiple calls to {@code getTle()} return equivalent but not identical
 * observables</li>
 * </ul>
 * <p>
 * <strong>Thread Safety:</strong> This class inherits the thread safety
 * characteristics of {@link Session}. It is not thread-safe and should be
 * accessed from the JavaFX Application Thread. The TLE generation itself is
 * stateless and safe, but the underlying session state is not.
 * <p>
 * <strong>When to Use Test Mode:</strong>
 * <ul>
 * <li><strong>DO use</strong> for automated testing, development, and
 * simulation</li>
 * <li><strong>DO use</strong> when you need predictable, reproducible orbital
 * behavior</li>
 * <li><strong>DO use</strong> when real TLE data is unavailable or
 * unstable</li>
 * <li><strong>DO NOT use</strong> in production for tracking real
 * satellites</li>
 * <li><strong>DO NOT use</strong> for accurate pass predictions of actual
 * satellites</li>
 * </ul>
 * <p>
 * <strong>Design Rationale:</strong> Using geostationary orbit as a template
 * provides:
 * <ul>
 * <li>Orbital stability (near-zero inclination and eccentricity)</li>
 * <li>Simplified testing (satellite appears at fixed position)</li>
 * <li>Reduced complexity in test scenarios</li>
 * <li>Consistency across different test sessions</li>
 * </ul>
 * <p>
 * <strong>Relationship Diagram:</strong>
 * 
 * <pre>
 * SessionData (with real NORAD ID and TLE)
 *     ↓
 * SessionTestMode (extends Session)
 *     ├─ Most methods → delegate to Session
 *     └─ getTle() → generate synthetic TLE with real NORAD ID
 *         ├─ Success → return geostationary TLE with injected ID
 *         └─ Failure → fallback to Session.getTle()
 * </pre>
 *
 * @see Session
 * @see SessionData
 * @see TLE
 * @see Announcer
 * 
 * @version 1.1 19th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class SessionTestMode extends Session {

    /**
     * First line of the TLE template for synthetic test mode orbits.
     * <p>
     * This template is based on Eutelsat 7B (NORAD ID 39163), a geostationary
     * communications satellite. The line contains:
     * <ul>
     * <li><strong>Line number:</strong> 1</li>
     * <li><strong>Satellite number:</strong> 39163 (replaced with session's NORAD
     * ID)</li>
     * <li><strong>Classification:</strong> U (unclassified)</li>
     * <li><strong>International designator:</strong> 13022A</li>
     * <li><strong>Epoch:</strong> Day 145.66056667 of 2025</li>
     * <li><strong>Mean motion derivatives:</strong> Near-zero (stable
     * geostationary)</li>
     * </ul>
     * <p>
     * When generating a synthetic TLE, characters at positions 2-6 (the 5-digit
     * satellite number) are replaced with the session's NORAD ID formatted as a
     * zero-padded 5-digit string.
     * <p>
     * <strong>Format positions:</strong>
     * 
     * <pre>
     * Position: 0123456789...
     * Line:     1 39163U 13022A...
     *             ^^^^^
     *             Replaced with session NORAD ID
     * </pre>
     */
    private static final String TLE_LINE1 = "1 39163U 13022A   25145.66056667  .00000055  00000+0  00000+0 0  9997";

    /**
     * Second line of the TLE template for synthetic test mode orbits.
     * <p>
     * This template is based on Eutelsat 7B (NORAD ID 39163), a geostationary
     * communications satellite. The line contains:
     * <ul>
     * <li><strong>Line number:</strong> 2</li>
     * <li><strong>Satellite number:</strong> 39163 (replaced with session's NORAD
     * ID)</li>
     * <li><strong>Inclination:</strong> 0.0700° (near-equatorial)</li>
     * <li><strong>Right ascension:</strong> 8.9103°</li>
     * <li><strong>Eccentricity:</strong> 0.0004966 (nearly circular)</li>
     * <li><strong>Argument of perigee:</strong> 24.9400°</li>
     * <li><strong>Mean anomaly:</strong> 94.4285°</li>
     * <li><strong>Mean motion:</strong> 1.00270579 rev/day (geostationary)</li>
     * <li><strong>Revolution number:</strong> 44074</li>
     * </ul>
     * <p>
     * The mean motion of approximately 1.0027 revolutions per day is characteristic
     * of geostationary satellites, which orbit at the same rate as Earth's
     * rotation.
     * <p>
     * When generating a synthetic TLE, characters at positions 2-6 (the 5-digit
     * satellite number) are replaced with the session's NORAD ID formatted as a
     * zero-padded 5-digit string.
     * <p>
     * <strong>Format positions:</strong>
     * 
     * <pre>
     * Position: 0123456789...
     * Line:     2 39163   0.0700...
     *             ^^^^^
     *             Replaced with session NORAD ID
     * </pre>
     */
    private static final String TLE_LINE2 = "2 39163   0.0700   8.9103 0004966  24.9400  94.4285  1.00270579 44074";

    /**
     * Creates a new test mode session with synthetic orbital data.
     * <p>
     * This constructor delegates to the parent {@link Session} constructor to
     * initialize all session properties normally. The only behavioral difference is
     * in the {@link #getTle()} method, which returns a synthetic TLE instead of the
     * real one.
     * <p>
     * <strong>Example Usage:</strong>
     * 
     * <pre>{@code
     * Announcer announcer = new Announcer("Test Announcer", "http://test.com");
     * SessionData data = new SessionData(
     *     "Test Satellite",
     *     99999, // NORAD ID - will be used in synthetic TLE
     *     100, // priority
     *     437.8f, // frequency
     *     "tcp://test:5000", // target
     *     25.0f, // TX power
     *     "QPSK", // modulation
     *     realTLE, // This will be replaced with synthetic TLE
     *     "2026-12-31", // expiration
     *     new String[] { "tcp://ingest:8000" });
     * 
     * SessionTestMode testSession = new SessionTestMode(announcer, data);
     * 
     * // TLE is now synthetic with NORAD ID 99999 in geostationary orbit
     * TLE synthetic = testSession.getTle().get();
     * System.out.println(synthetic.getSatelliteNumber()); // 99999
     * System.out.println(synthetic.getMeanMotion()); // ~1.0027 (geostationary)
     * }</pre>
     *
     * @param announcer the announcer associated with this session; must not be
     *                  {@code null}
     * @param data      the session data used to initialize the session; must not be
     *                  {@code null}
     * @throws NullPointerException if {@code announcer} or {@code data} is
     *                              {@code null}
     * @see Session#Session(Announcer, SessionData)
     */
    public SessionTestMode(Announcer announcer, SessionData data) { super(announcer, data); }

    /**
     * Returns a synthetic TLE generated from the geostationary template with this
     * session's NORAD ID.
     * <p>
     * This method generates a new TLE on each call by:
     * <ol>
     * <li>Retrieving the session's NORAD satellite ID via
     * {@link #getNoradID()}</li>
     * <li>Formatting the ID as a zero-padded 5-digit string (e.g., "25544" or
     * "00123")</li>
     * <li>Substituting the formatted ID into positions 2-6 of both template TLE
     * lines</li>
     * <li>Constructing a new {@link TLE} object from the modified lines</li>
     * <li>Wrapping the TLE in a new {@link ObservableValue} instance</li>
     * </ol>
     * <p>
     * <strong>TLE Substitution Example:</strong>
     * 
     * <pre>{@code
     * // Session with NORAD ID 25544 (ISS)
     * // Original template lines:
     * // Line 1: "1 39163U 13022A 25145.66056667..."
     * // Line 2: "2 39163 0.0700 8.9103..."
     * 
     * // After substitution:
     * // Line 1: "1 25544U 13022A 25145.66056667..."
     * // Line 2: "2 25544 0.0700 8.9103..."
     * // ^^^^^
     * // Session's NORAD ID injected
     * }</pre>
     * <p>
     * <strong>Observable Behavior:</strong> Each call to this method creates a new
     * {@link ObservableValue} instance containing the synthetic TLE. Unlike the
     * parent {@link Session#getTle()} method which returns the same observable that
     * can be monitored for changes, this test mode implementation returns a fresh
     * observable each time. This means:
     * 
     * <pre>{@code
     * SessionTestMode testSession = new SessionTestMode(announcer, data);
     * 
     * ReadOnlyObservableValue<TLE> tle1 = testSession.getTle();
     * ReadOnlyObservableValue<TLE> tle2 = testSession.getTle();
     * 
     * tle1 == tle2;         // false - different observable instances
     * tle1.get().equals(tle2.get()); // true - same TLE content
     * 
     * // Cannot reliably observe changes
     * tle1.addListener(...); // Listener won't see future getTle() calls
     * }</pre>
     * <p>
     * <strong>Error Handling and Fallback:</strong> If TLE generation fails due to:
     * <ul>
     * <li>String formatting errors</li>
     * <li>Invalid TLE line lengths</li>
     * <li>TLE parsing/validation errors</li>
     * <li>Any other exception during generation</li>
     * </ul>
     * this method logs the error message via {@link DebugLogger} and falls back to
     * the parent {@link Session#getTle()} method, returning the original TLE from
     * the session data. This ensures the session remains functional even if
     * synthetic TLE generation fails.
     * <p>
     * <strong>Generated TLE Characteristics:</strong> The synthetic TLE represents
     * a satellite in geostationary orbit with:
     * <ul>
     * <li>Near-zero inclination (~0.07°) - equatorial orbit</li>
     * <li>Near-zero eccentricity (~0.0005) - circular orbit</li>
     * <li>Mean motion ~1.0027 rev/day - synchronous with Earth's rotation</li>
     * <li>Stable orbital parameters - minimal propagation errors</li>
     * </ul>
     * <p>
     * <strong>Use Cases:</strong>
     * 
     * <pre>{@code
     * // Testing pass prediction algorithms
     * SessionTestMode testSession = new SessionTestMode(announcer, data);
     * TLE testTLE = testSession.getTle().get();
     * PassPredictor predictor = new PassPredictor(testTLE);
     * 
     * // Testing ground station visibility
     * GroundStation station = new GroundStation(lat, lon, alt);
     * boolean visible = station.canSee(testTLE, currentTime);
     * 
     * // Testing orbit propagation
     * SatellitePosition pos = propagator.propagate(testTLE, currentTime);
     * }</pre>
     *
     * @return a read-only observable value containing the synthetic geostationary
     *         TLE with this session's NORAD ID, or the original session TLE if
     *         generation fails; never {@code null}
     * @see Session#getTle()
     * @see Session#getNoradID()
     * @see TLE
     */
    @Override
    public ReadOnlyObservableValue<TLE> getTle() {
        try {
            int satNumber = getNoradID();
            String newIdStr = String.format("%05d", satNumber);
            String newLine1 = TLE_LINE1.substring(0, 2) + newIdStr + TLE_LINE1.substring(7);
            String newLine2 = TLE_LINE2.substring(0, 2) + newIdStr + TLE_LINE2.substring(7);
            TLE testModeTle = new TLE(newLine1, newLine2);
            return new ObservableValue<>(testModeTle);
        }
        catch (Exception e) {
            DebugLogger.printErrorString(e.getMessage());
            return super.getTle();
        }
    }
}
