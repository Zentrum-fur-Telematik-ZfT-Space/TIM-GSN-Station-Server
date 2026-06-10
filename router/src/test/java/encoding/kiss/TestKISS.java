/*
 * @(#)TestKISS.java 1.1 2026/02/03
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
package encoding.kiss;

import java.io.ByteArrayOutputStream;
import java.util.List;

import org.junit.jupiter.api.Test;

import junit.framework.Assert;

import encoding.reusable.StringPayload;

class TestKISS {

    @Test
    void TestDecoding() {
        StringPayload testPayload = new StringPayload("testPayload");
        ByteArrayOutputStream arrayBuilder = new ByteArrayOutputStream();
        arrayBuilder.write(KISSFraming.KISS_FLAG);
        arrayBuilder.write(KISSFraming.DATAFRAME);
        arrayBuilder.writeBytes(testPayload.encode());
        arrayBuilder.write(KISSFraming.KISS_FLAG);
        KISSFraming frame = new KISSFraming();
        
        try {
            List<StringPayload> recovered = frame.decode(arrayBuilder.toByteArray(), StringPayload.class);
            String result = recovered.get(0).getPayload();
            Assert.assertNotNull(result);
            Assert.assertEquals("testPayload", result);
        } catch (Exception e) {
            Assert.fail();
        }
    }

    @Test
    void TestDoublicateFlag() {
        StringPayload testPayload = new StringPayload("testPayload");
        ByteArrayOutputStream arrayBuilder = new ByteArrayOutputStream();
        arrayBuilder.write(KISSFraming.KISS_FLAG);
        arrayBuilder.write(KISSFraming.KISS_FLAG);
        arrayBuilder.write(KISSFraming.DATAFRAME);
        arrayBuilder.writeBytes(testPayload.encode());
        arrayBuilder.write(KISSFraming.KISS_FLAG);
        arrayBuilder.write(KISSFraming.KISS_FLAG);
        KISSFraming frame = new KISSFraming();
        
        try {
            List<StringPayload> recovered = frame.decode(arrayBuilder.toByteArray(), StringPayload.class);
            String result = recovered.get(0).getPayload();
            Assert.assertNotNull(result);
            Assert.assertEquals("testPayload", result);
        } catch (Exception e) {
            Assert.fail();
        }
    }

    @Test
    void TestSplitted() {
        StringPayload test = new StringPayload("test");
        StringPayload payload = new StringPayload("payload");
        ByteArrayOutputStream arrayBuilder = new ByteArrayOutputStream();
        arrayBuilder.write(KISSFraming.KISS_FLAG);
        arrayBuilder.write(KISSFraming.DATAFRAME);
        arrayBuilder.writeBytes(test.encode());

        KISSFraming frame = new KISSFraming();
        try {
            List<StringPayload> recovered = frame.decode(arrayBuilder.toByteArray(), StringPayload.class);
            Assert.assertEquals(recovered.size(), 0);
        } catch (Exception e) {
            Assert.fail();
        }
        arrayBuilder.reset();
        arrayBuilder.writeBytes(payload.encode());
        arrayBuilder.write(KISSFraming.KISS_FLAG);
        
        try {
            List<StringPayload> recovered = frame.decode(arrayBuilder.toByteArray(), StringPayload.class);
            String result = recovered.get(0).getPayload();
            Assert.assertEquals("testpayload", result);
        } catch (Exception e) {
            Assert.fail();
        }
    }
}
