package com.quiettv.home;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * A look for QuietTV: its colours and its layout. Plain Java (no Android classes), so it can be unit-tested.
 *
 * Three layouts:
 *  GRID   the classic QuietTV home screen: a big clock, then rows of app tiles.
 *  SHELF  a large "top shelf" that previews the focused app, over a dock of rounded app tiles that lift
 *         when focused (in the style of Apple TV's home screen).
 *  HERO   the focused app's art fills the whole screen; the time, the widgets and a dock of big rounded
 *         icons float on frosted glass that blurs the art behind it, and icons lift and tilt as you move
 *         (after the 2025 redesign of Apple TV's home screen).
 */
final class Theme {
    static final String QUIET = "quiet", GLASS = "glass", SHELF = "shelf", MIDNIGHT = "midnight", PAPER = "paper";
    static final int GRID_LAYOUT = 0, SHELF_LAYOUT = 1, HERO_LAYOUT = 2;

    final String id, name, blurb;
    final int layout;
    final int text, muted, faint, accent;          // text colours and the accent
    final int card, cardEdge;                      // a resting card and its hairline border
    final int focusBg, focusFg, focusMuted;        // a focused card: its fill, its text, its second line
    final int bgTop, bgBottom, glowA, glowB;       // the background: a vertical gradient and two soft glows
    final int dot;                                 // Dev mode's dot grid
    final float radius;                            // card corner radius, in dp
    final boolean light;                           // dark text on a light background

    private Theme(String id, String name, String blurb, int layout, int text, int muted, int faint, int accent,
            int card, int cardEdge, int focusBg, int focusFg, int focusMuted, int bgTop, int bgBottom, int glowA,
            int glowB, int dot, float radius, boolean light) {
        this.id = id;
        this.name = name;
        this.blurb = blurb;
        this.layout = layout;
        this.text = text;
        this.muted = muted;
        this.faint = faint;
        this.accent = accent;
        this.card = card;
        this.cardEdge = cardEdge;
        this.focusBg = focusBg;
        this.focusFg = focusFg;
        this.focusMuted = focusMuted;
        this.bgTop = bgTop;
        this.bgBottom = bgBottom;
        this.glowA = glowA;
        this.glowB = glowB;
        this.dot = dot;
        this.radius = radius;
        this.light = light;
    }

    private static final List<Theme> ALL = Collections.unmodifiableList(Arrays.asList(
            new Theme(QUIET, "Quiet", "The classic QuietTV look: deep navy, a big clock and rows of apps.", GRID_LAYOUT,
                    0xFFF2F5FA, 0xA6DCE3EE, 0x5CDCE3EE, 0xFF5EEAD4,
                    0x14FFFFFF, 0x1AFFFFFF, 0xFFF2F5FA, 0xFF0B0F17, 0xFF4B5565,
                    0xFF111827, 0xFF090C13, 0x2E2DD4BF, 0x2A6366F1, 0x14FFFFFF, 14, false),
            new Theme(GLASS, "Glass", "The focused app's art fills the screen, and your apps sit on a frosted-glass dock. "
                    + "A modern take on Apple TV.", HERO_LAYOUT,
                    0xFFFFFFFF, 0xB8FFFFFF, 0x70FFFFFF, 0xFFA5D8FF,
                    0x29FFFFFF, 0x38FFFFFF, 0xFFFFFFFF, 0xFF0D0D12, 0xFF55555F,
                    0xFF1B1C24, 0xFF07070A, 0x408AB4FF, 0x33C084FC, 0x10FFFFFF, 22, false),
            new Theme(SHELF, "Shelf", "A big preview of the focused app on top and a dock of rounded app tiles below, "
                    + "in the style of Apple TV.", SHELF_LAYOUT,
                    0xFFFFFFFF, 0xB3EBEBF5, 0x66EBEBF5, 0xFF64D2FF,
                    0x1FFFFFFF, 0x24FFFFFF, 0xFFFFFFFF, 0xFF111114, 0xFF54545C,
                    0xFF2A2C33, 0xFF0E0F12, 0x3364D2FF, 0x2EBF5AF2, 0x12FFFFFF, 18, false),
            new Theme(MIDNIGHT, "Midnight", "True black with soft amber, made for OLED TVs and dark rooms.", GRID_LAYOUT,
                    0xFFE8E6E3, 0x99E8E6E3, 0x52E8E6E3, 0xFFFBBF24,
                    0x0FFFFFFF, 0x14FFFFFF, 0xFFFBBF24, 0xFF140F00, 0xFF5C4300,
                    0xFF000000, 0xFF000000, 0x14FBBF24, 0x00000000, 0x0FFFFFFF, 12, false),
            new Theme(PAPER, "Paper", "A light, airy look for bright living rooms.", GRID_LAYOUT,
                    0xFF14171F, 0xA614171F, 0x6614171F, 0xFF0F766E,
                    0x0D14171F, 0x1F14171F, 0xFF14171F, 0xFFF7F5F0, 0xFFB9BDC7,
                    0xFFF7F5F0, 0xFFE9E6DE, 0x332DD4BF, 0x26F59E0B, 0x1414171F, 14, true)));

    static List<Theme> all() {
        return ALL;
    }

    /** The theme with this id, or the classic Quiet theme for anything unknown (or null). */
    static Theme get(String id) {
        for (Theme t : ALL) if (t.id.equals(id)) return t;
        return ALL.get(0);
    }

    static boolean valid(String id) {
        for (Theme t : ALL) if (t.id.equals(id)) return true;
        return false;
    }

    boolean shelf() {
        return layout == SHELF_LAYOUT;
    }

    boolean hero() {
        return layout == HERO_LAYOUT;
    }

    /** Shelf and Glass: focused app tiles lift (Glass also tilts and glints, with short animations). */
    boolean lifts() {
        return layout != GRID_LAYOUT;
    }

    // ------------------------------------------------------------------ colour maths (used by the tests)

    /** WCAG contrast ratio of a colour drawn over an opaque background (alpha is blended in first). */
    static double contrast(int fg, int bg) {
        int over = blend(fg, bg);
        double a = luminance(over), b = luminance(bg);
        return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
    }

    /** A colour with alpha, laid over an opaque one. */
    static int blend(int fg, int bg) {
        float a = ((fg >>> 24) & 0xFF) / 255f;
        int r = Math.round(((fg >> 16) & 0xFF) * a + ((bg >> 16) & 0xFF) * (1 - a));
        int g = Math.round(((fg >> 8) & 0xFF) * a + ((bg >> 8) & 0xFF) * (1 - a));
        int b = Math.round((fg & 0xFF) * a + (bg & 0xFF) * (1 - a));
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static double luminance(int c) {
        return 0.2126 * channel((c >> 16) & 0xFF) + 0.7152 * channel((c >> 8) & 0xFF) + 0.0722 * channel(c & 0xFF);
    }

    private static double channel(int v) {
        double s = v / 255.0;
        return s <= 0.03928 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
    }
}
