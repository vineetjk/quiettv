package com.quiettv.home;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * One focusable tile. Three looks:
 *  BANNER   an app's TV banner; focus grows it a little, outlines it in white and shows its name below.
 *  APP      an app without a banner: its icon and name on a card.
 *  SHORTCUT a line icon over a label (inputs, Settings...); focus turns the card white with dark text.
 * Nothing animates and nothing moves except the focused tile itself.
 * In the Shelf theme, focused app tiles lift instead: a little bigger, with a soft shadow and a sheen on top.
 * In the Glass theme they also move: a short lift with a tilt toward where you came from, and a glint of
 * light that sweeps across. These are the only animations in QuietTV, and they're about a third of a second.
 */
final class Tile extends LinearLayout {
    static final int BANNER = 0, APP = 1, SHORTCUT = 2, ADD = 3;
    /** The last left/right press (KeyEvent.KEYCODE_DPAD_LEFT or _RIGHT, or 0), for the Glass theme's tilt. */
    static int lastMove;

    final String key; // package name, "input:<id>" or a shortcut name
    private final String title;
    private final int style;
    private final FrameLayout card;
    private final GradientDrawable bg;
    private final GradientDrawable ring;
    private final TextView caption;   // under BANNER tiles, shown on focus
    private TextView label;           // inside SHORTCUT / ADD / APP tiles
    private Drawable glyph;           // the line icon of SHORTCUT / ADD tiles
    private final boolean lift;       // Shelf and Glass themes: app tiles lift on focus
    private final boolean motion;     // Glass theme: ...and move
    private View glint;               // Glass theme: a band of light that sweeps across on focus
    private View sheen;               // ...with a light sheen over the top half
    private Runnable onFocused;

