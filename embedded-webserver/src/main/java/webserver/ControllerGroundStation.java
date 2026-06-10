/*
 * @(#)ControllerGroundStation.java 1.0 2025/11/17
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

import utility.config.Config;
import utility.config.Config.ConfigGroundStation;

/**
 * Specifies handler routine for GET requests to http endpoint.
 *
 * @version 1.0 17 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
@RestController
public class ControllerGroundStation {

    /** Makes use of default, implicit constructor. */

    /**
     * Handles {@code GET} requests for the specified http endpoint. A client will
     * be able to receive the coordinates of this ground station as well as its
     * callsign, minimum elevation, current antenna pointing and transmission
     * information.
     * 
     * @return config data class containing all ground station-specific information
     */
    @GetMapping("/groundStation") @CrossOrigin
    public ConfigGroundStation handle() { return Config.get().getGroundStation(); }
}
