/*
 * @(#)GnuRadioDataStream.java 1.0 2025/11/21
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
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.Socket;
import java.net.SocketException;
import java.util.List;

import encoding.kiss.KISSFraming;
import encoding.reusable.BytePayload;
import utility.debug.DebugLogger;

/**
 * Class establishing up- and downlink connection to flowgraph.
 *
 * @version 1.0 23 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class GnuRadioDataStream {

    private int uplinkPort;
    private int downlinkPort;
    private Socket uplinkSocket;
    private Socket downlinkSocket;
    private List<byte[]> uplinkQueue;
    private List<byte[]> downlinkQueue;
    GnuRadioManager manager;
    private boolean active;

    /**
     * Constructor of this class.
     * 
     * @param uplinkPort    port of the uplink socket
     * @param downlinkPort  port of the downlink socket
     * @param uplinkQueue   queue for telecommands
     * @param downlinkQueue queue for telemetry (and telecommands if configured)
     * @param manager       manager for the connection between router and flowgraph
     * @throws IOException if setting up the links is not successful
     */
    public GnuRadioDataStream(int uplinkPort, int downlinkPort, List<byte[]> uplinkQueue,
        List<byte[]> downlinkQueue, GnuRadioManager manager) throws IOException {
        this.uplinkPort = uplinkPort;
        this.downlinkPort = downlinkPort;
        this.uplinkQueue = uplinkQueue;
        this.downlinkQueue = downlinkQueue;
        this.manager = manager;
        active = true;
        setupConnection();
    }

    /**
     * Establishes the uplink by creating a socket with the given port number to the
     * locally running flowgraph using the loopback interface (localhost).
     * 
     * @throws IOException when I/O exception occurs during socket creation or if
     *                     there is an underlying protocol error
     */
    private void connectUplink() throws IOException {
        uplinkSocket = new Socket(InetAddress.getByName(null), uplinkPort);
        uplinkSocket.setTcpNoDelay(true);
        uplinkSocket.setKeepAlive(true);
    }

    /**
     * Establishes the downlink by creating a socket with the given port number to
     * the locally running flowgraph using the loopback interface (localhost).
     * 
     * @throws IOException when I/O exception occurs during socket creation or if
     *                     there is an underlying protocol error
     */
    private void connectDownlink() throws IOException {
        downlinkSocket = new Socket(InetAddress.getByName(null), downlinkPort);
        downlinkSocket.setTcpNoDelay(true);
        downlinkSocket.setKeepAlive(true);
    }

    /**
     * Checks wether both links are still established or if the shut down method was
     * could by external component.
     * 
     * @return flag wether the links are still active
     */
    public boolean isStillConnected() { return active; }

    /**
     * Sets active flag to true forcing both thread to break out of there loops and
     * terminate.
     */
    public void shutDown() { active = false; }

    /**
     * Sets up the connection between router and flowgraph by establishing the
     * socket-based links and starting both up- and downstream thread to handle the
     * incoming data in both directions.
     * 
     * @throws IOException when etablishing the socket-based links fails
     */
    private void setupConnection() throws IOException {
        DebugLogger.printLogString("Trying to connect data line");
        try {
            connectUplink();
            connectDownlink();
            active = true;
            new Thread(() -> upstreamThread(uplinkSocket)).start();
            new Thread(() -> downlinkThread(downlinkSocket)).start();
            DebugLogger.printLogString("Up- and downlink connection to Flowgraph established!");
        }
        catch (IOException e) {
            DebugLogger.printErrorString(
                "Error while creating up- or downlink thread, error is " + e.getMessage());
        }
    }

    /**
     * Gets packets to be send from designated uplink queue and sends it via the
     * socket-based connection to the flowgraph. If there is an error or the socket
     * is just closed, it attmepts to reconnect two time.
     * 
     * @param socket socket used to connect to the flowgraph for telecommands
     */
    private void upstreamThread(Socket socket) {
        int reconnectTries = 2;

        while (active) {
            try {
                Thread.sleep(1000);
                OutputStream cOut = socket.getOutputStream();
                InputStream cIn = socket.getInputStream();

                while (socket.isConnected() && active) {
                    if (!uplinkQueue.isEmpty()) {
                        byte[] packet = uplinkQueue.get(0);
                        uplinkQueue.remove(0);
                        cOut.write(packet);
                        DebugLogger.printLogString("Uplinked. Queue Length: " + uplinkQueue.size());
                        cOut.flush();
                    }

                    /*
                     * If the stream says there is data to read, but it fails, we can expect the
                     * socket to be closed. There shouldn't be any data to read since it's
                     * writeonly.
                     */
                    if (cIn.available() > 0) {
                        byte[] ayJo = new byte[1];

                        if (cIn.read(ayJo) == -1) {
                            DebugLogger.printErrorString("Uplink socket " + socket.getInetAddress()
                                + ":" + socket.getPort() + " is not available.");
                            socket.close();
                            active = false;
                        }
                    }
                }
            }
            catch (Exception e) {
                DebugLogger.printErrorString("Error in uplink, error is " + e.getMessage());
                e.printStackTrace();
            }

            try {
                if (this.manager.getRouter() != null && reconnectTries <= 0) {
                    this.manager.getRouter().failureRecovery();
                }

                Thread.sleep(1000);
                connectUplink();
                socket = uplinkSocket;
            }
            catch (InterruptedException | IOException e) {
                reconnectTries--;
                DebugLogger.printErrorString(
                    "uplink socket " + socket.getInetAddress() + ":" + socket.getPort()
                        + " is not available - reconnect failed! " + reconnectTries
                        + " tries left.");
            }

        }

        DebugLogger.printLogString("Uplink Thread terminated.");
    }

    /**
     * Gets packets that have been received and demodulated by the flowgraph and
     * KISS encodes them before putting them into the designated downlink queue for
     * the router to receive. If there is an error or the socket is just closed, it
     * attmepts to reconnect two time.
     * 
     * @param socket socket used to connect to the flowgraph for telemetry
     */
    private void downlinkThread(Socket socket) {
        int reconnectTries = 5;

        KISSFraming kiss = new KISSFraming();
        while (active) {
            try {
                Thread.sleep(1000);
                InputStream cIn = socket.getInputStream();

                while (socket.isConnected() && active) {
                    byte[] pckts = new byte[1];

                    if (cIn.read(pckts) == -1) { // failed to read bytes -> socket is gone
                        DebugLogger.printErrorString("Downlink socket " + socket.getInetAddress()
                            + ":" + socket.getPort() + " is not available.");
                        socket.close();
                        break;
                    }

                    BytePayload result = kiss.decodeSingle(pckts[0], BytePayload.class);
                    if (result != null)
                        downlinkQueue.add(result.encode());
                }
            }
            catch (Exception e) {
                DebugLogger.printErrorString("Error in downlink, error is " + e.getMessage());
                e.printStackTrace();
            }

            try {
                if (manager.getRouter() != null && reconnectTries <= 0) {
                    manager.getRouter().failureRecovery();
                    active = false;
                }

                Thread.sleep(1000);
                connectDownlink();
                socket = downlinkSocket;
            }
            catch (InterruptedException | IOException e) {
                reconnectTries--;
                DebugLogger.printErrorString(
                    "Downlink socket " + socket.getInetAddress() + ":" + socket.getPort()
                        + " is not available - reconnect failed! " + reconnectTries
                        + " tries left.");
            }
        }

        DebugLogger.printLogString("Downlink thread terminated.");
    }
}
