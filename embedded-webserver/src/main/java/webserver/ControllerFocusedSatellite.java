/*
 * @(#)ControllerFocusedSatellite.java 1.0 2025/11/17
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
package webserver;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import core.Scheduler;
import data.session.SessionDataExtractable;
import data.session.SessionData;
import scheduling.SolvedTimeWindow;

/**
 * Specifies handler routine for GET requests to http endpoint.
 *
 * @version 1.0 17 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
@RestController
public class ControllerFocusedSatellite {

    private final Scheduler scheduler;

    /**
     * Constructor of this class.
     * 
     * @param scheduler SSA component storing scheduled/active overpass windows
     */
    public ControllerFocusedSatellite(Scheduler scheduler) { this.scheduler = scheduler; }

    /**
     * Handles {@code GET} requests for the specified http endpoint. Information
     * about the currently overpassing satellite are shared, which are associated
     * and stored within a session.
     * 
     * @return instance of SessionDate containing all satellite-specific information
     *         that can be easily converted to a standardized string or null, if no
     *         session is currently marked as the active solution (there is no
     *         overpass happening)
     */
    @GetMapping("/focusedSatellite") @CrossOrigin
    public SessionData handle() {

        SolvedTimeWindow solution = scheduler.getActiveSolution().get();
        SessionDataExtractable session = solution != null ? solution.getSession() : null;

        if (session == null)
            return null;
        return session.extractData();
    }
}
