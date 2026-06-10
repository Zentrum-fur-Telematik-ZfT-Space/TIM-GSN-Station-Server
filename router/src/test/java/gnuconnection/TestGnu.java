/*
 * @(#)TestGnu.java 1.1 2026/02/03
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import junit.framework.Assert;

class TestGnu {
    
    @Test
    void TestDetection() {
        GnuRadioManager manager = new GnuRadioManager("gnu/", 0, 0);
        Assert.assertEquals(1, manager.listAvailableConfigurations().length);
        Assert.assertEquals(manager.buildFullFilename("GFSK_9600_AX25"), "TIMGSN__GFSK_9600_AX25__Baseband.py");
    }

    @Test
    void TestSpiiiiiiiinUp() {
        GnuRadioManager manager = new GnuRadioManager("gnu/", 45012, 45013);
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();
        Runnable assertion = () -> Assert.assertTrue(manager.isConnected());
        executor.schedule(assertion, 20, TimeUnit.SECONDS);
        manager.setModulation("GFSK_9600_AX25");
    }

    @Test
    void testVariablesDriverAsync() throws Exception {
        GnuRadioVariablesDriver driver = new GnuRadioVariablesDriver(45010, true);
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();

        try {
            Future<?> future = executor.schedule(() -> {
                driver.setDownlinkBase(14);
                driver.setDownlinkDoppler(5);
                driver.setDownlinkModulation(4);
                driver.setUplinkStrength(3);
                driver.setUplinkBase(15);
                driver.setUplinkDoppler(67);
                driver.setUplinkModulation(4);
                driver.setPassActive(true);
                driver.setSatName("UWE4");

                assertEquals(14, driver.getDownlinkBase());
                assertEquals(5, driver.getDownlinkDoppler());
                assertEquals(4, driver.getDownlinkModulation());
                assertEquals(3, driver.getUplinkStrength());
                assertEquals(15, driver.getUplinkBase());
                assertEquals(67, driver.getUplinkDoppler());
                assertEquals(4, driver.getUplinkModulation());
                assertTrue(driver.isPassActive());
                assertEquals("UWE4", driver.getSatName());
            }, 5, TimeUnit.SECONDS);

            future.get(10, TimeUnit.SECONDS);

            assertEquals(14, driver.getDownlinkBase());
            assertEquals("UWE4", driver.getSatName());
        } finally {
            executor.shutdownNow();
            driver.close();
        }
    }
}
