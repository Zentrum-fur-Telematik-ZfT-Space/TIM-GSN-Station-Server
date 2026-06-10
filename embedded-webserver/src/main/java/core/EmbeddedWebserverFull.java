/*
 * @(#)EmbeddedWebserverFull.java 1.0 2025/11/17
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
package core;

import java.util.HashMap;
import java.util.Map;

import org.springframework.boot.SpringApplication;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.support.GenericApplicationContext;

import webserver.ControllerFocusedSatellite;
import webserver.ControllerGroundStation;
import webserver.ControllerPlanning;
import webserver.ControllerStatus;
import webserver.ControllerStatusSub;
import data.registry.RegistryDataExtractable;

/**
 * Sets up complete spring boot, embedded webserver for status dashboard.
 *
 * @version 1.0 17 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class EmbeddedWebserverFull {

    private final SpringApplication app;

    /**
     * Constructor of this class.
     * 
     * @param registry   data class storing all available sessions
     * @param scheduler  SSA component storing scheduled/active overpass windows
     * @param propagator SSA component calculating antenna pointings as well as
     *                   overpass data
     */
    public EmbeddedWebserverFull(RegistryDataExtractable registry, Scheduler scheduler,
        Propagator propagator) {
        this(registry, scheduler, propagator, 7210);
    }

    /**
     * Constructor of this class specifying port and creating controllers for http
     * entpoints.
     * 
     * @param registry   data class storing all available sessions
     * @param scheduler  SSA component storing scheduled/active overpass windows
     * @param propagator SSA component calculating antenna pointings as well as
     *                   overpass data
     * @param port       port of the spring boot webserver
     */
    public EmbeddedWebserverFull(RegistryDataExtractable registry, Scheduler scheduler,
        Propagator propagator,
        int port) {
        app = new SpringApplication(SimpleConfig.class);

        Map<String, Object> settings = new HashMap<>();
        settings.put("server.port", port);
        settings.put("spring.application.name", "Embedded Webserver");
        settings.put("spring.http.converters.preferred-json-mapper", "gson");
        settings.put("springdoc.api-docs.path", "/api-docs");
        settings.put("springdoc.swagger-ui.path", "/");
        settings.put("logging.level.root", "OFF");

        app.setDefaultProperties(settings);
        app.addInitializers((ApplicationContextInitializer<GenericApplicationContext>) context -> {
            context.registerBean(ControllerFocusedSatellite.class,
                () -> new ControllerFocusedSatellite(scheduler));
            context.registerBean(ControllerPlanning.class,
                () -> new ControllerPlanning(scheduler, propagator.getComputeModule()));
            context.registerBean(ControllerStatus.class,
                () -> new ControllerStatus(scheduler, propagator.getSatelliteTracker()));
            context.registerBean(ControllerStatusSub.class,
                () -> new ControllerStatusSub(registry, propagator, scheduler));
            context.registerBean(ControllerGroundStation.class,
                ControllerGroundStation::new);
        });
        app.run();
    }
}
