/*
 * @(#)PacketBuilder.java 1.0 2025/11/19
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
package debughosting;

import data.packet.PacketData;

/**
 * Class modelling packet characteristics after the builder pattern for json
 * de-/serialization.
 *
 * @version 1.0 19 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class PacketBuilder {

    private final SessionBuilder session;
    private final long requestID;
    private String contents;
    private String date;
    private String sendBefore;
    private long wait;

    public PacketBuilder(SessionBuilder builder, long requestID) {
        session = builder;
        this.requestID = requestID;
    }

    /**
     * Builds PacketData for this packet using the given index as the
     * sequence id and as the length of the {@code after} list. The {@code after}
     * array will contain all sequence indices from {@code 0} up to
     * {@code index - 1}.
     *
     * @param index position of this packet in the session
     * @return packet data snapshot
     */
    public PacketData extractData(int index) {
        int sequenceID = index;
        int[] after = new int[index];
        for (int i = 0; i < index; i++) {
            after[i] = i;
        }
        return new PacketData(session.id, requestID, sequenceID, after, contents, date, sendBefore,
            wait);
    }

    public PacketBuilder setContents(String contents) {
        this.contents = contents;
        return this;
    }

    public PacketBuilder setDate(String date) {
        this.date = date;
        return this;
    }

    public PacketBuilder setSendBefore(String sendBefore) {
        this.sendBefore = sendBefore;
        return this;
    }

    public PacketBuilder setWait(long wait) {
        this.wait = wait;
        return this;
    }

    public SessionBuilder getSessionBuilder() { return session; }
}
