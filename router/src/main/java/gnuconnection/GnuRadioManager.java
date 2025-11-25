/*
 * @(#)GnuRadioManager.java 1.0 2025/11/21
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
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import core.Router;
import utility.config.Config;
import utility.debug.DebugLogger;

/**
 * Class providing utility for managing connection to gnu radio/flowgraph.
 *
 * @version 1.0 23 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class GnuRadioManager {

    private String gnuPath;
    private int uplinkPort;
    private int downlinkPort;
    private String modulation;

    private Thread instancingThread;
    private GnuRadioLauncher instancer;
    private GnuRadioDataStream connection;
    private Router router;
    private List<byte[]> uplinkQueue = Collections
        .synchronizedList(new CopyOnWriteArrayList<byte[]>());
    private List<byte[]> downlinkQueue = Collections
        .synchronizedList(new CopyOnWriteArrayList<byte[]>());
    private boolean testFlowgraphAvailable;

    /**
     * Constructor of this class.
     * 
     * @param gnuPath      path to the flowgraph python launch file
     * @param uplinkPort   port of the uplink socket
     * @param downlinkPort port of the downlink socket
     */
    public GnuRadioManager(String gnuPath, int uplinkPort, int downlinkPort) {
        this.gnuPath = gnuPath;
        this.uplinkPort = uplinkPort;
        this.downlinkPort = downlinkPort;
    }

    /**
     * Looks for all available flowgraph python files present in the project and
     * puts theirs filenames into a list.
     * 
     * @return array of strings containing flowgraph filenames
     */
    public String[] listAvailiableConfigurations() {
        File directoryPath = new File(gnuPath);
        File[] filesList = directoryPath.listFiles();
        return Arrays.stream(filesList)
            .map(File::getName)
            .filter(name -> name.startsWith("TIMGSN") && name.endsWith(".py"))
            .toArray(String[]::new);
    }

    /**
     * Creates flowgraph filenames characterized by provided modulation type and
     * standard naming scheme.
     * 
     * @param modulation intended modulation type to use
     * @return string of the expected filename of the flowgraph using provided
     *         modulation
     */
    public String buildFullFilename(String modulation) {
        return "TIMGSN__" + modulation + "__" + Config.get().getGroundStation().getHardware()
            + ".py";
    }

    /**
     * Creates flowgraph filenames characterized by provided modulation type and
     * standard naming scheme for testing.
     * 
     * @param modulation intended modulation type to use
     * @return string of the expected filename of the flowgraph using provided
     *         modulation for tests
     */
    public String buildFullFilenameTestMode(String modulation) {
        return "TIMGSN__" + modulation + "__" + "TestMode" + ".py";
    }

    /**
     * Checks wether the expected flowgraph file can be found.
     * 
     * @param flowgraphFileStr the filename of the flowgraph we are looking for
     * @return boolean indicating of file was found
     */
    public boolean isFlowgraphAvailable(String flowgraphFileStr) {
        return Arrays.stream(listAvailiableConfigurations())
            .anyMatch(element -> element.equals(flowgraphFileStr));
    }

    /**
     * Indicates wether provided modulation leads to a created filename that matches
     * one of the stored ones in this project. Therefore, the flowgraph files are
     * expected to be named after a certain naming convention (see
     * {@code buildFullFilename} or {@code buildFullFilenameTestMode}).
     * 
     * @param modulation the modulation type to use
     * @return true if file(s) have been found, false otherwise
     */
    public boolean isModulationAvailable(String modulation) {
        if (modulation == null)
            return false;

        String testMode = buildFullFilenameTestMode(modulation);
        String operationsMode = buildFullFilename(modulation);

        if (Config.get().getGsnSystem().getTestMode() && isFlowgraphAvailable(testMode)) {
            testFlowgraphAvailable = true;
            return true;
        }
        testFlowgraphAvailable = false;
        // fallback to operations flowgraph in case of test mode flowgraph not available
        return isFlowgraphAvailable(operationsMode);
    }

    /**
     * Checks wether a connection to the flowgraph has been established.
     * 
     * @return true of the data stream is active, false otherwise
     */
    public boolean isConnected() {
        if (modulation == null)
            return false;
        if (connection == null)
            return false;
        return connection.isStillConnected();
    }

    /**
     * Sets reference to router component of the SSA.
     * 
     * @param router the router running at the SSA
     */
    public void registerRouter(Router router) { this.router = router; }

    /**
     * Interrupts all created and alive threads for the previous modulation type and
     * clears the latter as well.
     */
    public void clearModulation() {
        DebugLogger.printLogString("Clear Modulation");
        modulation = null;
        if (instancingThread != null)
            instancingThread.interrupt();
        if (instancer != null)
            instancer.cleanUpInstance();
        if (connection != null)
            connection.shutDown();
    }

    /**
     * Tries to launch flowgraph for new modulation type. It checks wether the
     * modulation type has changed while doing so. Only clears and launches new
     * flowgraph if: 1. the managed flowgraph has been configured, 2. the modulation
     * is not null and differs from the previous and 3. a flowgraph file containing
     * the modulation type while adhering to the naming conventions could be found.
     * 
     * @param modulation the modulation type to be used
     */
    public void setModulation(String modulation) {
        if (!Config.get().getRouter().getManagedFlowgraphs()) {
            DebugLogger.printLogString(
                "Not managing flowgraph during this overpass - flowgraph management is disabled.");
            return;
        }

        // do nothing if modulation has not changed
        if (modulation != null && modulation.equals(this.modulation)
            && instancingThread.isAlive()) {
            return;
        }

        if (!isModulationAvailable(modulation)) {
            DebugLogger.printWarnString("Modulation \"" + modulation
                + "\" was not available in combination with hardware \""
                + Config.get().getGroundStation().getHardware()
                + "\" and will be ignored. Additionally, please make sure you are launching in the proper mode (test_mode true/false).");
            return;
        }

        clearModulation();
        this.modulation = modulation;
        instancingThread = new Thread(this::awaitInstancing);
        instancingThread.start();
    }

    /**
     * Tries to find the proper file of the flowgraph, launches it and also
     * established the socket-based connection.
     */
    private void awaitInstancing() {
        try {
            connection = null;
            String filePath;
            if (testFlowgraphAvailable)
                filePath = gnuPath + buildFullFilenameTestMode(modulation);
            else
                filePath = gnuPath + buildFullFilename(modulation);
            DebugLogger.printTraceString("Attempting to bring up " + filePath);
            instancer = new GnuRadioLauncher(filePath, uplinkPort, downlinkPort);
            if (!instancer.spinUpInstance())
                DebugLogger.printErrorString("Gnu Radio Spinup Failure!");
        }
        catch (InterruptedException e) {
            DebugLogger
                .printErrorString("Error while waiting for instancing, error is " + e.getMessage());
        }

        try {
            connection = new GnuRadioDataStream(uplinkPort, downlinkPort, uplinkQueue,
                downlinkQueue, this);
        }
        catch (IOException e) {
            DebugLogger.printErrorString(e.getMessage());
            throw new RuntimeException("Gnu Radio Connection Failure!");
        }
    }

    // Getters
    public List<byte[]> getUplinkSink() { return uplinkQueue; }
    public List<byte[]> getDownlinkSource() { return downlinkQueue; }
    public String getModulation() { return modulation; }
    public Router getRouter() { return this.router; }
}
