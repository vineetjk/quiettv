package com.quiettv.home;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

import java.util.ArrayList;
import java.util.List;

/**
 * The Glass theme's background: the focused app's art fills the whole screen, edge to edge, like a poster.
 * Soft shades keep the name (top left), the time (top right) and the dock (bottom) readable.
 *
 * It also draws the frosted glass: inside each glass panel the home screen registers (the dock, the widgets,
 * the time), it draws a blurred, softened copy of the art that's right behind that panel, so the panels
 * look like they bend and soften the picture under them. The blur is cheap: the art is shrunk to a few
 * pixels and stretched back with filtering, which works on every Android version and costs one tiny bitmap.
 * Without art it's the theme's gradient with its two glows.
 */
final class Backdrop extends Drawable {
    private final Theme t;
    private final Bitmap art, blur;
    private final List<float[]> glass = new ArrayList<>(); // {left, top, right, bottom, corner radius}
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Rect src = new Rect();
    private final RectF dst = new RectF();
    private final Path clip = new Path();

    Backdrop(Theme theme, Bitmap art) {
        t = theme;
        this.art = art;
        if (art != null) {
            // Shrink in steps, then grow a little: smoother than stretching a few pixels straight to the screen.
            Bitmap a = Bitmap.createScaledBitmap(art, 48, 27, true);
            Bitmap tiny = Bitmap.createScaledBitmap(a, 16, 9, true);
            blur = Bitmap.createScaledBitmap(tiny, 128, 72, true);
            a.recycle();
            tiny.recycle();
        } else {
            blur = null;
        }
    }

    /** The glass panels, in this drawable's coordinates: {left, top, right, bottom, corner radius} each. */
    void setGlass(List<float[]> panels) {
        glass.clear();
        glass.addAll(panels);
        invalidateSelf();
    }

    @Override public void draw(Canvas c) {
        Rect b = getBounds();
        float w = b.width(), h = b.height();
        p.setShader(new LinearGradient(0, 0, 0, h, t.bgTop, t.bgBottom, Shader.TileMode.CLAMP));
        c.drawRect(b, p);
        p.setShader(null);

        if (art == null) {
            glow(c, w * 0.12f, h * 0.08f, w * 0.5f, t.glowA);
            glow(c, w * 0.9f, h * 1.05f, w * 0.55f, t.glowB);
        } else {
            // The art, full screen.
            dst.set(b);
            cover(art, dst);
            p.setAlpha(255);
            c.drawBitmap(art, src, dst, p);
            // Shades: top left for the name, a little along the top for the time, and the bottom for the dock.
            p.setShader(new RadialGradient(0, 0, w * 0.55f, 0x99000000, 0x00000000, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            p.setShader(new LinearGradient(0, 0, 0, h * 0.18f, 0x4D000000, 0x00000000, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h * 0.18f, p);
            p.setShader(new LinearGradient(0, h * 0.45f, 0, h, 0x00000000, 0xB3000000, Shader.TileMode.CLAMP));
            c.drawRect(0, h * 0.45f, w, h, p);
            p.setShader(null);
        }

        // Frosted glass: what's behind each panel, blurred and a little lighter at the top.
        // (The panel's own tint and edge come from its view, drawn on top.)
        if (blur == null) return;
        for (float[] g : glass) {
            int save = c.save();
            clip.reset();
            clip.addRoundRect(g[0], g[1], g[2], g[3], g[4], g[4], Path.Direction.CW);
            c.clipPath(clip);
            dst.set(b);
            cover(blur, dst);
            c.drawBitmap(blur, src, dst, p);
            c.drawColor(0x47000000); // keeps white text readable on bright art
            c.restoreToCount(save);
        }
    }

    /** Sets src to the centre crop of bm that fills d. */
    private void cover(Bitmap bm, RectF d) {
        float s = Math.max(d.width() / bm.getWidth(), d.height() / bm.getHeight());
        int sw = Math.round(d.width() / s), sh = Math.round(d.height() / s);
        int x = (bm.getWidth() - sw) / 2, y = (bm.getHeight() - sh) / 2;
        src.set(x, y, x + sw, y + sh);
    }

    private void glow(Canvas c, float x, float y, float r, int color) {
        if ((color >>> 24) == 0) return;
        p.setShader(new RadialGradient(x, y, r, color, color & 0x00FFFFFF, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r, p);
        p.setShader(null);
    }

    @Override public void setAlpha(int a) {}

    @Override public void setColorFilter(ColorFilter f) {}

    @Override public int getOpacity() {
        return PixelFormat.OPAQUE;
    }
}
