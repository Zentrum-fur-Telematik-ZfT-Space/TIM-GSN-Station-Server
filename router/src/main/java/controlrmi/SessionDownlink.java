/*
 * @(#)SessionDownlink.java 1.2 2026/03/16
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

import java.util.HexFormat;
import java.util.Queue;

import datahandling.DownlinkHandler;
import utility.config.Config;
import utility.debug.DebugLogger;

/**
 * Manages the processing and forwarding of downlink data received from a
 * satellite.
 * <p>
 * This class continuously monitors a queue of decoded data packets received
 * from the GNU Radio flowgraph and forwards them to a handler for processing.
 * The data has already been demodulated and decoded by the time it reaches this
 * class.
 * <p>
 * The class is designed to run in a dedicated thread, continuously polling the
 * queue and forwarding packets in the order they were received. Debug output
 * can be enabled to log received data in hexadecimal format.
 *
 * @see DownlinkHandler
 * @see SessionUplink
 * 
 * @version 1.2 16th Mar 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class SessionDownlink {

    private final Queue<byte[]> downlinkQueue;
    private final DownlinkHandler report;

    /**
     * Constructs a new downlink data processor.
     * <p>
     * The provided queue must be thread-safe (e.g.,
     * {@link java.util.concurrent.ConcurrentLinkedQueue}) as it is accessed
     * concurrently by the GNU Radio data stream (producing packets) and this
     * processor (consuming packets).
     * 
     * @param downlinkQueue   thread-safe queue containing decoded data packets
     *                        received from the satellite; each packet is a byte
     *                        array
     * @param downlinkHandler handler that processes decoded data packets in the
     *                        order they were received
     */
    public SessionDownlink(Queue<byte[]> downlinkQueue, DownlinkHandler downlinkHandler) {
        this.downlinkQueue = downlinkQueue;
        report = downlinkHandler;
    }

    /**
     * Continuously processes and forwards received downlink data until interrupted.
     * <p>
     * This method is designed to run in a dedicated thread. It repeatedly:
     * <ol>
     * <li>Checks the queue for new data packets via {@link #handleExistingData()}</li>
     * <li>Forwards any available packets to the handler</li>
     * <li>Sleeps for 25 ms before the next check</li>
     * </ol>
     * <p>
     * If an {@link InterruptedException} occurs during sleep, the loop exits
     * immediately. The thread-interrupt status is intentionally <em>not</em>
     * restored because the application is designed to continue running and handle
     * graceful shutdown via other mechanisms.
     * <p>
     * <strong>Thread Safety:</strong> This method should be called from a single
     * dedicated thread. The downlink queue itself must be thread-safe to coordinate
     * with the GNU Radio flowgraph adding data concurrently.
     */
    public void downlinkSendThread() {
        while (!Thread.currentThread().isInterrupted()) {
            try {
                handleExistingData();
                Thread.sleep(25);
            }
            catch (InterruptedException e) {
                // Exit the loop on interrupt. Do NOT restore the interrupt flag
                // because the application wants to continue running after shutdown.
                DebugLogger.printLogString(
                    "Downlink send thread interrupted - exiting loop.");
            }
        }
    }

    /**
     * Processes all data packets currently in the queue and forwards them to the
     * handler.
     * <p>
     * Uses {@link Queue#poll()} to atomically dequeue packets one at a time until
     * the queue is empty. For each packet:
     * <ul>
     * <li>Logs the current queue size (approximate, since the queue is
     * concurrent)</li>
     * <li>Optionally logs the packet contents in hexadecimal (if RX debugging is
     * enabled)</li>
     * <li>Forwards the raw data to the handler</li>
     * </ul>
     * <p>
     * Debug output is controlled by the {@code debug.rx} configuration flag. When
     * enabled, each received packet is logged in hexadecimal format for inspection.
     * <p>
     * <strong>Concurrency Note:</strong> Because the queue is modified concurrently
     * by the GNU Radio data stream thread, the reported queue size is a snapshot
     * and may not reflect the exact number of packets remaining. This is acceptable
     * for diagnostic logging.
     *
     * @see Config.ConfigDebug#getRx()
     */
    public void handleExistingData() {
        Config config = Config.get();
        boolean printRxInfo = config.getDebug().getRx();

        byte[] received;
        while ((received = downlinkQueue.poll()) != null) {
            DebugLogger.printLogString("Received, downlink queue size: " + downlinkQueue.size());

            if (printRxInfo) {
                DebugLogger.printLogString("RX: " + HexFormat.of().formatHex(received));
            }
            report.handleRawData(received);
        }
    }
}
