/*
 * @(#)SessionUplink.java 1.2 2026/03/16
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
import java.util.Queue;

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
 * Manages the preparation and queueing of uplink data packets for transmission
 * to satellites.
 * <p>
 * This class operates using a publish-subscribe pattern where it subscribes to
 * packet events from active sessions. When packets become available, they are:
 * <ul>
 * <li>Decoded from Base64 format</li>
 * <li>Parsed and validated as AX.25 packets</li>
 * <li>Encoded with the ground station's callsign</li>
 * <li>Wrapped in KISS framing for the GNU Radio flowgraph</li>
 * <li>Added to the uplink queue for transmission</li>
 * </ul>
 * <p>
 * The class supports session switching, allowing seamless transitions between
 * different satellite passes. It can optionally mirror transmitted packets back
 * to the downlink queue for self-reception verification (loopback testing).
 * <p>
 * Packets are only transmitted if a valid ground station callsign is
 * configured, ensuring compliance with amateur radio licensing requirements.
 *
 * @see SessionDataExtractable
 * @see PacketDataExtractable
 * @see SessionDownlink
 * 
 * @version 1.2 16th Mar 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class SessionUplink {

    private final Queue<byte[]> uplinkQueue;
    private final Queue<byte[]> downlinkQueue;
    private SessionDataExtractable session;
    private final ArrayEvent<PacketDataExtractable> handler;

    /**
     * Constructs a new uplink packet processor with the specified queues.
     * <p>
     * The uplink queue feeds encoded packets to the GNU Radio flowgraph for
     * transmission. The downlink queue can receive copies of transmitted packets
     * when loopback/reflection mode is enabled in the configuration.
     * <p>
     * Both queues must be thread-safe (e.g.,
     * {@link java.util.concurrent.ConcurrentLinkedQueue}) as they are accessed
     * concurrently by this processor and the GNU Radio data stream threads.
     * 
     * @param uplinkQueue   thread-safe queue where KISS-encoded packets ready for
     *                      transmission are enqueued (each packet is AX.25 data
     *                      wrapped in KISS framing)
     * @param downlinkQueue thread-safe queue that can receive copies of transmitted
     *                      packets when mirror mode is enabled, allowing the ground
     *                      station to self-receive transmitted data for
     *                      verification
     */
    public SessionUplink(Queue<byte[]> uplinkQueue, Queue<byte[]> downlinkQueue) {
        this.uplinkQueue = uplinkQueue;
        this.downlinkQueue = downlinkQueue;
        handler = new ArrayEvent<PacketDataExtractable>() {
            @Override
            public void onElementAdded(PacketDataExtractable element) { push(element); }
        };
    }

    /**
     * Gets the currently active session for packet transmission and reception.
     * 
     * @return the current session, or {@code null} if no session is active
     */
    public SessionDataExtractable getSession() { return session; }

    /**
     * Switches to a new session and immediately processes any queued packets.
     * <p>
     * This method updates the subscription to monitor packets from the new session
     * using a publish-subscribe pattern. The subscription change happens
     * atomically:
     * <ol>
     * <li>Unsubscribes from the old session's packet events (if any)</li>
     * <li>Subscribes to the new session's packet events</li>
     * <li>Immediately processes any packets already queued in the new session</li>
     * </ol>
     * <p>
     * If the new session is the same as the current session, no action is taken.
     * Processing existing packets helps jumpstart transmission without waiting for
     * new packet events.
     * 
     * @param session the new session to switch to, or {@code null} to clear the
     *                session
     * @see #pushExisting()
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
            // Do NOT restore interrupt flag – application continues running.
            DebugLogger.printLogString(
                "Interrupted while updating session, error is " + e.getMessage());
        }
    }

    /**
     * Clears the currently active session and unsubscribes from its packet events.
     * <p>
     * After calling this method, no packets will be processed until a new session
     * is set via {@link #updateSession(SessionDataExtractable)}.
     */
    public void clearSession() {
        updateSubscription(session, null);
        session = null;
    }

    /**
     * Updates the packet event subscription from one session to another.
     * <p>
     * This method implements the subscription management for the publish-subscribe
     * pattern. Sessions act as publishers of packet events, and this uplink
     * processor acts as a subscriber. When packets become available in a session,
     * the subscriber is notified and processes them.
     * <p>
     * This design allows multiple ground station components to independently
     * monitor and react to packet availability without tight coupling.
     * 
     * @param oldSession the session to unsubscribe from (may be {@code null})
     * @param newSession the session to subscribe to (may be {@code null})
     */
    private void updateSubscription(SessionDataExtractable oldSession,
        SessionDataExtractable newSession) {
        if (oldSession != null)
            oldSession.getPackets().unsubscribe(handler);
        if (newSession != null)
            newSession.getPackets().subscribe(handler);
    }

    /**
     * Processes all packets already queued in the current session at subscription
     * time.
     * <p>
     * When switching to a new session, packets may already be waiting in the
     * session's queue. This method iterates through those packets and immediately
     * queues them for transmission, respecting any configured wait times between
     * packets.
     * <p>
     * This "jumpstart" behavior ensures that packets queued before the session
     * became active are not lost or delayed unnecessarily.
     * <p>
     * <strong>Note:</strong> This method sleeps between packets according to each
     * packet's configured wait time, which may cause significant delay if many
     * packets are queued.
     * 
     * @throws InterruptedException if the thread is interrupted while sleeping
     *                              between packets
     */
    public void pushExisting() throws InterruptedException {
        for (PacketDataExtractable packet : session.getPackets()) {
            push(packet);
            Thread.sleep(packet.getWait().get().longValue());
        }
    }

    /**
     * Prepares and queues a packet for uplink transmission.
     * <p>
     * This method performs the complete packet preparation pipeline:
     * <ol>
     * <li>Decodes packet contents from Base64 format</li>
     * <li>Parses the data as an AX.25 packet</li>
     * <li>Validates that a ground station callsign is configured</li>
     * <li>Sets the source address to the ground station's callsign</li>
     * <li>Encodes the packet with KISS framing</li>
     * <li>Adds the encoded packet to the uplink queue using {@link Queue#offer}</li>
     * <li>Optionally mirrors the packet to the downlink queue (if configured)</li>
     * </ol>
     * <p>
     * Packets are rejected and logged if no valid callsign is configured, as
     * transmitting without proper identification violates amateur radio
     * regulations.
     * <p>
     * When TX debugging is enabled, the packet contents are logged in hexadecimal
     * format for inspection.
     * 
     * @param target the packet data to prepare and queue for transmission
     * @see Config.ConfigGroundStation#getCallsign()
     * @see Config.ConfigRouter#getMirrorUplinkToDownlink()
     * @see Config.ConfigDebug#getTx()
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

        try {
            uplinkQueue.offer(encoded);
        } catch (ClassCastException cce) {
            DebugLogger.printErrorString("Packet could not be added to the queue, wrong class type.");
        } catch (NullPointerException npe) {
            DebugLogger.printErrorString("Packet could not be added to the queue, packet is null.");
        } catch (IllegalArgumentException iae) {
            DebugLogger.printErrorString("Packet could not be added to the queue, wrong property.");
        }

        if (config.getRouter().getMirrorUplinkToDownlink())
            downlinkQueue.offer(encoded);

        DebugLogger.printLogString("1 Packet TX Queued");
        if (config.getDebug().getTx()) {
            DebugLogger.printLogString("TX: " + HexFormat.of().formatHex(ax25.encode()));
        }
    }
}
