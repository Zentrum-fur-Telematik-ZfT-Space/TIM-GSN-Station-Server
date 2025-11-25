/*
 * @(#)RegistryData.java 1.0 2025/11/19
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

import java.util.Objects;

/**
 * Class defining characteristics of registry data plus providing some utlis
 * functions.
 *
 * @version 1.0 19 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class RegistryData {

    public final String name;
    public final MissionData[] missions;

    public RegistryData(String name, MissionData... missions) {
        this.name = name;
        this.missions = missions;
    }

    public static boolean equals(RegistryData data1, RegistryData data2) {
        return Objects.equals(data1.name, data2.name);
    }

    public static boolean equals(Registry registry1, Registry registry2) {
        return Objects.equals(registry1.getName(), registry2.getName());
    }

    public static boolean equals(Registry registry, RegistryData data) {
        return Objects.equals(registry.getName(), data.name);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (o instanceof Registry session)
            return equals(session, this);
        if (o instanceof RegistryData data)
            return equals(data, this);
        return false;
    }

    @Override
    public int hashCode() { return Objects.hash(name); }
}
