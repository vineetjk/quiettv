package com.quiettv.home;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * The home screen: a clock, your apps, your inputs, a few shortcuts and the widgets you picked. Nothing else.
 * It draws itself in the chosen {@link Theme}: rows of tiles (Quiet, Midnight, Paper) or a top shelf over a
 * dock (Shelf). The first time it opens, it shows the one-time setup ({@link WelcomeActivity}).
 */
public class HomeActivity extends Activity {
    private static final int COLS = 6;
    private static final int PICK_APP = 1;
    static final String ADD = "shortcut:add", ALL = "shortcut:all", SETTINGS = "shortcut:settings",
            PLAY = "shortcut:play", STOCK = "shortcut:stock", NET = "shortcut:net", QUIET = "shortcut:quiettv";

    private LinearLayout column;
    private ScrollView scroll;
    private DevPanel devPanel;
    private Widgets widgets;
    private Theme theme;
    private boolean welcomeAsked;
    // Shelf theme: the preview of the focused tile, up top.
    private TextView shelfTitle, shelfHint;
    private android.widget.FrameLayout shelfArt;
    private final java.util.Map<String, Integer> glowCache = new java.util.HashMap<>();
    // Glass theme: the current backdrop, the tile it shows, and how tall its sharp art is.
    private Drawable backdrop;
    private String heroKey;
    private final List<View> glassViews = new ArrayList<>();
    private String devProblem;
    private int uiVersion = -1;
    private TextView clock, date, netText, memText;
    private ImageView netIcon, memIcon;
    private boolean chipFocused;
    private boolean dirty = true, resumed;
    private String focusKey;

