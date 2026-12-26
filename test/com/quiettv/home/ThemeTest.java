package com.quiettv.home;

import static com.quiettv.home.Tests.check;
import static com.quiettv.home.Tests.same;

import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.Set;

final class ThemeTest {
    static void testIdsAreUniqueAndNamed() {
        Set<String> ids = new HashSet<>();
        for (Theme t : Theme.all()) {
            check(ids.add(t.id), "duplicate theme id " + t.id);
            check(t.id.matches("[a-z]+"), "theme ids are sent over adb, so plain lowercase only: " + t.id);
            check(!t.name.isEmpty() && !t.blurb.isEmpty(), t.id + " needs a name and a blurb");
        }
    }

    static void testUnknownFallsBackToQuiet() {
        same(Theme.QUIET, Theme.get(null).id);
        same(Theme.QUIET, Theme.get("nope").id);
        same(Theme.SHELF, Theme.get("shelf").id);
        check(Theme.valid("paper") && !Theme.valid("Paper") && !Theme.valid(null), "valid()");
    }

    static void testLayouts() {
        for (Theme t : Theme.all()) {
            same(t.id.equals(Theme.SHELF), t.shelf());
            same(t.id.equals(Theme.GLASS), t.hero());
            same(t.shelf() || t.hero(), t.lifts());
        }
        same(Theme.QUIET, Theme.all().get(0).id); // the default stays first
    }

    /** Text must be readable from the sofa: WCAG AA (4.5:1) for text, 3:1 for the quieter second lines. */
    static void testTextIsReadable() {
        for (Theme t : Theme.all()) {
            for (int bg : new int[] {t.bgTop, t.bgBottom}) {
                check(Theme.contrast(t.text, bg) >= 4.5, t.id + ": text on the background");
                check(Theme.contrast(t.muted, bg) >= 3, t.id + ": secondary text on the background");
                int card = Theme.blend(t.card, bg);
                check(Theme.contrast(t.text, card) >= 4.5, t.id + ": text on a card");
                check(Theme.contrast(t.accent, bg) >= 3, t.id + ": the accent on the background");
            }
            check(Theme.contrast(t.focusFg, t.focusBg) >= 4.5, t.id + ": text on a focused card");
            check(Theme.contrast(t.focusMuted, t.focusBg) >= 3, t.id + ": second line on a focused card");
        }
    }

    static void testFocusStandsOut() {
        // A focused card has to look clearly different from a resting one, or you lose track of where you are.
        for (Theme t : Theme.all()) check(Theme.contrast(t.focusBg, t.bgBottom) >= 3, t.id + ": focused card vs background");
    }

    static void testLightFlagMatchesTheBackground() {
        for (Theme t : Theme.all()) same(t.light, Theme.contrast(0xFF000000, t.bgTop) > Theme.contrast(0xFFFFFFFF, t.bgTop));
    }

    /** The phone app has its own copy of the looks (it's a separate app); it must offer the same ones. */
    static void testPhoneAppOffersTheSameLooks() throws Exception {
        Class<?> guide = Class.forName("com.quiettv.setup.Guide");
        String[] ids = (String[]) field(guide, "LOOK_IDS"), names = (String[]) field(guide, "LOOKS"),
                hints = (String[]) field(guide, "LOOK_HINTS");
        same(Theme.all().size(), ids.length);
        for (int i = 0; i < ids.length; i++) {
            Theme t = Theme.all().get(i);
            same(t.id, ids[i]);
            same(t.name, names[i]);
            same(t.blurb, hints[i]);
        }
    }

    static void testContrastMaths() {
        same(21.0, Math.round(Theme.contrast(0xFFFFFFFF, 0xFF000000) * 10) / 10.0);
        same(1.0, Theme.contrast(0xFF777777, 0xFF777777));
        same(0xFF808080, Theme.blend(0x80FFFFFF, 0xFF000000));
        same(0xFF000000, Theme.blend(0x00FFFFFF, 0xFF000000));
    }

    private static Object field(Class<?> c, String name) throws Exception {
        Field f = c.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(null);
    }
}
