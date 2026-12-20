package com.resourcecontracts.util;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.UUID;
import java.util.regex.Pattern;

public final class TextUtil {
    /** Control characters and the formatting-code character are stripped from every user supplied string. */
    private static final Pattern BAD = Pattern.compile("[\\p{Cntrl}\u00a7]");

    private TextUtil() {
    }

    public static String clean(String s, int max) {
        if (s == null) {
            return "";
        }
        s = BAD.matcher(s).replaceAll("").trim();
        if (s.length() > max) {
            s = s.substring(0, max);
        }
        return s;
    }

    public static String formatTime(long millis) {
        if (millis <= 0) {
            return "-";
        }
        return new SimpleDateFormat("dd.MM.yyyy HH:mm").format(new Date(millis));
    }

    public static String shortId(UUID id) {
        return id == null ? "--------" : id.toString().substring(0, 8);
    }

    public static String trim(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() <= max ? s : s.substring(0, Math.max(0, max - 1)) + "\u2026";
    }
}
