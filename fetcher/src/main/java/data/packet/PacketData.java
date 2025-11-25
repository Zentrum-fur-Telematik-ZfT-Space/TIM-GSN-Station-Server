/*
 * @(#)PacketData.java 1.0 2025/11/19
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
package data.packet;

import java.util.Arrays;
import java.util.Objects;

/**
 * Class modelling the characteristics of a packet send through the network.
 *
 * @version 1.0 19 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class PacketData {

    public final long sessionID;
    public final long requestID;
    public final int sequenceID;
    public final int[] after;
    public final String contents;
    public final String date;
    public final String sendBefore;

    public final long wait;

    public PacketData(long sessionID, long requestID, int sequenceID, int[] after, String contents,
        String date, String sendBefore) {
        this(sessionID, requestID, sequenceID, after, contents, date, sendBefore, 0);
    }

    public PacketData(long sessionID, long requestID, int sequenceID, int[] after, String contents,
        String date, String sendBefore, long wait) {
        this.sessionID = sessionID;
        this.requestID = requestID;
        this.sequenceID = sequenceID;
        this.after = after;
        this.contents = contents;
        this.date = date;
        this.sendBefore = sendBefore;
        this.wait = wait;
    }

    /**
     * Compares two PacketData instances by their {@code contents} field.
     *
     * @return {@code true} if both have equal {@code contents}
     */
    public static boolean equals(PacketData data1, PacketData data2) {
        return Objects.equals(data1.contents, data2.contents);
    }

    /**
     * Compares two Packet instances by their {@code contents} value.
     *
     * @return {@code true} if both have equal {@code contents}
     */
    public static boolean equals(Packet data1, Packet data2) {
        return Objects.equals(data1.getContents().get(), data2.getContents().get());
    }

    /**
     * Compares a Packet and PacketData by their {@code contents} value.
     *
     * @return {@code true} if both have equal {@code contents}
     */
    public static boolean equals(Packet data1, PacketData data2) {
        return Objects.equals(data1.getContents().get(), data2.contents);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (o instanceof Packet packet)
            return equals(packet, this);
        if (o instanceof PacketData data)
            return equals(data, this);
        return false;
    }

    @Override
    public int hashCode() {
        final int prime = 31;
        int result = 1;
        result = prime * result + ((contents == null) ? 0 : contents.hashCode());
        result = prime * result + (int) (sessionID ^ (sessionID >>> 32));
        result = prime * result + ((date == null) ? 0 : date.hashCode());
        result = prime * result + (int) (requestID ^ (requestID >>> 32));
        result = prime * result + ((sendBefore == null) ? 0 : sendBefore.hashCode());
        result = prime * result + (int) (wait ^ (wait >>> 32));
        return prime * result + sequenceID + Arrays.hashCode(after);
    }
}
