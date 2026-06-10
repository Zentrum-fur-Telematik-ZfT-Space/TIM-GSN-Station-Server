/*
 * @(#)RunDebugScheduler.java 1.1 2026/01/14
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

import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Scanner;

import org.orekit.time.AbsoluteDate;

import data.session.SessionDataExtractable;
import scheduling.SolvedTimeWindowOverlap;
import tracking.OverpassEvent;
import utility.RandomUtility;
import utility.SatelliteUtility;
import utility.debug.DebugLogger;

public class RunDebugScheduler {

    private static class DefinedOrder {
        public final List<String> alias;
        public final Order order;

        private DefinedOrder(List<String> alias, RunDebugScheduler.Order order) {
            this.alias = alias;
            this.order = order;
        }
    }

    private static interface Order {
        public boolean Execute() throws IOException;
    }

    public static void main(String[] args) throws IOException {

        SatelliteUtility.setupOrekit("ext/orekit-data");

        DebugScheduler debugScheduler = new DebugScheduler();
        SchedulerConnector.hostScheduler(debugScheduler);

        List<SessionDataExtractable> sessions = new LinkedList<>();
        for (int i = 0; i < 10; i++) sessions.add(RandomUtility.GetRandomSession());

        List<DefinedOrder> orders = Arrays.asList(
            new DefinedOrder(Arrays.asList("NewActive", "NewRandomActive"), () -> {
                SessionDataExtractable session = RandomUtility.PickRandomElement(sessions);
                AbsoluteDate start = RandomUtility.GetRandomTime(), end = RandomUtility.GetRandomTime();
                OverpassEvent overpass = RandomUtility.GetOverpass(session.getTle().get(), start, end);
                Map<SessionDataExtractable, OverpassEvent> availableSolutions = new HashMap<SessionDataExtractable, OverpassEvent> ();
                availableSolutions.put(session, overpass);
                debugScheduler.OverwriteActiveSolution(new SolvedTimeWindowOverlap(start, end, availableSolutions));
                DebugLogger.printTraceString("Successfully generated new active solution");
                return false;
            }),
            new DefinedOrder(Arrays.asList("Cancel", "Exit", "Bruh", "Abort"), () -> true),
            new DefinedOrder(Arrays.asList("LogActive"), () -> {
                DebugLogger.printTraceString(debugScheduler.getActiveSolution().toString());
                return false;
            })
        );

        // create a new scanner
        Scanner scanner = new Scanner(System.in);

        while (true) {
            String s = scanner.nextLine();

            boolean cancel = false;
            for (DefinedOrder order : orders) {
                if(order.alias.stream().anyMatch(alias -> alias.equals(s)) && order.order.Execute()) cancel = true;
            }
            if(cancel) break;
        }
        scanner.close();
    }
}
