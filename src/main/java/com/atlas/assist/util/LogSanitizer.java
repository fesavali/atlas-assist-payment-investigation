package com.atlas.assist.util;

/** Keeps identifiers out of logs in full. Tokens, notes and phone numbers are never logged at all. */
public final class LogSanitizer {

    private LogSanitizer() {
    }

    public static String mask(String value) {
        if (value == null || value.length() <= 4) {
            return "***";
        }
        return value.substring(0, 2) + "***" + value.substring(value.length() - 2);
    }
}
