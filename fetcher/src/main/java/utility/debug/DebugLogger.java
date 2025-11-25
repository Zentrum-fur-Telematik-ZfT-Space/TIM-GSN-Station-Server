/*
 * @(#)DebugLogger.java 1.0 2025/11/19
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
package utility.debug;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;

import utility.config.Config;

/**
 * Utily class for printing to console.
 *
 * @version 1.0 19 Nov 2025
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class DebugLogger {
    private static final char ESCAPE = 0x1b;
    private static final double START_TIME = System.currentTimeMillis() / 1000d;

    private static String lastSource = "";
    private static int maxPad = 20;
    private static double lastTime = START_TIME;

    private DebugLogger() {}

    private static String color(int color) { return ESCAPE + "[" + color + "m"; }

    private static void printString(String text, int msgColor, String source, double time) {

        int color = Math.abs(source.split(":", 2)[0].hashCode()) % 5;

        if (source.length() > maxPad)
            maxPad = source.length();

        StringBuilder bld = new StringBuilder();
        for (int i = 0; i < maxPad - source.length(); i++) {
            bld.append(" ");
        }

        long worldClock = (long) time;
        double systemClockT = time - START_TIME;
        String systemClock = ((long) Math.floor(systemClockT)) + "." +
            ((long) (((systemClockT - Math.floor(systemClockT)) * 1000l)) + "000").substring(0, 4);

        Instant now = Instant.ofEpochSecond((long) time);
        LocalDateTime date = LocalDateTime.ofInstant(now, ZoneId.systemDefault());
        String nowString = date.format(DateTimeFormatter.ISO_LOCAL_TIME);

        if (lastSource.equals(source)) {
            for (int i = 0; i < source.length(); i++) {
                bld.append(" ");
            }

            String timeStr = "";
            if (lastTime != time) {
                timeStr = color(2) + systemClock + " ≈ " + nowString + " (" + worldClock + ") "
                    + color(0) + "\n";
            }

            System.out.println(
                timeStr +
                    bld.toString() +
                    color(32 + color) + "=" + color(0) +
                    color(2) + "> " + color(0) +
                    color(msgColor) + text + color(0));
        }
        else {
            System.out.println(
                systemClock + " ≈ " + nowString + " (" + worldClock + ") " + "\n" +
                    bld.toString() +
                    color(2) + "<" + color(0) +
                    color(32 + color) + source + color(0) +
                    color(2) + "> " + color(0) +
                    color(msgColor) + text + color(0));
        }
        lastSource = source;
        lastTime = time;
    }

    private static void handleString(String text, int msgColor, boolean breakString) {
        if (Config.get().getDebug().getSilent())
            return;

        double time = System.currentTimeMillis() / 1000d;
        StackTraceElement[] traceElements = Thread.currentThread().getStackTrace();

        String traceString = traceElements[3].toString();
        String tracePackage = traceString.split("\\.", 2)[0];
        traceString = traceString.split("\\(", 2)[1].split("\\)", 2)[0];

        String traceLine = traceString.split(":", 2)[1];
        String traceClass = traceString.split("\\.", 2)[0];

        traceString = tracePackage + "|" + traceClass + ":" + traceLine;

        String[] lines = text.split("\n");
        for (int i = 0; i < lines.length; i++) {

            if (breakString) {
                String[] fragments = breakString(lines[i]);
                for (int j = 0; j < fragments.length; j++) {
                    printString(fragments[j], msgColor, traceString, time);
                }
            }
            else {
                printString(lines[i], msgColor, traceString, time);
            }
        }
    }

    private static String[] breakString(String text) {
        ArrayList<String> result = new ArrayList<>();
        String[] words = text.split(" ");
        StringBuilder bld = new StringBuilder();
        for (int i = 0; i < words.length; i++) {
            bld.append(words[i]).append(" ");

            int len = Math.abs(100 - maxPad);
            if (len < 40)
                len = 40;
            if (bld.length() > len) {
                result.add(bld.toString());
                bld.setLength(0);
            }
        }
        result.add(bld.toString());
        return result.toArray(new String[0]);
    }

    /**
     * Prints a general log message, unless silent mode is enabled in the
     * configuration.
     *
     * @param text message to print
     */
    public static void printLogString(String text) { handleString(text, 0, true); }

    /**
     * Prints a trace/debug message only when trace logging is enabled and silent
     * mode is not enabled in the configuration.
     *
     * @param text message to print
     */
    public static void printTraceString(String text) {
        if (Config.get().getDebug().getTrace())
            handleString(text, 2, true);
    }

    /**
     * Prints a warning message, unless silent mode is enabled in the configuration.
     *
     * @param text message to print
     */
    public static void printWarnString(String text) { handleString(text, 33, false); }

    /**
     * Prints an error message, unless silent mode is enabled in the configuration.
     *
     * @param text message to print
     */
    public static void printErrorString(String text) { handleString(text, 31, false); }
}
