package com.quiettv.home;

import static com.quiettv.home.Tests.check;
import static com.quiettv.home.Tests.same;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Collections;

final class WidgetTextTest {
    private static final LocalDate XMAS = LocalDate.of(2026, 12, 25); // a Friday

    static void testParseKeepsKnownWidgetsOnceInOrder() {
        same(Arrays.asList("note", "month"), WidgetText.parse(" note, month ,bogus,NOTE,,"));
        same(Collections.emptyList(), WidgetText.parse(null));
        same(Collections.emptyList(), WidgetText.parse("none"));
        same("month,storage", WidgetText.join(Arrays.asList("month", "storage", "month", "x")));
    }

    static void testEveryWidgetHasWords() {
        for (String id : WidgetText.ALL) {
            check(!WidgetText.title(id).equals(id), id + " needs a title");
            check(!WidgetText.describe(id).isEmpty(), id + " needs a description");
        }
    }

    static void testDates() {
        same(LocalDate.of(2027, 1, 26), WidgetText.parseDate("2027-01-26"));
        same(LocalDate.of(2027, 1, 26), WidgetText.parseDate(" 2027/1/26 "));
        same(null, WidgetText.parseDate("2027-02-30"));
        same(null, WidgetText.parseDate("26 Jan"));
        same(null, WidgetText.parseDate(null));
    }

    static void testCountdown() {
        same("32", WidgetText.countdownValue(XMAS, LocalDate.of(2027, 1, 26)));
        same("days to Republic Day", WidgetText.countdownLabel(XMAS, LocalDate.of(2027, 1, 26), "Republic Day"));
        same("day to the trip", WidgetText.countdownLabel(XMAS, XMAS.plusDays(1), " the trip "));
        same("Today", WidgetText.countdownValue(XMAS, XMAS));
        same("Christmas", WidgetText.countdownLabel(XMAS, XMAS, "Christmas"));
        same("3", WidgetText.countdownValue(XMAS, XMAS.minusDays(3)));
        same("days since the launch", WidgetText.countdownLabel(XMAS, XMAS.minusDays(3), "the launch"));
        same("days to the big day", WidgetText.countdownLabel(XMAS, XMAS.plusDays(9), ""));
    }

    static void testUptime() {
        same("0 min", WidgetText.uptime(-5));
        same("12 min", WidgetText.uptime(12 * 60_000L));
        same("5 h 7 min", WidgetText.uptime((5 * 60 + 7) * 60_000L));
        same("1 day 2 h", WidgetText.uptime((26 * 60 + 59) * 60_000L));
        same("3 days 0 h", WidgetText.uptime(3 * 1440 * 60_000L));
    }

    static void testSizes() {
        same("820 MB", WidgetText.size(820_000_000L));
        same("21.4 GB", WidgetText.size(21_400_000_000L));
        same("128 GB", WidgetText.size(128_000_000_000L));
        same(75, WidgetText.usedPercent(8, 32));
        same(0, WidgetText.usedPercent(5, 0));
        same(100, WidgetText.usedPercent(-1, 10));
    }

    static void testWeekStart() {
        same(LocalDate.of(2026, 12, 21), WidgetText.weekStart(XMAS, 1)); // weeks from Monday
        same(LocalDate.of(2026, 12, 20), WidgetText.weekStart(XMAS, 7)); // weeks from Sunday
        same(LocalDate.of(2026, 12, 20), WidgetText.weekStart(LocalDate.of(2026, 12, 20), 7));
        same(LocalDate.of(2026, 12, 14), WidgetText.weekStart(LocalDate.of(2026, 12, 20), 1));
    }

    static void testCities() {
        for (String c : WidgetText.CITIES) {
            String zone = c.substring(c.indexOf('|') + 1);
            same(zone, ZoneId.of(zone).getId()); // a real time zone
            same(c.substring(0, c.indexOf('|')), WidgetText.cityName(zone));
        }
        same("Bengaluru", WidgetText.cityName("Asia/Kolkata"));
        same("Buenos Aires", WidgetText.cityName("America/Argentina/Buenos_Aires"));
    }
}
