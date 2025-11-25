/*
 * @(#)SessionUplink.java 1.0 2025/11/21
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

import java.util.Base64;
import java.util.HexFormat;
import java.util.List;

import data.eventinterfaces.ArrayEvent;
import data.packet.PacketDataExtractable;
import data.session.SessionDataExtractable;
import encoding.ax25.AX25AddressField;
import encoding.ax25.AX25Simplified;
import encoding.kiss.KISSFraming;
import encoding.reusable.BytePayload;
import utility.config.Config;
import utility.debug.DebugLogger;

/**
 * Class managing actions for uplink data of a session.
 *
 * @version 1.0 20 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class SessionUplink {

    private final List<byte[]> uplinkQueue;
    private final List<byte[]> downlinkQueue;
    private SessionDataExtractable session;
    private final ArrayEvent<PacketDataExtractable> handler;

    /**
     * Constructor of this class.
     * 
     * @param uplinkQueue   AX25 and KISS encoded data in bytes as prepared to be
     *                      sent from the station
     * @param downlinkQueue ground station can be configured so that tx packets can
     *                      be self-recepted (also called bounce back or reflection)
     */
    public SessionUplink(List<byte[]> uplinkQueue, List<byte[]> downlinkQueue) {
        this.uplinkQueue = uplinkQueue;
        this.downlinkQueue = downlinkQueue;
        handler = new ArrayEvent<PacketDataExtractable>() {
            @Override
            public void onElementAdded(PacketDataExtractable element) { push(element); }
        };
    }

    /**
     * Getter of the session associated with the used link.
     * 
     * @return session storing the packets
     */
    public SessionDataExtractable getSession() { return session; }

    /**
     * Updates the session used to tx/rx packets and tries to push already existing
     * packets.Based on a publish-subscribe architecture.
     * 
     * @param session the new sesssion
     */
    public void updateSession(SessionDataExtractable session) {
        if (this.session == session)
            return;

        updateSubscription(this.session, session);
        this.session = session;
        if (this.session == null)
            return;

        try {
            pushExisting();
        }
        catch (InterruptedException e) {
            DebugLogger.printLogString("Error while updating session, error is " + e.getMessage());
        }
    }

    /**
     * Clears the stored session used to tx/rx packets.
     */
    public void clearSession() {
        updateSubscription(session, null);
        session = null;
    }

    /**
     * Session acts as a topic to subscribe to available data, that should be
     * uplinked. The following function updates the session the uplink is subscribed
     * to.
     * 
     * @param oldSession the previously subscribed session
     * @param newSession the new session the uplink is subscribed to
     */
    private void updateSubscription(SessionDataExtractable oldSession,
        SessionDataExtractable newSession) {
        if (oldSession != null)
            oldSession.getPackets().unsubscribe(handler);
        if (newSession != null)
            newSession.getPackets().subscribe(handler);
    }

    /**
     * Iterates over the packets that are already available at the very moment of
     * the subscription. It helps jumpstarting the transmission of the packets.
     * 
     * @throws InterruptedException if the executing thread is interrupted during
     *                              sleep
     */
    public void pushExisting() throws InterruptedException {
        for (PacketDataExtractable packet : session.getPackets()) {
            push(packet);
            Thread.sleep(packet.getWait().get().longValue());
        }
    }

    /**
     * Parses data to proper protocol/format for transmission and enqueues it. Only
     * valid AX25 packets are send.
     * 
     * @param target the data to be enqueued
     */
    private void push(PacketDataExtractable target) {
        // decode the packet from Base 64
        byte[] bytes = Base64.getDecoder().decode(target.getContents().get());

        // parse the ax25 packet
        AX25Simplified ax25 = new AX25Simplified(bytes, new BytePayload());

        // validate Callsign, empty -> we are not allowed to send
        Config config = Config.get();
        String callsign = config.getGroundStation().getCallsign();
        if (callsign.equalsIgnoreCase("")) {
            DebugLogger.printWarnString(
                "Packet " + target.getRequestID() + " for " + ax25.getDst().getAddress()
                    + " was ignored, since local callsign is not set");
            return;
        }

        ax25.setSrc(new AX25AddressField(callsign, 0, false));

        // packet as kiss and send off to the flowgraph
        byte[] encoded = new KISSFraming().encode(ax25);
        uplinkQueue.add(encoded);

        if (config.getRouter().getMirrorUplinkToDownlink())
            downlinkQueue.add(encoded);

        DebugLogger.printLogString("1 Packet TX Queued");
        if (config.getDebug().getTx()) {
            DebugLogger.printLogString("TX: " + HexFormat.of().formatHex(ax25.encode()));
        }
    }
}
