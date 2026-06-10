/*
 * @(#)RandomUtility.java 1.1 2026/01/14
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
package utility;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import org.orekit.bodies.OneAxisEllipsoid;
import org.orekit.frames.Frame;
import org.orekit.frames.FramesFactory;
import org.orekit.propagation.SpacecraftState;
import org.orekit.propagation.analytical.tle.TLE;
import org.orekit.propagation.analytical.tle.TLEPropagator;
import org.orekit.time.AbsoluteDate;
import org.orekit.utils.AbsolutePVCoordinates;
import org.orekit.utils.Constants;
import org.orekit.utils.IERSConventions;
import org.orekit.utils.TimeStampedPVCoordinates;

import data.session.SessionDataExtractable;
import data.session.Session;
import data.session.SessionData;
import tracking.OverpassEvent;

import static utility.SatelliteUtility.now;

public class RandomUtility {
    private static final Random random = new Random();

    public static TLE GetRandomTLE() throws IOException {
        List<String> lines = Files.readAllLines(Paths.get("../../../../ext/RandomTLESource"), StandardCharsets.UTF_8);
        int tleCount = lines.size() / 3;
        int selected = random.nextInt(tleCount);
        return new TLE(lines.get(selected * 3 + 1), lines.get(selected * 3 + 2));
    }

    public static AbsoluteDate GetRandomTime() {
        return now().shiftedBy(Math.random() * 1000.0 * 1000.0 * 1000.0);
    }

    public static OverpassEvent GetRandomOverpass() throws IOException { return GetRandomOverpass(GetRandomTLE()); }
    public static OverpassEvent GetRandomOverpass(TLE tle) { return GetOverpass(tle, GetRandomTime(), GetRandomTime()); }
    public static OverpassEvent GetOverpass(TLE tle, AbsoluteDate start, AbsoluteDate end) {
        OverpassEvent event = new OverpassEvent(tle, GetSpacecraftState(tle, start),GetSpacecraftState(tle, end));
        event.setLeaveState(GetSpacecraftState(tle, end));
        return event;
    }

    private static OneAxisEllipsoid earth;

    public static SpacecraftState GetSpacecraftState(TLE tle, AbsoluteDate date) {

        if(earth == null) {
            // we need a frame for the earth, itrf is the standard frame for earth centered models
            Frame earthFrame = FramesFactory.getITRF(IERSConventions.IERS_2010, true);
            earth = new OneAxisEllipsoid(Constants.WGS84_EARTH_EQUATORIAL_RADIUS, Constants.WGS84_EARTH_FLATTENING, earthFrame);
        }
        TLEPropagator propagator = TLEPropagator.selectExtrapolator(tle);

        Frame frame = FramesFactory.getEME2000();
        TimeStampedPVCoordinates pvCoordinates = propagator.getPVCoordinates(date, frame);
        AbsolutePVCoordinates cord = new AbsolutePVCoordinates(frame, pvCoordinates);
        return new SpacecraftState(cord);
    }

    private static List<String> coolRandomNames = Arrays.asList("Bruh", "Test", "The Bee Movie", "Is a great movie",
            "Yes Yes", "Meme Review", "Clap Clap", "Shot on IPhone", "Kanje West, more like MonkaS");

    private static List<String> modulations = Arrays.asList("GFSK", "FSK", "ASK", "PSK");

    public static <T> T PickRandomElement(List<T> list) {
        return list.get(random.nextInt(list.size()));
    }

    public static SessionDataExtractable GetRandomSession() throws IOException {
        return new Session(null, new SessionData(
                PickRandomElement(coolRandomNames),
                random.nextInt(25555),
                (int)1,
                (float) (145000000F / 2F + random.nextFloat(145000000F / 2F)),
                "",
                1,
                PickRandomElement(modulations),
                GetRandomTLE(),
                "",
                new String[0]
        ));
    }
}