    private final BroadcastReceiver tick = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            updateClock();
            if (widgets != null) widgets.tick();
        }
    };
    private final BroadcastReceiver packages = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            dirty = true;
            if (resumed) rebuild();
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        applyConfig(getIntent());
        theme = Ui.useSaved(this);

        scroll = new ScrollView(this);
        scroll.setBackground(Ui.background(this));
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipChildren(false);
        column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setClipChildren(false);
        column.setClipToPadding(false);
        column.setPadding(dp(56), dp(30), dp(56), dp(24));
        scroll.addView(column, new ViewGroup.LayoutParams(-1, -2));
        setContentView(scroll);
        // Glass theme: keep the frosted glass lined up with its panels after layout and while scrolling.
        column.getViewTreeObserver().addOnGlobalLayoutListener(this::placeGlass);
        scroll.setOnScrollChangeListener((v, x, y, ox, oy) -> placeGlass());

        IntentFilter pf = new IntentFilter();
        pf.addAction(Intent.ACTION_PACKAGE_ADDED);
        pf.addAction(Intent.ACTION_PACKAGE_REMOVED);
        pf.addAction(Intent.ACTION_PACKAGE_CHANGED);
        pf.addDataScheme("package");
        registerReceiver(packages, pf);
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (applyConfig(i)) dirty = true;
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        Guard.homeShown();
        Apps.prefs(this).edit().putBoolean("on_top", true).apply();
        IntentFilter tf = new IntentFilter(Intent.ACTION_TIME_TICK);
        tf.addAction(Intent.ACTION_TIME_CHANGED);
        tf.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        registerReceiver(tick, tf);
        int v = Apps.prefs(this).getInt(SettingsActivity.UI_VERSION, 0);
        if (v != uiVersion) {
            uiVersion = v;
            dirty = true;
        }
        if (dirty) rebuild();
        updateClock();
        if (widgets != null) widgets.tick();
        maybeFetchContributions();
        maybeWelcome();
    }

    /** The one-time setup: pick a look and widgets. Shown once; the setup marks itself done however it ends. */
    private void maybeWelcome() {
        SharedPreferences p = Apps.prefs(this);
        if (welcomeAsked || p.getBoolean(SettingsActivity.SETUP_DONE, false)) return;
        welcomeAsked = true;
        Intent i = new Intent(this, WelcomeActivity.class);
        // When the look was already picked on the phone or with quiettv.sh, start at the widgets.
        if (p.getBoolean(SettingsActivity.LOOK_CHOSEN, false)) i.putExtra(WelcomeActivity.START, WelcomeActivity.WIDGETS);
        startActivity(i);
    }

    /** Dev mode only: refresh the GitHub graph if it's more than a few hours old. */
    private void maybeFetchContributions() {
        SharedPreferences p = Apps.prefs(this);
        if (!SettingsActivity.devOn(p)) return;
        String user = p.getString(SettingsActivity.GITHUB, "");
        if (!GitHub.due(this, user)) return;
        GitHub.refresh(this, user, cal -> {
            devProblem = cal == null ? "GitHub couldn't be reached" : null;
            if (devPanel != null) showDev();
        });
    }

    private void showDev() {
        SharedPreferences p = Apps.prefs(this);
        String user = p.getString(SettingsActivity.GITHUB, "");
        devPanel.show(user, GitHub.cached(this, user), SettingsActivity.palette(p), devProblem);
    }

    @Override protected void onPause() {
        super.onPause();
        resumed = false;
        // Leaving for an app clears this. When Android closes QuietTV itself (an update, a crash), it stays
        // set, so the guard knows to bring QuietTV back when it restarts.
        if (!isFinishing()) Apps.prefs(this).edit().putBoolean("on_top", false).apply();
        unregisterReceiver(tick);
        View f = getCurrentFocus();
        if (f instanceof Tile) focusKey = ((Tile) f).key;
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        unregisterReceiver(packages);
    }

    @Override public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        // Out of sight: let go of the banner bitmaps. They're redrawn when Home is pressed again.
        if (level >= TRIM_MEMORY_UI_HIDDEN && !resumed && column != null) {
            column.removeAllViews();
            clock = date = netText = memText = null;
            netIcon = memIcon = null;
            widgets = null;
            shelfTitle = shelfHint = null;
            shelfArt = null;
            backdrop = null;
            heroKey = null;
            dirty = true;
        }
    }

    /** Settings sent by the setup script: `am start ... --es apps "a,b,c" --es stamp <time>`. Applied once per stamp. */
    private boolean applyConfig(Intent i) {
        if (i == null || !i.hasExtra("stamp")) return false;
        SharedPreferences p = Apps.prefs(this);
        String stamp = i.getStringExtra("stamp");
        if (stamp == null || stamp.equals(p.getString("stamp", null))) return false;
        SharedPreferences.Editor e = p.edit().putString("stamp", stamp);
        String apps = i.getStringExtra("apps");
        if (apps != null) e.putString("apps", apps.replace("\"", "").replace(" ", ""));
        // Dev mode from `quiettv.sh dev`: --ez dev true|false, --es github <name>, --es palette green|teal
        if (i.hasExtra("dev")) e.putBoolean(SettingsActivity.DEV, i.getBooleanExtra("dev", false));
        String gh = i.getStringExtra("github");
        if (gh != null && (gh.isEmpty() || GitHub.validUser(gh))) e.putString(SettingsActivity.GITHUB, gh);
        String pal = i.getStringExtra("palette");
        if ("green".equals(pal) || "teal".equals(pal)) e.putString(SettingsActivity.PALETTE, pal);
        // The look and widgets, from the phone app or `quiettv.sh theme`: --es theme shelf, --es widgets "month,note"
        String th = i.getStringExtra("theme");
        if (Theme.valid(th)) e.putString(SettingsActivity.THEME, th).putBoolean(SettingsActivity.LOOK_CHOSEN, true);
        String w = i.getStringExtra("widgets");
        // Both picked from the computer or phone: the TV's own setup has nothing left to ask.
        if (w != null) e.putString(Widgets.LIST, WidgetText.join(WidgetText.parse(w))).putBoolean(SettingsActivity.SETUP_DONE, true);
        e.apply();
        return true;
    }

    // ---------------------------------------------------------------- layout

    private void rebuild() {
        dirty = false;
        if (getCurrentFocus() instanceof Tile) focusKey = ((Tile) getCurrentFocus()).key;
        column.removeAllViews();
        theme = Ui.useSaved(this);
        glowCache.clear();
        heroKey = null;
        backdrop = null;
        glassViews.clear();
        final boolean dev = SettingsActivity.devOn(Apps.prefs(this));
        int contentW = getResources().getDisplayMetrics().widthPixels - dp(112);
        int gap = dp(18);
        int w = (contentW - gap * (COLS - 1)) / COLS;
        int h = w * 9 / 16;

        // Dev mode's graph needs the full width, so it always uses the rows layout (in the theme's colours).
        final boolean shelf = theme.shelf() && !dev, hero = theme.hero() && !dev;
        List<Tile> apps = hero ? buildHero(contentW) : shelf ? buildShelf(contentW, w, h) : buildGrid(contentW, w, h, gap, dev);

        if (hero) {
            View space = new View(this);
            column.addView(space, new LinearLayout.LayoutParams(-1, dp(18)));
        } else {
            column.addView(section("Inputs & more", dev));
        }
        List<TvInputInfo> inputs = hdmiInputs();
        final ComponentName stock = Apps.stockHome(this);
        boolean play = Apps.installed(this, "com.android.vending");
        int n = inputs.size() + 3 + (play ? 1 : 0) + (stock != null ? 1 : 0);
        // Shortcuts share one row: narrower tiles when there's room for all of them, scrolling when not.
        int sw = Math.max(dp(104), Math.min(w, (contentW - gap * (n - 1)) / n));
        int sh = hero ? dp(52) : dev || shelf ? dp(58) : Math.max(h * 2 / 3, dp(66));
        List<Tile> more = new ArrayList<>();
        for (TvInputInfo in : inputs) {
            final String id = in.getId();
            Tile t = new Tile(this, "input:" + id, sw, sh, Tile.SHORTCUT, Ui.icon(this, R.drawable.ic_hdmi, Ui.TEXT), inputLabel(in));
            t.setOnClickListener(v -> openInput(id));
            more.add(t);
        }
        more.add(shortcut(SETTINGS, R.drawable.ic_settings, "Settings", sw, sh, v -> startSafely(new Intent(Settings.ACTION_SETTINGS))));
        if (play) more.add(shortcut(PLAY, R.drawable.ic_play, "Play Store", sw, sh, v -> launch("com.android.vending")));
        more.add(shortcut(ALL, R.drawable.ic_apps, "All apps", sw, sh, v -> startActivity(new Intent(this, AppsActivity.class))));
        if (stock != null) more.add(shortcut(STOCK, R.drawable.ic_home, "Original home", sw, sh, v -> openStockHome(stock)));
        more.add(shortcut(QUIET, R.drawable.ic_sparkle, "QuietTV", sw, sh, v -> startActivity(new Intent(this, SettingsActivity.class))));
        if (shelf) for (final Tile t : more) t.setOnFocused(() -> preview(t.key, t.label(), null));
        if (hero) for (final Tile t : more) t.setOnFocused(() -> heroPreview(t.key, t.label(), null));
        addScrollRow(more, gap);

        updateClock();
        restoreFocus(apps);
    }

    /** Quiet, Midnight and Paper: the big clock, your widgets, then rows of app tiles. */
    private List<Tile> buildGrid(int contentW, int w, int h, int gap, boolean dev) {
        column.setPadding(dp(56), dp(dev ? 20 : 30), dp(56), dp(dev ? 16 : 24));
        scroll.setBackground(dev ? devBackground() : Ui.background(this));
        column.addView(header(dev));

        // Dev mode: the GitHub graph sits in its own band above the apps, so tiles never cover it.
        // It takes the widgets' place, so the screen never overflows.
        if (dev) {
            devPanel = new DevPanel(this, contentW);
            LinearLayout.LayoutParams devLp = new LinearLayout.LayoutParams(-1, -2);
            devLp.topMargin = dp(6);
            column.addView(devPanel, devLp);
            showDev();
            widgets = null;
        } else {
            devPanel = null;
            widgets = new Widgets(this, contentW);
            if (widgets.isEmpty()) widgets = null;
            else {
                LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(-1, -2);
                wlp.topMargin = dp(4);
                wlp.bottomMargin = dp(2);
                column.addView(widgets, wlp);
            }
        }

        // "YOUR APPS" on the left, the how-to hint on the right of the same line.
        column.addView(appsHeading(dev));
        List<Tile> apps = appTiles(w, h);
        // Dev mode and widgets keep the apps to one row that scrolls sideways, so the screen never overflows.
        if (dev || widgets != null) addScrollRow(apps, gap);
        else addRows(apps, w, h, gap);
        return apps;
    }

    /**
     * Shelf: a top shelf that previews whatever tile is focused (its banner, big, with a matching glow), your
     * widgets beside it, and a dock of rounded app tiles below that lift when focused.
     */
    private List<Tile> buildShelf(int contentW, int w, int h) {
        int gap = dp(18);
        column.setPadding(dp(56), dp(24), dp(56), dp(20));
        scroll.setBackground(Ui.background(this));
        devPanel = null;
        column.addView(shelfBar());

        int artW = dp(360), artH = artW * 9 / 16;
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.HORIZONTAL);
        hero.setClipChildren(false);
        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        shelfTitle = Ui.text(this, "", 40, Ui.TEXT);
        shelfTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        shelfTitle.setSingleLine(true);
        shelfTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        left.addView(shelfTitle);
        shelfHint = Ui.text(this, "", 15, Ui.MUTED);
        shelfHint.setPadding(dp(2), dp(10), 0, 0);
        left.addView(shelfHint);
        left.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 1));
        int leftW = contentW - artW - dp(36);
        widgets = new Widgets(this, leftW);
        if (widgets != null && widgets.isEmpty()) widgets = null;
        if (widgets != null) left.addView(widgets);
        hero.addView(left, new LinearLayout.LayoutParams(0, artH, 1));

        shelfArt = new android.widget.FrameLayout(this);
        GradientDrawable artBg = new GradientDrawable();
        artBg.setCornerRadius(dp(20));
        artBg.setColor(Ui.CARD);
        shelfArt.setBackground(artBg);
        shelfArt.setClipToOutline(true);
        shelfArt.setElevation(dp(14));
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(artW, artH);
        ap.leftMargin = dp(36);
        hero.addView(shelfArt, ap);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2);
        hp.topMargin = dp(18);
        hp.bottomMargin = dp(18);
        column.addView(hero, hp);

        // No "Your apps" heading here: the shelf above already names the focused app.
        List<Tile> apps = appTiles(w, h);
        for (final Tile t : apps) t.setOnFocused(() -> preview(t.key, t.label(), t.key.contains(":") ? null : t.key));
        addScrollRow(apps, gap);
        Tile first = apps.get(0);
        preview(first.key, first.label(), first.key.contains(":") ? null : first.key);
        return apps;
    }

    /**
     * Glass, after the tvOS redesign: the focused app's art fills the whole screen, its name sits top left,
     * the time sits top right in a glass capsule, your widgets are frosted-glass cards under the name, and
     * your apps are big rounded icons on a frosted-glass dock near the bottom, with the shortcuts below it.
     * The Backdrop draws the blurred art inside every glass panel, so the glass softens what's behind it.
     */
    private List<Tile> buildHero(int contentW) {
        column.setPadding(dp(56), dp(30), dp(56), dp(26));
        devPanel = null;
        backdrop = null;
        glassViews.clear();

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.TOP);
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        shelfTitle = Ui.text(this, "", 44, Ui.TEXT);
        shelfTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        shelfTitle.setSingleLine(true);
        shelfTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        shelfTitle.setShadowLayer(dp(14), 0, dp(2), 0x99000000);
        words.addView(shelfTitle);
        shelfHint = Ui.text(this, "", 15, 0xE6FFFFFF);
        shelfHint.setPadding(dp(2), dp(6), 0, 0);
        shelfHint.setShadowLayer(dp(8), 0, dp(1), 0x99000000);
        words.addView(shelfHint);
        top.addView(words, new LinearLayout.LayoutParams(0, -2, 1));

        // Top right: the date and time in a glass capsule, then the network and memory chip.
        LinearLayout time = new LinearLayout(this);
        time.setGravity(Gravity.CENTER_VERTICAL);
        time.setPadding(dp(16), dp(8), dp(16), dp(8));
        time.setBackground(Ui.card(this, 20));
        date = Ui.text(this, "", 14, Ui.MUTED);
        time.addView(date);
        clock = Ui.text(this, "", 16, Ui.TEXT);
        clock.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        clock.setPadding(dp(10), 0, 0, 0);
        time.addView(clock);
        top.addView(time);
        View chip = statusChip();
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-2, -2);
        cp.leftMargin = dp(12);
        top.addView(chip, cp);
        glassViews.add(time);
        glassViews.add(chip);
        column.addView(top);

        widgets = new Widgets(this, Ui.dp(this, Widgets.MAX_W * 2 + Widgets.GAP));
        if (widgets.isEmpty()) widgets = null;
        else {
            LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(-2, -2);
            wl.topMargin = dp(24);
            column.addView(widgets, wl);
            for (int i = 0; i < widgets.getChildCount(); i++) glassViews.add(widgets.getChildAt(i));
        }
        // Everything below sits at the bottom of the screen; the art shows through the space between.
        column.addView(new View(this), new LinearLayout.LayoutParams(-1, 0, 1));

        // The dock: big rounded icons, six to a screen, on a frosted-glass platter.
        int pad = dp(20), gap = dp(20);
        int iw = (contentW - 2 * pad - gap * 5) / 6, ih = iw * 3 / 5;
        List<Tile> apps = new ArrayList<>();
        for (String pkg : Apps.homeList(this)) {
            Drawable banner = Apps.banner(this, pkg, iw, ih);
            Tile t = banner != null ? new Tile(this, pkg, iw, ih, Tile.BANNER, banner, Apps.label(this, pkg))
                    : new Tile(this, pkg, iw, ih, Tile.APP, Apps.icon(this, pkg, dp(40)), Apps.label(this, pkg));
            t.setOnClickListener(v -> launch(pkg));
            t.setOnLongClickListener(v -> { appMenu(pkg); return true; });
            t.setOnFocused(() -> heroPreview(pkg, t.label(), pkg));
            apps.add(t);
        }
        Tile add = new Tile(this, ADD, iw, ih, Tile.ADD, Ui.icon(this, R.drawable.ic_add, Ui.MUTED), "Add app");
        add.setOnClickListener(v -> pickApp());
        add.setOnFocused(() -> heroPreview(ADD, "Add an app", null));
        apps.add(add);
        LinearLayout dock = new LinearLayout(this);
        dock.setClipChildren(true); // the row of icons stops at the glass's edges...
        dock.setClipToPadding(false);
        dock.setBackground(Ui.card(this, 30));
        // The icons stay inside the glass: clipped at its edges, with room for the focused icon to grow.
        HorizontalScrollView icons = scrollRow(apps, gap);
        int room = Math.round(iw * 0.09f) + dp(4); // ...with room inside for the focused icon to grow and rise
        icons.setPadding(room, room, room, room);
        dock.setPadding(pad - room, pad - room, pad - room, pad - room);
        dock.addView(icons, new LinearLayout.LayoutParams(-1, -2));
        glassViews.add(dock);
        column.addView(dock, new LinearLayout.LayoutParams(-1, -2));

        Tile first = apps.get(0);
        heroPreview(first.key, first.label(), first.key.contains(":") ? null : first.key);
        return apps;
    }

    /** Glass: tells the backdrop where the glass panels are, so it can blur what's behind them. */
    private void placeGlass() {
        if (!(backdrop instanceof Backdrop) || glassViews.isEmpty()) return;
        int[] base = new int[2], at = new int[2];
        scroll.getLocationInWindow(base);
        List<float[]> panels = new ArrayList<>();
        for (View v : glassViews) {
            if (!v.isAttachedToWindow() || v.getWidth() == 0) continue;
            v.getLocationInWindow(at);
            float l = at[0] - base[0], t = at[1] - base[1];
            float radius = v.getBackground() instanceof GradientDrawable
                    ? ((GradientDrawable) v.getBackground()).getCornerRadius() : dp(20);
            panels.add(new float[] {l, t, l + v.getWidth(), t + v.getHeight(), radius});
        }
        ((Backdrop) backdrop).setGlass(panels);
    }

    /**
     * Glass: the focused app's art becomes the full-screen backdrop (cross-faded), and its name goes top left.
     * A shortcut (an input, Settings...) keeps the last app's art behind it, like a poster that stays up.
     */
    private void heroPreview(String key, CharSequence title, String pkg) {
        if (shelfTitle == null || key.equals(heroKey)) return;
        heroKey = key;
        shelfTitle.setText(title);
        shelfHint.setText(pkg != null ? "Press OK to open  ·  Hold OK to move or remove"
                : key.startsWith("input:") ? "Press OK to switch to this input"
                : ADD.equals(key) ? "Put any app on your home screen" : "Press OK to open");
        if (pkg == null && backdrop != null) return;
        Drawable art = pkg == null ? null : Apps.banner(this, pkg, 960, 540);
        android.graphics.Bitmap bm = art instanceof android.graphics.drawable.BitmapDrawable
                ? ((android.graphics.drawable.BitmapDrawable) art).getBitmap() : null;
        Backdrop next = new Backdrop(theme, bm);
        if (backdrop == null) {
            scroll.setBackground(next);
        } else {
            android.graphics.drawable.TransitionDrawable fade =
                    new android.graphics.drawable.TransitionDrawable(new Drawable[] {backdrop, next});
            fade.setCrossFadeEnabled(true);
            scroll.setBackground(fade);
            fade.startTransition(300);
        }
        backdrop = next;
        placeGlass();
    }

    /** Shelf's slim top line: the time and date on the left, the QuietTV logo and status chip on the right. */
    private View shelfBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        clock = Ui.text(this, "", 30, Ui.TEXT);
        clock.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        bar.addView(clock);
        date = Ui.text(this, "", 16, Ui.MUTED);
        date.setPadding(dp(16), dp(4), 0, 0);
        bar.addView(date, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout brand = new LinearLayout(this);
        brand.setGravity(Gravity.CENTER_VERTICAL);
        ImageView logo = new ImageView(this);
        logo.setImageDrawable(Ui.logo(this));
        brand.addView(logo, new LinearLayout.LayoutParams(dp(24), dp(24)));
        TextView word = Ui.text(this, Ui.wordmark(), 18, Ui.TEXT);
        word.setPadding(dp(8), 0, dp(18), 0);
        brand.addView(word);
        bar.addView(brand);
        bar.addView(statusChip());
        return bar;
    }

    /** Shelf: shows the focused tile up top, and tints the background's glow to match its banner. */
    private void preview(String key, CharSequence title, String pkg) {
        if (shelfTitle == null) return;
        shelfTitle.setText(title);
        shelfArt.removeAllViews();
        int artW = shelfArt.getLayoutParams().width, artH = shelfArt.getLayoutParams().height;
        Drawable art = pkg == null ? null : Apps.banner(this, pkg, artW, artH);
        if (art != null) {
            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setImageDrawable(art);
            shelfArt.addView(iv, new android.widget.FrameLayout.LayoutParams(-1, -1));
        } else {
            // No banner: the app's icon (or the shortcut's line icon) in the middle of a soft card.
            ImageView iv = new ImageView(this);
            Drawable icon = pkg != null ? Apps.icon(this, pkg, dp(84)) : shortcutIcon(key);
            iv.setImageDrawable(icon);
            android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(dp(84), dp(84), Gravity.CENTER);
            shelfArt.addView(iv, lp);
        }
        shelfHint.setText(pkg != null ? "Press OK to open  ·  Hold OK to move or remove"
                : key.startsWith("input:") ? "Press OK to switch to this input" : "Press OK to open");
        Integer glow = glowCache.get(key);
        if (glow == null) {
            glow = art != null ? (Ui.average(art) & 0x00FFFFFF) | 0x47000000 : theme.glowA;
            glowCache.put(key, glow);
        }
        scroll.setBackground(Ui.background(this, theme, glow));
    }

    private Drawable shortcutIcon(String key) {
        int res = key.startsWith("input:") ? R.drawable.ic_hdmi : SETTINGS.equals(key) ? R.drawable.ic_settings
                : PLAY.equals(key) ? R.drawable.ic_play : ALL.equals(key) ? R.drawable.ic_apps
                : STOCK.equals(key) ? R.drawable.ic_home : ADD.equals(key) ? R.drawable.ic_add : R.drawable.ic_sparkle;
        return Ui.icon(this, res, Ui.TEXT);
    }

    private Drawable devBackground() {
        return new DotGrid(Ui.background(this), dp(26), 1.2f * getResources().getDisplayMetrics().density, theme.dot);
    }

    private View appsHeading(boolean dev) {
        LinearLayout appsHead = new LinearLayout(this);
        appsHead.setGravity(Gravity.BOTTOM);
        appsHead.addView(section("Your apps", dev), new LinearLayout.LayoutParams(0, -2, 1));
        TextView hint = Ui.text(this, "Hold OK on an app to move or remove it", 12, Ui.FAINT);
        hint.setPadding(0, 0, dp(2), dp(dev ? 8 : 12));
        appsHead.addView(hint);
        return appsHead;
    }

    private List<Tile> appTiles(int w, int h) {
        List<Tile> apps = new ArrayList<>();
        for (String pkg : Apps.homeList(this)) {
            Drawable banner = Apps.banner(this, pkg, w, h);
            Tile t = banner != null ? new Tile(this, pkg, w, h, Tile.BANNER, banner, Apps.label(this, pkg))
                    : new Tile(this, pkg, w, h, Tile.APP, Apps.icon(this, pkg, dp(36)), Apps.label(this, pkg));
            t.setOnClickListener(v -> launch(pkg));
            t.setOnLongClickListener(v -> { appMenu(pkg); return true; });
            apps.add(t);
        }
        Tile add = new Tile(this, ADD, w, h, Tile.ADD, Ui.icon(this, R.drawable.ic_add, Ui.MUTED), "Add app");
        add.setOnClickListener(v -> pickApp());
        apps.add(add);
        return apps;
    }

    private TextView section(String s, boolean dev) {
        TextView t = Ui.section(this, s);
        if (dev) t.setPadding(dp(2), dp(10), 0, dp(8));
        return t;
    }

    /** One row of tiles that scrolls sideways when it doesn't fit, with a soft fade at the edges. */
    private void addScrollRow(List<Tile> tiles, int gap) {
        column.addView(scrollRow(tiles, gap), new LinearLayout.LayoutParams(-1, -2));
    }

    private HorizontalScrollView scrollRow(List<Tile> tiles, int gap) {
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setHorizontalFadingEdgeEnabled(true);
        hs.setFadingEdgeLength(dp(36));
        hs.setClipChildren(false);
        hs.setClipToPadding(false);
        hs.setPadding(0, dp(4), 0, dp(4));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setClipChildren(false);
        row.setClipToPadding(false);
        for (int j = 0; j < tiles.size(); j++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            if (j > 0) lp.leftMargin = gap;
            row.addView(tiles.get(j), lp);
        }
        hs.addView(row);
        return hs;
    }

    private Tile shortcut(String key, int icon, String title, int w, int h, View.OnClickListener l) {
        Tile t = new Tile(this, key, w, h, Tile.SHORTCUT, Ui.icon(this, icon, Ui.TEXT), title);
        t.setOnClickListener(l);
        return t;
    }

    private void addRows(List<Tile> tiles, int w, int h, int gap) {
        for (int i = 0; i < tiles.size(); i += COLS) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setClipChildren(false);
            row.setClipToPadding(false);
            for (int j = i; j < Math.min(i + COLS, tiles.size()); j++) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
                if (j > i) lp.leftMargin = gap;
                row.addView(tiles.get(j), lp);
            }
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
            rp.bottomMargin = dp(4);
            column.addView(row, rp);
        }
    }

    /** The clock on the left; the QuietTV logo and a network/memory chip on the right. */
    private View header(boolean dev) {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.TOP);

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        clock = Ui.text(this, "", dev ? 48 : 66, Ui.TEXT);
        clock.setTypeface(Typeface.create("sans-serif-thin", Typeface.NORMAL));
        date = Ui.text(this, "", 18, Ui.MUTED);
        date.setPadding(dp(4), dp(dev ? 6 : 10), 0, 0);
        left.addView(clock);
        left.addView(date);
        bar.addView(left, new LinearLayout.LayoutParams(0, -2, 1));

        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        right.setGravity(Gravity.END);
        LinearLayout brand = new LinearLayout(this);
        brand.setGravity(Gravity.CENTER_VERTICAL);
        ImageView logo = new ImageView(this);
        logo.setImageDrawable(Ui.logo(this));
        brand.addView(logo, new LinearLayout.LayoutParams(dp(30), dp(30)));
        TextView word = Ui.text(this, Ui.wordmark(), 21, Ui.TEXT);
        word.setPadding(dp(10), 0, dp(2), 0);
        brand.addView(word);
        right.addView(brand);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-2, -2);
        cp.topMargin = dp(16);
        right.addView(statusChip(), cp);
        bar.addView(right);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(8);
        bar.setLayoutParams(lp);
        return bar;
    }

    /** Network and free memory. Focusable: OK opens network settings. */
    private View statusChip() {
        final LinearLayout chip = new LinearLayout(this);
        chip.setGravity(Gravity.CENTER_VERTICAL);
        chip.setPadding(dp(14), dp(8), dp(16), dp(8));
        chip.setFocusable(true);
        final GradientDrawable bg = Ui.card(this, 20);
        chip.setBackground(bg);
        netIcon = new ImageView(this);
        chip.addView(netIcon, new LinearLayout.LayoutParams(dp(18), dp(18)));
        netText = Ui.text(this, "", 14, Ui.TEXT);
        netText.setPadding(dp(8), 0, dp(16), 0);
        chip.addView(netText);
        memIcon = new ImageView(this);
        chip.addView(memIcon, new LinearLayout.LayoutParams(dp(18), dp(18)));
        memText = Ui.text(this, "", 14, Ui.MUTED);
        memText.setPadding(dp(8), 0, 0, 0);
        chip.addView(memText);
        chip.setOnFocusChangeListener((v, has) -> {
            chipFocused = has;
            bg.setColor(has ? Ui.FOCUS_BG : Ui.CARD);
            bg.setStroke(has ? 0 : Math.max(1, dp(1)), Ui.CARD_EDGE);
            updateClock();
        });
        chip.setOnClickListener(v -> startSafely(new Intent(Settings.ACTION_WIFI_SETTINGS)));
        return chip;
    }

    private void restoreFocus(List<Tile> apps) {
        View target = null;
        if (focusKey != null) target = findTile(column, focusKey);
        if (target == null && !apps.isEmpty()) target = apps.get(0);
        if (target != null) target.requestFocus();
    }

    private static View findTile(ViewGroup g, String key) {
        for (int i = 0; i < g.getChildCount(); i++) {
            View v = g.getChildAt(i);
            if (v instanceof Tile && key.equals(((Tile) v).key)) return v;
            if (v instanceof ViewGroup && !(v instanceof Tile)) {
                View f = findTile((ViewGroup) v, key);
                if (f != null) return f;
            }
        }
        return null;
    }

    private void updateClock() {
        if (clock == null) return;
        Date now = new Date();
        clock.setText(DateFormat.getTimeFormat(this).format(now));
        String pattern = DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEdMMMM");
        date.setText(DateFormat.format(pattern, now));
        if (netText == null) return;
        int fg = chipFocused ? Ui.FOCUS_FG : Ui.TEXT, fg2 = chipFocused ? Ui.FOCUS_FG : Ui.MUTED;
        String net = network();
        int res = net.equals("Offline") ? R.drawable.ic_offline
                : net.equals("Ethernet") ? R.drawable.ic_ethernet : R.drawable.ic_wifi;
        netIcon.setImageDrawable(Ui.icon(this, res, fg));
        netText.setText(net);
        netText.setTextColor(fg);
        memIcon.setImageDrawable(Ui.icon(this, R.drawable.ic_memory, fg2));
        memText.setText(freeMemory() + " free");
        memText.setTextColor(fg2);
    }

    private String network() {
        ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        Network n = cm == null ? null : cm.getActiveNetwork();
        NetworkCapabilities nc = n == null ? null : cm.getNetworkCapabilities(n);
        if (nc == null) return "Offline";
        if (nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) return "Ethernet";
        if (nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return "Wi-Fi";
        return "Online";
    }

    private String freeMemory() {
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        ((ActivityManager) getSystemService(ACTIVITY_SERVICE)).getMemoryInfo(mi);
        return (mi.availMem >> 20) + " MB";
    }

    // ---------------------------------------------------------------- actions

    private void launch(String pkg) {
        Intent i = Apps.launchIntent(getPackageManager(), pkg);
        if (i == null || !startSafely(i)) Toast.makeText(this, "Couldn't open " + Apps.label(this, pkg), Toast.LENGTH_SHORT).show();
    }

    private boolean startSafely(Intent i) {
        try {
            startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Opens the TV's own home screen on purpose; Home brings you back here. */
    private void openStockHome(ComponentName stock) {
        Guard.allowStockHome();
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setComponent(stock);
        if (!startSafely(i)) Toast.makeText(this, "Couldn't open the original home screen", Toast.LENGTH_SHORT).show();
    }

    private void pickApp() {
        startActivityForResult(new Intent(this, AppsActivity.class).putExtra(AppsActivity.PICK, true), PICK_APP);
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        if (req != PICK_APP || res != RESULT_OK || data == null) return;
        String pkg = data.getStringExtra(AppsActivity.PICK);
        List<String> list = Apps.homeList(this);
        if (pkg != null && !list.contains(pkg)) {
            list.add(pkg);
            Apps.saveHomeList(this, list);
        }
        focusKey = pkg;
        dirty = true;
    }

    private void appMenu(final String pkg) {
        final List<String> list = Apps.homeList(this);
        final int at = list.indexOf(pkg);
        final List<String> items = new ArrayList<>();
        if (at > 0) items.add("Move left");
        if (at >= 0 && at < list.size() - 1) items.add("Move right");
        items.add("Remove from home");
        items.add("App info");
        if (Apps.userInstalled(this, pkg)) items.add("Uninstall");
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(Apps.label(this, pkg))
                .setItems(items.toArray(new String[0]), (d, which) -> {
                    String choice = items.get(which);
                    if (choice.startsWith("Move")) {
                        Collections.swap(list, at, choice.endsWith("left") ? at - 1 : at + 1);
                        Apps.saveHomeList(this, list);
                        focusKey = pkg;
                        rebuild();
                    } else if (choice.startsWith("Remove")) {
                        list.remove(pkg);
                        Apps.saveHomeList(this, list);
                        focusKey = null;
                        rebuild();
                    } else if (choice.equals("App info")) {
                        startSafely(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg)));
                    } else {
                        startSafely(new Intent(Intent.ACTION_DELETE, Uri.parse("package:" + pkg)));
                    }
                })
                .show();
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        if (k == KeyEvent.KEYCODE_BACK) return true; // this is home: Back has nowhere to go
        if (e.getAction() == KeyEvent.ACTION_DOWN) {
            if (k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT) Tile.lastMove = k;
            else if (k == KeyEvent.KEYCODE_DPAD_UP || k == KeyEvent.KEYCODE_DPAD_DOWN) Tile.lastMove = 0;
        }
        if (k == KeyEvent.KEYCODE_MENU && e.getAction() == KeyEvent.ACTION_UP) {
            View f = getCurrentFocus();
            if (f instanceof Tile && !((Tile) f).key.contains(":")) {
                appMenu(((Tile) f).key);
                return true;
            }
        }
        return super.dispatchKeyEvent(e);
    }

    // ---------------------------------------------------------------- HDMI inputs

    private List<TvInputInfo> hdmiInputs() {
        List<TvInputInfo> out = new ArrayList<>();
        TvInputManager tim = (TvInputManager) getSystemService(TV_INPUT_SERVICE);
        if (tim == null) return out;
        try {
            for (TvInputInfo in : tim.getTvInputList())
                if (in.getType() == TvInputInfo.TYPE_HDMI && in.getParentId() == null && !in.isHidden(this)) out.add(in);
        } catch (RuntimeException ignored) {
        }
        Collections.sort(out, (a, b) -> a.getId().compareTo(b.getId()));
        return out;
    }

    private String inputLabel(TvInputInfo in) {
        CharSequence custom = in.loadCustomLabel(this);
        if (custom != null && custom.length() > 0) return custom.toString();
        CharSequence l = in.loadLabel(this);
        return l != null && l.length() > 0 ? l.toString() : "HDMI";
    }

    private void openInput(String id) {
        Intent view = new Intent(Intent.ACTION_VIEW, TvContract.buildChannelUriForPassthroughInput(id));
        if (!startSafely(view)) Toast.makeText(this, "Couldn't open this input", Toast.LENGTH_SHORT).show();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
