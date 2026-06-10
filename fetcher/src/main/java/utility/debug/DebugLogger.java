/*
 * @(#)DebugLogger.java 1.1 2026/01/21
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

import java.time.format.DateTimeFormatter;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;

import utility.config.Config;

/**
 * Utility class for formatted console logging with color coding and source
 * tracking.
 * <p>
 * Provides timestamp-based logging with automatic source identification from
 * stack traces. Messages are color-coded by severity level and formatted with
 * timing information including system uptime, wall clock time, and epoch
 * seconds.
 * <p>
 * All logging respects the silent mode configuration setting. Trace logging
 * additionally requires the trace flag to be enabled in the configuration.
 * <p>
 * This class cannot be instantiated and all methods are static.
 *
 * @version 1.1 21st Jan 2026
 * @author ZfT - Zentrum für Telematik e.V.
 */
public class DebugLogger {
    /** ANSI escape character for terminal color codes (0x1b) */
    private static final char ESCAPE = 0x1b;

    /** Application start time in seconds since Unix epoch */
    private static final double START_TIME = System.currentTimeMillis() / 1000d;

    /**
     * Source identifier from the previous log message for grouping consecutive
     * messages
     */
    private static String lastSource = "";

    /** Maximum padding width for source alignment in characters */
    private static int maxPad = 20;

    /** Timestamp of the last logged message in seconds since Unix epoch */
    private static double lastTime = START_TIME;

    /**
     * Private constructor to prevent instantiation of this utility class.
     * 
     * @throws AssertionError if instantiation is attempted via reflection
     */
    private DebugLogger() { throw new AssertionError("Utility class cannot be instantiated"); }

    /**
     * Generates an ANSI color code string for terminal output.
     * <p>
     * Creates an escape sequence in the format {@code ESC[<color>m} where ESC is
     * the ANSI escape character (0x1b).
     *
     * @param color ANSI color code number (e.g., 31 for red, 33 for yellow)
     * @return ANSI escape sequence string for the specified color
     */
    private static String color(int color) { return ESCAPE + "[" + color + "m"; }

    /**
     * Prints a formatted log message with color coding, source information, and
     * timestamps.
     * <p>
     * Messages from the same source are grouped visually. Timestamps include:
     * <ul>
     * <li>System clock: seconds since application start with millisecond
     * precision</li>
     * <li>Wall clock: local time in ISO format (HH:mm:ss.SSS)</li>
     * <li>Epoch: seconds since Unix epoch (January 1, 1970 00:00:00 UTC)</li>
     * </ul>
     * <p>
     * Source identifiers are color-coded consistently based on their hash value,
     * ensuring the same source always uses the same color across messages.
     *
     * @param text     the message content to print
     * @param msgColor ANSI color code for the message text (0 for default, 31 for
     *                 red, 33 for yellow, etc.)
     * @param source   source identifier in format "package|class:line"
     * @param time     timestamp in seconds since Unix epoch
     */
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

    /**
     * Processes and formats a log message with source tracking and timestamp
     * information.
     * <p>
     * Automatically extracts caller information from the stack trace to identify
     * the source package, class, and line number. Multi-line messages (separated by
     * {@code \n}) are split and logged individually with the same source and
     * timestamp. Long lines can optionally be broken at word boundaries into
     * multiple output lines for improved readability.
     * <p>
     * This method respects the silent mode setting in the configuration and will
     * suppress all output if silent mode is enabled.
     *
     * @param text        the message to log (may contain newline characters)
     * @param msgColor    ANSI color code for the message (0 for default, 2 for
     *                    green, 31 for red, 33 for yellow)
     * @param breakString if {@code true}, long lines are broken into fragments at
     *                    word boundaries for readability; if {@code false}, lines
     *                    are preserved as-is
     */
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

    /**
     * Breaks a long text string into multiple fragments based on available terminal
     * width.
     * <p>
     * Splits text at word boundaries (spaces) to maintain readability. The maximum
     * line length is calculated dynamically as {@code 100 - maxPad} with a minimum
     * threshold of 40 characters to ensure reasonable fragment sizes.
     * <p>
     * Words are accumulated until adding the next word would exceed the maximum
     * length, at which point a new fragment begins. The last fragment always
     * includes any remaining text.
     *
     * @param text the string to break into fragments (may be empty)
     * @return array of text fragments, each fitting within the calculated width;
     *         never {@code null}, but may contain empty strings
     */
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
     * Prints a general informational log message with default formatting.
     * <p>
     * General log messages use default text coloring (white/default terminal color)
     * and are automatically broken into multiple lines at word boundaries if they
     * exceed the calculated maximum line width. Source information is extracted
     * from the call stack and included in the output.
     * <p>
     * No output is produced if silent mode is enabled in the configuration.
     *
     * @param text the message to print (may contain newline characters for
     *             multi-line output)
     */
    public static void printLogString(String text) { handleString(text, 0, true); }

    /**
     * Prints a trace/debug message for detailed debugging output.
     * <p>
     * Trace messages are displayed in green (ANSI color 2) and are useful for
     * detailed debugging information such as method entry/exit, variable values,
     * and execution flow. They are automatically broken into multiple lines at word
     * boundaries if they exceed the calculated maximum line width.
     * <p>
     * Trace messages are only printed when <strong>both</strong> of the following
     * conditions are met:
     * <ul>
     * <li>Trace logging is explicitly enabled via
     * {@code Config.get().getDebug().getTrace()}</li>
     * <li>Silent mode is not enabled in the configuration</li>
     * </ul>
     *
     * @param text the trace message to print (may contain newline characters for
     *             multi-line output)
     */
    public static void printTraceString(String text) {
        if (Config.get().getDebug().getTrace())
            handleString(text, 2, true);
    }

    /**
     * Prints a warning message to indicate potential issues or unexpected
     * conditions.
     * <p>
     * Warning messages are displayed in yellow (ANSI color 33) to draw attention to
     * non-critical issues. Unlike general log messages, warnings preserve their
     * original formatting and are not automatically broken into multiple lines,
     * ensuring the complete warning text remains visible on a single line.
     * <p>
     * No output is produced if silent mode is enabled in the configuration.
     *
     * @param text the warning message to print (newline characters will create
     *             separate log entries)
     */
    public static void printWarnString(String text) { handleString(text, 33, false); }

    /**
     * Prints an error message to indicate failures or critical issues.
     * <p>
     * Error messages are displayed in red (ANSI color 31) to clearly indicate
     * serious problems requiring attention. Like warnings, errors preserve their
     * original formatting and are not automatically broken into multiple lines,
     * ensuring error details remain complete and readable.
     * <p>
     * No output is produced if silent mode is enabled in the configuration.
     *
     * @param text the error message to print (newline characters will create
     *             separate log entries)
     */
    public static void printErrorString(String text) { handleString(text, 31, false); }
}
