package com.quiettv.home;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Environment;
import android.os.StatFs;
import android.os.SystemClock;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.TextStyle;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * The home screen's widgets: small cards with the week, another city's time, a countdown, a note, storage
 * and uptime. They work offline, never take focus (so they never get in the way of the remote) and are
 * redrawn once a minute. The words they show come from {@link WidgetText}.
 */
final class Widgets extends LinearLayout {
    static final String LIST = "widgets", NOTE_TEXT = "w_note", COUNTDOWN_LABEL = "w_countdown_label",
            COUNTDOWN_DATE = "w_countdown_date", ZONE = "w_zone";
    static final float MIN_W = 180, MAX_W = 206, H = 100, GAP = 14;

    private final List<String> ids;

    /** A row of the chosen widgets that fits in {@code widthPx}: as many as fit, at least 180 dp each. */
    Widgets(Context c, int widthPx) {
        super(c);
        setOrientation(HORIZONTAL);
        setFocusable(false);
        setClipChildren(false);
        List<String> chosen = chosen(Apps.prefs(c));
        int gap = dp(GAP);
        int fit = Math.max(1, (widthPx + gap) / (dp(MIN_W) + gap));
        ids = chosen.size() > fit ? new ArrayList<>(chosen.subList(0, fit)) : chosen;
        int n = Math.max(1, ids.size());
        int w = Math.min(dp(MAX_W), (widthPx - gap * (n - 1)) / n);
        for (int i = 0; i < ids.size(); i++) {
            LayoutParams lp = new LayoutParams(w, dp(H));
            if (i > 0) lp.leftMargin = gap;
            addView(new LinearLayout(c), lp);
        }
        tick();
    }

    static List<String> chosen(SharedPreferences p) {
        return WidgetText.parse(p.getString(LIST, ""));
    }

    boolean isEmpty() {
        return ids.isEmpty();
    }

    /** Redraws every widget (called each minute by the home screen). */
    void tick() {
        for (int i = 0; i < ids.size(); i++) fill((LinearLayout) getChildAt(i), ids.get(i));
    }

    private void fill(LinearLayout card, String id) {
        Context c = getContext();
        card.removeAllViews();
        card.setOrientation(VERTICAL);
        card.setFocusable(false);
        card.setPadding(dp(16), dp(12), dp(16), dp(12));
        card.setBackground(Ui.card(c, Ui.theme.radius));
        SharedPreferences p = Apps.prefs(c);
        LocalDate today = LocalDate.now();
        switch (id) {
            case WidgetText.MONTH: week(card, today); return;
            case WidgetText.WORLD: {
                String zone = p.getString(ZONE, "Europe/London");
                java.text.DateFormat f = DateFormat.getTimeFormat(c);
                f.setTimeZone(TimeZone.getTimeZone(zone));
                Date now = new Date();
                LocalDate there = now.toInstant().atZone(safeZone(zone)).toLocalDate();
                String when = there.isAfter(today) ? "Tomorrow" : there.isBefore(today) ? "Yesterday" : "Today";
                head(card, WidgetText.cityName(zone));
                big(card, f.format(now));
                sub(card, when);
                return;
            }
            case WidgetText.COUNTDOWN: {
                LocalDate target = WidgetText.parseDate(p.getString(COUNTDOWN_DATE, ""));
                String label = p.getString(COUNTDOWN_LABEL, "");
                head(card, "Countdown");
                if (target == null) {
                    sub(card, "Pick a date in QuietTV settings (the ✦ QuietTV tile).");
                    return;
                }
                big(card, WidgetText.countdownValue(today, target));
                sub(card, WidgetText.countdownLabel(today, target, label));
                return;
            }
            case WidgetText.NOTE: {
                String note = p.getString(NOTE_TEXT, "");
                head(card, "Note");
                TextView t = Ui.text(c, note.isEmpty() ? "Write a note in QuietTV settings (the ✦ QuietTV tile)." : note,
                        note.isEmpty() ? 12 : 15, note.isEmpty() ? Ui.MUTED : Ui.TEXT);
                t.setMaxLines(3);
                t.setEllipsize(TextUtils.TruncateAt.END);
                t.setLineSpacing(0, 1.15f);
                t.setPadding(0, dp(6), 0, 0);
                card.addView(t);
                return;
            }
            case WidgetText.STORAGE: {
                long free = 0, total = 0;
                try {
                    StatFs s = new StatFs(Environment.getDataDirectory().getPath());
                    free = s.getAvailableBytes();
                    total = s.getTotalBytes();
                } catch (RuntimeException ignored) {
                }
                head(card, "Storage");
                big(card, WidgetText.size(free));
                sub(card, "free of " + WidgetText.size(total));
                card.addView(meter(WidgetText.usedPercent(free, total)));
                return;
            }
            case WidgetText.UPTIME: {
                head(card, "TV on for");
                big(card, WidgetText.uptime(SystemClock.elapsedRealtime()));
                sub(card, "since it last restarted");
                return;
            }
            default:
        }
    }

