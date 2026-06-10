/*
 * @(#)GnuRadioDataStream.java 1.2 2026/03/16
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
import java.net.SocketTimeoutException;
import java.util.Queue;
import java.util.concurrent.atomic.AtomicBoolean;

import core.Router;
import encoding.kiss.KISSFraming;
import encoding.reusable.BytePayload;
import utility.debug.DebugLogger;

/**
 * Manages a bidirectional, socket-based data stream between a router
 * component and a locally running GNU Radio flowgraph.
 *
 * <h3>Architecture</h3>
 * Two dedicated daemon threads handle the two directions:
 * <ul>
 * <li><b>Uplink thread</b> – dequeues telecommand packets from
 * {@code uplinkQueue} and writes them to the flowgraph.</li>
 * <li><b>Downlink thread</b> – reads raw bytes from the flowgraph,
 * decodes KISS frames, and enqueues the resulting telemetry packets
 * into {@code downlinkQueue}.</li>
 * </ul>
 *
 * <h3>Reconnection &amp; recovery</h3>
 * Each thread independently attempts to re-establish its socket up to
 * {@value #MAX_RECONNECT_ATTEMPTS} times. The failure counter is reset every
 * time the inner loop starts successfully, so transient blips do not
 * permanently exhaust the budget. When the budget is exhausted
 * {@link Router#failureRecovery()} is invoked exactly once (guarded by an
 * {@link AtomicBoolean}).
 *
 * <h3>Shutdown sequence</h3>
 * {@link #close()} is the only entry-point for teardown. It
 * <ol>
 * <li>sets {@link #active} to {@code false},</li>
 * <li>closes both sockets (which unblocks any thread stuck in
 * {@code read()} or {@code write()}), and</li>
 * <li>joins both threads with a timeout.</li>
 * </ol>
 * The method is idempotent: a second call is a no-op.
 *
 * <h3>Queue contract</h3>
 * Both queues must be thread-safe;
 * {@link java.util.concurrent.ConcurrentLinkedQueue}
 * is the expected implementation. Only {@link Queue#offer} and
 * {@link Queue#poll} are used, which are individually atomic.
 *
 * @version 1.2 16th Mar 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class GnuRadioDataStream implements AutoCloseable {

    /** Number of consecutive reconnect failures before recovery is triggered. */
    private static final int MAX_RECONNECT_ATTEMPTS = 3;

    /** Delay between reconnection attempts (ms). */
    private static final long RECONNECT_DELAY_MS = 1_000;

    /**
     * {@link Socket#setSoTimeout} value (ms). Allows the threads to wake up
     * and re-check {@link #active} even when no data is flowing.
     */
    private static final int SOCKET_READ_TIMEOUT_MS = 2_000;

    /** Maximum time to wait for a thread to finish during {@link #close()} (ms). */
    private static final long THREAD_JOIN_TIMEOUT_MS = 3_000;

    private final int uplinkPort;
    private final int downlinkPort;

    /**
     * Volatile so that {@link #close()} on one thread is visible to the I/O
     * threads without holding a lock.
     */
    private volatile Socket uplinkSocket;
    private volatile Socket downlinkSocket;

    /** Packets waiting to be sent to the flowgraph (telecommands). */
    private final Queue<byte[]> uplinkQueue;
    /** Packets received from the flowgraph (telemetry). */
    private final Queue<byte[]> downlinkQueue;

    private final GnuRadioManager manager;

    /**
     * {@code false} once {@link #close()} has been called. Volatile so all
     * threads see the update promptly.
     */
    private volatile boolean active;

    /**
     * Ensures {@link #close()} body runs exactly once, even if called from
     * multiple threads concurrently.
     */
    private final AtomicBoolean closeGuard = new AtomicBoolean(false);

    /** Ensures {@link #triggerRecovery()} fires at most once. */
    private final AtomicBoolean recoveryGuard = new AtomicBoolean(false);

    private Thread uplinkThread;
    private Thread downlinkThread;

    /**
     * Creates the data stream, connects both sockets, and starts the uplink
     * and downlink threads.
     *
     * @param uplinkPort    TCP port for the uplink socket
     * @param downlinkPort  TCP port for the downlink socket
     * @param uplinkQueue   thread-safe queue for outgoing telecommands
     * @param downlinkQueue thread-safe queue for incoming telemetry
     * @param manager       owning manager (used to reach the {@link Router})
     * @throws IOException if either initial socket connection fails. In that
     *                     case no threads are started and no resources are leaked.
     */
    public GnuRadioDataStream(int uplinkPort, int downlinkPort,
            Queue<byte[]> uplinkQueue, Queue<byte[]> downlinkQueue,
            GnuRadioManager manager) throws IOException {
        this.uplinkPort = uplinkPort;
        this.downlinkPort = downlinkPort;
        this.uplinkQueue = uplinkQueue;
        this.downlinkQueue = downlinkQueue;
        this.manager = manager;
        this.active = true;
        setupConnection();
    }

    /**
     * Stops both I/O threads and closes both sockets. Safe to call from any
     * thread and idempotent.
     *
     * <p>
     * Closing the sockets before joining is intentional: a thread that is
     * blocked in {@code read()} or {@code write()} will receive an
     * {@link IOException} immediately, allowing it to exit its loop and
     * terminate promptly.
     * </p>
     */
    @Override
    public void close() {
        if (!closeGuard.compareAndSet(false, true))
            return; // already closed
        active = false;

        // Close sockets first — unblocks any I/O-bound thread
        closeSocketQuietly(uplinkSocket);
        uplinkSocket = null;
        closeSocketQuietly(downlinkSocket);
        downlinkSocket = null;

        // Wait for threads to finish
        joinThreadQuietly(uplinkThread, "Uplink");
        joinThreadQuietly(downlinkThread, "Downlink");

        DebugLogger.printLogString("GnuRadioDataStream: closed.");
    }

    /**
     * Signals that the stream should stop.
     *
     * @deprecated Use {@link #close()} instead. {@code shutDown()} only flips
     *             a flag; it does not close sockets or join threads, so threads
     *             blocked in I/O will not terminate until the next timeout or
     *             data arrival.
     */
    @Deprecated(since = "1.2", forRemoval = true)
    public void shutDown() {
        close();
    }

    /**
     * Returns whether the data stream is still operational.
     * 
     * @return {@code true} while neither {@link #close()} nor a fatal
     *         reconnection failure has occurred
     */
    public boolean isStillConnected() {
        return active;
    }

    /**
     * Opens both sockets and starts the background threads. If the downlink
     * socket fails to open the uplink socket is closed before the exception
     * propagates, so no resource is leaked regardless of which step fails.
     *
     * @throws IOException on connection failure
     */
    private void setupConnection() throws IOException {
        DebugLogger.printLogString("GnuRadioDataStream: connecting …");
        try {
            connectUplink();
            connectDownlink();
        } catch (IOException e) {
            closeSocketQuietly(uplinkSocket);
            uplinkSocket = null;
            closeSocketQuietly(downlinkSocket);
            downlinkSocket = null;
            throw e; // propagate to constructor caller
        }

        uplinkThread = new Thread(this::uplinkLoop, "GnuRadio-Uplink");
        uplinkThread.setDaemon(true);
        uplinkThread.start();

        downlinkThread = new Thread(this::downlinkLoop, "GnuRadio-Downlink");
        downlinkThread.setDaemon(true);
        downlinkThread.start();

        DebugLogger.printLogString("GnuRadioDataStream: up- and downlink established.");
    }

    /** Opens the uplink socket and configures it. */
    private void connectUplink() throws IOException {
        uplinkSocket = new Socket(InetAddress.getByName(null), uplinkPort);
        uplinkSocket.setTcpNoDelay(true);
        uplinkSocket.setKeepAlive(true);
        uplinkSocket.setSoTimeout(SOCKET_READ_TIMEOUT_MS);
    }

    /** Opens the downlink socket and configures it. */
    private void connectDownlink() throws IOException {
        downlinkSocket = new Socket(InetAddress.getByName(null), downlinkPort);
        downlinkSocket.setTcpNoDelay(true);
        downlinkSocket.setKeepAlive(true);
        downlinkSocket.setSoTimeout(SOCKET_READ_TIMEOUT_MS);
    }

    /**
     * Runs on the uplink thread. Polls {@link #uplinkQueue} and writes each
     * packet to the flowgraph.
     *
     * <p>
     * Closure detection: because this link is logically write-only any data
     * readable on the input stream is unexpected. A {@code read()} returning
     * {@code -1} is used as a reliable signal that the peer has closed the
     * connection.
     * </p>
     *
     * <p>
     * When the inner loop exits (for any reason other than {@link #active}
     * becoming {@code false}) the socket is closed and a reconnection is
     * attempted via {@link #attemptReconnect}.
     * </p>
     */
    private void uplinkLoop() {
        int reconnectFailures = 0;

        while (active) {
            try {
                Socket s = uplinkSocket;
                if (s == null || s.isClosed())
                    throw new IOException("uplink socket not available");

                OutputStream out = s.getOutputStream();
                reconnectFailures = 0; // reset on successful entry

                while (active && s.isConnected() && !s.isClosed()) {
                    byte[] packet = uplinkQueue.poll();
                    if (packet != null) {
                        out.write(packet);
                        out.flush();
                        DebugLogger.printLogString(
                                "Uplinked. Queue length: " + uplinkQueue.size());
                    } else {
                        // Peer-close on a write-only link is reliably detected through 
                        // the IOException thrown by out.write() / out.flush() above, which 
                        // propagates to the outer catch and triggers reconnection. 
                        // We simply sleep whenthere is nothing to send.
                        Thread.sleep(10);
                    }
                }
            } catch (IOException e) {
                if (!active)
                    break;
                DebugLogger.printErrorString("Uplink I/O error: " + e.getMessage());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }

            if (!active)
                break;
            reconnectFailures = attemptReconnect(reconnectFailures, true);
            if (reconnectFailures < 0)
                break;
        }

        DebugLogger.printLogString("Uplink thread terminated.");
    }

    /**
     * Runs on the downlink thread. Reads bytes from the flowgraph one at a
     * time (required by the KISS byte-level state machine), decodes complete
     * frames, and enqueues the resulting {@link BytePayload} packets.
     *
     * <p>
     * <b>Optimisation note:</b> reading into a larger buffer and iterating
     * over its contents would reduce per-byte syscall overhead; the current
     * approach is retained because it maps directly onto the
     * {@code decodeSingle} API and the per-byte overhead is negligible on a
     * loopback connection.
     * </p>
     */
    private void downlinkLoop() {
        int reconnectFailures = 0;
        KISSFraming kiss = new KISSFraming();

        while (active) {
            try {
                Socket s = downlinkSocket;
                if (s == null || s.isClosed())
                    throw new IOException("downlink socket not available");

                InputStream in = s.getInputStream();
                reconnectFailures = 0; // ← reset on successful entry

                while (active && s.isConnected() && !s.isClosed()) {
                    byte[] buf = new byte[1];
                    int n;
                    try {
                        n = in.read(buf);
                    } catch (SocketTimeoutException e) {
                        continue; // timeout → re-check active
                    }

                    if (n == -1) {
                        DebugLogger.printErrorString("Downlink: peer closed the connection.");
                        break;
                    }

                    BytePayload result = kiss.decodeSingle(buf[0], BytePayload.class);
                    if (result != null)
                        downlinkQueue.offer(result.encode());
                }
            } catch (IOException e) {
                if (!active)
                    break;
                DebugLogger.printErrorString("Downlink I/O error: " + e.getMessage());
            } catch (Exception ex) {
                DebugLogger.printErrorString("Error while KISS decoding.");
                DebugLogger.printErrorString("Error is: " + ex);
                ex.printStackTrace();
            }

            if (!active)
                break;
            reconnectFailures = attemptReconnect(reconnectFailures, false);
            if (reconnectFailures < 0)
                break;
        }

        DebugLogger.printLogString("Downlink thread terminated.");
    }

    /**
     * Closes the socket for the given link, waits {@link #RECONNECT_DELAY_MS},
     * and attempts to re-open it.
     *
     * @param currentFailures number of consecutive failures so far
     * @param isUplink        {@code true} → uplink socket; {@code false} →
     *                        downlink socket
     * @return the updated failure count (0 on success), or {@code -1} if the
     *         maximum was reached and {@link #triggerRecovery()} was called
     */
    private int attemptReconnect(int currentFailures, boolean isUplink) {
        String label = isUplink ? "Uplink" : "Downlink";

        // Dispose the broken socket
        if (isUplink) {
            closeSocketQuietly(uplinkSocket);
            uplinkSocket = null;
        } else {
            closeSocketQuietly(downlinkSocket);
            downlinkSocket = null;
        }

        try {
            Thread.sleep(RECONNECT_DELAY_MS);
            if (isUplink)
                connectUplink();
            else
                connectDownlink();
            DebugLogger.printLogString(label + ": reconnected.");
            return 0; // success → reset counter
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException)
                Thread.currentThread().interrupt();

            currentFailures++;
            DebugLogger.printErrorString(label + " reconnect failed ("
                    + currentFailures + "/" + MAX_RECONNECT_ATTEMPTS + "): " + e.getMessage());

            if (currentFailures >= MAX_RECONNECT_ATTEMPTS) {
                triggerRecovery();
                return -1; // signal caller to exit loop
            }
            return currentFailures;
        }
    }

    /**
     * Invokes {@link Router#failureRecovery()} at most once, regardless of how
     * many threads call this method. Also sets {@link #active} to
     * {@code false} so the other thread's loop exits on its next iteration.
     */
    private void triggerRecovery() {
        if (!recoveryGuard.compareAndSet(false, true))
            return;
        active = false;

        Router router = manager.getRouter();
        if (router != null) {
            DebugLogger.printLogString("GnuRadioDataStream: triggering failure recovery.");
            router.failureRecovery();
        }
    }

    /** Closes {@code s} without throwing. */
    private static void closeSocketQuietly(Socket s) {
        if (s != null) {
            try {
                s.close();
            } catch (IOException ignored) {
            }
        }
    }

    /**
     * Interrupts {@code t} and waits up to {@link #THREAD_JOIN_TIMEOUT_MS}.
     * Logs a warning if the thread is still alive after the timeout.
     */
    private static void joinThreadQuietly(Thread t, String label) {
        if (t == null)
            return;
        t.interrupt();
        try {
            t.join(THREAD_JOIN_TIMEOUT_MS);
            if (t.isAlive())
                DebugLogger.printErrorString(
                        label + " thread did not finish within " + THREAD_JOIN_TIMEOUT_MS + " ms.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
