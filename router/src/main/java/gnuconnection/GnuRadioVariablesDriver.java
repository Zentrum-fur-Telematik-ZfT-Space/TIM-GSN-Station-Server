/*
 * @(#)GnuRadioVariablesDriver.java 1.2 2026/03/16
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
import java.nio.charset.StandardCharsets;

import utility.debug.DebugLogger;

/**
 * Simple driver that maintains a (re-)connectable socket to a GNU Radio
 * variables port and provides convenience setters for commonly used variable
 * names.
 *
 * <h3>Modes of operation</h3>
 * <ul>
 * <li><b>Server mode</b> ({@code isServer == true}): opens a
 * {@link ServerSocket} and accepts a single connection. The server
 * socket is re-created each iteration so the next connection is accepted
 * automatically if the previous one drops.</li>
 * <li><b>Client mode</b> ({@code isServer == false}): repeatedly tries to
 * connect to a local TCP listener on the loopback interface.</li>
 * </ul>
 *
 * <h3>Wire protocol</h3>
 * Every setter serialises an ASCII command of the form
 * {@code "SET <TARGET> <VALUE>\n"} to the socket and flushes it. If the
 * socket is unavailable the write is silently dropped and a background
 * reconnection is scheduled.
 *
 * <h3>Thread-safety</h3>
 * All public methods are safe to call from any thread. The cached
 * {@code lastXxx} values are declared {@code volatile} so a getter on one
 * thread always sees the value written by the most recent setter call,
 * regardless of which thread made that call.
 *
 * <h3>Lifecycle</h3>
 * The class implements {@link AutoCloseable}. {@link #close()} stops the
 * background thread and closes the socket. After {@link #close()} returns
 * no further setter will attempt to reconnect or write.
 *
 * @version 1.2 16th Mar 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class GnuRadioVariablesDriver implements AutoCloseable {

    private final int port;
    private final boolean isServer;

    /**
     * Current socket; {@code volatile} so {@link #setParameter} sees updates
     * written by the connection thread without an explicit lock.
     */
    private volatile Socket socket;

    /**
     * Background thread that runs {@link #waitForConnection}. Guarded by
     * {@code this} (see {@link #tryConnecting()} and {@link #close()}).
     */
    private Thread connectionThread;

    /**
     * Set to {@code true} by {@link #close()}. Prevents setters from
     * restarting the connection thread after shutdown.
     */
    private volatile boolean closed;

    // Volatile so that cross-thread getter/setter pairs always see the latest
    // value without requiring full synchronisation.
    private volatile double lastDownlinkBase;
    private volatile double lastDownlinkDoppler;
    private volatile int lastDownlinkModulation;
    private volatile double lastUplinkStrength;
    private volatile double lastUplinkBase;
    private volatile double lastUplinkDoppler;
    private volatile int lastUplinkModulation;
    private volatile boolean lastPassActive;
    private volatile String lastSatName;

    /**
     * Creates the driver and immediately starts the background connection
     * thread.
     *
     * @param port     TCP port to listen on (server) or connect to (client)
     * @param isServer {@code true} → server socket; {@code false} → client
     */
    public GnuRadioVariablesDriver(int port, boolean isServer) {
        this.port = port;
        this.isServer = isServer;
        tryConnecting();
    }

    /**
     * Stops the background thread and closes the underlying socket.
     * Idempotent and safe to call from any thread. After this method
     * returns no setter will trigger a reconnection.
     */
    @Override
    public synchronized void close() {
        if (closed)
            return;
        closed = true;

        if (connectionThread != null) {
            connectionThread.interrupt();
            try {
                connectionThread.join(2_000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            connectionThread = null;
        }
        closeSocket();
    }

    /**
     * Closes {@link #socket} if it is non-null. Errors are logged but not
     * propagated so that cleanup code can continue unconditionally.
     */
    private void closeSocket() {
        Socket s = socket;
        if (s != null) {
            try {
                s.close();
            } catch (IOException e) {
                DebugLogger.printErrorString("GnuRadioVariablesDriver: error closing socket – " + e.getMessage());
            }
            socket = null;
        }
    }

    /**
     * Starts the background connection thread if one is not already alive.
     * Synchronised on {@code this} so that it cannot race with {@link #close()}.
     */
    private synchronized void tryConnecting() {
        if (closed)
            return;
        if (connectionThread != null && connectionThread.isAlive())
            return;

        connectionThread = new Thread(this::waitForConnection, "GnuRadio-Variables");
        connectionThread.setDaemon(true);
        connectionThread.start();
    }

    /**
     * Background loop that (re-)establishes the socket.
     *
     * <p>
     * <b>Server path:</b> a fresh {@link ServerSocket} is created each
     * iteration; {@link ServerSocket#accept()} blocks until a client
     * connects. The accepted socket is kept open; the server socket is closed
     * via try-with-resources.
     * </p>
     *
     * <p>
     * <b>Client path:</b> if the current socket is already connected the
     * thread sleeps 1 s and checks again. Otherwise a new
     * {@link Socket} to {@code localhost} is opened.
     * </p>
     *
     * <p>
     * The loop exits when the thread is interrupted or {@link #closed} is
     * {@code true}.
     * </p>
     */
    private void waitForConnection() {
        while (!Thread.currentThread().isInterrupted() && !closed) {
            try {
                DebugLogger.printTraceString("GR-FREQ: WaitForConnection");

                if (isServer) {
                    try (ServerSocket ss = new ServerSocket(port)) {
                        socket = ss.accept();
                    }
                } else {
                    Socket s = socket; // stable local copy
                    if (s != null && s.isConnected() && !s.isClosed()) {
                        Thread.sleep(1_000);
                        continue;
                    }
                    socket = new Socket(InetAddress.getByName(null), port);
                }

                socket.setTcpNoDelay(true);
                DebugLogger.printLogString("GR-FREQ: Connected");

            } catch (IOException e) {
                DebugLogger.printLogString(
                        "GR-FREQ: waiting for connection - " + e.getMessage());
                closeSocket(); // discard broken socket
                try {
                    Thread.sleep(1_000);
                } // back-off
                catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt(); // restore flag; loop exits
            }
        }
    }

    /**
     * Sets the downlink carrier base frequency.
     * 
     * @param value frequency in the units expected by the flowgraph
     */
    public void setDownlinkBase(double value) {
        lastDownlinkBase = value;
        setParameter("Downlink_base_f", "" + value);
    }

    /**
     * Sets the downlink Doppler-correction offset.
     * 
     * @param value offset in the units expected by the flowgraph
     */
    public void setDownlinkDoppler(double value) {
        lastDownlinkDoppler = value;
        setParameter("Downlink_Doppler_f", "" + value);
    }

    /**
     * Sets the downlink modulation identifier.
     * 
     * @param value modulation ID expected by the flowgraph
     */
    public void setDownlinkModulation(int value) {
        lastDownlinkModulation = value;
        setParameter("Downlink_modulation", "" + value);
    }

    /**
     * Sets the uplink signal-strength (gain) parameter.
     * 
     * @param value strength value expected by the flowgraph
     */
    public void setUplinkStrength(double value) {
        lastUplinkStrength = value;
        setParameter("Uplink_strength", "" + value);
    }

    /**
     * Sets the uplink carrier base frequency.
     * 
     * @param value frequency in the units expected by the flowgraph
     */
    public void setUplinkBase(double value) {
        lastUplinkBase = value;
        setParameter("Uplink_base_f", "" + value);
    }

    /**
     * Sets the uplink Doppler-correction offset.
     * 
     * @param value offset in the units expected by the flowgraph
     */
    public void setUplinkDoppler(double value) {
        lastUplinkDoppler = value;
        setParameter("Uplink_Doppler_f", "" + value);
    }

    /**
     * Sets the uplink modulation identifier.
     * 
     * @param value modulation ID expected by the flowgraph
     */
    public void setUplinkModulation(int value) {
        lastUplinkModulation = value;
        setParameter("Uplink_Modulation", "" + value);
    }

    /**
     * Signals whether a satellite pass is currently active.
     * 
     * @param value {@code true} → active (sends {@code "1"}),
     *              {@code false} → inactive (sends {@code "0"})
     */
    public void setPassActive(boolean value) {
        lastPassActive = value;
        setParameter("PASS_ACTIVE", value ? "1" : "0");
    }

    /**
     * Sets the satellite-name parameter used by the flowgraph.
     * 
     * @param value satellite name (must not contain newlines)
     */
    public void setSatName(String value) {
        lastSatName = value;
        setParameter("SAT_NAME", value);
    }

    /** @return last value passed to {@link #setDownlinkBase} */
    public double getDownlinkBase() {
        return lastDownlinkBase;
    }

    /** @return last value passed to {@link #setDownlinkDoppler} */
    public double getDownlinkDoppler() {
        return lastDownlinkDoppler;
    }

    /** @return last value passed to {@link #setDownlinkModulation} */
    public int getDownlinkModulation() {
        return lastDownlinkModulation;
    }

    /** @return last value passed to {@link #setUplinkStrength} */
    public double getUplinkStrength() {
        return lastUplinkStrength;
    }

    /** @return last value passed to {@link #setUplinkBase} */
    public double getUplinkBase() {
        return lastUplinkBase;
    }

    /** @return last value passed to {@link #setUplinkDoppler} */
    public double getUplinkDoppler() {
        return lastUplinkDoppler;
    }

    /** @return last value passed to {@link #setUplinkModulation} */
    public int getUplinkModulation() {
        return lastUplinkModulation;
    }

    /** @return last value passed to {@link #setPassActive} */
    public boolean isPassActive() {
        return lastPassActive;
    }

    /** @return last value passed to {@link #setSatName} */
    public String getSatName() {
        return lastSatName;
    }

    /**
     * Writes {@code "SET <target> <value>\n"} (US-ASCII) to the socket and
     * flushes.
     *
     * <p>
     * If the socket is {@code null}, closed, or an {@link IOException}
     * occurs during the write the command is silently dropped and a
     * reconnection is requested via {@link #tryConnecting()}. Nothing is
     * propagated to the caller so that setters remain fire-and-forget.
     * </p>
     *
     * @param target variable name expected by the flowgraph
     * @param value  textual representation of the value
     * @return {@code true} if the command was written and flushed;
     *         {@code false} if the socket was unavailable or the write failed
     */
    private boolean setParameter(String target, String value) {
        if (closed)
            return false; // shut down – do nothing

        Socket s = socket; // stable local copy
        if (s == null || s.isClosed()) {
            tryConnecting();
            return false;
        }

        try {
            OutputStreamWriter w = new OutputStreamWriter(s.getOutputStream(), StandardCharsets.US_ASCII);
            w.write("SET " + target + " " + value + "\n");
            w.flush();
            DebugLogger.printTraceString("SET " + target + " " + value);
            return true;
        } catch (IOException e) {
            DebugLogger.printLogString(
                    "GR-FREQ: error sending " + target + " – " + e.getMessage());
            closeSocket();
            tryConnecting();
            return false;
        }
    }
}
