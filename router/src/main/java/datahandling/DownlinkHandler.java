/*
 * @(#)DownlinkHandler.java 1.1 2026/02/03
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
package datahandling;

import controlrmi.SessionDownlink;

/**
 * Interface for processing raw data received from satellite downlink
 * transmissions.
 * <p>
 * Implementations of this interface define how decoded data packets from
 * satellites should be processed after reception. The data has already been
 * demodulated and decoded by the GNU Radio flowgraph when it reaches the
 * handler.
 * <p>
 * Common implementations might:
 * <ul>
 * <li>Parse protocol-specific packet structures (e.g., AX.25, CCSDS)</li>
 * <li>Validate packet integrity (CRC checks, sequence numbers)</li>
 * <li>Forward data to telemetry processing systems</li>
 * <li>Log received data for analysis</li>
 * <li>Trigger alerts or automated responses based on packet contents</li>
 * </ul>
 * <p>
 * Handlers are typically registered with {@link SessionDownlink} which
 * continuously monitors the downlink queue and forwards received packets to the
 * handler in the order they were received.
 * <p>
 * <strong>Thread Safety:</strong> Implementations should be thread-safe as they
 * may be called from the downlink processing thread while other components
 * access shared state.
 *
 * @see SessionDownlink
 * @see DownlinkHandlerSidsOptional
 * 
 * @version 1.1 3rd Feb 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public interface DownlinkHandler {

    /**
     * Processes raw data received from a satellite downlink.
     * <p>
     * This method is called by {@link SessionDownlink} for each packet received
     * from the GNU Radio flowgraph. The data has already been demodulated and
     * decoded but may require further protocol-specific processing (e.g., AX.25
     * parsing, KISS frame extraction, CRC validation).
     * <p>
     * Implementations should handle errors gracefully without throwing exceptions,
     * as throwing exceptions could disrupt continuous packet reception during a
     * satellite pass. Invalid or corrupted data should be logged and discarded.
     * <p>
     * <strong>Performance Note:</strong> This method is called frequently during
     * active satellite passes. Implementations should avoid blocking operations or
     * expensive computations that could delay processing of subsequent packets.
     * 
     * @param data the received data packet as raw bytes, already demodulated and
     *             decoded by the flowgraph; never {@code null} but may be empty or
     *             corrupted
     */
    public void handleRawData(byte[] data);
}
