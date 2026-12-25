package com.quiettv.home;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The one-time setup on the TV, shown the first time QuietTV opens: 1. pick a look, 2. pick widgets, 3. done.
 * QuietTV settings opens single steps of it again (ONLY), and the whole thing ("Run the first-time setup again").
 * Remote-friendly: everything is a big focusable card; Back goes one step back.
 */
public class WelcomeActivity extends Activity {
    static final String START = "start", ONLY = "only", LOOK = "look", WIDGETS = "widgets", DONE = "done";

    private ScrollView scroll;
    private LinearLayout col;
    private TextView stepText, titleText, bodyText;
    private String only, step;
    private List<String> picked;
    private int focusIndex;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.useSaved(this);
        SharedPreferences p = Apps.prefs(this);
        only = getIntent().getStringExtra(ONLY);
        // Shown once: however it ends (finished, skipped, Home pressed), it doesn't come back by itself.
        boolean firstTime = !p.getBoolean(SettingsActivity.SETUP_DONE, false);
        p.edit().putBoolean(SettingsActivity.SETUP_DONE, true).apply();
        picked = Widgets.chosen(p);
        // A first setup starts with two widgets that need nothing set up: the week and the free storage.
        if (firstTime && !p.contains(Widgets.LIST)) picked = new ArrayList<>(Arrays.asList(WidgetText.MONTH, WidgetText.STORAGE));

        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipChildren(false);
        col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setClipChildren(false);
        col.setClipToPadding(false);
        col.setPadding(dp(72), dp(40), dp(72), dp(32));
        scroll.addView(col, new ViewGroup.LayoutParams(-1, -2));
        setContentView(scroll);

