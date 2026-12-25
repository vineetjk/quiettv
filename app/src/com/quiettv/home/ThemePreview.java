package com.quiettv.home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;

/**
 * A small drawing of the home screen in one theme, for the "Pick your TV's look" screen. Made-up tiles in a
 * few colours stand in for your apps; no real app art is used.
 */
final class ThemePreview extends View {
    private static final int[] TILES = {0xFFB4413C, 0xFF2F6FB5, 0xFF3C8D5A, 0xFF7B4BB0, 0xFFC27C2C, 0xFF2C8C93};
    private final Theme t;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    ThemePreview(Context c, Theme theme) {
        super(c);
        t = theme;
        setFocusable(false);
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), u = w / 100f; // u: one hundredth of the width
        float corner = 3 * u;

        // Background: the theme's gradient and its first glow.
        p.setColor(0xFFFFFFFF);
        p.setShader(new LinearGradient(0, 0, 0, h, t.bgTop, t.bgBottom, Shader.TileMode.CLAMP));
        r.set(0, 0, w, h);
        c.drawRoundRect(r, corner * 2, corner * 2, p);
        if ((t.glowA >>> 24) != 0) {
            p.setColor(0xFFFFFFFF);
            p.setShader(new RadialGradient(w * 0.15f, h * 0.1f, w * 0.55f, t.glowA, t.glowA & 0x00FFFFFF, Shader.TileMode.CLAMP));
            c.drawRoundRect(r, corner * 2, corner * 2, p);
        }
        p.setShader(null);

