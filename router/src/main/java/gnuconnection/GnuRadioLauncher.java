/*
 * @(#)GnuRadioLauncher.java 1.2 2026/03/16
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
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.file.Paths;
import java.util.concurrent.TimeUnit;

import utility.debug.DebugLogger;

/**
 * Launches and manages a GNU Radio flowgraph process and monitors its
 * socket-based control interfaces.
 *
 * <h3>Responsibilities</h3>
 * <ul>
 * <li>Start the flowgraph Python script via {@code python3}.</li>
 * <li>Capture {@code stdout} and {@code stderr} on dedicated daemon threads
 * and route them to the application logger.</li>
 * <li>Block in {@link #spinUpInstance()} until the flowgraph's uplink and
 * downlink TCP ports become connectable — or until a timeout or an
 * early process exit is detected.</li>
 * <li>Shut the process down cleanly in {@link #cleanUpInstance()}, waiting
 * long enough for the flowgraph to be released before returning.</li>
 * </ul>
 *
 * <h3>Flowgraph release delay</h3>
 * After the Python process is terminated a short sleep
 * ({@value #FLOWGRAPH_RELEASE_DELAY_MS} ms) is inserted before this method
 * returns. Without that delay a rapid re-launch races against the OS /
 * UHD releasing the radio device, which surfaces as an
 * {@code "Address already in use"} error.
 *
 * @version 1.2 16th Mar 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class GnuRadioLauncher implements AutoCloseable {

    /**
     * Maximum seconds to wait for the flowgraph sockets to become available
     * after the process has been started.
     */
    private static final int SPINUP_TIMEOUT_SECONDS = 60;

    /**
     * Seconds to wait for a graceful shutdown (SIGTERM) before escalating to
     * a forcible kill (SIGKILL / {@code destroyForcibly}).
     */
    private static final long SIGTERM_WAIT_SECONDS = 2;

    /**
     * Delay (ms) inserted after the process exits, to give the operating
     * system and the Hardware Driver time to release the radio
     * device. Empirically 1–2 s is sufficient; 1500 ms is used as a
     * conservative default.
     */
    private static final long FLOWGRAPH_RELEASE_DELAY_MS = 1_500;

    /** Poll interval (ms) while waiting for the flowgraph sockets. */
    private static final long POLL_INTERVAL_MS = 1_000;

    /** Path to the Python launch script. */
    private final String filePath;

    /** TCP port the flowgraph uses for uplink. */
    private final int uplinkPort;

    /** TCP port the flowgraph uses for downlink. */
    private final int downlinkPort;

    /**
     * The running process, or {@code null} if not yet started / already
     * cleaned up. Declared {@code volatile} so that the stream-reader
     * threads (which may call {@code destroy()} on an "already in use"
     * error) see the latest value.
     */
    private volatile Process process;

    /** Thread that drains {@code process.getInputStream()} (stdout). */
    private Thread stdoutThread;

    /** Thread that drains {@code process.getErrorStream()} (stderr). */
    private Thread stderrThread;

    /**
     * Creates a launcher for the given flowgraph script. The process is
     * <em>not</em> started until {@link #spinUpInstance()} is called.
     *
     * @param filePath     path to the Python launch script
     * @param uplinkPort   TCP port expected for uplink communication
     * @param downlinkPort TCP port expected for downlink communication
     */
    public GnuRadioLauncher(String filePath, int uplinkPort, int downlinkPort) {
        this.filePath = filePath;
        this.uplinkPort = uplinkPort;
        this.downlinkPort = downlinkPort;
    }

    /**
     * Starts the flowgraph and blocks until both sockets are connectable.
     *
     * <ol>
     * <li>If both ports are already reachable the method returns
     * {@code false} immediately — something else is already listening.</li>
     * <li>The Python script is launched via {@link ProcessBuilder}.</li>
     * <li>Two daemon threads are spawned to drain stdout and stderr.</li>
     * <li>The method polls {@link #testSockets()} every
     * {@value #POLL_INTERVAL_MS} ms until success or the
     * {@value #SPINUP_TIMEOUT_SECONDS} s timeout is reached. If the
     * process exits unexpectedly before the sockets appear the method
     * returns {@code false} immediately (no need to wait for the full
     * timeout).</li>
     * </ol>
     *
     * @return {@code true} if the flowgraph is running and both sockets are
     *         connectable; {@code false} otherwise
     * @throws InterruptedException if the polling loop is interrupted
     */
    public boolean spinUpInstance() throws InterruptedException {
        /*
         * in order to continue within this method, we want the flowgraph not to be
         * running
         */
        if (isFlowgraphRunning()) {
            DebugLogger.printErrorString(
                    "GNU Radio is already running, or localhost ports "
                            + uplinkPort + " and " + downlinkPort
                            + " are in use. Ensure they are free.");
            return false;
        }

        try {
            ProcessBuilder pb = new ProcessBuilder(
                    "python3", Paths.get(filePath).toFile().getPath());
            process = pb.start();

            stdoutThread = new Thread(
                    () -> consumeStream(process.getInputStream(), false),
                    "GnuRadio-StdOut");
            stdoutThread.setDaemon(true);
            stdoutThread.start();

            stderrThread = new Thread(
                    () -> consumeStream(process.getErrorStream(), true),
                    "GnuRadio-StdErr");
            stderrThread.setDaemon(true);
            stderrThread.start();

        } catch (IOException e) {
            DebugLogger.printErrorString("Failed to start GNU Radio: " + e.getMessage());
            return false;
        }

        // poll for readiness
        long deadline = System.currentTimeMillis() + (long) SPINUP_TIMEOUT_SECONDS * 1_000;

        while (System.currentTimeMillis() < deadline) {
            /*
             * since we launched the flowgraph, our expectation changed -> we want the
             * flowgraph to be running in order to be able to continue
             */
            if (isFlowgraphRunning()) {
                DebugLogger.printLogString("GR-RXTX: connection established.");
                return true;
            }

            // Early-exit: if the process already died there is nothing to wait for
            Process p = process;
            if (p != null && !p.isAlive()) {
                DebugLogger.printErrorString(
                        "GNU Radio process exited prematurely (exit code " + p.exitValue() + ").");
                return false;
            }

            DebugLogger.printTraceString("Awaiting GNU Radio launch …");
            Thread.sleep(POLL_INTERVAL_MS);
        }

        // Timeout reached — kill the hung process so the ports are freed
        DebugLogger.printErrorString(
                "GNU Radio did not become available within " + SPINUP_TIMEOUT_SECONDS + " s.");
        cleanUpInstance();
        return false;
    }

    /**
     * Terminates the GNU Radio process and waits for the allocated resources to be
     * released. Safe to call multiple times; a second call is a no-op.
     *
     * <p>
     * Shutdown sequence:
     * <ol>
     * <li>Send SIGTERM ({@link Process#destroy()}) – gives Python a chance
     * to run {@code atexit} handlers and close the flowgraph cleanly.</li>
     * <li>Wait up to {@value #SIGTERM_WAIT_SECONDS} s for the process to
     * exit.</li>
     * <li>If still alive, send SIGKILL
     * ({@link Process#destroyForcibly()}) and wait 1 s.</li>
     * <li>Sleep {@value #FLOWGRAPH_RELEASE_DELAY_MS} ms to let the OS / UHD
     * release the radio device before returning.</li>
     * </ol>
     * </p>
     */
    public void cleanUpInstance() {
        Process p = process;
        if (p == null)
            return;
        process = null; // prevent re-entry

        if (p.isAlive()) {
            p.destroy(); // SIGTERM
            try {
                if (!p.waitFor(SIGTERM_WAIT_SECONDS, TimeUnit.SECONDS)) {
                    DebugLogger.printErrorString(
                            "GNU Radio did not exit after SIGTERM - sending SIGKILL.");
                    p.destroyForcibly(); // SIGKILL
                    p.waitFor(1, TimeUnit.SECONDS);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                p.destroyForcibly();
            }
        }

        // Flowgraph release delay
        // The library needs a short window after the owning process exits
        // to release the USB / Ethernet device. Without this delay a rapid
        // re-launch reliably hits "Address already in use".
        try {
            Thread.sleep(FLOWGRAPH_RELEASE_DELAY_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        DebugLogger.printLogString(
                "GNU Radio process terminated; Flowgraph release delay elapsed.");
    }

    /**
     * Alias for {@link #cleanUpInstance()}. Present so that callers can use
     * try-with-resources on this class.
     */
    @Override
    public void close() {
        cleanUpInstance();
    }

    /**
     * Reads lines from {@code stream} until EOF or an I/O error, logging each
     * line via the appropriate {@link DebugLogger} method.
     *
     * <p>
     * If an {@code "already in use"} message appears on stderr the process
     * is destroyed immediately so that the owning manager can schedule a
     * retry without waiting for the full spin-up timeout.
     * </p>
     *
     * @param stream  the process stream to drain
     * @param isError {@code true} if {@code stream} is stderr
     */
    private void consumeStream(InputStream stream, boolean isError) {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (isError) {
                    DebugLogger.printErrorString(line);

                    if (line.contains("already in use")) {
                        DebugLogger.printErrorString(
                                "Port conflict detected - destroying flowgraph for automatic relaunch.");
                        Process p = process;
                        if (p != null)
                            p.destroy();
                    }
                } else {
                    DebugLogger.printLogString(line);
                }
            }
        } catch (IOException e) {
            DebugLogger.printErrorString(
                    "Error reading GNU Radio stream: " + e.getMessage());
        }
    }

    /**
     * Probes both configured ports with short-lived TCP connections.
     *
     * <p>
     * Try-with-resources is used so that neither socket can leak: if the
     * second {@link Socket} constructor throws, the first socket (already
     * assigned to the first resource variable) is closed automatically by the
     * runtime.
     * </p>
     *
     * @return {@code true} if both ports are connectable right now
     */
    private boolean isFlowgraphRunning() {
        try (Socket us = new Socket(InetAddress.getByName(null), uplinkPort);
                Socket ds = new Socket(InetAddress.getByName(null), downlinkPort)) {
            return true;
        } catch (IOException e) {
            // Ports not yet connectable — flowgraph is not running.
            DebugLogger.printTraceString(
                    "Flowgraph not yet running. (" + e.getMessage() + ")");
            return false;
        }
    }
}