        String start = getIntent().getStringExtra(START);
        show(only != null ? only : start != null ? start : LOOK);
    }

    @Override protected void onPause() {
        super.onPause();
        Ui.useSaved(this); // drop a look that was only being previewed
    }

    private void show(String s) {
        step = s;
        if (LOOK.equals(s)) look();
        else if (WIDGETS.equals(s)) widgets();
        else done();
    }

    @Override public void onBackPressed() {
        if (only == null && WIDGETS.equals(step)) show(LOOK);
        else if (only == null && DONE.equals(step)) show(WIDGETS);
        else finish(); // Back on the first step skips the setup; nothing changes
    }

    // ------------------------------------------------------------------ 1. the look

    private void look() {
        page(1, "Pick your TV's look", "You can change it any time from the ✦ QuietTV tile on the home screen.");
        final SharedPreferences p = Apps.prefs(this);
        final String current = p.getString(SettingsActivity.THEME, Theme.QUIET);
        List<Theme> all = Theme.all();
        int gap = dp(20);
        int cardW = (getResources().getDisplayMetrics().widthPixels - dp(144) - gap * (all.size() - 1)) / all.size();
        LinearLayout row = new LinearLayout(this);
        row.setClipChildren(false);
        row.setClipToPadding(false);
        View focus = null;
        for (int i = 0; i < all.size(); i++) {
            final Theme t = all.get(i);
            View card = lookCard(t, cardW, () -> {
                p.edit().putString(SettingsActivity.THEME, t.id).putBoolean(SettingsActivity.LOOK_CHOSEN, true).apply();
                SettingsActivity.changed(p);
                if (only != null) finish();
                else show(WIDGETS);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(cardW, -2);
            if (i > 0) lp.leftMargin = gap;
            row.addView(card, lp);
            if (t.id.equals(current)) focus = card;
        }
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
        rp.topMargin = dp(28);
        col.addView(row, rp);
        if (focus != null) focus.requestFocus();
        final View first = focus;
        if (first != null) col.post(first::requestFocus); // again once the window has focus
    }

    /** A focusable card: the drawing of the theme, its name and a line about it. Focus previews the theme. */
    private View lookCard(final Theme t, int w, final Runnable choose) {
        final LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setFocusable(true);
        card.setPadding(dp(10), dp(10), dp(10), dp(14));
        final GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(18));
        card.setBackground(bg);
        ThemePreview preview = new ThemePreview(this, t);
        int pw = w - dp(20);
        card.addView(preview, new LinearLayout.LayoutParams(pw, pw * 9 / 16));
        final TextView name = Ui.text(this, t.name, 18, Ui.TEXT);
        name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        name.setPadding(dp(4), dp(14), 0, 0);
        card.addView(name);
        final TextView blurb = Ui.text(this, t.blurb, 12, Ui.MUTED);
        blurb.setLineSpacing(0, 1.15f);
        blurb.setPadding(dp(4), dp(6), dp(4), 0);
        card.addView(blurb);
        paintCard(card, bg, name, blurb, false);
        card.setOnFocusChangeListener((v, has) -> {
            if (has) restyle(t); // the whole screen switches to the focused look
            card.setScaleX(has ? 1.04f : 1f);
            card.setScaleY(has ? 1.04f : 1f);
            paintCard(card, bg, name, blurb, has);
        });
        card.setOnClickListener(v -> choose.run());
        return card;
    }

    private void paintCard(View card, GradientDrawable bg, TextView name, TextView blurb, boolean has) {
        bg.setColor(has ? Ui.FOCUS_BG : Ui.CARD);
        bg.setStroke(has ? 0 : Math.max(1, dp(1)), Ui.CARD_EDGE);
        name.setTextColor(has ? Ui.FOCUS_FG : Ui.TEXT);
        blurb.setTextColor(has ? Ui.FOCUS_MUTED : Ui.MUTED);
    }

    /** Previews a theme: the background and text switch to it, and so do the other cards' resting colours. */
    private void restyle(Theme t) {
        Ui.use(t);
        scroll.setBackground(Ui.background(this));
        stepText.setTextColor(Ui.ACCENT);
        titleText.setTextColor(Ui.TEXT);
        bodyText.setTextColor(Ui.MUTED);
        ViewGroup row = (ViewGroup) col.getChildAt(col.getChildCount() - 1);
        for (int i = 0; i < row.getChildCount(); i++) {
            View c = row.getChildAt(i);
            if (c.hasFocus() || c.isFocused()) continue;
            ViewGroup g = (ViewGroup) c;
            paintCard(c, (GradientDrawable) c.getBackground(), (TextView) g.getChildAt(1), (TextView) g.getChildAt(2), false);
        }
    }

    // ------------------------------------------------------------------ 2. widgets

    private void widgets() {
        Ui.useSaved(this);
        page(2, "Add widgets", "Small cards on your home screen. They work offline and never get in the way of the remote.");
        // Two columns of toggles, so all six and the button fit on one screen.
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        int gap = dp(14);
        List<View> order = new ArrayList<>();
        for (int i = 0; i < WidgetText.ALL.size(); i += 2) {
            LinearLayout line = new LinearLayout(this);
            for (int j = i; j < Math.min(i + 2, WidgetText.ALL.size()); j++) {
                final String id = WidgetText.ALL.get(j);
                final int index = j;
                View r = Ui.row(this, WidgetText.title(id), WidgetText.describe(id), picked.contains(id) ? "✓  On" : "Off", v -> {
                    if (picked.contains(id)) picked.remove(id);
                    else picked.add(id);
                    focusIndex = index;
                    show(WIDGETS);
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1);
                if (j > i) lp.leftMargin = gap;
                line.addView(r, lp);
                order.add(r);
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = dp(10);
            grid.addView(line, lp);
        }
        View next = Ui.row(this, only != null ? "Save" : "Continue", picked.isEmpty() ? "No widgets: just your apps."
                : picked.size() + (picked.size() == 1 ? " widget" : " widgets") + " picked. The home screen shows as many as fit.",
                "→", v -> {
                    SharedPreferences p = Apps.prefs(this);
                    // Keep the order of the list, so the home screen always matches it.
                    List<String> ordered = new ArrayList<>();
                    for (String id : WidgetText.ALL) if (picked.contains(id)) ordered.add(id);
                    p.edit().putString(Widgets.LIST, WidgetText.join(ordered)).apply();
                    SettingsActivity.changed(p);
                    if (only != null) finish();
                    else show(DONE);
                });
        order.add(next);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-1, -2);
        np.topMargin = dp(6);
        grid.addView(next, np);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(22);
        col.addView(grid, lp);
        final View f = order.get(Math.min(focusIndex, order.size() - 1));
        f.requestFocus();
        col.post(f::requestFocus);
    }

    // ------------------------------------------------------------------ 3. done

    private void done() {
        Ui.useSaved(this);
        page(3, "You're all set", "Here's how to get around.");
        String[][] tips = {
            {"OK", "opens an app. Hold OK (or press Menu) to move or remove it."},
            {"Add app", "puts any installed app on your home screen."},
            {"✦ QuietTV", "changes the look, the widgets and everything else, any time."},
            {"Original home", "opens your TV's own home screen once. Press Home to come back."},
        };
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        for (String[] tip : tips) {
            LinearLayout r = new LinearLayout(this);
            r.setGravity(Gravity.CENTER_VERTICAL);
            TextView key = Ui.text(this, tip[0], 15, Ui.ACCENT);
            key.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            r.addView(key, new LinearLayout.LayoutParams(dp(150), -2));
            r.addView(Ui.text(this, tip[1], 15, Ui.TEXT), new LinearLayout.LayoutParams(0, -2, 1));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = dp(14);
            list.addView(r, lp);
        }
        View open = Ui.row(this, "Open my home screen", null, "→", v -> finish());
        LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(-1, -2);
        op.topMargin = dp(14);
        list.addView(open, op);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(720), -2);
        lp.topMargin = dp(26);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        col.addView(list, lp);
        open.requestFocus();
        col.post(open::requestFocus);
    }

    // ------------------------------------------------------------------ the page around each step

    private void page(int n, String title, String body) {
        col.removeAllViews();
        scroll.setBackground(Ui.background(this));
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        ImageView logo = new ImageView(this);
        logo.setImageDrawable(Ui.logo(this));
        head.addView(logo, new LinearLayout.LayoutParams(dp(26), dp(26)));
        stepText = Ui.text(this, only != null ? "QuietTV" : "QuietTV setup  ·  Step " + n + " of 3", 13, Ui.ACCENT);
        stepText.setLetterSpacing(0.06f);
        stepText.setPadding(dp(12), 0, 0, 0);
        head.addView(stepText);
        col.addView(head);
        titleText = Ui.text(this, title, 34, Ui.TEXT);
        titleText.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        titleText.setPadding(0, dp(22), 0, 0);
        col.addView(titleText);
        bodyText = Ui.text(this, body, 16, Ui.MUTED);
        bodyText.setLineSpacing(0, 1.2f);
        bodyText.setPadding(0, dp(10), 0, 0);
        col.addView(bodyText, new LinearLayout.LayoutParams(dp(760), -2));
    }

    private int dp(float v) {
        return Ui.dp(this, v);
    }
}
