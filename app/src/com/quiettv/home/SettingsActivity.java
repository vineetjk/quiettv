package com.quiettv.home;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** QuietTV's own settings: the look, widgets, Dev mode, the GitHub username and the graph colours. Remote-friendly. */
public class SettingsActivity extends Activity {
    static final String DEV = "dev", GITHUB = "github", PALETTE = "palette", UI_VERSION = "ui_version",
            THEME = "theme", SETUP_DONE = "setup_done", LOOK_CHOSEN = "look_chosen";
    private ScrollView scroll;
    private TextView title;
    private ImageView logo;
    private LinearLayout list;
    private int focusIndex;

    static boolean devOn(SharedPreferences p) {
        return p.getBoolean(DEV, false);
    }

    static int[] palette(SharedPreferences p) {
        int[] pal = ("teal".equals(p.getString(PALETTE, "green")) ? ContribGraph.TEAL : ContribGraph.GREEN).clone();
        // Empty days are a faint white; on a light theme they're a faint grey instead.
        if (Ui.theme.light) pal[0] = Ui.CARD_EDGE;
        return pal;
    }

    /** Tells the home screen to rebuild itself next time it shows. */
    static void changed(SharedPreferences p) {
        p.edit().putInt(UI_VERSION, p.getInt(UI_VERSION, 0) + 1).apply();
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.useSaved(this);
        scroll = new ScrollView(this);
        scroll.setBackground(Ui.background(this));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(dp(56), dp(34), dp(56), dp(34));
        scroll.addView(col, new ViewGroup.LayoutParams(-1, -2));

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        logo = new ImageView(this);
        head.addView(logo, new LinearLayout.LayoutParams(dp(34), dp(34)));
        title = Ui.text(this, "QuietTV settings", 28, Ui.TEXT);
        title.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        title.setPadding(dp(14), 0, 0, 0);
        head.addView(title);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(dp(660), -2);
        hp.bottomMargin = dp(22);
        col.addView(head, hp);

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        col.addView(list, new LinearLayout.LayoutParams(dp(660), -2));
        setContentView(scroll);
    }

    @Override protected void onResume() {
        super.onResume();
        build(); // the look or the widgets may have just changed in the setup screens
    }

    private void build() {
        final SharedPreferences p = Apps.prefs(this);
        Theme theme = Ui.useSaved(this);
        scroll.setBackground(Ui.background(this));
        title.setTextColor(Ui.TEXT);
        logo.setImageDrawable(Ui.logo(this));
        list.removeAllViews();
        row("Look", "How your home screen looks. " + theme.blurb, theme.name,
                v -> open(v, WelcomeActivity.LOOK));
        java.util.List<String> chosen = Widgets.chosen(p);
        row("Widgets", "Small cards on the home screen: the week, a world clock, a countdown, a note and more.",
                chosen.isEmpty() ? "None" : chosen.size() + " on", v -> open(v, WelcomeActivity.WIDGETS));
        if (chosen.contains(WidgetText.NOTE))
            row("Note", "What the Note widget says.", p.getString(Widgets.NOTE_TEXT, "").isEmpty() ? "Not set" : "Edit",
                    v -> ask(v, "Note", "Wi-Fi: Home-5G, password on the fridge", p.getString(Widgets.NOTE_TEXT, ""), false, s -> {
                        p.edit().putString(Widgets.NOTE_TEXT, s).apply();
                        return true;
                    }));
        if (chosen.contains(WidgetText.COUNTDOWN)) {
            String when = p.getString(Widgets.COUNTDOWN_DATE, "");
            row("Countdown", "What you're counting down to, and when.",
                    when.isEmpty() ? "Not set" : p.getString(Widgets.COUNTDOWN_LABEL, "") + "  " + when, this::askCountdown);
        }
        if (chosen.contains(WidgetText.WORLD))
            row("World clock city", "Which city the World clock shows.",
                    WidgetText.cityName(p.getString(Widgets.ZONE, "Europe/London")), this::askCity);
        boolean dev = devOn(p);
        row("Dev mode", "Show your GitHub contribution graph on the home screen. While it's on, QuietTV goes online to github.com only.",
                dev ? "On" : "Off", v -> {
                    p.edit().putBoolean(DEV, !devOn(p)).apply();
                    changed(p);
                    rebuildKeepingFocus(v);
                });
        if (dev) {
            String user = p.getString(GITHUB, "");
            row("GitHub username", "Whose public contributions to show. No account or password needed.",
                    user.isEmpty() ? "Not set" : "@" + user, this::askUsername);
            row("Graph colours", "Pick the look of the contribution graph.",
                    "teal".equals(p.getString(PALETTE, "green")) ? "QuietTV teal" : "GitHub green", v -> {
                        p.edit().putString(PALETTE, "teal".equals(p.getString(PALETTE, "green")) ? "green" : "teal").apply();
                        changed(p);
                        rebuildKeepingFocus(v);
                    });
            row("Refresh contributions now", "QuietTV refreshes by itself every 3 hours.", "", v -> refresh());
        }
        row("Run the first-time setup again", "Pick a look and widgets step by step, like the first time.", "",
                v -> open(v, null));
        row("About QuietTV", "Free and open source: github.com/vineetjk/quiettv", version(), null);
        View target = focusIndex >= 0 && focusIndex < list.getChildCount() ? list.getChildAt(focusIndex) : list.getChildAt(0);
        if (target != null) target.requestFocus();
    }

