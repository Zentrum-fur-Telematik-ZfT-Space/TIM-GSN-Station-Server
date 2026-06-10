/*
 * @(#)GnuRadioManager.java 1.2 2026/03/16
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

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

import core.Router;
import utility.config.Config;
import utility.debug.DebugLogger;

/**
 * Coordinates the lifecycle of GNU Radio flowgraphs and their associated
 * socket-based data streams.
 *
 * <h3>Responsibilities</h3>
 * <ul>
 * <li>Discover available flowgraph Python scripts on disk.</li>
 * <li>Select and launch the correct script when the modulation changes.</li>
 * <li>Own the uplink and downlink packet queues that are shared with the
 * {@link GnuRadioDataStream} background threads and the {@link Router}.</li>
 * <li>Coordinate a clean teardown of the entire stack (data stream →
 * process) so that the flowgraph resources are released before a new flowgraph
 * is started.</li>
 * </ul>
 *
 * <h3>Teardown order (critical for "Address already in use")</h3>
 * {@link #clearModulation()} proceeds in this exact order:
 * <ol>
 * <li><b>Interrupt &amp; join the instancing thread.</b> Guarantees that
 * no new {@link GnuRadioLauncher} or {@link GnuRadioDataStream} is
 * created while we are tearing things down.</li>
 * <li><b>Close the data stream.</b> Stops both I/O threads and closes
 * both sockets. This is the signal to the flowgraph that the Java
 * side has disconnected.</li>
 * <li><b>Clean up the launcher.</b> Sends SIGTERM, waits, escalates to
 * SIGKILL if needed, and then sleeps to let the OS release the flowgraph
 * resources. Only after this sleep does the method return.</li>
 * </ol>
 *
 * <h3>Queue contract</h3>
 * {@link #uplinkQueue} and {@link #downlinkQueue} are
 * {@link ConcurrentLinkedQueue} instances. They are exposed to the
 * {@link Router} via {@link #getUplinkSink()} / {@link #getDownlinkSource()}.
 * Callers must use only {@link Queue#offer} (to enqueue) and {@link Queue#poll}
 * (to dequeue). {@code List}-style indexed access ({@code get(0)},
 * {@code remove(0)}) is intentionally not available because it is not atomic.
 *
 * @version 1.2 16th Mar 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class GnuRadioManager {

    /**
     * Maximum time (ms) to wait for the instancing thread to finish during
     * {@link #clearModulation()} before proceeding with teardown anyway.
     */
    private static final long INSTANCING_JOIN_TIMEOUT_MS = 10_000;

    /** Maximum number of times {@link #awaitInstancing} will try to spin up. */
    private static final int MAX_SPINUP_ATTEMPTS = 3;

    /** Delay between spin-up retries (ms). */
    private static final long SPINUP_RETRY_DELAY_MS = 5_000;

    /**
     * Volatile flag set by {@link #clearModulation()} to signal any still-running
     * {@link #awaitInstancing} invocation that it must abort before writing to
     * shared fields. Cleared at the very start of a fresh {@link #setModulation}
     * call (before the new instancing thread is created).
     *
     * If the join timeout in clearModulation() expires while awaitInstancing() is
     * blocked in a non-interruptible native call, the flag prevents the thread from
     * assigning a new launcher/stream to the (already nulled) instance fields
     * once it eventually unblocks.
     */
    private volatile boolean instanceCancelled = false;

    /** Path to the directory that contains the flowgraph Python files. */
    private final String gnuPath;

    /** TCP port for uplink communication with the flowgraph. */
    private final int uplinkPort;

    /** TCP port for downlink communication with the flowgraph. */
    private final int downlinkPort;

    /**
     * Currently active modulation identifier, or {@code null}.
     * {@code volatile} because it is read by the instancing background
     * thread and written by {@link #clearModulation()} / {@link #setModulation}.
     */
    private volatile String modulation;

    /**
     * Thread that runs {@link #awaitInstancing}. {@code null} before the
     * first {@link #setModulation} call.
     */
    private Thread instancingThread;

    /**
     * Active launcher (owns the Python process). {@code volatile} so that
     * after {@link #instancingThread} is joined its write is visible.
     */
    private volatile GnuRadioLauncher instancer;

    /** Active data stream. Same visibility rationale as {@link #instancer}. */
    private volatile GnuRadioDataStream connection;

    /** Router that consumes / produces packets via this manager. */
    private Router router;

    /**
     * Outgoing telecommands (router → flowgraph).
     * {@link ConcurrentLinkedQueue} gives lock-free {@code offer}/{@code poll}
     * and is therefore safe to use from any number of threads without wrapping.
     */
    private final Queue<byte[]> uplinkQueue = new ConcurrentLinkedQueue<>();

    /**
     * Incoming telemetry (flowgraph → router).
     * Same rationale as {@link #uplinkQueue}.
     */
    private final Queue<byte[]> downlinkQueue = new ConcurrentLinkedQueue<>();

    /**
     * {@code true} when a test-mode flowgraph was found for the current
     * modulation during the most recent {@link #isModulationAvailable} call.
     */
    private volatile boolean testFlowgraphAvailable;

    /**
     * Creates a new manager. No process is started until
     * {@link #setModulation(String)} is called with a non-null value.
     *
     * @param gnuPath      directory that contains the flowgraph Python scripts
     * @param uplinkPort   TCP port for uplink
     * @param downlinkPort TCP port for downlink
     */
    public GnuRadioManager(String gnuPath, int uplinkPort, int downlinkPort) {
        this.gnuPath = gnuPath;
        this.uplinkPort = uplinkPort;
        this.downlinkPort = downlinkPort;
    }

    /**
     * Returns the names of all {@code TIMGSN…​.py} files in {@link #gnuPath}.
     *
     * @return array of matching filenames; empty array if the directory cannot
     *         be listed
     */
    public String[] listAvailableConfigurations() {
        File dir = new File(gnuPath);
        File[] files = dir.listFiles();
        if (files == null)
            return new String[0]; // directory unreadable

        return Arrays.stream(files)
                .map(File::getName)
                .filter(name -> name.startsWith("TIMGSN") && name.endsWith(".py"))
                .toArray(String[]::new);
    }

    /**
     * Builds the expected filename for an <em>operational</em> flowgraph.
     *
     * @param modulation modulation type string
     * @return filename of the expected flowgraph following the project naming
     *         convention
     */
    public String buildFullFilename(String modulation) {
        return "TIMGSN__" + modulation + "__"
                + Config.get().getGroundStation().getHardware() + ".py";
    }

    /**
     * Builds the expected filename for a <em>test-mode</em> flowgraph.
     *
     * @param modulation modulation type string
     * @return filename following the test-mode naming convention
     */
    public String buildFullFilenameTestMode(String modulation) {
        return "TIMGSN__" + modulation + "__TestMode.py";
    }

    /**
     * Checks whether a flowgraph file with the given name exists in
     * {@link #gnuPath}.
     *
     * @param flowgraphFile filename to look for
     * @return {@code true} if the file is present
     */
    public boolean isFlowgraphAvailable(String flowgraphFile) {
        return Arrays.stream(listAvailableConfigurations())
                .anyMatch(flowgraphFile::equals);
    }

    /**
     * Determines whether at least one flowgraph (test-mode or operational)
     * is available for the requested modulation.
     *
     * <p>
     * If test mode is enabled in the configuration <em>and</em> a matching
     * test-mode file exists, {@link #testFlowgraphAvailable} is set to
     * {@code true} so that the instancing thread picks the right file.
     * Otherwise the operational flowgraph is checked as a fallback.
     * </p>
     *
     * @param modulation modulation type to check; {@code null} → {@code false}
     * @return {@code true} if a usable flowgraph exists
     */
    public boolean isModulationAvailable(String modulation) {
        if (modulation == null)
            return false;

        String testFile = buildFullFilenameTestMode(modulation);
        String opsFile = buildFullFilename(modulation);

        if (Config.get().getGsnSystem().getTestMode() && isFlowgraphAvailable(testFile)) {
            testFlowgraphAvailable = true;
            return true;
        }
        testFlowgraphAvailable = false;
        return isFlowgraphAvailable(opsFile);
    }

    /**
     * {@code true} when a modulation is set <em>and</em> the data stream is
     * actively running.
     */
    public boolean isConnected() {
        return modulation != null && connection != null && connection.isStillConnected();
    }

    /**
     * Registers the {@link Router} that will produce / consume packets.
     * Must be called before any modulation is set.
     *
     * @param router the router instance
     */
    public void registerRouter(Router router) {
        this.router = router;
    }

    /**
     * Tears down the current flowgraph stack in the order that avoids the
     * "Address already in use" race:
     * <ol>
     * <li>Interrupt &amp; join the instancing thread.</li>
     * <li>Close the data stream (stops I/O threads, closes sockets).</li>
     * <li>Clean up the launcher (terminates the process, waits for flowgraph
     * release).</li>
     * </ol>
     * Safe to call when nothing is running.
     */
    public synchronized void clearModulation() {
        DebugLogger.printLogString("Clear Modulation");
        modulation = null;
        instanceCancelled = true; // tell any live awaitInstancing to abort

        // 1 – stop the instancing thread so nothing new is created concurrently
        if (instancingThread != null) {
            instancingThread.interrupt();
            DebugLogger.printLogString(
                    "Instancing thread was still running, it was interrupted now.");
            try {
                instancingThread.join(INSTANCING_JOIN_TIMEOUT_MS);
                if (instancingThread.isAlive()) {
                    DebugLogger.printWarnString(
                            "Instancing thread did not stop within timeout; "
                                    + "proceeding with teardown (cancellation flag is set).");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            instancingThread = null;
        }

        // 2 – close data stream (sockets + I/O threads)
        GnuRadioDataStream conn = connection;
        if (conn != null) {
            conn.close();
            connection = null;
        }

        // 3 – terminate the process and wait for the flowgraph to be released
        GnuRadioLauncher inst = instancer;
        if (inst != null) {
            inst.cleanUpInstance();
            instancer = null;
        }

        // discard any packets left over from the previous session so
        // they are not transmitted under the next session's flowgraph.
        uplinkQueue.clear();
        downlinkQueue.clear();
    }

    /**
     * Activates a new modulation. If the modulation is the same as the
     * current one <em>and</em> the system is either still instancing or
     * already connected, the call is a no-op.
     *
     * <p>
     * A {@code null} argument is treated as "deactivate" and delegates to
     * {@link #clearModulation()}.
     * </p>
     *
     * @param modulation modulation type to activate, or {@code null}
     */
    public synchronized void setModulation(String modulation) {
        if (!Config.get().getRouter().getManagedFlowgraphs()) {
            DebugLogger.printLogString(
                    "Flowgraph management disabled - ignoring modulation change.");
            return;
        }

        // null - just tear down
        if (modulation == null) {
            clearModulation();
            return;
        }

        // Nothing to do when the modulation is unchanged and we are either
        // still instancing or have an active connection.
        if (modulation.equals(this.modulation)) {
            boolean instancing = instancingThread != null && instancingThread.isAlive();
            if (instancing || isConnected())
                return;
        }

        if (!isModulationAvailable(modulation)) {
            DebugLogger.printWarnString(
                    "Modulation \"" + modulation + "\" not available for hardware \""
                            + Config.get().getGroundStation().getHardware()
                            + "\". Make sure you are running in the correct mode "
                            + "(test_mode true/false).");
            return;
        }

        clearModulation(); // also sets instanceCancelled = true
        instanceCancelled = false; // fresh start - allow the new thread to write fields
        this.modulation = modulation;

        instancingThread = new Thread(this::awaitInstancing, "GnuRadio-Instancing");
        instancingThread.setDaemon(true);
        instancingThread.start();
    }

    /**
     * Runs on the instancing thread. Launches the flowgraph process,
     * waits for its sockets to become available, and then opens the data
     * stream.
     *
     * <h4>Ownership-transfer pattern</h4>
     * A {@link GnuRadioLauncher} is created as a <em>local</em> variable
     * ({@code localInstancer}). It is assigned to the instance field
     * {@link #instancer} only after {@link GnuRadioLauncher#spinUpInstance()}
     * returns {@code true}. A {@code finally} block ensures that if any
     * exception or early return occurs before the transfer the local launcher
     * is cleaned up immediately, preventing a leaked process.
     *
     * <h4>No RuntimeException</h4>
     * Earlier versions threw {@link RuntimeException} on data-stream failure.
     * Because this method runs on a background thread the exception would
     * only crash that thread (and be invisible to the caller). The error is
     * now logged and the caller is expected to use {@link #isConnected()} to
     * detect the failure.
     */
    private void awaitInstancing() {
        boolean spinupSucceeded = false;

        for (int attempt = 1; attempt <= MAX_SPINUP_ATTEMPTS; attempt++) {

            // Check cancellation and interrupt before every attempt.
            if (instanceCancelled || Thread.currentThread().isInterrupted()) {
                DebugLogger.printLogString("Instancing cancelled before attempt " + attempt + ".");
                return;
            }

            GnuRadioLauncher localInstancer = null;
            try {
                connection = null; // clear stale reference

                String filePath = testFlowgraphAvailable
                        ? gnuPath + buildFullFilenameTestMode(modulation)
                        : gnuPath + buildFullFilename(modulation);
                DebugLogger.printTraceString(
                        "Attempting to bring up " + filePath
                                + " (attempt " + attempt + "/" + MAX_SPINUP_ATTEMPTS + ")");

                localInstancer = new GnuRadioLauncher(filePath, uplinkPort, downlinkPort);

                if (localInstancer.spinUpInstance()) {
                    // only write to shared field if we have not been cancelled
                    if (instanceCancelled || Thread.currentThread().isInterrupted()) {
                        DebugLogger.printLogString(
                                "Instancing cancelled after spinup — releasing resources.");
                        localInstancer.cleanUpInstance();
                        return;
                    }
                    instancer = localInstancer;
                    localInstancer = null; // ownership transferred
                    spinupSucceeded = true;
                    break; // exit retry loop
                }

                DebugLogger.printErrorString(
                        "GNU Radio spinup failed (attempt " + attempt
                                + "/" + MAX_SPINUP_ATTEMPTS + ").");

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                DebugLogger.printErrorString("Instancing thread interrupted.");
                return; // finally block handles localInstancer
            } finally {
                // If ownership was never transferred, release immediately.
                if (localInstancer != null)
                    localInstancer.cleanUpInstance();
            }

            // Retry delay — only if there are more attempts left.
            if (attempt < MAX_SPINUP_ATTEMPTS) {
                DebugLogger.printLogString(
                        "Retrying GNU Radio spinup in " + SPINUP_RETRY_DELAY_MS + " ms …");
                try {
                    Thread.sleep(SPINUP_RETRY_DELAY_MS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    DebugLogger.printErrorString("Instancing retry sleep interrupted.");
                    return;
                }
            }
        }

        if (!spinupSucceeded) {
            DebugLogger.printErrorString(
                    "GNU Radio spinup failed after " + MAX_SPINUP_ATTEMPTS
                            + " attempts - aborting instancing.");
            return;
        }

        // Spinup succeeded — open the data stream.
        if (instanceCancelled || Thread.currentThread().isInterrupted())
            return; // cancelled while we were in the retry loop

        try {
            connection = new GnuRadioDataStream(
                    uplinkPort, downlinkPort, uplinkQueue, downlinkQueue, this);
        } catch (IOException e) {
            DebugLogger.printErrorString(
                    "Failed to open data stream: " + e.getMessage());
        }
    }

    /**
     * Returns the queue that external code should use to push telecommand
     * packets toward the flowgraph. Use {@link Queue#offer} to enqueue.
     *
     * @return the uplink packet queue
     */
    public Queue<byte[]> getUplinkSink() {
        return uplinkQueue;
    }

    /**
     * Returns the queue from which external code should pull telemetry
     * packets that arrived from the flowgraph. Use {@link Queue#poll} to
     * dequeue (returns {@code null} if empty, no blocking).
     *
     * @return the downlink packet queue
     */
    public Queue<byte[]> getDownlinkSource() {
        return downlinkQueue;
    }

    /**
     * @return the currently active modulation identifier, or {@code null}
     */
    public synchronized String getModulation() {
        return modulation;
    }

    /**
     * @return the registered {@link Router}, or {@code null}
     */
    public Router getRouter() {
        return this.router;
    }
}