        if (t.hero()) drawHero(c, w, h, u, corner);
        else if (t.shelf()) drawShelf(c, w, h, u, corner);
        else drawGrid(c, w, h, u, corner);
    }

    private void drawGrid(Canvas c, float w, float h, float u, float corner) {
        // The big clock and the date.
        p.setColor(t.text);
        p.setTypeface(Typeface.create("sans-serif-thin", Typeface.NORMAL));
        p.setTextSize(13 * u);
        c.drawText("9:41", 6 * u, 17 * u, p);
        bar(c, 6 * u, 21 * u, 22 * u, 1.6f * u, t.muted);
        // Two rows of app tiles; the first one focused (outlined and a little bigger).
        float tw = 19.5f * u, th = tw * 9 / 16, gap = 3.6f * u, x0 = 6 * u, y0 = 30 * u;
        for (int row = 0; row < 2; row++)
            for (int col = 0; col < 4; col++) {
                float x = x0 + col * (tw + gap), y = y0 + row * (th + gap);
                boolean focused = row == 0 && col == 0;
                float grow = focused ? 0.8f * u : 0;
                r.set(x - grow, y - grow, x + tw + grow, y + th + grow);
                p.setColor(TILES[(row * 4 + col) % TILES.length]);
                c.drawRoundRect(r, corner, corner, p);
                if (focused) {
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(0.9f * u);
                    p.setColor(t.light ? t.text : 0xFFFFFFFF);
                    c.drawRoundRect(r, corner, corner, p);
                    p.setStyle(Paint.Style.FILL);
                }
            }
        // A row of shortcut chips.
        float sy = y0 + 2 * (th + gap) + 2 * u;
        for (int i = 0; i < 5; i++) {
            r.set(x0 + i * 17.6f * u, sy, x0 + i * 17.6f * u + 15 * u, sy + 7 * u);
            p.setColor(t.card);
            c.drawRoundRect(r, corner, corner, p);
            bar(c, r.left + 4 * u, r.centerY() - 0.6f * u, 7 * u, 1.2f * u, t.muted);
        }
        // The accent, as in the logo.
        p.setColor(t.accent);
        c.drawCircle(w - 8 * u, 9 * u, 2 * u, p);
    }

    private void drawShelf(Canvas c, float w, float h, float u, float corner) {
        // Top shelf: the focused app's name and two widgets on the left, its banner big on the right.
        bar(c, 6 * u, 5 * u, 8 * u, 1.4f * u, t.muted);
        p.setColor(t.text);
        p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        p.setTextSize(6.5f * u);
        c.drawText("Movies", 6 * u, 15 * u, p);
        bar(c, 6 * u, 18 * u, 24 * u, 1.3f * u, t.muted);
        for (int i = 0; i < 2; i++) {
            r.set(6 * u + i * 14 * u, 22 * u, 6 * u + i * 14 * u + 12 * u, 29 * u);
            p.setColor(t.card);
            c.drawRoundRect(r, corner, corner, p);
        }
        float aw = 40 * u, ah = aw * 9 / 16, ax = w - 6 * u - aw, ay = 6 * u;
        r.set(ax, ay, ax + aw, ay + ah);
        p.setColor(0xFFFFFFFF); // full alpha, so the gradient isn't faded by the last colour's alpha
        p.setShader(new LinearGradient(ax, ay, ax + aw, ay + ah, TILES[1], TILES[3], Shader.TileMode.CLAMP));
        c.drawRoundRect(r, corner * 1.6f, corner * 1.6f, p);
        p.setShader(null);
        // The dock: rounded tiles, the first one lifted with a soft shadow and a sheen.
        float tw = 14 * u, th = tw * 9 / 16, gap = 3.2f * u, x0 = 6 * u, y0 = 34 * u;
        for (int i = 0; i < 5; i++) {
            float x = x0 + i * (tw + gap), y = y0;
            boolean focused = i == 0;
            float grow = focused ? 1.2f * u : 0, up = focused ? 1.2f * u : 0;
            if (focused) {
                p.setColor(0x66000000);
                r.set(x - grow + 0.6f * u, y - grow - up + 2.2f * u, x + tw + grow + 0.6f * u, y + th + grow - up + 2.2f * u);
                c.drawRoundRect(r, corner * 1.3f, corner * 1.3f, p);
            }
            r.set(x - grow, y - grow - up, x + tw + grow, y + th + grow - up);
            p.setColor(TILES[(i + 1) % TILES.length]);
            c.drawRoundRect(r, corner * 1.3f, corner * 1.3f, p);
            if (focused) {
                p.setColor(0xFFFFFFFF);
                p.setShader(new LinearGradient(0, r.top, 0, r.centerY(), 0x40FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
                c.drawRoundRect(r, corner * 1.3f, corner * 1.3f, p);
                p.setShader(null);
            }
        }
        // Inputs & more.
        float sy = 47 * u;
        for (int i = 0; i < 6; i++) {
            r.set(x0 + i * 12 * u, sy, x0 + i * 12 * u + 10 * u, sy + 4.5f * u);
            p.setColor(t.card);
            c.drawRoundRect(r, corner, corner, p);
        }
    }

    private void drawHero(Canvas c, float w, float h, float u, float corner) {
        // The focused app's art fills the screen, shaded at the top left and along the bottom.
        r.set(0, 0, w, h);
        p.setColor(0xFFFFFFFF);
        p.setShader(new LinearGradient(0, 0, w, h, TILES[4], TILES[0], Shader.TileMode.CLAMP));
        c.drawRoundRect(r, corner * 2, corner * 2, p);
        p.setShader(new RadialGradient(w * 0.72f, h * 0.2f, w * 0.45f, 0x66FFF3D6, 0x00FFF3D6, Shader.TileMode.CLAMP));
        c.drawRoundRect(r, corner * 2, corner * 2, p);
        p.setShader(new RadialGradient(0, 0, w * 0.5f, 0x99000000, 0x00000000, Shader.TileMode.CLAMP));
        c.drawRoundRect(r, corner * 2, corner * 2, p);
        p.setShader(new LinearGradient(0, h * 0.45f, 0, h, 0x00000000, 0xB3000000, Shader.TileMode.CLAMP));
        c.drawRoundRect(r, corner * 2, corner * 2, p);
        p.setShader(null);
        // The name, top left; the time in a glass capsule, top right; a widget under the name.
        p.setColor(t.text);
        p.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        p.setTextSize(7 * u);
        c.drawText("Movies", 6 * u, 12 * u, p);
        bar(c, 6 * u, 14.5f * u, 20 * u, 1.2f * u, 0xCCFFFFFF);
        glass(c, w - 20 * u, 4.5f * u, w - 6 * u, 9 * u, 2.25f * u);
        glass(c, 6 * u, 18 * u, 20 * u, 27 * u, corner);
        // The frosted dock with big rounded icons; the first one lifted and catching the light.
        glass(c, 5 * u, 31 * u, w - 5 * u, 44 * u, 3.5f * u);
        float tw = (w - 10 * u - 4 * u - 5 * 2.4f * u) / 6, th = tw * 3 / 5, x0 = 7 * u, y0 = 37.5f * u - th / 2;
        for (int i = 0; i < 6; i++) {
            float x = x0 + i * (tw + 2.4f * u);
            boolean focused = i == 0;
            float grow = focused ? 0.9f * u : 0;
            r.set(x - grow, y0 - grow - (focused ? 0.6f * u : 0), x + tw + grow, y0 + th + grow - (focused ? 0.6f * u : 0));
            p.setColor(TILES[(i + 1) % TILES.length]);
            c.drawRoundRect(r, corner * 1.2f, corner * 1.2f, p);
            if (focused) {
                p.setColor(0xFFFFFFFF);
                p.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom, 0x55FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
                c.drawRoundRect(r, corner * 1.2f, corner * 1.2f, p);
                p.setShader(null);
            }
        }
        // The shortcuts below the dock.
        for (int i = 0; i < 5; i++) glass(c, 6 * u + i * 13 * u, 47.5f * u, 6 * u + i * 13 * u + 11 * u, 52.5f * u, corner);
    }

    /** A frosted-glass panel: a pale, slightly brighter-at-the-top fill with a fine light edge. */
    private void glass(Canvas c, float l, float tp, float rt, float b, float radius) {
        r.set(l, tp, rt, b);
        p.setColor(0xFFFFFFFF);
        p.setShader(new LinearGradient(0, tp, 0, b, 0x47FFFFFF, 0x1FFFFFFF, Shader.TileMode.CLAMP));
        c.drawRoundRect(r, radius, radius, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1, getWidth() / 400f));
        p.setColor(0x59FFFFFF);
        c.drawRoundRect(r, radius, radius, p);
        p.setStyle(Paint.Style.FILL);
    }

    private void bar(Canvas c, float x, float y, float len, float thick, int color) {
        p.setColor(color);
        r.set(x, y, x + len, y + thick);
        c.drawRoundRect(r, thick / 2, thick / 2, p);
    }
}