    Tile(Context c, String key, int w, int h, int style, Drawable image, String title) {
        super(c);
        this.key = key;
        this.title = title;
        this.style = style;
        setOrientation(VERTICAL);
        setClipChildren(false);
        setClipToPadding(false);
        setFocusable(true);
        setFocusableInTouchMode(true);
        float radius = Ui.theme.radius - (style == BANNER && !Ui.theme.lifts() ? 2 : 0);
        int r = Ui.dp(c, radius);
        lift = Ui.theme.lifts() && (style == BANNER || style == APP);
        motion = lift && Ui.theme.hero();

        card = new FrameLayout(c);
        bg = Ui.card(c, radius);
        if (style == ADD) bg.setStroke(Ui.dp(c, 1.5f), Ui.FAINT, Ui.dp(c, 6), Ui.dp(c, 5));
        if (style == BANNER) bg.setColor(Ui.theme.light ? 0xFFDCD8CF : 0xFF1B2230);
        card.setBackground(bg);
        card.setClipToOutline(true);
        ring = new GradientDrawable();
        ring.setCornerRadius(r);
        ring.setColor(Color.TRANSPARENT);
        card.setForeground(ring);
        addView(card, new LayoutParams(w, h));

        if (lift) {
            // The shadow follows the rounded card; it shows when the tile lifts.
            card.setElevation(Ui.dp(c, 2));
            sheen = new View(c);
            GradientDrawable shine = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[] {0x33FFFFFF, 0x00FFFFFF});
            sheen.setBackground(shine);
            sheen.setVisibility(INVISIBLE);
            if (motion) {
                card.setCameraDistance(9000 * c.getResources().getDisplayMetrics().density);
                glint = new View(c);
                glint.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                        new int[] {0x00FFFFFF, 0x38FFFFFF, 0x00FFFFFF}));
                glint.setRotation(18);
                glint.setVisibility(INVISIBLE);
            }
        }

        if (style == BANNER) {
            ImageView iv = new ImageView(c);
            iv.setImageDrawable(image);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            card.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        } else {
            LinearLayout inner = new LinearLayout(c);
            inner.setOrientation(VERTICAL);
            inner.setGravity(Gravity.CENTER);
            if (image != null) {
                ImageView iv = new ImageView(c);
                int s = style == APP ? Math.min(h / 2, Ui.dp(c, 36)) : Ui.dp(c, 22);
                if (style != APP) {
                    glyph = image;
                    glyph.setTint(Ui.TEXT);
                }
                iv.setImageDrawable(image);
                inner.addView(iv, new LayoutParams(s, s));
            }
            label = Ui.text(c, title, 13, Ui.TEXT);
            label.setGravity(Gravity.CENTER);
            label.setSingleLine(true);
            label.setEllipsize(TextUtils.TruncateAt.END);
            label.setPadding(Ui.dp(c, 8), Ui.dp(c, image != null ? 8 : 0), Ui.dp(c, 8), 0);
            if (style == ADD) label.setTextColor(Ui.MUTED);
            inner.addView(label, new LayoutParams(-1, -2));
            card.addView(inner, new FrameLayout.LayoutParams(-1, -1));
        }

        caption = Ui.text(c, title, 13, Ui.TEXT);
        caption.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        caption.setGravity(Gravity.CENTER);
        caption.setSingleLine(true);
        caption.setEllipsize(TextUtils.TruncateAt.END);
        caption.setPadding(0, Ui.dp(c, 10), 0, 0);
        // Glass shows the focused app's name big at the top instead, like the tvOS home screen.
        caption.setVisibility(motion ? GONE : style == BANNER || lift ? INVISIBLE : GONE);
        addView(caption, new LayoutParams(w, -2));
        if (sheen != null) card.addView(sheen, new FrameLayout.LayoutParams(-1, h / 2));
        if (glint != null) card.addView(glint, new FrameLayout.LayoutParams(w / 3, h * 2, Gravity.CENTER_VERTICAL));

        setOnFocusChangeListener((v, has) -> showFocus(has));
    }

    String label() {
        return title;
    }

    /** Runs whenever this tile gains focus (the Shelf theme uses it to preview the app up top). */
    void setOnFocused(Runnable r) {
        onFocused = r;
    }

    private void showFocus(boolean has) {
        Context c = getContext();
        if (has && onFocused != null) onFocused.run();
        if (motion) {
            animateLift(has);
            return;
        }
        if (lift) {
            float s = has ? 1.12f : 1f;
            card.setScaleX(s);
            card.setScaleY(s);
            card.setTranslationZ(has ? Ui.dp(c, 18) : 0);
            card.setTranslationY(has ? -Ui.dp(c, 4) : 0);
            sheen.setVisibility(has ? VISIBLE : INVISIBLE);
            caption.setVisibility(has ? VISIBLE : INVISIBLE);
            return;
        }
        float s = has ? (style == BANNER ? 1.08f : 1.05f) : 1f;
        card.setScaleX(s);
        card.setScaleY(s);
        if (style == BANNER) {
            ring.setStroke(has ? Ui.dp(c, 3) : 0, Ui.theme.light ? Ui.TEXT : Color.WHITE);
            caption.setVisibility(has ? VISIBLE : INVISIBLE);
            return;
        }
        // Cards turn white when focused, with dark text and icon, like Google TV's own chips.
        bg.setColor(has ? Ui.FOCUS_BG : Ui.CARD);
        if (style == ADD) {
            if (has) bg.setStroke(0, 0);
            else bg.setStroke(Ui.dp(c, 1.5f), Ui.FAINT, Ui.dp(c, 6), Ui.dp(c, 5));
        } else {
            bg.setStroke(has ? 0 : Math.max(1, Ui.dp(c, 1)), Ui.CARD_EDGE);
        }
        if (label != null) label.setTextColor(has ? Ui.FOCUS_FG : (style == ADD ? Ui.MUTED : Ui.TEXT));
        if (glyph != null) glyph.setTint(has ? Ui.FOCUS_FG : Ui.TEXT);
    }

    /** Glass: lift with a little tilt that settles, and a glint that sweeps across. */
    private void animateLift(boolean has) {
        Context c = getContext();
        card.animate().cancel();
        glint.animate().cancel();
        if (has) {
            float tilt = lastMove == android.view.KeyEvent.KEYCODE_DPAD_RIGHT ? -7
                    : lastMove == android.view.KeyEvent.KEYCODE_DPAD_LEFT ? 7 : 0;
            card.setRotationY(tilt);
            card.animate().scaleX(1.14f).scaleY(1.14f).translationZ(Ui.dp(c, 22)).translationY(-Ui.dp(c, 6))
                    .rotationY(0).setDuration(340).setInterpolator(new android.view.animation.DecelerateInterpolator(2f)).start();
            sheen.setVisibility(VISIBLE);
            int w = card.getLayoutParams().width;
            glint.setTranslationX(-w);
            glint.setVisibility(VISIBLE);
            glint.animate().translationX(w).setStartDelay(120).setDuration(650)
                    .setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator())
                    .withEndAction(() -> glint.setVisibility(INVISIBLE)).start();
        } else {
            card.animate().scaleX(1f).scaleY(1f).translationZ(0).translationY(0).rotationY(0).setDuration(180)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
            sheen.setVisibility(INVISIBLE);
            glint.setVisibility(INVISIBLE);
        }
    }

    /** A tile-sized gap that can't be focused. */
    static View spacer(Context c, int w, int h) {
        View v = new View(c);
        v.setLayoutParams(new LayoutParams(w, h));
        v.setFocusable(false);
        return v;
    }
}
