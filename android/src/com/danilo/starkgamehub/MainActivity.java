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
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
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
import java.security.MessageDigest;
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
 * M.A.R.K v17 — biblioteca pessoal de jogos, retrato e horizontal.
 * Só os jogos na tela e uma bolinha de menu no canto. Apps instalados,
 * atalhos, jogos de emulador (catálogo universal em Catalog.java:
 * PSP/PS2/PS1/3DS/NDS/GBA/GBC/GB/SNES/NES/N64/GameCube/Wii/Mega
 * Drive/32X/Master System/Saturn/Dreamcast) e jogos PC do GameHub
 * (oficial/Lite/GameNative). Jogo do GameHub entra só pelo nome e abre
 * de verdade: no oficial, a abertura automática (acessibilidade do
 * próprio M.A.R.K) vai à tela inicial e toca no atalho que o GameHub
 * criou para o jogo; dentro do GameHub é só a reserva. v17: "Modo
 * console (tela inicial)" opcional na bolinha — o M.A.R.K pode virar
 * a tela inicial (botão Início abre a grade) e a mesma opção desliga,
 * abrindo a tela do sistema para escolher outro app; nesse modo o
 * jogo do GameHub abre por dentro do GameHub (o atalho dele não fica
 * na grade do M.A.R.K), com aviso na tela. Capas baixadas da internet
 * (Libretro/Steam), com capa da pasta só como reserva. Sem anúncios;
 * internet só ao baixar capas ou buscar jogo na Steam.
 */
public class MainActivity extends Activity {

    // Paleta: escuros e cinzas, profissional e simples.
    private static final int BG = Color.parseColor("#101114");
    private static final int SURFACE = Color.parseColor("#1B1C20");
    private static final int CARD = Color.parseColor("#1E1F24");
    private static final int CARD_BORDER = Color.parseColor("#33353D");
    private static final int ACCENT = Color.parseColor("#C7CCD6"); // prata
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

    // Mark 37: layouts da tela principal, escolhidos em
    // Configurações → Personalização.
    private static final String LAYOUT_FOLDERS = "folders";
    private static final String LAYOUT_GRID = "grid";
    private static final String LAYOUT_ROW = "row";

    private static final String FILTER_ALL = "Todos";
    private static final String FILTER_FAV = "Favoritos";
    private static final String FILTER_RECENT = "Recentes";

    // Modos de lançamento de um jogo num emulador.
    private static final String MODE_VIEW = "view";         // VIEW com data=URI
    private static final String MODE_BOOTPATH = "bootPath"; // MAIN + extra bootPath
    private static final String MODE_GAMEPATH = "gamePath"; // VIEW + extra GamePath
    private static final String MODE_PPSSPP = "ppsspp";     // VIEW + Args do PPSSPP
    private static final String MODE_OPEN = "open";         // só abrir o app
    private static final String MODE_EXPLUS = Catalog.MODE_EXPLUS;
    private static final String MODE_DOLPHIN = Catalog.MODE_DOLPHIN;
    private static final String MODE_RETROARCH = Catalog.MODE_RETROARCH;
    private static final String MODE_VITA3K = Catalog.MODE_VITA3K;
    private static final String MODE_SWITCH = Catalog.MODE_SWITCH;
    private static final String MODE_RETRO_GAMEBOY =
            Catalog.MODE_RETRO_GAMEBOY;
    private static final String MODE_AGBA = Catalog.MODE_AGBA;
    // Mark 28: true se a activity de jogo do aGBA aceitou a intent
    // direta (versões futuras podem exportá-la); na atual ela não é
    // exportada e quem entra no jogo é a automação na biblioteca.
    private boolean lastAgbaDirectLaunch = false;

    /** Um emulador reconhecido (conhecido, heurístico ou manual). */
    private static class Emu {
        String pkg;
        String label;
        String system;
        String mode;
        String[] activities = new String[0];
        String core = ""; // core do RetroArch (modo retroarch)
        boolean manual = false;
        int priority = 100; // menor = preferido no automático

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

    /**
     * Emuladores conhecidos, vindos do catálogo (Catalog.java): os
     * próprios de cada sistema primeiro; depois o RetroArch com o
     * core certo, nos sistemas que têm core de Android confiável.
     */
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
     * Abertura Stark Hub (v15): roda em toda abertura do app — abertura
     * fria e reabertura pelo ícone depois de fechar/sair. Não roda ao
     * voltar de um fluxo externo que o próprio M.A.R.K abriu (jogo,
     * emulador, seletor de capa/pasta, configurações): esses fluxos
     * ligam expectExternalReturn, consumido no retorno. Toque faz a
     * animação sumir gradualmente (fade); segundo toque conclui.
     */
    private View splashView;
    private Runnable splashDismiss;
    private boolean splashFading = false;
    private boolean splashPendingOnResume = false;
    private boolean expectExternalReturn = false;
    private boolean activityResumed = false;
    // Modo console: 0 nada, 1 ligando, 2 desligando (para avisar o
    // resultado ao voltar da tela do sistema).
    private int pendingConsoleAction = 0;

    private final List<Item> items = new ArrayList<Item>();
    private final List<AppInfo> installedApps = new ArrayList<AppInfo>();
    private final Map<String, Drawable> iconCache = new HashMap<String, Drawable>();
    private final Map<String, Bitmap> coverCache = new HashMap<String, Bitmap>();

    private String filter = FILTER_ALL;
    // Mark 33: pasta de console aberta (null = raiz das pastas).
    private String openFolder = null;
    private String hubQuery = "";
    private String pickerQuery = "";
    private final Set<String> pickerSelection = new HashSet<String>();
    private boolean onPickerScreen = false;

    private BackgroundView backgroundView;
    private Bitmap backgroundBitmap;
    // Mark 40: capa da seleção vira fundo ambiente desfocado.
    private Bitmap ambientCoverBitmap;
    private String ambientCoverPath;
    // Mark 41: cache pequeno das capas em alta resolução do fundo.
    private final java.util.LinkedHashMap<String, Bitmap> ambientCache =
            new java.util.LinkedHashMap<String, Bitmap>();
    private GridView hubGrid;
    private int hubColumns = 3;
    private LinearLayout hubSearchBar;
    private TextView hubFolderChip;
    // Mark 35: chip de emuladores dentro da pasta do console.
    private TextView hubEmuChip;
    // Mark 34: menu de pastas estilo console, visível na tela principal.
    private HorizontalScrollView hubFolderScroll;
    private LinearLayout hubFolderRow;
    private TextView hubFolderTitle;
    private String selectedFolderKey = null;
    // Mark 36: visual de console portátil — destaque (hero) do
    // selecionado, relógio discreto e botões de vidro nos cantos.
    private TextView hubHeroSub;
    private TextView hubClock;
    // Mark 37: fileira horizontal de jogos (arrastar + controle) e
    // tela de configurações com abas.
    private HorizontalScrollView hubGameScroll;
    private LinearLayout hubGameRow;
    private List<Item> hubCurrentList = new ArrayList<Item>();
    private String selectedGameId = null;
    private long rowProgrammaticScrollUntil = 0L;
    private long lastAnalogMoveAt = 0L;
    private boolean settingsVisible = false;
    private String settingsTab = "Personalização";
    private EditText hubSearchField;
    private List<Emu> detectedEmus = null;
    private TextView hubEmpty;
    private ListView pickerList;
    private TextView pickerCount;

    // Fluxos pendentes (resultado de seletores do sistema)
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

    // ------------------------------------------------------------ ciclo de vida

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        pm = getPackageManager();
        prefs = getSharedPreferences("hub", MODE_PRIVATE);
        // Mark 34: na primeira abertura desta versão as pastas de
        // consoles já aparecem ligadas (no Mark 33 a opção ficava
        // escondida e desligada em Configurações). Depois disso a
        // escolha do usuário manda: desligar continua desligado.
        if (!prefs.getBoolean("mark34_folders_intro", false)) {
            prefs.edit().putBoolean("console_folders", true)
                    .putBoolean("mark34_folders_intro", true).apply();
        }
        // Mark 37: o layout vira preferência própria; quem já usava
        // pastas continua nas pastas, quem desligou vai para a grade.
        if (!prefs.contains("home_layout")) {
            prefs.edit().putString("home_layout",
                    prefs.getBoolean("console_folders", true)
                            ? LAYOUT_FOLDERS : LAYOUT_GRID).apply();
        }
        loadItems();
        showHub();
        // Abertura fria pelo ícone (primeira vez, depois de fechar
        // pelos recentes ou de sair pelo voltar): animação sempre.
        // Abertura fria pelo botão Início (modo console, processo
        // morto voltando de um jogo): sem animação, direto na grade.
        if (!isHomeIntent(getIntent())) {
            showSplash();
        }
    }

