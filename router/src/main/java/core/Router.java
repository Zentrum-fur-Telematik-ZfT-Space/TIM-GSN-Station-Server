/*
 * @(#)Router.java 1.0 2025/11/21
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

import controlrmi.FrequencyThread;
import controlrmi.SessionDownlink;
import controlrmi.SessionUplink;
import data.eventinterfaces.EventHandler;
import data.session.SessionDataExtractable;
import datahandling.DownlinkHandlerSidsOptional;
import gnuconnection.GnuRadioManager;
import gnuconnection.GnuRadioVariablesDriver;
import utility.config.Config;
import utility.debug.DebugLogger;

/**
 * Class characterizing the feature set of the router sub-module.
 *
 * @version 1.0 20 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class Router implements EventHandler<SessionDataExtractable> {

    private GnuRadioManager connection;
    private GnuRadioVariablesDriver driver;
    private Scheduler scheduler;
    private SessionUplink uplink;
    private DownlinkHandlerSidsOptional downlinkSet;
    private SessionDownlink downlink;
    private FrequencyThread thread;
    private Thread downlinkThread;

    /**
     * Constructor function of this class.
     * 
     * @param connection connection flowgraph and router component
     * @param driver     controller for setting frequency quantities at the
     *                   flowgraph
     * @param scheduler  scheduler component of the SSA
     * @param propagator propagator component of the SSA
     */
    public Router(GnuRadioManager connection, GnuRadioVariablesDriver driver, Scheduler scheduler,
        Propagator propagator) {
        this.connection = connection;
        this.driver = driver;
        this.scheduler = scheduler;

        connection.registerRouter(this);

        // setup uplink
        uplink = new SessionUplink(connection.getUplinkSink(), connection.getDownlinkSource());

        // setup downlink
        downlinkSet = new DownlinkHandlerSidsOptional(propagator.getSatelliteTracker(),
            propagator.isInTestMode());
        downlink = new SessionDownlink(connection.getDownlinkSource(), downlinkSet);
        downlinkThread = new Thread(() -> downlink.downlinkSendThread());
        downlinkThread.start();

        Config config = Config.get();
        double freqUpdateRate = config.getGsnSystem().getTestMode() ? 60.0 * 60.0 * 24.0
            : config.getRouter().getDopplerUpdateRate(); // in test mode GEO sat, so doppler doesn't
                                                         // need to
        // be updated frequently
        thread = new FrequencyThread(propagator, this.driver, freqUpdateRate,
            config.getGsnSystem().getTestMode());
        scheduler.getActiveSession().subscribe(this);
        onEventOccurred(scheduler.getActiveSession().get());
    }

    /**
     * Tries to work-around occured error by "restarting" some of the tx/rx
     * components. It clears frequency thread, up- and downlink session as well as
     * the modulation of the flowgraph.
     */
    public void failureRecovery() {
        onEventOccurred(null);

        try {
            Thread.currentThread();
            Thread.sleep(10000L);
        }
        catch (InterruptedException e) {
            DebugLogger.printErrorString(
                "The current thread could not be sent to sleep. Cause: " + e.getMessage());
        }

        onEventOccurred(scheduler.getActiveSession().get());
    }

    /**
     * Function specifying steps for handling an event the router is listening to.
     * If the subscribed session has been cleared, it clears the associated
     * resources or updates them with the information stored at the session.
     * 
     * @param active the session currently used for tx/rx
     */
    @Override
    public void onEventOccurred(SessionDataExtractable active) {
        if (active == null) {
            downlinkSet.clearSession();
            uplink.clearSession();
            connection.clearModulation();
            thread.stopThread();
            DebugLogger.printLogString("Updated Schedule: None");
        }
        else {
            downlinkSet.setActiveSession(active);
            uplink.updateSession(active);
            connection.setModulation(active.getModulation().get());
            thread.startForSession(active);
            DebugLogger.printLogString("Updated Schedule: " + active.getName());
        }
    }
}
