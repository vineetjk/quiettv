package com.quiettv.home;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** The words and numbers the home-screen widgets show. Plain Java (no Android classes), so it can be unit-tested. */
final class WidgetText {
    static final String MONTH = "month", WORLD = "world", COUNTDOWN = "countdown", NOTE = "note",
            STORAGE = "storage", UPTIME = "uptime";

    /** Every widget, in the order they're offered. */
    static final List<String> ALL = Collections.unmodifiableList(Arrays.asList(MONTH, WORLD, COUNTDOWN, NOTE, STORAGE, UPTIME));

    /** Cities for the world clock: "City|time zone". */
    static final String[] CITIES = {
        "London|Europe/London", "New York|America/New_York", "San Francisco|America/Los_Angeles",
        "Chicago|America/Chicago", "Toronto|America/Toronto", "São Paulo|America/Sao_Paulo",
        "Dublin|Europe/Dublin", "Berlin|Europe/Berlin", "Paris|Europe/Paris", "Amsterdam|Europe/Amsterdam",
        "Dubai|Asia/Dubai", "Bengaluru|Asia/Kolkata", "Singapore|Asia/Singapore", "Hong Kong|Asia/Hong_Kong",
        "Shanghai|Asia/Shanghai", "Tokyo|Asia/Tokyo", "Seoul|Asia/Seoul", "Sydney|Australia/Sydney",
        "Auckland|Pacific/Auckland", "Johannesburg|Africa/Johannesburg",
    };

    private WidgetText() {}

    static String title(String id) {
        switch (id) {
            case MONTH: return "Calendar";
            case WORLD: return "World clock";
            case COUNTDOWN: return "Countdown";
            case NOTE: return "Note";
            case STORAGE: return "Storage";
            case UPTIME: return "TV on for";
            default: return id;
        }
    }

    static String describe(String id) {
        switch (id) {
            case MONTH: return "This week at a glance, with today marked.";
            case WORLD: return "The time in another city.";
            case COUNTDOWN: return "Days left until a date you pick: a trip, a birthday, a launch.";
            case NOTE: return "A short note of your own, like the Wi-Fi password for guests.";
            case STORAGE: return "How much space is left on the TV.";
            case UPTIME: return "How long since the TV last restarted. Some TVs get slow after days on.";
            default: return "";
        }
    }

    /** "month,note,bogus,note" -> [month, note]: known widgets only, each once, in the order given. */
    static List<String> parse(String csv) {
        List<String> out = new ArrayList<>();
        if (csv == null) return out;
        for (String s : csv.split(",")) {
            String id = s.trim().toLowerCase(Locale.ROOT);
            if (ALL.contains(id) && !out.contains(id)) out.add(id);
        }
        return out;
    }

    static String join(List<String> ids) {
        StringBuilder sb = new StringBuilder();
        for (String id : parse(String.join(",", ids))) sb.append(sb.length() == 0 ? "" : ",").append(id);
        return sb.toString();
    }

    /** A date typed on the remote, "2027-01-26" (or 2027/1/26). Null if it isn't a real date. */
    static LocalDate parseDate(String s) {
        if (s == null) return null;
        String[] p = s.trim().split("[-/. ]");
        if (p.length != 3) return null;
        try {
            return LocalDate.of(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]));
        } catch (NumberFormatException | DateTimeException e) {
            return null;
        }
    }

    /** The big number of the countdown: "12", or "Today". */
    static String countdownValue(LocalDate today, LocalDate target) {
        long d = ChronoUnit.DAYS.between(today, target);
        if (d == 0) return "Today";
        return String.valueOf(Math.abs(d));
    }

    /** The line under it: "days to Goa trip", "day to Goa trip", "is today: Goa trip", "days since Goa trip". */
    static String countdownLabel(LocalDate today, LocalDate target, String label) {
        String what = label == null || label.trim().isEmpty() ? "the big day" : label.trim();
        long d = ChronoUnit.DAYS.between(today, target);
        if (d == 0) return what;
        if (d > 0) return (d == 1 ? "day to " : "days to ") + what;
        return (d == -1 ? "day since " : "days since ") + what;
    }

    /** "5 h 12 min", "3 days 4 h", "12 min". */
    static String uptime(long millis) {
        long min = Math.max(0, millis / 60000);
        long days = min / 1440, h = (min % 1440) / 60, m = min % 60;
        if (days > 0) return days + (days == 1 ? " day " : " days ") + h + " h";
        if (h > 0) return h + " h " + m + " min";
        return m + " min";
    }

    /** "21.4 GB" or "820 MB". */
    static String size(long bytes) {
        double gb = bytes / 1e9;
        if (gb >= 1) return String.format(Locale.ROOT, gb >= 100 ? "%.0f GB" : "%.1f GB", gb);
        return Math.max(0, Math.round(bytes / 1e6)) + " MB";
    }

    /** 0..100, how full the storage is. */
    static int usedPercent(long free, long total) {
        if (total <= 0) return 0;
        long used = Math.max(0, Math.min(total, total - free));
        return (int) Math.round(used * 100.0 / total);
    }

    /** The first day of the week that holds {@code day}; weeks start on {@code firstDayOfWeek} (1 = Monday ... 7 = Sunday). */
    static LocalDate weekStart(LocalDate day, int firstDayOfWeek) {
        return day.minusDays((day.getDayOfWeek().getValue() - firstDayOfWeek + 7) % 7);
    }

    /** The city name of a CITIES entry, or of a bare zone id ("Asia/Kolkata" -> "Kolkata"). */
    static String cityName(String zone) {
        for (String c : CITIES) if (c.endsWith("|" + zone)) return c.substring(0, c.indexOf('|'));
        if (zone == null || zone.isEmpty()) return "";
        String last = zone.substring(zone.lastIndexOf('/') + 1);
        return last.replace('_', ' ');
    }
}