    /** This week, Monday (or the locale's first day) to Sunday, with today in the accent colour. */
    private void week(LinearLayout card, LocalDate today) {
        Context c = getContext();
        Locale loc = Locale.getDefault();
        head(card, today.getMonth().getDisplayName(TextStyle.FULL, loc) + " " + today.getYear());
        DayOfWeek first = WeekFields.of(loc).getFirstDayOfWeek();
        LocalDate start = WidgetText.weekStart(today, first.getValue());
        LinearLayout names = new LinearLayout(c), days = new LinearLayout(c);
        for (int i = 0; i < 7; i++) {
            LocalDate d = start.plusDays(i);
            boolean isToday = d.equals(today);
            TextView n = Ui.text(c, d.getDayOfWeek().getDisplayName(TextStyle.NARROW, loc), 10, isToday ? Ui.ACCENT : Ui.FAINT);
            n.setGravity(Gravity.CENTER);
            names.addView(n, new LayoutParams(0, -2, 1));
            TextView t = Ui.text(c, String.valueOf(d.getDayOfMonth()), 14, isToday ? Ui.FOCUS_FG : Ui.TEXT);
            t.setGravity(Gravity.CENTER);
            if (isToday) {
                GradientDrawable pill = new GradientDrawable();
                pill.setCornerRadius(dp(12));
                pill.setColor(Ui.ACCENT);
                t.setBackground(pill);
                t.setTextColor(Ui.theme.light ? 0xFFFFFFFF : 0xFF0B0F17);
                t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            }
            LayoutParams lp = new LayoutParams(0, dp(24), 1);
            lp.leftMargin = lp.rightMargin = dp(1);
            days.addView(t, lp);
        }
        LayoutParams np = new LayoutParams(-1, -2);
        np.topMargin = dp(10);
        card.addView(names, np);
        LayoutParams rp = new LayoutParams(-1, -2);
        rp.topMargin = dp(4);
        card.addView(days, rp);
    }

    private void head(LinearLayout card, String s) {
        TextView t = Ui.text(getContext(), s.toUpperCase(Locale.getDefault()), 10, Ui.MUTED);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setLetterSpacing(0.14f);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        card.addView(t);
    }

    private void big(LinearLayout card, String s) {
        TextView t = Ui.text(getContext(), s, 26, Ui.TEXT);
        t.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        t.setSingleLine(true);
        t.setPadding(0, dp(6), 0, 0);
        card.addView(t);
    }

    private void sub(LinearLayout card, String s) {
        TextView t = Ui.text(getContext(), s, 12, Ui.MUTED);
        t.setMaxLines(2);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setPadding(0, dp(4), 0, 0);
        card.addView(t);
    }

    /** A thin bar, filled to {@code percent}. */
    private View meter(int percent) {
        Context c = getContext();
        LinearLayout track = new LinearLayout(c);
        GradientDrawable tb = new GradientDrawable();
        tb.setCornerRadius(dp(2));
        tb.setColor(Ui.CARD_EDGE);
        track.setBackground(tb);
        View fill = new View(c);
        GradientDrawable fb = new GradientDrawable();
        fb.setCornerRadius(dp(2));
        fb.setColor(percent >= 90 ? 0xFFF87171 : Ui.ACCENT);
        fill.setBackground(fb);
        track.addView(fill, new LayoutParams(0, -1, Math.max(1, percent)));
        track.addView(new View(c), new LayoutParams(0, -1, Math.max(0, 100 - percent)));
        LayoutParams lp = new LayoutParams(-1, dp(4));
        lp.topMargin = dp(6);
        track.setLayoutParams(lp);
        return track;
    }

    private static ZoneId safeZone(String zone) {
        try {
            return ZoneId.of(zone);
        } catch (RuntimeException e) {
            return ZoneId.systemDefault();
        }
    }

    private int dp(float v) {
        return Ui.dp(getContext(), v);
    }
}
