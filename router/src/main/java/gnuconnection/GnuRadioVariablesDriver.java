/*
 * @(#)GnuRadioVariablesDriver.java 1.0 2025/11/21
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
package gnuconnection;

import java.io.IOException;
import java.io.OutputStreamWriter;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;

import utility.debug.DebugLogger;

/**
 * Class setting parameters of flowgraph.
 *
 * @version 1.0 23 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class GnuRadioVariablesDriver {
    private int port;
    private boolean isServer;
    private Socket socket;
    private Thread connectionThread;

    /**
     * Contructor of this class.
     * 
     * @param port     the port of the socket connection
     * @param isServer wether to create a server socket or not
     */
    public GnuRadioVariablesDriver(int port, boolean isServer) {
        this.port = port;
        this.isServer = isServer;
        tryConnecting();
    }

    /**
     * Creates and starts thread to try to establish socket-based connection.
     */
    private void tryConnecting() {
        if (connectionThread != null)
            return;
        connectionThread = new Thread(this::waitForConnection);
        connectionThread.start();
    }

    /**
     * Defines thread logic for (re-)establishing socket-based connection.
     */
    private void waitForConnection() {
        while (!Thread.currentThread().isInterrupted()) {
            try {
                DebugLogger.printTraceString("GR-FREQ: WaitForConnection");
                if (isServer) {
                    try (ServerSocket serverSocket = new ServerSocket(port)) {
                        socket = serverSocket.accept();
                    }
                }
                else {
                    if (!socket.isConnected()) {
                        socket = new Socket(InetAddress.getByName(null), port);
                    }
                    else {
                        Thread.sleep(1000);
                        continue;
                    }
                }

                socket.setTcpNoDelay(true);
                DebugLogger.printLogString("GR-FREQ: Connected");
            }
            catch (IOException | InterruptedException e) {
                DebugLogger.printLogString(
                    "Error while waiting for Gnu Radio connection, error is: " + e.getMessage());
                e.printStackTrace();
            }
        }
    }

    // Setters
    public void setDownlinkBase(double value) { setParameter("Downlink_base_f", "" + value); }
    public void setDownlinkDoppler(double value) { setParameter("Downlink_Doppler_f", "" + value); }
    public void setDownlinkModulation(int value) {
        setParameter("Downlink_modulation", "" + value);
    }
    public void setUplinkStrength(double value) { setParameter("Uplink_strength", "" + value); }
    public void setUplinkBase(double value) { setParameter("Uplink_base_f", "" + value); }
    public void setUplinkDoppler(double value) { setParameter("Uplink_Doppler_f", "" + value); }
    public void setUplinkModulation(int value) { setParameter("Uplink_Modulation", "" + value); }
    public void setPassActive(boolean value) { setParameter("PASS_ACTIVE", value ? "1" : "0"); }
    public void setSatName(String value) { setParameter("SAT_NAME", value); }
    private void setParameter(String target, String value) {
        if (socket == null || socket.isClosed()) {
            tryConnecting();
            return;
        }

        try {
            OutputStreamWriter stream = new OutputStreamWriter(socket.getOutputStream());
            stream.write("SET " + target + " " + value + "\n");
            stream.flush();
            DebugLogger.printTraceString("SET " + target + " " + value);
        }
        catch (IOException e) {
            tryConnecting();
        }
    }
}
