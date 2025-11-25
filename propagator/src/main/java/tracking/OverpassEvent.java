/*
 * @(#)OverpassEvent.java 1.0 2025/11/20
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

import org.orekit.propagation.SpacecraftState;
import org.orekit.propagation.analytical.tle.TLE;

/**
 * Class describing an overpass and additional util functions.
 * 
 * @version 1.0 20 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class OverpassEvent {

    private final TLE tle;
    private SpacecraftState enterState;
    private SpacecraftState leaveState;

    /**
     * Constructor of this class.
     * 
     * @param tle        tle of the overpassing satellite
     * @param startState state of the satellite at the beginning of the overpass
     * @param leaveState state of the satellite at the end of the overpass
     */
    public OverpassEvent(TLE tle, SpacecraftState startState, SpacecraftState leaveState) {
        this.tle = tle;
        enterState = startState;
        this.leaveState = leaveState;
    }

    // Getters

    /** @return the TLE describing the satellite orbit */
    public TLE getTLE() { return tle; }

    /** @return the State where the satellite entered our field of view */
    public SpacecraftState getEnterState() {
        return enterState;
    }

    /** @return indicator if there exists an enter state */
    public boolean hasEnterState() {
        return enterState != null;
    }

    /** @return the State where the satellite will leave our field of view */
    public SpacecraftState getLeaveState() {
        return leaveState;
    }

    /** @return indicator if there exists a leave state */
    public boolean hasLeaveState() {
        return leaveState != null;
    }

    // Setters
    public void setEnterState(SpacecraftState enterState) { this.enterState = enterState; }
    public void setLeaveState(SpacecraftState leaveState) { this.leaveState = leaveState; }
}
