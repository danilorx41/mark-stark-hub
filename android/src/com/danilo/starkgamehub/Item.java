package com.danilo.starkgamehub;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.UUID;

/** A library item: app, shortcut, ROM game, PC game (GameHub) or
 *  home-screen shortcut imported in launcher mode. */
class Item {
    static final String TYPE_APP = "app";
    static final String TYPE_SHORTCUT = "shortcut";
    static final String TYPE_ROM = "rom";
    static final String TYPE_PC = "pc";
    static final String TYPE_HOME_SHORTCUT = "home_shortcut";

    static final String SYS_APP = "APP";
    static final String SYS_SHORTCUT = "ATALHO";
    static final String SYS_PSP = "PSP";
    static final String SYS_PS2 = "PS2";
    static final String SYS_3DS = "3DS";
    static final String SYS_PC = "PC";
    static final String SYS_GAME = "JOGO";
    // The other universal-catalog systems (Catalog.java): PS1, NDS,
    // GBA, GBC, GB, SNES, NES, N64, GC, WII, MD, 32X, SMS, SATURN, DC.
    // The stored id is the catalog id; the display name comes from it.

    // PC game launchers (GameHub and variants).
    static final String LAUNCHER_AUTO = "auto";
    static final String LAUNCHER_OFFICIAL = "official";
    static final String LAUNCHER_LITE = "lite";
    static final String LAUNCHER_GAMENATIVE = "gamenative";
    static final String LAUNCHER_OPEN = "open"; // only opens GameHub

    String id = UUID.randomUUID().toString();
    String type = TYPE_APP;
    String name = "";
    String pkg = "";          // target app / shortcut package
    String activity = "";     // explicit activity (apps)
    String intentUri = "";    // serialized intent (imported shortcut)
    String uri = "";          // file URI (ROM / .steam file)
    String system = SYS_APP;  // APP, ATALHO, a catalog system, PC, JOGO
    String emulatorPkg = "";  // emulator chosen for this game (ROM)
    String steamAppId = "";   // PC game: Steam AppID (text, may be empty)
    String localGameId = "";  // PC game: local/Epic/GOG ID in GameHub
    String launcher = LAUNCHER_AUTO; // variant that opens the PC game
    String shortcutId = "";   // home-screen shortcut (launcher mode)
    long shortcutUser = -1L;  // user/profile serial of the shortcut
    String coverPath = "";    // cover/icon saved in internal storage
    String coverSource = "";  // manual, local, online, steam, original
    boolean coverOriginal = false; // user restored it: don't download a cover on its own
    boolean homeShortcut = true; // PC game: open via the home-screen shortcut
    boolean favorite = false;
    long lastUsed = 0L;
    long created = System.currentTimeMillis();

    JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("id", id);
            o.put("type", type);
            o.put("name", name);
            o.put("pkg", pkg);
            o.put("activity", activity);
            o.put("intentUri", intentUri);
            o.put("uri", uri);
            o.put("system", system);
            o.put("emulatorPkg", emulatorPkg);
            o.put("steamAppId", steamAppId);
            o.put("localGameId", localGameId);
            o.put("launcher", launcher);
            o.put("shortcutId", shortcutId);
            o.put("shortcutUser", shortcutUser);
            o.put("coverPath", coverPath);
            o.put("coverSource", coverSource);
            o.put("coverOriginal", coverOriginal);
            o.put("homeShortcut", homeShortcut);
            o.put("favorite", favorite);
            o.put("lastUsed", lastUsed);
            o.put("created", created);
        } catch (JSONException ignored) {
        }
        return o;
    }

    static Item fromJson(JSONObject o) {
        Item it = new Item();
        it.id = o.optString("id", it.id);
        it.type = o.optString("type", TYPE_APP);
        it.name = o.optString("name", "");
        it.pkg = o.optString("pkg", "");
        it.activity = o.optString("activity", "");
        it.intentUri = o.optString("intentUri", "");
        it.uri = o.optString("uri", "");
        it.system = o.optString("system", SYS_APP);
        it.emulatorPkg = o.optString("emulatorPkg", "");
        it.steamAppId = o.optString("steamAppId", "");
        it.localGameId = o.optString("localGameId", "");
        it.launcher = o.optString("launcher", LAUNCHER_AUTO);
        it.shortcutId = o.optString("shortcutId", "");
        it.shortcutUser = o.optLong("shortcutUser", -1L);
        it.coverPath = o.optString("coverPath", "");
        it.coverSource = o.optString("coverSource", "");
        it.coverOriginal = o.optBoolean("coverOriginal", false);
        // v12: opening via the home-screen shortcut is always on;
        // the field remains only for compatibility with old data.
        it.homeShortcut = true;
        // Covers that already existed in v2 were chosen by the user: treat
        // them as manual so the automatic search never overwrites them.
        if (!it.coverPath.isEmpty() && it.coverSource.isEmpty()) it.coverSource = "manual";
        it.favorite = o.optBoolean("favorite", false);
        it.lastUsed = o.optLong("lastUsed", 0L);
        it.created = o.optLong("created", System.currentTimeMillis());
        return it;
    }
}
