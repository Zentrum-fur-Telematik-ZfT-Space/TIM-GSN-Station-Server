/*
 * @(#)RegistryDataExtractable.java 1.0 2025/11/19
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
package data.registry;

import org.orekit.propagation.analytical.tle.TLE;

import data.eventinterfaces.Extractable;
import data.eventinterfaces.ReadOnlyObservableList;
import data.session.ReadOnlySessionList;
import data.session.SessionProvider;

/**
 * Interface specifying feature set for extractable data from registry.
 *
 * @version 1.0 19 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public interface RegistryDataExtractable extends Extractable<RegistryData>, SessionProvider {

    public String getName();
    public ReadOnlyObservableList<MissionDataExtractable> getMissions();
    public ReadOnlySessionList getAllSessions();
    public ReadOnlyObservableList<TLE> getAllTLEs();
}
