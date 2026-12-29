package com.danilo.starkgamehub;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.role.RoleManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.UriPermission;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.DocumentsContract;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.text.Normalizer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * M.A.R.K v17 — personal game library, portrait and landscape.
 * Only the games on screen and a small menu ball in the corner. Installed
 * apps, shortcuts, emulator games (universal catalog in Catalog.java:
 * PSP/PS2/PS1/3DS/NDS/GBA/GBC/GB/SNES/NES/N64/GameCube/Wii/Mega
 * Drive/32X/Master System/Saturn/Dreamcast) and GameHub PC games
 * (official/Lite/GameNative). A GameHub game is added by name only and
 * really opens: in the official app, the automatic opening (M.A.R.K's own
 * accessibility service) goes to the home screen and taps the shortcut
 * GameHub created for the game; opening inside GameHub is only the
 * fallback. v17: optional "Modo console (tela inicial)" (Console mode
 * (home screen)) in the ball — M.A.R.K can become the home screen (the
 * Home button opens the grid) and the same option turns it off, opening
 * the system screen to pick another app; in that mode a GameHub game
 * opens from inside GameHub (its shortcut is not on M.A.R.K's grid),
 * with an on-screen notice. Covers downloaded from the internet
 * (Libretro/Steam), with a folder cover only as a fallback. No ads;
 * internet only when downloading covers or searching Steam for a game.
 */
public class MainActivity extends Activity {

    // Palette: darks and grays, professional and simple.
    private static final int BG = Color.parseColor("#101114");
    private static final int SURFACE = Color.parseColor("#1B1C20");
    private static final int CARD = Color.parseColor("#1E1F24");
    private static final int CARD_BORDER = Color.parseColor("#33353D");
    private static final int ACCENT = Color.parseColor("#C7CCD6"); // silver
    private static final int ACCENT_DARK = Color.parseColor("#111318");
    private static final int TEXT = Color.parseColor("#F3F4F6");
    private static final int MUTED = Color.parseColor("#9CA3AF");
    private static final int STAR = Color.parseColor("#E5E7EB");

    private static final int REQ_PICK_SHORTCUT_ACTIVITY = 101;
    private static final int REQ_CREATE_SHORTCUT = 102;
    private static final int REQ_FOLDER = 103;
    private static final int REQ_COVER = 104;
    private static final int REQ_BACKGROUND = 105;
    private static final int REQ_HOME_ROLE = 106;
    private static final int REQ_HOME_SETTINGS = 107;

    private static final String FILTER_ALL = "Todos";
    private static final String FILTER_FAV = "Favoritos";
    private static final String FILTER_RECENT = "Recentes";

    // Ways to launch a game in an emulator.
    private static final String MODE_VIEW = "view";         // VIEW with data=URI
    private static final String MODE_BOOTPATH = "bootPath"; // MAIN + bootPath extra
    private static final String MODE_GAMEPATH = "gamePath"; // VIEW + GamePath extra
    private static final String MODE_PPSSPP = "ppsspp";     // VIEW + PPSSPP Args
    private static final String MODE_OPEN = "open";         // just open the app
    private static final String MODE_EXPLUS = Catalog.MODE_EXPLUS;
    private static final String MODE_DOLPHIN = Catalog.MODE_DOLPHIN;
    private static final String MODE_RETROARCH = Catalog.MODE_RETROARCH;
    private static final String MODE_VITA3K = Catalog.MODE_VITA3K;
    private static final String MODE_SWITCH = Catalog.MODE_SWITCH;

    /** A recognized emulator (known, heuristic or manual). */
    private static class Emu {
        String pkg;
        String label;
        String system;
        String mode;
        String[] activities = new String[0];
        String core = ""; // RetroArch core (retroarch mode)
        boolean manual = false;
        int priority = 100; // lower = preferred in automatic mode

        Emu(String pkg, String label, String system, String mode, int priority,
            String... activities) {
            this.pkg = pkg;
            this.label = label;
            this.system = system;
            this.mode = mode;
            this.priority = priority;
            this.activities = activities;
        }
    }

    /** Known emulators, in automatic-mode preference order. */
    private static List<Emu> knownEmulators() {
        List<Emu> list = new ArrayList<Emu>();
        for (Catalog.SysDef def : Catalog.all()) {
            for (Catalog.EmuDef emuDef : def.emulators) {
                list.add(new Emu(emuDef.pkg, emuDef.label, def.id,
                        emuDef.mode, emuDef.priority, emuDef.activities));
            }
            if (def.retroCore != null) {
                for (int i = 0; i < Catalog.RETROARCH_PKGS.length; i++) {
                    Emu emu = new Emu(Catalog.RETROARCH_PKGS[i],
                            Catalog.RETROARCH_LABELS[i] + " (core "
                                    + coreDisplayName(def.retroCore) + ")",
                            def.id, MODE_RETROARCH, 30 + i,
                            "com.retroarch.browser.retroactivity"
                                    + ".RetroActivityFuture");
                    emu.core = def.retroCore;
                    list.add(emu);
                }
            }
        }
        return list;
    }

    /** "pcsx_rearmed_libretro_android.so" -> "pcsx_rearmed". */
    private static String coreDisplayName(String coreFile) {
        String name = coreFile;
        if (name.endsWith("_libretro_android.so")) {
            name = name.substring(0,
                    name.length() - "_libretro_android.so".length());
        } else if (name.endsWith(".so")) {
            name = name.substring(0, name.length() - 3);
        }
        return name;
    }

    private SharedPreferences prefs;
    private PackageManager pm;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    /**
     * Stark Hub opening (v15): runs on every app opening — cold start
     * and reopening from the icon after closing/exiting. It does not run
     * when returning from an external flow M.A.R.K itself opened (game,
     * emulator, cover/folder picker, settings): those flows set
     * expectExternalReturn, consumed on return. A tap fades the
     * animation out gradually; a second tap finishes it.
     */
    private View splashView;
    private Runnable splashDismiss;
    private boolean splashFading = false;
    private boolean splashPendingOnResume = false;
    private boolean expectExternalReturn = false;
    private boolean activityResumed = false;
    // Console mode: 0 none, 1 turning on, 2 turning off (to report the
    // result when coming back from the system screen).
    private int pendingConsoleAction = 0;

    private final List<Item> items = new ArrayList<Item>();
    private final List<AppInfo> installedApps = new ArrayList<AppInfo>();
    private final Map<String, Drawable> iconCache = new HashMap<String, Drawable>();
    private final Map<String, Bitmap> coverCache = new HashMap<String, Bitmap>();

    private String filter = FILTER_ALL;
    private String hubQuery = "";
    private String pickerQuery = "";
    private final Set<String> pickerSelection = new HashSet<String>();
    private boolean onPickerScreen = false;

    private BackgroundView backgroundView;
    private Bitmap backgroundBitmap;
    private GridView hubGrid;
    private int hubColumns = 3;
    private LinearLayout hubSearchBar;
    private EditText hubSearchField;
    private List<Emu> detectedEmus = null;
    private TextView hubEmpty;
    private ListView pickerList;
    private TextView pickerCount;

    // Pending flows (results from system pickers)
    private String pendingCoverItemId = null;
    private String pendingFolderSystem = "AUTO";
    private String pendingManualName = null;
    private boolean scanCancelled = false;
    private int lastScanPs3Count = 0;
    private boolean coverCancelled = false;

    private static class AppInfo {
        String pkg;
        String label;
        String activity;
    }

    private interface AppChosen {
        void onChosen(AppInfo app);
    }

    // ------------------------------------------------------------ life cycle

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        pm = getPackageManager();
        prefs = getSharedPreferences("hub", MODE_PRIVATE);
        loadItems();
        showHub();
        // Cold start from the icon (first time, after closing from
        // recents or exiting with Back): animation always.
        // Cold start from the Home button (console mode, dead process
        // coming back from a game): no animation, straight to the grid.
        if (!isHomeIntent(getIntent())) {
            showSplash();
        }
    }

    /**
     * Reopening from the launcher icon with the task still alive
     * (singleTask): that is "close and open again", so the animation
     * returns — unless we are coming back from a game/external flow
     * that M.A.R.K itself opened, in which case it does not appear.
     */
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent == null || !Intent.ACTION_MAIN.equals(intent.getAction())) {
            return;
        }
        if (intent.hasCategory(Intent.CATEGORY_HOME)) {
            // Home button (console mode), coming back from a game/emulator or
            // already on the grid: returns to the grid root, WITHOUT the
            // opening animation. The ball stays in the corner.
            splashPendingOnResume = false;
            expectExternalReturn = false;
            removeSplashNow();
            goToGridRoot();
            return;
        }
        if (intent.getBooleanExtra("return_from_game", false)) {
            // Return ball (v21): land straight on the grid, no
            // splash and no recents screen.
            splashPendingOnResume = false;
            expectExternalReturn = false;
            removeSplashNow();
            goToGridRoot();
            return;
        }
        if (!intent.hasCategory(Intent.CATEGORY_LAUNCHER)) {
            return;
        }
        if (expectExternalReturn) return;
        if (activityResumed) {
            showSplash();
        } else {
            // onNewIntent arrives before onResume: show it when coming back
            // to the foreground, so the animation does not run hidden.
            splashPendingOnResume = true;
        }
    }

    /** Home-button intent (home screen), not the app icon. */
    private static boolean isHomeIntent(Intent intent) {
        return intent != null
                && Intent.ACTION_MAIN.equals(intent.getAction())
                && intent.hasCategory(Intent.CATEGORY_HOME);
    }

    /** Grid root: closes search/filter/internal screens and goes to the top. */
    private void goToGridRoot() {
        boolean wasPicker = onPickerScreen;
        hubQuery = "";
        if (hubSearchField != null) hubSearchField.setText("");
        if (hubSearchBar != null) hubSearchBar.setVisibility(View.GONE);
        hideKeyboard();
        filter = FILTER_ALL;
        if (wasPicker || hubGrid == null) {
            showHub();
        } else {
            refreshHubGrid();
        }
        if (hubGrid != null) hubGrid.setSelection(0);
    }

    /**
     * Every startActivity from here leaves M.A.R.K (game, emulator,
     * settings): mark that the next return is from an external flow,
     * with no opening animation.
     */
    @Override
    public void startActivity(Intent intent) {
        expectExternalReturn = true;
        try {
            super.startActivity(intent);
        } catch (RuntimeException e) {
            expectExternalReturn = false;
            throw e;
        }
    }

    @Override
    public void startActivity(Intent intent, Bundle options) {
        expectExternalReturn = true;
        try {
            super.startActivity(intent, options);
        } catch (RuntimeException e) {
            expectExternalReturn = false;
            throw e;
        }
    }

    /** System pickers (cover, folder, background, shortcut): same. */
    @Override
    public void startActivityForResult(Intent intent, int requestCode) {
        expectExternalReturn = true;
        try {
            super.startActivityForResult(intent, requestCode);
        } catch (RuntimeException e) {
            expectExternalReturn = false;
            throw e;
        }
    }

    @Override
    public void startActivityForResult(Intent intent, int requestCode,
                                       Bundle options) {
        expectExternalReturn = true;
        try {
            super.startActivityForResult(intent, requestCode, options);
        } catch (RuntimeException e) {
            expectExternalReturn = false;
            throw e;
        }
    }

    /**
     * M.A.R.K opening: two diagonal panels open like a door and reveal
     * the Superior Iron Man in black and white with "STARK HUB" at the
     * top. ~3s choreography over the already-built grid (does not delay
     * the library or automation). A tap fades it out gradually; a
     * second tap finishes it at once.
     */
    private void showSplash() {
        ViewGroup content = (ViewGroup) findViewById(android.R.id.content);
        if (content == null) return;
        removeSplashNow();
        Bitmap art = null;
        int artId = getResources().getIdentifier(
                "splash_art", "drawable", getPackageName());
        if (artId != 0) {
            try {
                art = BitmapFactory.decodeResource(getResources(), artId);
            } catch (Exception ignored) {
            }
        }
        SplashView splash = new SplashView(this, art, new Runnable() {
            @Override public void run() { onSplashTapped(); }
        });
        content.addView(splash, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        splashView = splash;

        splashFading = false;
        splashDismiss = new Runnable() {
            // No tap: it ends on its own, also fading out gradually.
            @Override public void run() { fadeSplashOut(600L); }
        };
        mainHandler.postDelayed(splashDismiss, SplashView.TOTAL_MS);
    }

    /** Tap on the opening: fades out gradually; second tap finishes. */
    private void onSplashTapped() {
        if (splashView == null) return;
        if (splashFading) {
            removeSplashNow();
        } else {
            fadeSplashOut(720L);
        }
    }

    /** Smooth fade of the opening, revealing the grid behind it. */
    private void fadeSplashOut(long durationMs) {
        if (splashDismiss != null) {
            mainHandler.removeCallbacks(splashDismiss);
            splashDismiss = null;
        }
        final View splash = splashView;
        if (splash == null || splashFading) return;
        splashFading = true;
        splash.animate().cancel();
        splash.animate().alpha(0f).setDuration(durationMs)
                .setInterpolator(new DecelerateInterpolator())
                .withEndAction(new Runnable() {
                    @Override public void run() {
                        if (splashView == splash) {
                            splashView = null;
                            splashFading = false;
                        }
                        ViewGroup parent = (ViewGroup) splash.getParent();
                        if (parent != null) parent.removeView(splash);
                    }
                }).start();
    }

    /** Removes the opening at once (second tap or new opening). */
    private void removeSplashNow() {
        if (splashDismiss != null) {
            mainHandler.removeCallbacks(splashDismiss);
            splashDismiss = null;
        }
        splashFading = false;
        final View splash = splashView;
        splashView = null;
        if (splash == null) return;
        splash.animate().cancel();
        ViewGroup parent = (ViewGroup) splash.getParent();
        if (parent != null) parent.removeView(splash);
    }

    @Override
    protected void onResume() {
        super.onResume();
        activityResumed = true;
        if (splashPendingOnResume) {
            // Reopened from the icon: opening animation again.
            splashPendingOnResume = false;
            showSplash();
        } else {
            // Came back from a game/emulator/picker/settings (or it is the
            // first display): no animation, and the external return
            // is consumed — closing and opening from the icon shows
            // the opening again.
            expectExternalReturn = false;
        }
        if (backgroundView != null) backgroundView.setPaused(false);
        if (!onPickerScreen && pruneUninstalledApps()) refreshHubGrid();
        // On returning from GameHub: teach result or offer to teach
        // after an automatic opening that did not work.
        mainHandler.postDelayed(new Runnable() {
            @Override public void run() { checkGameHubAutoResults(); }
        }, 450L);
    }

    @Override
    protected void onPause() {
        activityResumed = false;
        if (backgroundView != null) backgroundView.setPaused(true);
        super.onPause();
    }

    @Override
    public void onBackPressed() {
        if (splashView != null) {
            // Back during the opening only skips the animation.
            onSplashTapped();
            return;
        }
        if (onPickerScreen) {
            showHub();
            return;
        }
        if (hubSearchBar != null
                && hubSearchBar.getVisibility() == View.VISIBLE) {
            // Search open: Back closes the search first.
            hubQuery = "";
            if (hubSearchField != null) hubSearchField.setText("");
            hubSearchBar.setVisibility(View.GONE);
            hideKeyboard();
            refreshHubGrid();
            return;
        }
        if (isDefaultHomeApp()) {
            // Console mode: at the grid root Back does not exit to
            // anywhere (home-screen behavior). With a filter
            // active, Back returns to "all games".
            if (!FILTER_ALL.equals(filter)) {
                filter = FILTER_ALL;
                refreshHubGrid();
            }
            return;
        }
        // Normal app: back exits the Hub like any other app.
        super.onBackPressed();
    }

    /** Rotating the phone does not recreate the screen: it only adjusts columns and keeps the place. */
    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (!onPickerScreen && hubGrid != null) {
            int first = hubGrid.getFirstVisiblePosition();
            hubColumns = computeColumns();
            hubGrid.setNumColumns(hubColumns);
            refreshHubGrid();
            hubGrid.setSelection(first);
        }
    }

    /** Columns by width: 3 in portrait, 5–6 in landscape. */
    private int computeColumns() {
        int widthDp = getResources().getConfiguration().screenWidthDp;
        if (widthDp <= 0) {
            widthDp = Math.round(getResources().getDisplayMetrics().widthPixels
                    / getResources().getDisplayMetrics().density);
        }
        int cols = Math.round(widthDp / 118f);
        if (cols < 3) cols = 3;
        if (cols > 6) cols = 6;
        return cols;
    }

    // ------------------------------------------------------------ state / migration

    private void loadItems() {
        items.clear();
        String json = prefs.getString("items_v2", null);
        if (json != null) {
            try {
                JSONArray arr = new JSONArray(json);
                for (int i = 0; i < arr.length(); i++) {
                    items.add(Item.fromJson(arr.getJSONObject(i)));
                }
                removeBiosItems();
                return;
            } catch (Exception ignored) {
                items.clear();
            }
        }
        // v1 migration: selected/favorites/recents become app items.
        Set<String> selected = prefs.getStringSet("selected", new HashSet<String>());
        Set<String> favorites = prefs.getStringSet("favorites", new HashSet<String>());
        Map<String, ?> all = prefs.getAll();
        for (String pkg : selected) {
            Item it = new Item();
            it.type = Item.TYPE_APP;
            it.system = Item.SYS_APP;
            it.pkg = pkg;
            it.name = appLabel(pkg);
            it.favorite = favorites.contains(pkg);
            Object recent = all.get("recent_" + pkg);
            if (recent instanceof Long) it.lastUsed = (Long) recent;
            items.add(it);
        }
        if (!items.isEmpty()) saveItems();
    }

    private void saveItems() {
        JSONArray arr = new JSONArray();
        for (Item it : items) arr.put(it.toJson());
        prefs.edit().putString("items_v2", arr.toString()).apply();
    }

    /** A BIOS file is not a game (e.g. "AetherSX2-BIOS-USA...", scph10000.bin). */
    private static boolean isBiosName(String name) {
        if (name == null) return false;
        String n = name.toLowerCase(Locale.ROOT);
        if (n.matches(".*scph\\d+.*")) return true;
        if (n.contains("dc_boot") || n.contains("dc_flash")
                || n.contains("prod.keys") || n.contains("title.keys")
                || n.contains("bootrom") || n.contains("firmware.bin")
                || n.contains("bios7") || n.contains("bios9")
                || n.contains("gba_bios") || n.contains("nds_bios")
                || n.contains("sega_100") || n.contains("mpr-17933")) {
            return true;
        }
        return n.matches(".*(^|[^a-z])bios([^a-z]|$).*");
    }

    /** Removes BIOS items from the library (does not delete any file on the device). */
    private void removeBiosItems() {
        boolean changed = false;
        for (int i = items.size() - 1; i >= 0; i--) {
            Item it = items.get(i);
            if (Item.TYPE_ROM.equals(it.type)
                    && (isBiosName(it.name) || isBiosName(Uri.decode(it.uri)))) {
                items.remove(i);
                changed = true;
            }
        }
        if (changed) saveItems();
    }

    private Item findItem(String id) {
        for (Item it : items) if (it.id.equals(id)) return it;
        return null;
    }

    /** Uninstalled apps disappear from the library (shortcuts and ROMs stay). */
    private boolean pruneUninstalledApps() {
        boolean changed = false;
        for (int i = items.size() - 1; i >= 0; i--) {
            Item it = items.get(i);
            if (Item.TYPE_APP.equals(it.type) && !isInstalled(it.pkg)) {
                items.remove(i);
                changed = true;
            }
        }
        if (changed) saveItems();
        return changed;
    }

    private boolean isInstalled(String pkg) {
        if (pkg == null || pkg.isEmpty()) return false;
        try {
            pm.getPackageInfo(pkg, 0);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private String appLabel(String pkg) {
        try {
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            CharSequence label = pm.getApplicationLabel(ai);
            return label != null ? label.toString() : pkg;
        } catch (Exception e) {
            return pkg;
        }
    }

    private Drawable appIcon(String pkg) {
        Drawable d = iconCache.get(pkg);
        if (d != null) return d;
        try {
            d = pm.getApplicationIcon(pkg);
        } catch (Exception e) {
            d = pm.getDefaultActivityIcon();
        }
        iconCache.put(pkg, d);
        return d;
    }

    // ------------------------------------------------------------ installed apps

    /**
     * Broad list of launchable apps: MAIN/LAUNCHER + LEANBACK_LAUNCHER +
     * any package with a launch intent (with QUERY_ALL_PACKAGES).
     */
    private void loadInstalledApps() {
        installedApps.clear();
        Map<String, AppInfo> byPkg = new HashMap<String, AppInfo>();

        String[] categories = {Intent.CATEGORY_LAUNCHER, Intent.CATEGORY_LEANBACK_LAUNCHER};
        for (String category : categories) {
            Intent intent = new Intent(Intent.ACTION_MAIN, null);
            intent.addCategory(category);
            List<ResolveInfo> infos;
            try {
                infos = pm.queryIntentActivities(intent, 0);
            } catch (Exception e) {
                infos = Collections.emptyList();
            }
            for (ResolveInfo ri : infos) {
                String pkg = ri.activityInfo.packageName;
                if (pkg.equals(getPackageName()) || byPkg.containsKey(pkg)) continue;
                AppInfo app = new AppInfo();
                app.pkg = pkg;
                app.activity = ri.activityInfo.name;
                CharSequence label = ri.loadLabel(pm);
                app.label = label != null ? label.toString() : pkg;
                byPkg.put(pkg, app);
            }
        }

        try {
            List<ApplicationInfo> all = pm.getInstalledApplications(0);
            for (ApplicationInfo ai : all) {
                String pkg = ai.packageName;
                if (pkg.equals(getPackageName()) || byPkg.containsKey(pkg)) continue;
                Intent launch = pm.getLaunchIntentForPackage(pkg);
                if (launch == null) continue;
                AppInfo app = new AppInfo();
                app.pkg = pkg;
                if (launch.getComponent() != null) {
                    app.activity = launch.getComponent().getClassName();
                }
                CharSequence label = pm.getApplicationLabel(ai);
                app.label = label != null ? label.toString() : pkg;
                byPkg.put(pkg, app);
            }
        } catch (Exception ignored) {
        }

        installedApps.addAll(byPkg.values());
        Collections.sort(installedApps, new Comparator<AppInfo>() {
            @Override
            public int compare(AppInfo a, AppInfo b) {
                return a.label.compareToIgnoreCase(b.label);
            }
        });
    }

    // ------------------------------------------------------------ UI helpers

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable rounded(int fill, int stroke, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp((int) radiusDp));
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }

    private TextView text(String s, float sizeSp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sizeSp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
    }

    /**
     * Dialog content is always scrollable and height-limited to the
     * screen: the AlertDialog buttons stay pinned in the footer, visible
     * in portrait, in landscape and with large fonts. (In v4, message +
     * list in the same dialog pushed the options off screen.)
     */
    private ScrollView scrollableDialog(View content) {
        return scrollableDialog(content, 0);
    }

    private ScrollView scrollableDialog(View content, int minHeightDp) {
        int screenH = getResources().getConfiguration().screenHeightDp;
        int capDp = screenH > 0 ? Math.max(200, Math.min(580, (int) (screenH * 0.72f))) : 520;
        int widthDp = getResources().getConfiguration().screenWidthDp;
        int measureW = dp(widthDp > 0 ? Math.max(240, widthDp - 56) : 320);
        content.measure(
                View.MeasureSpec.makeMeasureSpec(measureW, View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int height = Math.min(dp(capDp), content.getMeasuredHeight());
        if (minHeightDp > 0) height = Math.max(height, Math.min(dp(capDp), dp(minHeightDp)));
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        scroll.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(dp(80), height)));
        return scroll;
    }

    /** Scrollable dialog text (replaces setMessage). */
    private ScrollView dialogMessage(String message) {
        TextView t = text(message, 15, TEXT, false);
        t.setPadding(dp(24), dp(16), dp(24), dp(8));
        return scrollableDialog(t);
    }

    /** Simple button inside a dialog's content. */
    private TextView dialogButton(String label, boolean primary) {
        TextView b = text(label, 15, primary ? ACCENT_DARK : TEXT, true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(16), dp(12), dp(16), dp(12));
        b.setBackground(rounded(primary ? ACCENT : SURFACE,
                primary ? 0 : CARD_BORDER, 22));
        b.setClickable(true);
        b.setFocusable(true);
        return b;
    }

    /** Default vertical dialog form box, already scrollable. */
    private LinearLayout dialogBox() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), dp(8));
        return box;
    }

    private EditText dialogField(String hint, boolean numeric) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(MUTED);
        e.setTextColor(TEXT);
        e.setTextSize(16);
        e.setSingleLine(true);
        if (numeric) e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        e.setPadding(dp(14), dp(11), dp(14), dp(11));
        e.setBackground(rounded(SURFACE, CARD_BORDER, 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(4), 0, dp(8));
        e.setLayoutParams(lp);
        return e;
    }

    private void focusWithKeyboard(final EditText field) {
        field.requestFocus();
        field.postDelayed(new Runnable() {
            @Override public void run() {
                try {
                    InputMethodManager imm = (InputMethodManager)
                            getSystemService(INPUT_METHOD_SERVICE);
                    if (imm != null) {
                        imm.showSoftInput(field, InputMethodManager.SHOW_IMPLICIT);
                    }
                } catch (Exception ignored) {
                }
            }
        }, 180);
    }

    private String greeting() {
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (h >= 5 && h < 12) return "Bom dia, senhor Stark";
        if (h >= 12 && h < 18) return "Boa tarde, senhor Stark";
        return "Boa noite, senhor Stark";
    }

    /** Root with a background skin behind the content. */
    private FrameLayout rootWithBackground() {
        FrameLayout root = new FrameLayout(this);
        backgroundView = new BackgroundView(this);
        String skin = prefs.getString("skin", BackgroundView.SKIN_GRAPHITE);
        if (backgroundBitmap == null) {
            String bgPath = prefs.getString("skin_image", "");
            if (bgPath != null && !bgPath.isEmpty()) {
                backgroundBitmap = BitmapFactory.decodeFile(bgPath);
            }
        }
        backgroundView.setSkin(skin, backgroundBitmap);
        root.addView(backgroundView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return root;
    }

    private EditText searchField(String hint, String initial, final boolean picker) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(MUTED);
        e.setText(initial);
        e.setTextColor(TEXT);
        e.setTextSize(14);
        e.setSingleLine(true);
        e.setPadding(dp(14), dp(10), dp(14), dp(10));
        e.setBackground(rounded(Color.argb(215, 27, 28, 32), CARD_BORDER, 14));
        e.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override
            public void afterTextChanged(Editable s) {
                if (picker) {
                    pickerQuery = s.toString();
                    refreshPickerList();
                } else {
                    hubQuery = s.toString();
                    refreshHubGrid();
                }
            }
        });
        return e;
    }

    // ------------------------------------------------------------ Hub screen

    private void showHub() {
        onPickerScreen = false;
        FrameLayout root = rootWithBackground();

        // Only the games: a grid of covers filling the screen.
        hubGrid = new GridView(this);
        hubColumns = computeColumns();
        hubGrid.setNumColumns(hubColumns);
        hubGrid.setHorizontalSpacing(dp(10));
        hubGrid.setVerticalSpacing(dp(10));
        hubGrid.setPadding(dp(12), dp(12), dp(12), dp(76));
        hubGrid.setClipToPadding(false);
        hubGrid.setSelector(android.R.color.transparent);
        root.addView(hubGrid, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        hubEmpty = text("", 14, MUTED, false);
        hubEmpty.setGravity(Gravity.CENTER);
        hubEmpty.setPadding(dp(28), dp(28), dp(28), dp(28));
        root.addView(hubEmpty, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER));

        // Temporary search (opens from the ball, closes with ×).
        hubSearchBar = new LinearLayout(this);
        hubSearchBar.setOrientation(LinearLayout.HORIZONTAL);
        hubSearchBar.setGravity(Gravity.CENTER_VERTICAL);
        hubSearchBar.setPadding(dp(12), dp(12), dp(12), dp(8));
        hubSearchBar.setBackgroundColor(Color.argb(235, 16, 17, 20));
        hubSearchField = searchField("Buscar jogo…", hubQuery, false);
        hubSearchBar.addView(hubSearchField, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView closeSearch = text("×", 22, MUTED, true);
        closeSearch.setGravity(Gravity.CENTER);
        closeSearch.setPadding(dp(14), dp(6), dp(6), dp(6));
        closeSearch.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hubQuery = "";
                hubSearchField.setText("");
                hubSearchBar.setVisibility(View.GONE);
                hideKeyboard();
                refreshHubGrid();
            }
        });
        hubSearchBar.addView(closeSearch);
        hubSearchBar.setVisibility(hubQuery.isEmpty() ? View.GONE : View.VISIBLE);
        root.addView(hubSearchBar, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP));

        // The ball: small, in the bottom corner, opens the menu with everything.
        TextView ball = text("≡", 20, ACCENT_DARK, true);
        ball.setGravity(Gravity.CENTER);
        ball.setBackground(rounded(ACCENT, 0, 24));
        ball.setElevation(dp(6));
        FrameLayout.LayoutParams ballLp = new FrameLayout.LayoutParams(dp(48), dp(48),
                Gravity.BOTTOM | Gravity.END);
        ballLp.setMargins(0, 0, dp(16), dp(16));
        ball.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showBallMenu(); }
        });
        root.addView(ball, ballLp);

        setContentView(root);
        refreshHubGrid();
    }

    private void hideKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager)
                    getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null && getCurrentFocus() != null) {
                imm.hideSoftInputFromWindow(getCurrentFocus().getWindowToken(), 0);
            }
        } catch (Exception ignored) {
        }
    }

    private void openSearch() {
        if (hubSearchBar == null) return;
        hubSearchBar.setVisibility(View.VISIBLE);
        hubSearchField.requestFocus();
        hubSearchField.setSelection(hubSearchField.getText().length());
        try {
            InputMethodManager imm = (InputMethodManager)
                    getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.showSoftInput(hubSearchField, InputMethodManager.SHOW_IMPLICIT);
            }
        } catch (Exception ignored) {
        }
    }

    /** Ball menu (v12, trimmed): search, show, add, covers,
     *  emulators, automatic opening and settings. Filters, covers and
     *  appearance are grouped in submenus; import shortcut/manual
     *  shortcut are gone (a GameHub game is added by name and opens via
     *  the home-screen shortcut). */
    private void showBallMenu() {
        final boolean consoleOn = isDefaultHomeApp();
        final List<String> labels = new ArrayList<String>();
        final List<Integer> actions = new ArrayList<Integer>();
        labels.add("Buscar"); actions.add(0);
        if (consoleOn) {
            // Console mode: access to phone/settings/all
            // apps without leaving the grid (don't lose the rest of the phone).
            labels.add("Todos os apps"); actions.add(22);
        }
        labels.add("Mostrar: " + filterLabel()); actions.add(1);
        labels.add("Adicionar jogo do GameHub"); actions.add(20);
        labels.add("Adicionar app"); actions.add(5);
        labels.add("Pasta de jogos (ROMs)"); actions.add(8);
        labels.add("Capas\u2026"); actions.add(9);
        labels.add("Emuladores"); actions.add(10);
        labels.add("Abertura automática: " + gameHubAutoStateLabel());
        actions.add(21);
        // Always visible (on or off): it is the way in AND the way out
        // of console mode, so nobody gets trapped like in v4.
        labels.add((consoleOn ? "\u2713 " : "")
                + "Modo console (tela inicial): "
                + (consoleOn ? "ligado" : "desligado"));
        actions.add(23);
        if (GameHubAutoService.isPortableSessionActive(this)) {
            // Visible exit from the active portable session
            // (Mark 24): without it, Home on the grid always
            // comes back here.
            labels.add("Sair do modo console portátil");
            actions.add(24);
        }
        labels.add("Configurações"); actions.add(12);
        new AlertDialog.Builder(this)
                .setTitle("M.A.R.K · " + items.size()
                        + (items.size() == 1 ? " jogo" : " jogos"))
                .setItems(labels.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        switch (actions.get(which)) {
                            case 0: openSearch(); break;
                            case 1: showFilterDialog(); break;
                            case 5: showAppPicker(); break;
                            case 8: showFolderSystemDialog(); break;
                            case 9: showCoversMenu(); break;
                            case 10: showEmulatorsScreen(); break;
                            case 12: showSettingsDialog(); break;
                            case 20: showPcGameMenu(); break;
                            case 21: showGameHubAutoGuide(null); break;
                            case 22: showAllApps(); break;
                            case 23: showConsoleModeDialog(); break;
                            case 24: exitPortableConsoleMode(); break;
                        }
                    }
                })
                .show();
    }

    private String filterLabel() {
        if (FILTER_ALL.equals(filter)) return "todos os jogos";
        if (FILTER_FAV.equals(filter)) return "favoritos";
        if (FILTER_RECENT.equals(filter)) return "recentes";
        if ("Apps".equals(filter)) return "apps";
        if ("Atalhos".equals(filter)) return "atalhos";
        return Catalog.displayName(filter);
    }

    /** Grouped covers: download from the internet or restore the originals. */
    private void showCoversMenu() {
        new AlertDialog.Builder(this)
                .setTitle("Capas")
                .setItems(new String[]{"Baixar capas da internet",
                        "Restaurar capas originais"},
                        new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                if (which == 0) startCoverSearch();
                                else confirmRestoreAllCovers();
                            }
                        })
                .show();
    }

    /**
     * Dynamic filter: only the systems actually in the library appear
     * (in catalog order), plus All/Favorites/Recents and PC/Apps/
     * Shortcuts when they exist.
     */
    private void showFilterDialog() {
        final List<String> values = new ArrayList<String>();
        final List<String> names = new ArrayList<String>();
        values.add(FILTER_ALL); names.add("Todos os jogos");
        values.add(FILTER_FAV); names.add("Favoritos");
        values.add(FILTER_RECENT); names.add("Recentes");
        Set<String> present = new HashSet<String>();
        boolean hasPc = false, hasApps = false, hasShortcuts = false;
        for (Item it : items) {
            if (Item.TYPE_ROM.equals(it.type)) present.add(it.system);
            else if (Item.TYPE_PC.equals(it.type)) hasPc = true;
            else if (Item.TYPE_APP.equals(it.type)) hasApps = true;
            else if (Item.TYPE_SHORTCUT.equals(it.type)
                    || Item.TYPE_HOME_SHORTCUT.equals(it.type)) {
                hasShortcuts = true;
            }
        }
        for (Catalog.SysDef def : Catalog.all()) {
            if (present.contains(def.id)) {
                values.add(def.id);
                names.add(def.display);
            }
        }
        if (present.contains(Item.SYS_GAME)) {
            values.add(Item.SYS_GAME);
            names.add("Sem sistema");
        }
        if (hasPc) { values.add(Item.SYS_PC); names.add("PC"); }
        if (hasApps) { values.add("Apps"); names.add("Apps"); }
        if (hasShortcuts) { values.add("Atalhos"); names.add("Atalhos"); }
        String[] labels = new String[values.size()];
        for (int i = 0; i < values.size(); i++) {
            labels[i] = (values.get(i).equals(filter) ? "\u2713 " : "")
                    + names.get(i);
        }
        new AlertDialog.Builder(this)
                .setTitle("Mostrar")
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        filter = values.get(which);
                        refreshHubGrid();
                    }
                })
                .show();
    }

    private void showSettingsDialog() {
        final boolean showNames = prefs.getBoolean("show_names", true);
        final boolean hideEmus = prefs.getBoolean("hide_emulators", false);
        final boolean consoleOn = isDefaultHomeApp();
        final boolean returnBallOn =
                GameHubAutoService.isReturnBallEnabled(this);
        final boolean portableOn =
                GameHubAutoService.isPortableConsoleEnabled(this);
        final List<String> settingLabels = new ArrayList<String>();
        final List<Integer> settingActions = new ArrayList<Integer>();
        settingLabels.add((showNames ? "\u2713 " : "")
                + "Mostrar nomes dos jogos");
        settingActions.add(0);
        settingLabels.add((hideEmus ? "\u2713 " : "")
                + "Ocultar emuladores da grade");
        settingActions.add(1);
        settingLabels.add((consoleOn ? "\u2713 " : "")
                + "Modo console (tela inicial): "
                + (consoleOn ? "ligado" : "desligado"));
        settingActions.add(2);
        settingLabels.add((returnBallOn ? "\u2713 " : "")
                + "Bolinha de retorno no jogo: "
                + (returnBallOn ? "ligada" : "desligada"));
        settingActions.add(3);
        settingLabels.add((portableOn ? "\u2713 " : "")
                + "Modo console portátil ao abrir jogo: "
                + (portableOn ? "ligado" : "desligado"));
        settingActions.add(4);
        if (GameHubAutoService.isPortableSessionActive(this)) {
            settingLabels.add("Sair do modo console portátil");
            settingActions.add(7);
        }
        settingLabels.add("Skin do fundo");
        settingActions.add(5);
        settingLabels.add("Diagnóstico da abertura");
        settingActions.add(6);
        String[] labels = settingLabels.toArray(new String[0]);
        new AlertDialog.Builder(this)
                .setTitle("Configurações")
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        int action = settingActions.get(which);
                        if (action == 0) {
                            prefs.edit().putBoolean("show_names", !showNames).apply();
                            refreshHubGrid();
                        } else if (action == 1) {
                            prefs.edit().putBoolean("hide_emulators", !hideEmus).apply();
                            refreshHubGrid();
                        } else if (action == 2) {
                            showConsoleModeDialog();
                        } else if (action == 3) {
                            boolean next = !returnBallOn;
                            GameHubAutoService.setReturnBallEnabled(
                                    MainActivity.this, next);
                            toast(next
                                    ? (GameHubAutoService.isRunning()
                                            ? "Bolinha de retorno ligada: "
                                                    + "tocar nela dentro do "
                                                    + "jogo volta ao M.A.R.K; "
                                                    + "segurar esconde."
                                            : "Bolinha de retorno ligada. "
                                                    + "Ela usa o serviço de "
                                                    + "acessibilidade do "
                                                    + "M.A.R.K; ative em "
                                                    + "Abertura automática.")
                                    : "Bolinha de retorno desligada.");
                        } else if (action == 4) {
                            boolean next = !portableOn;
                            GameHubAutoService
                                    .setPortableConsoleEnabled(
                                            MainActivity.this, next);
                            toast(next
                                    ? (GameHubAutoService.isRunning()
                                            ? "Modo console portátil "
                                                    + "ligado: sair do "
                                                    + "jogo volta para "
                                                    + "o M.A.R.K e, já "
                                                    + "na grade, o "
                                                    + "Início também; "
                                                    + "segurar a "
                                                    + "bolinha ou sair "
                                                    + "pelo menu "
                                                    + "desliga na "
                                                    + "sessão."
                                            : "Modo console portátil "
                                                    + "ligado. Ele usa o "
                                                    + "serviço de "
                                                    + "acessibilidade do "
                                                    + "M.A.R.K; ative em "
                                                    + "Abertura "
                                                    + "automática.")
                                    : "Modo console portátil desligado.");
                        } else if (action == 5) {
                            showSkinDialog();
                        } else if (action == 7) {
                            exitPortableConsoleMode();
                        } else {
                            showGameHubDiagnostic();
                        }
                    }
                })
                .show();
    }

    /**
     * Portable-session escape from the menu (Mark 24): disarm at
     * once and go to the real home screen. Without this the user
     * would be trapped coming back to the grid on every Home.
     */
    private void exitPortableConsoleMode() {
        GameHubAutoService.exitPortableConsole(this);
        toast("Modo console portátil desligado nesta sessão.");
        try {
            Intent home = new Intent(Intent.ACTION_MAIN);
            home.addCategory(Intent.CATEGORY_HOME);
            home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(home);
        } catch (Exception ignored) {
        }
    }

    // ------------------------------------------------------------ console mode

    /**
     * Is M.A.R.K really the default home app right now?
     * Real detection in the system (HOME role or HOME intent
     * resolution), never a saved preference — the state shown in the
     * ball is always the real state.
     */
    private boolean isDefaultHomeApp() {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                RoleManager roles = (RoleManager)
                        getSystemService(ROLE_SERVICE);
                if (roles != null
                        && roles.isRoleHeld(RoleManager.ROLE_HOME)) {
                    return true;
                }
            }
        } catch (Exception ignored) {
        }
        try {
            Intent home = new Intent(Intent.ACTION_MAIN);
            home.addCategory(Intent.CATEGORY_HOME);
            ResolveInfo info = pm.resolveActivity(home,
                    PackageManager.MATCH_DEFAULT_ONLY);
            return info != null && info.activityInfo != null
                    && getPackageName().equals(info.activityInfo.packageName);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Turn console mode on/off. Short dialog first, explaining what
     * changes and how to go back; the switch itself is always confirmed
     * by the user on the system screen (the app never becomes the
     * default on its own).
     */
    private void showConsoleModeDialog() {
        if (isDefaultHomeApp()) {
            new AlertDialog.Builder(this)
                    .setTitle("Modo console: ligado")
                    .setView(dialogMessage("O botão Início está abrindo a "
                            + "grade de jogos do M.A.R.K.\n\n"
                            + "Para voltar ao normal, toque em \"Escolher "
                            + "outra tela inicial\" e escolha o app de "
                            + "antes (ex.: One UI Home).\n\n"
                            + "Caminho manual — Samsung: Configurações "
                            + "\u2192 Apps \u2192 Escolher apps padrão "
                            + "\u2192 App da tela inicial. Android puro: "
                            + "Configurações \u2192 Apps \u2192 Apps "
                            + "padrão \u2192 App da tela inicial."))
                    .setPositiveButton("Escolher outra tela inicial",
                            new DialogInterface.OnClickListener() {
                                @Override
                                public void onClick(DialogInterface d, int w) {
                                    pendingConsoleAction = 2;
                                    openDefaultHomeSettings();
                                }
                            })
                    .setNegativeButton("Continuar no console", null)
                    .show();
        } else {
            new AlertDialog.Builder(this)
                    .setTitle("Modo console (tela inicial)")
                    .setView(dialogMessage("Ligando, o botão Início passa "
                            + "a abrir a grade de jogos do M.A.R.K, como "
                            + "um mini console.\n"
                            + "Para voltar, é só abrir a bolinha aqui e "
                            + "desmarcar esta mesma opção.\n\n"
                            + "Nesse modo, jogo do GameHub abre por dentro "
                            + "do GameHub (o atalho dele não fica na grade "
                            + "do M.A.R.K). Todos os apps continuam na "
                            + "bolinha, em \"Todos os apps\"."))
                    .setPositiveButton("Ligar",
                            new DialogInterface.OnClickListener() {
                                @Override
                                public void onClick(DialogInterface d, int w) {
                                    pendingConsoleAction = 1;
                                    requestHomeRole();
                                }
                            })
                    .setNegativeButton("Agora não", null)
                    .show();
        }
    }

    /**
     * Requests the home-screen role through the official flow
     * (RoleManager ROLE_HOME, Android 10+): the system shows the
     * confirmation. If the role is unavailable or the request fails,
     * it falls back to the system's default-apps screen.
     */
    private void requestHomeRole() {
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                RoleManager roles = (RoleManager)
                        getSystemService(ROLE_SERVICE);
                if (roles != null
                        && roles.isRoleAvailable(RoleManager.ROLE_HOME)
                        && !roles.isRoleHeld(RoleManager.ROLE_HOME)) {
                    startActivityForResult(
                            roles.createRequestRoleIntent(
                                    RoleManager.ROLE_HOME),
                            REQ_HOME_ROLE);
                    return;
                }
            } catch (Exception ignored) {
                // No role flow on this device: default-apps screen.
            }
        }
        openDefaultHomeSettings();
    }

    /**
     * Opens the system screen to pick the home app directly (turning
     * console mode off, or turning it on without RoleManager), with
     * graceful fallbacks down to the general Settings.
     */
    private void openDefaultHomeSettings() {
        String[] actions = {
                Settings.ACTION_HOME_SETTINGS,
                Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS,
                Settings.ACTION_SETTINGS
        };
        for (String action : actions) {
            try {
                startActivityForResult(new Intent(action),
                        REQ_HOME_SETTINGS);
                return;
            } catch (Exception ignored) {
                // Try the next screen.
            }
        }
        pendingConsoleAction = 0;
        toast("Abra Configurações \u2192 Apps \u2192 Escolher apps "
                + "padrão \u2192 App da tela inicial.");
    }

    /** Back from the system screen: report the real result. */
    private void onConsoleFlowReturned() {
        int action = pendingConsoleAction;
        pendingConsoleAction = 0;
        if (action == 0) return;
        boolean on = isDefaultHomeApp();
        if (action == 1) {
            toast(on
                    ? "Modo console ligado, senhor Stark. Botão Início "
                            + "abre a grade; para voltar, bolinha \u2192 "
                            + "Modo console."
                    : "Não virou tela inicial. Para tentar de novo: "
                            + "bolinha \u2192 Modo console.");
        } else {
            toast(on
                    ? "Ainda está no modo console. Para sair: bolinha "
                            + "\u2192 Modo console, ou Configurações "
                            + "\u2192 Apps \u2192 Escolher apps padrão "
                            + "\u2192 App da tela inicial."
                    : "Modo console desligado. Tela inicial normal de "
                            + "volta, senhor Stark.");
        }
    }

    /**
     * All installed apps (phone, settings, everything), with search:
     * tapping opens the app. This is the access to the rest of the
     * phone in console mode, besides the grid's Apps filter/search.
     */
    private void showAllApps() {
        showAppChooser("Todos os apps — toque para abrir",
                new AppChosen() {
                    @Override
                    public void onChosen(AppInfo app) {
                        Intent intent = pm.getLaunchIntentForPackage(app.pkg);
                        if (intent == null) {
                            toast("Não consegui abrir " + app.label + ".");
                            return;
                        }
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        try {
                            GameHubAutoService.armReturnBall(
                                    MainActivity.this, app.pkg, app.label);
                            startActivity(intent);
                        } catch (Exception e) {
                            toast("Não consegui abrir " + app.label + ".");
                        }
                    }
                });
    }

    // ------------------------------------------------------------ emulators screen

    private void showEmulatorsScreen() {
        onPickerScreen = true;
        invalidateEmulators();
        FrameLayout root = rootWithBackground();
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(16), dp(16), dp(12));

        content.addView(text("Emuladores", 20, TEXT, true));
        TextView sub = text("Detectados neste celular. Toque num emulador para ele "
                + "virar o padrão do sistema. Segure um jogo na biblioteca para "
                + "trocar o emulador só dele.", 12, MUTED, false);
        sub.setPadding(0, dp(4), 0, dp(12));
        content.addView(sub);

        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        LinearLayout listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(listBox);
        content.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Only systems with a detected emulator or a game in the library;
        // the rest of the catalog comes in via "Adicionar manualmente".
        List<String> systems = new ArrayList<String>();
        for (Catalog.SysDef def : Catalog.all()) {
            boolean relevant = !emulatorsForSystem(def.id).isEmpty();
            if (!relevant) {
                for (Item it : items) {
                    if (Item.TYPE_ROM.equals(it.type)
                            && def.id.equals(it.system)) {
                        relevant = true;
                        break;
                    }
                }
            }
            if (relevant) systems.add(def.id);
        }
        if (systems.isEmpty()) {
            TextView none = text("Nenhum emulador detectado ainda. "
                    + "Adicione um manualmente abaixo, ou escaneie uma "
                    + "pasta de jogos pela bolinha.", 13, MUTED, false);
            none.setPadding(dp(4), dp(4), dp(4), dp(8));
            listBox.addView(none);
        }
        for (final String system : systems) {
            TextView header = text(Catalog.fullName(system), 13, ACCENT, true);
            header.setLetterSpacing(0.15f);
            header.setPadding(0, dp(14), 0, dp(6));
            listBox.addView(header);
            List<Emu> emus = emulatorsForSystem(system);
            String def = prefs.getString("emu_default_" + system, "");
            Emu effective = null;
            for (Emu emu : emus) if (emu.pkg.equals(def)) effective = emu;
            if (effective == null && !emus.isEmpty()) effective = emus.get(0);
            if (emus.isEmpty()) {
                Catalog.SysDef sysDef = Catalog.byId(system);
                TextView none = text("Nenhum detectado. "
                        + (sysDef != null ? sysDef.installHint + ". " : "")
                        + "Ou adicione manualmente abaixo.",
                        13, MUTED, false);
                none.setPadding(dp(4), dp(4), dp(4), dp(8));
                listBox.addView(none);
            }
            for (final Emu emu : emus) {
                final boolean isDefault = effective != null && emu.pkg.equals(effective.pkg);
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(12), dp(10), dp(12), dp(10));
                row.setBackground(rounded(Color.argb(215, 27, 28, 32),
                        isDefault ? ACCENT : CARD_BORDER, 16));
                LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                rowLp.setMargins(0, 0, 0, dp(8));
                row.setLayoutParams(rowLp);

                ImageView icon = new ImageView(this);
                icon.setImageDrawable(appIcon(emu.pkg));
                row.addView(icon, new LinearLayout.LayoutParams(dp(38), dp(38)));

                LinearLayout texts = new LinearLayout(this);
                texts.setOrientation(LinearLayout.VERTICAL);
                texts.setPadding(dp(12), 0, dp(8), 0);
                texts.addView(text(emu.label + (emu.manual ? " (manual)" : ""), 15, TEXT, false));
                texts.addView(text(modeLabel(emu.mode)
                        + (isDefault ? " · padrão" : ""), 11, MUTED, false));
                row.addView(texts, new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                if (isDefault) row.addView(text("✓", 16, ACCENT, true));

                row.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        prefs.edit().putString("emu_default_" + system, emu.pkg).apply();
                        toast(emu.label + " é o emulador padrão de "
                                + Catalog.displayName(system) + ".");
                        showEmulatorsScreen();
                    }
                });
                if (emu.manual) {
                    row.setOnLongClickListener(new View.OnLongClickListener() {
                        @Override
                        public boolean onLongClick(View v) {
                            List<Emu> manuals = manualEmulators();
                            for (int i = manuals.size() - 1; i >= 0; i--) {
                                Emu m = manuals.get(i);
                                if (m.pkg.equals(emu.pkg) && m.system.equals(emu.system)) {
                                    manuals.remove(i);
                                }
                            }
                            saveManualEmulators(manuals);
                            toast(emu.label + " removido dos emuladores manuais.");
                            showEmulatorsScreen();
                            return true;
                        }
                    });
                }
                listBox.addView(row);
            }
        }

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        bottom.setPadding(0, dp(10), 0, 0);
        TextView back = text("Voltar", 14, MUTED, true);
        back.setPadding(dp(14), dp(12), dp(14), dp(12));
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showHub(); }
        });
        bottom.addView(back);
        View spacer = new View(this);
        bottom.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));
        TextView add = text("Adicionar manualmente", 14, ACCENT_DARK, true);
        add.setGravity(Gravity.CENTER);
        add.setPadding(dp(18), dp(12), dp(18), dp(12));
        add.setBackground(rounded(ACCENT, 0, 22));
        add.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { startAddManualEmulator(); }
        });
        bottom.addView(add);
        content.addView(bottom);

        root.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);
    }

    private String modeLabel(String mode) {
        if (MODE_BOOTPATH.equals(mode)) return "Abre o jogo (bootPath)";
        if (MODE_GAMEPATH.equals(mode)) return "Abre o jogo (GamePath)";
        if (MODE_PPSSPP.equals(mode)) return "Abre o jogo (PPSSPP)";
        if (MODE_EXPLUS.equals(mode)) return "Abre o jogo (.emu)";
        if (MODE_DOLPHIN.equals(mode)) return "Abre o jogo (Dolphin)";
        if (MODE_RETROARCH.equals(mode)) return "Abre no RetroArch (core)";
        if (MODE_VITA3K.equals(mode)) return "Abre o jogo (Vita3K, title ID)";
        if (MODE_SWITCH.equals(mode)) return "Abre o jogo (Eden/Switch)";
        if (MODE_OPEN.equals(mode)) return "Só abre o app";
        return "Abre o arquivo do jogo";
    }

    private void startAddManualEmulator() {
        final List<Catalog.SysDef> defs = Catalog.all();
        final String[] systems = new String[defs.size()];
        String[] systemLabels = new String[defs.size()];
        for (int i = 0; i < defs.size(); i++) {
            systems[i] = defs.get(i).id;
            systemLabels[i] = defs.get(i).full;
        }
        new AlertDialog.Builder(this)
                .setTitle("Emulador de qual sistema?")
                .setItems(systemLabels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        final String system = systems[which];
                        showAppChooser("Escolha o app do emulador", new AppChosen() {
                            @Override
                            public void onChosen(final AppInfo app) {
                                final String[] modeLabels = {
                                        "Abrir arquivo do jogo",
                                        "bootPath (AetherSX2/NetherSX2)",
                                        "GamePath (Azahar/Citra)",
                                        "AutoStartFile (Dolphin)",
                                        "RetroArch (core do sistema)",
                                        "Vita3K (title ID)",
                                        "Eden/Switch (arquivo)",
                                        "Só abrir o app"
                                };
                                final String[] modes = {
                                        MODE_VIEW, MODE_BOOTPATH, MODE_GAMEPATH,
                                        MODE_DOLPHIN, MODE_RETROARCH,
                                        MODE_VITA3K, MODE_SWITCH, MODE_OPEN
                                };
                                new AlertDialog.Builder(MainActivity.this)
                                        .setTitle("Como o " + app.label + " abre um jogo?")
                                        .setItems(modeLabels,
                                                new DialogInterface.OnClickListener() {
                                                    @Override
                                                    public void onClick(DialogInterface d, int w) {
                                                        List<Emu> manuals = manualEmulators();
                                                        for (int i = manuals.size() - 1; i >= 0; i--) {
                                                            Emu m = manuals.get(i);
                                                            if (m.pkg.equals(app.pkg)
                                                                    && m.system.equals(system)) {
                                                                manuals.remove(i);
                                                            }
                                                        }
                                                        Emu emu = new Emu(app.pkg, app.label,
                                                                system, modes[w], 5);
                                                        emu.manual = true;
                                                        Catalog.SysDef def =
                                                                Catalog.byId(system);
                                                        if (MODE_RETROARCH.equals(modes[w])
                                                                && def != null
                                                                && def.retroCore != null) {
                                                            emu.core = def.retroCore;
                                                        }
                                                        manuals.add(emu);
                                                        saveManualEmulators(manuals);
                                                        prefs.edit().putString(
                                                                "emu_default_" + system,
                                                                app.pkg).apply();
                                                        toast(app.label + " agora é o emulador de "
                                                                + Catalog.displayName(system)
                                                                + ", senhor Stark.");
                                                        showEmulatorsScreen();
                                                    }
                                                })
                                        .show();
                            }
                        });
                    }
                })
                .show();
    }

    private boolean itemMatchesFilter(Item it) {
        if (FILTER_ALL.equals(filter)) return true;
        if (FILTER_FAV.equals(filter)) return it.favorite;
        if (FILTER_RECENT.equals(filter)) return it.lastUsed > 0;
        if ("Apps".equals(filter)) return Item.TYPE_APP.equals(it.type);
        if ("Atalhos".equals(filter)) {
            return Item.TYPE_SHORTCUT.equals(it.type)
                    || Item.TYPE_HOME_SHORTCUT.equals(it.type);
        }
        return filter.equals(it.system);
    }

    private List<Item> hubItems() {
        List<Item> list = new ArrayList<Item>();
        String q = hubQuery == null ? "" : hubQuery.trim().toLowerCase(Locale.ROOT);
        boolean hideEmus = prefs.getBoolean("hide_emulators", false);
        Set<String> emuPkgs = new HashSet<String>();
        if (hideEmus) {
            for (Emu emu : detectEmulators()) emuPkgs.add(emu.pkg);
        }
        for (Item it : items) {
            if (hideEmus && Item.TYPE_APP.equals(it.type) && emuPkgs.contains(it.pkg)) continue;
            if (!itemMatchesFilter(it)) continue;
            if (!q.isEmpty() && !it.name.toLowerCase(Locale.ROOT).contains(q)
                    && !it.system.toLowerCase(Locale.ROOT).contains(q)
                    && !Catalog.displayName(it.system)
                            .toLowerCase(Locale.ROOT).contains(q)) continue;
            list.add(it);
        }
        if (FILTER_RECENT.equals(filter)) {
            Collections.sort(list, new Comparator<Item>() {
                @Override
                public int compare(Item a, Item b) {
                    return Long.compare(b.lastUsed, a.lastUsed);
                }
            });
        } else {
            Collections.sort(list, new Comparator<Item>() {
                @Override
                public int compare(Item a, Item b) {
                    if (a.favorite != b.favorite) return a.favorite ? -1 : 1;
                    return a.name.compareToIgnoreCase(b.name);
                }
            });
        }
        return list;
    }

    private void refreshHubGrid() {
        if (hubGrid == null || onPickerScreen) return;

        final List<Item> list = hubItems();
        hubGrid.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return list.size(); }
            @Override public Object getItem(int i) { return list.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override
            public View getView(int i, View convert, ViewGroup parent) {
                return hubCard(list.get(i));
            }
        });
        hubGrid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int pos, long id) {
                launchItem(list.get(pos));
            }
        });
        hubGrid.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int pos, long id) {
                showItemOptions(list.get(pos));
                return true;
            }
        });

        if (list.isEmpty()) {
            hubEmpty.setVisibility(View.VISIBLE);
            if (items.isEmpty()) {
                hubEmpty.setText("Sua biblioteca está vazia.\n\nToque na bolinha no canto "
                        + "e adicione um app, um atalho ou uma pasta de jogos.");
            } else if (FILTER_FAV.equals(filter)) {
                hubEmpty.setText("Nenhum favorito ainda.\nSegure um jogo e toque em Favoritar.");
            } else if (FILTER_RECENT.equals(filter)) {
                hubEmpty.setText("Nada jogado pelo Hub ainda.");
            } else {
                hubEmpty.setText("Nada por aqui com esse filtro ou busca.\nToque na bolinha para mudar o filtro.");
            }
        } else {
            hubEmpty.setVisibility(View.GONE);
        }
    }

    private Bitmap coverBitmap(Item it) {
        if (it.coverPath == null || it.coverPath.isEmpty()) return null;
        Bitmap b = coverCache.get(it.coverPath);
        if (b != null) return b;
        b = BitmapFactory.decodeFile(it.coverPath);
        if (b != null) coverCache.put(it.coverPath, b);
        return b;
    }

    private View hubCard(Item it) {
        FrameLayout frame = new FrameLayout(this);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(8), dp(8), dp(8), dp(10));
        card.setBackground(rounded(Color.argb(225, 30, 31, 36), CARD_BORDER, 16));

        FrameLayout coverFrame = new FrameLayout(this);
        coverFrame.setBackground(rounded(Color.parseColor("#24262C"), 0, 12));
        Bitmap cover = coverBitmap(it);
        if (cover != null) {
            ImageView img = new ImageView(this);
            img.setImageBitmap(cover);
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            coverFrame.addView(img, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else if (it.pkg != null && !it.pkg.isEmpty() && isInstalled(it.pkg)) {
            ImageView img = new ImageView(this);
            img.setImageDrawable(appIcon(it.pkg));
            img.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int pad = dp(16);
            img.setPadding(pad, pad, pad, pad);
            coverFrame.addView(img, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            String letter = it.name.isEmpty() ? "?" : it.name.substring(0, 1).toUpperCase(Locale.ROOT);
            TextView t = text(letter, 34, MUTED, true);
            t.setGravity(Gravity.CENTER);
            coverFrame.addView(t, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        // System badge
        TextView badge = text(Catalog.displayName(it.system), 9, ACCENT, true);
        badge.setPadding(dp(6), dp(2), dp(6), dp(2));
        badge.setBackground(rounded(Color.argb(190, 12, 13, 15), 0, 8));
        FrameLayout.LayoutParams badgeLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.START);
        badgeLp.setMargins(dp(6), 0, 0, dp(6));
        coverFrame.addView(badge, badgeLp);

        int widthDp = getResources().getConfiguration().screenWidthDp;
        int colDp = widthDp > 0 ? (widthDp - 24 - (hubColumns - 1) * 10) / hubColumns : 110;
        int coverH = Math.max(dp(96), Math.min(dp(170), dp(Math.round(colDp * 1.18f))));
        card.addView(coverFrame, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, coverH));

        if (!prefs.getBoolean("show_names", true)) {
            frame.addView(card, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            if (it.favorite) {
                TextView star = text("★", 14, STAR, true);
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                        Gravity.TOP | Gravity.END);
                lp.setMargins(0, dp(6), dp(10), 0);
                frame.addView(star, lp);
            }
            return frame;
        }
        TextView name = text(it.name, 12, TEXT, false);
        name.setGravity(Gravity.CENTER);
        name.setMaxLines(2);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setPadding(dp(2), dp(8), dp(2), 0);
        card.addView(name, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        frame.addView(card, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (it.favorite) {
            TextView star = text("★", 14, STAR, true);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP | Gravity.END);
            lp.setMargins(0, dp(6), dp(10), 0);
            frame.addView(star, lp);
        }
        return frame;
    }

    // ------------------------------------------------------------ item options

    private void showItemOptions(final Item it) {
        final List<String> labels = new ArrayList<String>();
        final List<Integer> actions = new ArrayList<Integer>();
        labels.add("Abrir"); actions.add(0);
        labels.add(it.favorite ? "Remover dos favoritos" : "★ Favoritar"); actions.add(1);
        labels.add("Renomear"); actions.add(2);
        labels.add("Trocar capa"); actions.add(3);
        labels.add("Voltar capa original"); actions.add(11);
        if (Item.TYPE_ROM.equals(it.type)) {
            labels.add("Sistema: " + Catalog.displayName(it.system)); actions.add(4);
            labels.add("Emulador: " + emulatorDisplayName(it)); actions.add(5);
        }
        // PC game (v12): only what works and what is needed. Opening
        // via the home-screen shortcut is always on in official GameHub;
        // teaching the shortcut fixes it when it is not found on its own
        // (teaching again replaces the previous one). Launcher, IDs and
        // internal path left the menu — the data is still kept underneath.
        // GameHub Lite/GameNative open directly, no teaching needed.
        if (Item.TYPE_PC.equals(it.type)
                && Item.LAUNCHER_OFFICIAL.equals(resolvePcLauncher(it))) {
            // In console mode the GameHub shortcut is not on the grid:
            // teaching happens inside GameHub.
            labels.add(isDefaultHomeApp()
                    ? "Ensinar abertura no GameHub"
                    : "Ensinar atalho da tela inicial");
            actions.add(13);
        }
        labels.add("Remover do Hub"); actions.add(6);

        new AlertDialog.Builder(this)
                .setTitle(it.name)
                .setItems(labels.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        int action = actions.get(which);
                        if (action == 0) {
                            launchItem(it);
                        } else if (action == 1) {
                            it.favorite = !it.favorite;
                            saveItems();
                            refreshHubGrid();
                        } else if (action == 2) {
                            showRenameDialog(it);
                        } else if (action == 3) {
                            pendingCoverItemId = it.id;
                            pickImage(REQ_COVER);
                        } else if (action == 11) {
                            restoreOriginalCover(it);
                        } else if (action == 4) {
                            showSystemDialog(it, false);
                        } else if (action == 5) {
                            showEmulatorDialog(it);
                        } else if (action == 13) {
                            startTeachHomeShortcut(it);
                        } else if (action == 6) {
                            items.remove(it);
                            saveItems();
                            refreshHubGrid();
                            toast(it.name + " saiu do Hub.");
                        }
                    }
                })
                .show();
    }

    private void showRenameDialog(final Item it) {
        final EditText input = new EditText(this);
        input.setText(it.name);
        input.setSelection(it.name.length());
        input.setSingleLine(true);
        LinearLayout box = dialogBox();
        box.addView(input);
        new AlertDialog.Builder(this)
                .setTitle("Renomear")
                .setView(scrollableDialog(box))
                .setPositiveButton("Salvar", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String name = input.getText().toString().trim();
                        if (!name.isEmpty()) {
                            it.name = name;
                            saveItems();
                            refreshHubGrid();
                        }
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    /** Manual system fix: the whole catalog + "not sure". */
    private void showSystemDialog(final Item it, final boolean launchAfter) {
        final List<Catalog.SysDef> defs = Catalog.all();
        final String[] systems = new String[defs.size() + 1];
        String[] labels = new String[defs.size() + 1];
        for (int i = 0; i < defs.size(); i++) {
            systems[i] = defs.get(i).id;
            labels[i] = (defs.get(i).id.equals(it.system) ? "\u2713 " : "")
                    + defs.get(i).full;
        }
        systems[defs.size()] = Item.SYS_GAME;
        labels[defs.size()] = (Item.SYS_GAME.equals(it.system) ? "\u2713 " : "")
                + "Outro / não sei";
        new AlertDialog.Builder(this)
                .setTitle("Sistema de \"" + it.name + "\"")
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (!systems[which].equals(it.system)) {
                            it.system = systems[which];
                            // The chosen emulator was for the old system:
                            // back to automatic for the new system.
                            it.emulatorPkg = "";
                        }
                        saveItems();
                        refreshHubGrid();
                        if (launchAfter && !Item.SYS_GAME.equals(it.system)) {
                            launchItem(it);
                        }
                    }
                })
                .show();
    }

    // ------------------------------------------------------------ opening items

    private void launchItem(Item it) {
        if (Item.TYPE_ROM.equals(it.type)) {
            launchRom(it);
        } else if (Item.TYPE_PC.equals(it.type)) {
            launchPcGame(it);
        } else if (Item.TYPE_HOME_SHORTCUT.equals(it.type)) {
            launchHomeShortcut(it);
        } else if (Item.TYPE_SHORTCUT.equals(it.type)
                && it.intentUri != null && !it.intentUri.isEmpty()) {
            try {
                Intent intent = Intent.parseUri(it.intentUri, Intent.URI_INTENT_SCHEME);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                String shortcutPkg = intent.getPackage();
                if ((shortcutPkg == null || shortcutPkg.isEmpty())
                        && intent.getComponent() != null) {
                    shortcutPkg = intent.getComponent().getPackageName();
                }
                if (shortcutPkg != null && !shortcutPkg.isEmpty()) {
                    GameHubAutoService.armReturnBall(
                            this, shortcutPkg, it.name);
                }
                startActivity(intent);
                markUsed(it);
            } catch (Exception e) {
                toast("Não consegui abrir \"" + it.name + "\". O atalho pode ter mudado; "
                        + "remova e importe de novo.");
            }
        } else {
            launchApp(it);
        }
    }

    private void launchApp(Item it) {
        Intent intent = null;
        if (it.activity != null && !it.activity.isEmpty()) {
            intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_LAUNCHER);
            intent.setComponent(new ComponentName(it.pkg, it.activity));
        } else {
            intent = pm.getLaunchIntentForPackage(it.pkg);
        }
        if (intent == null) {
            toast("Não consegui abrir \"" + it.name + "\".");
            return;
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            GameHubAutoService.armReturnBall(this, it.pkg, it.name);
            startActivity(intent);
            markUsed(it);
        } catch (Exception e) {
            Intent fallback = pm.getLaunchIntentForPackage(it.pkg);
            if (fallback != null) {
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    GameHubAutoService.armReturnBall(this, it.pkg, it.name);
                    startActivity(fallback);
                    markUsed(it);
                    return;
                } catch (Exception ignored) {
                }
            }
            toast("Não consegui abrir \"" + it.name + "\".");
        }
    }

    private void markUsed(Item it) {
        it.lastUsed = System.currentTimeMillis();
        saveItems();
        if (FILTER_RECENT.equals(filter)) refreshHubGrid();
    }

    // ------------------------------------------------------------ emulators

    /**
     * All recognized and installed emulators: known list + heuristic by
     * name/package + the user's manual ones. Cached per session; call
     * invalidateEmulators() after adding/removing a manual one.
     */
    private List<Emu> detectEmulators() {
        if (detectedEmus != null) return detectedEmus;
        List<Emu> result = new ArrayList<Emu>();
        Set<String> seen = new HashSet<String>(); // system|package

        for (Emu emu : knownEmulators()) {
            if (isInstalled(emu.pkg) && seen.add(emu.system + "|" + emu.pkg)) {
                result.add(emu);
            }
        }

        // Heuristic: any installed app that looks like an emulator.
        try {
            for (ApplicationInfo ai : pm.getInstalledApplications(0)) {
                String pkg = ai.packageName;
                if (pkg.equals(getPackageName())) continue;
                CharSequence labelCs = pm.getApplicationLabel(ai);
                String label = labelCs != null ? labelCs.toString() : pkg;
                String hay = (pkg + " " + label).toLowerCase(Locale.ROOT);
                Emu emu = heuristicEmulator(pkg, label, hay);
                if (emu != null && seen.add(emu.system + "|" + emu.pkg)) result.add(emu);
            }
        } catch (Exception ignored) {
        }

        // The user's manual ones beat the heuristic for the same package/system.
        for (Emu emu : manualEmulators()) {
            if (!isInstalled(emu.pkg)) continue;
            for (int i = result.size() - 1; i >= 0; i--) {
                Emu other = result.get(i);
                if (other.system.equals(emu.system) && other.pkg.equals(emu.pkg)) {
                    result.remove(i);
                }
            }
            result.add(emu);
        }

        Collections.sort(result, new Comparator<Emu>() {
            @Override
            public int compare(Emu a, Emu b) {
                if (a.priority != b.priority) return a.priority - b.priority;
                return a.label.compareToIgnoreCase(b.label);
            }
        });
        detectedEmus = result;
        return result;
    }

    private void invalidateEmulators() {
        detectedEmus = null;
    }

    /** Recognizes an emulator by name/package; null if it does not look like one. */
    private Emu heuristicEmulator(String pkg, String label, String hay) {
        if (hay.contains("retroarch")) return null;
        for (Catalog.SysDef def : Catalog.all()) {
            for (Catalog.Heuristic h : def.heuristics) {
                if (hay.contains(h.keyword)) {
                    return new Emu(pkg, label, def.id, h.mode, 40,
                            h.activities);
                }
            }
        }
        // Generic terms only in the package, so as not to catch just any app.
        String p = pkg.toLowerCase(Locale.ROOT);
        if (p.contains("ps2") && (p.contains("emu") || p.contains("play"))) {
            return new Emu(pkg, label, Item.SYS_PS2, MODE_VIEW, 50);
        }
        if (p.contains("3ds") && p.contains("emu")) {
            return new Emu(pkg, label, Item.SYS_3DS, MODE_GAMEPATH, 50,
                    "org.citra.citra_emu.activities.EmulationActivity");
        }
        return null;
    }

    private List<Emu> manualEmulators() {
        List<Emu> list = new ArrayList<Emu>();
        String json = prefs.getString("manual_emulators", null);
        if (json == null) return list;
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Emu emu = new Emu(o.optString("pkg"), o.optString("label"),
                        o.optString("system"), o.optString("mode", MODE_VIEW), 5);
                emu.manual = true;
                emu.core = o.optString("core", "");
                if (MODE_RETROARCH.equals(emu.mode) && emu.core.isEmpty()) {
                    Catalog.SysDef def = Catalog.byId(emu.system);
                    if (def != null && def.retroCore != null) {
                        emu.core = def.retroCore;
                    }
                }
                if (!emu.pkg.isEmpty()) list.add(emu);
            }
        } catch (Exception ignored) {
        }
        return list;
    }

    private void saveManualEmulators(List<Emu> list) {
        JSONArray arr = new JSONArray();
        for (Emu emu : list) {
            JSONObject o = new JSONObject();
            try {
                o.put("pkg", emu.pkg);
                o.put("label", emu.label);
                o.put("system", emu.system);
                o.put("mode", emu.mode);
                o.put("core", emu.core == null ? "" : emu.core);
            } catch (Exception ignored) {
            }
            arr.put(o);
        }
        prefs.edit().putString("manual_emulators", arr.toString()).apply();
        invalidateEmulators();
    }

    private List<Emu> emulatorsForSystem(String system) {
        List<Emu> list = new ArrayList<Emu>();
        for (Emu emu : detectEmulators()) {
            if (emu.system.equals(system)) list.add(emu);
        }
        return list;
    }

    private Emu findEmulator(String system, String pkg) {
        if (pkg == null || pkg.isEmpty()) return null;
        for (Emu emu : detectEmulators()) {
            if (emu.pkg.equals(pkg) && (system == null || emu.system.equals(system))) {
                return emu;
            }
        }
        return null;
    }

    /**
     * Emulator that opens this game: the one chosen for the game, else
     * the system default, else the first detected. Never "install an
     * emulator" when one has been detected.
     */
    private Emu resolveEmulator(Item it) {
        Emu emu = findEmulator(it.system, it.emulatorPkg);
        if (emu != null) return emu;
        if (it.emulatorPkg != null && !it.emulatorPkg.isEmpty() && isInstalled(it.emulatorPkg)) {
            // Manually chosen and installed, even if not detected.
            Catalog.SysDef def = Catalog.byId(it.system);
            if (def != null && def.retroCore != null
                    && it.emulatorPkg.startsWith("com.retroarch")) {
                Emu retro = new Emu(it.emulatorPkg,
                        appLabel(it.emulatorPkg), it.system, MODE_RETROARCH, 5,
                        "com.retroarch.browser.retroactivity"
                                + ".RetroActivityFuture");
                retro.core = def.retroCore;
                return retro;
            }
            return new Emu(it.emulatorPkg, appLabel(it.emulatorPkg), it.system,
                    Catalog.defaultModeForSystem(it.system), 5);
        }
        String def = prefs.getString("emu_default_" + it.system, "");
        emu = findEmulator(it.system, def);
        if (emu != null) return emu;
        List<Emu> list = emulatorsForSystem(it.system);
        return list.isEmpty() ? null : list.get(0);
    }

    private String emulatorDisplayName(Item it) {
        if (it.emulatorPkg == null || it.emulatorPkg.isEmpty()) {
            Emu auto = resolveEmulator(it);
            return auto != null ? "automático (" + auto.label + ")" : "automático";
        }
        Emu emu = findEmulator(it.system, it.emulatorPkg);
        return emu != null ? emu.label : appLabel(it.emulatorPkg);
    }

    private void showEmulatorDialog(final Item it) {
        final List<String> labels = new ArrayList<String>();
        final List<String> pkgs = new ArrayList<String>();
        labels.add("Automático (padrão do sistema)");
        pkgs.add("");
        for (Emu emu : emulatorsForSystem(it.system)) {
            labels.add(emu.label + (emu.manual ? " (manual)" : ""));
            pkgs.add(emu.pkg);
        }
        labels.add("Outro app…");
        pkgs.add(null);

        new AlertDialog.Builder(this)
                .setTitle("Abrir \"" + it.name + "\" com")
                .setItems(labels.toArray(new String[0]), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String pkg = pkgs.get(which);
                        if (pkg == null) {
                            showAppChooser("Escolha o emulador", new AppChosen() {
                                @Override
                                public void onChosen(AppInfo app) {
                                    it.emulatorPkg = app.pkg;
                                    saveItems();
                                    toast("Emulador de \"" + it.name + "\": " + app.label);
                                }
                            });
                        } else {
                            it.emulatorPkg = pkg;
                            saveItems();
                            toast(pkg.isEmpty()
                                    ? "Emulador automático para \"" + it.name + "\"."
                                    : "Emulador de \"" + it.name + "\" definido.");
                        }
                    }
                })
                .show();
    }

    private String emulatorHint(String system) {
        Catalog.SysDef def = Catalog.byId(system);
        if (def == null) return "Nenhum emulador definido para este jogo.";
        return "Nenhum emulador de " + def.display + " encontrado. "
                + def.installHint + ", ou adicione um manualmente na "
                + "bolinha \u2192 Emuladores.";
    }

    /** Short PS3 explanation: it does not run on the phone. */
    private void showPs3Explanation(int count) {
        String found = count > 0
                ? "Achei " + count + (count == 1 ? " arquivo" : " arquivos")
                        + " de PS3 nessa pasta.\n\n"
                : "";
        new AlertDialog.Builder(this)
                .setTitle("PS3 no celular?")
                .setView(dialogMessage(found
                        + "Jogo de PS3 não roda no celular, senhor Stark: "
                        + "não existe emulador de PS3 para Android que "
                        + "rode de verdade. No PC, quem roda é o RPCS3. "
                        + "Por isso esses arquivos não entraram na "
                        + "biblioteca."))
                .setPositiveButton("Entendi", null)
                .show();
    }

    private void launchRom(final Item it) {
        if (Catalog.SYS_PS3.equals(it.system)) {
            showPs3Explanation(0);
            return;
        }
        if (Item.SYS_GAME.equals(it.system)
                && (it.emulatorPkg == null || it.emulatorPkg.isEmpty())) {
            showSystemDialog(it, true);
            return;
        }
        Uri uri = Uri.parse(it.uri);
        Emu emu = resolveEmulator(it);
        if (emu == null) {
            toast(emulatorHint(it.system));
            return;
        }
        try {
            grantUriPermission(emu.pkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception ignored) {
        }
        if (MODE_RETROARCH.equals(emu.mode)) {
            // A core not downloaded in RetroArch = black screen with no
            // warning from it; warn first, with the exact core name.
            toast("Abrindo no RetroArch (core "
                    + coreDisplayName(emu.core) + "). Se ficar tela preta, "
                    + "baixe esse core no RetroArch: Online Updater "
                    + "\u2192 Core Downloader.");
        }
        if (MODE_VITA3K.equals(emu.mode) && vitaTitleId(it, uri) == null) {
            toast("Abrindo o Vita3K, senhor Stark: esse jogo ainda "
                    + "precisa ser instalado dentro dele (botão +). "
                    + "Depois de instalado, um arquivo .psvita com o "
                    + "title ID abre direto daqui.");
        }
        if (MODE_SWITCH.equals(emu.mode)) {
            toast("Switch é pesado no S20 FE, senhor Stark: jogo leve "
                    + "vai, jogo grande pode engasgar ou nem abrir.");
        }
        if (tryLaunchWithEmulator(it, emu, uri)) {
            GameHubAutoService.armReturnBall(this, emu.pkg, it.name);
            markUsed(it);
        } else {
            toast("Não consegui abrir \"" + it.name + "\" no " + emu.label
                    + ". Segure o jogo e tente trocar o emulador.");
        }
    }

    /** Tries a known activity, then the package, then the launch intent. */
    private boolean tryLaunchWithEmulator(Item it, Emu emu, Uri uri) {
        List<Intent> attempts = new ArrayList<Intent>();
        for (String activity : emu.activities) {
            attempts.add(buildRomIntent(it, emu, activity, uri));
        }
        if (!MODE_RETROARCH.equals(emu.mode)
                && !MODE_DOLPHIN.equals(emu.mode)) {
            attempts.add(buildRomIntent(it, emu, null, uri));
        }
        Intent launch = MODE_RETROARCH.equals(emu.mode)
                || MODE_DOLPHIN.equals(emu.mode)
                ? null : pm.getLaunchIntentForPackage(emu.pkg);
        if (launch != null) {
            launch.setAction(Intent.ACTION_VIEW);
            launch.setDataAndType(uri, "application/octet-stream");
            launch.putExtra("bootPath", uri.toString());
            launch.putExtra("GamePath", uri.toString());
            launch.setClipData(ClipData.newUri(getContentResolver(), "jogo", uri));
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            attempts.add(launch);
        }
        if (MODE_OPEN.equals(emu.mode)) {
            Intent open = pm.getLaunchIntentForPackage(emu.pkg);
            if (open != null) {
                open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                attempts.clear();
                attempts.add(open);
            }
        }
        for (Intent intent : attempts) {
            try {
                startActivity(intent);
                return true;
            } catch (Exception ignored) {
            }
        }
        return false;
    }

    /**
     * Real file path from the granted folder URI
     * (primary:ROMs/game.sfc -> /storage/emulated/0/ROMs/game.sfc).
     * RetroArch needs a path, not content://. Null if not possible.
     */
    private String realPathFromUri(Uri uri) {
        try {
            if ("file".equals(uri.getScheme())) return uri.getPath();
            String docId = DocumentsContract.getDocumentId(uri);
            int colon = docId.indexOf(':');
            if (colon < 0) return null;
            String volume = docId.substring(0, colon);
            String rest = docId.substring(colon + 1);
            if ("primary".equalsIgnoreCase(volume)) {
                return "/storage/emulated/0/" + rest;
            }
            if ("home".equalsIgnoreCase(volume)) {
                return "/storage/emulated/0/Documents/" + rest;
            }
            return "/storage/" + volume + "/" + rest;
        } catch (Exception e) {
            return null;
        }
    }


    /**
     * Title ID of a Vita game (e.g. PCSE00546): from the .psvita file
     * (text holding the ID, the frontend convention), the file name or
     * the folder. Null when not found — then the game still needs to be
     * installed inside Vita3K.
     */
    private String vitaTitleId(Item it, Uri uri) {
        Pattern idPattern = Pattern.compile("\\b[A-Z]{4}\\d{5}\\b");
        String decoded = Uri.decode(it.uri == null ? "" : it.uri);
        if (decoded.toLowerCase(Locale.ROOT).endsWith(".psvita")) {
            InputStream in = null;
            try {
                in = getContentResolver().openInputStream(uri);
                if (in != null) {
                    byte[] buffer = new byte[4096];
                    int read = in.read(buffer);
                    if (read > 0) {
                        Matcher m = idPattern.matcher(
                                new String(buffer, 0, read, "UTF-8"));
                        if (m.find()) return m.group();
                    }
                }
            } catch (Exception ignored) {
            } finally {
                if (in != null) {
                    try { in.close(); } catch (Exception ignored) {}
                }
            }
        }
        Matcher fromName = idPattern.matcher(
                (it.name == null ? "" : it.name) + " " + decoded);
        return fromName.find() ? fromName.group() : null;
    }

    private Intent buildRomIntent(Item it, Emu emu, String activity, Uri uri) {
        Intent intent;
        if (MODE_BOOTPATH.equals(emu.mode)) {
            intent = new Intent(Intent.ACTION_MAIN);
            intent.setData(uri);
            intent.putExtra("bootPath", uri.toString());
        } else if (MODE_PPSSPP.equals(emu.mode)) {
            intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/octet-stream");
            intent.putExtra("org.ppsspp.ppsspp.Args", "--pause-menu-exit");
        } else if (MODE_GAMEPATH.equals(emu.mode)) {
            intent = new Intent(Intent.ACTION_VIEW);
            intent.setData(uri);
            intent.putExtra("GamePath", uri.toString());
        } else if (MODE_EXPLUS.equals(emu.mode)) {
            // .emu family (Snes9x EX+, MD.emu, NES.emu...): VIEW on the
            // file + Uri extra, as the frontends call it.
            intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/octet-stream");
            intent.putExtra("Uri", uri);
        } else if (MODE_DOLPHIN.equals(emu.mode)) {
            intent = new Intent(Intent.ACTION_MAIN);
            intent.setData(uri);
            intent.putExtra("AutoStartFile", uri.toString());
        } else if (MODE_VITA3K.equals(emu.mode)) {
            // Vita3K: an installed game launches by title ID, the way
            // frontends do (AppStartParameters {"-r", titleId}).
            // With no title ID found, opens Vita3K to install it there.
            intent = new Intent(Intent.ACTION_MAIN);
            String titleId = vitaTitleId(it, uri);
            if (titleId != null) {
                intent.putExtra("AppStartParameters",
                        new String[]{"-r", titleId});
            }
            intent.setData(uri);
        } else if (MODE_SWITCH.equals(emu.mode)) {
            // Yuzu/Eden lineage: VIEW on the game file.
            intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/octet-stream");
        } else if (MODE_RETROARCH.equals(emu.mode)) {
            // RetroArch: ROM + LIBRETRO (full path of the core in the
            // installed package's default cores folder).
            intent = new Intent(Intent.ACTION_MAIN);
            String path = realPathFromUri(uri);
            intent.putExtra("ROM", path != null ? path : uri.toString());
            String core = emu.core == null ? "" : emu.core;
            intent.putExtra("LIBRETRO",
                    "/data/data/" + emu.pkg + "/cores/" + core);
            intent.setData(uri);
        } else { // MODE_VIEW / generic (ARMSX2, Play!, DamonPS2, RetroArch…)
            intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/octet-stream");
        }
        if (activity != null && !activity.isEmpty()) {
            intent.setComponent(new ComponentName(emu.pkg, activity));
        } else {
            intent.setPackage(emu.pkg);
        }
        intent.setClipData(ClipData.newUri(getContentResolver(), "jogo", uri));
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        return intent;
    }

    // ------------------------------------------------------------ add menu

    private void showAddMenu() {
        showBallMenu();
    }

    // ------------------------------------------------------------ app picker

    private void showAppPicker() {
        onPickerScreen = true;
        loadInstalledApps();
        pickerSelection.clear();
        for (Item it : items) {
            if (Item.TYPE_APP.equals(it.type)) pickerSelection.add(it.pkg);
        }
        pickerQuery = "";

        FrameLayout root = rootWithBackground();
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(16), dp(16), dp(12));

        TextView title = text("App instalado", 20, TEXT, true);
        content.addView(title);
        TextView sub = text("Marque os apps que são jogos. O Hub lê a lista de apps "
                + "instalados só neste aparelho, para você escolher — nada sai do celular.",
                12, MUTED, false);
        sub.setPadding(0, dp(4), 0, dp(12));
        content.addView(sub);

        content.addView(searchField("Buscar app…", "", true));

        pickerList = new ListView(this);
        pickerList.setDivider(null);
        pickerList.setPadding(0, dp(8), 0, dp(8));
        pickerList.setClipToPadding(false);
        content.addView(pickerList, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        bottom.setPadding(0, dp(8), 0, 0);
        pickerCount = text("", 13, MUTED, false);
        bottom.addView(pickerCount);
        View spacer = new View(this);
        bottom.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        TextView cancel = text("Cancelar", 14, MUTED, true);
        cancel.setPadding(dp(14), dp(12), dp(14), dp(12));
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showHub(); }
        });
        bottom.addView(cancel);

        TextView save = text("Salvar", 15, ACCENT_DARK, true);
        save.setGravity(Gravity.CENTER);
        save.setPadding(dp(26), dp(12), dp(26), dp(12));
        save.setBackground(rounded(ACCENT, 0, 22));
        save.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                syncAppItems();
                showHub();
                toast("Biblioteca salva, senhor Stark.");
            }
        });
        bottom.addView(save);
        content.addView(bottom);

        root.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);
        refreshPickerList();
    }

    /** Syncs app items with the selection, preserving favorite/cover/name. */
    private void syncAppItems() {
        Map<String, Item> existing = new HashMap<String, Item>();
        for (Item it : items) {
            if (Item.TYPE_APP.equals(it.type)) existing.put(it.pkg, it);
        }
        for (int i = items.size() - 1; i >= 0; i--) {
            Item it = items.get(i);
            if (Item.TYPE_APP.equals(it.type) && !pickerSelection.contains(it.pkg)) {
                items.remove(i);
            }
        }
        Map<String, AppInfo> byPkg = new HashMap<String, AppInfo>();
        for (AppInfo app : installedApps) byPkg.put(app.pkg, app);
        for (String pkg : pickerSelection) {
            if (existing.containsKey(pkg)) continue;
            AppInfo app = byPkg.get(pkg);
            Item it = new Item();
            it.type = Item.TYPE_APP;
            it.system = Item.SYS_APP;
            it.pkg = pkg;
            it.activity = app != null && app.activity != null ? app.activity : "";
            it.name = app != null ? app.label : appLabel(pkg);
            items.add(it);
        }
        saveItems();
    }

    private void refreshPickerList() {
        if (pickerList == null) return;
        final List<AppInfo> apps = new ArrayList<AppInfo>();
        String q = pickerQuery == null ? "" : pickerQuery.trim().toLowerCase(Locale.ROOT);
        for (AppInfo app : installedApps) {
            if (q.isEmpty() || app.label.toLowerCase(Locale.ROOT).contains(q)) apps.add(app);
        }
        pickerList.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return apps.size(); }
            @Override public Object getItem(int i) { return apps.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override
            public View getView(int i, View convert, ViewGroup parent) {
                return pickerRow(apps.get(i));
            }
        });
        updatePickerCount();
    }

    private void updatePickerCount() {
        if (pickerCount == null) return;
        int n = pickerSelection.size();
        pickerCount.setText(n + (n == 1 ? " selecionado" : " selecionados"));
    }

    private View pickerRow(final AppInfo app) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        row.setBackground(rounded(Color.argb(215, 27, 28, 32), CARD_BORDER, 16));
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowLp.setMargins(0, 0, 0, dp(8));
        row.setLayoutParams(rowLp);

        ImageView icon = new ImageView(this);
        icon.setImageDrawable(appIcon(app.pkg));
        row.addView(icon, new LinearLayout.LayoutParams(dp(42), dp(42)));

        TextView name = text(app.label, 15, TEXT, false);
        name.setMaxLines(1);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setPadding(dp(12), 0, dp(8), 0);
        row.addView(name, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final CheckBox check = new CheckBox(this);
        check.setChecked(pickerSelection.contains(app.pkg));
        check.setClickable(false);
        check.setFocusable(false);
        row.addView(check);

        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (pickerSelection.contains(app.pkg)) {
                    pickerSelection.remove(app.pkg);
                    check.setChecked(false);
                } else {
                    pickerSelection.add(app.pkg);
                    check.setChecked(true);
                }
                updatePickerCount();
            }
        });
        return row;
    }

    /** Dialog with search to pick an app (manual shortcut / emulator). */
    private void showAppChooser(String title, final AppChosen callback) {
        loadInstalledApps();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(8), dp(16), dp(8));

        final EditText search = new EditText(this);
        search.setHint("Buscar app…");
        search.setSingleLine(true);
        box.addView(search);

        final ListView list = new ListView(this);
        int heightDp = getResources().getConfiguration().screenHeightDp;
        float fontScale = getResources().getConfiguration().fontScale;
        int listH = heightDp > 0
                ? Math.max(dp(110), Math.min(dp(360),
                        dp((int) (heightDp * 0.48f / Math.max(1f, fontScale)))))
                : dp(360);
        box.addView(list, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, listH));

        final List<AppInfo> shown = new ArrayList<AppInfo>(installedApps);
        final BaseAdapter adapter = new BaseAdapter() {
            @Override public int getCount() { return shown.size(); }
            @Override public Object getItem(int i) { return shown.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override
            public View getView(int i, View convert, ViewGroup parent) {
                AppInfo app = shown.get(i);
                LinearLayout row = new LinearLayout(MainActivity.this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(8), dp(8), dp(8), dp(8));
                ImageView icon = new ImageView(MainActivity.this);
                icon.setImageDrawable(appIcon(app.pkg));
                row.addView(icon, new LinearLayout.LayoutParams(dp(36), dp(36)));
                TextView name = text(app.label, 15, TEXT, false);
                name.setMaxLines(1);
                name.setEllipsize(TextUtils.TruncateAt.END);
                name.setPadding(dp(12), 0, 0, 0);
                row.addView(name);
                return row;
            }
        };
        list.setAdapter(adapter);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override
            public void afterTextChanged(Editable s) {
                String q = s.toString().trim().toLowerCase(Locale.ROOT);
                shown.clear();
                for (AppInfo app : installedApps) {
                    if (q.isEmpty() || app.label.toLowerCase(Locale.ROOT).contains(q)) {
                        shown.add(app);
                    }
                }
                adapter.notifyDataSetChanged();
            }
        });

        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(box)
                .setNegativeButton("Cancelar", null)
                .create();
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int pos, long id) {
                dialog.dismiss();
                callback.onChosen(shown.get(pos));
            }
        });
        dialog.show();
    }

    // ------------------------------------------------------------ shortcuts

    /**
     * Imports a shortcut created by another app (e.g. a GameHub/Winlator game):
     * picks who creates shortcuts, requests it, captures intent+name+icon.
     */
    private void startShortcutImport() {
        List<ResolveInfo> providers;
        try {
            providers = pm.queryIntentActivities(
                    new Intent(Intent.ACTION_CREATE_SHORTCUT), 0);
        } catch (Exception e) {
            providers = new ArrayList<ResolveInfo>();
        }
        boolean gameHubOffers = false;
        for (ResolveInfo ri : providers) {
            if (ri.activityInfo != null && isGameHubPackage(ri.activityInfo.packageName)) {
                gameHubOffers = true;
            }
        }
        // A GameHub game is added by name, the simple way.
        if (providers.isEmpty() || (isInstalled(PKG_GAMEHUB) && !gameHubOffers)) {
            new AlertDialog.Builder(this)
                    .setTitle("Importar atalho")
                    .setView(dialogMessage("Para jogos do GameHub, o jeito "
                            + "simples é adicionar pelo nome."))
                    .setPositiveButton("Adicionar jogo do GameHub",
                            new DialogInterface.OnClickListener() {
                                @Override
                                public void onClick(DialogInterface dialog, int which) {
                                    showPcGameMenu();
                                }
                            })
                    .setNeutralButton("Outros atalhos",
                            new DialogInterface.OnClickListener() {
                                @Override
                                public void onClick(DialogInterface dialog, int which) {
                                    pickShortcutActivity();
                                }
                            })
                    .setNegativeButton("Cancelar", null)
                    .show();
            return;
        }
        pickShortcutActivity();
    }

    private void pickShortcutActivity() {
        Intent pick = new Intent(Intent.ACTION_PICK_ACTIVITY);
        pick.putExtra(Intent.EXTRA_INTENT, new Intent(Intent.ACTION_CREATE_SHORTCUT));
        pick.putExtra(Intent.EXTRA_TITLE, "Importar atalho de qual app?");
        try {
            startActivityForResult(pick, REQ_PICK_SHORTCUT_ACTIVITY);
        } catch (Exception e) {
            toast("Nenhum app deste celular oferece importar atalho. "
                    + "Use \"Adicionar jogo do GameHub\" na bolinha.");
        }
    }

    private void onShortcutActivityPicked(Intent data) {
        ComponentName component = data != null ? data.getComponent() : null;
        if (component == null) {
            toast("Não consegui importar o atalho. Tente de novo ou use \"Atalho manual\".");
            return;
        }
        Intent create = new Intent(Intent.ACTION_CREATE_SHORTCUT);
        create.setComponent(component);
        try {
            startActivityForResult(create, REQ_CREATE_SHORTCUT);
        } catch (Exception e) {
            toast("Esse app não deixou importar o atalho. Use \"Atalho manual\" na bolinha.");
        }
    }

    private void onShortcutCreated(Intent data) {
        if (data == null) {
            toast("Nenhum atalho foi importado.");
            return;
        }
        Intent shortcutIntent = data.getParcelableExtra(Intent.EXTRA_SHORTCUT_INTENT);
        if (shortcutIntent == null) {
            toast("O app não devolveu o atalho. Para jogos do GameHub, use "
                    + "\"Adicionar jogo do GameHub\" na bolinha.");
            return;
        }
        String name = data.getStringExtra(Intent.EXTRA_SHORTCUT_NAME);
        if (name == null || name.trim().isEmpty()) name = "Atalho";

        Item it = new Item();
        it.type = Item.TYPE_SHORTCUT;
        it.system = Item.SYS_SHORTCUT;
        it.name = name.trim();
        it.intentUri = shortcutIntent.toUri(Intent.URI_INTENT_SCHEME);
        if (shortcutIntent.getComponent() != null) {
            it.pkg = shortcutIntent.getComponent().getPackageName();
        } else if (shortcutIntent.getPackage() != null) {
            it.pkg = shortcutIntent.getPackage();
        }

        // Icon: direct bitmap or a resource from another app.
        Bitmap iconBitmap = null;
        Object iconExtra = data.getParcelableExtra(Intent.EXTRA_SHORTCUT_ICON);
        if (iconExtra instanceof Bitmap) {
            iconBitmap = (Bitmap) iconExtra;
        } else {
            Object resExtra = data.getParcelableExtra(Intent.EXTRA_SHORTCUT_ICON_RESOURCE);
            if (resExtra instanceof Intent.ShortcutIconResource) {
                Intent.ShortcutIconResource res = (Intent.ShortcutIconResource) resExtra;
                try {
                    Resources other = pm.getResourcesForApplication(res.packageName);
                    int resId = other.getIdentifier(res.resourceName, null, res.packageName);
                    if (resId != 0) {
                        Drawable d = other.getDrawable(resId, null);
                        iconBitmap = drawableToBitmap(d);
                    }
                } catch (Exception ignored) {
                }
            }
        }
        if (iconBitmap != null) {
            String path = saveBitmapInternal(iconBitmap, "cover_" + it.id + ".png", 256);
            if (path != null) {
                it.coverPath = path;
                it.coverSource = "manual";
                it.coverOriginal = false;
            }
        }

        items.add(it);
        saveItems();
        refreshHubGrid();
        toast("\"" + it.name + "\" entrou no Hub, senhor Stark.");
    }

    private Bitmap drawableToBitmap(Drawable d) {
        if (d == null) return null;
        int w = Math.max(1, d.getIntrinsicWidth());
        int h = Math.max(1, d.getIntrinsicHeight());
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        android.graphics.Canvas canvas = new android.graphics.Canvas(bmp);
        d.setBounds(0, 0, w, h);
        d.draw(canvas);
        return bmp;
    }

    /** Manual shortcut: name + target app (+ optional image). Opens the chosen app. */
    private void startManualShortcut() {
        LinearLayout box = dialogBox();
        TextView info = text("Ele abre o app que você escolher no passo seguinte "
                + "(por exemplo, o GameHub).", 13, MUTED, false);
        info.setPadding(0, dp(4), 0, dp(8));
        box.addView(info);
        final EditText input = dialogField("Nome do jogo (ex.: Bomb Rush Cyberfunk)", false);
        box.addView(input);
        new AlertDialog.Builder(this)
                .setTitle("Atalho manual")
                .setView(scrollableDialog(box))
                .setPositiveButton("Continuar", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String name = input.getText().toString().trim();
                        if (name.isEmpty()) {
                            toast("Dê um nome ao atalho.");
                            return;
                        }
                        pendingManualName = name;
                        showAppChooser("Abrir qual app?", new AppChosen() {
                            @Override
                            public void onChosen(final AppInfo app) {
                                final Item it = new Item();
                                it.type = Item.TYPE_SHORTCUT;
                                it.system = Item.SYS_SHORTCUT;
                                it.name = pendingManualName;
                                it.pkg = app.pkg;
                                it.activity = app.activity != null ? app.activity : "";
                                items.add(it);
                                saveItems();
                                refreshHubGrid();
                                new AlertDialog.Builder(MainActivity.this)
                                        .setTitle("\"" + it.name + "\" criado")
                                        .setView(dialogMessage("Quer colocar uma imagem nele?"))
                                        .setPositiveButton("Escolher imagem",
                                                new DialogInterface.OnClickListener() {
                                                    @Override
                                                    public void onClick(DialogInterface d, int w) {
                                                        pendingCoverItemId = it.id;
                                                        pickImage(REQ_COVER);
                                                    }
                                                })
                                        .setNegativeButton("Agora não", null)
                                        .show();
                            }
                        });
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    // ------------------------------------------------------------ ROM folder

    private void showFolderSystemDialog() {
        List<Catalog.SysDef> defs = Catalog.all();
        final String[] labels = new String[defs.size() + 2];
        final String[] values = new String[defs.size() + 2];
        labels[0] = "Automático (pela pasta e extensão)";
        values[0] = "AUTO";
        for (int i = 0; i < defs.size(); i++) {
            labels[i + 1] = defs.get(i).full;
            values[i + 1] = defs.get(i).id;
        }
        labels[defs.size() + 1] = "PC (arquivos .steam do GameHub)";
        values[defs.size() + 1] = Item.SYS_PC;
        new AlertDialog.Builder(this)
                .setTitle("Pasta de jogos de qual sistema?")
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        pendingFolderSystem = values[which];
                        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
                        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
                        try {
                            startActivityForResult(intent, REQ_FOLDER);
                        } catch (Exception e) {
                            toast("Não consegui abrir o seletor de pastas.");
                        }
                    }
                })
                .show();
    }

    private void onFolderPicked(Uri treeUri) {
        try {
            getContentResolver().takePersistableUriPermission(treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception ignored) {
        }
        final String chosenSystem = pendingFolderSystem;
        scanCancelled = false;

        final TextView progressText = text("Procurando jogos…", 14, TEXT, false);
        progressText.setPadding(dp(24), dp(20), dp(24), dp(8));
        final AlertDialog progress = new AlertDialog.Builder(this)
                .setTitle("Pasta de jogos")
                .setView(scrollableDialog(progressText))
                .setNegativeButton("Cancelar", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        scanCancelled = true;
                    }
                })
                .setCancelable(false)
                .create();
        progress.show();

        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<Item> found = scanFolder(treeUri, chosenSystem, progressText);
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        progress.dismiss();
                        if (scanCancelled) {
                            toast("Busca cancelada.");
                            return;
                        }
                        Set<String> existingUris = new HashSet<String>();
                        for (Item it : items) {
                            if (Item.TYPE_ROM.equals(it.type)
                                    || Item.TYPE_PC.equals(it.type)) {
                                if (it.uri != null && !it.uri.isEmpty()) {
                                    existingUris.add(it.uri);
                                }
                            }
                        }
                        Set<String> existingSteamIds = new HashSet<String>();
                        for (Item it : items) {
                            if (Item.TYPE_PC.equals(it.type)
                                    && it.steamAppId != null && !it.steamAppId.isEmpty()) {
                                existingSteamIds.add(it.steamAppId);
                            }
                        }
                        int added = 0;
                        final List<Item> addedItems = new ArrayList<Item>();
                        for (Item it : found) {
                            boolean dupSteam = Item.TYPE_PC.equals(it.type)
                                    && it.steamAppId != null && !it.steamAppId.isEmpty()
                                    && !existingSteamIds.add(it.steamAppId);
                            if (!dupSteam && existingUris.add(it.uri)) {
                                items.add(it);
                                addedItems.add(it);
                                added++;
                                if (Item.TYPE_PC.equals(it.type)
                                        && !it.steamAppId.isEmpty()
                                        && it.coverPath.isEmpty()) {
                                    downloadSteamCover(it);
                                }
                            }
                        }
                        saveItems();
                        refreshHubGrid();
                        if (added == 0) {
                            toast(found.isEmpty()
                                    ? "Nenhum jogo encontrado nessa pasta."
                                    : "Esses jogos já estavam no Hub.");
                        } else {
                            toast(added + (added == 1 ? " jogo adicionado" : " jogos adicionados")
                                    + ", senhor Stark.");
                        }
                        // PS3 (explanation) -> ambiguous-system question,
                        // once per folder -> cover offer.
                        final Runnable afterQuestions = new Runnable() {
                            @Override public void run() {
                                if (!addedItems.isEmpty()) {
                                    offerCoverDownload(null);
                                }
                            }
                        };
                        final Runnable askAmbiguous = new Runnable() {
                            @Override public void run() {
                                askAmbiguousSystems(addedItems, afterQuestions);
                            }
                        };
                        if (lastScanPs3Count > 0) {
                            final int ps3Count = lastScanPs3Count;
                            lastScanPs3Count = 0;
                            new AlertDialog.Builder(MainActivity.this)
                                    .setTitle("PS3 no celular?")
                                    .setView(dialogMessage(
                                            "Achei " + ps3Count
                                            + (ps3Count == 1 ? " arquivo"
                                                    : " arquivos")
                                            + " de PS3 nessa pasta.\n\n"
                                            + "Jogo de PS3 não roda no "
                                            + "celular, senhor Stark: não "
                                            + "existe emulador de PS3 para "
                                            + "Android que rode de verdade. "
                                            + "No PC, quem roda é o RPCS3. "
                                            + "Por isso esses arquivos não "
                                            + "entraram na biblioteca."))
                                    .setPositiveButton("Entendi",
                                            new DialogInterface.OnClickListener() {
                                                @Override
                                                public void onClick(
                                                        DialogInterface d, int w) {
                                                    askAmbiguous.run();
                                                }
                                            })
                                    .setOnCancelListener(
                                            new DialogInterface.OnCancelListener() {
                                                @Override
                                                public void onCancel(
                                                        DialogInterface d) {
                                                    askAmbiguous.run();
                                                }
                                            })
                                    .show();
                        } else {
                            askAmbiguous.run();
                        }
                    }
                });
            }
        }).start();
    }

    private static class DirEntry {
        String docId;
        String path;
        int depth;
        DirEntry(String docId, String path, int depth) {
            this.docId = docId;
            this.path = path;
            this.depth = depth;
        }
    }

    private static class ImageEntry {
        String uri;
        String base; // name without extension
        String path;
        ImageEntry(String uri, String base, String path) {
            this.uri = uri;
            this.base = base;
            this.path = path;
        }
    }

    private static boolean isImageName(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        return n.endsWith(".jpg") || n.endsWith(".jpeg") || n.endsWith(".png")
                || n.endsWith(".webp");
    }

    private static String baseName(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot > 0 ? fileName.substring(0, dot) : fileName;
    }

    private List<Item> scanFolder(Uri treeUri, String chosenSystem, final TextView progressText) {
        List<Item> found = new ArrayList<Item>();
        List<ImageEntry> images = new ArrayList<ImageEntry>();
        Set<String> cueBases = new HashSet<String>();
        lastScanPs3Count = 0;
        String rootId;
        try {
            rootId = DocumentsContract.getTreeDocumentId(treeUri);
        } catch (Exception e) {
            return found;
        }
        // The chosen folder's name also identifies the system
        // (picking the "SNES" or "PS3" folder directly, for example).
        String rootPath = "";
        int colon = rootId.indexOf(':');
        if (colon >= 0 && colon + 1 < rootId.length()) {
            rootPath = "/" + rootId.substring(colon + 1);
        }
        ArrayDeque<DirEntry> queue = new ArrayDeque<DirEntry>();
        queue.add(new DirEntry(rootId, rootPath, 0));
        int scanned = 0;
        final int maxDepth = 6;
        final int maxFiles = 3000;

        while (!queue.isEmpty() && !scanCancelled && scanned < maxFiles && found.size() < 1000) {
            DirEntry dir = queue.poll();
            Uri childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, dir.docId);
            Cursor cursor = null;
            try {
                cursor = getContentResolver().query(childrenUri,
                        new String[]{
                                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                                DocumentsContract.Document.COLUMN_MIME_TYPE},
                        null, null, null);
                if (cursor == null) continue;
                while (cursor.moveToNext() && !scanCancelled && scanned < maxFiles) {
                    String docId = cursor.getString(0);
                    String name = cursor.getString(1);
                    String mime = cursor.getString(2);
                    if (name == null) continue;
                    if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) {
                        if (dir.depth < maxDepth && !name.startsWith(".")) {
                            queue.add(new DirEntry(docId, dir.path + "/" + name, dir.depth + 1));
                        }
                        continue;
                    }
                    scanned++;
                    if (isImageName(name)) {
                        Uri imgUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId);
                        images.add(new ImageEntry(imgUri.toString(), baseName(name), dir.path));
                        continue;
                    }
                    if (scanned % 40 == 0) {
                        final int count = scanned;
                        final int foundCount = found.size();
                        mainHandler.post(new Runnable() {
                            @Override
                            public void run() {
                                progressText.setText("Procurando jogos… " + count
                                        + " arquivos vistos, " + foundCount + " jogos.");
                            }
                        });
                    }
                    String lowerName = name.toLowerCase(Locale.ROOT);
                    if (lowerName.endsWith(".cue")) {
                        cueBases.add((dir.path + "/" + baseName(name))
                                .toLowerCase(Locale.ROOT));
                    }
                    String system = systemForFile(name, dir.path, chosenSystem);
                    if (system == null) continue;
                    if (Catalog.SYS_PS3.equals(system)) {
                        lastScanPs3Count++;
                        continue;
                    }
                    Uri fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId);
                    Item it = new Item();
                    it.system = system;
                    it.uri = fileUri.toString();
                    it.name = cleanGameName(name);
                    if (Item.SYS_PC.equals(system)) {
                        it.type = Item.TYPE_PC;
                        it.steamAppId = readSteamAppId(fileUri);
                        it.launcher = Item.LAUNCHER_AUTO;
                    } else {
                        it.type = Item.TYPE_ROM;
                    }
                    found.add(it);
                }
            } catch (Exception ignored) {
            } finally {
                if (cursor != null) cursor.close();
            }
        }
        // A .bin/.img with a same-named .cue is that game's data
        // track: keep only the .cue, no duplicate in the grid.
        for (int i = found.size() - 1; i >= 0; i--) {
            Item it = found.get(i);
            String decoded = Uri.decode(it.uri);
            String file = decoded.substring(decoded.lastIndexOf('/') + 1);
            String lowerFile = file.toLowerCase(Locale.ROOT);
            if (lowerFile.endsWith(".bin") || lowerFile.endsWith(".img")) {
                String key = (parentPathOfUri(it.uri) + "/"
                        + baseName(file)).toLowerCase(Locale.ROOT);
                if (cueBases.contains(key)) found.remove(i);
            }
        }
        // Local cover: an image with the same name as the game in the scanned folder.
        for (Item it : found) {
            ImageEntry img = matchLocalCover(it, images);
            if (img != null) {
                String path = copyImageInternal(Uri.parse(img.uri),
                        "cover_" + it.id + ".png", 512);
                if (path != null) {
                    it.coverPath = path;
                    it.coverSource = "local";
                }
            }
        }
        return found;
    }

    /** Local image with the same name as the game; prefers covers/boxart/artwork. */
    private ImageEntry matchLocalCover(Item it, List<ImageEntry> images) {
        String gameKey = coverNormalize(it.name);
        String fileKey = coverNormalize(baseName(Uri.decode(it.uri)
                .substring(Uri.decode(it.uri).lastIndexOf('/') + 1)));
        ImageEntry best = null;
        int bestScore = -1;
        for (ImageEntry img : images) {
            String imgKey = coverNormalize(img.base);
            if (!imgKey.equals(gameKey) && !imgKey.equals(fileKey)) continue;
            String p = img.path.toLowerCase(Locale.ROOT);
            int score = 0;
            if (p.contains("covers") || p.contains("boxart") || p.contains("artwork")) score += 2;
            if (imgKey.equals(fileKey)) score += 1;
            if (score > bestScore) {
                bestScore = score;
                best = img;
            }
        }
        return best;
    }

    /** Decides a file's system; null = not a known game. */
    private String systemForFile(String fileName, String path, String chosenSystem) {
        if (isBiosName(fileName)) return null;
        if (path != null) {
            for (String segment : path.split("/")) {
                String n = segment.toLowerCase(Locale.ROOT)
                        .replaceAll("[^a-z0-9]", "");
                if (n.equals("bios") || n.equals("firmware")) return null;
            }
        }
        String lower = fileName.toLowerCase(Locale.ROOT);
        int dot = lower.lastIndexOf('.');
        if (dot < 0) return null;
        String ext = lower.substring(dot + 1);

        // PC/Steam game file (frontends and GameHub): valid in any folder.
        if (ext.equals("steam") || ext.equals("steamappid") || ext.equals("pcgame")) {
            return Item.SYS_PC;
        }
        if (Item.SYS_PC.equals(chosenSystem)) return null;
        return Catalog.detect(ext, path, chosenSystem);
    }

    /** Folder (document path) of a scanned item. */
    private String parentPathOfUri(String uri) {
        String decoded = Uri.decode(uri);
        int colon = decoded.lastIndexOf(':');
        String path = colon >= 0 ? decoded.substring(colon + 1) : decoded;
        int slash = path.lastIndexOf('/');
        return slash >= 0 ? "/" + path.substring(0, slash) : "";
    }

    /**
     * Ambiguous extension with no folder clue: asks the system once
     * per folder and applies it to all its games. "Deixar sem sistema"
     * keeps the "Sem sistema" badge and fixing stays in the game
     * menu (Sistema: ...).
     */
    private void askAmbiguousSystems(final List<Item> addedItems,
                                     final Runnable onDone) {
        final Map<String, List<Item>> byFolder =
                new java.util.LinkedHashMap<String, List<Item>>();
        for (Item it : addedItems) {
            if (Item.TYPE_ROM.equals(it.type)
                    && Item.SYS_GAME.equals(it.system)) {
                String folder = parentPathOfUri(it.uri);
                List<Item> group = byFolder.get(folder);
                if (group == null) {
                    group = new ArrayList<Item>();
                    byFolder.put(folder, group);
                }
                group.add(it);
            }
        }
        if (byFolder.isEmpty()) {
            onDone.run();
            return;
        }
        askAmbiguousFolder(new ArrayList<String>(byFolder.keySet()),
                byFolder, 0, onDone);
    }

    private void askAmbiguousFolder(final List<String> folders,
                                    final Map<String, List<Item>> byFolder,
                                    final int index,
                                    final Runnable onDone) {
        if (index >= folders.size()) {
            onDone.run();
            return;
        }
        final String folder = folders.get(index);
        final List<Item> group = byFolder.get(folder);
        final List<Catalog.SysDef> defs = Catalog.all();
        String[] labels = new String[defs.size() + 1];
        for (int i = 0; i < defs.size(); i++) labels[i] = defs.get(i).full;
        labels[defs.size()] = "Deixar sem sistema por enquanto";
        String folderName = folder.isEmpty() ? "pasta escolhida"
                : folder.substring(folder.lastIndexOf('/') + 1);
        StringBuilder examples = new StringBuilder();
        for (int i = 0; i < Math.min(3, group.size()); i++) {
            if (i > 0) examples.append(", ");
            examples.append(group.get(i).name);
        }
        new AlertDialog.Builder(this)
                .setTitle("Qual sistema é a pasta \"" + folderName + "\"?")
                .setMessage(group.size()
                        + (group.size() == 1 ? " jogo" : " jogos")
                        + " sem sistema identificado (" + examples
                        + (group.size() > 3 ? ", ..." : "")
                        + "). A extensão não diz o console; vale para "
                        + "todos os jogos dessa pasta.")
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which < defs.size()) {
                            for (Item it : group) {
                                it.system = defs.get(which).id;
                            }
                            saveItems();
                            refreshHubGrid();
                        }
                        askAmbiguousFolder(folders, byFolder, index + 1,
                                onDone);
                    }
                })
                .setOnCancelListener(new DialogInterface.OnCancelListener() {
                    @Override
                    public void onCancel(DialogInterface dialog) {
                        askAmbiguousFolder(folders, byFolder, index + 1,
                                onDone);
                    }
                })
                .show();
    }

    /** Reads the Steam AppID from a .steam/.steamappid/.pcgame file. */
    private String readSteamAppId(Uri fileUri) {
        InputStream in = null;
        try {
            in = getContentResolver().openInputStream(fileUri);
            if (in == null) return "";
            byte[] buffer = new byte[4096];
            int read = in.read(buffer);
            if (read <= 0) return "";
            String content = new String(buffer, 0, read, "UTF-8");
            Matcher tagged = Pattern.compile(
                    "\\[steamappid\\]\\s*(\\d+)", Pattern.CASE_INSENSITIVE).matcher(content);
            if (tagged.find()) return tagged.group(1);
            Matcher plain = Pattern.compile("(\\d{2,})").matcher(content.trim());
            return plain.find() ? plain.group(1) : "";
        } catch (Exception e) {
            return "";
        } finally {
            if (in != null) {
                try { in.close(); } catch (Exception ignored) {}
            }
        }
    }

    private String cleanGameName(String fileName) {
        String name = fileName;
        // Removes stacked extensions (e.g. game.iso.gz -> game).
        for (int i = 0; i < 2; i++) {
            int dot = name.lastIndexOf('.');
            if (dot <= 0) break;
            String ext = name.substring(dot + 1).toLowerCase(Locale.ROOT);
            if (Catalog.isGameExt(ext) || ext.equals("steam")
                    || ext.equals("steamappid") || ext.equals("pcgame")) {
                name = name.substring(0, dot);
            } else {
                break;
            }
        }
        name = name.replace('_', ' ').replaceAll("\\s+", " ").trim();
        return name.isEmpty() ? fileName : name;
    }

    // ------------------------------------------------------------ covers

    /**
     * Normalizes a title to match game x cover: no region/tags in
     * parentheses, no accents/punctuation, lowercase.
     */
    private static String coverNormalize(String name) {
        if (name == null) return "";
        String n = name.replaceAll("\\[[^\\]]*\\]", " ");
        n = n.replaceAll("\\([^)]*\\)", " ");
        n = Normalizer.normalize(n, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
        n = n.toLowerCase(Locale.ROOT);
        n = n.replace("&", " and ");
        n = n.replace("'", "");
        n = n.replaceAll("[^a-z0-9]+", " ").trim().replaceAll("\\s+", " ");
        if (n.startsWith("the ")) n = n.substring(4);
        if (n.endsWith(" the")) n = n.substring(0, n.length() - 4);
        return n;
    }

    /** Does the game already have a valid cover file on the device? */
    private boolean hasCoverFile(Item it) {
        return it.coverPath != null && !it.coverPath.isEmpty()
                && new File(it.coverPath).isFile();
    }

    /**
     * Games (ROM/PC) still without a cover. A game whose original cover
     * was restored only downloads again if the user runs "Download
     * covers from the internet" manually (includeRestored=true);
     * automatic offers respect that choice.
     */
    private List<Item> missingCoverItems(Item exclude) {
        return missingCoverItems(exclude, false);
    }

    private List<Item> missingCoverItems(Item exclude,
                                         boolean includeRestored) {
        List<Item> targets = new ArrayList<Item>();
        for (Item it : items) {
            if (exclude != null && it.id.equals(exclude.id)) continue;
            if (!Item.TYPE_ROM.equals(it.type) && !Item.TYPE_PC.equals(it.type)) continue;
            if (hasCoverFile(it)) continue; // already has one: do not download again
            // A manually chosen cover is never overwritten by the automatic search.
            if ("manual".equals(it.coverSource) && hasCoverFile(it)) continue;
            if (it.coverOriginal && !includeRestored) continue;
            targets.add(it);
        }
        return targets;
    }

    /** Deletes only the internal copy of the cover; never a file in the user's folder. */
    private void deleteInternalCover(Item it) {
        if (it.coverPath == null || it.coverPath.isEmpty()) return;
        try {
            File cover = new File(it.coverPath);
            String filesDir = getFilesDir().getCanonicalPath();
            if (cover.getCanonicalPath().startsWith(filesDir)
                    && cover.isFile()) {
                cover.delete();
            }
        } catch (Exception ignored) {
        }
        coverCache.remove(it.coverPath);
    }

    /**
     * Restoring a game's original cover: app/shortcut goes back to the
     * icon, ROM goes back to the generated cover (initial + system) and
     * a GameHub game with an AppID goes back to the official Steam cover.
     */
    private void restoreOriginalCover(final Item it) {
        deleteInternalCover(it);
        it.coverPath = "";
        it.coverSource = "original";
        it.coverOriginal = true;
        saveItems();
        coverCache.clear();
        refreshHubGrid();
        if (Item.TYPE_PC.equals(it.type) && it.steamAppId != null
                && !it.steamAppId.isEmpty()) {
            toast("Voltando à capa oficial da Steam de \"" + it.name + "\"…");
            new Thread(new Runnable() {
                @Override public void run() {
                    final String path = fetchSteamCover(it, false);
                    mainHandler.post(new Runnable() {
                        @Override public void run() {
                            if (path != null && it.coverOriginal) {
                                it.coverPath = path;
                                it.coverSource = "steam-original";
                                saveItems();
                                coverCache.clear();
                                refreshHubGrid();
                            }
                            toast("\"" + it.name
                                    + "\" voltou à capa original.");
                        }
                    });
                }
            }).start();
        } else {
            toast("\"" + it.name + "\" voltou à capa original.");
        }
    }

    /** Restore the original cover of every game, with confirmation. */
    private void confirmRestoreAllCovers() {
        int withCover = 0;
        for (Item it : items) {
            if (hasCoverFile(it)) withCover++;
        }
        new AlertDialog.Builder(this)
                .setTitle("Restaurar capas originais")
                .setView(dialogMessage("Voltar à capa original de todos os "
                        + "jogos (" + withCover + " com capa baixada/trocada)? Apps voltam ao ícone, ROMs à capa gerada "
                        + "e jogos do GameHub à capa oficial da Steam.\n\n"
                        + "Só as cópias internas do M.A.R.K são apagadas; "
                        + "nada nas suas pastas é tocado. Depois, capas só "
                        + "baixam de novo se você tocar em \"Baixar capas "
                        + "da internet\"."))
                .setPositiveButton("Restaurar todas",
                        new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface d, int w) {
                                restoreAllOriginalCovers();
                            }
                        })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void restoreAllOriginalCovers() {
        final List<Item> pcWithAppId = new ArrayList<Item>();
        for (Item it : items) {
            deleteInternalCover(it);
            it.coverPath = "";
            it.coverSource = "original";
            it.coverOriginal = true;
            if (Item.TYPE_PC.equals(it.type) && it.steamAppId != null
                    && !it.steamAppId.isEmpty()) {
                pcWithAppId.add(it);
            }
        }
        saveItems();
        coverCache.clear();
        refreshHubGrid();
        toast("Capas originais restauradas, senhor Stark.");
        if (pcWithAppId.isEmpty()) return;
        new Thread(new Runnable() {
            @Override public void run() {
                for (Item it : pcWithAppId) {
                    String path = fetchSteamCover(it, false);
                    if (path != null && it.coverOriginal) {
                        it.coverPath = path;
                        it.coverSource = "steam-original";
                    }
                }
                mainHandler.post(new Runnable() {
                    @Override public void run() {
                        saveItems();
                        coverCache.clear();
                        refreshHubGrid();
                    }
                });
            }
        }).start();
    }

    /** After adding games: offers to download the covers right away. */
    private void offerCoverDownload(Item exclude) {
        final List<Item> missing = missingCoverItems(exclude);
        if (missing.isEmpty()) return;
        new AlertDialog.Builder(this)
                .setTitle("Baixar capas agora?")
                .setView(dialogMessage(missing.size()
                        + (missing.size() == 1 ? " jogo está" : " jogos estão")
                        + " sem capa. Baixo da internet agora? "
                        + "Não precisa ter capa instalada no celular."))
                .setPositiveButton("Baixar capas da internet",
                        new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface d, int w) {
                                startCoverSearch(exclude);
                            }
                        })
                .setNegativeButton("Agora não", null)
                .show();
    }

    /**
     * Downloads covers FROM THE INTERNET for every game without one, in one tap:
     * ROMs from Libretro (every catalog system), PC from Steam. A cover in the folder is only a
     * fallback, tried afterwards — never a requirement. (In v4 the search swept
     * the folders first, with no progress, and online seemed to never arrive.)
     */
    private void startCoverSearch() {
        startCoverSearch(null);
    }

    private void startCoverSearch(Item exclude) {
        // Manual user search: may download again even for restored ones.
        final List<Item> targets = missingCoverItems(exclude, true);
        if (targets.isEmpty()) {
            toast("Todos os jogos já têm capa, senhor Stark.");
            return;
        }
        coverCancelled = false;
        final TextView progressText = text("Baixando capas da internet…\n"
                + "Não precisa ter capa no celular.", 14, TEXT, false);
        progressText.setPadding(dp(24), dp(20), dp(24), dp(8));
        final AlertDialog progress = new AlertDialog.Builder(this)
                .setTitle("Baixar capas da internet")
                .setView(scrollableDialog(progressText))
                .setNegativeButton("Cancelar", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        coverCancelled = true;
                    }
                })
                .setCancelable(false)
                .create();
        progress.show();

        new Thread(new Runnable() {
            @Override
            public void run() {
                int online = 0;
                int local = 0;
                List<Item> remaining = new ArrayList<Item>();

                // 1) Internet first: Libretro (ROMs) and Steam (PC).
                Map<String, List<String>> indexCache = new HashMap<String, List<String>>();
                int doneCount = 0;
                for (Item it : targets) {
                    if (coverCancelled) {
                        remaining.add(it);
                        continue;
                    }
                    doneCount++;
                    final int current = doneCount;
                    final int total = targets.size();
                    final String gameName = it.name;
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            progressText.setText("Baixando capas da internet… "
                                    + current + "/" + total + "\n" + gameName);
                        }
                    });
                    String path;
                    if (Item.TYPE_PC.equals(it.type)) {
                        path = fetchSteamCover(it, true);
                        if (path == null && !coverCancelled) {
                            path = fetchPcCoverByName(it);
                        }
                    } else {
                        path = fetchOnlineCover(it, indexCache);
                    }
                    if (path != null) {
                        it.coverPath = path;
                        it.coverSource = "online";
                        it.coverOriginal = false;
                        online++;
                    } else {
                        remaining.add(it);
                    }
                }

                // 2) Optional fallback: an image with the same name in an
                // already-granted folder. Only for those the internet did not solve.
                if (!remaining.isEmpty() && !coverCancelled) {
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            progressText.setText("Procurando nas pastas do celular "
                                    + "(reserva)…");
                        }
                    });
                    List<ImageEntry> images = new ArrayList<ImageEntry>();
                    try {
                        for (UriPermission perm
                                : getContentResolver().getPersistedUriPermissions()) {
                            if (coverCancelled) break;
                            collectImages(perm.getUri(), images);
                        }
                    } catch (Exception ignored) {
                    }
                    List<Item> stillMissing = new ArrayList<Item>();
                    for (Item it : remaining) {
                        ImageEntry img = coverCancelled ? null : matchLocalCover(it, images);
                        boolean done = false;
                        if (img != null) {
                            String path = copyImageInternal(Uri.parse(img.uri),
                                    "cover_" + it.id + ".png", 512);
                            if (path != null) {
                                it.coverPath = path;
                                it.coverSource = "local";
                                it.coverOriginal = false;
                                local++;
                                done = true;
                            }
                        }
                        if (!done) stillMissing.add(it);
                    }
                    remaining = stillMissing;
                }

                final int foundOnline = online;
                final int foundLocal = local;
                final List<Item> missing = remaining;
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        progress.dismiss();
                        saveItems();
                        coverCache.clear();
                        refreshHubGrid();
                        StringBuilder report = new StringBuilder();
                        report.append(foundOnline)
                                .append(foundOnline == 1
                                        ? " capa baixada da internet"
                                        : " capas baixadas da internet");
                        if (foundLocal > 0) {
                            report.append(", ").append(foundLocal)
                                    .append(" achada(s) na pasta");
                        }
                        report.append(".");
                        if (coverCancelled) {
                            report.append("\n\nBusca cancelada no meio.");
                        } else if (!missing.isEmpty()) {
                            report.append("\n\nNão achei capa para:\n");
                            for (Item it : missing) {
                                report.append("• ").append(it.name)
                                        .append(" (").append(Catalog.displayName(it.system)).append(")\n");
                            }
                            report.append("\nSegure o jogo e use \"Trocar capa\" "
                                    + "se quiser colocar uma imagem sua.");
                        } else {
                            report.append("\n\nTodos os jogos estão com capa, senhor Stark.");
                        }
                        new AlertDialog.Builder(MainActivity.this)
                                .setTitle("Capas")
                                .setView(dialogMessage(report.toString()))
                                .setPositiveButton("Fechar", null)
                                .show();
                    }
                });
            }
        }).start();
    }

    /** Collects images from a granted folder (recursive, with limits). */
    private void collectImages(Uri treeUri, List<ImageEntry> out) {
        String rootId;
        try {
            rootId = DocumentsContract.getTreeDocumentId(treeUri);
        } catch (Exception e) {
            return;
        }
        ArrayDeque<DirEntry> queue = new ArrayDeque<DirEntry>();
        queue.add(new DirEntry(rootId, "", 0));
        int scanned = 0;
        while (!queue.isEmpty() && !coverCancelled && scanned < 4000 && out.size() < 2000) {
            DirEntry dir = queue.poll();
            Uri childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, dir.docId);
            Cursor cursor = null;
            try {
                cursor = getContentResolver().query(childrenUri,
                        new String[]{
                                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                                DocumentsContract.Document.COLUMN_MIME_TYPE},
                        null, null, null);
                if (cursor == null) continue;
                while (cursor.moveToNext() && !coverCancelled && scanned < 4000) {
                    String docId = cursor.getString(0);
                    String name = cursor.getString(1);
                    String mime = cursor.getString(2);
                    if (name == null) continue;
                    if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) {
                        if (dir.depth < 6 && !name.startsWith(".")) {
                            queue.add(new DirEntry(docId, dir.path + "/" + name, dir.depth + 1));
                        }
                        continue;
                    }
                    scanned++;
                    if (isImageName(name)) {
                        Uri imgUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId);
                        out.add(new ImageEntry(imgUri.toString(), baseName(name), dir.path));
                    }
                }
            } catch (Exception ignored) {
            } finally {
                if (cursor != null) cursor.close();
            }
        }
    }

    /** Libretro cover folder for the system (catalog). */
    private String libretroSystem(String system) {
        Catalog.SysDef def = Catalog.byId(system);
        return def != null ? def.thumbFolder : null;
    }

    /** Libretro GitHub repository for the system (index fallback). */
    private String libretroRepo(String system) {
        return system.replace(' ', '_');
    }

    private String encodeSegment(String segment) {
        try {
            return URLEncoder.encode(segment, "UTF-8").replace("+", "%20");
        } catch (Exception e) {
            return segment.replace(" ", "%20");
        }
    }

    /**
     * Downloads the game cover from Libretro; null if not found/no
     * network. Order: thumbnail server index → likely names directly
     * (server and GitHub) → GitHub index if the server fails.
     */
    private String fetchOnlineCover(Item it, Map<String, List<String>> indexCache) {
        List<String> systems = new ArrayList<String>();
        String known = libretroSystem(it.system);
        if (known != null) {
            systems.add(known);
        } else {
            // Undefined system (ambiguous extension with no clue):
            // Undefined system (.iso with no clue): tries the disc systems.
            systems.add("Sony - PlayStation 2");
            systems.add("Sony - PlayStation Portable");
            systems.add("Sony - PlayStation");
            systems.add("Nintendo - Nintendo 3DS");
        }
        String[] folders = {"Named_Boxarts", "Named_Titles", "Named_Snaps"};
        for (String system : systems) {
            for (String folder : folders) {
                if (coverCancelled) return null;
                String key = system + "/" + folder;
                List<String> index = indexCache.get(key);
                if (index == null) {
                    index = fetchLibretroIndex(system, folder);
                    indexCache.put(key, index);
                }
                if (!index.isEmpty()) {
                    String file = bestCoverMatch(it.name, index);
                    if (file != null) {
                        String path = downloadLibretroCover(it, system, folder, file);
                        if (path != null) return path;
                    }
                }
                if ("Named_Boxarts".equals(folder)) {
                    // Without relying on the index: likely file names.
                    for (String candidate : coverFileCandidates(it.name)) {
                        if (coverCancelled) return null;
                        String path = downloadLibretroCover(it, system, folder, candidate);
                        if (path != null) return path;
                    }
                    if (index.isEmpty()) {
                        // Thumbnail server failed: index via GitHub.
                        String ghKey = key + "|github";
                        List<String> ghIndex = indexCache.get(ghKey);
                        if (ghIndex == null) {
                            ghIndex = fetchGithubIndex(system, folder);
                            indexCache.put(ghKey, ghIndex);
                        }
                        String file = bestCoverMatch(it.name, ghIndex);
                        if (file != null) {
                            String path = downloadLibretroCover(it, system, folder, file);
                            if (path != null) return path;
                        }
                    }
                }
            }
        }
        return null;
    }

    /**
     * Likely cover file names: exact title and title without the tags
     * in parentheses + common region/language. Covers, for example,
     * "Beatmania (USA)", "Guitar Hero World Tour (USA) (En,Fr)" and
     * "Hatsune Miku - Project Diva (Japan, Asia)".
     */
    private List<String> coverFileCandidates(String gameName) {
        List<String> out = new ArrayList<String>();
        String stripped = gameName.replaceAll("\\[[^\\]]*\\]", " ")
                .replaceAll("\\([^)]*\\)", " ")
                .replaceAll("\\s+", " ").trim();
        String[] suffixes = {"", " (USA)", " (USA) (En,Fr)", " (USA) (En,Fr,Es)",
                " (World)", " (Europe)", " (Japan, Asia)", " (Japan)",
                " (Europe) (En,Fr,De,Es,It)", " (USA) (En,Es)"};
        addCoverCandidate(out, gameName);
        for (String suffix : suffixes) {
            if (!stripped.isEmpty()) addCoverCandidate(out, stripped + suffix);
        }
        return out;
    }

    private void addCoverCandidate(List<String> out, String title) {
        // Libretro convention: characters illegal in a file name become _.
        String file = title.replaceAll("[&*/:`<>?\\\\|]", "_").trim() + ".png";
        if (!out.contains(file)) out.add(file);
    }

    /** Downloads a cover file from the thumbnail server or from GitHub. */
    private String downloadLibretroCover(Item it, String system, String folder,
                                        String file) {
        String[] bases = {
                "https://thumbnails.libretro.com/" + encodeSegment(system)
                        + "/" + folder + "/",
                "https://raw.githubusercontent.com/libretro-thumbnails/"
                        + libretroRepo(system) + "/master/" + folder + "/"
        };
        for (String base : bases) {
            if (coverCancelled) return null;
            String path = downloadCoverImage(it, base + encodeSegment(file), base);
            if (path != null) return path;
        }
        return null;
    }

    /**
     * Downloads and saves a cover image. On GitHub, regional duplicates
     * may be symlinks served as text with the target name: in that case
     * it follows the target once, in the same folder.
     */
    private String downloadCoverImage(Item it, String url, String folderBase) {
        byte[] bytes = httpGet(url, 2 * 1024 * 1024);
        if (bytes == null) return null;
        Bitmap bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
        if (bmp == null && bytes.length < 512) {
            try {
                String target = new String(bytes, "UTF-8").trim();
                if (target.toLowerCase(Locale.ROOT).endsWith(".png")
                        && !target.contains("\n")) {
                    String file = target.substring(target.lastIndexOf('/') + 1);
                    byte[] targetBytes = httpGet(
                            folderBase + encodeSegment(file), 2 * 1024 * 1024);
                    if (targetBytes != null) {
                        bmp = BitmapFactory.decodeByteArray(
                                targetBytes, 0, targetBytes.length);
                    }
                }
            } catch (Exception ignored) {
            }
        }
        if (bmp == null) return null;
        return saveBitmapInternal(bmp, "cover_" + it.id + ".png", 512);
    }

    /** File list of a Libretro folder (the server's HTML index). */
    private List<String> fetchLibretroIndex(String system, String folder) {
        List<String> files = new ArrayList<String>();
        try {
            String url = "https://thumbnails.libretro.com/"
                    + encodeSegment(system) + "/" + folder + "/";
            byte[] bytes = httpGet(url, 16 * 1024 * 1024);
            if (bytes == null) return files;
            String html = new String(bytes, "UTF-8");
            Matcher m = Pattern.compile("href=[\"']([^\"']+?\\.png)(?:\\?[^\"']*)?[\"']",
                    Pattern.CASE_INSENSITIVE).matcher(html);
            Set<String> seen = new HashSet<String>();
            while (m.find()) {
                String href = m.group(1).replace("&amp;", "&");
                // Accepts a relative or absolute href: the file name is what counts.
                String last = href.substring(href.lastIndexOf('/') + 1);
                String name = URLDecoder.decode(last, "UTF-8");
                if (seen.add(name)) files.add(name);
            }
        } catch (Exception ignored) {
        }
        return files;
    }

    /** Folder index via GitHub (repository tree), if the server fails. */
    private List<String> fetchGithubIndex(String system, String folder) {
        List<String> files = new ArrayList<String>();
        try {
            String url = "https://api.github.com/repos/libretro-thumbnails/"
                    + libretroRepo(system) + "/git/trees/master?recursive=1";
            byte[] bytes = httpGet(url, 24 * 1024 * 1024);
            if (bytes == null) return files;
            String json = new String(bytes, "UTF-8");
            Matcher m = Pattern.compile(
                    "\"path\"\\s*:\\s*\"" + folder + "/([^\"]+\\.png)\"")
                    .matcher(json);
            Set<String> seen = new HashSet<String>();
            while (m.find()) {
                String name = m.group(1).replace("\\/", "/");
                name = name.substring(name.lastIndexOf('/') + 1);
                if (seen.add(name)) files.add(name);
            }
        } catch (Exception ignored) {
        }
        return files;
    }

    private byte[] httpGet(String url, int maxBytes) {
        return httpGet(url, maxBytes, true);
    }

    private byte[] httpGet(String url, int maxBytes, boolean respectCoverCancel) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(15000);
            conn.setRequestProperty("User-Agent", "MARK/13.0 (Android; capas/Steam)");
            if (conn.getResponseCode() != 200) return null;
            InputStream in = conn.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[16384];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
                if (out.size() > maxBytes) return null;
                if (respectCoverCancel && coverCancelled) return null;
            }
            in.close();
            return out.toByteArray();
        } catch (Exception e) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    /** Best cover file for the title, or null if nothing similar. */
    private String bestCoverMatch(String gameName, List<String> files) {
        String gameKey = coverNormalize(gameName);
        if (gameKey.isEmpty()) return null;
        String gameLower = gameName.toLowerCase(Locale.ROOT);
        String best = null;
        double bestScore = 0;
        for (String file : files) {
            String title = baseName(file);
            String key = coverNormalize(title);
            if (key.isEmpty()) continue;
            double score;
            if (key.equals(gameKey)) {
                score = 100;
            } else if (key.startsWith(gameKey + " ") || gameKey.startsWith(key + " ")) {
                score = 82;
            } else {
                double jaccard = tokenJaccard(gameKey, key);
                double ratio = levenshteinRatio(gameKey, key);
                if (jaccard < 0.8 && ratio < 0.88) continue;
                score = Math.max(jaccard, ratio) * 80;
            }
            // Region preference and penalty for demo/prototype.
            String lower = title.toLowerCase(Locale.ROOT);
            if (lower.contains("(usa")) score += 6;
            else if (lower.contains("(world")) score += 5;
            else if (lower.contains("(europe")) score += 4;
            if (gameLower.contains("(usa") && lower.contains("(usa")) score += 4;
            if (gameLower.contains("(europe") && lower.contains("(europe")) score += 4;
            if (gameLower.contains("(japan") && lower.contains("(japan")) score += 4;
            if (lower.contains("demo") || lower.contains("proto")
                    || lower.contains("sample") || lower.contains("beta")) score -= 25;
            if (score > bestScore) {
                bestScore = score;
                best = file;
            }
        }
        return bestScore >= 70 ? best : null;
    }

    private double tokenJaccard(String a, String b) {
        Set<String> sa = new HashSet<String>();
        Set<String> sb = new HashSet<String>();
        for (String t : a.split(" ")) if (!t.isEmpty()) sa.add(t);
        for (String t : b.split(" ")) if (!t.isEmpty()) sb.add(t);
        if (sa.isEmpty() || sb.isEmpty()) return 0;
        int inter = 0;
        for (String t : sa) if (sb.contains(t)) inter++;
        int union = sa.size() + sb.size() - inter;
        return union == 0 ? 0 : (double) inter / union;
    }

    private double levenshteinRatio(String a, String b) {
        int n = a.length();
        int m = b.length();
        if (n == 0 || m == 0) return 0;
        if (Math.abs(n - m) > Math.max(n, m) / 3) return 0;
        int[] prev = new int[m + 1];
        int[] cur = new int[m + 1];
        for (int j = 0; j <= m; j++) prev[j] = j;
        for (int i = 1; i <= n; i++) {
            cur[0] = i;
            for (int j = 1; j <= m; j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
            }
            int[] tmp = prev;
            prev = cur;
            cur = tmp;
        }
        return 1.0 - (double) prev[m] / Math.max(n, m);
    }

    // ------------------------------------------------------------ PC games (GameHub)

    private static final String PKG_GAMEHUB = "com.xiaoji.egggame";
    private static final String PKG_GAMEHUB_ORG = "gamehub.org";
    private static final String PKG_GAMEHUB_LITE = "gamehub.lite";
    private static final String PKG_GAMENATIVE = "app.gamenative";
    private static final String GAME_DETAIL_ACTIVITY =
            "com.xj.landscape.launcher.ui.gamedetail.GameDetailActivity";

    /** Installed GameHub variants, in preference order. */
    private List<String> detectedPcLaunchers() {
        List<String> list = new ArrayList<String>();
        if (isInstalled(PKG_GAMEHUB_LITE)) list.add(Item.LAUNCHER_LITE);
        if (isInstalled(PKG_GAMENATIVE)) list.add(Item.LAUNCHER_GAMENATIVE);
        if (isInstalled(PKG_GAMEHUB) || isInstalled(PKG_GAMEHUB_ORG)) {
            list.add(Item.LAUNCHER_OFFICIAL);
        }
        // Heuristic: another app that looks like GameHub/GameNative.
        if (list.isEmpty()) {
            try {
                for (ApplicationInfo ai : pm.getInstalledApplications(0)) {
                    String pkg = ai.packageName;
                    if (pkg.equals(getPackageName())) continue;
                    CharSequence labelCs = pm.getApplicationLabel(ai);
                    String hay = (pkg + " " + (labelCs != null ? labelCs : ""))
                            .toLowerCase(Locale.ROOT);
                    if (hay.contains("gamehub") || hay.contains("gamenative")
                            || hay.contains("egggame")) {
                        list.add(Item.LAUNCHER_OFFICIAL);
                        break;
                    }
                }
            } catch (Exception ignored) {
            }
        }
        return list;
    }

    private String pcLauncherPkg(String launcher) {
        if (Item.LAUNCHER_LITE.equals(launcher)) return PKG_GAMEHUB_LITE;
        if (Item.LAUNCHER_GAMENATIVE.equals(launcher)) return PKG_GAMENATIVE;
        return gameHubOfficialPackage();
    }

    /** Package of the official GameHub (or a variant that looks like it) installed. */
    private String gameHubOfficialPackage() {
        if (isInstalled(PKG_GAMEHUB)) return PKG_GAMEHUB;
        if (isInstalled(PKG_GAMEHUB_ORG)) return PKG_GAMEHUB_ORG;
        try {
            for (ApplicationInfo ai : pm.getInstalledApplications(0)) {
                String pkg = ai.packageName;
                if (pkg.equals(getPackageName()) || pkg.equals(PKG_GAMEHUB_LITE)
                        || pkg.equals(PKG_GAMENATIVE)
                        || pkg.equals(PKG_GAMEHUB_ORG)) continue;
                CharSequence labelCs = pm.getApplicationLabel(ai);
                String hay = (pkg + " " + (labelCs != null ? labelCs : ""))
                        .toLowerCase(Locale.ROOT);
                if (hay.contains("gamehub") || hay.contains("egggame")) return pkg;
            }
        } catch (Exception ignored) {
        }
        return PKG_GAMEHUB;
    }

    private String pcLauncherLabel(String launcher) {
        if (Item.LAUNCHER_LITE.equals(launcher)) return "GameHub Lite";
        if (Item.LAUNCHER_GAMENATIVE.equals(launcher)) return "GameNative";
        if (Item.LAUNCHER_OFFICIAL.equals(launcher)) return "GameHub (oficial)";
        if (Item.LAUNCHER_OPEN.equals(launcher)) return "Só abrir o GameHub";
        return "Automático";
    }

    private String pcLauncherDisplayName(Item it) {
        if (it.launcher == null || Item.LAUNCHER_AUTO.equals(it.launcher)) {
            String auto = resolvePcLauncher(it);
            return "automático" + (auto != null ? " (" + pcLauncherLabel(auto) + ")" : "");
        }
        return pcLauncherLabel(it.launcher);
    }

    /** Launcher that opens this PC game; null if no GameHub is installed. */
    private String resolvePcLauncher(Item it) {
        List<String> detected = detectedPcLaunchers();
        if (it.launcher != null && !Item.LAUNCHER_AUTO.equals(it.launcher)) {
            if (Item.LAUNCHER_OPEN.equals(it.launcher)) {
                // Old choice removed in v12: official if there is one.
                if (detected.contains(Item.LAUNCHER_OFFICIAL)) {
                    return Item.LAUNCHER_OFFICIAL;
                }
                return detected.isEmpty() ? null : detected.get(0);
            }
            if (detected.contains(it.launcher)) return it.launcher;
            // Chosen but not installed: falls back to automatic.
        }
        if (detected.isEmpty()) return null;
        // GameNative only opens Steam games; without an AppID, prefers another variant.
        if ((it.steamAppId == null || it.steamAppId.isEmpty())
                && detected.get(0).equals(Item.LAUNCHER_GAMENATIVE)
                && detected.size() > 1) {
            return detected.get(1);
        }
        return detected.get(0);
    }

    private void showPcLauncherDialog(final Item it) {
        final String[] values = {
                Item.LAUNCHER_AUTO, Item.LAUNCHER_OFFICIAL, Item.LAUNCHER_LITE,
                Item.LAUNCHER_GAMENATIVE, Item.LAUNCHER_OPEN
        };
        String[] labels = new String[values.length];
        for (int i = 0; i < values.length; i++) {
            String label = pcLauncherLabel(values[i]);
            if (!Item.LAUNCHER_AUTO.equals(values[i])
                    && !Item.LAUNCHER_OPEN.equals(values[i])
                    && !isInstalled(pcLauncherPkg(values[i]))) {
                label += " (não instalado)";
            }
            labels[i] = (values[i].equals(it.launcher) ? "✓ " : "") + label;
        }
        new AlertDialog.Builder(this)
                .setTitle("Abrir \"" + it.name + "\" com")
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        it.launcher = values[which];
                        saveItems();
                        toast("Lançador de \"" + it.name + "\": "
                                + pcLauncherLabel(values[which]) + ".");
                    }
                })
                .show();
    }

    private void showPcIdsDialog(final Item it) {
        LinearLayout box = dialogBox();
        box.addView(text("Steam AppID (número da loja Steam)", 12, MUTED, false));
        final EditText steam = dialogField("Steam AppID", true);
        steam.setText(it.steamAppId);
        box.addView(steam);
        box.addView(text("ID local / Epic / GOG no GameHub (se souber)", 12, MUTED, false));
        final EditText local = dialogField("ID local (opcional)", false);
        local.setText(it.localGameId);
        box.addView(local);
        new AlertDialog.Builder(this)
                .setTitle("IDs de \"" + it.name + "\"")
                .setView(scrollableDialog(box))
                .setPositiveButton("Salvar", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        it.steamAppId = steam.getText().toString().trim();
                        it.localGameId = local.getText().toString().trim();
                        saveItems();
                        toast("IDs de \"" + it.name + "\" salvos.");
                        if (!it.steamAppId.isEmpty()
                                && (it.coverPath == null || it.coverPath.isEmpty())) {
                            downloadSteamCover(it);
                        }
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    /**
     * Adding a GameHub game the simplest way: one field with the name
     * and one button. Cover and AppID come on their own from Steam when
     * possible; if not found, the game is added anyway. No ID, type or
     * explanation on this path (advanced stays on long press).
     */
    private void showPcGameMenu() {
        LinearLayout box = dialogBox();
        final EditText input = dialogField(
                "Nome do jogo (ex.: Bomb Rush Cyberfunk)", false);
        input.setImeOptions(EditorInfo.IME_ACTION_DONE);
        box.addView(input);

        final TextView addButton = dialogButton("Adicionar", true);
        box.addView(addButton, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Adicionar jogo do GameHub")
                .setView(scrollableDialog(box))
                .setNegativeButton("Cancelar", null)
                .create();

        final Runnable doAdd = new Runnable() {
            @Override public void run() {
                final String typed = input.getText().toString().trim();
                if (typed.isEmpty()) {
                    toast("Digite o nome do jogo.");
                    focusWithKeyboard(input);
                    return;
                }
                hideKeyboard();
                if (dialog.isShowing()) dialog.dismiss();
                Item existing = findPcItem(typed, "");
                if (existing != null) {
                    toast("\"" + existing.name + "\" já está no Hub.");
                    return;
                }
                // Added right away, with the name only. Cover and AppID come on
                // their own from Steam in the background, without blocking adding.
                final Item added = addPcItem(typed, "", "");
                enrichPcItemFromSteam(added, typed);
                maybeShowGameHubAutoGuide();
            }
        };
        addButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { doAdd.run(); }
        });
        input.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_DONE
                        || actionId == EditorInfo.IME_ACTION_SEARCH) {
                    doAdd.run();
                    return true;
                }
                return false;
            }
        });

        dialog.show();
        focusWithKeyboard(input);
    }

    /** Searches for cover/AppID on Steam in the background and completes the item. */
    private void enrichPcItemFromSteam(final Item it, final String typed) {
        if (it == null) return;
        new Thread(new Runnable() {
            @Override public void run() {
                final SteamResult best = bestSteamResult(
                        typed, fetchSteamResults(typed));
                if (best == null) return;
                mainHandler.post(new Runnable() {
                    @Override public void run() {
                        Item duplicate = findPcItem(best.name, best.appId);
                        if (duplicate != null && duplicate != it) return;
                        it.name = best.name;
                        it.steamAppId = best.appId;
                        saveItems();
                        refreshHubGrid();
                        if (!hasCoverFile(it)) downloadSteamCover(it);
                    }
                });
            }
        }).start();
    }

    /** PC game already in the library, by AppID or by normalized name. */
    private Item findPcItem(String name, String steamAppId) {
        String wanted = coverNormalize(name);
        for (Item it : items) {
            if (!Item.TYPE_PC.equals(it.type)) continue;
            if (steamAppId != null && !steamAppId.isEmpty()
                    && steamAppId.equals(it.steamAppId)) return it;
            if (!wanted.isEmpty() && wanted.equals(coverNormalize(it.name))) {
                return it;
            }
        }
        return null;
    }

    /** Steam result that best matches the typed name. */
    private SteamResult bestSteamResult(String typed, List<SteamResult> results) {
        if (results == null || results.isEmpty()) return null;
        String wanted = coverNormalize(typed);
        SteamResult best = null;
        int bestScore = -1;
        for (SteamResult r : results) {
            String candidate = coverNormalize(r.name);
            int score;
            if (candidate.equals(wanted)) score = 100;
            else if (candidate.contains(wanted) || wanted.contains(candidate)) {
                score = 80;
            } else {
                score = (int) Math.round(60.0 * Math.max(tokenJaccard(wanted, candidate), levenshteinRatio(wanted, candidate)));
            }
            if (score > bestScore) {
                bestScore = score;
                best = r;
            }
        }
        // With no decent match, do not invent one: added with the typed name only.
        return bestScore >= 45 ? best : null;
    }

    private static class SteamResult {
        String name;
        String appId;
    }

    /** Searches the Steam store (network; call off the main thread). */
    private List<SteamResult> fetchSteamResults(String term) {
        List<SteamResult> results = new ArrayList<SteamResult>();
        try {
            String url = "https://store.steampowered.com/api/storesearch/?term="
                    + URLEncoder.encode(term, "UTF-8")
                    + "&l=portuguese&cc=BR";
            byte[] bytes = httpGet(url, 1024 * 1024, false);
            if (bytes != null) {
                JSONObject root = new JSONObject(new String(bytes, "UTF-8"));
                JSONArray itemsArr = root.optJSONArray("items");
                if (itemsArr != null) {
                    for (int i = 0; i < itemsArr.length() && results.size() < 20; i++) {
                        JSONObject o = itemsArr.getJSONObject(i);
                        SteamResult r = new SteamResult();
                        r.name = o.optString("name", "");
                        r.appId = String.valueOf(o.optLong("id", 0));
                        if (!r.name.isEmpty() && !"0".equals(r.appId)) results.add(r);
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return results;
    }

    /** Adds a PC game (without duplicating by AppID); downloads the Steam cover. */
    private Item addPcItem(String name, String steamAppId, String localGameId) {
        if (steamAppId != null && !steamAppId.isEmpty()) {
            for (Item it : items) {
                if (Item.TYPE_PC.equals(it.type) && steamAppId.equals(it.steamAppId)) {
                    toast("\"" + it.name + "\" já está no Hub.");
                    return it;
                }
            }
        }
        Item it = new Item();
        it.type = Item.TYPE_PC;
        it.system = Item.SYS_PC;
        it.name = name;
        it.steamAppId = steamAppId != null ? steamAppId : "";
        it.localGameId = localGameId != null ? localGameId : "";
        it.launcher = Item.LAUNCHER_AUTO;
        items.add(it);
        saveItems();
        refreshHubGrid();
        toast("\"" + it.name + "\" entrou no Hub, senhor Stark.");
        if (!it.steamAppId.isEmpty()) downloadSteamCover(it);
        return it;
    }

    /** Official Steam cover (vertical library, with fallbacks). */
    private void downloadSteamCover(final Item it) {
        if (it.coverOriginal) return; // user restored it: do not download on its own
        if (it.steamAppId == null || it.steamAppId.isEmpty()) return;
        new Thread(new Runnable() {
            @Override
            public void run() {
                String path = fetchSteamCover(it, false);
                if (path == null || it.coverOriginal) return;
                it.coverPath = path;
                it.coverSource = "steam";
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        saveItems();
                        coverCache.clear();
                        refreshHubGrid();
                    }
                });
            }
        }).start();
    }

    private String fetchSteamCover(Item it, boolean respectCoverCancel) {
        if (it.steamAppId == null || it.steamAppId.isEmpty()) return null;
        return fetchSteamCoverByAppId(it, it.steamAppId, respectCoverCancel);
    }

    private String fetchSteamCoverByAppId(Item it, String appId,
                                          boolean respectCoverCancel) {
        String[] kinds = {"library_600x900.jpg", "capsule_616x353.jpg", "header.jpg"};
        for (String kind : kinds) {
            String url = "https://cdn.cloudflare.steamstatic.com/steam/apps/"
                    + appId + "/" + kind;
            byte[] bytes = httpGet(url, 3 * 1024 * 1024, respectCoverCancel);
            if (bytes == null) continue;
            Bitmap bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
            if (bmp == null) continue;
            return saveBitmapInternal(bmp, "cover_" + it.id + ".png", 512);
        }
        return null;
    }

    /**
     * PC game without an AppID (local/Epic): looks up the cover by name on
     * Steam, without saving the AppID — how the game opens does not change.
     */
    private String fetchPcCoverByName(Item it) {
        String gameKey = coverNormalize(it.name);
        if (gameKey.isEmpty()) return null;
        for (SteamResult r : fetchSteamResults(it.name)) {
            if (coverCancelled) return null;
            if (coverNormalize(r.name).equals(gameKey)) {
                return fetchSteamCoverByAppId(it, r.appId, true);
            }
        }
        return null;
    }

    /** Opens the PC game in the detected/chosen GameHub variant. */
    private void launchPcGame(final Item it) {
        String launcher = resolvePcLauncher(it);
        if (launcher == null) {
            toast("Nenhum GameHub instalado para abrir \"" + it.name + "\".");
            return;
        }
        // v12: "just open GameHub" no longer exists as an option; a PC game
        // opens via the home-screen shortcut (official) or directly (Lite/
        // GameNative). Old items with that choice follow the normal route.
        boolean onlyOpen = false;
        if (!onlyOpen && Item.LAUNCHER_LITE.equals(launcher)) {
            Intent intent = new Intent("gamehub.lite.LAUNCH_GAME");
            intent.setComponent(new ComponentName(PKG_GAMEHUB_LITE, GAME_DETAIL_ACTIVITY));
            if (it.steamAppId != null && !it.steamAppId.isEmpty()) {
                intent.putExtra("steamAppId", it.steamAppId);
            }
            if (it.localGameId != null && !it.localGameId.isEmpty()) {
                intent.putExtra("localGameId", it.localGameId);
            }
            intent.putExtra("autoStartGame", true);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try {
                GameHubAutoService.armReturnBall(
                        this, PKG_GAMEHUB_LITE, it.name);
                startActivity(intent);
                markUsed(it);
                return;
            } catch (Exception ignored) {
            }
        } else if (!onlyOpen && Item.LAUNCHER_GAMENATIVE.equals(launcher)
                && it.steamAppId != null && !it.steamAppId.isEmpty()) {
            try {
                Intent intent = new Intent("app.gamenative.LAUNCH_GAME");
                intent.setComponent(new ComponentName(PKG_GAMENATIVE,
                        "app.gamenative.MainActivity"));
                intent.putExtra("app_id", Integer.parseInt(it.steamAppId));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                GameHubAutoService.armReturnBall(
                        this, PKG_GAMENATIVE, it.name);
                startActivity(intent);
                markUsed(it);
                return;
            } catch (Exception ignored) {
            }
        } else if (!onlyOpen && Item.LAUNCHER_OFFICIAL.equals(launcher)) {
            // Main route via the home-screen shortcut. With automatic
            // opening running, it arms the service and does NOT open
            // GameHub: the service goes to the home screen, taps the
            // shortcut GameHub created and, when the shortcut opens
            // GameHub, continues until it taps Play (v11). It is always via
            // the shortcut (v12): old items with the option off too.
            // With no home-screen shortcut, the internal fallback opens inside
            // GameHub.
            // v17, console mode: M.A.R.K IS the home screen, so the
            // GameHub shortcut is not on its grid — going to the home
            // screen would land on its own grid (loop). In this mode
            // the route is straight from inside GameHub: it arms the
            // automation without a shortcut, opens GameHub and it looks
            // for the game and taps Play in there, with an on-screen notice (nothing silent).
            boolean consoleOn = isDefaultHomeApp();
            if (GameHubAutoService.isRunning()) {
                it.homeShortcut = !consoleOn;
                expectExternalReturn = true;
                GameHubAutoService.armReturnBall(this,
                        gameHubOfficialPackage(), it.name);
                GameHubAutoService.arm(this, it.name, it.steamAppId,
                        gameHubOfficialPackage(), false, !consoleOn);
                markUsed(it);
                if (consoleOn) {
                    toast("Modo console: abrindo \"" + it.name
                            + "\" por dentro do GameHub.");
                    if (!openPcLauncherApp(Item.LAUNCHER_OFFICIAL)) {
                        GameHubAutoService.clearPending(this);
                        toast("Não consegui abrir o GameHub.");
                    }
                }
            } else if (isGameHubAutoConfigured()) {
                // Turned on in settings, but the service is not
                // running: honest guidance instead of pretending it will open.
                showGameHubAutoGuide(it);
            } else if (tryOfficialGameHub(it)) {
                GameHubAutoService.armReturnBall(this,
                        gameHubOfficialPackage(), it.name);
                markUsed(it);
            } else {
                showGameHubAutoGuide(it);
            }
            return;
        }
        if (openPcLauncherApp(launcher)) {
            GameHubAutoService.armReturnBall(
                    this, pcLauncherPkg(launcher), it.name);
            markUsed(it);
        } else {
            toast("Não consegui abrir \"" + it.name + "\".");
        }
    }

    /**
     * Tries to open directly in the official GameHub. Its game screen
     * historically is not exported: SecurityException is expected and
     * handled by the caller.
     */
    private boolean tryOfficialGameHub(Item it) {
        boolean hasSteam = it.steamAppId != null && !it.steamAppId.isEmpty();
        boolean hasLocal = it.localGameId != null && !it.localGameId.isEmpty();
        if (!hasSteam && !hasLocal) return false;
        List<Intent> attempts = new ArrayList<Intent>();
        String[] actions = {"gamehub.lite.LAUNCH_GAME", Intent.ACTION_MAIN, Intent.ACTION_VIEW};
        for (String action : actions) {
            Intent intent = new Intent(action);
            intent.setComponent(new ComponentName(gameHubOfficialPackage(), GAME_DETAIL_ACTIVITY));
            if (hasSteam) intent.putExtra("steamAppId", it.steamAppId);
            if (hasLocal) intent.putExtra("localGameId", it.localGameId);
            intent.putExtra("autoStartGame", true);
            intent.putExtra("type", hasSteam ? "steam" : "local");
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            attempts.add(intent);
        }
        if (hasSteam) {
            try {
                Intent intent = new Intent(Intent.ACTION_MAIN);
                intent.setComponent(new ComponentName(gameHubOfficialPackage(), GAME_DETAIL_ACTIVITY));
                intent.putExtra("steamAppId", Integer.parseInt(it.steamAppId));
                intent.putExtra("autoStartGame", true);
                intent.putExtra("type", 0);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                attempts.add(intent);
            } catch (Exception ignored) {
            }
        }
        for (Intent intent : attempts) {
            try {
                startActivity(intent);
                return true;
            } catch (Exception ignored) {
                // SecurityException/ActivityNotFound: tries the next way.
            }
        }
        return false;
    }

    private boolean openPcLauncherApp(String launcher) {
        Intent intent = pm.getLaunchIntentForPackage(pcLauncherPkg(launcher));
        if (intent == null) return false;
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(intent);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Is M.A.R.K's accessibility service really running? */
    private boolean isGameHubAutoEnabled() {
        return GameHubAutoService.isRunning();
    }

    /** Is it turned on in settings, even if the service did not respond? */
    private boolean isGameHubAutoConfigured() {
        if (GameHubAutoService.isRunning()) return true;
        try {
            String enabled = Settings.Secure.getString(getContentResolver(),
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (enabled == null) return false;
            String mine = new ComponentName(this, GameHubAutoService.class)
                    .flattenToString();
            String mineShort = new ComponentName(this, GameHubAutoService.class)
                    .flattenToShortString();
            for (String part : enabled.split(":")) {
                if (part.equalsIgnoreCase(mine)
                        || part.equalsIgnoreCase(mineShort)) return true;
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    private String gameHubAutoStateLabel() {
        if (GameHubAutoService.isRunning()) return "ligada";
        if (isGameHubAutoConfigured()) return "não respondeu";
        return "desligada";
    }

    /** When adding the first official GameHub game, offers to enable it. */
    private void maybeShowGameHubAutoGuide() {
        if (isGameHubAutoEnabled()) return;
        if (!detectedPcLaunchers().contains(Item.LAUNCHER_OFFICIAL)) return;
        if (prefs.getBoolean("gamehub_auto_guide_shown", false)) return;
        prefs.edit().putBoolean("gamehub_auto_guide_shown", true).apply();
        showGameHubAutoGuide(null);
    }

    /**
     * Short enabling guide. With a pending game, it arms the opening or
     * the teaching to continue on its own as soon as the service turns
     * on. pendingTeach: 0 opening, 1 teach in GameHub, 2 teach shortcut.
     */
    private void showGameHubAutoGuide(final Item pendingGame) {
        showGameHubAutoGuide(pendingGame, 0);
    }

    private void showGameHubAutoGuide(final Item pendingGame,
                                      final int pendingTeach) {
        if (isGameHubAutoEnabled()) {
            boolean consoleOn = isDefaultHomeApp();
            new AlertDialog.Builder(this)
                    .setTitle("Abertura automática: ligada")
                    .setView(dialogMessage(consoleOn
                            ? "No modo console, tocando num jogo do "
                                    + "GameHub, o M.A.R.K abre o GameHub e "
                                    + "procura o jogo e o botão Jogar lá "
                                    + "dentro (o atalho do GameHub não "
                                    + "fica na grade do M.A.R.K). Se não "
                                    + "abrir sozinho, segure o jogo na "
                                    + "grade e use \"Ensinar abertura no "
                                    + "GameHub\"."
                            : "Tocando num jogo do GameHub, o "
                                    + "M.A.R.K vai à tela inicial e toca no atalho "
                                    + "que o GameHub criou para o jogo, para ele "
                                    + "abrir direto. Se não achar o atalho, abre "
                                    + "dentro do GameHub como reserva. Só age nessa "
                                    + "abertura, na tela inicial e no GameHub.\n\n"
                                    + "Se o jogo não tem atalho na tela inicial, "
                                    + "crie um no GameHub em Adicionar à área de "
                                    + "trabalho/Desktop. Se mesmo assim não abrir, "
                                    + "segure o jogo na grade e use \"Ensinar "
                                    + "atalho da tela inicial\"."))
                    .setPositiveButton("Abrir configurações",
                            new DialogInterface.OnClickListener() {
                                @Override
                                public void onClick(DialogInterface d, int w) {
                                    openAccessibilitySettings();
                                }
                            })
                    .setNegativeButton("Fechar", null)
                    .show();
            return;
        }
        boolean configured = isGameHubAutoConfigured();
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(configured
                        ? "Abertura automática não respondeu"
                        : "Abrir direto pelo atalho")
                .setView(dialogMessage(configured
                        ? "Ela está ligada nas configurações, mas o serviço "
                                + "do M.A.R.K não está rodando agora. Toque em "
                                + "Abrir configurações, desligue e ligue de "
                                + "novo \"Abertura automática do M.A.R.K\" "
                                + "em Apps instalados."
                        : "Para abrir direto, ative a abertura "
                                + "automática do M.A.R.K:\n\n"
                                + "1. Toque em Ativar\n"
                                + "2. Apps instalados → M.A.R.K → Ativar\n\n"
                                + (isDefaultHomeApp()
                                        ? "No modo console, ela abre o "
                                                + "GameHub e toca no jogo e "
                                                + "em Jogar lá dentro. "
                                        : "Ela vai à tela inicial e toca "
                                                + "no atalho que o GameHub "
                                                + "criou para o jogo. ")
                                + "Se o Android travar: Informações do "
                                + "app → ⋮ → Permitir configurações "
                                + "restritas."))
                .setPositiveButton(configured ? "Abrir configurações" : "Ativar",
                        new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        if (pendingGame != null) {
                            if (pendingTeach == 2) {
                                GameHubAutoService.armTeachHome(
                                        MainActivity.this,
                                        pendingGame.name, pendingGame.steamAppId,
                                        gameHubOfficialPackage(), true);
                            } else if (pendingTeach == 1) {
                                GameHubAutoService.armTeach(MainActivity.this,
                                        pendingGame.name, pendingGame.steamAppId,
                                        gameHubOfficialPackage(), true);
                            } else {
                                // Console mode: no shortcut route.
                                GameHubAutoService.arm(MainActivity.this,
                                        pendingGame.name, pendingGame.steamAppId,
                                        gameHubOfficialPackage(), true,
                                        !isDefaultHomeApp());
                            }
                            markUsed(pendingGame);
                        }
                        openAccessibilitySettings();
                    }
                })
                .setNegativeButton("Agora não", null);
        if (pendingGame != null) {
            builder.setNeutralButton("Abrir o GameHub",
                    new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface d, int w) {
                            if (openPcLauncherApp(Item.LAUNCHER_OFFICIAL)) {
                                markUsed(pendingGame);
                            } else {
                                toast("Não consegui abrir o GameHub.");
                            }
                        }
                    });
        }
        builder.show();
    }

    /**
     * Teach shortcut: goes to the home screen and records the user's tap on
     * the game shortcut (page turns/drawer are also recorded steps).
     */
    private void startTeachHomeShortcut(final Item it) {
        if (isDefaultHomeApp()) {
            // Console mode: there is no GameHub shortcut on the M.A.R.K
            // grid to teach. Offer teaching inside
            // GameHub (or turning console mode off and teaching the shortcut).
            new AlertDialog.Builder(this)
                    .setTitle(it.name)
                    .setView(dialogMessage("No modo console, o atalho do "
                            + "GameHub não fica na grade do M.A.R.K, "
                            + "então não dá para ensinar o atalho aqui.\n\n"
                            + "Dá para ensinar a abertura dentro do "
                            + "GameHub: você toca no jogo e em Jogar uma "
                            + "vez e eu memorizo."))
                    .setPositiveButton("Ensinar no GameHub",
                            new DialogInterface.OnClickListener() {
                                @Override
                                public void onClick(DialogInterface d, int w) {
                                    startTeachGameHub(it);
                                }
                            })
                    .setNeutralButton("Modo console",
                            new DialogInterface.OnClickListener() {
                                @Override
                                public void onClick(DialogInterface d, int w) {
                                    showConsoleModeDialog();
                                }
                            })
                    .setNegativeButton("Agora não", null)
                    .show();
            return;
        }
        if (!isGameHubAutoEnabled()) {
            showGameHubAutoGuide(it, 2);
            return;
        }
        expectExternalReturn = true;
        GameHubAutoService.armTeachHome(this, it.name, it.steamAppId,
                gameHubOfficialPackage(), false);
        // The service calls the home screen and shows the teach panel.
    }

    /**
     * Teach opening in GameHub (fallback): opens GameHub and records the
     * user's taps (game, then Play).
     */
    private void startTeachGameHub(final Item it) {
        if (!isGameHubAutoEnabled()) {
            showGameHubAutoGuide(it, 1);
            return;
        }
        GameHubAutoService.armTeach(this, it.name, it.steamAppId,
                gameHubOfficialPackage(), false);
        if (!openPcLauncherApp(Item.LAUNCHER_OFFICIAL)) {
            GameHubAutoService.clearPending(this);
            toast("Não consegui abrir o GameHub.");
        }
    }

    /** On returning to M.A.R.K: teach result / offer after a failure. */
    private void checkGameHubAutoResults() {
        if (isFinishing() || onPickerScreen || !hasWindowFocus()) return;
        String teach = GameHubAutoService.consumeTeachResult(this);
        if (teach != null && !teach.isEmpty()) {
            if (teach.startsWith("ok:")) {
                toast("Aprendi \"" + teach.substring(3)
                        + "\". Toque nele para testar.");
            } else if (teach.startsWith("fail:")) {
                toast("Não gravei nenhum toque de \""
                        + teach.substring(5) + "\".");
            }
            return;
        }
        final String[] offer = GameHubAutoService.consumeFailureOffer(this);
        if (offer == null) return;
        final Item it = findPcItem(offer[0], offer[1]);
        if (it == null) return;
        final boolean consoleOn = isDefaultHomeApp();
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(it.name)
                .setView(dialogMessage(consoleOn
                        ? "Não consegui abrir sozinho por dentro do "
                                + "GameHub (no modo console não há atalho "
                                + "na grade). Quer me ensinar uma vez? "
                                + "Você toca no jogo e em Jogar dentro do "
                                + "GameHub e eu memorizo o caminho."
                        : "Não consegui abrir sozinho. "
                                + "Quer me ensinar uma vez? Você toca no atalho "
                                + "do jogo na tela inicial e eu memorizo onde ele "
                                + "fica. Se o jogo não tem atalho, crie um no "
                                + "GameHub em Adicionar à área de trabalho/Desktop."))
                .setPositiveButton(consoleOn
                                ? "Ensinar no GameHub" : "Ensinar atalho",
                        new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface d, int w) {
                                if (consoleOn) startTeachGameHub(it);
                                else startTeachHomeShortcut(it);
                            }
                        })
                .setNegativeButton("Agora não", null);
        builder.show();
    }

    /** Local summary of the last automatic opening, with a Copy button. */
    private void showGameHubDiagnostic() {
        final String text = GameHubAutoService.diagnosticText(this);
        new AlertDialog.Builder(this)
                .setTitle("Diagnóstico da abertura")
                .setView(dialogMessage(text))
                .setPositiveButton("Copiar", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        try {
                            ClipboardManager clipboard = (ClipboardManager)
                                    getSystemService(CLIPBOARD_SERVICE);
                            if (clipboard != null) {
                                clipboard.setPrimaryClip(ClipData.newPlainText(
                                        "Diagnóstico M.A.R.K", text));
                                toast("Diagnóstico copiado. "
                                        + "É só colar na conversa.");
                            }
                        } catch (Exception e) {
                            toast("Não consegui copiar o diagnóstico.");
                        }
                    }
                })
                .setNegativeButton("Fechar", null)
                .show();
    }

    private void openAccessibilitySettings() {
        try {
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        } catch (Exception e) {
            try {
                startActivity(new Intent(Settings.ACTION_SETTINGS));
            } catch (Exception ignored) {
                toast("Abra Configurações → Acessibilidade → Apps instalados.");
            }
        }
    }

    // ------------------------------------------------------------ old shortcuts

    private boolean isGameHubPackage(String pkg) {
        return PKG_GAMEHUB.equals(pkg) || PKG_GAMEHUB_ORG.equals(pkg)
                || PKG_GAMEHUB_LITE.equals(pkg)
                || PKG_GAMENATIVE.equals(pkg);
    }

    /**
     * Item imported in the v4 home-screen mode. That mode was removed in v5
     * (it trapped the user, who could not uncheck it), so the shortcut no
     * longer opens from here: warn clearly and offer the new path.
     */
    private void launchHomeShortcut(final Item it) {
        new AlertDialog.Builder(this)
                .setTitle(it.name)
                .setView(dialogMessage("Este item é antigo. Adicione o jogo "
                        + "de novo pelo nome, ou remova este item."))
                .setPositiveButton("Adicionar jogo do GameHub",
                        new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface d, int w) {
                                showPcGameMenu();
                            }
                        })
                .setNeutralButton("Remover item",
                        new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface d, int w) {
                                items.remove(it);
                                saveItems();
                                refreshHubGrid();
                                toast(it.name + " saiu do Hub.");
                            }
                        })
                .setNegativeButton("Fechar", null)
                .show();
    }

    // ------------------------------------------------------------ skins

    private void showSkinDialog() {
        final String[] labels = {
                "Grafite", "Névoa (animada)", "Partículas (animada)",
                "Grade (animada)", "Aurora escura (animada)",
                "Imagem própria", "Imagem própria + partículas"
        };
        final String[] values = {
                BackgroundView.SKIN_GRAPHITE, BackgroundView.SKIN_FOG,
                BackgroundView.SKIN_PARTICLES, BackgroundView.SKIN_GRID,
                BackgroundView.SKIN_AURORA, BackgroundView.SKIN_CUSTOM,
                BackgroundView.SKIN_CUSTOM_PARTICLES
        };
        String current = prefs.getString("skin", BackgroundView.SKIN_GRAPHITE);
        String[] shown = new String[labels.length];
        for (int i = 0; i < labels.length; i++) {
            shown[i] = (values[i].equals(current) ? "✓ " : "") + labels[i];
        }
        new AlertDialog.Builder(this)
                .setTitle("Skin do fundo")
                .setItems(shown, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String skin = values[which];
                        boolean custom = BackgroundView.SKIN_CUSTOM.equals(skin)
                                || BackgroundView.SKIN_CUSTOM_PARTICLES.equals(skin);
                        prefs.edit().putString("skin", skin).apply();
                        if (custom) {
                            pickImage(REQ_BACKGROUND);
                        } else if (backgroundView != null) {
                            backgroundView.setSkin(skin, backgroundBitmap);
                        }
                    }
                })
                .show();
    }

    // ------------------------------------------------------------ images

    private void pickImage(int requestCode) {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        try {
            startActivityForResult(intent, requestCode);
        } catch (Exception e) {
            toast("Não consegui abrir o seletor de imagens.");
        }
    }

    /** Copies the chosen image to internal storage, downscaled. */
    private String copyImageInternal(Uri uri, String fileName, int maxSize) {
        InputStream in = null;
        try {
            in = getContentResolver().openInputStream(uri);
            if (in == null) return null;
            Bitmap bmp = BitmapFactory.decodeStream(in);
            if (bmp == null) return null;
            return saveBitmapInternal(bmp, fileName, maxSize);
        } catch (Exception e) {
            return null;
        } finally {
            if (in != null) {
                try { in.close(); } catch (Exception ignored) {}
            }
        }
    }

    private String saveBitmapInternal(Bitmap bmp, String fileName, int maxSize) {
        try {
            Bitmap out = bmp;
            int largest = Math.max(bmp.getWidth(), bmp.getHeight());
            if (largest > maxSize) {
                float scale = (float) maxSize / largest;
                out = Bitmap.createScaledBitmap(bmp,
                        Math.max(1, Math.round(bmp.getWidth() * scale)),
                        Math.max(1, Math.round(bmp.getHeight() * scale)), true);
            }
            File dir = new File(getFilesDir(), "covers");
            if (!dir.exists()) dir.mkdirs();
            File file = new File(dir, fileName);
            FileOutputStream fos = new FileOutputStream(file);
            out.compress(Bitmap.CompressFormat.PNG, 100, fos);
            fos.close();
            return file.getAbsolutePath();
        } catch (Exception e) {
            return null;
        }
    }

    // ------------------------------------------------------------ results

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_HOME_ROLE
                || requestCode == REQ_HOME_SETTINGS) {
            // The role may take a moment to take effect: check right
            // after and report the real state.
            mainHandler.postDelayed(new Runnable() {
                @Override public void run() { onConsoleFlowReturned(); }
            }, 350L);
            return;
        }
        if (requestCode == REQ_PICK_SHORTCUT_ACTIVITY) {
            if (resultCode == RESULT_OK) onShortcutActivityPicked(data);
            return;
        }
        if (requestCode == REQ_CREATE_SHORTCUT) {
            if (resultCode == RESULT_OK) onShortcutCreated(data);
            else toast("Nenhum atalho foi importado.");
            return;
        }
        if (resultCode != RESULT_OK || data == null || data.getData() == null) {
            if (requestCode == REQ_BACKGROUND) {
                // Cancelled the image: keeps the previous skin if there is no saved image.
                String bgPath = prefs.getString("skin_image", "");
                if (bgPath == null || bgPath.isEmpty()) {
                    prefs.edit().putString("skin", BackgroundView.SKIN_GRAPHITE).apply();
                    if (backgroundView != null) {
                        backgroundView.setSkin(BackgroundView.SKIN_GRAPHITE, null);
                    }
                } else if (backgroundView != null) {
                    backgroundView.setSkin(
                            prefs.getString("skin", BackgroundView.SKIN_CUSTOM), backgroundBitmap);
                }
            }
            return;
        }
        Uri uri = data.getData();
        if (requestCode == REQ_FOLDER) {
            onFolderPicked(uri);
        } else if (requestCode == REQ_COVER) {
            Item it = pendingCoverItemId != null ? findItem(pendingCoverItemId) : null;
            pendingCoverItemId = null;
            if (it != null) {
                String path = copyImageInternal(uri,
                        "cover_" + it.id + "_" + System.currentTimeMillis() + ".png", 512);
                if (path != null) {
                    it.coverPath = path;
                    it.coverSource = "manual";
                    it.coverOriginal = false;
                    coverCache.remove(path);
                    saveItems();
                    refreshHubGrid();
                    toast("Capa de \"" + it.name + "\" atualizada.");
                } else {
                    toast("Não consegui usar essa imagem.");
                }
            }
        } else if (requestCode == REQ_BACKGROUND) {
            String path = copyImageInternal(uri, "background.png", 1600);
            if (path != null) {
                prefs.edit().putString("skin_image", path).apply();
                backgroundBitmap = BitmapFactory.decodeFile(path);
                String skin = prefs.getString("skin", BackgroundView.SKIN_CUSTOM);
                if (backgroundView != null) backgroundView.setSkin(skin, backgroundBitmap);
                toast("Fundo atualizado, senhor Stark.");
            } else {
                toast("Não consegui usar essa imagem.");
            }
        }
    }
}
