package io.github.azenenen.burpath.util;

import io.github.azenenen.burpath.config.Messages;

public final class Durations {

    private Durations() {
    }

    /** Writes a number of ticks like "1m 20s". Always at least one second. */
    public static String write(Messages messages, int ticks) {
        int seconds = Math.max(1, (int) Math.ceil(ticks / 20.0));
        StringBuilder text = new StringBuilder();
        append(text, seconds / 3600, messages.plain("unit.hours"));
        append(text, seconds / 60 % 60, messages.plain("unit.minutes"));
        append(text, seconds % 60, messages.plain("unit.seconds"));
        return text.toString();
    }

    private static void append(StringBuilder text, int number, String unit) {
        if (number > 0) {
            text.append(text.isEmpty() ? "" : " ").append(number).append(unit);
        }
    }
}