    /** Opens the setup screens: one step (LOOK or WIDGETS), or the whole setup when step is null. */
    private void open(View v, String step) {
        focusIndex = list.indexOfChild(v);
        Intent i = new Intent(this, WelcomeActivity.class);
        if (step != null) i.putExtra(WelcomeActivity.ONLY, step);
        startActivity(i);
    }

    interface Answer {
        /** Return false to keep the dialog's answer from being saved (after saying why). */
        boolean save(String s);
    }

    /** A one-line text box on the remote's keyboard. */
    private void ask(final View row, String heading, String hint, String current, boolean dateField, final Answer answer) {
        final EditText field = new EditText(this);
        field.setSingleLine(true);
        field.setInputType(dateField ? InputType.TYPE_CLASS_DATETIME | InputType.TYPE_DATETIME_VARIATION_DATE
                : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        field.setHint(hint);
        field.setText(current);
        field.setSelection(field.getText().length());
        LinearLayout box = new LinearLayout(this);
        box.setPadding(dp(24), dp(8), dp(24), 0);
        box.addView(field, new LinearLayout.LayoutParams(-1, -2));
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(heading)
                .setView(box)
                .setPositiveButton("Save", (d, w) -> {
                    if (!answer.save(field.getText().toString().trim())) return;
                    changed(Apps.prefs(this));
                    rebuildKeepingFocus(row);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void askCountdown(final View row) {
        final SharedPreferences p = Apps.prefs(this);
        ask(row, "Counting down to...", "Goa trip", p.getString(Widgets.COUNTDOWN_LABEL, ""), false, label -> {
            p.edit().putString(Widgets.COUNTDOWN_LABEL, label).apply();
            ask(row, "Which day? (year-month-day)", "2027-01-26", p.getString(Widgets.COUNTDOWN_DATE, ""), true, when -> {
                if (WidgetText.parseDate(when) == null) {
                    Toast.makeText(this, "Type the date like 2027-01-26 (year-month-day).", Toast.LENGTH_LONG).show();
                    return false;
                }
                p.edit().putString(Widgets.COUNTDOWN_DATE, WidgetText.parseDate(when).toString()).apply();
                return true;
            });
            return true;
        });
    }

    private void askCity(final View row) {
        final SharedPreferences p = Apps.prefs(this);
        final String[] names = new String[WidgetText.CITIES.length];
        for (int i = 0; i < names.length; i++) names[i] = WidgetText.CITIES[i].substring(0, WidgetText.CITIES[i].indexOf('|'));
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("World clock city")
                .setItems(names, (d, which) -> {
                    String c = WidgetText.CITIES[which];
                    p.edit().putString(Widgets.ZONE, c.substring(c.indexOf('|') + 1)).apply();
                    changed(p);
                    rebuildKeepingFocus(row);
                })
                .show();
    }

    private void rebuildKeepingFocus(View v) {
        int i = list.indexOfChild(v);
        if (i >= 0) focusIndex = i;
        build();
    }

    private void askUsername(final View row) {
        final SharedPreferences p = Apps.prefs(this);
        final EditText field = new EditText(this);
        field.setSingleLine(true);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        field.setHint("your-github-name");
        field.setText(p.getString(GITHUB, ""));
        field.setSelection(field.getText().length());
        LinearLayout box = new LinearLayout(this);
        box.setPadding(dp(24), dp(8), dp(24), 0);
        box.addView(field, new LinearLayout.LayoutParams(-1, -2));
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("GitHub username")
                .setView(box)
                .setPositiveButton("Save", (d, w) -> {
                    String u = field.getText().toString().trim().replaceFirst("^@", "");
                    if (!u.isEmpty() && !GitHub.validUser(u)) {
                        Toast.makeText(this, "That isn't a valid GitHub username.", Toast.LENGTH_LONG).show();
                        return;
                    }
                    p.edit().putString(GITHUB, u).apply();
                    changed(p);
                    rebuildKeepingFocus(row);
                    if (!u.isEmpty()) refresh();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void refresh() {
        String user = Apps.prefs(this).getString(GITHUB, "");
        if (!GitHub.validUser(user)) {
            Toast.makeText(this, "Add your GitHub username first.", Toast.LENGTH_SHORT).show();
            return;
        }
        Toast.makeText(this, "Loading @" + user + "'s contributions…", Toast.LENGTH_SHORT).show();
        GitHub.refresh(this, user, cal -> {
            Toast.makeText(this, cal == null ? "Couldn't reach GitHub. Check the internet connection."
                    : String.format(java.util.Locale.getDefault(), "%,d contributions in the last year", cal.total), Toast.LENGTH_LONG).show();
            SettingsActivity.changed(Apps.prefs(this));
        });
    }

    // ------------------------------------------------------------------ one focusable row

    private void row(String title, String detail, String value, View.OnClickListener click) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(10);
        list.addView(Ui.row(this, title, detail, value, click), lp);
    }

    private String version() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "";
        }
    }

    private int dp(float v) {
        return Ui.dp(this, v);
    }
}
