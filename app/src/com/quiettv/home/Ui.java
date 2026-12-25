package com.quiettv.home;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.TypefaceSpan;
import android.util.TypedValue;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * QuietTV's look in one place: colours, the background, icons and text styles. The colours come from the
 * current {@link Theme}; {@link #use} switches them (each screen calls it before it draws itself).
 */
final class Ui {
    static Theme theme = Theme.get(Theme.QUIET);
    static int TEXT, MUTED, FAINT, ACCENT, CARD, CARD_EDGE, FOCUS_BG, FOCUS_FG, FOCUS_MUTED;

    static {
        use(theme);
    }

    private Ui() {}

    /** Switches every colour to this theme's. */
    static void use(Theme t) {
        theme = t;
        TEXT = t.text;
        MUTED = t.muted;
        FAINT = t.faint;
        ACCENT = t.accent;
        CARD = t.card;
        CARD_EDGE = t.cardEdge;
        FOCUS_BG = t.focusBg;
        FOCUS_FG = t.focusFg;
        FOCUS_MUTED = t.focusMuted;
    }

    /** The saved theme, switched to. */
    static Theme useSaved(Context c) {
        Theme t = Theme.get(Apps.prefs(c).getString(SettingsActivity.THEME, Theme.QUIET));
        use(t);
        return t;
    }

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    /** The theme's background: a vertical gradient with two faint glows (high on the left, low on the right). */
    static Drawable background(Context c) {
        return background(c, theme);
    }

    static Drawable background(Context c, Theme t) {
        return background(c, t, t.glowA);
    }

    /** The same, with the first glow in another colour (the Shelf theme tints it to the focused app). */
    static Drawable background(Context c, Theme t, int glowA) {
        GradientDrawable base = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] {t.bgTop, t.bgBottom});
        GradientDrawable a = glow(c, glowA, 0.10f, 0.05f, 560);
        GradientDrawable b = glow(c, t.glowB, 0.92f, 1.05f, 640);
        return new LayerDrawable(new Drawable[] {base, a, b});
    }

    private static GradientDrawable glow(Context c, int color, float x, float y, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        g.setColors(new int[] {color, color & 0x00FFFFFF});
        g.setGradientCenter(x, y);
        g.setGradientRadius(dp(c, radiusDp));
        return g;
    }

    /** The average colour of a picture (an app banner), from an 8 x 8 copy of it. */
    static int average(Drawable d) {
        android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(8, 8, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Rect old = new android.graphics.Rect(d.getBounds());
        d.setBounds(0, 0, 8, 8);
        d.draw(new android.graphics.Canvas(b));
        d.setBounds(old);
        long r = 0, g = 0, bl = 0;
        int n = 0;
        for (int y = 0; y < 8; y++)
            for (int x = 0; x < 8; x++) {
                int p = b.getPixel(x, y);
                if ((p >>> 24) < 128) continue;
                r += (p >> 16) & 0xFF;
                g += (p >> 8) & 0xFF;
                bl += p & 0xFF;
                n++;
            }
        b.recycle();
        if (n == 0) return theme.glowA;
        return 0xFF000000 | (int) (r / n) << 16 | (int) (g / n) << 8 | (int) (bl / n);
    }

    /** One of QuietTV's line icons, tinted. */
    static Drawable icon(Context c, int res, int color) {
        Drawable d = c.getDrawable(res).mutate();
        d.setTint(color);
        return d;
    }

    static GradientDrawable card(Context c, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(c, radiusDp));
        if (theme.hero()) {
            // Glass: lighter at the top, like light catching a pane, over the blur the Backdrop draws behind it.
            g.setOrientation(GradientDrawable.Orientation.TOP_BOTTOM);
            g.setColors(new int[] {CARD | 0x10000000, CARD & 0x00FFFFFF | 0x0F000000});
        } else {
            g.setColor(CARD);
        }
        g.setStroke(Math.max(1, dp(c, 1)), CARD_EDGE);
        return g;
    }

    static TextView text(Context c, CharSequence s, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextColor(color);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setIncludeFontPadding(false);
        return t;
    }

    /** A quiet, spaced-out section label like "YOUR APPS". */
    static TextView section(Context c, String s) {
        TextView t = text(c, s.toUpperCase(java.util.Locale.ROOT), 12, MUTED);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setLetterSpacing(0.16f);
        t.setPadding(dp(c, 2), dp(c, 14), 0, dp(c, 12));
        return t;
    }

    /**
     * One focusable settings row: a title and a detail line on the left, a value on the right. Focused, it
     * turns into the theme's focus colours. Used by QuietTV settings and the setup screens.
     */
    static LinearLayout row(Context c, String title, String detail, String value, android.view.View.OnClickListener click) {
        final LinearLayout r = new LinearLayout(c);
        r.setGravity(android.view.Gravity.CENTER_VERTICAL);
        r.setPadding(dp(c, 18), dp(c, 12), dp(c, 18), dp(c, 12));
        r.setFocusable(true);
        final GradientDrawable bg = card(c, theme.radius);
        r.setBackground(bg);
        android.widget.LinearLayout text = new LinearLayout(c);
        text.setOrientation(LinearLayout.VERTICAL);
        final TextView t = text(c, title, 16, TEXT);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        text.addView(t);
        final TextView d = text(c, detail, 12, MUTED);
        d.setPadding(0, dp(c, 4), 0, 0);
        d.setLineSpacing(0, 1.1f);
        if (detail != null && !detail.isEmpty()) text.addView(d);
        r.addView(text, new LinearLayout.LayoutParams(0, -2, 1));
        final TextView v = text(c, value, 15, ACCENT);
        v.setPadding(dp(c, 16), 0, 0, 0);
        r.addView(v);
        r.setOnFocusChangeListener((view, has) -> {
            bg.setColor(has ? FOCUS_BG : CARD);
            bg.setStroke(has ? 0 : Math.max(1, dp(c, 1)), CARD_EDGE);
            t.setTextColor(has ? FOCUS_FG : TEXT);
            d.setTextColor(has ? FOCUS_MUTED : MUTED);
            v.setTextColor(has ? FOCUS_FG : ACCENT);
        });
        if (click != null) r.setOnClickListener(click);
        return r;
    }

    /** The QuietTV logo (its own colours: a teal tile with a white mark, so it shows on every theme). */
    static Drawable logo(Context c) {
        return c.getDrawable(R.drawable.ic_logo);
    }

    /** "QuietTV" with "TV" in the accent color. */
    static CharSequence wordmark() {
        SpannableString s = new SpannableString("QuietTV");
        s.setSpan(new TypefaceSpan("sans-serif-light"), 0, 5, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        s.setSpan(new TypefaceSpan("sans-serif-medium"), 5, 7, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        s.setSpan(new ForegroundColorSpan(ACCENT), 5, 7, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return s;
    }
}
