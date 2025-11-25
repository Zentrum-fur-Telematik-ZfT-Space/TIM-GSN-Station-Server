/*
 * @(#)SessionDownlink.java 1.0 2025/11/21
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
package controlrmi;

import java.util.Collection;
import java.util.HexFormat;

import datahandling.DownlinkHandler;
import utility.config.Config;
import utility.debug.DebugLogger;

/**
 * Class managing actions for downlink data of a session.
 *
 * @version 1.0 20 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class SessionDownlink {

    private final Collection<byte[]> downlinkQueue;
    private final DownlinkHandler report;

    /**
     * Constructor of this class.
     * 
     * @param downlinkQueue   data in bytes as received at the station and already
     *                        decoded by the flowgraph
     * @param downlinkHandler handles decoded data in the order of reception
     */
    public SessionDownlink(Collection<byte[]> downlinkQueue, DownlinkHandler downlinkHandler) {
        this.downlinkQueue = downlinkQueue;
        report = downlinkHandler;
    }

    /**
     * Defines logic of the thread which forwards received data. In case of an
     * interupt, it is logged and then continues handling the data.
     */
    public void downlinkSendThread() {
        while (!Thread.currentThread().isInterrupted()) {
            try {
                handleExistingData();
                Thread.sleep(25);
            }
            catch (InterruptedException e) {
                DebugLogger.printErrorString(
                    "Error in while handling downlink data, error is " + e.getMessage());
            }
        }
    }

    /**
     * Iterates over the queue to forward received bytes to the handler. It can be
     * configured to print a debugging message.
     */
    public void handleExistingData() {
        Config config = Config.get();
        boolean printRxInfo = config.getDebug().getRx();

        for (byte[] received : downlinkQueue) {
            DebugLogger.printLogString("Received, downlink queue size: " + downlinkQueue.size());

            if (printRxInfo) {
                DebugLogger.printLogString("RX: " + HexFormat.of().formatHex(received));
            }
            report.handleRawData(received);
            downlinkQueue.remove(received);
        }
    }
}
