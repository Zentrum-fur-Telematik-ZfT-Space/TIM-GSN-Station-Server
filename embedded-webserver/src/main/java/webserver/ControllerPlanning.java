/*
 * @(#)ControllerPlanning.java 1.0 2025/11/17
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

import org.orekit.time.AbsoluteDate;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import core.Scheduler;
import scheduling.SolvedTimeWindow;
import tracking.computation.LiveSatelliteTrackingModule;

/**
 * Specifies class wrapping handler routine for GET requests to http endpoint.
 *
 * @version 1.0 17 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
@RestController
public class ControllerPlanning {

    private final Scheduler scheduler;
    private final LiveSatelliteTrackingModule liveTrackingModule;

    /**
     * Constructor of this class.
     * 
     * @param scheduler      SSA component storing scheduled/active overpass windows
     * @param trackingModule computing module of the satellite tracker working in
     *                       real time
     */
    public ControllerPlanning(Scheduler scheduler, LiveSatelliteTrackingModule trackingModule) {
        this.scheduler = scheduler;
        liveTrackingModule = trackingModule;
    }

    /**
     * Class defining data structure for the response of the planning endpoint.
     */
    public class PlanningResponse {
        private AbsoluteDate nextEvent;
        private String type;

        /**
         * Constructor of this class.
         * 
         * @param nextEvent date and time of this event type
         * @param type      specifying type of next overpass event
         */
        public PlanningResponse(AbsoluteDate nextEvent, String type) {
            this.nextEvent = nextEvent;
            this.type = type;
        }

        // Getters

        /**
         * Specifies the date and time of the next scheduled event. If no event could be
         * identified within the period under review, the furthest point in the future
         * that was taken into account is specified (end of event/scheduling horizon).
         * 
         * @return date and time as an instance of Orekit's AbsoluteDate
         */
        public AbsoluteDate getNextEvent() { return nextEvent; }

        /**
         * Characterizes the type of the event, which can be AOS - aquisition of signal
         * (prior to overpas), LOS - loss of signal (during overpass) and EVENTHORIZON
         * meaning none of the other two events could be found within the considered
         * time range/horizon.
         * 
         * @return
         */
        public String getType() { return type; }
    }

    /**
     * Handles {@code GET} requests for the specified http endpoint. A client is
     * able to request information about the current or the next overpass event of a
     * satellite.
     * 
     * @return PlanningResponse instance containing info about the overpass event
     */
    @GetMapping("/planning") @CrossOrigin
    public PlanningResponse handle() {

        if (scheduler.getAllSolutions().isEmpty()) {
            AbsoluteDate date;
            date = liveTrackingModule.getLastSimulationEnd();
            return new PlanningResponse(date, "EVENTHORIZON");
        }

        SolvedTimeWindow solution = scheduler.getActiveSolution().get();
        if (solution != null)
            return new PlanningResponse(solution.getEnd(), "LOS");

        AbsoluteDate date = scheduler.getQueuedSolution().get().getStart();
        return new PlanningResponse(date, "AOS");
    }
}