    /**
     * Reabertura pelo ícone do launcher com a tarefa ainda viva
     * (singleTask): é "fechar e abrir de novo", então a animação volta
     * — a menos que estejamos voltando de um jogo/fluxo externo que o
     * próprio M.A.R.K abriu, caso em que ela não aparece.
     */
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent == null || !Intent.ACTION_MAIN.equals(intent.getAction())) {
            return;
        }
        if (intent.hasCategory(Intent.CATEGORY_HOME)) {
            // Botão Início (modo console), voltando de jogo/emulador ou
            // já estando na grade: volta para a raiz da grade, SEM a
            // animação de abertura. A bolinha continua no canto.
            splashPendingOnResume = false;
            expectExternalReturn = false;
            removeSplashNow();
            goToGridRoot();
            return;
        }
        if (intent.getBooleanExtra("return_from_game", false)) {
            // Retorno automático (Mark 25): cair direto na grade, sem
            // animação e sem passar pelos recentes.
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
            // onNewIntent chega antes do onResume: mostrar ao voltar
            // para a frente, para a animação não rodar escondida.
            splashPendingOnResume = true;
        }
    }

    /** Intent do botão Início (tela inicial), não do ícone do app. */
    private static boolean isHomeIntent(Intent intent) {
        return intent != null
                && Intent.ACTION_MAIN.equals(intent.getAction())
                && intent.hasCategory(Intent.CATEGORY_HOME);
    }

    /** Raiz da grade: fecha busca/filtro/telas internas e volta ao topo. */
    private void goToGridRoot() {
        boolean wasPicker = onPickerScreen;
        hubQuery = "";
        if (hubSearchField != null) hubSearchField.setText("");
        if (hubSearchBar != null) hubSearchBar.setVisibility(View.GONE);
        hideKeyboard();
        filter = FILTER_ALL;
        openFolder = null;
        if (wasPicker || hubGrid == null) {
            showHub();
        } else {
            refreshHubGrid();
        }
        if (hubGrid != null) hubGrid.setSelection(0);
    }

    /**
     * Todo startActivity daqui sai do M.A.R.K (jogo, emulador,
     * configurações): marca que o próximo retorno é volta de fluxo
     * externo, sem animação de abertura.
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

    /** Seletores do sistema (capa, pasta, fundo, atalho): idem. */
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
     * Abertura do M.A.R.K: dois painéis diagonais se abrem como uma
     * porta e revelam o Homem de Ferro Superior em preto e branco com
     * "STARK HUB" no topo. Coreografia de ~3s sobre a grade já montada
     * (não atrasa biblioteca nem automação). Toque faz sumir
     * gradualmente; segundo toque conclui na hora.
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
            // Sem toque: termina sozinha, também sumindo gradualmente.
            @Override public void run() { fadeSplashOut(600L); }
        };
        mainHandler.postDelayed(splashDismiss, SplashView.TOTAL_MS);
    }

    /** Toque na abertura: some gradualmente; segundo toque conclui. */
    private void onSplashTapped() {
        if (splashView == null) return;
        if (splashFading) {
            removeSplashNow();
        } else {
            fadeSplashOut(720L);
        }
    }

    /** Fade suave da abertura, revelando a grade por trás. */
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

    /** Remove a abertura na hora (segundo toque ou nova abertura). */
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
            // Reaberto pelo ícone: animação de abertura de novo.
            splashPendingOnResume = false;
            showSplash();
        } else {
            // Voltou de jogo/emulador/seletor/configurações (ou é a
            // primeira exibição): sem animação, e o retorno externo
            // está consumido — fechar e abrir pelo ícone volta a
            // mostrar a abertura.
            expectExternalReturn = false;
        }
        if (backgroundView != null) backgroundView.setPaused(false);
        // Mark 35: voltar da Play Store/página oficial atualiza o
        // estado "instalado" nos cartões e no chip da pasta.
        invalidateEmulators();
        if (settingsVisible) {
            // Voltou de acessibilidade/tela inicial/seletor de imagem:
            // a tela de configurações mostra o estado de verdade.
            showSettingsScreen(settingsTab);
        }
        if (!onPickerScreen && (pruneUninstalledApps()
                || isFolderRoot() || openFolder != null)) {
            refreshHubGrid();
        }
        // Ao voltar do GameHub: resultado do ensinar ou oferta de ensinar
        // depois de uma abertura automática que não deu certo.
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

    /**
     * Controle no layout Horizontal: esquerda/direita (D-pad) move a
     * seleção, A/confirmar abre, B volta, X abre as opções do jogo.
     * Só age com a fileira na tela e sem busca aberta; botões dos
     * cantos continuam clicáveis pelo foco normal.
     */
    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event != null && event.getAction() == KeyEvent.ACTION_DOWN
                && isRowVisible() && splashView == null
                && (hubSearchBar == null
                        || hubSearchBar.getVisibility() != View.VISIBLE)) {
            int code = event.getKeyCode();
            View focus = getCurrentFocus();
            boolean onCard = focus != null && hubGameRow != null
                    && focus.getParent() == hubGameRow;
            boolean onCornerButton = focus != null && !onCard
                    && focus != hubGameScroll && focus != hubGameRow;
            if (code == KeyEvent.KEYCODE_BUTTON_B) {
                onBackPressed();
                return true;
            }
            if (!onCornerButton) {
                if (code == KeyEvent.KEYCODE_DPAD_LEFT) {
                    moveRowSelection(-1);
                    return true;
                }
                if (code == KeyEvent.KEYCODE_DPAD_RIGHT) {
                    moveRowSelection(1);
                    return true;
                }
                if (code == KeyEvent.KEYCODE_BUTTON_A
                        || code == KeyEvent.KEYCODE_DPAD_CENTER
                        || code == KeyEvent.KEYCODE_ENTER
                        || code == KeyEvent.KEYCODE_NUMPAD_ENTER) {
                    Item selected = selectedRowItem();
                    if (selected != null) {
                        launchItem(selected);
                        return true;
                    }
                }
                if (code == KeyEvent.KEYCODE_BUTTON_X) {
                    Item selected = selectedRowItem();
                    if (selected != null) {
                        showItemOptions(selected);
                        return true;
                    }
                }
            }
        }
        return super.dispatchKeyEvent(event);
    }

    /** Analógico esquerdo/direita também anda na fileira. */
    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent event) {
        if (event != null && isRowVisible() && splashView == null
                && (event.getSource() & InputDevice.SOURCE_JOYSTICK)
                        == InputDevice.SOURCE_JOYSTICK
                && event.getAction() == MotionEvent.ACTION_MOVE) {
            float x = event.getAxisValue(MotionEvent.AXIS_HAT_X);
            if (Math.abs(x) < 0.55f) {
                x = event.getAxisValue(MotionEvent.AXIS_X);
            }
            long now = System.currentTimeMillis();
            if (Math.abs(x) >= 0.55f && now - lastAnalogMoveAt >= 190L) {
                lastAnalogMoveAt = now;
                moveRowSelection(x > 0 ? 1 : -1);
                return true;
            }
        }
        return super.dispatchGenericMotionEvent(event);
    }

    private boolean isRowVisible() {
        return !onPickerScreen && hubGameScroll != null
                && hubGameScroll.getVisibility() == View.VISIBLE
                && LAYOUT_ROW.equals(homeLayout());
    }

    @Override
    public void onBackPressed() {
        if (splashView != null) {
            // Voltar durante a abertura só pula a animação.
            onSplashTapped();
            return;
        }
        if (onPickerScreen) {
            showHub();
            return;
        }
        if (hubSearchBar != null
                && hubSearchBar.getVisibility() == View.VISIBLE) {
            // Busca aberta: Voltar fecha a busca primeiro.
            hubQuery = "";
            if (hubSearchField != null) hubSearchField.setText("");
            hubSearchBar.setVisibility(View.GONE);
            hideKeyboard();
            refreshHubGrid();
            return;
        }
        // Mark 33: dentro de uma pasta de console (ou em
        // Favoritos/Recentes com pastas ligadas), Voltar retorna
        // para a raiz das pastas.
        if (openFolder != null) {
            openFolder = null;
            filter = FILTER_ALL;
            refreshHubGrid();
            return;
        }
        if (!FILTER_ALL.equals(filter)) {
            filter = FILTER_ALL;
            refreshHubGrid();
            return;
        }
        if (isDefaultHomeApp()) {
            // Modo console: na raiz da grade o Voltar não sai para
            // lugar nenhum (comportamento de tela inicial). Com filtro
            // ativo, Voltar volta para "todos os jogos".
            if (!FILTER_ALL.equals(filter)) {
                filter = FILTER_ALL;
                refreshHubGrid();
            }
            return;
        }
        // App normal: voltar sai do Hub como qualquer aplicativo.
        super.onBackPressed();
    }

    /** Girar o celular não recria a tela: só ajusta colunas e mantém o lugar. */
    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (!onPickerScreen && hubGrid != null) {
            // Mark 39: girar reconstrói a tela com as medidas da nova
            // orientação. Só trocar colunas mantinha margens do retrato
            // na paisagem e cortava os cartões (print do Danilo).
            showHub();
        } else if (settingsVisible) {
            showSettingsScreen(settingsTab);
        }
    }

    /** Colunas conforme a largura (Mark 36): capas grandes e grade
     *  espaçosa — 2–3 no retrato, 4–5 na horizontal, como console. */
    private int computeColumns() {
        int widthDp = getResources().getConfiguration().screenWidthDp;
        if (widthDp <= 0) {
            widthDp = Math.round(getResources().getDisplayMetrics().widthPixels
                    / getResources().getDisplayMetrics().density);
        }
        boolean land = isLandscape();
        int cols = Math.round(widthDp / (land ? 132f : 148f));
        if (cols < 2) cols = 2;
        if (cols > (land ? 6 : 5)) cols = land ? 6 : 5;
        return cols;
    }

    private boolean isLandscape() {
        Configuration c = getResources().getConfiguration();
        return c.screenWidthDp > c.screenHeightDp;
    }

    // ------------------------------------------------------------ estado / migração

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
        // Migração da v1: selecionados/favoritos/recentes viram itens de app.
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

    /**
     * Arquivo de BIOS/firmware/chave não é jogo (ex.:
     * "AetherSX2-BIOS-USA...", scph10000.bin, dc_boot.bin, prod.keys).
     * O M.A.R.K nunca fornece esses arquivos; só os mantém fora da grade.
     */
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

    /** Tira itens de BIOS da biblioteca (não apaga arquivo nenhum do aparelho). */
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

    /** Apps desinstalados somem da biblioteca (atalhos e ROMs ficam). */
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

    // ------------------------------------------------------------ apps instalados

    /**
     * Lista ampla de apps iniciáveis: MAIN/LAUNCHER + LEANBACK_LAUNCHER +
     * qualquer pacote com intent de lançamento (com QUERY_ALL_PACKAGES).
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

    // ------------------------------------------------------------ helpers de UI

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

    /** Igual ao rounded(), com borda mais grossa (seleção luminosa). */
    private GradientDrawable roundedStroke(int fill, int stroke,
                                           float radiusDp, int strokeDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp((int) radiusDp));
        if (stroke != 0) g.setStroke(dp(strokeDp), stroke);
        return g;
    }

    /** Gradiente vertical simples (cartões e véu sobre a capa). */
    private GradientDrawable gradient(int top, int bottom, float radiusDp) {
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{top, bottom});
        g.setCornerRadius(dp((int) radiusDp));
        return g;
    }

    /** Botão de vidro escuro: discreto, só o selecionado brilha. */
    private TextView glassButton(String label, float sizeSp) {
        TextView b = text(label, sizeSp, TEXT, true);
        b.setGravity(Gravity.CENTER);
        b.setBackground(roundedStroke(Color.argb(165, 24, 26, 32),
                Color.argb(90, 199, 204, 214), 24, 1));
        b.setElevation(dp(4));
        b.setClickable(true);
        b.setFocusable(true);
        return b;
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
     * Conteúdo de diálogo sempre rolável e com altura limitada à tela:
     * os botões do AlertDialog ficam fixos no rodapé, visíveis em retrato,
     * na horizontal e com fonte grande. (Na v4, mensagem + lista no mesmo
     * diálogo empurrava as opções para fora da tela.)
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

    /** Texto de diálogo rolável (substitui setMessage). */
    private ScrollView dialogMessage(String message) {
        TextView t = text(message, 15, TEXT, false);
        t.setPadding(dp(24), dp(16), dp(24), dp(8));
        return scrollableDialog(t);
    }

    /** Botão simples dentro do conteúdo de um diálogo. */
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

    /** Caixa vertical padrão de formulário de diálogo, já rolável. */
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

    /** Raiz com skin de fundo atrás do conteúdo. */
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
        backgroundView.setBgMode(bgMode(), skin, backgroundBitmap);
        backgroundView.setAmbient(ambientCoverBitmap);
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

    private String clockText() {
        Calendar now = Calendar.getInstance();
        return String.format(Locale.ROOT, "%02d:%02d",
                now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE));
    }

    /** Destaque (hero) da tela principal: título grande + linha curta. */
    private void setHero(String title, String sub) {
        if (hubFolderTitle != null) {
            hubFolderTitle.setText(title);
            hubFolderTitle.setVisibility(View.VISIBLE);
        }
        if (hubHeroSub != null) {
            hubHeroSub.setText(sub == null ? "" : sub);
            hubHeroSub.setVisibility(
                    sub == null || sub.isEmpty() ? View.GONE : View.VISIBLE);
        }
        if (hubClock != null) hubClock.setText(clockText());
    }

    /** Mark 41: fonte do fundo escolhida na Personalização. */
    private String bgMode() {
        String mode = prefs.getString("bg_mode", null);
        if (mode == null) {
            // Padrão: Ambiente Full HD (comportamento do Mark 40,
            // agora nítido). Quem já usava imagem própria mantém.
            String skin = prefs.getString("skin",
                    BackgroundView.SKIN_GRAPHITE);
            mode = (BackgroundView.SKIN_CUSTOM.equals(skin)
                    || BackgroundView.SKIN_CUSTOM_PARTICLES.equals(skin))
                    ? BackgroundView.BG_CUSTOM
                    : BackgroundView.BG_AMBIENT;
        }
        return mode;
    }

    private void applyBackground() {
        if (backgroundView != null) {
            backgroundView.setBgMode(bgMode(),
                    prefs.getString("skin", BackgroundView.SKIN_GRAPHITE),
                    backgroundBitmap);
            backgroundView.setAmbient(ambientCoverBitmap);
        }
    }

    /** Decodifica a capa em alta resolução (teto ~1920px). */
    private Bitmap ambientBitmapFor(String path) {
        Bitmap cached = ambientCache.get(path);
        if (cached != null && !cached.isRecycled()) return cached;
        Bitmap bmp = null;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, bounds);
            int sample = 1;
            while (Math.max(bounds.outWidth, bounds.outHeight)
                    / (sample * 2) >= 1920) {
                sample *= 2;
            }
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            bmp = BitmapFactory.decodeFile(path, opts);
            if (bmp != null) {
                int largest = Math.max(bmp.getWidth(), bmp.getHeight());
                if (largest > 1920) {
                    float scale = 1920f / largest;
                    Bitmap scaled = Bitmap.createScaledBitmap(bmp,
                            Math.max(1, Math.round(bmp.getWidth() * scale)),
                            Math.max(1, Math.round(bmp.getHeight() * scale)),
                            true);
                    if (scaled != bmp) bmp.recycle();
                    bmp = scaled;
                }
            }
        } catch (Exception ignored) {
            bmp = null;
        }
        if (bmp != null) {
            ambientCache.put(path, bmp);
            while (ambientCache.size() > 6) {
                String eldest = ambientCache.keySet().iterator().next();
                if (eldest.equals(path)) break;
                Bitmap old = ambientCache.remove(eldest);
                if (old != null && old != ambientCoverBitmap
                        && !old.isRecycled()) {
                    old.recycle();
                }
            }
        }
        return bmp;
    }

    /** Mark 41: fundo ambiente Full HD = capa da biblioteca. */
    private void setAmbientCover(Item item) {
        String path = item == null ? null : item.coverPath;
        if (path == null || path.isEmpty()) {
            if (ambientCoverPath != null) {
                ambientCoverPath = null;
                ambientCoverBitmap = null;
                if (backgroundView != null) {
                    backgroundView.setAmbient(null);
                }
            }
            return;
        }
        if (path.equals(ambientCoverPath)) return;
        Bitmap cover = ambientBitmapFor(path);
        ambientCoverPath = cover == null ? null : path;
        ambientCoverBitmap = cover;
        if (backgroundView != null) {
            backgroundView.setAmbient(cover);
        }
    }

    private void setAmbientFolder(FolderEntry entry) {
        if (entry != null && entry.coverItems != null) {
            for (Item item : entry.coverItems) {
                if (item.coverPath != null
                        && !item.coverPath.isEmpty()) {
                    setAmbientCover(item);
                    return;
                }
            }
        }
        setAmbientCover(null);
    }

    private String folderHeroLabel(FolderEntry entry) {
        if (entry == null) return "M.A.R.K";
        if (FILTER_FAV.equals(entry.key)
                || FILTER_RECENT.equals(entry.key)) {
            return entry.label;
        }
        return entry.shortLabel == null || entry.shortLabel.isEmpty()
                ? entry.label : entry.shortLabel;
    }

    private void setFolderHero(FolderEntry entry) {
        Emu emu = Catalog.byId(entry.key) != null
                ? effectiveEmulator(entry.key) : null;
        setHero(folderHeroLabel(entry), gamesCountText(entry.count)
                + (Catalog.byId(entry.key) != null
                        ? (emu != null ? "  ·  \u2713 " + emu.label
                                : "  ·  sem emulador")
                        : ""));
        setAmbientFolder(entry);
    }

    // Mark 39: medidas por orientação, calculadas para caber na
    // altura real (S20 FE paisagem ~360dp). Título, subtítulo e
    // conteúdo têm faixas próprias, sem sobrepor nem cortar.
    private int heroTitleTopDp(boolean chipsVisible) {
        if (isLandscape()) return chipsVisible ? 76 : 40;
        return chipsVisible ? 98 : 52;
    }

    private int heroSubTopDp(boolean chipsVisible) {
        if (isLandscape()) return chipsVisible ? 102 : 68;
        return chipsVisible ? 142 : 96;
    }

    private int contentTopDp(boolean chipsVisible) {
        if (isLandscape()) return chipsVisible ? 124 : 92;
        return chipsVisible ? 174 : 128;
    }

    private int contentBottomDp() {
        // Espaço para ⚙/≡ (44dp + margem 16) sem cobrir o conteúdo.
        return isLandscape() ? 64 : 76;
    }

    /** Hero desce quando os chips (voltar/emuladores) estão na tela. */
    private void adjustHeroTop(boolean chipsVisible) {
        if (hubFolderTitle != null) {
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams)
                    hubFolderTitle.getLayoutParams();
            lp.topMargin = dp(heroTitleTopDp(chipsVisible));
            hubFolderTitle.setLayoutParams(lp);
        }
        if (hubHeroSub != null) {
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams)
                    hubHeroSub.getLayoutParams();
            lp.topMargin = dp(heroSubTopDp(chipsVisible));
            hubHeroSub.setLayoutParams(lp);
        }
    }

    private String gamesCountText(int count) {
        return count + (count == 1 ? " jogo" : " jogos");
    }

    // ------------------------------------------------------------ tela do Hub

    private void showHub() {
        onPickerScreen = false;
        settingsVisible = false;
        FrameLayout root = rootWithBackground();

        // Só os jogos: grade de capas ocupando a tela.
        hubGrid = new GridView(this);
        hubColumns = computeColumns();
        hubGrid.setNumColumns(hubColumns);
        hubGrid.setHorizontalSpacing(dp(isLandscape() ? 14 : 18));
        hubGrid.setVerticalSpacing(dp(isLandscape() ? 14 : 18));
        hubGrid.setPadding(dp(20), dp(contentTopDp(false)), dp(20),
                dp(contentBottomDp() + 16));
        hubGrid.setClipToPadding(false);
        // Foco de controle/teclado: contorno luminoso ao redor da capa.
        hubGrid.setSelector(roundedStroke(Color.TRANSPARENT, ACCENT, 20, 2));
        hubGrid.setDrawSelectorOnTop(true);
        root.addView(hubGrid, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        hubEmpty = text("", 14, MUTED, false);
        hubEmpty.setGravity(Gravity.CENTER);
        hubEmpty.setPadding(dp(28), dp(28), dp(28), dp(28));
        root.addView(hubEmpty, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER));

        // Busca temporária (abre pela bolinha, fecha no ×).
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

        // Mark 33: chip pequeno para voltar às pastas de consoles.
        hubFolderChip = text("", 11, TEXT, true);
        hubFolderChip.setPadding(dp(14), dp(8), dp(14), dp(8));
        hubFolderChip.setBackground(roundedStroke(
                Color.argb(165, 24, 26, 32),
                Color.argb(90, 199, 204, 214), 18, 1));
        hubFolderChip.setElevation(dp(6));
        FrameLayout.LayoutParams chipLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.START);
        chipLp.setMargins(dp(20), dp(isLandscape() ? 40 : 56), 0, 0);
        hubFolderChip.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                openFolder = null;
                filter = FILTER_ALL;
                refreshHubGrid();
            }
        });
        hubFolderChip.setVisibility(View.GONE);
        root.addView(hubFolderChip, chipLp);

        // Mark 35: dentro da pasta, instalar/ver emuladores do console
        // sem sair do menu. O texto muda conforme já há emulador ou não.
        hubEmuChip = text("", 11, TEXT, true);
        hubEmuChip.setPadding(dp(14), dp(8), dp(14), dp(8));
        hubEmuChip.setBackground(roundedStroke(
                Color.argb(165, 24, 26, 32),
                Color.argb(90, 199, 204, 214), 18, 1));
        hubEmuChip.setElevation(dp(6));
        FrameLayout.LayoutParams emuChipLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.END);
        emuChipLp.setMargins(0, dp(isLandscape() ? 40 : 56), dp(20), 0);
        hubEmuChip.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (openFolder != null) {
                    showEmulatorInstallDialog(openFolder);
                }
            }
        });
        hubEmuChip.setVisibility(View.GONE);
        root.addView(hubEmuChip, emuChipLp);

        // Mark 34: fileira horizontal de pastas de consoles, estilo
        // menu de console — cartões grandes arredondados, o
        // selecionado maior e em destaque, rolagem lateral.
        // Mark 36: destaque do selecionado, grande e limpo, como
        // console portátil. O nome muda com a seleção/foco.
        hubFolderTitle = text("M.A.R.K", isLandscape() ? 19 : 25,
                TEXT, true);
        hubFolderTitle.setMaxLines(1);
        hubFolderTitle.setEllipsize(TextUtils.TruncateAt.END);
        FrameLayout.LayoutParams titleLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.START);
        titleLp.setMargins(dp(20), dp(heroTitleTopDp(false)), dp(20), 0);
        root.addView(hubFolderTitle, titleLp);
        hubHeroSub = text("", 11, MUTED, false);
        hubHeroSub.setMaxLines(1);
        hubHeroSub.setEllipsize(TextUtils.TruncateAt.END);
        FrameLayout.LayoutParams subLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.START);
        subLp.setMargins(dp(20), dp(heroSubTopDp(false)), dp(20), 0);
        root.addView(hubHeroSub, subLp);

        // Barra superior mínima: marca à esquerda, relógio e busca
        // à direita. Nada mais competindo com os jogos.
        TextView brand = text("M.A.R.K", 11, MUTED, true);
        brand.setLetterSpacing(0.35f);
        FrameLayout.LayoutParams brandLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.START);
        brandLp.setMargins(dp(20), dp(16), 0, 0);
        root.addView(brand, brandLp);
        hubClock = text(clockText(), 11, MUTED, false);
        FrameLayout.LayoutParams clockLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.END);
        clockLp.setMargins(0, dp(16), dp(76), 0);
        root.addView(hubClock, clockLp);
        TextView searchBtn = glassButton("\uD83D\uDD0D", 15);
        searchBtn.setContentDescription("Buscar jogo");
        FrameLayout.LayoutParams searchLp = new FrameLayout.LayoutParams(
                dp(44), dp(44), Gravity.TOP | Gravity.END);
        searchLp.setMargins(0, dp(8), dp(16), 0);
        searchBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openSearch(); }
        });
        root.addView(searchBtn, searchLp);

        hubFolderRow = new LinearLayout(this);
        hubFolderRow.setOrientation(LinearLayout.HORIZONTAL);
        hubFolderRow.setGravity(Gravity.CENTER_VERTICAL);
        hubFolderRow.setPadding(dp(20), dp(8), dp(20), dp(8));
        hubFolderRow.setClipToPadding(false);
        hubFolderScroll = new HorizontalScrollView(this);
        hubFolderScroll.setHorizontalScrollBarEnabled(false);
        hubFolderScroll.setFillViewport(true);
        hubFolderScroll.addView(hubFolderRow,
                new HorizontalScrollView.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.MATCH_PARENT));
        FrameLayout.LayoutParams scrollLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT);
        scrollLp.setMargins(0, dp(contentTopDp(false)), 0,
                dp(contentBottomDp()));
        hubFolderScroll.setVisibility(View.GONE);
        root.addView(hubFolderScroll, scrollLp);

        // Mark 37: fileira horizontal de jogos — capas grandes que
        // arrastam com o dedo e andam com o controle. Fica abaixo do
        // destaque, como menu de console portátil.
        hubGameRow = new LinearLayout(this);
        hubGameRow.setOrientation(LinearLayout.HORIZONTAL);
        hubGameRow.setGravity(Gravity.CENTER_VERTICAL);
        hubGameRow.setPadding(dp(20), dp(8), dp(20), dp(8));
        hubGameRow.setClipToPadding(false);
        hubGameScroll = new HorizontalScrollView(this);
        hubGameScroll.setHorizontalScrollBarEnabled(false);
        hubGameScroll.setFillViewport(true);
        hubGameScroll.setFocusable(true);
        hubGameScroll.addView(hubGameRow,
                new HorizontalScrollView.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.MATCH_PARENT));
        FrameLayout.LayoutParams gameScrollLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT);
        gameScrollLp.setMargins(0, dp(contentTopDp(false)),
                0, dp(contentBottomDp()));
        hubGameScroll.setVisibility(View.GONE);
        hubGameScroll.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    // Arrastar com o dedo manda na seleção; a rolagem
                    // programática do controle não briga com ela.
                    rowProgrammaticScrollUntil = 0L;
                }
                return false;
            }
        });
        hubGameScroll.setOnScrollChangeListener(
                new View.OnScrollChangeListener() {
            @Override
            public void onScrollChange(View v, int scrollX, int scrollY,
                                       int oldScrollX, int oldScrollY) {
                if (System.currentTimeMillis()
                        < rowProgrammaticScrollUntil) return;
                selectNearestRowCard();
            }
        });
        root.addView(hubGameScroll, gameScrollLp);

        // Mark 38: sem pílula sobre as capas. A troca de layout
        // (pastas/grade/horizontal) fica só na engrenagem,
        // em Configurações -> Personalização.

        // A bolinha: pequena, no canto inferior, abre o menu com tudo.
        TextView ball = glassButton("≡", 19);
        ball.setContentDescription("Menu");
        FrameLayout.LayoutParams ballLp = new FrameLayout.LayoutParams(dp(44), dp(44),
                Gravity.BOTTOM | Gravity.END);
        ballLp.setMargins(0, 0, dp(16), dp(16));
        ball.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showBallMenu(); }
        });
        root.addView(ball, ballLp);

        // Mark 37: engrenagem discreta de configurações, ao lado da
        // bolinha — é nela que fica a aba Personalização (layout).
        TextView gear = glassButton("\u2699", 18);
        gear.setContentDescription("Configurações");
        FrameLayout.LayoutParams gearLp = new FrameLayout.LayoutParams(
                dp(44), dp(44), Gravity.BOTTOM | Gravity.END);
        gearLp.setMargins(0, 0, dp(68), dp(16));
        gear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                showSettingsScreen("Personalização");
            }
        });
        root.addView(gear, gearLp);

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

    /** Menu da bolinha (Mark 37): painel escuro arredondado no mesmo
     *  visual da tela principal, resumido — nada da caixa cinza. */
    private void showBallMenu() {
        final boolean consoleOn = isDefaultHomeApp();
        final List<String> icons = new ArrayList<String>();
        final List<String> labels = new ArrayList<String>();
        final List<String> subs = new ArrayList<String>();
        final List<Integer> actions = new ArrayList<Integer>();
        icons.add("\uD83D\uDD0D"); labels.add("Buscar");
        subs.add("Achar um jogo pelo nome"); actions.add(0);
        if (consoleOn) {
            icons.add("\u25a6"); labels.add("Todos os apps");
            subs.add("Telefone, configurações e o resto do celular");
            actions.add(22);
        }
        icons.add("\u25a6"); labels.add("Mostrar");
        subs.add("Agora: " + filterLabel()); actions.add(1);
        icons.add("\uD83C\uDFAE"); labels.add("Adicionar jogo do GameHub");
        subs.add("Pelo nome, com capa automática"); actions.add(20);
        icons.add("\uD83D\uDCF1"); labels.add("Adicionar app");
        subs.add("Um app instalado vira jogo da grade"); actions.add(5);
        icons.add("\uD83D\uDCC1"); labels.add("Pasta de jogos (ROMs)");
        subs.add("Escanear uma pasta de emulador"); actions.add(8);
        icons.add("\uD83D\uDDBC"); labels.add("Capas");
        subs.add("Baixar da internet ou restaurar"); actions.add(9);
        icons.add("\uD83D\uDD79"); labels.add("Emuladores");
        subs.add("Detectados e padrão de cada sistema"); actions.add(10);
        icons.add("\u26a1"); labels.add("Abertura automática");
        subs.add("GameHub e aGBA: " + gameHubAutoStateLabel());
        actions.add(21);
        icons.add("\uD83D\uDDA5"); labels.add("Modo console (tela inicial)");
        subs.add(consoleOn ? "Ligado — toque para voltar ao normal"
                : "Desligado — o Início abre o M.A.R.K");
        actions.add(23);
        icons.add("\u2699"); labels.add("Configurações");
        subs.add("Personalização, layout e o resto"); actions.add(12);

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(18), dp(16), dp(18), dp(12));
        panel.setBackground(roundedStroke(Color.argb(248, 22, 24, 30),
                Color.argb(110, 199, 204, 214), 28, 1));
        panel.setElevation(dp(14));
        TextView title = text("M.A.R.K", 20, TEXT, true);
        panel.addView(title);
        int count = groupedRepresentatives().size();
        TextView sub = text(gamesCountText(count) + "  ·  layout "
                + layoutLabel(homeLayout()), 12, MUTED, false);
        sub.setPadding(0, dp(2), 0, dp(12));
        panel.addView(sub);

        final AlertDialog[] holder = new AlertDialog[1];
        for (int i = 0; i < labels.size(); i++) {
            final int action = actions.get(i);
            View row = menuRow(icons.get(i), labels.get(i), subs.get(i),
                    null, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (holder[0] != null) holder[0].dismiss();
                    switch (action) {
                        case 0: openSearch(); break;
                        case 1: showFilterDialog(); break;
                        case 5: showAppPicker(); break;
                        case 8: showFolderSystemDialog(); break;
                        case 9: showCoversMenu(); break;
                        case 10: showEmulatorsScreen(); break;
                        case 12: showSettingsScreen("Personalização"); break;
                        case 20: showPcGameMenu(); break;
                        case 21: showGameHubAutoGuide(null); break;
                        case 22: showAllApps(); break;
                        case 23: showConsoleModeDialog(); break;
                    }
                }
            });
            panel.addView(row);
        }

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(panel);
        FrameLayout wrapper = new FrameLayout(this);
        int pad = dp(isLandscape() ? 28 : 14);
        wrapper.setPadding(pad, dp(10), pad, dp(10));
        wrapper.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(wrapper)
                .create();
        holder[0] = dialog;
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(
                    new android.graphics.drawable.ColorDrawable(
                            Color.TRANSPARENT));
        }
    }

    /** Linha de menu/configurações: ícone, título, explicação curta e
     *  um estado opcional à direita. Foco do controle acende a borda. */
    private View menuRow(String icon, String title, String sub,
                         String right, View.OnClickListener click) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        final android.graphics.drawable.Drawable normal =
                roundedStroke(Color.argb(205, 31, 33, 40),
                        Color.argb(55, 199, 204, 214), 18, 1);
        final android.graphics.drawable.Drawable focused =
                roundedStroke(Color.argb(235, 40, 43, 52), ACCENT, 18, 2);
        row.setBackground(normal);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(8));
        row.setLayoutParams(lp);
        row.setFocusable(true);
        row.setClickable(true);
        row.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean has) {
                v.setBackground(has ? focused : normal);
            }
        });
        if (click != null) row.setOnClickListener(click);

        TextView iconView = text(icon, 17, TEXT, false);
        iconView.setGravity(Gravity.CENTER);
        iconView.setBackground(rounded(Color.argb(160, 16, 17, 20),
                Color.argb(45, 199, 204, 214), 14));
        row.addView(iconView, new LinearLayout.LayoutParams(dp(42), dp(42)));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(12), 0, dp(8), 0);
        texts.addView(text(title, 15, TEXT, true));
        if (sub != null && !sub.isEmpty()) {
            TextView subView = text(sub, 12, MUTED, false);
            subView.setPadding(0, dp(1), 0, 0);
            texts.addView(subView);
        }
        row.addView(texts, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (right != null && !right.isEmpty()) {
            TextView rightView = text(right, 13, ACCENT, true);
            rightView.setGravity(Gravity.CENTER);
            row.addView(rightView);
        }
        return row;
    }

    private String layoutLabel(String layout) {
        if (LAYOUT_GRID.equals(layout)) return "Grade";
        if (LAYOUT_ROW.equals(layout)) return "Horizontal";
        return "Pastas de consoles";
    }


    private String filterLabel() {
        if (FILTER_ALL.equals(filter)) return "todos os jogos";
        if (FILTER_FAV.equals(filter)) return "favoritos";
        if (FILTER_RECENT.equals(filter)) return "recentes";
        if ("Apps".equals(filter)) return "apps";
        if ("Atalhos".equals(filter)) return "atalhos";
        return Catalog.displayName(filter);
    }

    /** Capas agrupadas: baixar da internet ou voltar às originais. */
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
     * Filtro dinâmico: só aparecem os sistemas que estão de fato na
     * biblioteca (na ordem do catálogo), além de Todos/Favoritos/
     * Recentes e PC/Apps/Atalhos quando existem.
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
                        openFolder = consoleFoldersEnabled()
                                && !FILTER_ALL.equals(filter)
                                && !FILTER_FAV.equals(filter)
                                && !FILTER_RECENT.equals(filter)
                                ? filter : null;
                        refreshHubGrid();
                    }
                })
                .show();
    }

    // ------------------------------------------------- Mark 37: configurações
    // Tela própria escura, com abas e cartões — substitui a caixa
    // cinza gigante. A aba Personalização troca o layout do menu.

    private void showSettingsDialog() {
        showSettingsScreen(settingsTab);
    }

    private void showSettingsScreen(String tab) {
        settingsTab = tab == null ? "Personalização" : tab;
        onPickerScreen = true;
        settingsVisible = true;
        FrameLayout root = rootWithBackground();
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(18), dp(14), dp(18), dp(12));

        // Cabeçalho: voltar, título e engrenagem.
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = glassButton("\u2039", 22);
        back.setContentDescription("Voltar aos jogos");
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showHub(); }
        });
        header.addView(back, new LinearLayout.LayoutParams(dp(44), dp(44)));
        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setPadding(dp(14), 0, dp(8), 0);
        titles.addView(text("Configurações", 24, TEXT, true));
        titles.addView(text("M.A.R.K · Mark 41", 12, MUTED, false));
        header.addView(titles, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView gear = text("\u2699", 24, MUTED, false);
        gear.setGravity(Gravity.CENTER);
        header.addView(gear, new LinearLayout.LayoutParams(dp(44), dp(44)));
        content.addView(header);

        // Abas.
        final String[] tabs = {"Personalização", "Biblioteca",
                "Abertura", "Sistema"};
        LinearLayout tabRow = new LinearLayout(this);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        tabRow.setPadding(0, dp(14), 0, dp(12));
        for (final String name : tabs) {
            boolean selected = name.equals(settingsTab);
            TextView chip = text(name, 13,
                    selected ? ACCENT_DARK : TEXT, true);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(12), dp(9), dp(12), dp(9));
            chip.setBackground(selected
                    ? rounded(ACCENT, 0, 20)
                    : roundedStroke(Color.argb(165, 24, 26, 32),
                            Color.argb(80, 199, 204, 214), 20, 1));
            chip.setFocusable(true);
            chip.setClickable(true);
            LinearLayout.LayoutParams chipLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            chipLp.setMargins(0, 0, dp(8), 0);
            chip.setLayoutParams(chipLp);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    showSettingsScreen(name);
                }
            });
            tabRow.addView(chip);
        }
        HorizontalScrollView tabScroll = new HorizontalScrollView(this);
        tabScroll.setHorizontalScrollBarEnabled(false);
        tabScroll.addView(tabRow);
        content.addView(tabScroll);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(0, 0, 0, dp(10));
        scroll.addView(body);
        content.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        if ("Biblioteca".equals(settingsTab)) {
            buildSettingsLibrary(body);
        } else if ("Abertura".equals(settingsTab)) {
            buildSettingsLaunch(body);
        } else if ("Sistema".equals(settingsTab)) {
            buildSettingsSystem(body);
        } else {
            buildSettingsPersonalization(body);
        }

        TextView hint = text("Voltar retorna aos jogos. "
                + "O layout troca na hora e fica salvo.",
                12, MUTED, false);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, dp(8), 0, 0);
        content.addView(hint);

        root.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);
    }

    private TextView settingsSection(String title) {
        TextView t = text(title, 13, ACCENT, true);
        t.setLetterSpacing(0.14f);
        t.setPadding(dp(2), dp(16), 0, dp(8));
        return t;
    }

    /** Interruptor bonito: trilho arredondado com bolinha. */
    private View settingsSwitch(boolean on) {
        FrameLayout track = new FrameLayout(this);
        track.setBackground(roundedStroke(
                on ? ACCENT : Color.argb(220, 38, 40, 48),
                on ? 0 : Color.argb(90, 199, 204, 214), 16, 1));
        View knob = new View(this);
        knob.setBackground(rounded(on ? ACCENT_DARK : MUTED, 0, 11));
        FrameLayout.LayoutParams knobLp = new FrameLayout.LayoutParams(
                dp(22), dp(22),
                Gravity.CENTER_VERTICAL
                        | (on ? Gravity.END : Gravity.START));
        knobLp.setMargins(dp(4), 0, dp(4), 0);
        track.addView(knob, knobLp);
        track.setLayoutParams(new LinearLayout.LayoutParams(dp(54), dp(32)));
        return track;
    }

    private View settingsToggleRow(String icon, String title, String sub,
                                   boolean on,
                                   View.OnClickListener click) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        final android.graphics.drawable.Drawable normal =
                roundedStroke(Color.argb(205, 31, 33, 40),
                        Color.argb(55, 199, 204, 214), 18, 1);
        final android.graphics.drawable.Drawable focused =
                roundedStroke(Color.argb(235, 40, 43, 52), ACCENT, 18, 2);
        row.setBackground(normal);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(8));
        row.setLayoutParams(lp);
        row.setFocusable(true);
        row.setClickable(true);
        row.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean has) {
                v.setBackground(has ? focused : normal);
            }
        });
        row.setOnClickListener(click);
        TextView iconView = text(icon, 17, TEXT, false);
        iconView.setGravity(Gravity.CENTER);
        iconView.setBackground(rounded(Color.argb(160, 16, 17, 20),
                Color.argb(45, 199, 204, 214), 14));
        row.addView(iconView, new LinearLayout.LayoutParams(dp(42), dp(42)));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(12), 0, dp(10), 0);
        texts.addView(text(title, 15, TEXT, true));
        texts.addView(text(sub, 12, MUTED, false));
        row.addView(texts, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(settingsSwitch(on));
        return row;
    }

    /** Miniatura desenhada do layout (Mark 38: cada prévia com
     *  cara própria — pastas coloridas por console, grade de capas
     *  e fileira com o selecionado em destaque). */
    private View layoutPreview(String layout) {
        LinearLayout preview = new LinearLayout(this);
        preview.setGravity(Gravity.CENTER);
        preview.setPadding(dp(12), dp(10), dp(12), dp(10));
        preview.setBackground(gradient(Color.argb(215, 24, 26, 33),
                Color.argb(215, 12, 13, 17), 16));
        if (LAYOUT_GRID.equals(layout)) {
            preview.setOrientation(LinearLayout.VERTICAL);
            int[][] tones = {
                    {0xFF31556B, 0xFF1D3342}, {0xFF5B3A5E, 0xFF38243B},
                    {0xFF6B4A2F, 0xFF42301E}, {0xFF2F5D4A, 0xFF1E3B2F},
                    {0xFF4A4F5E, 0xFF2E323D}, {0xFF63424A, 0xFF3E2A30}};
            int k = 0;
            for (int r = 0; r < 2; r++) {
                LinearLayout line = new LinearLayout(this);
                line.setOrientation(LinearLayout.HORIZONTAL);
                line.setGravity(Gravity.CENTER);
                for (int c = 0; c < 3; c++) {
                    View block = new View(this);
                    block.setBackground(gradient(tones[k][0],
                            tones[k][1], 7));
                    k++;
                    LinearLayout.LayoutParams blp =
                            new LinearLayout.LayoutParams(dp(30), dp(30));
                    blp.setMargins(dp(3), dp(3), dp(3), dp(3));
                    line.addView(block, blp);
                }
                preview.addView(line);
            }
        } else if (LAYOUT_FOLDERS.equals(layout)) {
            preview.setOrientation(LinearLayout.HORIZONTAL);
            int[][] tones = {
                    {0xFF1F7A8C, 0xFF123F4A}, {0xFF7C4DBD, 0xFF452A6E},
                    {0xFFD97B29, 0xFF7A4315}};
            String[] tags = {"PS2", "GBA", "N64"};
            for (int i = 0; i < 3; i++) {
                boolean middle = i == 1;
                LinearLayout block = new LinearLayout(this);
                block.setOrientation(LinearLayout.VERTICAL);
                block.setGravity(Gravity.CENTER);
                block.setBackground(gradient(tones[i][0], tones[i][1], 10));
                if (middle) {
                    block.setBackground(roundedStroke(tones[i][0],
                            ACCENT, 10, 2));
                }
                TextView tag = text(tags[i], 10, TEXT, true);
                tag.setGravity(Gravity.CENTER);
                block.addView(tag);
                View bar = new View(this);
                bar.setBackground(rounded(Color.argb(150, 255, 255, 255),
                        0, 3));
                LinearLayout.LayoutParams barLp =
                        new LinearLayout.LayoutParams(dp(18), dp(4));
                barLp.setMargins(0, dp(6), 0, 0);
                barLp.gravity = Gravity.CENTER_HORIZONTAL;
                block.addView(bar, barLp);
                LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                        dp(middle ? 40 : 34), dp(middle ? 62 : 52));
                blp.setMargins(dp(4), 0, dp(4), 0);
                blp.gravity = Gravity.CENTER_VERTICAL;
                preview.addView(block, blp);
            }
        } else {
            preview.setOrientation(LinearLayout.HORIZONTAL);
            int[][] tones = {
                    {0xFF2E323D, 0xFF1B1E25}, {0xFF8A93A6, 0xFF4A4F5E},
                    {0xFF3A3E49, 0xFF22252D}, {0xFF2E323D, 0xFF1B1E25}};
            for (int i = 0; i < 4; i++) {
                boolean selected = i == 1;
                View block = new View(this);
                block.setBackground(selected
                        ? roundedStroke(tones[i][0], ACCENT, 9, 2)
                        : gradient(tones[i][0], tones[i][1], 9));
                block.setAlpha(selected ? 1f : 0.75f);
                LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                        dp(selected ? 38 : 30), dp(selected ? 64 : 50));
                blp.setMargins(dp(4), 0, dp(4), 0);
                blp.gravity = Gravity.CENTER_VERTICAL;
                preview.addView(block, blp);
            }
        }
        preview.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(88)));
        return preview;
    }

    private View layoutCard(final String layout, String title, String desc) {
        final boolean selected = layout.equals(homeLayout());
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(12), dp(12), dp(12), dp(12));
        final android.graphics.drawable.Drawable normal = selected
                ? roundedStroke(Color.argb(240, 38, 41, 50), ACCENT, 22, 2)
                : roundedStroke(Color.argb(205, 31, 33, 40),
                        Color.argb(55, 199, 204, 214), 22, 1);
        final android.graphics.drawable.Drawable focused =
                roundedStroke(Color.argb(245, 44, 47, 58), ACCENT, 22, 2);
        card.setBackground(normal);
        card.setElevation(dp(selected ? 6 : 2));
        card.setFocusable(true);
        card.setClickable(true);
        card.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean has) {
                v.setBackground(has ? focused : normal);
            }
        });
        card.addView(layoutPreview(layout));
        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        titleRow.setPadding(0, dp(10), 0, 0);
        titleRow.addView(text(title, 16, TEXT, true),
                new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (selected) {
            TextView using = text("\u2713 usando", 11, ACCENT_DARK, true);
            using.setPadding(dp(9), dp(3), dp(9), dp(3));
            using.setBackground(rounded(ACCENT, 0, 12));
            titleRow.addView(using);
        }
        card.addView(titleRow);
        TextView descView = text(desc, 12, MUTED, false);
        descView.setPadding(0, dp(2), 0, 0);
        card.addView(descView);
        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                setHomeLayout(layout);
                openFolder = null;
                filter = FILTER_ALL;
                hubQuery = "";
                toast("Layout " + layoutLabel(layout)
                        + " ligado, senhor Stark.");
                showSettingsScreen("Personalização");
            }
        });
        return card;
    }

    private void buildSettingsPersonalization(LinearLayout body) {
        body.addView(settingsSection("LAYOUT DO MENU"));
        TextView layoutHint = text("A troca de menu fica só aqui: "
                + "pastas de consoles, grade ou horizontal. "
                + "A tela principal fica limpa, só com os jogos.",
                12, MUTED, false);
        layoutHint.setPadding(dp(2), 0, dp(2), dp(10));
        body.addView(layoutHint);
        LinearLayout cards = new LinearLayout(this);
        boolean land = isLandscape();
        cards.setOrientation(land
                ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        String[][] options = {
                {LAYOUT_FOLDERS, "Pastas de consoles",
                        "Fileira de consoles; toque num deles e veja "
                                + "só os jogos dele. Instala emulador "
                                + "pela pasta."},
                {LAYOUT_GRID, "Grade",
                        "Todas as capas numa grade espaçosa, "
                                + "como console portátil."},
                {LAYOUT_ROW, "Horizontal",
                        "Jogos em fileira: arraste com o dedo ou "
                                + "ande com o controle. A abre, B volta."}
        };
        for (String[] option : options) {
            View card = layoutCard(option[0], option[1], option[2]);
            LinearLayout.LayoutParams lp = land
                    ? new LinearLayout.LayoutParams(0,
                            ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    : new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, land ? dp(10) : 0, dp(10));
            card.setLayoutParams(lp);
            cards.addView(card);
        }
        body.addView(cards);

        body.addView(settingsSection("FUNDO"));
        // Mark 41: três fontes de fundo — Ambiente Full HD (capa
        // da seleção, nítida), skin de fábrica ou imagem própria.
        final String mode = bgMode();
        String[][] bgOptions = {
                {BackgroundView.BG_AMBIENT, "Ambiente Full HD",
                        "Capa do console/jogo selecionado, em alta "
                                + "resolução atrás dos cartões"},
                {BackgroundView.BG_FACTORY, "Skin de fábrica",
                        "Grafite, névoa, partículas, grade ou aurora"},
                {BackgroundView.BG_CUSTOM, "Imagem própria",
                        "Uma imagem sua ou de terceiros, do celular"}
        };
        for (String[] option : bgOptions) {
            final String value = option[0];
            body.addView(menuRow("\uD83C\uDFA8", option[1], option[2],
                    value.equals(mode) ? "\u2713" : "",
                    new View.OnClickListener() {
                @Override public void onClick(View v) {
                    prefs.edit().putString("bg_mode", value).apply();
                    if (BackgroundView.BG_CUSTOM.equals(value)
                            && (backgroundBitmap == null)) {
                        String skin = prefs.getString("skin",
                                BackgroundView.SKIN_GRAPHITE);
                        if (!BackgroundView.SKIN_CUSTOM.equals(skin)
                                && !BackgroundView.SKIN_CUSTOM_PARTICLES
                                        .equals(skin)) {
                            prefs.edit().putString("skin",
                                    BackgroundView.SKIN_CUSTOM).apply();
                        }
                        pickImage(REQ_BACKGROUND);
                    } else {
                        applyBackground();
                        showSettingsScreen("Personalização");
                    }
                }
            }));
        }
        if (BackgroundView.BG_FACTORY.equals(mode)
                || BackgroundView.BG_CUSTOM.equals(mode)) {
            String currentSkin = prefs.getString("skin",
                    BackgroundView.SKIN_GRAPHITE);
            String[] skinLabels = skinLabels();
            String[] skinValues = skinValues();
            for (int i = 0; i < skinLabels.length; i++) {
                final String value = skinValues[i];
                boolean custom = BackgroundView.SKIN_CUSTOM.equals(value)
                        || BackgroundView.SKIN_CUSTOM_PARTICLES.equals(value);
                if (custom != BackgroundView.BG_CUSTOM.equals(mode)) {
                    continue;
                }
                body.addView(menuRow("\u2728", skinLabels[i],
                        custom ? "Escolher/trocar a imagem do celular"
                                : BackgroundView.SKIN_IRON_616.equals(value)
                                        ? "Vermelho profundo e dourado, "
                                                + "brilho de reator"
                                : BackgroundView.SKIN_SUPERIOR.equals(value)
                                        ? "Prata e preto, luz fria "
                                                + "premium e sombria"
                                        : "Skin de fábrica do fundo",
                        value.equals(currentSkin) ? "\u2713" : "",
                        new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        prefs.edit().putString("skin", value).apply();
                        if (custom) {
                            pickImage(REQ_BACKGROUND);
                        } else {
                            applyBackground();
                            showSettingsScreen("Personalização");
                        }
                    }
                }));
                if (BackgroundView.SKIN_IRON_616.equals(value)
                        || BackgroundView.SKIN_SUPERIOR.equals(value)) {
                    View preview = new View(this);
                    boolean iron = BackgroundView.SKIN_IRON_616
                            .equals(value);
                    preview.setBackground(gradient(
                            iron ? Color.rgb(112, 18, 22)
                                    : Color.rgb(74, 82, 96),
                            iron ? Color.rgb(28, 8, 10)
                                    : Color.rgb(10, 11, 15), 14));
                    LinearLayout.LayoutParams plp =
                            new LinearLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    dp(44));
                    plp.setMargins(dp(14), 0, dp(14), dp(10));
                    preview.setLayoutParams(plp);
                    body.addView(preview);
                }
            }
        }

        body.addView(settingsSection("CAPAS"));
        final boolean showNames = prefs.getBoolean("show_names", true);
        body.addView(settingsToggleRow("\uD83C\uDFF7",
                "Mostrar nomes dos jogos",
                "Nome sobre a capa, na grade e na fileira",
                showNames, new View.OnClickListener() {
            @Override public void onClick(View v) {
                prefs.edit().putBoolean("show_names", !showNames).apply();
                showSettingsScreen("Personalização");
            }
        }));
    }

    private void buildSettingsLibrary(LinearLayout body) {
        body.addView(settingsSection("BIBLIOTECA"));
        body.addView(menuRow("\u25a6", "Mostrar",
                "Agora: " + filterLabel(), "\u203a",
                new View.OnClickListener() {
            @Override public void onClick(View v) { showFilterDialog(); }
        }));
        final boolean hideEmus = prefs.getBoolean("hide_emulators", false);
        body.addView(settingsToggleRow("\uD83D\uDD79",
                "Ocultar emuladores da grade",
                "Esconde os apps de emulador; os jogos continuam",
                hideEmus, new View.OnClickListener() {
            @Override public void onClick(View v) {
                prefs.edit().putBoolean("hide_emulators", !hideEmus).apply();
                showSettingsScreen("Biblioteca");
            }
        }));
        body.addView(settingsSection("ADICIONAR"));
        body.addView(menuRow("\uD83C\uDFAE", "Adicionar jogo do GameHub",
                "Pelo nome, com capa automática", "\u203a",
                new View.OnClickListener() {
            @Override public void onClick(View v) { showPcGameMenu(); }
        }));
        body.addView(menuRow("\uD83D\uDCF1", "Adicionar app",
                "Um app instalado vira jogo da grade", "\u203a",
                new View.OnClickListener() {
            @Override public void onClick(View v) { showAppPicker(); }
        }));
        body.addView(menuRow("\uD83D\uDCC1", "Pasta de jogos (ROMs)",
                "Escanear uma pasta de emulador", "\u203a",
                new View.OnClickListener() {
            @Override public void onClick(View v) {
                showFolderSystemDialog();
            }
        }));
        body.addView(settingsSection("CAPAS E EMULADORES"));
        body.addView(menuRow("\uD83D\uDDBC", "Capas",
                "Baixar da internet ou restaurar as originais", "\u203a",
                new View.OnClickListener() {
            @Override public void onClick(View v) { showCoversMenu(); }
        }));
        body.addView(menuRow("\uD83D\uDD79", "Emuladores",
                "Detectados e padrão de cada sistema", "\u203a",
                new View.OnClickListener() {
            @Override public void onClick(View v) { showEmulatorsScreen(); }
        }));
    }

    private void buildSettingsLaunch(LinearLayout body) {
        boolean running = GameHubAutoService.isRunning();
        body.addView(settingsSection("ABERTURA AUTOMÁTICA"));
        if (!running) {
            // Aviso bem visível: sem isso o M.A.R.K não entra no jogo
            // sozinho (GameHub, aGBA, retorno automático).
            LinearLayout warning = new LinearLayout(this);
            warning.setOrientation(LinearLayout.HORIZONTAL);
            warning.setGravity(Gravity.CENTER_VERTICAL);
            warning.setPadding(dp(14), dp(12), dp(14), dp(12));
            warning.setBackground(roundedStroke(
                    Color.argb(235, 58, 42, 18),
                    Color.parseColor("#F59E0B"), 20, 2));
            LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            wlp.setMargins(0, 0, 0, dp(10));
            warning.setLayoutParams(wlp);
            warning.setFocusable(true);
            warning.setClickable(true);
            warning.addView(text("\u26a0", 22,
                    Color.parseColor("#FBBF24"), true));
            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.setPadding(dp(12), 0, 0, 0);
            texts.addView(text("Abertura automática desligada",
                    15, TEXT, true));
            texts.addView(text("Sem permitir as configurações restritas "
                    + "e ligar a acessibilidade do M.A.R.K, ele não "
                    + "funciona direito: não entra no jogo do GameHub/"
                    + "aGBA sozinho nem volta para a grade. "
                    + "Toque aqui para ativar.", 12,
                    Color.parseColor("#FDE68A"), false));
            warning.addView(texts, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            warning.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    showGameHubAutoGuide(null);
                }
            });
            body.addView(warning);
        } else {
            body.addView(menuRow("\u2713", "Abertura automática ligada",
                    "GameHub, aGBA e retorno para a grade funcionando",
                    "", new View.OnClickListener() {
                @Override public void onClick(View v) {
                    showGameHubAutoGuide(null);
                }
            }));
        }
        body.addView(menuRow("\u26a1", "Abertura automática",
                "Estado: " + gameHubAutoStateLabel()
                        + " · toque para o passo a passo", "\u203a",
                new View.OnClickListener() {
            @Override public void onClick(View v) {
                showGameHubAutoGuide(null);
            }
        }));

        body.addView(settingsSection("VOLTAR DO JOGO"));
        final boolean portableOn =
                GameHubAutoService.isPortableConsoleEnabled(this);
        body.addView(settingsToggleRow("\uD83C\uDFAE",
                "Modo console automático ao abrir jogo",
                "Entrou num jogo, sair volta para a grade sozinho",
                portableOn, new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean next = !portableOn;
                GameHubAutoService.setPortableConsoleEnabled(
                        MainActivity.this, next);
                toast(next
                        ? (GameHubAutoService.isRunning()
                                ? "Modo console automático ligado."
                                : "Ligado. Ele usa a acessibilidade "
                                        + "do M.A.R.K; ative acima.")
                        : "Modo console automático desligado.");
                showSettingsScreen("Abertura");
            }
        }));
        body.addView(menuRow("\uD83E\uDDEA", "Diagnóstico da abertura",
                "Última abertura, para copiar e mandar se falhar",
                "\u203a", new View.OnClickListener() {
            @Override public void onClick(View v) {
                showGameHubDiagnostic();
            }
        }));
    }

    private void buildSettingsSystem(LinearLayout body) {
        final boolean consoleOn = isDefaultHomeApp();
        body.addView(settingsSection("MODO CONSOLE"));
        body.addView(settingsToggleRow("\uD83D\uDDA5",
                "Modo console (tela inicial)",
                consoleOn
                        ? "Ligado: o Início abre o M.A.R.K. "
                                + "Toque para voltar ao normal."
                        : "Desligado: ligar faz o Início abrir "
                                + "o M.A.R.K, como mini console.",
                consoleOn, new View.OnClickListener() {
            @Override public void onClick(View v) {
                showConsoleModeDialog();
            }
        }));
        if (consoleOn) {
            body.addView(menuRow("\u25a6", "Todos os apps",
                    "Telefone, configurações e o resto do celular",
                    "\u203a", new View.OnClickListener() {
                @Override public void onClick(View v) { showAllApps(); }
            }));
        }
        body.addView(settingsSection("SOBRE"));
        body.addView(menuRow("\u2699", "Layout do menu",
                "Agora: " + layoutLabel(homeLayout())
                        + " · trocar em Personalização", "\u203a",
                new View.OnClickListener() {
            @Override public void onClick(View v) {
                showSettingsScreen("Personalização");
            }
        }));
        int count = groupedRepresentatives().size();
        body.addView(menuRow("\uD83C\uDFAE",
                "M.A.R.K · Mark 40 — XL \u2018Shotgun\u2019",
                gamesCountText(count) + " na biblioteca · "
                        + "20 sistemas no Android", "",
                null));
        // Mark 40: homenagem ao número — a XL "Shotgun" é a
        // armadura de hipervelocidade da House Party Protocol.
        body.addView(menuRow("\u26A1", "XL \u2018Shotgun\u2019",
                "Homenagem à armadura de hipervelocidade da "
                        + "House Party Protocol (Homem de Ferro 3): "
                        + "rápida para entrar no jogo.", "",
                null));
    }


    // ------------------------------------------------------------ modo console

    /**
     * O M.A.R.K é de verdade o app de tela inicial padrão agora?
     * Detecção real no sistema (papel HOME ou resolução do intent
     * HOME), nunca uma preferência salva — o estado mostrado na
     * bolinha é sempre o estado de verdade.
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
     * Ligar/desligar o modo console. Diálogo curto antes, explicando o
     * que muda e como voltar; a troca em si é sempre confirmada pelo
     * usuário na tela do sistema (o app não vira padrão sozinho).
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
     * Pede o papel de tela inicial pelo fluxo oficial (RoleManager
     * ROLE_HOME, Android 10+): o sistema mostra a confirmação. Se o
     * papel não estiver disponível ou o pedido falhar, cai para a
     * tela de apps padrão do sistema.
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
                // Sem fluxo de papel neste aparelho: tela de padrões.
            }
        }
        openDefaultHomeSettings();
    }

    /**
     * Abre direto a tela do sistema para escolher o app de tela
     * inicial (desligar o modo console, ou ligar sem RoleManager),
     * com fallbacks graciosos até as Configurações gerais.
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
                // Tenta a próxima tela.
            }
        }
        pendingConsoleAction = 0;
        toast("Abra Configurações \u2192 Apps \u2192 Escolher apps "
                + "padrão \u2192 App da tela inicial.");
    }

    /** Ao voltar da tela do sistema: avisa o resultado de verdade. */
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
     * Todos os apps instalados (telefone, configurações, tudo), com
     * busca: tocar abre o app. É o acesso ao resto do celular no modo
     * console, além do filtro Apps/busca da grade.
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
                            GameHubAutoService.armPortableConsole(
                                    MainActivity.this, app.pkg, app.label);
                            startActivity(intent);
                        } catch (Exception e) {
                            toast("Não consegui abrir " + app.label + ".");
                        }
                    }
                });
    }

    // ------------------------------------------------------------ tela de emuladores

    private void showEmulatorsScreen() {
        onPickerScreen = true;
        settingsVisible = false;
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

        // Só sistemas com emulador detectado ou jogo na biblioteca;
        // o resto do catálogo entra pelo "Adicionar manualmente".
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
        // Mark 39: instalar emulador de qualquer console (inclusive
        // sem jogo ainda) fica aqui, já que o menu de pastas só
        // mostra consoles com jogos.
        LinearLayout installRow = new LinearLayout(this);
        installRow.setOrientation(LinearLayout.HORIZONTAL);
        installRow.setGravity(Gravity.CENTER_VERTICAL);
        installRow.setPadding(dp(12), dp(12), dp(12), dp(12));
        installRow.setBackground(rounded(Color.argb(215, 27, 28, 32),
                ACCENT, 16));
        LinearLayout.LayoutParams installLp =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
        installLp.setMargins(0, 0, 0, dp(10));
        installRow.setLayoutParams(installLp);
        installRow.addView(text("⬇  Instalar emulador de um console",
                15, TEXT, true));
        installRow.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                showInstallConsolePicker();
            }
        });
        listBox.addView(installRow);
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
        if (MODE_RETRO_GAMEBOY.equals(mode))
            return "Entra no jogo (Retro Gameboy, automático)";
        if (MODE_AGBA.equals(mode))
            return "Entra no jogo (aGBA, automático)";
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
                                        "Retro Gameboy (entra no jogo, automático)",
                                        "aGBA (entra no jogo, automático)",
                                        "Só abrir o app"
                                };
                                final String[] modes = {
                                        MODE_VIEW, MODE_BOOTPATH, MODE_GAMEPATH,
                                        MODE_DOLPHIN, MODE_RETROARCH,
                                        MODE_VITA3K, MODE_SWITCH,
                                        MODE_RETRO_GAMEBOY, MODE_AGBA,
                                        MODE_OPEN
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

    // ------------------------------------------------------------ Mark 33: grupos e pastas

    /** Layout atual da tela principal (Mark 37). */
    private String homeLayout() {
        String layout = prefs.getString("home_layout", null);
        if (LAYOUT_GRID.equals(layout) || LAYOUT_ROW.equals(layout)
                || LAYOUT_FOLDERS.equals(layout)) {
            return layout;
        }
        return prefs.getBoolean("console_folders", true)
                ? LAYOUT_FOLDERS : LAYOUT_GRID;
    }

    private void setHomeLayout(String layout) {
        SharedPreferences.Editor editor = prefs.edit()
                .putString("home_layout", layout)
                .putBoolean("console_folders",
                        LAYOUT_FOLDERS.equals(layout));
        if (LAYOUT_GRID.equals(layout) || LAYOUT_ROW.equals(layout)) {
            // Guarda o último layout de jogos usado (grade ou
            // horizontal); a troca em si é na Personalização.
            editor.putString("last_game_layout", layout);
        }
        editor.apply();
    }

    private boolean consoleFoldersEnabled() {
        return LAYOUT_FOLDERS.equals(homeLayout());
    }

    private boolean isFolderRoot() {
        return consoleFoldersEnabled() && openFolder == null
                && FILTER_ALL.equals(filter)
                && (hubQuery == null || hubQuery.trim().isEmpty());
    }

    /** Nome do arquivo de um item ROM (pela URI), ou o nome dele. */
    private String fileNameOfItem(Item it) {
        if (it.uri != null && !it.uri.isEmpty()) {
            String decoded = Uri.decode(it.uri);
            int slash = decoded.lastIndexOf('/');
            String file = slash >= 0 ? decoded.substring(slash + 1) : decoded;
            if (!file.isEmpty()) return file;
        }
        return it.name == null ? "" : it.name;
    }

    private Item cloneItem(Item src) {
        Item it = new Item();
        it.id = src.id; it.type = src.type; it.name = src.name;
        it.pkg = src.pkg; it.activity = src.activity;
        it.intentUri = src.intentUri; it.uri = src.uri;
        it.system = src.system; it.emulatorPkg = src.emulatorPkg;
        it.steamAppId = src.steamAppId; it.localGameId = src.localGameId;
        it.launcher = src.launcher; it.shortcutId = src.shortcutId;
        it.shortcutUser = src.shortcutUser; it.coverPath = src.coverPath;
        it.coverSource = src.coverSource;
        it.coverOriginal = src.coverOriginal;
        it.homeShortcut = src.homeShortcut; it.favorite = src.favorite;
        it.groupName = src.groupName; it.lastUsed = src.lastUsed;
        it.created = src.created;
        return it;
    }

    // Partes de cada grupo, pela id do representante (reconstruído a
    // cada listagem; os arquivos continuam todos na biblioteca).
    private final Map<String, List<Item>> groupPartsById =
            new HashMap<String, List<Item>>();

    private List<Item> groupParts(Item representative) {
        List<Item> parts = groupPartsById.get(representative.id);
        if (parts != null && !parts.isEmpty()) return parts;
        Item original = findItem(representative.id);
        List<Item> single = new ArrayList<Item>();
        single.add(original != null ? original : representative);
        return single;
    }

    /**
     * Uma entrada por jogo: .gdi/.cue + faixas e Disc/Part 1/2/3 do
     * mesmo título viram uma capa só (como no Redream). O
     * representante é a entrada certa para abrir (disco 1, .gdi/.cue
     * antes das faixas); favorito/recência/capa são do grupo.
     * Itens antigos são reagrupados na leitura, sem apagar nada.
     */
    private List<Item> groupedRepresentatives() {
        Map<String, List<Item>> groups =
                new java.util.LinkedHashMap<String, List<Item>>();
        Map<String, List<Item>> trackOnlyByFolder =
                new HashMap<String, List<Item>>();
        for (Item it : items) {
            if (!Item.TYPE_ROM.equals(it.type)) {
                List<Item> single = new ArrayList<Item>();
                single.add(it);
                groups.put("item|" + it.id, single);
                continue;
            }
            GameGrouping.Part part =
                    GameGrouping.parse(fileNameOfItem(it));
            String folder = parentPathOfUri(it.uri == null ? "" : it.uri);
            if (part.baseKey.isEmpty()) {
                String key = it.system + "|" + folder.toLowerCase(Locale.ROOT);
                List<Item> list = trackOnlyByFolder.get(key);
                if (list == null) {
                    list = new ArrayList<Item>();
                    trackOnlyByFolder.put(key, list);
                }
                list.add(it);
                continue;
            }
            String key = GameGrouping.groupKey(it.system, folder, part);
            List<Item> list = groups.get(key);
            if (list == null) {
                list = new ArrayList<Item>();
                groups.put(key, list);
            }
            list.add(it);
        }
        // Faixas sem título (track01.bin/.raw): entram no grupo do
        // jogo da mesma pasta quando há um só candidato com entrada
        // (.gdi/.cue/.cdi); sem candidato, não viram jogo na grade.
        for (Map.Entry<String, List<Item>> entry
                : trackOnlyByFolder.entrySet()) {
            String folderKey = entry.getKey();
            List<Item> candidate = null;
            int candidates = 0;
            for (Map.Entry<String, List<Item>> group : groups.entrySet()) {
                if (!group.getKey().startsWith(folderKey + "|")) continue;
                for (Item it : group.getValue()) {
                    String ext = GameGrouping.extensionOf(fileNameOfItem(it));
                    if ("gdi".equals(ext) || "cue".equals(ext)
                            || "cdi".equals(ext) || "m3u".equals(ext)) {
                        candidate = group.getValue();
                        candidates++;
                        break;
                    }
                }
            }
            if (candidates == 1 && candidate != null) {
                candidate.addAll(entry.getValue());
            }
        }

        groupPartsById.clear();
        List<Item> representatives = new ArrayList<Item>();
        for (List<Item> parts : groups.values()) {
            if (parts.isEmpty()) continue;
            List<Item> sorted = new ArrayList<Item>(parts);
            Collections.sort(sorted, new Comparator<Item>() {
                @Override public int compare(Item a, Item b) {
                    GameGrouping.Part pa =
                            GameGrouping.parse(fileNameOfItem(a));
                    GameGrouping.Part pb =
                            GameGrouping.parse(fileNameOfItem(b));
                    if (pa.launchable != pb.launchable) {
                        return pa.launchable ? -1 : 1;
                    }
                    int da = pa.disc > 0 ? pa.disc : 1;
                    int db = pb.disc > 0 ? pb.disc : 1;
                    if (da != db) return da - db;
                    int la = GameGrouping.launchPriority(pa.ext);
                    int lb = GameGrouping.launchPriority(pb.ext);
                    if (la != lb) return la - lb;
                    if (pa.track != pb.track) return pa.track - pb.track;
                    return fileNameOfItem(a)
                            .compareToIgnoreCase(fileNameOfItem(b));
                }
            });
            Item head = sorted.get(0);
            // Grupo só de faixas não é jogo.
            if (Item.TYPE_ROM.equals(head.type)
                    && !GameGrouping.parse(fileNameOfItem(head)).launchable) {
                continue;
            }
            Item representative = cloneItem(head);
            boolean favorite = false;
            long lastUsed = 0L;
            String groupName = "";
            for (Item part : sorted) {
                favorite = favorite || part.favorite;
                lastUsed = Math.max(lastUsed, part.lastUsed);
                if (groupName.isEmpty() && part.groupName != null) {
                    groupName = part.groupName;
                }
                if ((representative.coverPath == null
                        || representative.coverPath.isEmpty())
                        && part.coverPath != null
                        && !part.coverPath.isEmpty()) {
                    representative.coverPath = part.coverPath;
                    representative.coverSource = part.coverSource;
                }
            }
            representative.favorite = favorite;
            representative.lastUsed = lastUsed;
            if (!groupName.isEmpty()) {
                representative.name = groupName;
                representative.groupName = groupName;
            } else if (sorted.size() > 1) {
                String display = GameGrouping.parse(fileNameOfItem(head))
                        .displayBase;
                if (!display.isEmpty()) representative.name = display;
            }
            groupPartsById.put(representative.id, sorted);
            representatives.add(representative);
        }
        return representatives;
    }

    /** Discos/partes que dá para abrir (sem as faixas). */
    private List<Item> launchableParts(Item representative) {
        List<Item> parts = groupParts(representative);
        boolean hasEntry = false;
        for (Item part : parts) {
            String ext = GameGrouping.extensionOf(fileNameOfItem(part));
            if ("gdi".equals(ext) || "cue".equals(ext)
                    || "m3u".equals(ext)) {
                hasEntry = true;
            }
        }
        List<Item> out = new ArrayList<Item>();
        Set<Integer> seenDiscs = new HashSet<Integer>();
        for (Item part : parts) {
            GameGrouping.Part parsed =
                    GameGrouping.parse(fileNameOfItem(part));
            if (!parsed.launchable) continue;
            // Com .gdi/.cue no grupo, o .bin/.img do mesmo disco é
            // faixa de dados, não um disco para escolher.
            if (hasEntry && ("bin".equals(parsed.ext)
                    || "img".equals(parsed.ext))) {
                continue;
            }
            int disc = parsed.disc > 0 ? parsed.disc : 1;
            if (parts.size() > 1 && !seenDiscs.add(disc)) continue;
            out.add(part);
        }
        if (out.isEmpty() && !parts.isEmpty()) out.add(parts.get(0));
        return out;
    }

    private void showDiscChooser(final Item representative) {
        final List<Item> discs = launchableParts(representative);
        if (discs.size() <= 1) {
            launchItem(representative);
            return;
        }
        String[] labels = new String[discs.size()];
        for (int i = 0; i < discs.size(); i++) {
            Item part = discs.get(i);
            labels[i] = GameGrouping.discLabel(
                    GameGrouping.parse(fileNameOfItem(part)),
                    fileNameOfItem(part));
        }
        new AlertDialog.Builder(this)
                .setTitle(representative.name)
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        launchItem(cloneItem(discs.get(which)));
                    }
                })
                .show();
    }

    /** Uma pasta de console na raiz estilo menu de console. */
    private static class FolderEntry {
        String key;
        String label;
        String shortLabel;
        int count;
        int color;
        // Mark 40: até 4 jogos reais da pasta para o mosaico de capas.
        List<Item> coverItems = new ArrayList<Item>();
    }

    /** Capas reais primeiro; recentes/favoritos mandam na ordem. */
    private List<Item> folderCoverItems(List<Item> source,
                                        final boolean recentFirst) {
        List<Item> sorted = new ArrayList<Item>(source);
        Collections.sort(sorted, new Comparator<Item>() {
            @Override public int compare(Item a, Item b) {
                boolean aCover = a.coverPath != null
                        && !a.coverPath.isEmpty();
                boolean bCover = b.coverPath != null
                        && !b.coverPath.isEmpty();
                if (aCover != bCover) return aCover ? -1 : 1;
                if (recentFirst && a.lastUsed != b.lastUsed) {
                    return Long.compare(b.lastUsed, a.lastUsed);
                }
                if (a.favorite != b.favorite) return a.favorite ? -1 : 1;
                if (a.lastUsed != b.lastUsed) {
                    return Long.compare(b.lastUsed, a.lastUsed);
                }
                return a.name.compareToIgnoreCase(b.name);
            }
        });
        List<Item> out = new ArrayList<Item>();
        Set<String> seen = new HashSet<String>();
        for (Item item : sorted) {
            String artKey = item.coverPath != null
                    && !item.coverPath.isEmpty()
                    ? item.coverPath : "item:" + item.id;
            if (!seen.add(artKey)) continue;
            out.add(item);
            if (out.size() >= 4) break;
        }
        return out;
    }

    private int folderColor(String key) {
        String[] palette = {"#2563EB", "#DC2626", "#059669", "#D97706",
                "#7C3AED", "#0891B2", "#DB2777", "#4D7C0F", "#B45309",
                "#0F766E", "#9333EA", "#1D4ED8"};
        int hash = key == null ? 0 : Math.abs(key.hashCode());
        return Color.parseColor(palette[hash % palette.length]);
    }

    private List<FolderEntry> folderEntries() {
        List<Item> representatives = groupedRepresentatives();
        boolean hideEmus = prefs.getBoolean("hide_emulators", false);
        Set<String> emuPkgs = new HashSet<String>();
        if (hideEmus) {
            for (Emu emu : detectEmulators()) emuPkgs.add(emu.pkg);
        }
        Map<String, Integer> counts = new HashMap<String, Integer>();
        Map<String, List<Item>> byKey =
                new HashMap<String, List<Item>>();
        List<Item> favoriteItems = new ArrayList<Item>();
        List<Item> recentItems = new ArrayList<Item>();
        int favorites = 0, recents = 0;
        for (Item it : representatives) {
            if (hideEmus && Item.TYPE_APP.equals(it.type)
                    && emuPkgs.contains(it.pkg)) continue;
            if (it.favorite) {
                favorites++;
                favoriteItems.add(it);
            }
            if (it.lastUsed > 0) {
                recents++;
                recentItems.add(it);
            }
            String key;
            if (Item.TYPE_ROM.equals(it.type)) key = it.system;
            else if (Item.TYPE_PC.equals(it.type)) key = Item.SYS_PC;
            else if (Item.TYPE_APP.equals(it.type)) key = "Apps";
            else key = "Atalhos";
            Integer count = counts.get(key);
            counts.put(key, count == null ? 1 : count + 1);
            List<Item> bucket = byKey.get(key);
            if (bucket == null) {
                bucket = new ArrayList<Item>();
                byKey.put(key, bucket);
            }
            bucket.add(it);
        }
        List<FolderEntry> out = new ArrayList<FolderEntry>();
        if (favorites > 0) {
            FolderEntry entry = new FolderEntry();
            entry.key = FILTER_FAV; entry.label = "Favoritos";
            entry.shortLabel = "★"; entry.count = favorites;
            entry.color = Color.parseColor("#B45309");
            entry.coverItems = folderCoverItems(favoriteItems, true);
            out.add(entry);
        }
        if (recents > 0) {
            FolderEntry entry = new FolderEntry();
            entry.key = FILTER_RECENT; entry.label = "Recentes";
            entry.shortLabel = "◷"; entry.count = recents;
            entry.color = Color.parseColor("#0F766E");
            entry.coverItems = folderCoverItems(recentItems, true);
            out.add(entry);
        }
        // Mark 39: só consoles em que ele tem jogos. Pasta vazia
        // (0 jogos) polui o menu — instalar emulador de console sem
        // jogo continua na tela Emuladores (menu/configurações).
        for (Catalog.SysDef def : Catalog.all()) {
            Integer count = counts.get(def.id);
            if (count == null || count.intValue() <= 0) continue;
            FolderEntry entry = new FolderEntry();
            entry.key = def.id; entry.label = def.full;
            entry.shortLabel = def.display;
            entry.count = count.intValue();
            entry.color = folderColor(def.id);
            List<Item> bucket = byKey.get(def.id);
            entry.coverItems = folderCoverItems(
                    bucket == null ? new ArrayList<Item>() : bucket,
                    false);
            out.add(entry);
        }
        String[][] extras = {{Item.SYS_GAME, "Outros", "Outros"},
                {Item.SYS_PC, "PC", "PC"},
                {"Apps", "Apps", "Apps"},
                {"Atalhos", "Atalhos", "Atalhos"}};
        for (String[] extra : extras) {
            Integer count = counts.get(extra[0]);
            if (count == null) continue;
            FolderEntry entry = new FolderEntry();
            entry.key = extra[0]; entry.label = extra[1];
            entry.shortLabel = extra[2]; entry.count = count;
            entry.color = folderColor(extra[0]);
            List<Item> bucket = byKey.get(extra[0]);
            entry.coverItems = folderCoverItems(
                    bucket == null ? new ArrayList<Item>() : bucket,
                    false);
            out.add(entry);
        }
        return out;
    }

    // ------------------------------------------------- Mark 35: instalar

    /** Pacote instalado de uma opção, ou null se nenhum variant está. */
    private String installedOptionPkg(Catalog.InstallOption option) {
        if (option == null) return null;
        for (String pkg : option.pkgs) {
            if (isInstalled(pkg)) return pkg;
        }
        return null;
    }

    /** Emulador efetivo do sistema (padrão escolhido ou 1º detectado). */
    private Emu effectiveEmulator(String system) {
        List<Emu> emus = emulatorsForSystem(system);
        if (emus.isEmpty()) return null;
        String def = prefs.getString("emu_default_" + system, "");
        for (Emu emu : emus) {
            if (emu.pkg.equals(def)) return emu;
        }
        return emus.get(0);
    }

    /**
     * Abre a Play Store ou a página oficial do emulador. Quem instala
     * é o usuário, tocando lá; ao voltar, o estado do cartão atualiza
     * (onResume invalida a detecção e redesenha o menu).
     */
    private void openInstallOption(Catalog.InstallOption option) {
        if (option == null || option.url == null) return;
        String url = option.url;
        try {
            if (url.startsWith("https://play.google.com/store/apps/details?id=")) {
                String pkg = url.substring(url.indexOf("id=") + 3);
                Intent market = new Intent(Intent.ACTION_VIEW,
                        Uri.parse("market://details?id=" + pkg));
                market.setPackage("com.android.vending");
                market.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    startActivity(market);
                    toast("Instale o " + option.label
                            + " e volte, senhor Stark.");
                    return;
                } catch (Exception ignored) {
                    // Sem Play Store: cai para a página web da loja.
                }
            }
            Intent web = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            web.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(web);
            toast("Instale o " + option.label + " e volte, senhor Stark.");
        } catch (Exception e) {
            toast("Não consegui abrir a página do " + option.label + ".");
        }
    }

    /**
     * Lista de emuladores aceitos do console, do menu de pastas:
     * recomendado gratuito em destaque, ✓ no instalado (tocar vira o
     * padrão/troca), "Instalar" nos outros leva à loja/página oficial.
     */
    /** Escolher o console para instalar emulador (Mark 39). */
    private void showInstallConsolePicker() {
        final List<Catalog.SysDef> defs = Catalog.all();
        String[] labels = new String[defs.size()];
        for (int i = 0; i < defs.size(); i++) {
            Emu emu = effectiveEmulator(defs.get(i).id);
            labels[i] = defs.get(i).full
                    + (emu != null ? "  ·  ✓ " + emu.label
                            : "  ·  sem emulador");
        }
        new AlertDialog.Builder(this)
                .setTitle("Instalar emulador de qual console?")
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        showEmulatorInstallDialog(defs.get(which).id);
                    }
                })
                .setNegativeButton("Fechar", null)
                .show();
    }

    private void showEmulatorInstallDialog(final String system) {
        Catalog.SysDef def = Catalog.byId(system);
        if (def == null) return;
        invalidateEmulators();
        final List<Catalog.InstallOption> options =
                Catalog.installOptions(system);
        Emu effective = effectiveEmulator(system);
        final String effectivePkg = effective != null ? effective.pkg : "";

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(8), dp(16), dp(8));
        TextView sub = text("Toque num emulador não instalado para abrir "
                + "a Play Store ou a página oficial dele. Toque num já "
                + "instalado para ele virar o padrão de " + def.display
                + ". O M.A.R.K não instala sozinho.", 12, MUTED, false);
        sub.setPadding(0, 0, 0, dp(10));
        content.addView(sub);

        final AlertDialog[] holder = new AlertDialog[1];
        for (final Catalog.InstallOption option : options) {
            final String installedPkg = installedOptionPkg(option);
            boolean installed = installedPkg != null;
            boolean isDefault = installed
                    && installedPkg.equals(effectivePkg);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), dp(10), dp(12), dp(10));
            row.setBackground(rounded(Color.argb(215, 27, 28, 32),
                    option.recommended || isDefault ? ACCENT : CARD_BORDER,
                    16));
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            rowLp.setMargins(0, 0, 0, dp(8));
            row.setLayoutParams(rowLp);

            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.addView(text((option.recommended ? "★ " : "")
                    + option.label, 15, TEXT, option.recommended));
            texts.addView(text((option.recommended
                    ? "Recomendado · " : "") + option.note, 11, MUTED,
                    false));
            row.addView(texts, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView action = text(installed
                    ? (isDefault ? "✓ Padrão" : "✓ Usar este")
                    : "⬇ Instalar", 13,
                    installed ? ACCENT : ACCENT_DARK, true);
            action.setGravity(Gravity.CENTER);
            action.setPadding(dp(12), dp(8), dp(12), dp(8));
            if (!installed) {
                action.setBackground(rounded(ACCENT, 0, 18));
            }
            row.addView(action);

            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (installedPkg != null) {
                        prefs.edit().putString("emu_default_" + system,
                                installedPkg).apply();
                        toast(option.label + " é o emulador padrão de "
                                + Catalog.displayName(system)
                                + ", senhor Stark.");
                        if (holder[0] != null) holder[0].dismiss();
                        refreshHubGrid();
                    } else {
                        if (holder[0] != null) holder[0].dismiss();
                        openInstallOption(option);
                    }
                }
            });
            content.addView(row);
        }
        if (options.isEmpty()) {
            content.addView(text(def.installHint + ".", 13, MUTED, false));
        }

        ScrollView scroll = new ScrollView(this);
        scroll.addView(content);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Emuladores de " + def.full)
                .setView(scroll)
                .setNegativeButton("Fechar", null)
                .create();
        holder[0] = dialog;
        dialog.show();
    }

    private void addFolderArt(FrameLayout card, FolderEntry entry,
                              int widthDp, int heightDp) {
        List<Item> art = new ArrayList<Item>();
        if (entry.coverItems != null) {
            for (Item item : entry.coverItems) {
                boolean hasCover = item.coverPath != null
                        && !item.coverPath.isEmpty()
                        && coverBitmap(item) != null;
                boolean hasIcon = item.pkg != null && !item.pkg.isEmpty()
                        && isInstalled(item.pkg);
                if (hasCover || hasIcon) art.add(item);
                if (art.size() >= 4) break;
            }
        }
        if (art.isEmpty()) {
            int dark = Color.rgb(
                    (int) (Color.red(entry.color) * 0.35f),
                    (int) (Color.green(entry.color) * 0.35f),
                    (int) (Color.blue(entry.color) * 0.35f));
            View fill = new View(this);
            fill.setBackground(gradient(entry.color, dark, 0));
            card.addView(fill, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
            TextView mark = text(folderHeroLabel(entry), 20,
                    Color.argb(210, 255, 255, 255), true);
            mark.setGravity(Gravity.CENTER);
            mark.setMaxLines(1);
            mark.setEllipsize(TextUtils.TruncateAt.END);
            card.addView(mark, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
            return;
        }
        float[][] rects;
        if (art.size() == 1) {
            rects = new float[][]{{0f, 0f, 1f, 1f}};
        } else if (art.size() == 2) {
            rects = new float[][]{{0f, 0f, .5f, 1f},
                    {.5f, 0f, 1f, 1f}};
        } else if (art.size() == 3) {
            rects = new float[][]{{0f, 0f, .58f, 1f},
                    {.58f, 0f, 1f, .5f}, {.58f, .5f, 1f, 1f}};
        } else {
            rects = new float[][]{{0f, 0f, .5f, .5f},
                    {.5f, 0f, 1f, .5f}, {0f, .5f, .5f, 1f},
                    {.5f, .5f, 1f, 1f}};
        }
        for (int i = 0; i < art.size(); i++) {
            Item item = art.get(i);
            ImageView img = new ImageView(this);
            Bitmap cover = coverBitmap(item);
            if (cover != null) {
                img.setImageBitmap(cover);
                img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            } else {
                img.setImageDrawable(appIcon(item.pkg));
                img.setScaleType(ImageView.ScaleType.FIT_CENTER);
                img.setBackgroundColor(Color.rgb(24, 26, 32));
                int pad = dp(18);
                img.setPadding(pad, pad, pad, pad);
            }
            int left = Math.round(widthDp * rects[i][0]);
            int top = Math.round(heightDp * rects[i][1]);
            int right = Math.round(widthDp * rects[i][2]);
            int bottom = Math.round(heightDp * rects[i][3]);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    dp(Math.max(1, right - left - 1)),
                    dp(Math.max(1, bottom - top - 1)));
            lp.leftMargin = dp(left);
            lp.topMargin = dp(top);
            card.addView(img, lp);
        }
    }

    private View folderCard(final FolderEntry entry, boolean selected) {
        // Mark 40: a pasta é imagem — mosaico das capas reais dos
        // jogos dela, sigla curta e texto pequeno sobre véu escuro.
        boolean land = isLandscape();
        FrameLayout card = new FrameLayout(this);
        card.setTag(entry.key);
        int screenH = getResources().getConfiguration().screenHeightDp;
        int avail = screenH > 0
                ? screenH - contentTopDp(false) - contentBottomDp() - 16
                : (land ? 184 : 560);
        int selH = Math.max(132, Math.min(land ? 196 : 316,
                Math.round(avail / 1.04f)));
        int heightDp = selected ? selH : Math.round(selH * 0.93f);
        int widthDp = Math.round(heightDp * (land ? 0.80f : 0.64f));
        if (!land && widthDp > 204) widthDp = selected ? 204 : 188;
        card.setBackground(gradient(Color.rgb(35, 38, 46),
                Color.rgb(14, 15, 19), 24));
        card.setClipToOutline(true);
        card.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override
            public void getOutline(View view,
                                   android.graphics.Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(),
                        view.getHeight(), dp(24));
            }
        });
        card.setElevation(selected ? dp(12) : dp(3));
        card.setFocusable(true);
        card.setFocusableInTouchMode(true);
        card.setContentDescription(entry.label + ", " + entry.count
                + (entry.count == 1 ? " jogo" : " jogos"));

        addFolderArt(card, entry, widthDp, heightDp);

        View topScrim = new View(this);
        topScrim.setBackground(gradient(
                Color.argb(105, 5, 6, 8), Color.TRANSPARENT, 0));
        card.addView(topScrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(Math.round(heightDp * 0.30f)), Gravity.TOP));
        View scrim = new View(this);
        scrim.setBackground(gradient(Color.TRANSPARENT,
                Color.argb(228, 5, 6, 8), 0));
        card.addView(scrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(Math.round(heightDp * 0.52f)), Gravity.BOTTOM));

        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        labels.setPadding(dp(12), 0, dp(12), dp(10));
        TextView name = text(folderHeroLabel(entry),
                land ? 16 : 18, TEXT, true);
        name.setMaxLines(1);
        name.setEllipsize(TextUtils.TruncateAt.END);
        name.setShadowLayer(dp(3), 0, dp(1), Color.BLACK);
        labels.addView(name);
        TextView count = text(gamesCountText(entry.count), 10,
                Color.argb(215, 209, 213, 219), false);
        count.setShadowLayer(dp(2), 0, dp(1), Color.BLACK);
        labels.addView(count);
        card.addView(labels, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));

        final Catalog.SysDef def = Catalog.byId(entry.key);
        if (def != null) {
            Emu effective = effectiveEmulator(entry.key);
            if (effective == null) {
                Catalog.InstallOption recommended =
                        Catalog.recommendedInstall(entry.key);
                TextView install = text("\u2b07 emu", 10,
                        ACCENT_DARK, true);
                install.setGravity(Gravity.CENTER);
                install.setPadding(dp(8), dp(4), dp(8), dp(4));
                install.setBackground(rounded(ACCENT, 0, 12));
                install.setContentDescription(recommended != null
                        ? "Instalar " + recommended.label
                        : "Instalar emulador de " + def.display);
                install.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        Catalog.InstallOption rec =
                                Catalog.recommendedInstall(entry.key);
                        if (rec != null) {
                            openInstallOption(rec);
                        } else {
                            showEmulatorInstallDialog(entry.key);
                        }
                    }
                });
                FrameLayout.LayoutParams installLp =
                        new FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.WRAP_CONTENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT,
                                Gravity.TOP | Gravity.END);
                installLp.setMargins(0, dp(8), dp(8), 0);
                card.addView(install, installLp);
            } else {
                TextView emuState = text("\u2713", 11, ACCENT, true);
                emuState.setGravity(Gravity.CENTER);
                emuState.setPadding(dp(7), dp(3), dp(7), dp(3));
                emuState.setBackground(rounded(
                        Color.argb(170, 10, 11, 14), 0, 11));
                emuState.setContentDescription(effective.label
                        + " instalado. Ver emuladores de "
                        + def.display);
                emuState.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        showEmulatorInstallDialog(entry.key);
                    }
                });
                FrameLayout.LayoutParams emuLp =
                        new FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.WRAP_CONTENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT,
                                Gravity.TOP | Gravity.END);
                emuLp.setMargins(0, dp(8), dp(8), 0);
                card.addView(emuState, emuLp);
            }
            card.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    showEmulatorInstallDialog(entry.key);
                    return true;
                }
            });
        }

        View overlay = new View(this);
        overlay.setTag("folderSelection");
        overlay.setBackground(roundedStroke(Color.TRANSPARENT,
                ACCENT, 24, 2));
        overlay.setVisibility(selected ? View.VISIBLE : View.GONE);
        card.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                dp(widthDp), dp(heightDp));
        lp.setMargins(dp(7), 0, dp(7), 0);
        lp.gravity = Gravity.CENTER_VERTICAL;
        card.setLayoutParams(lp);
        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                selectedFolderKey = entry.key;
                filter = entry.key;
                openFolder = FILTER_FAV.equals(entry.key)
                        || FILTER_RECENT.equals(entry.key)
                        ? null : entry.key;
                refreshHubGrid();
                hubGrid.setSelection(0);
            }
        });
        card.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean has) {
                if (has) selectFolderCard(entry);
            }
        });
        return card;
    }

    /**
     * Seleção da fileira sem reconstruir a tela (reconstruir derrubava
     * o foco do controle): só troca borda/escala e o destaque.
     */
    private void selectFolderCard(FolderEntry entry) {
        selectedFolderKey = entry.key;
        if (hubFolderRow != null) {
            for (int i = 0; i < hubFolderRow.getChildCount(); i++) {
                View child = hubFolderRow.getChildAt(i);
                boolean sel = entry.key.equals(child.getTag());
                child.setElevation(sel ? dp(12) : dp(3));
                child.animate().scaleX(sel ? 1.04f : 0.97f)
                        .scaleY(sel ? 1.04f : 0.97f).setDuration(160)
                        .start();
                if (child instanceof ViewGroup) {
                    ViewGroup group = (ViewGroup) child;
                    for (int j = 0; j < group.getChildCount(); j++) {
                        View inner = group.getChildAt(j);
                        if ("folderSelection".equals(inner.getTag())) {
                            inner.setVisibility(sel
                                    ? View.VISIBLE : View.GONE);
                        }
                    }
                }
            }
        }
        setFolderHero(entry);
    }

    private int folderColumns() {
        int widthDp = getResources().getConfiguration().screenWidthDp;
        if (widthDp <= 0) return 2;
        int cols = Math.round(widthDp / 190f);
        if (cols < 2) cols = 2;
        if (cols > 4) cols = 4;
        return cols;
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

    private boolean groupMatchesQuery(Item representative, String q) {
        for (Item part : groupParts(representative)) {
            if (part.name != null
                    && part.name.toLowerCase(Locale.ROOT).contains(q)) {
                return true;
            }
            if (fileNameOfItem(part).toLowerCase(Locale.ROOT).contains(q)) {
                return true;
            }
        }
        return false;
    }

    private List<Item> hubItems() {
        List<Item> list = new ArrayList<Item>();
        String q = hubQuery == null ? "" : hubQuery.trim().toLowerCase(Locale.ROOT);
        boolean hideEmus = prefs.getBoolean("hide_emulators", false);
        Set<String> emuPkgs = new HashSet<String>();
        if (hideEmus) {
            for (Emu emu : detectEmulators()) emuPkgs.add(emu.pkg);
        }
        for (Item it : groupedRepresentatives()) {
            if (hideEmus && Item.TYPE_APP.equals(it.type) && emuPkgs.contains(it.pkg)) continue;
            if (!itemMatchesFilter(it)) continue;
            if (!q.isEmpty() && !it.name.toLowerCase(Locale.ROOT).contains(q)
                    && !it.system.toLowerCase(Locale.ROOT).contains(q)
                    && !Catalog.displayName(it.system)
                            .toLowerCase(Locale.ROOT).contains(q)
                    && !groupMatchesQuery(it, q)) continue;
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

        if (hubFolderChip != null) {
            if (openFolder != null) {
                hubFolderChip.setText(consoleFoldersEnabled()
                        ? "\u2039 Pastas \u00b7 " + filterLabel()
                        : "\u2039 Voltar \u00b7 " + filterLabel());
                hubFolderChip.setVisibility(View.VISIBLE);
            } else {
                hubFolderChip.setVisibility(View.GONE);
            }
        }
        // Mark 35: chip de emuladores dentro da pasta do console.
        if (hubEmuChip != null) {
            if (openFolder != null
                    && Catalog.byId(openFolder) != null) {
                hubEmuChip.setText(effectiveEmulator(openFolder) == null
                        ? "\u2b07 Instalar emulador" : "Emuladores \u2713");
                hubEmuChip.setVisibility(View.VISIBLE);
            } else {
                hubEmuChip.setVisibility(View.GONE);
            }
        }

        if (isFolderRoot()) {
            adjustHeroTop(false);
            final List<FolderEntry> folders = folderEntries();
            hubGrid.setVisibility(View.GONE);
            if (hubGameScroll != null) {
                hubGameScroll.setVisibility(View.GONE);
            }
            if (hubFolderScroll != null) {
                hubFolderScroll.setVisibility(View.VISIBLE);
            }
            if (hubFolderRow != null) {
                hubFolderRow.removeAllViews();
                String selected = selectedFolderKey;
                boolean found = false;
                for (FolderEntry entry : folders) {
                    if (entry.key.equals(selected)) found = true;
                }
                if (!found && !folders.isEmpty()) {
                    selected = folders.get(0).key;
                    selectedFolderKey = selected;
                }
                for (FolderEntry entry : folders) {
                    hubFolderRow.addView(folderCard(entry,
                            entry.key.equals(selected)));
                    if (entry.key.equals(selected)) {
                        setFolderHero(entry);
                    }
                }
            }
            // Mark 39: selecionado nasce centralizado na fileira.
            if (hubFolderScroll != null && hubFolderRow != null
                    && !folders.isEmpty()) {
                final String centerKey = selectedFolderKey;
                hubFolderScroll.post(new Runnable() {
                    @Override public void run() {
                        for (int i = 0;
                                i < hubFolderRow.getChildCount(); i++) {
                            View child = hubFolderRow.getChildAt(i);
                            if (centerKey != null
                                    && centerKey.equals(child.getTag())) {
                                int target = child.getLeft()
                                        - (hubFolderScroll.getWidth()
                                                - child.getWidth()) / 2;
                                hubFolderScroll.scrollTo(
                                        Math.max(0, target), 0);
                                break;
                            }
                        }
                    }
                });
            }
            if (folders.isEmpty()) {
                hubEmpty.setVisibility(View.VISIBLE);
                hubEmpty.setText("Sua biblioteca está vazia.\n\n"
                        + "Toque na bolinha no canto e adicione um app, "
                        + "um atalho ou uma pasta de jogos.");
            } else {
                hubEmpty.setVisibility(View.GONE);
            }
            return;
        }
        boolean rowLayout = LAYOUT_ROW.equals(homeLayout());
        hubGrid.setVisibility(rowLayout ? View.GONE : View.VISIBLE);
        if (hubGameScroll != null && !rowLayout) {
            hubGameScroll.setVisibility(View.GONE);
        }
        adjustHeroTop(openFolder != null);
        if (hubFolderScroll != null) {
            hubFolderScroll.setVisibility(View.GONE);
        }

        hubColumns = computeColumns();
        hubGrid.setNumColumns(hubColumns);
        hubGrid.setPadding(dp(20),
                dp(contentTopDp(openFolder != null)),
                dp(20), dp(contentBottomDp() + 16));
        final List<Item> list = hubItems();
        if (hubQuery != null && !hubQuery.trim().isEmpty()) {
            setHero("Busca", gamesCountText(list.size()));
        } else if (openFolder != null
                || FILTER_FAV.equals(filter)
                || FILTER_RECENT.equals(filter)) {
            setHero(filterLabel(), gamesCountText(list.size()));
        } else {
            setHero("Seus jogos", gamesCountText(list.size()));
        }
        if (!list.isEmpty()) setAmbientCover(list.get(0));
        if (rowLayout) {
            if (hubGameScroll != null) {
                FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams)
                        hubGameScroll.getLayoutParams();
                lp.topMargin = dp(contentTopDp(openFolder != null));
                lp.bottomMargin = dp(contentBottomDp());
                hubGameScroll.setLayoutParams(lp);
            }
            buildGameRow(list);
            if (list.isEmpty()) {
                hubEmpty.setVisibility(View.VISIBLE);
                hubEmpty.setText(groupedRepresentatives().isEmpty()
                        ? "Sua biblioteca está vazia.\n\nToque na "
                                + "bolinha no canto e adicione um app, "
                                + "um atalho ou uma pasta de jogos."
                        : FILTER_FAV.equals(filter)
                                ? "Nenhum favorito ainda.\nSegure um "
                                        + "jogo e toque em Favoritar."
                                : FILTER_RECENT.equals(filter)
                                        ? "Nada jogado pelo Hub ainda."
                                        : "Nada por aqui com esse filtro "
                                                + "ou busca.");
            } else {
                hubEmpty.setVisibility(View.GONE);
            }
            return;
        }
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
        hubGrid.setOnItemSelectedListener(
                new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view,
                                       int pos, long id) {
                if (pos < 0 || pos >= list.size()) return;
                Item it = list.get(pos);
                setHero(it.name, Catalog.displayName(it.system));
                setAmbientCover(it);
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {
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
            if (groupedRepresentatives().isEmpty()) {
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

    // ------------------------------------------------- Mark 37: fileira
    // Jogos em fileira horizontal: arrastar com o dedo desliza e a
    // seleção acompanha o centro; D-pad/analógico anda um a um com
    // rolagem suave; A abre, B volta, X abre as opções.

    private void buildGameRow(final List<Item> list) {
        hubCurrentList = new ArrayList<Item>(list);
        if (hubGameScroll == null || hubGameRow == null) return;
        hubGameScroll.setVisibility(View.VISIBLE);
        hubGameRow.removeAllViews();
        if (list.isEmpty()) {
            selectedGameId = null;
            setHero(filterLabel(), "nenhum jogo aqui ainda");
            return;
        }
        int selected = 0;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id != null
                    && list.get(i).id.equals(selectedGameId)) {
                selected = i;
                break;
            }
        }
        boolean land = isLandscape();
        int screenH = getResources().getConfiguration().screenHeightDp;
        int screenW = getResources().getConfiguration().screenWidthDp;
        // Mark 39: altura pela faixa real entre destaque e botões,
        // reservando a escala 1.05 do selecionado.
        int availH = screenH > 0
                ? screenH - contentTopDp(openFolder != null)
                        - contentBottomDp() - 16 : 320;
        int cardH = land
                ? Math.max(120, Math.min(210,
                        Math.round(availH / 1.05f)))
                : Math.max(280, Math.min(380, availH));
        int cardW = Math.round(cardH * 0.72f);
        int sidePad = screenW > 0
                ? Math.max(20, (screenW - cardW) / 2) : 20;
        hubGameRow.setPadding(dp(sidePad), dp(8), dp(sidePad), dp(8));

        for (int i = 0; i < list.size(); i++) {
            final Item item = list.get(i);
            final int index = i;
            View card = hubCard(item, cardW, cardH, i == selected);
            card.setTag(item.id);
            card.setFocusable(true);
            card.setFocusableInTouchMode(true);
            card.setClickable(true);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    dp(cardW), dp(cardH));
            lp.setMargins(dp(8), 0, dp(8), 0);
            lp.gravity = Gravity.CENTER_VERTICAL;
            card.setLayoutParams(lp);
            card.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    selectGame(index, true, false);
                    launchItem(item);
                }
            });
            card.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    selectGame(index, true, false);
                    showItemOptions(item);
                    return true;
                }
            });
            card.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override public void onFocusChange(View v, boolean has) {
                    if (has) selectGame(index, true, false);
                }
            });
            hubGameRow.addView(card);
        }
        selectGame(selected, false, false);
        final int target = selected;
        hubGameScroll.post(new Runnable() {
            @Override public void run() {
                scrollRowTo(target, false);
            }
        });
    }

    private Item selectedRowItem() {
        for (Item item : hubCurrentList) {
            if (item.id != null && item.id.equals(selectedGameId)) {
                return item;
            }
        }
        return hubCurrentList.isEmpty() ? null : hubCurrentList.get(0);
    }

    private int selectedRowIndex() {
        for (int i = 0; i < hubCurrentList.size(); i++) {
            String id = hubCurrentList.get(i).id;
            if (id != null && id.equals(selectedGameId)) return i;
        }
        return 0;
    }

    private void moveRowSelection(int delta) {
        if (hubCurrentList.isEmpty()) return;
        int next = selectedRowIndex() + delta;
        if (next < 0) next = 0;
        if (next >= hubCurrentList.size()) {
            next = hubCurrentList.size() - 1;
        }
        selectGame(next, true, true);
    }

    /** Seleção sem reconstruir a fileira: borda, escala e destaque. */
    private void selectGame(int index, boolean scroll, boolean focus) {
        if (index < 0 || index >= hubCurrentList.size()) return;
        Item item = hubCurrentList.get(index);
        selectedGameId = item.id;
        if (hubGameRow != null) {
            for (int i = 0; i < hubGameRow.getChildCount(); i++) {
                View child = hubGameRow.getChildAt(i);
                boolean sel = i == index;
                child.setElevation(sel ? dp(14) : dp(4));
                child.animate().scaleX(sel ? 1.05f : 0.96f)
                        .scaleY(sel ? 1.05f : 0.96f)
                        .setDuration(170).start();
                if (child instanceof ViewGroup) {
                    ViewGroup group = (ViewGroup) child;
                    for (int j = 0; j < group.getChildCount(); j++) {
                        View inner = group.getChildAt(j);
                        if ("rowSelection".equals(inner.getTag())) {
                            inner.setVisibility(
                                    sel ? View.VISIBLE : View.GONE);
                        }
                    }
                }
            }
            if (focus && index < hubGameRow.getChildCount()) {
                hubGameRow.getChildAt(index).requestFocus();
            }
        }
        String context = hubQuery != null
                && !hubQuery.trim().isEmpty()
                ? "Busca" : filterLabel();
        setHero(item.name, Catalog.displayName(item.system)
                + "  ·  " + (index + 1) + "/"
                + hubCurrentList.size());
        setAmbientCover(item);
        if (scroll) scrollRowTo(index, true);
    }

    private void scrollRowTo(int index, boolean smooth) {
        if (hubGameScroll == null || hubGameRow == null
                || index < 0 || index >= hubGameRow.getChildCount()) {
            return;
        }
        View child = hubGameRow.getChildAt(index);
        int target = child.getLeft()
                - (hubGameScroll.getWidth() - child.getWidth()) / 2;
        if (target < 0) target = 0;
        rowProgrammaticScrollUntil =
                System.currentTimeMillis() + (smooth ? 420L : 120L);
        if (smooth) {
            hubGameScroll.smoothScrollTo(target, 0);
        } else {
            hubGameScroll.scrollTo(target, 0);
        }
    }

    /** Arrastando com o dedo, o cartão do centro vira o selecionado. */
    private void selectNearestRowCard() {
        if (hubGameScroll == null || hubGameRow == null
                || hubCurrentList.isEmpty()) return;
        int center = hubGameScroll.getScrollX()
                + hubGameScroll.getWidth() / 2;
        int best = -1;
        int bestDistance = Integer.MAX_VALUE;
        for (int i = 0; i < hubGameRow.getChildCount(); i++) {
            View child = hubGameRow.getChildAt(i);
            int childCenter = child.getLeft() + child.getWidth() / 2;
            int distance = Math.abs(childCenter - center);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = i;
            }
        }
        if (best >= 0 && best != selectedRowIndex()) {
            selectGame(best, false, false);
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
        return hubCard(it, 0, 0, false);
    }

    private View hubCard(Item it, int fixedWidthDp, int fixedHeightDp,
                         boolean rowSelected) {
        // Mark 36: a capa é o cartão — nome sobre um véu embaixo,
        // selo do sistema pequeno no topo, nada de moldura sobrando.
        // Mark 37: na fileira horizontal o cartão tem tamanho fixo
        // grande e borda luminosa quando selecionado.
        FrameLayout frame = new FrameLayout(this);
        int widthDp = getResources().getConfiguration().screenWidthDp;
        int spacingDp = isLandscape() ? 14 : 18;
        int colDp = widthDp > 0
                ? (widthDp - 40 - (hubColumns - 1) * spacingDp)
                        / hubColumns : 120;
        int coverH = fixedHeightDp > 0 ? dp(fixedHeightDp)
                : Math.max(dp(110),
                        Math.min(dp(isLandscape() ? 172 : 240),
                                dp(Math.round(colDp * 1.38f))));

        FrameLayout coverFrame = new FrameLayout(this);
        coverFrame.setBackground(gradient(
                Color.parseColor("#2A2D35"), Color.parseColor("#17181D"), 20));
        coverFrame.setClipToOutline(true);
        coverFrame.setOutlineProvider(
                new android.view.ViewOutlineProvider() {
            @Override
            public void getOutline(View view, android.graphics.Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(),
                        view.getHeight(), dp(20));
            }
        });
        coverFrame.setElevation(dp(5));
        Bitmap cover = coverBitmap(it);
        if (cover != null) {
            ImageView img = new ImageView(this);
            img.setImageBitmap(cover);
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            coverFrame.addView(img, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
        } else if (it.pkg != null && !it.pkg.isEmpty() && isInstalled(it.pkg)) {
            ImageView img = new ImageView(this);
            img.setImageDrawable(appIcon(it.pkg));
            img.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int pad = dp(26);
            img.setPadding(pad, pad, pad, pad + dp(28));
            coverFrame.addView(img, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            String letter = it.name.isEmpty() ? "?"
                    : it.name.substring(0, 1).toUpperCase(Locale.ROOT);
            TextView t = text(letter, 34, MUTED, true);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, 0, 0, dp(30));
            coverFrame.addView(t, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
        }

        // Véu inferior para o nome ficar legível sobre qualquer capa.
        View scrim = new View(this);
        scrim.setBackground(gradient(Color.TRANSPARENT,
                Color.argb(215, 8, 9, 12), 0));
        FrameLayout.LayoutParams scrimLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(58), Gravity.BOTTOM);
        coverFrame.addView(scrim, scrimLp);

        if (prefs.getBoolean("show_names", true)) {
            TextView name = text(it.name,
                    fixedHeightDp > 0 ? 13 : 11, TEXT, true);
            name.setMaxLines(2);
            name.setLineSpacing(0f, 1.05f);
            name.setEllipsize(TextUtils.TruncateAt.END);
            name.setPadding(dp(10), dp(5), dp(10), dp(8));
            name.setShadowLayer(dp(3), 0, dp(1), Color.BLACK);
            FrameLayout.LayoutParams nameLp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
            coverFrame.addView(name, nameLp);
        }

        // Selinho do sistema (+ discos quando é multi-disco), discreto.
        int discCount = launchableParts(it).size();
        TextView badge = text(Catalog.displayName(it.system)
                + (discCount > 1 ? " · " + discCount + " discos" : ""),
                8, ACCENT, true);
        badge.setPadding(dp(7), dp(3), dp(7), dp(3));
        badge.setBackground(rounded(Color.argb(165, 12, 13, 15), 0, 9));
        FrameLayout.LayoutParams badgeLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.START);
        badgeLp.setMargins(dp(8), dp(8), 0, 0);
        coverFrame.addView(badge, badgeLp);

        frame.addView(coverFrame, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, coverH));
        frame.setContentDescription(it.name + ", "
                + Catalog.displayName(it.system));
        if (it.favorite) {
            TextView star = text("★", 12, STAR, true);
            star.setShadowLayer(dp(3), 0, dp(1), Color.BLACK);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP | Gravity.END);
            lp.setMargins(0, dp(7), dp(10), 0);
            frame.addView(star, lp);
        }
        if (fixedHeightDp > 0) {
            View overlay = new View(this);
            overlay.setTag("rowSelection");
            overlay.setBackground(roundedStroke(Color.TRANSPARENT,
                    ACCENT, 20, 3));
            overlay.setVisibility(rowSelected
                    ? View.VISIBLE : View.GONE);
            frame.addView(overlay, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, coverH));
        }
        return frame;
    }

    // ------------------------------------------------------------ opções do item

    private void showItemOptions(final Item it) {
        final List<String> labels = new ArrayList<String>();
        final List<Integer> actions = new ArrayList<Integer>();
        labels.add("Abrir"); actions.add(0);
        if (launchableParts(it).size() > 1) {
            labels.add("Escolher disco\u2026"); actions.add(14);
        }
        labels.add(it.favorite ? "Remover dos favoritos" : "★ Favoritar"); actions.add(1);
        labels.add("Renomear"); actions.add(2);
        labels.add("Trocar capa"); actions.add(3);
        labels.add("Voltar capa original"); actions.add(11);
        if (Item.TYPE_ROM.equals(it.type)) {
            labels.add("Sistema: " + Catalog.displayName(it.system)); actions.add(4);
            labels.add("Emulador: " + emulatorDisplayName(it)); actions.add(5);
        }
        // Jogo de PC (v12): só o que funciona e o que precisa. A abertura
        // pelo atalho da tela inicial é sempre ligada no GameHub oficial;
        // ensinar o atalho resolve quando ele não é achado sozinho (ensinar
        // de novo substitui o anterior). Lançador, IDs e caminho interno
        // saíram do menu — os dados continuam guardados por baixo.
        // GameHub Lite/GameNative abrem direto, sem precisar ensinar.
        if (Item.TYPE_PC.equals(it.type)
                && Item.LAUNCHER_OFFICIAL.equals(resolvePcLauncher(it))) {
            // No modo console o atalho do GameHub não está na grade:
            // ensinar é dentro do GameHub.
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
                        } else if (action == 14) {
                            showDiscChooser(it);
                        } else if (action == 1) {
                            boolean next = !it.favorite;
                            for (Item part : groupParts(it)) {
                                part.favorite = next;
                            }
                            saveItems();
                            refreshHubGrid();
                        } else if (action == 3) {
                            pendingCoverItemId = it.id;
                            pickImage(REQ_COVER);
                        } else if (action == 11) {
                            Item original = findItem(it.id);
                            restoreOriginalCover(original != null
                                    ? original : it);
                        } else if (action == 2) {
                            showRenameDialog(it);
                        } else if (action == 4) {
                            showSystemDialog(it, false);
                        } else if (action == 5) {
                            showEmulatorDialog(it);
                        } else if (action == 13) {
                            startTeachHomeShortcut(it);
                        } else if (action == 6) {
                            // Sai o grupo inteiro da biblioteca;
                            // nenhum arquivo do aparelho é apagado.
                            items.removeAll(groupParts(it));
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
                            for (Item part : groupParts(it)) {
                                part.groupName = name;
                            }
                            Item original = findItem(it.id);
                            if (original != null) original.name = name;
                            it.name = name;
                            saveItems();
                            refreshHubGrid();
                        }
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    /** Correção manual do sistema: catálogo inteiro + "não sei". */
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
                            for (Item part : groupParts(it)) {
                                part.system = systems[which];
                                // Emulador escolhido era do sistema
                                // antigo: volta ao automático do novo.
                                part.emulatorPkg = "";
                            }
                            it.system = systems[which];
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

    // ------------------------------------------------------------ abrir itens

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
                    GameHubAutoService.armPortableConsole(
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
            GameHubAutoService.armPortableConsole(this, it.pkg, it.name);
            startActivity(intent);
            markUsed(it);
        } catch (Exception e) {
            Intent fallback = pm.getLaunchIntentForPackage(it.pkg);
            if (fallback != null) {
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    GameHubAutoService.armPortableConsole(this, it.pkg, it.name);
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
        long now = System.currentTimeMillis();
        it.lastUsed = now;
        for (Item part : groupParts(it)) part.lastUsed = now;
        saveItems();
        if (FILTER_RECENT.equals(filter)) refreshHubGrid();
    }

    // ------------------------------------------------------------ emuladores

    /**
     * Todos os emuladores reconhecidos e instalados: lista conhecida +
     * heurística por nome/pacote + manuais do usuário. Cache por sessão;
     * chame invalidateEmulators() após adicionar/remover manual.
     */
    private List<Emu> detectEmulators() {
        if (detectedEmus != null) return detectedEmus;
        List<Emu> result = new ArrayList<Emu>();
        Set<String> seen = new HashSet<String>(); // sistema|pacote

        for (Emu emu : knownEmulators()) {
            if (isInstalled(emu.pkg) && seen.add(emu.system + "|" + emu.pkg)) {
                result.add(emu);
            }
        }

        // Heurística: qualquer app instalado com cara de emulador.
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

        // Manuais do usuário vencem a heurística do mesmo pacote/sistema.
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

    /**
     * Reconhece emulador pelo nome/pacote usando as palavras-chave do
     * catálogo; null se não parecer emulador. RetroArch fica de fora
     * da heurística: ele já entra pela lista conhecida, um por sistema
     * com o core certo.
     */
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
        // Termos genéricos só no pacote, para não pegar app qualquer.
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
     * Emulador que abre este jogo: o escolhido no jogo, senão o padrão do
     * sistema, senão o primeiro detectado. Nunca "instale um emulador"
     * havendo um detectado.
     */
    private Emu resolveEmulator(Item it) {
        Emu emu = findEmulator(it.system, it.emulatorPkg);
        if (emu != null) return emu;
        if (it.emulatorPkg != null && !it.emulatorPkg.isEmpty() && isInstalled(it.emulatorPkg)) {
            // Escolhido manualmente e instalado, mesmo fora da detecção.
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
                                    for (Item part : groupParts(it)) {
                                        part.emulatorPkg = app.pkg;
                                    }
                                    it.emulatorPkg = app.pkg;
                                    saveItems();
                                    toast("Emulador de \"" + it.name + "\": " + app.label);
                                }
                            });
                        } else {
                            for (Item part : groupParts(it)) {
                                part.emulatorPkg = pkg;
                            }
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

    /** Explicação curta do PS3: não roda no celular. */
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
            // Core não baixado no RetroArch = tela preta sem aviso dele;
            // avisar antes, com o nome exato do core que falta baixar.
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
        boolean retroGameboy = MODE_RETRO_GAMEBOY.equals(emu.mode)
                || Catalog.PKG_RETRO_GAMEBOY.equals(emu.pkg);
        boolean agba = MODE_AGBA.equals(emu.mode)
                || Catalog.PKG_AGBA.equals(emu.pkg);
        if ((retroGameboy || agba)
                && !GameHubAutoService.isRunning()) {
            showGameHubAutoGuide(null);
            return;
        }
        if (tryLaunchWithEmulator(it, emu, uri)) {
            if ((retroGameboy || agba) && !lastAgbaDirectLaunch
                    && GameHubAutoService.isRunning()) {
                // Mark 27/28: esses emuladores não abrem a ROM por
                // intent de outro app. A automação procura o jogo
                // já importado na biblioteca dele e toca nele (e em
                // Jogar/Continuar, se aparecer), sem o usuário
                // precisar clicar no emulador.
                GameHubAutoService.armRetroGameboy(this, it.name,
                        fileNameFromUri(uri), emu.pkg,
                        agba ? "agba" : "retrogb");
            }
            GameHubAutoService.armPortableConsole(this, emu.pkg, it.name);
            markUsed(it);
        } else {
            toast("Não consegui abrir \"" + it.name + "\" no " + emu.label
                    + ". Segure o jogo e tente trocar o emulador.");
        }
    }

    /** Tenta activity conhecida, depois o pacote, depois a intent de lançamento. */
    private boolean tryLaunchWithEmulator(Item it, Emu emu, Uri uri) {
        lastAgbaDirectLaunch = false;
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
        for (int i = 0; i < attempts.size(); i++) {
            try {
                startActivity(attempts.get(i));
                lastAgbaDirectLaunch = MODE_AGBA.equals(emu.mode)
                        && i < emu.activities.length;
                return true;
            } catch (Exception ignored) {
            }
        }
        return false;
    }

    /** Nome do arquivo da ROM a partir do URI (para a automação). */
    private String fileNameFromUri(Uri uri) {
        try {
            String decoded = Uri.decode(uri.toString());
            int slash = decoded.lastIndexOf('/');
            String name = slash >= 0
                    ? decoded.substring(slash + 1) : decoded;
            int colon = name.lastIndexOf(':');
            if (colon >= 0) name = name.substring(colon + 1);
            return name;
        } catch (Exception e) {
            return "";
        }
    }

    /**
     * Caminho real do arquivo a partir do URI da pasta concedida
     * (primary:ROMs/jogo.sfc -> /storage/emulated/0/ROMs/jogo.sfc).
     * O RetroArch pede caminho, não content://. Null se não der.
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
     * Title ID de um jogo de Vita (ex.: PCSE00546): do arquivo .psvita
     * (texto com o ID dentro, convenção dos frontends), do nome do
     * arquivo ou da pasta. Null se não achar — aí o jogo ainda precisa
     * ser instalado dentro do Vita3K.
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

    /** ID do jogo no aGBA: SHA-1("plataforma/nome base"), 8 bytes. */
    private String agbaGameId(Item it, Uri uri) {
        String platform = it.system == null ? "gba"
                : it.system.toLowerCase(Locale.ROOT);
        String file = fileNameFromUri(uri);
        int dot = file.lastIndexOf('.');
        String base = dot > 0 ? file.substring(0, dot) : file;
        if (base.isEmpty()) base = it.name == null ? "" : it.name;
        try {
            byte[] digest = MessageDigest.getInstance("SHA-1")
                    .digest((platform + "/" + base)
                            .getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 8 && i < digest.length; i++) {
                sb.append(String.format(Locale.ROOT, "%02x",
                        digest[i] & 0xff));
            }
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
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
            // Família .emu (Snes9x EX+, MD.emu, NES.emu...): VIEW no
            // arquivo + extra Uri, como os frontends chamam.
            intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/octet-stream");
            intent.putExtra("Uri", uri);
        } else if (MODE_DOLPHIN.equals(emu.mode)) {
            intent = new Intent(Intent.ACTION_MAIN);
            intent.setData(uri);
            intent.putExtra("AutoStartFile", uri.toString());
        } else if (MODE_VITA3K.equals(emu.mode)) {
            // Vita3K: jogo instalado abre pelo title ID, como os
            // frontends fazem (AppStartParameters {"-r", titleId}).
            // Sem title ID achável, abre o Vita3K para instalar lá.
            intent = new Intent(Intent.ACTION_MAIN);
            String titleId = vitaTitleId(it, uri);
            if (titleId != null) {
                intent.putExtra("AppStartParameters",
                        new String[]{"-r", titleId});
            }
            intent.setData(uri);
        } else if (MODE_SWITCH.equals(emu.mode)) {
            // Linhagem Yuzu/Eden: VIEW no arquivo do jogo.
            intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/octet-stream");
        } else if (MODE_RETROARCH.equals(emu.mode)) {
            // RetroArch: ROM + LIBRETRO (caminho completo do core na
            // pasta padrão de cores do pacote instalado).
            intent = new Intent(Intent.ACTION_MAIN);
            String path = realPathFromUri(uri);
            intent.putExtra("ROM", path != null ? path : uri.toString());
            String core = emu.core == null ? "" : emu.core;
            intent.putExtra("LIBRETRO",
                    "/data/data/" + emu.pkg + "/cores/" + core);
            intent.setData(uri);
        } else if (MODE_AGBA.equals(emu.mode)) {
            if (activity != null && !activity.isEmpty()) {
                // Rota direta da fonte do aGBA: EmulatorActivity com
                // action PLAY e extra GAME = ID determinístico
                // SHA-1("gba/<nome base>") truncado. Hoje a activity
                // não é exportada, então outro app recebe recusa e
                // cai para a biblioteca + automação; se uma versão
                // futura exportar, entra direto igual PPSSPP/PS2.
                intent = new Intent("dev.neofodere.agba.PLAY");
                intent.putExtra("dev.neofodere.agba.GAME",
                        agbaGameId(it, uri));
            } else {
                intent = new Intent(Intent.ACTION_VIEW);
                intent.setDataAndType(uri,
                        "application/octet-stream");
                String path = realPathFromUri(uri);
                if (path != null) {
                    intent.putExtra("rom", path);
                    intent.putExtra("path", path);
                }
                intent.putExtra("Uri", uri);
            }
        } else if (MODE_RETRO_GAMEBOY.equals(emu.mode)) {
            // VIEW com a ROM e extras comuns de frontend; quem entra
            // no jogo de verdade é a automação armada no launchRom,
            // porque esse emulador ignora a intent e abre na tela
            // inicial dele (relato do Mark 26).
            intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/octet-stream");
            String path = realPathFromUri(uri);
            if (path != null) {
                intent.putExtra("rom", path);
                intent.putExtra("path", path);
                intent.putExtra("GamePath", path);
                intent.putExtra("bootPath", path);
            }
            intent.putExtra("Uri", uri);
        } else { // MODE_VIEW / genérico (DuckStation, melonDS, Flycast…)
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

    // ------------------------------------------------------------ menu adicionar

    private void showAddMenu() {
        showBallMenu();
    }

    // ------------------------------------------------------------ seletor de apps

    private void showAppPicker() {
        onPickerScreen = true;
        settingsVisible = false;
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

    /** Sincroniza itens de app com a seleção, preservando favorito/capa/nome. */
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

    /** Diálogo com busca para escolher um app (atalho manual / emulador). */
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

    // ------------------------------------------------------------ atalhos

    /**
     * Importa um atalho criado por outro app (ex.: jogo do GameHub/Winlator):
     * escolhe quem cria atalhos, pede o atalho e captura intent+nome+ícone.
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
        // Jogo do GameHub entra pelo nome, do jeito simples.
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

        // Ícone: bitmap direto ou recurso de outro app.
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

    /** Atalho manual: nome + app alvo (+ imagem opcional). Abre o app escolhido. */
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

    // ------------------------------------------------------------ pasta de ROMs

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
                        int groupsBefore = groupedRepresentatives().size();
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
                        int newGames = groupedRepresentatives().size()
                                - groupsBefore;
                        if (added == 0) {
                            toast(found.isEmpty()
                                    ? "Nenhum jogo encontrado nessa pasta."
                                    : "Esses jogos já estavam no Hub.");
                        } else if (newGames <= 0) {
                            toast("Partes adicionadas aos jogos que já "
                                    + "estavam no Hub, senhor Stark.");
                        } else {
                            toast(newGames + (newGames == 1
                                    ? " jogo adicionado"
                                    : " jogos adicionados")
                                    + ", senhor Stark.");
                        }
                        // PS3 (explicação) -> sistema dos ambíguos, uma
                        // pergunta por pasta -> oferta de capas.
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
        String base; // nome sem extensão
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
        // O nome da pasta escolhida também identifica o sistema
        // (escolher direto a pasta "SNES" ou "PS3", por exemplo).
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
        // .bin/.img com .cue do mesmo nome é a faixa de dados do
        // mesmo jogo: fica só o .cue, sem duplicar na grade.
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
        // Capa local: imagem com o mesmo nome do jogo na pasta escaneada.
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

    /** Imagem local com o mesmo nome do jogo; prefere covers/boxart/artwork. */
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

    /**
     * Decide o sistema de um arquivo pelo catálogo; null = não é jogo
     * conhecido. BIOS/firmware e pasta de BIOS ficam fora da grade.
     */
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

        // Arquivo de jogo PC/Steam (frontends e GameHub): vale em qualquer pasta.
        if (ext.equals("steam") || ext.equals("steamappid") || ext.equals("pcgame")) {
            return Item.SYS_PC;
        }
        if (Item.SYS_PC.equals(chosenSystem)) return null;
        return Catalog.detect(ext, path, chosenSystem);
    }

    /** Pasta (caminho do documento) de um item escaneado. */
    private String parentPathOfUri(String uri) {
        String decoded = Uri.decode(uri);
        int colon = decoded.lastIndexOf(':');
        String path = colon >= 0 ? decoded.substring(colon + 1) : decoded;
        int slash = path.lastIndexOf('/');
        return slash >= 0 ? "/" + path.substring(0, slash) : "";
    }

    /**
     * Extensão ambígua sem pista de pasta: pergunta o sistema uma vez
     * por pasta e aplica a todos os jogos dela. "Deixar sem sistema"
     * mantém o selo "Sem sistema" e a correção continua no menu do
     * jogo (Sistema: ...).
     */
    private void askAmbiguousSystems(final List<Item> addedItems,
                                     final Runnable onDone) {
        final Map<String, List<Item>> byFolder =
                new java.util.LinkedHashMap<String, List<Item>>();
        for (Item it : addedItems) {
            // Faixa de disco não pergunta sistema: ela pertence ao
            // grupo do .gdi/.cue da pasta.
            if (GameGrouping.parse(fileNameOfItem(it)).trackFile) continue;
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

    /** Lê o Steam AppID de um arquivo .steam/.steamappid/.pcgame. */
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
        // Remove extensões empilhadas (ex.: jogo.iso.gz -> jogo).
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

    // ------------------------------------------------------------ capas

    /**
     * Normaliza um título para casar jogo x capa: sem região/tags entre
     * parênteses, sem acento/pontuação, minúsculas.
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

    /** Jogo já tem arquivo de capa válido no aparelho? */
    private boolean hasCoverFile(Item it) {
        return it.coverPath != null && !it.coverPath.isEmpty()
                && new File(it.coverPath).isFile();
    }

    /**
     * Jogos (ROM/PC) ainda sem capa. Quem restaurou a capa original só
     * volta a baixar se o usuário rodar "Baixar capas da internet"
     * manualmente (includeRestored=true); ofertas automáticas respeitam
     * a escolha.
     */
    private List<Item> missingCoverItems(Item exclude) {
        return missingCoverItems(exclude, false);
    }

    private List<Item> missingCoverItems(Item exclude,
                                         boolean includeRestored) {
        List<Item> targets = new ArrayList<Item>();
        for (Item it : groupedRepresentatives()) {
            if (exclude != null && it.id.equals(exclude.id)) continue;
            if (!Item.TYPE_ROM.equals(it.type) && !Item.TYPE_PC.equals(it.type)) continue;
            if (hasCoverFile(it)) continue; // já tem: não baixa de novo
            // Capa manual nunca é sobrescrita pela busca automática.
            if ("manual".equals(it.coverSource) && hasCoverFile(it)) continue;
            if (it.coverOriginal && !includeRestored) continue;
            targets.add(it);
        }
        return targets;
    }

    /** Apaga só a cópia interna da capa; nunca arquivo da pasta do usuário. */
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
     * Voltar à capa original de um jogo: app/atalho volta ao ícone,
     * ROM volta à capa gerada (inicial + sistema) e jogo do GameHub
     * com AppID volta à capa oficial da Steam.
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

    /** Restaurar a capa original de todos os jogos, com confirmação. */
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

    /** Depois de adicionar jogos: oferece baixar as capas na hora. */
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
     * Baixa capas DA INTERNET para todos os jogos sem capa, num toque:
     * ROMs do Libretro (todos os sistemas do catálogo), PC da Steam.
     * Capa na pasta é só reserva,
     * tentada depois — nunca requisito. (Na v4 a busca varria as pastas
     * primeiro, sem mostrar progresso, e o online parecia nunca chegar.)
     */
    private void startCoverSearch() {
        startCoverSearch(null);
    }

    private void startCoverSearch(Item exclude) {
        // Busca manual do usuário: pode baixar de novo até quem restaurou.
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

                // 1) Internet primeiro: Libretro (ROMs) e Steam (PC).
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

                // 2) Reserva opcional: imagem com o mesmo nome numa pasta
                // já concedida. Só para quem a internet não resolveu.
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

    /** Coleta imagens de uma pasta concedida (recursivo, com limites). */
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

    /** Pasta de capas do Libretro para o sistema (catálogo). */
    private String libretroSystem(String system) {
        Catalog.SysDef def = Catalog.byId(system);
        return def != null ? def.thumbFolder : null;
    }

    /** Repositório GitHub do Libretro para o sistema (reserva do índice). */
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
     * Baixa a capa do jogo no Libretro; null se não achar/sem rede.
     * Ordem: índice do servidor de miniaturas → nomes prováveis direto
     * (servidor e GitHub) → índice do GitHub se o servidor falhar.
     */
    private String fetchOnlineCover(Item it, Map<String, List<String>> indexCache) {
        List<String> systems = new ArrayList<String>();
        String known = libretroSystem(it.system);
        if (known != null) {
            systems.add(known);
        } else {
            // Sistema não definido (extensão ambígua sem pista):
            // tenta os sistemas de disco mais prováveis.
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
                    // Sem depender do índice: nomes prováveis do arquivo.
                    for (String candidate : coverFileCandidates(it.name)) {
                        if (coverCancelled) return null;
                        String path = downloadLibretroCover(it, system, folder, candidate);
                        if (path != null) return path;
                    }
                    if (index.isEmpty()) {
                        // Servidor de miniaturas falhou: índice via GitHub.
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
     * Nomes prováveis do arquivo de capa: título exato e título sem as
     * tags entre parênteses + região/idioma comuns. Cobre, por exemplo,
     * "Beatmania (USA)", "Guitar Hero World Tour (USA) (En,Fr)" e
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
        // Convenção do Libretro: caracteres ilegais em nome de arquivo viram _.
        String file = title.replaceAll("[&*/:`<>?\\\\|]", "_").trim() + ".png";
        if (!out.contains(file)) out.add(file);
    }

    /** Baixa um arquivo de capa do servidor de miniaturas ou do GitHub. */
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
     * Baixa e salva uma imagem de capa. No GitHub, duplicatas regionais
     * podem ser links simbólicos servidos como texto com o nome do alvo:
     * nesse caso segue o alvo uma vez, na mesma pasta.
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

    /** Lista de arquivos de uma pasta do Libretro (índice HTML do servidor). */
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
                // Aceita href relativo ou absoluto: vale o nome do arquivo.
                String last = href.substring(href.lastIndexOf('/') + 1);
                String name = URLDecoder.decode(last, "UTF-8");
                if (seen.add(name)) files.add(name);
            }
        } catch (Exception ignored) {
        }
        return files;
    }

    /** Índice da pasta pelo GitHub (árvore do repositório), se o servidor falhar. */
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

    /** Melhor arquivo de capa para o título, ou null se nada parecido. */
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
            // Preferência de região e penalidade para demo/protótipo.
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

    // ------------------------------------------------------------ jogos PC (GameHub)

    private static final String PKG_GAMEHUB = "com.xiaoji.egggame";
    private static final String PKG_GAMEHUB_ORG = "gamehub.org";
    private static final String PKG_GAMEHUB_LITE = "gamehub.lite";
    private static final String PKG_GAMENATIVE = "app.gamenative";
    private static final String GAME_DETAIL_ACTIVITY =
            "com.xj.landscape.launcher.ui.gamedetail.GameDetailActivity";

    /** Variantes do GameHub instaladas, na ordem de preferência. */
    private List<String> detectedPcLaunchers() {
        List<String> list = new ArrayList<String>();
        if (isInstalled(PKG_GAMEHUB_LITE)) list.add(Item.LAUNCHER_LITE);
        if (isInstalled(PKG_GAMENATIVE)) list.add(Item.LAUNCHER_GAMENATIVE);
        if (isInstalled(PKG_GAMEHUB) || isInstalled(PKG_GAMEHUB_ORG)) {
            list.add(Item.LAUNCHER_OFFICIAL);
        }
        // Heurística: outro app com cara de GameHub/GameNative.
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

    /** Pacote do GameHub oficial (ou variante com cara dele) instalado. */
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

    /** Lançador que abre este jogo PC; null se nenhum GameHub instalado. */
    private String resolvePcLauncher(Item it) {
        List<String> detected = detectedPcLaunchers();
        if (it.launcher != null && !Item.LAUNCHER_AUTO.equals(it.launcher)) {
            if (Item.LAUNCHER_OPEN.equals(it.launcher)) {
                // Escolha antiga removida na v12: oficial se houver.
                if (detected.contains(Item.LAUNCHER_OFFICIAL)) {
                    return Item.LAUNCHER_OFFICIAL;
                }
                return detected.isEmpty() ? null : detected.get(0);
            }
            if (detected.contains(it.launcher)) return it.launcher;
            // Escolhido mas não instalado: cai para o automático.
        }
        if (detected.isEmpty()) return null;
        // GameNative só abre jogo Steam; sem AppID, prefere outra variante.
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
     * Adicionar jogo do GameHub do jeito mais simples: um campo com o
     * nome e um botão. Capa e AppID vêm sozinhos da Steam quando dá;
     * se não achar, o jogo entra mesmo assim. Nada de ID, tipo ou
     * explicação neste caminho (avançado fica no toque longo).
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
                // Entra na hora, só com o nome. Capa e AppID vêm sozinhos
                // da Steam em segundo plano, sem travar o adicionar.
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

    /** Busca capa/AppID na Steam em segundo plano e completa o item. */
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

    /** Jogo PC já na biblioteca, pelo AppID ou pelo nome normalizado. */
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

    /** Resultado da Steam que melhor casa com o nome digitado. */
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
        // Sem casamento decente, não inventa: entra só com o nome digitado.
        return bestScore >= 45 ? best : null;
    }

    private static class SteamResult {
        String name;
        String appId;
    }

    /** Busca na loja Steam (rede; chamar fora da thread principal). */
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

    /** Adiciona jogo PC (sem duplicar pelo AppID); baixa a capa Steam. */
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

    /** Capa oficial da Steam (biblioteca vertical, com fallbacks). */
    private void downloadSteamCover(final Item it) {
        if (it.coverOriginal) return; // usuário restaurou: não baixar sozinho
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
     * Jogo PC sem AppID (local/Epic): procura a capa pelo nome na Steam,
     * sem gravar o AppID — o jeito de abrir o jogo não muda.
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

    /** Abre o jogo PC na variante do GameHub detectada/escolhida. */
    private void launchPcGame(final Item it) {
        String launcher = resolvePcLauncher(it);
        if (launcher == null) {
            toast("Nenhum GameHub instalado para abrir \"" + it.name + "\".");
            return;
        }
        // v12: "só abrir o GameHub" não existe mais como opção; jogo de PC
        // abre pelo atalho da tela inicial (oficial) ou direto (Lite/
        // GameNative). Itens antigos com essa escolha seguem a rota normal.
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
                GameHubAutoService.armPortableConsole(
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
                GameHubAutoService.armPortableConsole(
                        this, PKG_GAMENATIVE, it.name);
                startActivity(intent);
                markUsed(it);
                return;
            } catch (Exception ignored) {
            }
        } else if (!onlyOpen && Item.LAUNCHER_OFFICIAL.equals(launcher)) {
            // Rota principal pelo atalho da tela inicial. Com a
            // abertura automática rodando, arma o serviço e NÃO abre o
            // GameHub: o serviço vai para a tela inicial, toca no
            // atalho que o GameHub criou e, quando o atalho abrir o
            // GameHub, continua até tocar em Jogar (v11). É sempre pelo
            // atalho (v12): itens antigos com a opção desligada também.
            // Sem atalho na tela inicial, a reserva interna abre dentro
            // do GameHub.
            // v17, modo console: o M.A.R.K É a tela inicial, então o
            // atalho do GameHub não está na grade dele — ir para a
            // tela inicial cairia na própria grade (loop). Nesse modo
            // a rota é direto por dentro do GameHub: arma a automação
            // sem atalho, abre o GameHub e ela procura o jogo e toca
            // em Jogar lá dentro, com aviso na tela (nada silencioso).
            boolean consoleOn = isDefaultHomeApp();
            if (GameHubAutoService.isRunning()) {
                it.homeShortcut = !consoleOn;
                expectExternalReturn = true;
                GameHubAutoService.armPortableConsole(this,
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
                // Ligada nas configurações, mas o serviço não está
                // rodando: guia honesta em vez de fingir que vai abrir.
                showGameHubAutoGuide(it);
            } else {
                // Mark 32: sem acessibilidade, avisar explicitamente
                // (permissões restritas primeiro) em vez de abrir pela
                // metade e parar na tela do GameHub.
                showGameHubAutoGuide(it);
            }
            return;
        }
        if (openPcLauncherApp(launcher)) {
            GameHubAutoService.armPortableConsole(
                    this, pcLauncherPkg(launcher), it.name);
            markUsed(it);
        } else {
            toast("Não consegui abrir \"" + it.name + "\".");
        }
    }

    /**
     * Tenta abrir direto no GameHub oficial. A tela do jogo dele
     * historicamente não é exportada: SecurityException é esperado e
     * tratado por quem chama.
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
                // SecurityException/ActivityNotFound: tenta a próxima forma.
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

    /** Serviço de acessibilidade do M.A.R.K está rodando de verdade? */
    private boolean isGameHubAutoEnabled() {
        return GameHubAutoService.isRunning();
    }

    /** Está ligada nas configurações, mesmo se o serviço não respondeu? */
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

    /** Ao adicionar o primeiro jogo do GameHub oficial, oferece ativar. */
    private void maybeShowGameHubAutoGuide() {
        if (isGameHubAutoEnabled()) return;
        if (!detectedPcLaunchers().contains(Item.LAUNCHER_OFFICIAL)) return;
        if (prefs.getBoolean("gamehub_auto_guide_shown", false)) return;
        prefs.edit().putBoolean("gamehub_auto_guide_shown", true).apply();
        showGameHubAutoGuide(null);
    }

    /**
     * Guia curto de ativação. Com um jogo pendente, arma a abertura ou o
     * ensino para continuar sozinho assim que o serviço ligar.
     * pendingTeach: 0 abertura, 1 ensinar no GameHub, 2 ensinar atalho.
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
                        : "\u26a0 Ative as permissões restritas")
                .setView(dialogMessage(configured
                        ? "Ela está ligada nas configurações, mas o serviço "
                                + "do M.A.R.K não está rodando agora. Toque em "
                                + "Abrir configurações, desligue e ligue de "
                                + "novo \"Abertura automática do M.A.R.K\" "
                                + "em Apps instalados."
                         : "\u26a0 SEM ISSO O M.A.R.K NÃO FUNCIONA DIREITO.\n\n"
                                + "A abertura automática do GameHub, do "
                                + "aGBA/Retro Gameboy e o retorno para a "
                                + "grade dependem da acessibilidade. "
                                + "Sem ativar, o jogo pode parar na tela "
                                + "do emulador/GameHub e não voltar "
                                + "sozinho.\n\n"
                                + "FAÇA NESTA ORDEM:\n"
                                + "1. Configurações do celular \u2192 "
                                + "Aplicativos \u2192 M.A.R.K \u2192 \u22ee \u2192 Permitir "
                                + "configurações restritas\n"
                                + "2. Acessibilidade \u2192 Aplicativos "
                                + "instalados \u2192 Abertura automática do "
                                + "M.A.R.K \u2192 ligar\n\n"
                                + "Toque em Ativar para abrir a "
                                + "Acessibilidade."))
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
                                // Modo console: sem rota do atalho.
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
     * Ensinar atalho: vai à tela inicial e grava o toque do usuário no
     * atalho do jogo (virar página/gaveta também são passos gravados).
     */
    private void startTeachHomeShortcut(final Item it) {
        if (isDefaultHomeApp()) {
            // Modo console: não há atalho do GameHub na grade do
            // M.A.R.K para ensinar. Oferecer o ensino dentro do
            // GameHub (ou desligar o console e ensinar o atalho).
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
        // O serviço chama a tela inicial e mostra o painel de ensino.
    }

    /**
     * Ensinar abertura no GameHub (reserva): abre o GameHub e grava os
     * toques do usuário (jogo, depois Jogar).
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

    /** Ao voltar ao M.A.R.K: resultado do ensinar / oferta após falha. */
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

    /** Resumo local da última abertura automática, com botão Copiar. */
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

    // ------------------------------------------------------------ atalhos antigos

    private boolean isGameHubPackage(String pkg) {
        return PKG_GAMEHUB.equals(pkg) || PKG_GAMEHUB_ORG.equals(pkg)
                || PKG_GAMEHUB_LITE.equals(pkg)
                || PKG_GAMENATIVE.equals(pkg);
    }

    /**
     * Item importado no modo tela inicial da v4. Esse modo foi removido na
     * v5 (travou o usuário, que não conseguia desmarcar), então o atalho
     * não abre mais por aqui: avisar claro e oferecer o caminho novo.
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

    private String[] skinLabels() {
        return new String[]{
                "Grafite", "Névoa (animada)", "Partículas (animada)",
                "Grade (animada)", "Aurora escura (animada)",
                "Homem de Ferro 616", "Homem de Ferro Superior",
                "Imagem própria", "Imagem própria + partículas"
        };
    }

    private String[] skinValues() {
        return new String[]{
                BackgroundView.SKIN_GRAPHITE, BackgroundView.SKIN_FOG,
                BackgroundView.SKIN_PARTICLES, BackgroundView.SKIN_GRID,
                BackgroundView.SKIN_AURORA,
                BackgroundView.SKIN_IRON_616,
                BackgroundView.SKIN_SUPERIOR,
                BackgroundView.SKIN_CUSTOM,
                BackgroundView.SKIN_CUSTOM_PARTICLES
        };
    }

    private void showSkinDialog() {
        final String[] labels = skinLabels();
        final String[] values = skinValues();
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
                        prefs.edit().putString("skin", skin)
                                .putString("bg_mode", custom
                                        ? BackgroundView.BG_CUSTOM
                                        : BackgroundView.BG_FACTORY)
                                .apply();
                        if (custom) {
                            pickImage(REQ_BACKGROUND);
                        } else {
                            applyBackground();
                        }
                    }
                })
                .show();
    }

    // ------------------------------------------------------------ imagens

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

    /** Copia a imagem escolhida para o armazenamento interno, reduzida. */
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

    // ------------------------------------------------------------ resultados

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_HOME_ROLE
                || requestCode == REQ_HOME_SETTINGS) {
            // O papel pode levar um instante para valer: conferir já
            // em seguida e avisar o estado de verdade.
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
                // Cancelou a imagem: mantém a skin anterior se não há imagem salva.
                String bgPath = prefs.getString("skin_image", "");
                if (bgPath == null || bgPath.isEmpty()) {
                    prefs.edit().putString("bg_mode",
                            BackgroundView.BG_AMBIENT).apply();
                }
                applyBackground();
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
            String path = copyImageInternal(uri, "background.png", 1920);
            if (path != null) {
                prefs.edit().putString("skin_image", path).apply();
                backgroundBitmap = BitmapFactory.decodeFile(path);
                prefs.edit().putString("bg_mode",
                        BackgroundView.BG_CUSTOM).apply();
                applyBackground();
                showSettingsScreen("Personalização");
                toast("Fundo atualizado, senhor Stark.");
            } else {
                toast("Não consegui usar essa imagem.");
            }
        }
    }
}
