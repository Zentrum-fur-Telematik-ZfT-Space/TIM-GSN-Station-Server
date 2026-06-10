/*
 * @(#)OverpassEvent.java 1.1 2026/01/13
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
package tracking;

import org.orekit.propagation.analytical.tle.TLE;
import org.orekit.time.AbsoluteDate;
import org.orekit.propagation.SpacecraftState;

import tracking.computation.BatchSatelliteTrackingModule;
import tracking.computation.MockSatelliteTrackingModule;
import tracking.computation.RealTimeSatelliteTrackingModule;
import tracking.computation.SatelliteTrackingModule;
import tracking.data.SatelliteDataBinding;

/**
 * Represents a satellite overpass event when a satellite is visible from a
 * ground station.
 * <p>
 * An overpass event captures the complete visibility window of a satellite as
 * it passes through the ground station's field of view (FOV). The event is
 * defined by two key moments:
 * <ul>
 * <li><b>Enter (AOS - Acquisition of Signal):</b> When the satellite rises
 * above the minimum elevation angle and becomes visible</li>
 * <li><b>Leave (LOS - Loss of Signal):</b> When the satellite drops below the
 * minimum elevation angle and becomes invisible</li>
 * </ul>
 * </p>
 * <p>
 * <b>Event Lifecycle:</b> Overpass events may be created in an incomplete state
 * during propagation:
 * <ul>
 * <li><b>Complete event:</b> Both enter and leave states are known (most
 * common)</li>
 * <li><b>Enter-only event:</b> Satellite entered FOV but is still visible
 * (leave state TBD)</li>
 * <li><b>Leave-only event:</b> Satellite was already visible at simulation
 * start (enter state unknown)</li>
 * </ul>
 * The {@link #hasEnterState()} and {@link #hasLeaveState()} methods help
 * identify incomplete events.
 * </p>
 * <p>
 * <b>Spacecraft State Information:</b> Each state ({@link SpacecraftState})
 * contains:
 * <ul>
 * <li>Absolute date/time of the FOV crossing</li>
 * <li>Satellite position and velocity vectors</li>
 * <li>Reference frame information</li>
 * <li>Mass, attitude, and other orbital parameters</li>
 * </ul>
 * This allows calculation of precise antenna pointing angles, signal path
 * characteristics, and pass duration.
 * </p>
 * <p>
 * <b>Usage Context:</b> Overpass events are created by tracking modules:
 * <ul>
 * <li>{@link RealTimeSatelliteTrackingModule}: Detects real FOV entry/exit
 * events</li>
 * <li>{@link BatchSatelliteTrackingModule}: Identifies overpasses in specific
 * time ranges</li>
 * <li>{@link MockSatelliteTrackingModule}: Creates synthetic events for
 * testing</li>
 * </ul>
 * Events are stored in {@link SatelliteDataBinding} and delivered to
 * subscribers via {@link OverpassEventHandler}.
 * </p>
 * <p>
 * <b>Event Completion Process:</b>
 * The lifecycle of an overpass event during propagation typically follows this
 * pattern:
 * <ol>
 * <li><b>Detection Phase:</b> FOV entry is detected during normal propagation →
 * incomplete event created with only enter state</li>
 * <li><b>Completion Phase:</b> FOV exit is detected → event is completed by
 * adding leave state</li>
 * <li><b>Edge Case Handling:</b>
 * <ul>
 * <li>If satellite was already in FOV at propagation start: backward search
 * locates entry point</li>
 * <li>If satellite still in FOV at propagation end: forward search locates
 * exit point</li>
 * </ul>
 * </li>
 * <li><b>Storage:</b> Complete events are stored in a list for the duration of
 * the propagation horizon</li>
 * <li><b>Cleanup:</b> Old events are removed after retention period
 * expires</li>
 * </ol>
 * </p>
 * <p>
 * <b>Example Usage:</b>
 * 
 * <pre>{@code
 * // Complete event with both states
 * OverpassEvent event = new OverpassEvent(tle, enterState, leaveState);
 * 
 * // Calculate pass duration
 * if (event.hasEnterState() && event.hasLeaveState()) {
 *     double duration = event.getLeaveState().getDate()
 *         .durationFrom(event.getEnterState().getDate());
 *     System.out.println("Pass duration: " + duration + " seconds");
 * }
 * 
 * // Calculate antenna pointing at event start
 * SpacecraftState enter = event.getEnterState();
 * double azimuth = groundStation.getAzimuth(enter.getPosition(), ...);
 * double elevation = groundStation.getElevation(enter.getPosition(), ...);
 * 
 * // Handle incomplete event
 * if (!event.hasLeaveState()) {
 *     System.out.println("Satellite still visible - searching for exit...");
 *     // Module will perform forward search to find leave state
 * }
 * }</pre>
 * </p>
 * <p>
 * <b>Mutability:</b> While the TLE is immutable after construction, the enter
 * and leave states can be set after creation. This supports progressive event
 * completion as tracking modules perform forward/backward searches to find
 * missing states.
 * </p>
 * <p>
 * <b>Thread Safety:</b> This class is not thread-safe. Tracking modules are
 * responsible for ensuring that event state modifications occur within their
 * computation context and that completed events are not modified by multiple
 * threads concurrently.
 * </p>
 * 
 * @see SpacecraftState
 * @see TLE
 * @see SatelliteTrackingModule
 * @see RealTimeSatelliteTrackingModule
 * @see OverpassEventHandler
 * 
 * @version 1.1 30th Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class OverpassEvent {

    /**
     * The Two Line Element set describing the satellite's orbit for this overpass.
     * <p>
     * This TLE provides the orbital elements used to propagate the satellite and
     * detect the overpass. It uniquely identifies which satellite generated this
     * event via its NORAD catalog number. The TLE is immutable after event
     * creation.
     * </p>
     */
    private final TLE tle;

    /**
     * The spacecraft state when the satellite entered the ground station's field of
     * view.
     * <p>
     * This state captures the moment when the satellite rose above the minimum
     * elevation angle and became visible (AOS - Acquisition of Signal). It includes
     * the satellite's position, velocity, and timestamp at FOV entry.
     * </p>
     * <p>
     * May be {@code null} if:
     * <ul>
     * <li>The satellite was already visible at simulation start (enter occurred
     * before window)</li>
     * <li>The event is being progressively constructed and enter state hasn't been
     * found yet</li>
     * <li>A backward search is pending to locate the enter point</li>
     * </ul>
     * Use {@link #hasEnterState()} to check before accessing.
     * </p>
     */
    private SpacecraftState enterState;

    /**
     * The spacecraft state when the satellite left the ground station's field of
     * view.
     * <p>
     * This state captures the moment when the satellite dropped below the minimum
     * elevation angle and became invisible (LOS - Loss of Signal). It includes the
     * satellite's position, velocity, and timestamp at FOV exit.
     * </p>
     * <p>
     * May be {@code null} if:
     * <ul>
     * <li>The satellite is still visible at simulation end (leave occurs after
     * window)</li>
     * <li>The event is being progressively constructed and leave state hasn't been
     * found yet</li>
     * <li>A forward search is pending to locate the exit point</li>
     * </ul>
     * Use {@link #hasLeaveState()} to check before accessing.
     * </p>
     */
    private SpacecraftState leaveState;

    /**
     * Constructs a new overpass event with the specified satellite and visibility
     * states.
     * <p>
     * This constructor allows creation of events in various states of completeness:
     * <ul>
     * <li><b>Complete event:</b> Both startState and leaveState are non-null</li>
     * <li><b>Incomplete event:</b> One or both states are null, to be filled in
     * later</li>
     * </ul>
     * </p>
     * <p>
     * <b>Incomplete Event Scenarios:</b>
     * <ul>
     * <li>{@code startState == null}: Satellite was already in FOV at simulation
     * start. A backward search may be needed to find when it entered.</li>
     * <li>{@code leaveState == null}: Satellite is still in FOV at simulation end.
     * A forward search may be needed to find when it will exit.</li>
     * <li>{@code both == null}: Edge case, typically only for synthetic/test
     * events</li>
     * </ul>
     * </p>
     * <p>
     * <b>State Completion:</b> For incomplete events, use
     * {@link #setEnterState(SpacecraftState)} or
     * {@link #setLeaveState(SpacecraftState)} to add the missing states once
     * they're determined.
     * </p>
     * 
     * @param tle        the Two Line Element set describing the satellite's orbit;
     *                   uniquely identifies the satellite via its NORAD catalog
     *                   number. Must not be null
     * @param startState the spacecraft state when the satellite entered the field
     *                   of view (AOS); may be {@code null} if the enter point is
     *                   unknown or will be determined later
     * @param leaveState the spacecraft state when the satellite left the field of
     *                   view (LOS); may be {@code null} if the satellite is still
     *                   visible or exit point is unknown
     * @throws NullPointerException if tle is null
     * @see #setEnterState(SpacecraftState)
     * @see #setLeaveState(SpacecraftState)
     * @see #hasEnterState()
     * @see #hasLeaveState()
     */
    public OverpassEvent(TLE tle, SpacecraftState startState, SpacecraftState leaveState) {
        if (tle == null) {
            throw new NullPointerException("TLE cannot be null");
        }
        this.tle = tle;
        this.enterState = startState;
        this.leaveState = leaveState;
    }

    // Getters

    /**
     * Returns the TLE describing the satellite's orbit for this overpass.
     * <p>
     * The TLE uniquely identifies the satellite via its embedded NORAD catalog
     * number and provides the orbital elements used for propagation. This TLE
     * remains constant throughout the event's lifetime.
     * </p>
     * 
     * @return the Two Line Element set for the satellite that generated this
     *         overpass event; never {@code null}
     */
    public TLE getTLE() {
        return tle;
    }

    /**
     * Returns the spacecraft state when the satellite entered the field of view.
     * <p>
     * This state captures the AOS (Acquisition of Signal) moment, including:
     * <ul>
     * <li>Absolute date/time of FOV entry</li>
     * <li>Satellite position and velocity at entry</li>
     * <li>Reference frame and coordinate information</li>
     * </ul>
     * </p>
     * <p>
     * <b>Usage:</b> Use this state to calculate initial antenna pointing, signal
     * acquisition parameters, or pass start time. Always check
     * {@link #hasEnterState()} before calling to avoid null pointer exceptions.
     * </p>
     * 
     * @return the spacecraft state at FOV entry (AOS), or {@code null} if:
     *         <ul>
     *         <li>The satellite was already visible at simulation start</li>
     *         <li>The enter state hasn't been determined yet</li>
     *         <li>A backward search is pending to locate the entry point</li>
     *         </ul>
     * @see #hasEnterState()
     * @see #setEnterState(SpacecraftState)
     */
    public SpacecraftState getEnterState() {
        return enterState;
    }

    /**
     * Checks whether this event has a known FOV entry state.
     * <p>
     * This convenience method indicates whether {@link #getEnterState()} will
     * return a valid state or null. It should be used before accessing the enter
     * state to avoid null pointer exceptions, especially when processing events
     * that may be incomplete.
     * </p>
     * <p>
     * <b>False indicates:</b> The satellite was already visible at simulation
     * start, or the enter state hasn't been determined yet (backward search may be
     * needed).
     * </p>
     * 
     * @return {@code true} if the enter state is known (not null); {@code false} if
     *         it's unknown or hasn't been set yet
     * @see #getEnterState()
     * @see #setEnterState(SpacecraftState)
     */
    public boolean hasEnterState() {
        return enterState != null;
    }

    /**
     * Returns the spacecraft state when the satellite left the field of view.
     * <p>
     * This state captures the LOS (Loss of Signal) moment, including:
     * <ul>
     * <li>Absolute date/time of FOV exit</li>
     * <li>Satellite position and velocity at exit</li>
     * <li>Reference frame and coordinate information</li>
     * </ul>
     * </p>
     * <p>
     * <b>Usage:</b> Use this state to calculate final antenna pointing, pass
     * duration (difference from enter time), or signal loss parameters. Always
     * check {@link #hasLeaveState()} before calling to avoid null pointer
     * exceptions.
     * </p>
     * 
     * @return the spacecraft state at FOV exit (LOS), or {@code null} if:
     *         <ul>
     *         <li>The satellite is still visible at simulation end</li>
     *         <li>The leave state hasn't been determined yet</li>
     *         <li>A forward search is pending to locate the exit point</li>
     *         </ul>
     * @see #hasLeaveState()
     * @see #setLeaveState(SpacecraftState)
     */
    public SpacecraftState getLeaveState() {
        return leaveState;
    }

    /**
     * Checks whether this event has a known FOV exit state.
     * <p>
     * This convenience method indicates whether {@link #getLeaveState()} will
     * return a valid state or null. It should be used before accessing the leave
     * state to avoid null pointer exceptions, especially when processing events
     * that may be incomplete.
     * </p>
     * <p>
     * <b>False indicates:</b> The satellite is still visible at simulation end, or
     * the leave state hasn't been determined yet (forward search may be needed).
     * </p>
     * 
     * @return {@code true} if the leave state is known (not null); {@code false} if
     *         it's unknown or hasn't been set yet
     * @see #getLeaveState()
     * @see #setLeaveState(SpacecraftState)
     */
    public boolean hasLeaveState() {
        return leaveState != null;
    }

    // Setters

    /**
     * Sets the spacecraft state for when the satellite entered the field of view.
     * <p>
     * This method is used to complete incomplete events by adding the enter state
     * after the event was initially created. This commonly occurs when:
     * <ul>
     * <li>A backward search finds where a satellite (already visible) originally
     * entered FOV</li>
     * <li>Progressive event construction completes with the entry point</li>
     * <li>Mock/synthetic events are being built incrementally</li>
     * </ul>
     * </p>
     * <p>
     * <b>Usage Context:</b> Typically called by
     * {@link RealTimeSatelliteTrackingModule} after performing a backward search to
     * locate the FOV entry point for satellites that were already visible at
     * simulation start.
     * </p>
     * <p>
     * <b>Thread Safety:</b> This method is not synchronized. Callers must ensure
     * that modifications occur within a single computation context and that
     * completed events are not modified concurrently.
     * </p>
     * 
     * @param enterState the spacecraft state at FOV entry (AOS); may be
     *                   {@code null} to clear the enter state, though this is
     *                   uncommon
     * @see #getEnterState()
     * @see #hasEnterState()
     * @see RealTimeSatelliteTrackingModule#handleBackwardSearchEvent(SpacecraftState,
     *      boolean)
     */
    public void setEnterState(SpacecraftState enterState) {
        this.enterState = enterState;
    }

    /**
     * Sets the spacecraft state for when the satellite left the field of view.
     * <p>
     * This method is used to complete incomplete events by adding the leave state
     * after the event was initially created. This commonly occurs when:
     * <ul>
     * <li>Normal propagation detects the FOV exit after detecting the entry</li>
     * <li>A forward search finds where a satellite (still visible) will eventually
     * exit FOV</li>
     * <li>Progressive event construction completes with the exit point</li>
     * <li>Mock/synthetic events are being built incrementally</li>
     * </ul>
     * </p>
     * <p>
     * <b>Usage Context:</b> Typically called by tracking modules when:
     * <ul>
     * <li>{@link RealTimeSatelliteTrackingModule}: When exit event is detected
     * during normal propagation or found during forward search</li>
     * <li>{@link BatchSatelliteTrackingModule}: When the complete overpass is
     * detected</li>
     * </ul>
     * </p>
     * <p>
     * <b>Thread Safety:</b> This method is not synchronized. Callers must ensure
     * that modifications occur within a single computation context and that
     * completed events are not modified concurrently.
     * </p>
     * 
     * @param leaveState the spacecraft state at FOV exit (LOS); may be {@code null}
     *                   to clear the leave state, though this is uncommon
     * @see #getLeaveState()
     * @see #hasLeaveState()
     * @see RealTimeSatelliteTrackingModule#handleDefaultPropagationEvent(SpacecraftState,
     *      boolean)
     * @see RealTimeSatelliteTrackingModule#handleForwardSearchEvent(SpacecraftState,
     *      boolean)
     */
    public void setLeaveState(SpacecraftState leaveState) {
        this.leaveState = leaveState;
    }

    public String toString() {
        AbsoluteDate start = enterState.getDate();
        AbsoluteDate end = leaveState.getDate();
        double duration = end.durationFrom(start);
        int minutes = (int)duration / 60;
        int seconds = (int)duration % 60;
        return tle.toString() + ", Overpass Start: " + start.toString() +
                ", Overpass Finish: " + end.toString() + ", Overpass Duration: " + 
                duration + " == to min:sec: " + minutes + ":" + seconds + "\n";
    }
}
