/*
 * @(#)TestGnu.java 1.0 2025/11/21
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

import java.io.IOException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import junit.framework.Assert;

class TestGnu {
    
    @Test
    void TestDetection() {
        GnuRadioManager manager = new GnuRadioManager("gnu/", 0, 0);
        Assert.assertEquals(1, manager.listAvailiableConfigurations().length);
        Assert.assertEquals(manager.buildFullFilename("GFSK_9600_AX25"), "TIMGSN__GFSK_9600_AX25__Baseband.py");
    }

    @Test
    void TestSpiiiiiiiinUp() throws InterruptedException {
        GnuRadioManager manager = new GnuRadioManager("gnu/", 45012, 45013);
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();
        Runnable assertion = () -> Assert.assertTrue(manager.isConnected());
        executor.schedule(assertion, 20, TimeUnit.SECONDS);
        manager.setModulation("GFSK_9600_AX25");
    }

    @Test
    void TestVariablesDriver() throws IOException, InterruptedException {
        GnuRadioVariablesDriver driver = new GnuRadioVariablesDriver(45010, true);
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();
        
        Runnable delayedTask1 = () -> {
            System.out.println("Start");

            driver.setDownlinkBase(14);
            driver.setDownlinkDoppler(5);
            driver.setDownlinkModulation(4);

            driver.setUplinkStrength(3);
            driver.setUplinkBase(15);
            driver.setUplinkDoppler(67);
            driver.setUplinkModulation(4);
            
            driver.setPassActive(true);
            driver.setSatName("UWE4");
        };

        Runnable delayedTask2 = () -> System.out.println("over and out");

        executor.schedule(delayedTask1, 5, TimeUnit.SECONDS);
        executor.schedule(delayedTask2, 10, TimeUnit.SECONDS);
    }
}
