package com.danilo.starkgamehub;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.UUID;

/** Um item da biblioteca: app, atalho, jogo ROM, jogo PC (GameHub) ou
 *  atalho da tela inicial importado no modo launcher. */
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
    // Demais sistemas do catálogo universal (Catalog.java): PS1, NDS,
    // GBA, GBC, GB, SNES, NES, N64, GC, WII, MD, 32X, SMS, SATURN, DC.
    // O id guardado é o do catálogo; nome de exibição vem dele.
    static final String SYS_PC = "PC";
    static final String SYS_GAME = "JOGO";

    // Lançadores de jogo PC (GameHub e variantes).
    static final String LAUNCHER_AUTO = "auto";
    static final String LAUNCHER_OFFICIAL = "official";
    static final String LAUNCHER_LITE = "lite";
    static final String LAUNCHER_GAMENATIVE = "gamenative";
    static final String LAUNCHER_OPEN = "open"; // só abre o GameHub

    String id = UUID.randomUUID().toString();
    String type = TYPE_APP;
    String name = "";
    String pkg = "";          // app alvo / pacote do atalho
    String activity = "";     // activity explícita (apps)
    String intentUri = "";    // intent serializada (atalho importado)
    String uri = "";          // URI do arquivo (ROM / arquivo .steam)
    String system = SYS_APP;  // APP, ATALHO, sistema do catálogo, PC, JOGO
    String emulatorPkg = "";  // emulador escolhido para este jogo (ROM)
    String steamAppId = "";   // jogo PC: Steam AppID (texto, pode ser vazio)
    String localGameId = "";  // jogo PC: ID local/Epic/GOG no GameHub
    String launcher = LAUNCHER_AUTO; // variante que abre o jogo PC
    String shortcutId = "";   // atalho da tela inicial (modo launcher)
    long shortcutUser = -1L;  // serial do usuário/perfil do atalho
    String coverPath = "";    // capa/ícone salvo no armazenamento interno
    String coverSource = "";  // manual, local, online, steam, original
    boolean coverOriginal = false; // usuário restaurou: não baixar capa sozinho
    boolean homeShortcut = true; // jogo PC: abrir pelo atalho da tela inicial
    boolean favorite = false;
    String groupName = "";    // nome do grupo multi-disco/faixas (Mark 33)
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
            o.put("groupName", groupName);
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
        // v12: abrir pelo atalho da tela inicial é sempre ligado;
        // o campo fica só para compatibilidade com dados antigos.
        it.homeShortcut = true;
        // Capas que já existiam na v2 foram escolhidas pelo usuário: tratar
        // como manuais para a busca automática nunca sobrescrever.
        if (!it.coverPath.isEmpty() && it.coverSource.isEmpty()) it.coverSource = "manual";
        it.favorite = o.optBoolean("favorite", false);
        it.groupName = o.optString("groupName", "");
        it.lastUsed = o.optLong("lastUsed", 0L);
        it.created = o.optLong("created", System.currentTimeMillis());
        return it;
    }
}
