/*
 * @(#)PacketDataExtractable.java 1.0 2025/11/19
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

import data.eventinterfaces.ReadOnlyObservableList;
import data.eventinterfaces.ReadOnlyObservableValue;

/**
 * Interface specifying extractable packet data.
 *
 * @version 1.0 19 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public interface PacketDataExtractable {

    public long getSessionID();
    public long getRequestID();
    public ReadOnlyObservableValue<Integer> getSequenceID();
    public ReadOnlyObservableList<Integer> getAfter();
    public ReadOnlyObservableValue<String> getContents();
    public ReadOnlyObservableValue<String> getDate();
    public ReadOnlyObservableValue<String> getSendBefore();
    public ReadOnlyObservableValue<Long> getWait();
}
