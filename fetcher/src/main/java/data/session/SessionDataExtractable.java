/*
 * @(#)SessionDataExtractable.java 1.0 2025/11/19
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
package data.session;

import org.orekit.propagation.analytical.tle.TLE;

import data.announcer.AnnouncerDataExtractable;
import data.eventinterfaces.Extractable;
import data.eventinterfaces.ReadOnlyObservableList;
import data.eventinterfaces.ReadOnlyObservableValue;
import data.packet.PacketDataExtractable;

/**
 * Interface specifying feature set of extractable session data.
 *
 * @version 1.0 19 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public interface SessionDataExtractable
    extends Extractable<SessionData>, Comparable<SessionDataExtractable> {

    public String getName();
    public int getId();
    public ReadOnlyObservableValue<Float> getCenterFreqUp();
    public ReadOnlyObservableValue<Float> getCenterFreqDown();
    public ReadOnlyObservableValue<String> getTarget();
    public ReadOnlyObservableValue<Float> getTxPowerMax();
    public ReadOnlyObservableValue<String> getModulation();
    public ReadOnlyObservableValue<TLE> getTle();
    public int getNoradID();
    public ReadOnlyObservableValue<String> getExpires();
    public ReadOnlyObservableList<String> getIngest();
    public ReadOnlyObservableValue<Integer> getPriority();
    public AnnouncerDataExtractable getAnnouncer();
    public ReadOnlyObservableList<PacketDataExtractable> getPackets();
}
