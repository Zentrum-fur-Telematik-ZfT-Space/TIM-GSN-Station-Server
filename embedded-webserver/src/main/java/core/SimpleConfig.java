/*
 * @(#)SimpleConfig.java 1.0 2025/11/17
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
package core;

import org.orekit.propagation.analytical.tle.TLE;
import org.orekit.propagation.SpacecraftState;
import org.orekit.time.AbsoluteDate;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import data.session.SessionDataExtractable;
import utility.gson.AbsoluteDateSerializer;
import utility.gson.SessionSerializer;
import utility.gson.SpacecraftStateSerializer;
import utility.gson.TLESerializer;
import utility.gson.SolvedTimeWindowOverlapAdapterFactory;
import utility.WebRequestUtility;

/**
 * Configures Gson for custom de-/serialization.
 *
 * @version 1.0 17 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
@Configuration @EnableAutoConfiguration(exclude = { JacksonAutoConfiguration.class })
public class SimpleConfig {

    /**
     * Spring bean supplying bean metadata to the IoC (Inversion of Control)
     * container and producing the type Gson. The webserver will use this custom
     * serialization approach for all the registered types that are provided here.
     * 
     * @return configured Gson instance to use for de-/serialization
     */
    @Bean
    public Gson gson() {
        return new GsonBuilder().setFieldNamingStrategy(new WebRequestUtility.ResolveName())
            .registerTypeAdapter(AbsoluteDate.class, new AbsoluteDateSerializer())
            .registerTypeAdapterFactory(new SolvedTimeWindowOverlapAdapterFactory())
            .registerTypeAdapter(SpacecraftState.class, new SpacecraftStateSerializer())
            .registerTypeAdapter(TLE.class, new TLESerializer())
            .registerTypeAdapter(SessionDataExtractable.class, new SessionSerializer())
            .create();
    }
}
