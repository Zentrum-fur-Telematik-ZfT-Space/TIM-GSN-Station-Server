/*
 * @(#)AnnouncerData.java 1.0 2025/11/19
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
package data.announcer;

import java.util.Objects;

/**
 * Announcer data class storing basic info about an announcer and providing
 * utility helpers.
 *
 * @version 1.0 19 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class AnnouncerData {
    
    public final String address;
    public final String[] targets;

    public AnnouncerData(String address, String... targets) {
        this.address = address;
        this.targets = targets;
    }

    /**
     * Compares two AnnouncerData instances by address.
     *
     * @return {@code true} if both have the same address
     */
    public static boolean equals(AnnouncerData data1, AnnouncerData data2) {
        return Objects.equals(data1.address, data2.address);
    }

    /**
     * Compares two Announcer instances by address.
     *
     * @return {@code true} if both have the same address
     */
    public static boolean equals(Announcer data1, Announcer data2) {
        return Objects.equals(data1.getAddress(), data2.getAddress());
    }

    /**
     * Compares an Announcer and AnnouncerData instance by address.
     *
     * @return {@code true} if both have the same address
     */
    public static boolean equals(Announcer data1, AnnouncerData data2) {
        return Objects.equals(data1.getAddress(), data2.address);
    }

    /**
     * Compares this instance to another announcer or announcer data by address.
     */
    @Override
    public boolean equals(Object o) {
        if (this == o)
            return true;
        if (o instanceof Announcer announcer)
            return equals(announcer, this);
        if (o instanceof AnnouncerData data)
            return equals(data, this);
        return false;
    }

    @Override
    public int hashCode() { return Objects.hash(address); }
}
