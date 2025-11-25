/*
 * @(#)GnuRadioLauncher.java 1.0 2025/11/21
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

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.file.Paths;

import utility.debug.DebugLogger;

/**
 * Class for launching and terminating flowgraph.
 *
 * @version 1.0 23 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class GnuRadioLauncher {

    private String filePath;
    private Process process;
    private int uplinkPort;
    private int downlinkPort;

    /**
     * Constructor of this class.
     * 
     * @param filePath     path to the flowgraph python launch file
     * @param uplinkPort   port of the uplink socket
     * @param downlinkPort port of the downlink socket
     */
    public GnuRadioLauncher(String filePath, int uplinkPort, int downlinkPort) {
        this.filePath = filePath;
        this.uplinkPort = uplinkPort;
        this.downlinkPort = downlinkPort;
    }

    /**
     * Tries to connect to the flowgraph and launches it if needed. It creates two
     * thread to listen to the standard and to the error output.
     * 
     * @return if the connection was successfully established
     * @throws InterruptedException if the launching process gets interrupted
     */
    public boolean spinUpInstance() throws InterruptedException {

        if (testSockets()) {
            DebugLogger.printErrorString(
                "Gnu Radio is already running, or the localhost sockets " + uplinkPort + " and "
                    + downlinkPort + " are already in use. Please ensure they are free!");
            return false;
        }

        // try launching the python script
        try {
            String path = Paths.get(filePath).toFile().getPath();
            ProcessBuilder pb = new ProcessBuilder("python3", path);
            process = pb.start();

            // Create a separate thread for reading standard output
            new Thread(() -> {
                try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        DebugLogger.printLogString(line);
                    }
                }
                catch (IOException e) {
                    e.printStackTrace();
                }
            }).start();

            // Create a separate thread for reading error output
            new Thread(() -> {
                try (BufferedReader errorReader = new BufferedReader(
                    new InputStreamReader(process.getErrorStream()))) {
                    String line;
                    while ((line = errorReader.readLine()) != null) {
                        DebugLogger.printErrorString(line);
                        if (line.indexOf("already in use") >= 0) {
                            DebugLogger.printErrorString(
                                "Problematic flowgraph terminated, please wait for automatic relaunch (10 sec)");
                            process.destroy();
                        }
                    }
                }
                catch (IOException e) {
                    e.printStackTrace();
                }
            }).start();
        }
        catch (IOException | UnsupportedOperationException ex) {
            DebugLogger.printErrorString("Failed to start gnu radio :c");
            return false;
        }

        while (true) {
            if (testSockets()) {
                DebugLogger.printLogString("GR-RXTX: Connection Established");
                return true;
            }

            // if gnu is already launched, just wait until the socket can be established
            DebugLogger.printTraceString("Awaiting GnuRadio Launch ...");
            Thread.sleep(1000);
        }
    }

    /**
     * Tries to manage launched child process by destroying it after use.
     */
    public void cleanUpInstance() {
        if (process != null)
            process.destroy();
        process = null;
    }

    /**
     * Tests wether a socket-based connection could be established in up- and downlink.
     * 
     * @return true if successful, false otherwise
     */
    private boolean testSockets() {
        try {
            Socket uplinkSocket = new Socket(InetAddress.getByName(null), uplinkPort);
            uplinkSocket.close();
            Socket downLinkSocket = new Socket(InetAddress.getByName(null), downlinkPort);
            downLinkSocket.close();
            return true;
        }
        catch (IOException e) {
            return false;
        }
    }
}
