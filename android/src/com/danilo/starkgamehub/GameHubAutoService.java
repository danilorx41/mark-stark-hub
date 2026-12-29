package com.danilo.starkgamehub;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.accessibilityservice.GestureDescription;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.graphics.Rect;
import android.hardware.HardwareBuffer;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.Normalizer;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.Executor;

/**
 * Abertura automática do GameHub.
 *
 * Só age quando o usuário toca num jogo do GameHub no M.A.R.K (ou pede
 * para ensinar) e só na tela inicial (launcher) e no GameHub.
 * Rota principal: ir à tela inicial e tocar no atalho que o próprio
 * GameHub criou para o jogo ("Add to Desktop"). Na v11 a cadeia não
 * para aí: o atalho costuma abrir o GameHub na tela do jogo, então o
 * serviço continua armado, procura o botão Jogar e toca nele para o
 * jogo iniciar. Se o atalho não for achado, a reserva é abrir o
 * GameHub, repetir o caminho aprendido ou procurar o jogo pelo nome e
 * tocar em Jogar. No modo ensinar, grava os toques do usuário no atalho
 * da tela inicial ou dentro do GameHub. v17: se o próprio M.A.R.K for
 * a tela inicial (modo console), a rota do atalho é pulada na hora —
 * ir para a tela inicial cairia na grade do M.A.R.K — e a abertura vai
 * direto por dentro do GameHub, sem loop e sem tocar na própria grade.
 * Durante toda a abertura automática, uma tela de carregamento calma
 * (LoadingView, janela TYPE_ACCESSIBILITY_OVERLAY em tela cheia, sem
 * permissão nova) cobre o corre: a automação lê os nós por baixo dela
 * (getWindows ignora a janela do overlay) e clica por
 * ACTION_CLICK; nos gestos de reserva a janela fica não tocável só no
 * instante do gesto, sem sair da tela. Some com fade quando o jogo
 * assume a tela; falha/demora mostra mensagem e botão Fechar; toque
 * longo ou Voltar cancela.
 * v18 (teste real: tela mal encaixada, pedaço faltando, e "não sabe
 * se entrou"): a janela tem o tamanho REAL da tela (não MATCH_PARENT,
 * que pode parar antes das barras/recorte) e acompanha a rotação; e
 * o sucesso não é mais presumido ao tocar em Jogar — uma verificação
 * (GameEntryDetector) confirma a entrada combinando pacote, botão
 * Jogar/interface do GameHub ainda visíveis, superfície em tela
 * cheia e a assinatura da tela do jogo aberto salva no ensino. Se
 * continuar no GameHub, tenta Jogar de novo; se não confirmar,
 * explica o que faltou em vez de fingir.
 * v19 (ele confirmou o encaixe, mas a tela ainda não sabia quando
 * terminar): os nós sob o overlay opaco podem vir invisíveis/vazios
 * e a árvore do GameHub pode seguir atrás do jogo, então a decisão
 * não depende só de nós — combina eventos de janela, bounds/título
 * da janela, quadro capturado só em memória (comparado com a linha
 * de base da própria tela de carregamento; nenhuma imagem é salva
 * nem enviada), assinatura do ensino/confirmação manual e uma saída
 * por tempo quando não há sinal contrário forte. Marcador escondido
 * não segura a tela; Jogar/interface VISÍVEIS seguram e tentam de
 * novo. Tirar a tela na mão já dentro do jogo vira assinatura.
 * Não lê outros apps, não envia
 * nada para fora do celular; caminhos e diagnóstico ficam no aparelho.
 */
public class GameHubAutoService extends AccessibilityService {

    private static final String PREFS = "gamehub_auto";
    private static final String KEY_NAME = "pending_name";
    private static final String KEY_APP_ID = "pending_app_id";
    private static final String KEY_PKG = "pending_pkg";
    private static final String KEY_MODE = "pending_mode";
    private static final String KEY_UNTIL = "pending_until";
    private static final String KEY_ARMED_AT = "pending_armed_at";
    private static final String KEY_WAITING_ACTIVATION = "waiting_activation";
    private static final String KEY_DIAG = "last_diagnostic";
    private static final String KEY_OFFER_NAME = "offer_name";
    private static final String KEY_OFFER_APP_ID = "offer_app_id";
    private static final String KEY_OFFER_PKG = "offer_pkg";
    private static final String KEY_OFFER_AT = "offer_at";
    private static final String KEY_TEACH_RESULT = "teach_result";
    private static final String KEY_TEACH_RESULT_AT = "teach_result_at";
    private static final String KEY_USE_HOME = "pending_use_home";
    private static final String KEY_TEACH_HOME = "pending_teach_home";

    static final String MODE_AUTO = "auto";
    static final String MODE_TEACH = "teach";

    // v9: tempos curtos. Com caminho aprendido a meta é entrar no jogo
    // em poucos segundos; a automação genérica também ganhou tetos
    // menores (a v8 esperava tela estável por até 7-12s, 2,8s por passo
    // aprendido e caía para uma busca de até 45s).
    private static final long ACTIVE_TIMEOUT_MS = 30000L;
    private static final long HOME_ROUTE_TIMEOUT_MS = 8000L;
    // v11: depois do atalho, esperar o botão Jogar aparecer no GameHub.
    private static final long CHAIN_PLAY_WAIT_MS = 15000L;
    private static final long CHAIN_PLAY_RETRY_MS = 2500L;
    private static final long LEARNED_BUDGET_MS = 7500L;
    private static final long LEARNED_QUICK_FALLBACK_MS = 4000L;
    private static final long TEACH_TIMEOUT_MS = 120000L;
    private static final long ACTIVATION_TIMEOUT_MS = 120000L;
    private static final long CHECK_EVERY_MS = 300L;
    private static final long ACTION_THROTTLE_MS = 550L;
    private static final int MAX_NODES = 3000;
    private static final int MAX_LEARNED_STEPS = 6;

    private static volatile boolean running = false;
    private static volatile GameHubAutoService instance = null;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable checker = new Runnable() {
        @Override public void run() { checkNow(); }
    };

    private String pendingName = "";
    private String pendingAppId = "";
    private String pendingMode = MODE_AUTO;
    private String pendingNormalized = "";
    private final Set<String> targetPackages = new HashSet<String>();
    private final List<String> targetPackageOrder = new ArrayList<String>();
    private boolean useHomeShortcut = true;
    private boolean teachHome = false;

    // Rota do atalho da tela inicial (v10, principal).
    private static final int ROUTE_HOME = 0;
    private static final int ROUTE_GAMEHUB = 1;
    private int route = ROUTE_GAMEHUB;
    private long routeStartedAt = 0L;
    private long gameHubRouteStartedAt = 0L;
    private boolean homeActionSent = false;
    private long homeFirstSeenAt = 0L;
    private int homePagesSwiped = 0;
    private long homeLastActionAt = 0L;
    private String homePageSignature = "";
    private boolean homeSignatureRepeated = false;
    private boolean homeDrawerTried = false;
    private int homeSearchStage = 0; // 0 não, 1 gaveta, 2 campo, 3 feito
    private long homeSearchStageAt = 0L;
    private boolean homeTapped = false;
    private long homeTappedAt = 0L;
    private int homeTapRetries = 0;
    private String homeTappedLabel = "";
    private String homeSignatureBeforeTap = "";
    private String lastForegroundPkg = "";
    private String cachedDefaultHomePkg = null;
    private long cachedDefaultHomeAt = 0L;
    private final List<LearnedStep> homeSteps = new ArrayList<LearnedStep>();
    private boolean homeLearnedTried = false;
    private int homeLearnedIndex = 0;
    private boolean homeLearnedAwaiting = false;
    private long homeLearnedTappedAt = 0L;
    private String homeLearnedSignatureBefore = "";
    private boolean homeLearnedFailed = false;

    // Cadeia atalho -> GameHub -> Jogar (v11).
    private boolean chainFromShortcut = false;
    private long chainStartedAt = 0L;
    private long chainGameHubFirstSeenAt = 0L;
    private int chainPlayTaps = 0;
    private long chainPlayTappedAt = 0L;
    private String chainSignatureBeforePlay = "";
    private boolean chainLearnedPlayTried = false;
    private boolean chainScreenLogged = false;

    // Tela de carregamento calma sobre a abertura automática (v17).
    private static final int LOADING_NONE = 0;
    private static final int LOADING_ACTIVE = 1;
    private static final int LOADING_HOLD = 2;   // sucesso: espera o jogo
    private static final int LOADING_FAILED = 3;
    private static final int LOADING_DISMISSING = 4;
    private static final long LOADING_SOFT_TIMEOUT_MS = 32000L;
    private static final long LOADING_WATCHDOG_MS = 60000L;
    private static final long LOADING_HOLD_MAX_MS = 10000L;
    private static final long LOADING_FAILED_DISMISS_MS = 9000L;
    private LoadingView loadingView = null;
    private WindowManager.LayoutParams loadingLp = null;
    private Bitmap loadingArt = null;
    private boolean loadingShown = false;
    private int loadingState = LOADING_NONE;
    private String loadingForName = "";
    private boolean loadingSoftFailed = false;
    private boolean loadingPassThroughLogged = false;
    private int passThroughCount = 0;
    private int passThroughGeneration = 0;
    private long loadingHoldUntil = 0L;
    // Verificação de entrada (v18): depois que a automação toca em
    // Jogar/atalho, confirmar que o jogo assumiu antes de tirar a tela.
    private static final long VERIFY_TIMEOUT_MS = 30000L;
    // Eventos de janela e quadro em memória (v19).
    private String lastEventPkg = "";
    private String lastEventClass = "";
    private int lastEventType = 0;
    private long lastEventAt = 0L;
    private boolean windowChangedAfterPlay = false;
    private int[] frameBaseline = null;
    private int[] framePrevious = null;
    private float frameDiff = -1f;
    private float frameMotion = -1f;
    private float frameDark = -1f;
    private boolean frameUsable = false;
    private boolean frameProbeLogged = false;
    private long lastFrameProbeAt = 0L;
    private boolean frameProbeInFlight = false;
    private final GameEntryDetector entryDetector = new GameEntryDetector();
    private GameEntryDetector.SavedSignature entrySignature = null;
    private boolean verifyingEntry = false;
    private long verifyStartedAt = 0L;
    private int verifyRetries = 0;
    private long verifyLastRetryAt = 0L;
    private long verifyLauncherSince = 0L;
    private String verifyLastReason = "";
    private String verifyLastSnapshot = "";
    // Captura da assinatura do jogo aberto ao fim do ensino (v18).
    private String captureSigName = "";
    private String captureSigAppId = "";
    private String captureSigPkg = "";
    private int captureSigStreak = 0;
    private long captureSigUntil = 0L;
    private final Runnable captureSigPoll = new Runnable() {
        @Override public void run() { pollCaptureSignature(); }
    };
    private final Runnable loadingSoftTimeout = new Runnable() {
        @Override public void run() { onLoadingSoftTimeout(); }
    };
    private final Runnable loadingWatchdog = new Runnable() {
        @Override public void run() {
            diagTimed("Tela de carregamento removida pelo teto de "
                    + "segurança (" + (LOADING_WATCHDOG_MS / 1000) + "s).");
            hideLoading(400L);
        }
    };
    private final Runnable loadingHoldPoll = new Runnable() {
        @Override public void run() { pollLoadingHold(); }
    };
    private final Runnable loadingFailedDismiss = new Runnable() {
        @Override public void run() { hideLoading(500L); }
    };
    private long deadline = 0L;
    private long loadedUntil = 0L;
    private boolean checking = false;

    // Estado da tentativa atual.
    private long attemptStartedAt = 0L;
    private long firstWindowAt = 0L;
    private long stableSince = 0L;
    private String lastSignature = "";
    private boolean initialWaitDone = false;
    private long lastActionAt = 0L;
    private long gameClickedAt = 0L;
    private boolean clickedGame = false;
    private int verticalScrolls = 0;
    private int horizontalScrolls = 0;
    private int detailScrolls = 0;
    private final Set<String> tabsTried = new HashSet<String>();
    private int searchStage = 0; // 0 não tentou, 1 abriu busca, 2 texto posto, 3 feito
    private long searchStageAt = 0L;
    private long exhaustedSince = 0L;
    private boolean diagStarted = false;
    private final List<String> diagLines = new ArrayList<String>();

    // Caminho aprendido (repetição).
    private final List<LearnedStep> learnedSteps = new ArrayList<LearnedStep>();
    private int learnedIndex = 0;
    private long learnedStepStartedAt = 0L;
    private boolean learnedFailed = false;
    private boolean learnedDone = false;
    private boolean learnedAwaitingChange = false;
    private String learnedSignatureBefore = "";
    private long learnedTappedAt = 0L;
    private long learnedFailedAt = 0L;
    private long armedAt = 0L;
    private int learnedRetries = 0;
    private boolean learnedTriedLabel = false;
    private boolean learnedOrientationWaitLogged = false;

    // Gravação do modo ensinar.
    private final List<LearnedStep> recording = new ArrayList<LearnedStep>();
    private long lastRecordedAt = 0L;
    private String lastRecordedSignature = "";
    private boolean teachToastShown = false;

    // Ensino por captura de toque (overlay de acessibilidade).
    private WindowManager windowManager = null;
    private View teachCaptureView = null;
    private LinearLayout teachPanelView = null;
    private TextView teachPanelText = null;
    private Button teachMoreButton = null;
    private Button teachDoneButton = null;
    private Button teachPageButton = null;
    private Button teachDrawerButton = null;
    private boolean teachOverlayShown = false;
    private boolean teachCaptureArmed = false;
    private boolean teachWaitingChoice = false;
    private boolean teachReplayingTap = false;
    private String teachSignatureBefore = "";
    private int teachWaitPolls = 0;
    private String teachPanelOverride = "";
    private boolean teachGestureCancelled = false;
    private String previousLearnedByApp = null;
    private String previousLearnedByName = null;
    private String previousEntryByApp = null;
    private String previousEntryByName = null;
    private boolean teachSnapshotTaken = false;

    private static class LearnedStep {
        String label = "";
        String desc = "";
        float x = -1f;
        float y = -1f;
        long delayMs = 1200L;
        boolean play = false;
        float absX = -1f;
        float absY = -1f;
        int screenW = 0;
        int screenH = 0;
        int rotation = 0;
        String source = "click";
        String kind = "tap"; // tap, swipe_left, swipe_up
    }

    static boolean isRunning() {
        return running;
    }

    // ------------------------------------------------------------ API p/ Main

    /** Arma uma abertura pedida pelo usuário. */
    static void arm(Context context, String gameName, String steamAppId,
                    String pkg, boolean waitingActivation) {
        arm(context, gameName, steamAppId, pkg, waitingActivation, true);
    }

    /**
     * Arma uma abertura. useHomeShortcut=true (padrão): rota principal
     * pelo atalho da tela inicial; o serviço vai para a tela inicial e
     * toca no atalho do jogo. false: rota antiga, dentro do GameHub.
     */
    static void arm(Context context, String gameName, String steamAppId,
                    String pkg, boolean waitingActivation,
                    boolean useHomeShortcut) {
        armInternal(context, gameName, steamAppId, pkg,
                waitingActivation, MODE_AUTO, useHomeShortcut, false);
    }

    /** Arma o modo ensinar dentro do GameHub (reserva). */
    static void armTeach(Context context, String gameName, String steamAppId,
                         String pkg, boolean waitingActivation) {
        armInternal(context, gameName, steamAppId, pkg,
                waitingActivation, MODE_TEACH, true, false);
    }

    /** Arma o ensino do atalho: grava o toque no atalho da tela inicial. */
    static void armTeachHome(Context context, String gameName,
                             String steamAppId, String pkg,
                             boolean waitingActivation) {
        armInternal(context, gameName, steamAppId, pkg,
                waitingActivation, MODE_TEACH, true, true);
    }

    private static void armInternal(Context context, String gameName,
                                    String steamAppId, String pkg,
                                    boolean waitingActivation, String mode,
                                    boolean useHomeShortcut,
                                    boolean teachHome) {
        if (gameName == null || gameName.trim().isEmpty()
                || pkg == null || pkg.isEmpty()) return;
        long now = System.currentTimeMillis();
        long timeout = MODE_TEACH.equals(mode)
                ? TEACH_TIMEOUT_MS : ACTIVE_TIMEOUT_MS;
        context.getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putString(KEY_NAME, gameName.trim())
                .putString(KEY_APP_ID, steamAppId != null ? steamAppId.trim() : "")
                .putString(KEY_PKG, pkg)
                .putString(KEY_MODE, mode)
                .putLong(KEY_ARMED_AT, now)
                .putLong(KEY_UNTIL, now + (waitingActivation
                        ? ACTIVATION_TIMEOUT_MS : timeout))
                .putBoolean(KEY_WAITING_ACTIVATION, waitingActivation)
                .putBoolean(KEY_USE_HOME, useHomeShortcut)
                .putBoolean(KEY_TEACH_HOME, teachHome)
                .apply();
        GameHubAutoService svc = instance;
        if (svc != null && !waitingActivation) {
            svc.handler.post(new Runnable() {
                @Override public void run() {
                    svc.loadPending();
                    svc.scheduleCheck(60L);
                }
            });
        }
    }

    /** Limpa só a pendência; caminhos aprendidos e diagnóstico ficam. */
    static void clearPending(Context context) {
        context.getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .remove(KEY_NAME).remove(KEY_APP_ID).remove(KEY_PKG)
                .remove(KEY_MODE).remove(KEY_UNTIL).remove(KEY_ARMED_AT)
                .remove(KEY_WAITING_ACTIVATION)
                .remove(KEY_USE_HOME).remove(KEY_TEACH_HOME)
                .apply();
        final GameHubAutoService svc = instance;
        if (svc != null) {
            svc.handler.post(new Runnable() {
                @Override public void run() {
                    svc.removeLoadingUnlessHolding();
                    svc.loadPending();
                }
            });
        }
    }

    private static String learnedKey(String gameName, String steamAppId) {
        if (steamAppId != null && !steamAppId.trim().isEmpty()) {
            return "learned_app_" + steamAppId.trim();
        }
        return "learned_name_" + normalize(gameName).replace(' ', '_');
    }

    private static String learnedNameKey(String gameName) {
        return "learned_name_" + normalize(gameName).replace(' ', '_');
    }

    static boolean hasLearned(Context context, String gameName,
                              String steamAppId) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, MODE_PRIVATE);
        String byApp = prefs.getString(learnedKey(gameName, steamAppId), "");
        String byName = prefs.getString(learnedNameKey(gameName), "");
        return (byApp != null && !byApp.isEmpty())
                || (byName != null && !byName.isEmpty());
    }

    static void clearLearned(Context context, String gameName,
                             String steamAppId) {
        context.getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .remove(learnedKey(gameName, steamAppId))
                .remove(learnedNameKey(gameName))
                .remove(entryKey(gameName, steamAppId))
                .remove(entryNameKey(gameName))
                .apply();
    }

    // Assinatura da tela do jogo aberto (v18), salva junto do ensino:
    // como a tela estava quando o jogo já tinha entrado.
    private static String entryKey(String gameName, String steamAppId) {
        if (steamAppId != null && !steamAppId.trim().isEmpty()) {
            return "entry_sig_app_" + steamAppId.trim();
        }
        return "entry_sig_name_" + normalize(gameName).replace(' ', '_');
    }

    private static String entryNameKey(String gameName) {
        return "entry_sig_name_" + normalize(gameName).replace(' ', '_');
    }

    private static String homeLearnedKey(String gameName, String steamAppId) {
        if (steamAppId != null && !steamAppId.trim().isEmpty()) {
            return "learned_home_app_" + steamAppId.trim();
        }
        return "learned_home_name_" + normalize(gameName).replace(' ', '_');
    }

    private static String homeLearnedNameKey(String gameName) {
        return "learned_home_name_" + normalize(gameName).replace(' ', '_');
    }

    static boolean hasHomeLearned(Context context, String gameName,
                                  String steamAppId) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, MODE_PRIVATE);
        String byApp = prefs.getString(homeLearnedKey(gameName, steamAppId), "");
        String byName = prefs.getString(homeLearnedNameKey(gameName), "");
        return (byApp != null && !byApp.isEmpty())
                || (byName != null && !byName.isEmpty());
    }

    static void clearHomeLearned(Context context, String gameName,
                                 String steamAppId) {
        context.getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .remove(homeLearnedKey(gameName, steamAppId))
                .remove(homeLearnedNameKey(gameName))
                .remove(entryKey(gameName, steamAppId))
                .remove(entryNameKey(gameName))
                .apply();
    }

    static String diagnosticText(Context context) {
        String text = context.getSharedPreferences(PREFS, MODE_PRIVATE)
                .getString(KEY_DIAG, "");
        if (text == null || text.trim().isEmpty()) {
            return "Nenhuma abertura automática foi tentada ainda.\n\n"
                    + "Toque num jogo do GameHub na grade e, se não abrir, "
                    + "volte aqui: este diagnóstico mostra onde a abertura "
                    + "parou, para você mandar para o Jarvis.";
        }
        return text;
    }

    /**
     * Oferta de ensinar depois de uma falha, consumida uma vez quando o
     * usuário volta ao M.A.R.K. Retorna {nome, appId, pacote} ou null.
     */
    static String[] consumeFailureOffer(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, MODE_PRIVATE);
        String name = prefs.getString(KEY_OFFER_NAME, "");
        long at = prefs.getLong(KEY_OFFER_AT, 0L);
        if (name == null || name.isEmpty()
                || System.currentTimeMillis() - at > 10 * 60 * 1000L) {
            return null;
        }
        String[] offer = new String[]{
                name,
                prefs.getString(KEY_OFFER_APP_ID, ""),
                prefs.getString(KEY_OFFER_PKG, "")};
        prefs.edit().remove(KEY_OFFER_NAME).remove(KEY_OFFER_APP_ID)
                .remove(KEY_OFFER_PKG).remove(KEY_OFFER_AT).apply();
        return offer;
    }

    /** Resultado do ensinar ("ok:Nome" / "fail:Nome"), consumido uma vez. */
    static String consumeTeachResult(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, MODE_PRIVATE);
        String result = prefs.getString(KEY_TEACH_RESULT, "");
        long at = prefs.getLong(KEY_TEACH_RESULT_AT, 0L);
        if (result == null || result.isEmpty()
                || System.currentTimeMillis() - at > 10 * 60 * 1000L) {
            return "";
        }
        prefs.edit().remove(KEY_TEACH_RESULT).remove(KEY_TEACH_RESULT_AT).apply();
        return result;
    }

    // ------------------------------------------------------------ ciclo de vida

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        // Voltar cancela a tela de carregamento: pede o filtro de
        // teclas (também declarado no XML). Fora da tela de
        // carregamento, onKeyEvent não consome nada.
        try {
            AccessibilityServiceInfo info = getServiceInfo();
            if (info != null && (info.flags
                    & AccessibilityServiceInfo
                            .FLAG_REQUEST_FILTER_KEY_EVENTS) == 0) {
                info.flags |= AccessibilityServiceInfo
                        .FLAG_REQUEST_FILTER_KEY_EVENTS;
                setServiceInfo(info);
            }
        } catch (Exception ignored) {
        }
        running = true;
        instance = this;
        loadPending();
        if (pendingName.isEmpty()) return;
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        boolean waiting = prefs.getBoolean(KEY_WAITING_ACTIVATION, false);
        if (waiting) {
            long now = System.currentTimeMillis();
            long timeout = MODE_TEACH.equals(pendingMode)
                    ? TEACH_TIMEOUT_MS : ACTIVE_TIMEOUT_MS;
            deadline = now + timeout + 15000L;
            loadedUntil = deadline;
            prefs.edit()
                    .putBoolean(KEY_WAITING_ACTIVATION, false)
                    .putLong(KEY_UNTIL, deadline)
                    .apply();
            resetAttempt();
            if (MODE_TEACH.equals(pendingMode)) {
                if (teachHome) goHomeForTeach();
                else openTargetApp();
            } else if (useHomeShortcut) {
                // Rota do atalho: checkNow vai para a tela inicial.
                showLoading();
            } else {
                openTargetApp();
            }
        }
        scheduleCheck(150L);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null) return;
        // Registrar o evento antes de qualquer retorno: na verificação
        // de entrada ele é um sinal (janela/pacote/classe mudaram).
        try {
            CharSequence ep = event.getPackageName();
            if (ep != null && ep.length() > 0) {
                lastEventPkg = ep.toString();
                lastEventClass = textOf(event.getClassName());
                lastEventType = event.getEventType();
                lastEventAt = System.currentTimeMillis();
                if (verifyingEntry
                        && event.getEventType()
                                == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                        && !lastEventPkg.equals(getPackageName())
                        && !lastEventPkg.equals("com.android.systemui")
                        && !isLauncherPackage(lastEventPkg)) {
                    windowChangedAfterPlay = true;
                }
            }
        } catch (Exception ignored) {
        }
        loadPending();
        if (pendingName.isEmpty()) return;
        CharSequence pkgCs = event.getPackageName();
        if (pkgCs == null) return;
        String eventPkg = pkgCs.toString();
        if (verifyingEntry) {
            // Verificando a entrada: evento novo = conferir já, sem
            // deixar a automação declarar sucesso de novo.
            handler.removeCallbacks(loadingHoldPoll);
            handler.postDelayed(loadingHoldPoll, 150L);
            return;
        }
        boolean isTarget = targetPackages.contains(eventPkg);
        boolean isLauncher = isLauncherPackage(eventPkg);
        if (MODE_AUTO.equals(pendingMode)) {
            // Atalho tocado e saiu do launcher. Se abriu o GameHub, a
            // cadeia continua: ainda falta tocar em Jogar lá dentro.
            // Se foi para outra janela, o jogo já está abrindo.
            if (route == ROUTE_HOME && homeTapped && !isLauncher
                    && !eventPkg.equals(getPackageName())
                    && !eventPkg.equals("com.android.systemui")
                    && System.currentTimeMillis() - homeTappedAt > 250L) {
                if (isTarget) {
                    enterGameHubChain(eventPkg);
                } else {
                    diagTimed("Saiu da tela inicial para " + eventPkg
                            + " depois do toque no atalho; jogo abrindo.");
                    finishAuto(true, "");
                }
                return;
            }
            // Na cadeia, sair do GameHub para outra janela (depois do
            // atalho ou do toque em Jogar) é o jogo carregando: não
            // interferir.
            if (route == ROUTE_GAMEHUB && chainFromShortcut
                    && !isTarget && !isLauncher
                    && !eventPkg.equals(getPackageName())
                    && !eventPkg.equals("com.android.systemui")
                    && System.currentTimeMillis() - chainStartedAt > 250L) {
                diagTimed("Saiu do GameHub para " + eventPkg
                        + (chainPlayTaps > 0
                                ? " depois do toque em Jogar."
                                : "; jogo carregando."));
                finishAuto(true, "");
                return;
            }
            // Depois do último toque aprendido (Jogar), sair da janela do
            // GameHub para outra janela é o jogo abrindo.
            if (route == ROUTE_GAMEHUB && learnedAwaitingChange
                    && learnedIndex >= learnedSteps.size() - 1
                    && !isTarget && !isLauncher
                    && !eventPkg.equals(getPackageName())
                    && !eventPkg.equals("com.android.systemui")
                    && System.currentTimeMillis() - learnedTappedAt > 250L) {
                diagTimed("Saiu do GameHub para " + eventPkg
                        + " depois do toque em Jogar.");
                finishAuto(true, "");
                return;
            }
            if (isTarget || isLauncher
                    || eventPkg.equals(getPackageName())) {
                scheduleCheck(120L);
            }
            return;
        }
        if (teachHome && !recording.isEmpty() && !isLauncher
                && !eventPkg.equals(getPackageName())
                && !eventPkg.equals("com.android.systemui")) {
            diagTimed("Ensino do atalho: saiu da tela inicial para "
                    + eventPkg + "; atalho aprendido.");
            finishTeach(true, true);
            return;
        }
        // Ensino: reserva por clique só na janela certa (launcher/GameHub).
        boolean teachWindow = teachHome ? isLauncher : isTarget;
        if (teachWindow
                && event.getEventType() == AccessibilityEvent.TYPE_VIEW_CLICKED
                && !teachOverlayShown && !teachCaptureArmed
                && !teachReplayingTap) {
            recordClick(event);
            return;
        }
        if (teachWindow || eventPkg.equals(getPackageName())) {
            scheduleCheck(120L);
        }
    }

    @Override
    public void onInterrupt() {
    }

    /**
     * Voltar durante a tela de carregamento cancela a abertura (a
     * janela do overlay não é focável, então a tecla vem por aqui).
     * Sem tela de carregamento, nenhuma tecla é consumida.
     */
    @Override
    public boolean onKeyEvent(KeyEvent event) {
        if (loadingShown && loadingState != LOADING_DISMISSING
                && event.getKeyCode() == KeyEvent.KEYCODE_BACK
                && event.getAction() == KeyEvent.ACTION_DOWN) {
            cancelLoadingByUser();
            return true;
        }
        return false;
    }

    @Override
    public boolean onUnbind(Intent intent) {
        running = false;
        if (instance == this) instance = null;
        handler.removeCallbacks(checker);
        removeTeachOverlay();
        removeLoadingNow();
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        running = false;
        if (instance == this) instance = null;
        handler.removeCallbacks(checker);
        removeTeachOverlay();
        removeLoadingNow();
        super.onDestroy();
    }

    // ------------------------------------------------------------ pendência

    private void loadPending() {
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        String name = prefs.getString(KEY_NAME, "");
        String appId = prefs.getString(KEY_APP_ID, "");
        String pkg = prefs.getString(KEY_PKG, "");
        String mode = prefs.getString(KEY_MODE, MODE_AUTO);
        boolean useHome = prefs.getBoolean(KEY_USE_HOME, true);
        boolean teachHomePref = prefs.getBoolean(KEY_TEACH_HOME, false);
        long until = prefs.getLong(KEY_UNTIL, 0L);
        armedAt = prefs.getLong(KEY_ARMED_AT, 0L);
        if (name == null || name.isEmpty() || pkg == null || pkg.isEmpty()
                || until < System.currentTimeMillis()) {
            if (name != null && !name.isEmpty()
                    && until < System.currentTimeMillis()
                    && until == loadedUntil && !pendingName.isEmpty()) {
                // Expirou no meio da tentativa: fecha com diagnóstico.
                if (MODE_TEACH.equals(pendingMode)) finishTeach(false, false);
                else finishAuto(false, "tempo esgotado");
            } else if (name != null && !name.isEmpty()) {
                clearPending(this);
            }
            pendingName = "";
            pendingAppId = "";
            pendingNormalized = "";
            targetPackages.clear();
            targetPackageOrder.clear();
            deadline = 0L;
            loadedUntil = 0L;
            // Se a tentativa acabou em sucesso/falha, a tela de
            // carregamento tem vida própria (hold/mensagem); só sai
            // aqui se ainda estava no meio da automação.
            removeLoadingUnlessHolding();
            return;
        }
        if (!name.equals(pendingName) || !mode.equals(pendingMode)
                || useHome != useHomeShortcut || teachHomePref != teachHome
                || !targetPackages.contains(pkg) || until != loadedUntil) {
            pendingName = name;
            pendingAppId = appId != null ? appId : "";
            pendingMode = mode;
            useHomeShortcut = useHome;
            teachHome = teachHomePref;
            pendingNormalized = normalize(name);
            targetPackages.clear();
            targetPackageOrder.clear();
            addTargetPackage(pkg);
            // Variantes conhecidas do GameHub/GameNative: a janela de
            // qualquer uma conta como "dentro do GameHub" na reserva.
            addTargetPackage("com.xiaoji.egggame");
            addTargetPackage("gamehub.org");
            addTargetPackage("gamehub.lite");
            addTargetPackage("app.gamenative");
            deadline = until;
            loadedUntil = until;
            resetAttempt();
            entrySignature = loadEntrySignature(pendingName, pendingAppId);
            loadLearnedSteps();
            loadHomeSteps();
            if (MODE_TEACH.equals(pendingMode)) {
                // Ensinar precisa ver e tocar na tela de verdade.
                removeLoadingNow();
                if (teachHome) goHomeForTeach();
            }
            if (MODE_AUTO.equals(pendingMode)) {
                diagStart();
                diagTimed("Rota: " + (route == ROUTE_HOME
                        ? "atalho da tela inicial"
                        : "dentro do GameHub (modo console ou atalho "
                                + "desligado)")
                        + ". Pacote do GameHub: " + pkg + ".");
                showLoading();
            }
        }
    }

    private void resetAttempt() {
        attemptStartedAt = armedAt > 0L ? armedAt
                : System.currentTimeMillis();
        firstWindowAt = 0L;
        stableSince = 0L;
        lastSignature = "";
        initialWaitDone = false;
        lastActionAt = 0L;
        gameClickedAt = 0L;
        clickedGame = false;
        verticalScrolls = 0;
        horizontalScrolls = 0;
        detailScrolls = 0;
        tabsTried.clear();
        searchStage = 0;
        searchStageAt = 0L;
        exhaustedSince = 0L;
        diagStarted = false;
        diagLines.clear();
        learnedIndex = 0;
        learnedStepStartedAt = 0L;
        learnedFailed = false;
        learnedDone = false;
        learnedAwaitingChange = false;
        learnedSignatureBefore = "";
        learnedTappedAt = 0L;
        learnedFailedAt = 0L;
        learnedRetries = 0;
        learnedTriedLabel = false;
        learnedOrientationWaitLogged = false;
        route = MODE_AUTO.equals(pendingMode) && useHomeShortcut
                ? ROUTE_HOME : ROUTE_GAMEHUB;
        routeStartedAt = attemptStartedAt;
        gameHubRouteStartedAt = route == ROUTE_GAMEHUB
                ? attemptStartedAt : 0L;
        homeActionSent = false;
        homeFirstSeenAt = 0L;
        homePagesSwiped = 0;
        homeLastActionAt = 0L;
        homePageSignature = "";
        homeSignatureRepeated = false;
        homeDrawerTried = false;
        homeSearchStage = 0;
        homeSearchStageAt = 0L;
        homeTapped = false;
        homeTappedAt = 0L;
        homeTapRetries = 0;
        homeTappedLabel = "";
        homeSignatureBeforeTap = "";
        lastForegroundPkg = "";
        homeLearnedTried = false;
        homeLearnedIndex = 0;
        homeLearnedAwaiting = false;
        homeLearnedTappedAt = 0L;
        homeLearnedSignatureBefore = "";
        homeLearnedFailed = false;
        chainFromShortcut = false;
        chainStartedAt = 0L;
        chainGameHubFirstSeenAt = 0L;
        chainPlayTaps = 0;
        chainPlayTappedAt = 0L;
        chainSignatureBeforePlay = "";
        chainLearnedPlayTried = false;
        chainScreenLogged = false;
        verifyingEntry = false;
        verifyStartedAt = 0L;
        verifyRetries = 0;
        verifyLastRetryAt = 0L;
        verifyLauncherSince = 0L;
        verifyLastReason = "";
        verifyLastSnapshot = "";
        windowChangedAfterPlay = false;
        frameBaseline = null;
        framePrevious = null;
        frameDiff = -1f;
        frameMotion = -1f;
        frameDark = -1f;
        frameUsable = false;
        frameProbeLogged = false;
        lastFrameProbeAt = 0L;
        entryDetector.reset();
        removeTeachOverlay();
        teachCaptureArmed = false;
        teachWaitingChoice = false;
        teachReplayingTap = false;
        teachPanelOverride = "";
        teachGestureCancelled = false;
        teachSnapshotTaken = false;
        previousLearnedByApp = null;
        previousLearnedByName = null;
        if (MODE_TEACH.equals(pendingMode)) {
            SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
            previousLearnedByApp = prefs.getString(
                    teachHome ? homeLearnedKey(pendingName, pendingAppId)
                            : learnedKey(pendingName, pendingAppId), "");
            previousLearnedByName = prefs.getString(
                    teachHome ? homeLearnedNameKey(pendingName)
                            : learnedNameKey(pendingName), "");
            previousEntryByApp = prefs.getString(
                    entryKey(pendingName, pendingAppId), "");
            previousEntryByName = prefs.getString(
                    entryNameKey(pendingName), "");
            teachSnapshotTaken = true;
        }
        recording.clear();
        lastRecordedAt = 0L;
        lastRecordedSignature = "";
        teachToastShown = false;
    }

    private void scheduleCheck(long delayMs) {
        handler.removeCallbacks(checker);
        handler.postDelayed(checker, delayMs);
    }

    private void addTargetPackage(String pkg) {
        if (pkg == null || pkg.isEmpty()) return;
        if (targetPackages.add(pkg)) targetPackageOrder.add(pkg);
    }

    /** Vai para a tela inicial para ensinar o atalho. */
    private void goHomeForTeach() {
        if (getPackageName().equals(defaultHomePackageFresh())) {
            // Modo console: a "tela inicial" é a grade do M.A.R.K e o
            // atalho do GameHub não está nela. Não ensinar aqui (o
            // toque gravado seria na própria grade); o Main oferece
            // ensinar dentro do GameHub.
            diagStart();
            diagTimed("Ensino do atalho cancelado: M.A.R.K é a tela "
                    + "inicial (modo console).");
            Toast.makeText(this, "No modo console, ensine a abertura "
                    + "dentro do GameHub.", Toast.LENGTH_LONG).show();
            finishTeach(false, false);
            return;
        }
        diagStart();
        diagTimed("Ensino do atalho: indo para a tela inicial.");
        boolean ok = false;
        try {
            ok = performGlobalAction(GLOBAL_ACTION_HOME);
        } catch (Exception ignored) {
        }
        diagTimed(ok ? "Tela inicial chamada."
                : "O sistema recusou ir para a tela inicial.");
    }

    private void openTargetApp() {
        for (String pkg : targetPackageOrder) {
            try {
                Intent intent = getPackageManager().getLaunchIntentForPackage(pkg);
                if (intent == null) continue;
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                startActivity(intent);
                diagTimed("Abriu o GameHub (" + pkg + ").");
                return;
            } catch (Exception ignored) {
            }
        }
    }

    private void showTeachToast() {
        if (teachToastShown) return;
        teachToastShown = true;
        Toast.makeText(this, teachHome
                        ? "Toque no atalho do jogo. Eu memorizo onde fica."
                        : "Toque no jogo e depois em Jogar. "
                                + "Eu memorizo o caminho.",
                Toast.LENGTH_LONG).show();
    }

    // ------------------------------------------------- tela de carregamento

    /**
     * Tela de carregamento calma sobre TODA a abertura automática
     * (atalho -> GameHub -> Jogar e a rota por dentro do GameHub no
     * modo console), no lugar do selo pequeno das versões anteriores.
     *
     * Como a automação enxerga e clica por baixo: a janela é
     * TYPE_ACCESSIBILITY_OVERLAY (o serviço já podia criar, como no
     * selo e no painel de ensino — nenhuma permissão nova), em tela
     * cheia e opaca, mas NÃO focável. Ler nós não depende de a janela
     * estar visível: foregroundRoot()/getWindows() ignoram a janela do
     * overlay e leem launcher/GameHub normalmente, e o clique
     * principal é ACTION_CLICK no nó, que não passa por toque. Só os
     * gestos de reserva (dispatchGesture) bateriam no overlay; para
     * eles, dispatchGestureCovered() torna a janela não tocável só no
     * instante do gesto — ela continua na tela, opaca, sem expor o
     * corre — e volta a capturar toque logo depois (toque do usuário
     * nunca cai cego no launcher/GameHub).
     */
    private boolean showLoading() {
        if (!MODE_AUTO.equals(pendingMode) || pendingName.isEmpty()) {
            return loadingShown;
        }
        if (loadingShown) {
            if (loadingState == LOADING_HOLD
                    || loadingState == LOADING_FAILED
                    || loadingState == LOADING_DISMISSING
                    || !pendingName.equals(loadingForName)) {
                // Nova tentativa por cima da tela anterior.
                cancelLoadingTimers();
                loadingView.animate().cancel();
                loadingView.setAlpha(1f);
                loadingForName = pendingName;
                loadingSoftFailed = false;
                loadingPassThroughLogged = false;
                loadingView.setGameName(pendingName);
                loadingState = LOADING_ACTIVE;
                resizeLoadingToRealScreen();
                setLoadingTouchable(true);
                startLoadingTimers();
                diagTimed("Tela de carregamento reaproveitada para \""
                        + pendingName + "\".");
            }
            return true;
        }
        WindowManager wm = windowManager();
        if (wm == null) return false;
        try {
            if (loadingView == null) {
                loadingView = new LoadingView(this, decodeLoadingArt(),
                        new LoadingView.Listener() {
                            @Override public void onCancelRequested() {
                                cancelLoadingByUser();
                            }
                            @Override public void onCloseRequested() {
                                cancelLoadingByUser();
                            }
                        });
            }
            loadingView.setGameName(pendingName);
            // v18: tamanho REAL da tela, não MATCH_PARENT. Com
            // MATCH_PARENT a janela pode parar antes da barra de
            // navegação/recorte e sobrar um pedaço do corre aparecendo
            // na borda (foi o que o usuário viu). Origem (0,0) +
            // tamanho real + recorte liberado = cobertura total.
            Point real = realScreenSize();
            loadingLp = new WindowManager.LayoutParams(
                    real.x, real.y,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT);
            loadingLp.gravity = Gravity.TOP | Gravity.START;
            loadingLp.x = 0;
            loadingLp.y = 0;
            if (Build.VERSION.SDK_INT >= 28) {
                loadingLp.layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams
                                .LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            }
            loadingView.setAlpha(0f);
            wm.addView(loadingView, loadingLp);
            loadingShown = true;
            loadingState = LOADING_ACTIVE;
            loadingForName = pendingName;
            loadingSoftFailed = false;
            loadingPassThroughLogged = false;
            passThroughCount = 0;
            loadingView.animate().alpha(1f).setDuration(280L).start();
            startLoadingTimers();
            diagTimed("Tela de carregamento aberta sobre a abertura "
                    + "automática (" + real.x + "x" + real.y
                    + ", tamanho real da tela).");
            return true;
        } catch (Exception e) {
            loadingShown = false;
            loadingState = LOADING_NONE;
            diagTimed("Não conseguiu abrir a tela de carregamento ("
                    + e.getClass().getSimpleName()
                    + "); abertura segue sem ela.");
            return false;
        }
    }

    private Bitmap decodeLoadingArt() {
        if (loadingArt != null && !loadingArt.isRecycled()) {
            return loadingArt;
        }
        int artId = getResources().getIdentifier(
                "splash_art", "drawable", getPackageName());
        if (artId == 0) return null;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeResource(getResources(), artId, bounds);
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = 1;
            while (bounds.outWidth / (opts.inSampleSize * 2) >= 900) {
                opts.inSampleSize *= 2;
            }
            loadingArt = BitmapFactory.decodeResource(
                    getResources(), artId, opts);
        } catch (Exception ignored) {
            loadingArt = null;
        }
        return loadingArt;
    }

    private void startLoadingTimers() {
        handler.removeCallbacks(loadingSoftTimeout);
        handler.removeCallbacks(loadingWatchdog);
        handler.postDelayed(loadingSoftTimeout, LOADING_SOFT_TIMEOUT_MS);
        handler.postDelayed(loadingWatchdog, LOADING_WATCHDOG_MS);
    }

    private void cancelLoadingTimers() {
        handler.removeCallbacks(loadingSoftTimeout);
        handler.removeCallbacks(loadingWatchdog);
        handler.removeCallbacks(loadingHoldPoll);
        handler.removeCallbacks(loadingFailedDismiss);
    }

    /** Demorou demais: mensagem + Fechar, sem prender a pessoa. */
    private void onLoadingSoftTimeout() {
        if (!loadingShown || loadingState != LOADING_ACTIVE) return;
        loadingState = LOADING_FAILED;
        loadingSoftFailed = true;
        loadingView.setFailed("Está demorando…",
                "Segure a tela ou toque em Fechar para cancelar.");
        diagTimed("Tela de carregamento: passou de "
                + (LOADING_SOFT_TIMEOUT_MS / 1000)
                + "s; mostrando mensagem com Fechar (a automação "
                + "continua por baixo até o teto dela).");
    }

    // ------------------------------------------ verificação de entrada

    /**
     * A automação fez a parte dela (tocou no atalho/Jogar ou saiu do
     * GameHub). Agora CONFIRMAR que entrou, em vez de presumir: a tela
     * calma fica até o GameEntryDetector confirmar, tentar Jogar de
     * novo se continuar no GameHub, ou explicar o que faltou.
     * Retorna false se não há tela de carregamento (aí encerra como
     * antes, sem verificação visual).
     */
    private boolean beginEntryVerification() {
        if (!loadingShown) return false;
        cancelLoadingTimers();
        loadingState = LOADING_HOLD;
        loadingSoftFailed = false;
        if (loadingView != null && loadingView.isFailed()) {
            loadingView.setGameName(loadingForName);
        }
        verifyingEntry = true;
        verifyStartedAt = System.currentTimeMillis();
        verifyRetries = 0;
        verifyLastRetryAt = 0L;
        verifyLauncherSince = 0L;
        verifyLastReason = "";
        verifyLastSnapshot = "";
        entryDetector.reset();
        if (entrySignature == null) {
            entrySignature = loadEntrySignature(pendingName, pendingAppId);
        }
        // A pendência continua viva durante a verificação (para poder
        // tocar em Jogar de novo e salvar a assinatura); o prazo dela
        // vira o prazo da verificação.
        // Prazo da pendência um pouco além do da verificação, para o
        // loadPending não expirar a tentativa no meio da conferência.
        deadline = verifyStartedAt + VERIFY_TIMEOUT_MS + 15000L;
        loadedUntil = deadline;
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putLong(KEY_UNTIL, deadline).apply();
        loadingHoldUntil = verifyStartedAt + VERIFY_TIMEOUT_MS;
        windowChangedAfterPlay = false;
        frameBaseline = null;
        framePrevious = null;
        frameDiff = -1f;
        frameMotion = -1f;
        frameDark = -1f;
        frameUsable = false;
        frameProbeLogged = false;
        // Linha de base do quadro: a própria tela de carregamento.
        // Se o sistema capturar o overlay, os quadros seguintes serão
        // quase iguais a ela e o sinal é descartado; se capturar o
        // que está embaixo, a diferença vira sinal de jogo.
        probeFrame(true);
        handler.postDelayed(loadingWatchdog, LOADING_WATCHDOG_MS);
        handler.postDelayed(loadingHoldPoll, 300L);
        diagTimed("Verificando se entrou no jogo (assinatura do ensino: "
                + (entrySignature != null && !entrySignature.isEmpty()
                        ? "presente, pacote " + entrySignature.pkg
                        : "ainda não há — vou salvar quando confirmar")
                + ").");
        return true;
    }

    private void pollLoadingHold() {
        if (!loadingShown || loadingState != LOADING_HOLD
                || !verifyingEntry) return;
        long now = System.currentTimeMillis();
        if (now - lastFrameProbeAt >= 1600L) probeFrame(false);
        GameEntryDetector.Snapshot snap = snapshotForeground();
        long elapsed = now - verifyStartedAt;
        GameEntryDetector.Result result = entryDetector.evaluate(
                snap, entrySignature, true, homeTapped, elapsed);
        String summary = snap.pkg + " · janela " + snap.windowBounds
                + " (" + Math.round(snap.coverage * 100) + "%)"
                + (snap.windowTitle.isEmpty() ? ""
                        : " · título \"" + snap.windowTitle + "\"")
                + " · " + snap.nodeCount + " nós ("
                + snap.visibleNodeCount + " visíveis)"
                + (snap.landscape ? " · deitado" : " · em pé")
                + (snap.playVisible ? " · Jogar visível" : "")
                + (snap.gameHubUi ? " · interface visível" : "")
                + (snap.gameHubUiHidden ? " · interface só escondida" : "")
                + " · evento " + snap.eventPkg + "/"
                + snap.eventClass
                + (snap.windowChangedAfterPlay
                        ? " · janela mudou após Jogar" : "")
                + (snap.frameUsable
                        ? " · quadro diff " + Math.round(snap.frameDiff)
                                + " movimento "
                                + Math.round(snap.frameMotion)
                                + " escuro "
                                + Math.round(snap.frameDark * 100) + "%"
                        : " · quadro indisponível")
                + " · janelas [" + snap.windowsSummary + "]"
                + " · " + (elapsed / 1000L) + "s";
        if (!summary.equals(verifyLastSnapshot)
                || !result.reason.equals(verifyLastReason)) {
            verifyLastSnapshot = summary;
            verifyLastReason = result.reason;
            diagTimed("Verificação: " + summary + " → " + result.verdict
                    + " (" + result.reason + ").");
        }

        switch (result.verdict) {
            case ENTERED_CONFIRMED: {
                diagTimed("Entrou confirmado: " + result.reason + ".");
                if (GameEntryDetector.worthSaving(snap)) {
                    saveEntrySignature(pendingName, pendingAppId, snap,
                            "confirmação automática");
                }
                verifyingEntry = false;
                hideLoading(550L);
                clearAttemptState();
                return;
            }
            case BACK_TO_LAUNCHER: {
                if (snap.self) {
                    diagTimed("Voltou ao M.A.R.K antes de confirmar; "
                            + "tela de carregamento saiu.");
                    verifyingEntry = false;
                    hideLoading(400L);
                    clearAttemptState();
                    return;
                }
                if (verifyLauncherSince == 0L) verifyLauncherSince = now;
                if (now - verifyLauncherSince >= 1800L) {
                    failVerification("Voltou para a tela inicial.",
                            "O jogo não assumiu. Volte ao M.A.R.K "
                                    + "para ensinar.");
                    return;
                }
                break;
            }
            case STILL_GAMEHUB: {
                verifyLauncherSince = 0L;
                boolean retryDue = snap.strongContrary()
                        && verifyRetries < 2
                        && elapsed >= 3000L
                        && now - verifyLastRetryAt >= 3000L;
                if (retryDue && snap.playVisible && tapPlayAgain()) {
                    verifyRetries++;
                    verifyLastRetryAt = now;
                    entryDetector.reset();
                    diagTimed("Continuava no GameHub com Jogar visível; "
                            + "toquei em Jogar de novo (" + verifyRetries
                            + "/2) e sigo verificando.");
                    break;
                }
                if (retryDue && !snap.playVisible && elapsed >= 6000L
                        && tapGameAgain()) {
                    verifyRetries++;
                    verifyLastRetryAt = now;
                    entryDetector.reset();
                    diagTimed("Continuava na interface do GameHub sem "
                            + "Jogar; toquei no jogo de novo ("
                            + verifyRetries + "/2).");
                    break;
                }
                if (snap.strongContrary() && elapsed >= 16000L
                        && verifyRetries >= 2) {
                    failVerification("Não entrou no jogo.",
                            "O GameHub continuou na tela. "
                                    + "Detalhe no diagnóstico "
                                    + "(bolinha → Configurações).");
                    return;
                }
                break;
            }
            default:
                verifyLauncherSince = 0L;
                break;
        }

        if (now >= loadingHoldUntil) {
            failVerification("Não confirmei a entrada.",
                    "Se o jogo abriu, segure a tela para sair — "
                            + "eu aprendo para a próxima. Diagnóstico "
                            + "na bolinha → Configurações.");
            return;
        }
        handler.postDelayed(loadingHoldPoll, 320L);
    }

    /** Falha explicada na própria tela, com oferta de ensinar. */
    private void failVerification(String title, String sub) {
        diagTimed("Verificação falhou: " + title + " " + sub);
        String name = pendingName;
        String appId = pendingAppId;
        String pkg = targetPackageOrder.isEmpty()
                ? "com.xiaoji.egggame" : targetPackageOrder.get(0);
        verifyingEntry = false;
        if (name != null && !name.isEmpty()) {
            getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                    .putString(KEY_OFFER_NAME, name)
                    .putString(KEY_OFFER_APP_ID, appId != null ? appId : "")
                    .putString(KEY_OFFER_PKG, pkg)
                    .putLong(KEY_OFFER_AT, System.currentTimeMillis())
                    .apply();
        }
        showLoadingFailedCustom(title, sub);
        clearAttemptState();
    }

    /** Toca em Jogar de novo (verificação: continuava no GameHub). */
    private boolean tapPlayAgain() {
        AccessibilityNodeInfo root = targetRoot();
        if (root == null) return false;
        List<AccessibilityNodeInfo> nodes = collectLimited(root, 900);
        try {
            NodeMatch play = findPlayButton(nodes);
            return play != null && tap(play.node);
        } finally {
            for (AccessibilityNodeInfo node : nodes) recycle(node);
            recycle(root);
        }
    }

    /** Toca no jogo de novo (verificação: biblioteca/detalhe sem Jogar). */
    private boolean tapGameAgain() {
        AccessibilityNodeInfo root = targetRoot();
        if (root == null) return false;
        List<AccessibilityNodeInfo> nodes = collectLimited(root, 900);
        try {
            NodeMatch game = findGame(nodes);
            return game != null && game.score >= 74 && tap(game.node);
        } finally {
            for (AccessibilityNodeInfo node : nodes) recycle(node);
            recycle(root);
        }
    }

    /**
     * Foto da janela em primeiro plano para o detector (v19).
     *
     * Não depende só de nós: traz bounds/título/ativa da JANELA,
     * resumo de todas as janelas de aplicativo, último evento de
     * janela e o quadro em memória. Marcadores da interface só contam
     * se o nó estiver VISÍVEL — a árvore do GameHub pode seguir atrás
     * do jogo com marcadores escondidos, e era isso que prendia a
     * tela na v18.
     */
    private GameEntryDetector.Snapshot snapshotForeground() {
        GameEntryDetector.Snapshot snap = new GameEntryDetector.Snapshot();
        Point real = realScreenSize();
        snap.landscape = real.x > real.y;
        snap.eventPkg = lastEventPkg;
        snap.eventClass = lastEventClass;
        snap.msSinceWindowEvent = lastEventAt > 0L
                ? System.currentTimeMillis() - lastEventAt : -1L;
        snap.windowChangedAfterPlay = windowChangedAfterPlay;
        snap.frameDiff = frameDiff;
        snap.frameMotion = frameMotion;
        snap.frameDark = frameDark;
        snap.frameUsable = frameUsable;

        AccessibilityNodeInfo root = null;
        StringBuilder windows = new StringBuilder();
        try {
            List<android.view.accessibility.AccessibilityWindowInfo> list =
                    getWindows();
            AccessibilityNodeInfo bestRoot = null;
            int bestScore = -1;
            if (list != null) {
                for (android.view.accessibility.AccessibilityWindowInfo w
                        : list) {
                    if (w.getType() != android.view.accessibility
                            .AccessibilityWindowInfo.TYPE_APPLICATION) {
                        continue;
                    }
                    AccessibilityNodeInfo r = w.getRoot();
                    String pkg = "";
                    if (r != null) {
                        CharSequence cs = r.getPackageName();
                        pkg = cs != null ? cs.toString() : "";
                    }
                    Rect wb = new Rect();
                    try { w.getBoundsInScreen(wb); } catch (Exception e) {}
                    if (windows.length() > 0) windows.append(", ");
                    windows.append(pkg.isEmpty() ? "?" : pkg)
                            .append(" ").append(wb.width()).append("x")
                            .append(wb.height())
                            .append(w.isActive() ? " ativa" : "")
                            .append(w.isFocused() ? " focada" : "");
                    if (r == null || pkg.isEmpty()
                            || pkg.equals(getPackageName())
                            || pkg.equals("com.android.systemui")) {
                        recycle(r);
                        continue;
                    }
                    int score = (w.isActive() ? 4 : 0)
                            + (w.isFocused() ? 2 : 0)
                            + (wb.width() >= real.x * 0.9f
                                    && wb.height() >= real.y * 0.9f
                                    ? 1 : 0);
                    if (score > bestScore) {
                        recycle(bestRoot);
                        bestRoot = r;
                        bestScore = score;
                        snap.windowTitle = textOf(w.getTitle()).trim();
                        snap.windowBounds = wb.width() + "x"
                                + wb.height() + "@" + wb.left + ","
                                + wb.top;
                        snap.windowActive = w.isActive();
                        snap.windowFocused = w.isFocused();
                        long screenArea = (long) real.x * real.y;
                        if (screenArea > 0 && wb.width() > 0
                                && wb.height() > 0) {
                            snap.coverage = Math.min(1f,
                                    (float) ((long) wb.width()
                                            * wb.height()) / screenArea);
                        }
                    } else {
                        recycle(r);
                    }
                }
            }
            root = bestRoot;
        } catch (Exception ignored) {
        }
        snap.windowsSummary = windows.toString();
        if (root == null) {
            root = getRootInActiveWindow();
            if (root != null) {
                CharSequence cs = root.getPackageName();
                String pkg = cs != null ? cs.toString() : "";
                if (pkg.equals(getPackageName())
                        || pkg.equals("com.android.systemui")) {
                    // Só o overlay/sistema: janela ilegível, mas o
                    // último evento ainda diz onde estávamos.
                    recycle(root);
                    return snap;
                }
            }
        }
        if (root == null) return snap;
        try {
            CharSequence cs = root.getPackageName();
            snap.pkg = cs != null ? cs.toString() : "";
            snap.targetPkg = targetPackages.contains(snap.pkg)
                    || snap.pkg.equals(captureSigPkg);
            snap.launcher = isLauncherPackage(snap.pkg);
            snap.self = snap.pkg.equals(getPackageName());
            snap.systemUi = snap.pkg.equals("com.android.systemui");
            snap.className = textOf(root.getClassName());
            if (snap.coverage <= 0f) {
                Rect bounds = new Rect();
                root.getBoundsInScreen(bounds);
                snap.windowBounds = bounds.width() + "x"
                        + bounds.height() + "@" + bounds.left + ","
                        + bounds.top;
                long screenArea = (long) real.x * real.y;
                if (screenArea > 0 && bounds.width() > 0
                        && bounds.height() > 0) {
                    snap.coverage = Math.min(1f,
                            (float) ((long) bounds.width()
                                    * bounds.height()) / screenArea);
                }
            }
            String titleNorm = normalize(snap.windowTitle);
            snap.titleMatchesGame = !pendingNormalized.isEmpty()
                    && !titleNorm.isEmpty()
                    && titleNorm.contains(pendingNormalized);
            List<AccessibilityNodeInfo> nodes = collectLimited(root, 900);
            try {
                snap.nodeCount = nodes.size();
                int visible = 0;
                for (AccessibilityNodeInfo node : nodes) {
                    if (node.isVisibleToUser()) visible++;
                }
                snap.visibleNodeCount = visible;
                snap.playVisible = findPlayButton(nodes) != null;
                snap.installVisible = findInstallButton(nodes) != null;
                boolean detailVisible = looksLikeDetailScreen(nodes, true);
                boolean detailAny = looksLikeDetailScreen(nodes, false);
                boolean tabVisible = false;
                boolean tabAny = false;
                for (AccessibilityNodeInfo node : nodes) {
                    String label = normalize(textOf(node.getText()) + " "
                            + textOf(node.getContentDescription()));
                    if (label.isEmpty()) continue;
                    if (isTabLabel(label) || label.equals("gamehub")) {
                        tabAny = true;
                        if (node.isVisibleToUser()) tabVisible = true;
                    }
                    if (node.isVisibleToUser()
                            && label.length() >= 2 && label.length() <= 60
                            && snap.labels.size() < 48) {
                        snap.labels.add(label);
                    }
                }
                snap.gameHubUi = detailVisible || tabVisible;
                snap.gameHubUiHidden = !snap.gameHubUi
                        && (detailAny || tabAny);
            } finally {
                for (AccessibilityNodeInfo node : nodes) recycle(node);
            }
        } catch (Exception ignored) {
        } finally {
            recycle(root);
        }
        return snap;
    }

    // ---------------- quadro em memória (v19, sem salvar imagem)

    /**
     * Captura um quadro pequeno SÓ em memória para comparar com a
     * linha de base da tela de carregamento. Nenhuma imagem é salva
     * nem enviada; guardamos só números (diferença, movimento,
     * escuridão) de uma miniatura 32x18 descartada em seguida.
     * Se o sistema capturar o próprio overlay, os quadros serão
     * quase iguais à base e o sinal é marcado inutilizável.
     */
    private void probeFrame(final boolean baseline) {
        if (Build.VERSION.SDK_INT < 30 || frameProbeInFlight) return;
        frameProbeInFlight = true;
        lastFrameProbeAt = System.currentTimeMillis();
        try {
            Executor executor = new Executor() {
                @Override public void execute(Runnable command) {
                    handler.post(command);
                }
            };
            takeScreenshot(Display.DEFAULT_DISPLAY, executor,
                    new TakeScreenshotCallback() {
                        @Override
                        public void onSuccess(
                                ScreenshotResult result) {
                            frameProbeInFlight = false;
                            try {
                                HardwareBuffer buffer =
                                        result.getHardwareBuffer();
                                Bitmap bitmap = Bitmap
                                        .wrapHardwareBuffer(buffer,
                                                result.getColorSpace());
                                if (bitmap == null) {
                                    buffer.close();
                                    return;
                                }
                                Bitmap copy = bitmap.copy(
                                        Bitmap.Config.ARGB_8888, false);
                                bitmap.recycle();
                                buffer.close();
                                if (copy == null) return;
                                int[] thumb = thumbnailGray(copy);
                                copy.recycle();
                                if (thumb == null) return;
                                if (baseline || frameBaseline == null) {
                                    frameBaseline = thumb;
                                    framePrevious = thumb;
                                    frameDiff = 0f;
                                    frameMotion = 0f;
                                    frameDark = darkRatio(thumb);
                                    frameUsable = false;
                                    return;
                                }
                                frameDiff = meanAbsDiff(thumb,
                                        frameBaseline);
                                frameMotion = framePrevious != null
                                        ? meanAbsDiff(thumb,
                                                framePrevious) : 0f;
                                frameDark = darkRatio(thumb);
                                framePrevious = thumb;
                                // Quadro quase igual à base = o sistema
                                // capturou o overlay; não usar como
                                // sinal. Diferente = é o que está em
                                //baixo (jogo/GameHub).
                                frameUsable = frameDiff >= 6f;
                                if (!frameProbeLogged) {
                                    frameProbeLogged = true;
                                    diagTimed("Quadro em memória: diff "
                                            + Math.round(frameDiff)
                                            + " vs tela de carregamento"
                                            + (frameUsable
                                                    ? " (utilizável)"
                                                    : " (capturou o "
                                                            + "overlay; "
                                                            + "descartado)")
                                            + ". Nenhuma imagem salva.");
                                }
                            } catch (Exception ignored) {
                            }
                        }

                        @Override
                        public void onFailure(int errorCode) {
                            frameProbeInFlight = false;
                            frameUsable = false;
                            if (!frameProbeLogged) {
                                frameProbeLogged = true;
                                diagTimed("Quadro em memória "
                                        + "indisponível (erro "
                                        + errorCode + "); seguindo sem "
                                        + "esse sinal.");
                            }
                        }
                    });
        } catch (Exception e) {
            frameProbeInFlight = false;
        }
    }

    private int[] thumbnailGray(Bitmap bitmap) {
        try {
            Bitmap small = Bitmap.createScaledBitmap(bitmap, 32, 18,
                    true);
            int[] pixels = new int[32 * 18];
            small.getPixels(pixels, 0, 32, 0, 0, 32, 18);
            if (small != bitmap) small.recycle();
            int[] gray = new int[pixels.length];
            for (int i = 0; i < pixels.length; i++) {
                int c = pixels[i];
                gray[i] = (Color.red(c) * 3 + Color.green(c) * 6
                        + Color.blue(c)) / 10;
            }
            return gray;
        } catch (Exception e) {
            return null;
        }
    }

    private float meanAbsDiff(int[] a, int[] b) {
        if (a == null || b == null || a.length != b.length
                || a.length == 0) return 0f;
        long sum = 0L;
        for (int i = 0; i < a.length; i++) {
            sum += Math.abs(a[i] - b[i]);
        }
        return (float) sum / a.length;
    }

    private float darkRatio(int[] gray) {
        if (gray == null || gray.length == 0) return -1f;
        int dark = 0;
        for (int v : gray) if (v < 28) dark++;
        return (float) dark / gray.length;
    }

    private List<AccessibilityNodeInfo> collectLimited(
            AccessibilityNodeInfo root, int limit) {
        List<AccessibilityNodeInfo> out = new ArrayList<AccessibilityNodeInfo>();
        ArrayDeque<AccessibilityNodeInfo> queue =
                new ArrayDeque<AccessibilityNodeInfo>();
        queue.add(AccessibilityNodeInfo.obtain(root));
        while (!queue.isEmpty() && out.size() < limit) {
            AccessibilityNodeInfo node = queue.poll();
            if (node == null) continue;
            out.add(node);
            int count = node.getChildCount();
            for (int i = 0; i < count; i++) {
                AccessibilityNodeInfo child = node.getChild(i);
                if (child != null) queue.add(child);
            }
        }
        while (!queue.isEmpty()) recycle(queue.poll());
        return out;
    }

    // ---------------- assinatura do jogo aberto (save do ensino)

    private GameEntryDetector.SavedSignature loadEntrySignature(
            String name, String appId) {
        try {
            SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
            String json = prefs.getString(entryKey(name, appId), "");
            if (json == null || json.isEmpty()) {
                json = prefs.getString(entryNameKey(name), "");
            }
            if (json == null || json.isEmpty()) return null;
            JSONObject o = new JSONObject(json);
            GameEntryDetector.SavedSignature sig =
                    new GameEntryDetector.SavedSignature();
            sig.pkg = o.optString("pkg", "");
            sig.nodeCount = o.optInt("nodes", -1);
            sig.landscape = o.optBoolean("landscape", false);
            sig.coverage = (float) o.optDouble("coverage", 0);
            sig.className = o.optString("class", "");
            sig.windowTitle = o.optString("title", "");
            JSONArray labels = o.optJSONArray("labels");
            if (labels != null) {
                for (int i = 0; i < labels.length() && i < 48; i++) {
                    sig.labels.add(labels.optString(i, ""));
                }
            }
            return sig.isEmpty() ? null : sig;
        } catch (Exception e) {
            return null;
        }
    }

    private void saveEntrySignature(String name, String appId,
                                    GameEntryDetector.Snapshot snap,
                                    String source) {
        if (name == null || name.isEmpty() || snap == null) return;
        try {
            JSONObject o = new JSONObject();
            o.put("pkg", snap.pkg);
            o.put("nodes", snap.nodeCount);
            o.put("landscape", snap.landscape);
            o.put("coverage", snap.coverage);
            o.put("class", snap.className);
            o.put("title", snap.windowTitle);
            JSONArray labels = new JSONArray();
            for (String label : snap.labels) labels.put(label);
            o.put("labels", labels);
            o.put("at", System.currentTimeMillis());
            String json = o.toString();
            getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                    .putString(entryKey(name, appId), json)
                    .putString(entryNameKey(name), json)
                    .apply();
            entrySignature = GameEntryDetector.SavedSignature.from(snap);
            diagTimed("Assinatura do jogo aberto salva (" + source
                    + "): pacote " + snap.pkg + ", " + snap.nodeCount
                    + " nós, " + (snap.landscape ? "deitado" : "em pé")
                    + ", " + snap.labels.size() + " texto(s). "
                    + "Nas próximas aberturas ela confirma a entrada.");
        } catch (Exception ignored) {
        }
    }

    /**
     * Ao fim do ensino, esperar o jogo assumir e salvar a assinatura
     * da tela dele junto do caminho aprendido. Se a tela final ainda
     * for a interface do GameHub, não salva nada (assinatura errada
     * confirmaria entrada falsa depois).
     */
    private void startCaptureSignature(String name, String appId) {
        if (name == null || name.isEmpty()) return;
        captureSigName = name;
        captureSigAppId = appId != null ? appId : "";
        captureSigPkg = targetPackageOrder.isEmpty()
                ? "com.xiaoji.egggame" : targetPackageOrder.get(0);
        captureSigStreak = 0;
        // 25s: no ensino do atalho o jogo ainda pode estar na tela
        // de detalhe esperando o toque em Jogar do próprio usuário.
        captureSigUntil = System.currentTimeMillis() + 25000L;
        handler.removeCallbacks(captureSigPoll);
        handler.postDelayed(captureSigPoll, 600L);
        diagTimed("Ensino: aguardando o jogo assumir para salvar a "
                + "assinatura da tela dele.");
    }

    private void pollCaptureSignature() {
        if (captureSigName.isEmpty()) return;
        if (!pendingName.isEmpty()
                && !pendingName.equals(captureSigName)) {
            captureSigName = "";
            return;
        }
        // O ensino já encerrou e limpou os pacotes-alvo; recolocar
        // para o snapshot reconhecer o GameHub como alvo (na v18 ele
        // virava "outro pacote" e a assinatura saía errada/nenhuma).
        if (targetPackages.isEmpty()) {
            addTargetPackage(captureSigPkg);
            addTargetPackage("com.xiaoji.egggame");
            addTargetPackage("gamehub.org");
            addTargetPackage("gamehub.lite");
            addTargetPackage("app.gamenative");
        }
        GameEntryDetector.Snapshot snap = snapshotForeground();
        if (GameEntryDetector.worthSaving(snap)
                && !snap.strongContrary()) {
            captureSigStreak++;
            if (captureSigStreak >= 2) {
                String name = captureSigName;
                String appId = captureSigAppId;
                captureSigName = "";
                saveEntrySignature(name, appId, snap, "ensino");
                return;
            }
        } else {
            captureSigStreak = 0;
        }
        if (System.currentTimeMillis() >= captureSigUntil) {
            diagTimed("Ensino: assinatura não salva — a tela final era "
                    + snap.pkg + " (" + snap.nodeCount + " nós"
                    + (snap.playVisible ? ", Jogar visível" : "")
                    + "), ainda não era o jogo aberto. Ela será salva "
                    + "na primeira abertura confirmada.");
            captureSigName = "";
            return;
        }
        handler.postDelayed(captureSigPoll, 700L);
    }

    /**
     * Falha: mensagem curta + botão Fechar na própria tela (some
     * sozinha em ~9s). Retorna false se a tela não está aberta, para
     * quem chama mostrar o toast de reserva.
     */
    private boolean showLoadingFailed(String reason) {
        if (!loadingShown && !showLoading()) return false;
        cancelLoadingTimers();
        loadingState = LOADING_FAILED;
        loadingSoftFailed = false;
        String title;
        String sub = "Volte ao M.A.R.K para ensinar.";
        if (reason != null && reason.contains("não estar instalado")) {
            title = "Jogo não instalado no GameHub.";
            sub = "";
        } else if (reason != null && reason.contains("tempo esgotado")) {
            title = "Demorou demais e eu parei.";
        } else if (chainFromShortcut) {
            title = "Não achei o botão Jogar.";
        } else {
            title = "Não abriu sozinho.";
        }
        loadingView.setFailed(title, sub);
        handler.postDelayed(loadingWatchdog, LOADING_WATCHDOG_MS);
        handler.postDelayed(loadingFailedDismiss,
                LOADING_FAILED_DISMISS_MS);
        diagTimed("Tela de carregamento mostrando a falha: " + title);
        return true;
    }

    /** Falha com título/subtítulo próprios (verificação de entrada). */
    private boolean showLoadingFailedCustom(String title, String sub) {
        if (!loadingShown && !showLoading()) return false;
        cancelLoadingTimers();
        loadingState = LOADING_FAILED;
        loadingSoftFailed = false;
        loadingView.setFailed(title, sub);
        handler.postDelayed(loadingWatchdog, LOADING_WATCHDOG_MS);
        handler.postDelayed(loadingFailedDismiss,
                LOADING_FAILED_DISMISS_MS);
        diagTimed("Tela de carregamento mostrando: " + title);
        return true;
    }

    /**
     * Toque longo ou Voltar: cancela a automação pendente e sai.
     * Se a tela por baixo já é o jogo, isso é confirmação manual:
     * salvar a assinatura para a próxima abertura confirmar sozinha.
     */
    private void cancelLoadingByUser() {
        if (!loadingShown || loadingState == LOADING_DISMISSING) return;
        try {
            if (!pendingName.isEmpty()
                    && MODE_AUTO.equals(pendingMode)) {
                GameEntryDetector.Snapshot snap = snapshotForeground();
                if (GameEntryDetector.worthSavingManual(snap)) {
                    saveEntrySignature(pendingName, pendingAppId, snap,
                            "confirmação manual (tirou a tela já no "
                                    + "jogo)");
                } else {
                    diagTimed("Tela tirada na mão, mas por baixo era "
                            + snap.pkg + " (" + snap.nodeCount
                            + " nós); assinatura não salva.");
                }
            }
        } catch (Exception ignored) {
        }
        verifyingEntry = false;
        boolean wasPending = !pendingName.isEmpty()
                && MODE_AUTO.equals(pendingMode);
        diagTimed("Tela de carregamento cancelada pelo usuário"
                + (wasPending
                        ? "; automação pendente cancelada (um toque já "
                                + "feito não tem volta)."
                        : "."));
        hideLoading(250L);
        if (wasPending) {
            Toast.makeText(this, "Abertura cancelada.",
                    Toast.LENGTH_SHORT).show();
            clearAttemptState();
        }
    }

    /** Fade de saída e remoção da janela. */
    private void hideLoading(long fadeMs) {
        if (!loadingShown || loadingState == LOADING_DISMISSING) return;
        loadingState = LOADING_DISMISSING;
        cancelLoadingTimers();
        final LoadingView view = loadingView;
        if (view == null) {
            removeLoadingNow();
            return;
        }
        view.animate().cancel();
        view.animate().alpha(0f).setDuration(fadeMs)
                .withEndAction(new Runnable() {
                    @Override public void run() {
                        if (loadingView == view
                                && loadingState == LOADING_DISMISSING) {
                            removeLoadingNow();
                        }
                    }
                }).start();
    }

    /** Remove já, sem fade (ensinar, serviço desligando). */
    private void removeLoadingNow() {
        verifyingEntry = false;
        cancelLoadingTimers();
        loadingShown = false;
        loadingState = LOADING_NONE;
        loadingForName = "";
        loadingSoftFailed = false;
        passThroughCount = 0;
        WindowManager wm = windowManager();
        if (wm == null || loadingView == null) return;
        try {
            loadingView.stopAnimating();
            loadingView.animate().cancel();
            if (loadingView.getParent() != null) {
                wm.removeView(loadingView);
            }
        } catch (Exception ignored) {
        }
    }

    /**
     * Limpeza externa (pendência apagada, expirou): só tira a tela se
     * ela ainda estava no meio da automação. Em hold/falha ela tem
     * vida própria e sai pelos timers dela.
     */
    private void removeLoadingUnlessHolding() {
        if (loadingShown && loadingState == LOADING_ACTIVE) {
            hideLoading(250L);
        }
    }

    /**
     * Reencaixa a janela no tamanho real atual da tela. Chamado ao
     * reaproveitar a tela e a cada rotação: sem isso, girar para
     * paisagem no meio da abertura deixava um pedaço descoberto.
     */
    private void resizeLoadingToRealScreen() {
        if (!loadingShown || loadingView == null || loadingLp == null) {
            return;
        }
        Point real = realScreenSize();
        if (real.x <= 0 || real.y <= 0) return;
        if (loadingLp.width == real.x && loadingLp.height == real.y) {
            loadingView.requestLayout();
            loadingView.invalidate();
            return;
        }
        loadingLp.width = real.x;
        loadingLp.height = real.y;
        loadingLp.x = 0;
        loadingLp.y = 0;
        WindowManager wm = windowManager();
        if (wm != null) {
            try {
                wm.updateViewLayout(loadingView, loadingLp);
            } catch (Exception ignored) {
            }
        }
        loadingView.requestLayout();
        loadingView.invalidate();
        diagTimed("Tela de carregamento reencaixada para " + real.x
                + "x" + real.y + " (rotação/tamanho real).");
    }

    @Override
    public void onConfigurationChanged(
            android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (loadingShown) {
            // A rotação assenta em instantes; conferir já e de novo
            // logo depois, quando o tamanho real já é o novo.
            resizeLoadingToRealScreen();
            handler.postDelayed(new Runnable() {
                @Override public void run() {
                    resizeLoadingToRealScreen();
                }
            }, 250L);
        }
    }

    /** Liga/desliga a captura de toque da janela, sem tirá-la da tela. */
    private void setLoadingTouchable(boolean touchable) {
        if (!loadingShown || loadingView == null || loadingLp == null) {
            return;
        }
        int flags = loadingLp.flags;
        if (touchable) {
            flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        } else {
            flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        }
        if (flags == loadingLp.flags) return;
        loadingLp.flags = flags;
        WindowManager wm = windowManager();
        if (wm == null) return;
        try {
            wm.updateViewLayout(loadingView, loadingLp);
        } catch (Exception ignored) {
        }
    }

    private void restorePassThrough() {
        if (passThroughCount > 0) passThroughCount--;
        if (passThroughCount == 0) setLoadingTouchable(true);
    }

    // ------------------------------------------------------------ diagnóstico

    private void diagStart() {
        if (diagStarted) return;
        diagStarted = true;
        String when = new SimpleDateFormat("dd/MM HH:mm", Locale.ROOT)
                .format(new Date());
        diagLines.clear();
        diagLines.add("M.A.R.K — diagnóstico da abertura");
        diagLines.add(when + " · jogo: " + pendingName
                + (MODE_TEACH.equals(pendingMode)
                        ? (teachHome ? " · ensinar atalho" : " · ensinar no GameHub")
                        : ""));
        saveDiagnostic();
    }

    /** Linha de diagnóstico com o tempo desde o toque no M.A.R.K. */
    private void diagTimed(String line) {
        long base = attemptStartedAt > 0L ? attemptStartedAt
                : System.currentTimeMillis();
        diag("[" + (System.currentTimeMillis() - base) + "ms] " + line);
    }

    private void diag(String line) {
        diagStart();
        if (!diagLines.isEmpty()
                && diagLines.get(diagLines.size() - 1).equals("- " + line)) {
            return;
        }
        if (diagLines.size() < 90) diagLines.add("- " + line);
        saveDiagnostic();
    }

    private void saveDiagnostic() {
        StringBuilder sb = new StringBuilder();
        for (String line : diagLines) sb.append(line).append('\n');
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putString(KEY_DIAG, sb.toString().trim()).apply();
    }

    // ------------------------------------------------------------ fim

    private void clearAttemptState() {
        verifyingEntry = false;
        pendingName = "";
        pendingAppId = "";
        pendingNormalized = "";
        targetPackages.clear();
        targetPackageOrder.clear();
        deadline = 0L;
        loadedUntil = 0L;
        handler.removeCallbacks(checker);
        clearPending(this);
    }

    private void finishAuto(boolean success, String reason) {
        String name = pendingName;
        String appId = pendingAppId;
        String pkg = targetPackageOrder.isEmpty()
                ? "com.xiaoji.egggame" : targetPackageOrder.get(0);
        diagTimed(success
                ? (chainPlayTaps > 0
                        ? "Automação: atalho abriu o GameHub e o Stark "
                                + "tocou em Jogar (" + chainPlayTaps
                                + " vez(es)). Verificando a entrada."
                        : chainFromShortcut
                                ? "Automação: saiu do GameHub depois do "
                                        + "atalho. Verificando a entrada."
                                : homeTapped
                                        ? "Automação: tocou no atalho da "
                                                + "tela inicial. "
                                                + "Verificando a entrada."
                                        : "Automação: tocou em Jogar. "
                                                + "Verificando a entrada.")
                : "Resultado: não abriu sozinho (" + reason + ").");
        if (!success && name != null && !name.isEmpty()) {
            getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                    .putString(KEY_OFFER_NAME, name)
                    .putString(KEY_OFFER_APP_ID, appId != null ? appId : "")
                    .putString(KEY_OFFER_PKG, pkg)
                    .putLong(KEY_OFFER_AT, System.currentTimeMillis())
                    .apply();
            // A falha aparece na própria tela de carregamento, com
            // botão Fechar; o toast só entra se ela não abriu.
            if (!showLoadingFailed(reason)) {
                String toastText = reason != null
                        && reason.contains("não estar instalado")
                        ? "Jogo não instalado no GameHub."
                        : chainFromShortcut
                                ? "Não achei o botão Jogar no GameHub."
                                : "Não abriu sozinho. Volte ao M.A.R.K "
                                        + "para ensinar.";
                Toast.makeText(this, toastText, Toast.LENGTH_SHORT).show();
            }
        } else if (success) {
            // v18: não presumir sucesso. A tela calma fica e a
            // verificação confirma a entrada (ou tenta Jogar de novo,
            // ou explica o que faltou). A tentativa continua viva
            // até a verificação decidir.
            if (beginEntryVerification()) return;
        }
        clearAttemptState();
    }

    private void finishTeach(boolean reachedPlay) {
        finishTeach(reachedPlay, true);
    }

    /**
     * Encerra o ensino. keep=false (cancelar/timeout) restaura o caminho
     * que existia antes, sem deixar caminho parcial salvo.
     */
    private void finishTeach(boolean reachedPlay, boolean keep) {
        String name = pendingName;
        removeTeachOverlay();
        teachCaptureArmed = false;
        teachWaitingChoice = false;
        teachReplayingTap = false;
        boolean saved = false;
        if (keep && !recording.isEmpty()) {
            saved = saveLearnedSteps();
        } else if (!keep) {
            restoreLearnedSnapshot();
        }
        diag("Ensinar: " + recording.size() + " passo(s) gravado(s)"
                + (teachHome ? " no atalho da tela inicial."
                        : reachedPlay ? ", até o botão Jogar." : ".")
                + (saved ? " Caminho salvo neste aparelho."
                        : keep ? " Nada foi salvo."
                                : " Ensino cancelado/expirado; caminho "
                                        + "anterior restaurado."));
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putString(KEY_TEACH_RESULT,
                        (saved ? "ok:" : "fail:") + name)
                .putLong(KEY_TEACH_RESULT_AT, System.currentTimeMillis())
                .apply();
        if (keep && saved) {
            // Anexar ao save do ensino a assinatura da tela do jogo
            // aberto (sugestão do usuário): ela confirma a entrada
            // nas próximas aberturas automáticas.
            startCaptureSignature(name, pendingAppId);
        }
        Toast.makeText(this, saved
                        ? (teachHome
                                ? "Atalho de \"" + name + "\" aprendido. "
                                        + "Volte ao M.A.R.K e toque no jogo."
                                : "Caminho aprendido de \"" + name
                                        + "\". Volte ao M.A.R.K e toque no jogo.")
                        : "Não gravei o caminho de \"" + name + "\".",
                Toast.LENGTH_LONG).show();
        clearAttemptState();
    }

    /** Cancelar pelo painel: sai sem salvar e sem prender o overlay. */
    private void cancelTeach() {
        String name = pendingName;
        removeTeachOverlay();
        teachCaptureArmed = false;
        teachWaitingChoice = false;
        teachReplayingTap = false;
        restoreLearnedSnapshot();
        diag("Ensinar: cancelado pelo usuário com " + recording.size()
                + " toque(s); caminho anterior restaurado.");
        Toast.makeText(this, "Ensino de \"" + name + "\" cancelado.",
                Toast.LENGTH_SHORT).show();
        clearAttemptState();
    }

    private void restoreLearnedSnapshot() {
        if (!teachSnapshotTaken) return;
        SharedPreferences.Editor editor =
                getSharedPreferences(PREFS, MODE_PRIVATE).edit();
        String keyApp = teachHome
                ? homeLearnedKey(pendingName, pendingAppId)
                : learnedKey(pendingName, pendingAppId);
        String keyName = teachHome
                ? homeLearnedNameKey(pendingName)
                : learnedNameKey(pendingName);
        if (previousLearnedByApp == null || previousLearnedByApp.isEmpty()) {
            editor.remove(keyApp);
        } else {
            editor.putString(keyApp, previousLearnedByApp);
        }
        if (previousLearnedByName == null || previousLearnedByName.isEmpty()) {
            editor.remove(keyName);
        } else {
            editor.putString(keyName, previousLearnedByName);
        }
        if (previousEntryByApp == null || previousEntryByApp.isEmpty()) {
            editor.remove(entryKey(pendingName, pendingAppId));
        } else {
            editor.putString(entryKey(pendingName, pendingAppId),
                    previousEntryByApp);
        }
        if (previousEntryByName == null || previousEntryByName.isEmpty()) {
            editor.remove(entryNameKey(pendingName));
        } else {
            editor.putString(entryNameKey(pendingName),
                    previousEntryByName);
        }
        editor.apply();
    }

    // ------------------------------------------------------------ caminho aprendido

    private void loadLearnedSteps() {
        learnedSteps.clear();
        if (MODE_TEACH.equals(pendingMode)) return;
        loadStepsInto(learnedSteps,
                learnedKey(pendingName, pendingAppId),
                learnedNameKey(pendingName));
    }

    private void loadHomeSteps() {
        homeSteps.clear();
        if (MODE_TEACH.equals(pendingMode)) return;
        loadStepsInto(homeSteps,
                homeLearnedKey(pendingName, pendingAppId),
                homeLearnedNameKey(pendingName));
    }

    private void loadStepsInto(List<LearnedStep> out,
                               String keyApp, String keyName) {
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        String json = prefs.getString(keyApp, "");
        if (json == null || json.isEmpty()) {
            json = prefs.getString(keyName, "");
        }
        if (json == null || json.isEmpty()) return;
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length() && i < MAX_LEARNED_STEPS; i++) {
                JSONObject o = arr.getJSONObject(i);
                LearnedStep step = new LearnedStep();
                step.label = o.optString("label", "");
                step.desc = o.optString("desc", "");
                step.x = (float) o.optDouble("x", -1);
                step.y = (float) o.optDouble("y", -1);
                step.delayMs = o.optLong("delay", 1200L);
                step.play = o.optBoolean("play", false);
                step.absX = (float) o.optDouble("absX", -1);
                step.absY = (float) o.optDouble("absY", -1);
                step.screenW = o.optInt("screenW", 0);
                step.screenH = o.optInt("screenH", 0);
                step.rotation = o.optInt("rotation", 0);
                step.source = o.optString("source", "click");
                step.kind = o.optString("kind", "tap");
                out.add(step);
            }
        } catch (Exception ignored) {
            out.clear();
        }
    }

    private boolean saveLearnedSteps() {
        try {
            JSONArray arr = new JSONArray();
            for (LearnedStep step : recording) {
                JSONObject o = new JSONObject();
                o.put("label", step.label);
                o.put("desc", step.desc);
                o.put("x", step.x);
                o.put("y", step.y);
                o.put("delay", step.delayMs);
                o.put("play", step.play);
                o.put("absX", step.absX);
                o.put("absY", step.absY);
                o.put("screenW", step.screenW);
                o.put("screenH", step.screenH);
                o.put("rotation", step.rotation);
                o.put("source", step.source);
                o.put("kind", step.kind);
                arr.put(o);
            }
            String json = arr.toString();
            String keyApp = teachHome
                    ? homeLearnedKey(pendingName, pendingAppId)
                    : learnedKey(pendingName, pendingAppId);
            String keyName = teachHome
                    ? homeLearnedNameKey(pendingName)
                    : learnedNameKey(pendingName);
            getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                    .putString(keyApp, json)
                    .putString(keyName, json)
                    .apply();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Grava um toque do usuário no modo ensinar (launcher ou GameHub). */
    private void recordClick(AccessibilityEvent event) {
        if (System.currentTimeMillis() > deadline) {
            finishTeach(false, false);
            return;
        }
        diagStart();
        showTeachToast();
        AccessibilityNodeInfo source = null;
        try {
            source = event.getSource();
            String label = textOf(event.getText() != null
                    && !event.getText().isEmpty()
                    ? event.getText().get(0) : null);
            String desc = textOf(event.getContentDescription());
            Rect bounds = new Rect();
            if (source != null) {
                if (label.isEmpty()) label = textOf(source.getText());
                if (desc.isEmpty()) desc = textOf(source.getContentDescription());
                source.getBoundsInScreen(bounds);
                // Sobe para o ancestral clicável: é ele que será tocado depois.
                AccessibilityNodeInfo current = source;
                for (int depth = 0; depth < 6 && current != null; depth++) {
                    if (current.isClickable()) {
                        Rect b = new Rect();
                        current.getBoundsInScreen(b);
                        if (b.width() > 0 && b.height() > 0) bounds = b;
                        if (label.isEmpty()) label = textOf(current.getText());
                        if (desc.isEmpty()) {
                            desc = textOf(current.getContentDescription());
                        }
                        break;
                    }
                    AccessibilityNodeInfo parent = current.getParent();
                    if (current != source) recycle(current);
                    current = parent;
                }
                if (current != null && current != source) recycle(current);
            }
            Point real = realScreenSize();
            float x = bounds.width() > 0 && real.x > 0
                    ? bounds.centerX() / (float) real.x : -1f;
            float y = bounds.height() > 0 && real.y > 0
                    ? bounds.centerY() / (float) real.y : -1f;
            long now = System.currentTimeMillis();
            String signature = normalize(label) + "|" + normalize(desc)
                    + "|" + Math.round(x * 20) + "|" + Math.round(y * 20);
            if (signature.equals(lastRecordedSignature)
                    && now - lastRecordedAt < 900L) {
                return; // mesmo toque repetido pelo sistema
            }
            LearnedStep step = new LearnedStep();
            step.label = label.trim();
            step.desc = desc.trim();
            step.x = x;
            step.y = y;
            step.delayMs = lastRecordedAt == 0L ? 600L
                    : Math.max(500L, Math.min(800L, now - lastRecordedAt));
            step.play = isPlayLabel(normalize(step.label))
                    || isPlayLabel(normalize(step.desc));
            step.absX = bounds.width() > 0 ? bounds.centerX() : -1f;
            step.absY = bounds.height() > 0 ? bounds.centerY() : -1f;
            step.screenW = real.x;
            step.screenH = real.y;
            step.rotation = currentRotation();
            step.source = "click";
            recording.add(step);
            saveLearnedSteps(); // grava na hora, não só no fim
            lastRecordedAt = now;
            lastRecordedSignature = signature;
            diag("Ensinar: toque " + recording.size() + " gravado"
                    + (step.label.isEmpty() && step.desc.isEmpty()
                            ? " (sem texto, pela posição)."
                            : " em \"" + firstNonEmpty(step.label, step.desc)
                                    + "\"."));
            if (step.play || recording.size() >= MAX_LEARNED_STEPS) {
                finishTeach(step.play);
            }
        } catch (Exception ignored) {
        } finally {
            recycle(source);
        }
    }


    // ------------------------------------------------------------ ensinar por overlay

    /**
     * Ensino principal: painel flutuante + camada transparente que
     * captura o toque do usuário, grava a posição na hora, remove a
     * camada e reproduz o mesmo toque para o launcher/GameHub receber o
     * clique. Não depende de a tela emitir cliques acessíveis.
     */
    private void teachTick() {
        // Janela certa presente (o overlay pode ser a janela ativa, então
        // não dá para confiar só em getRootInActiveWindow).
        AccessibilityNodeInfo root = teachRoot();
        boolean visible = root != null;
        recycle(root);
        String where = teachHome ? "na tela inicial" : "no GameHub";
        if (visible) {
            if (!teachOverlayShown) {
                showTeachOverlay();
                diag("Ensinar: painel de captura aberto " + where
                        + " (passo " + (recording.size() + 1) + ").");
            }
            updateTeachPanel();
        } else if (teachOverlayShown && !teachReplayingTap) {
            // Saiu da janela certa: esconde o painel para nunca ficar
            // preso sobre outro app. Ao voltar, reaparece no mesmo passo.
            hideTeachOverlayViews();
            diag("Ensinar: saiu " + where + "; painel escondido.");
        }
    }

    /** Raiz da janela do ensino: launcher (atalho) ou GameHub. */
    private AccessibilityNodeInfo teachRoot() {
        return teachHome ? launcherRoot() : targetRoot();
    }

    private WindowManager windowManager() {
        if (windowManager == null) {
            windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        }
        return windowManager;
    }

    private int dp(int value) {
        return Math.round(value
                * getResources().getDisplayMetrics().density);
    }

    private void showTeachOverlay() {
        if (teachOverlayShown) return;
        WindowManager wm = windowManager();
        if (wm == null) return;
        try {
            if (teachCaptureView == null) buildTeachViews();
            // Tela cheia com origem (0,0): o rawX/rawY capturado é a
            // coordenada exata da tela que o gesto de repetição usa,
            // sem deslocamento de barra de status/navegação.
            WindowManager.LayoutParams captureLp =
                    new WindowManager.LayoutParams(
                            WindowManager.LayoutParams.MATCH_PARENT,
                            WindowManager.LayoutParams.MATCH_PARENT,
                            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                                    | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                                    | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                            PixelFormat.TRANSLUCENT);
            captureLp.gravity = Gravity.TOP | Gravity.START;
            captureLp.x = 0;
            captureLp.y = 0;
            wm.addView(teachCaptureView, captureLp);

            WindowManager.LayoutParams panelLp =
                    new WindowManager.LayoutParams(
                            WindowManager.LayoutParams.WRAP_CONTENT,
                            WindowManager.LayoutParams.WRAP_CONTENT,
                            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                                    | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                                    | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                            PixelFormat.TRANSLUCENT);
            panelLp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            panelLp.y = dp(18);
            wm.addView(teachPanelView, panelLp);
            teachOverlayShown = true;
            teachCaptureArmed = !teachWaitingChoice && !teachReplayingTap;
            teachCaptureView.setVisibility(teachCaptureArmed
                    ? View.VISIBLE : View.GONE);
            updateTeachPanel();
        } catch (Exception e) {
            diag("Ensinar: não conseguiu abrir o painel de captura ("
                    + e.getClass().getSimpleName()
                    + "); usando gravação por cliques como reserva.");
            hideTeachOverlayViews();
        }
    }

    private void buildTeachViews() {
        teachCaptureView = new View(this);
        teachCaptureView.setBackgroundColor(Color.argb(18, 0, 0, 0));
        teachCaptureView.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View view, MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_UP
                        && teachCaptureArmed) {
                    captureTeachTap(event.getRawX(), event.getRawY());
                }
                return true;
            }
        });

        teachPanelView = new LinearLayout(this);
        teachPanelView.setOrientation(LinearLayout.VERTICAL);
        teachPanelView.setGravity(Gravity.CENTER_HORIZONTAL);
        teachPanelView.setPadding(dp(14), dp(10), dp(14), dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.argb(235, 24, 25, 30));
        bg.setCornerRadius(dp(16));
        bg.setStroke(dp(1), Color.argb(160, 255, 255, 255));
        teachPanelView.setBackground(bg);

        teachPanelText = new TextView(this);
        teachPanelText.setTextColor(Color.WHITE);
        teachPanelText.setTextSize(15f);
        teachPanelText.setMaxWidth(dp(340));
        teachPanelText.setGravity(Gravity.CENTER);
        teachPanelView.addView(teachPanelText,
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams buttonsLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        buttonsLp.topMargin = dp(8);
        teachPanelView.addView(buttons, buttonsLp);

        teachPageButton = teachButton("Virar página",
                new View.OnClickListener() {
                    @Override public void onClick(View view) {
                        teachSwipeStep("swipe_left");
                    }
                });
        buttons.addView(teachPageButton);

        teachDrawerButton = teachButton("Gaveta",
                new View.OnClickListener() {
                    @Override public void onClick(View view) {
                        teachSwipeStep("swipe_up");
                    }
                });
        buttons.addView(teachDrawerButton);

        teachMoreButton = teachButton("Mais um toque",
                new View.OnClickListener() {
                    @Override public void onClick(View view) {
                        teachWaitingChoice = false;
                        armTeachCapture();
                    }
                });
        buttons.addView(teachMoreButton);

        teachDoneButton = teachButton("Pronto",
                new View.OnClickListener() {
                    @Override public void onClick(View view) {
                        boolean play = !recording.isEmpty()
                                && recording.get(recording.size() - 1).play;
                        finishTeach(play || recording.size() >= 2, true);
                    }
                });
        buttons.addView(teachDoneButton);

        Button cancel = teachButton("Cancelar",
                new View.OnClickListener() {
                    @Override public void onClick(View view) {
                        cancelTeach();
                    }
                });
        buttons.addView(cancel);
    }

    private Button teachButton(String label, View.OnClickListener listener) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextColor(Color.WHITE);
        button.setTextSize(13f);
        button.setAllCaps(false);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.argb(255, 52, 54, 62));
        bg.setCornerRadius(dp(12));
        button.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(8);
        button.setLayoutParams(lp);
        button.setOnClickListener(listener);
        return button;
    }

    private void updateTeachPanel() {
        if (teachPanelText == null) return;
        String text;
        if (!teachPanelOverride.isEmpty()) {
            text = teachPanelOverride;
        } else if (teachReplayingTap) {
            text = "Gravado. Repetindo o toque…";
        } else if (teachWaitingChoice) {
            text = teachHome
                    ? "Se abriu uma pasta, toque em Mais um toque e depois "
                            + "no jogo. Se o jogo abriu, toque em Pronto."
                    : "Se o jogo abriu, toque em Pronto. "
                            + "Se falta um toque, toque em Mais um toque.";
        } else if (teachHome && recording.isEmpty()) {
            text = "Ensinar atalho: toque no atalho de \"" + pendingName
                    + "\". Se ele está em outra página, use Virar página "
                    + "ou Gaveta antes.";
        } else if (teachHome) {
            text = "Agora toque no jogo";
        } else if (recording.isEmpty()) {
            text = "Ensinar: toque no jogo";
        } else if (recording.size() == 1) {
            text = "Agora toque em Jogar";
        } else {
            text = "Toque no próximo passo";
        }
        teachPanelText.setText(text);
        if (teachMoreButton != null) {
            teachMoreButton.setVisibility(teachWaitingChoice
                    ? View.VISIBLE : View.GONE);
        }
        if (teachDoneButton != null) {
            teachDoneButton.setVisibility(!recording.isEmpty()
                    && !teachReplayingTap ? View.VISIBLE : View.GONE);
        }
        boolean showNav = teachHome && !teachReplayingTap
                && recording.size() < MAX_LEARNED_STEPS;
        if (teachPageButton != null) {
            teachPageButton.setVisibility(showNav
                    ? View.VISIBLE : View.GONE);
        }
        if (teachDrawerButton != null) {
            teachDrawerButton.setVisibility(showNav
                    ? View.VISIBLE : View.GONE);
        }
        if (teachCaptureView != null) {
            teachCaptureView.setVisibility(teachCaptureArmed
                    ? View.VISIBLE : View.GONE);
        }
    }

    /**
     * Ensino do atalho: virar a página / abrir a gaveta também é um passo
     * gravado, para a repetição chegar na mesma página do atalho.
     */
    private void teachSwipeStep(final String kind) {
        if (!teachHome || teachReplayingTap
                || recording.size() >= MAX_LEARNED_STEPS) return;
        teachPanelOverride = "";
        teachWaitingChoice = false;
        teachCaptureArmed = false;
        teachReplayingTap = true;
        if (teachCaptureView != null) {
            teachCaptureView.setVisibility(View.GONE);
        }
        if (teachPanelView != null) {
            teachPanelView.setVisibility(View.GONE);
        }
        Point real = realScreenSize();
        long now = System.currentTimeMillis();
        LearnedStep step = new LearnedStep();
        step.kind = kind;
        step.source = "overlay";
        step.screenW = real.x;
        step.screenH = real.y;
        step.rotation = currentRotation();
        step.delayMs = lastRecordedAt == 0L ? 600L
                : Math.max(500L, Math.min(800L, now - lastRecordedAt));
        recording.add(step);
        lastRecordedAt = now;
        saveLearnedSteps();
        diag("Ensinar atalho: passo " + recording.size() + " gravado ("
                + ("swipe_left".equals(kind) ? "virar página" : "abrir gaveta")
                + ").");
        teachSignatureBefore = currentTeachSignature();
        teachWaitPolls = 0;
        teachGestureCancelled = false;
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                boolean sent = performSwipeKind(kind);
                diagTimed("Ensinar atalho: gesto reproduzido"
                        + (sent ? "." : " (o sistema recusou)."));
                if (!sent) teachGestureCancelled = true;
                handler.postDelayed(new Runnable() {
                    @Override public void run() { teachAfterReplay(); }
                }, 350L);
            }
        }, 120L);
    }

    private boolean performSwipeKind(String kind) {
        Point real = realScreenSize();
        if (real.x <= 0 || real.y <= 0) return false;
        if ("swipe_left".equals(kind)) {
            float y = real.y * 0.55f;
            return gesture(real.x * 0.82f, y, real.x * 0.18f, y, 340L);
        }
        if ("swipe_up".equals(kind)) {
            float x = real.x * 0.5f;
            return gesture(x, real.y * 0.85f, x, real.y * 0.35f, 340L);
        }
        return false;
    }

    private void armTeachCapture() {
        teachCaptureArmed = true;
        if (!teachOverlayShown) showTeachOverlay();
        updateTeachPanel();
        diag("Ensinar: aguardando o toque " + (recording.size() + 1)
                + " do usuário.");
    }

    private void hideTeachOverlayViews() {
        WindowManager wm = windowManager();
        if (wm != null) {
            try {
                if (teachCaptureView != null
                        && teachCaptureView.getParent() != null) {
                    wm.removeView(teachCaptureView);
                }
            } catch (Exception ignored) {
            }
            try {
                if (teachPanelView != null
                        && teachPanelView.getParent() != null) {
                    wm.removeView(teachPanelView);
                }
            } catch (Exception ignored) {
            }
        }
        teachOverlayShown = false;
    }

    private void removeTeachOverlay() {
        hideTeachOverlayViews();
        teachCaptureArmed = false;
    }

    /** Captura um toque, grava na hora e reproduz para a tela de baixo. */
    private void captureTeachTap(final float rawX, final float rawY) {
        teachPanelOverride = "";
        teachCaptureArmed = false;
        teachReplayingTap = true;
        if (teachCaptureView != null) {
            teachCaptureView.setVisibility(View.GONE);
        }
        // Painel escondido durante a reprodução: o toque reproduzido
        // nunca pode bater num botão do painel.
        if (teachPanelView != null) {
            teachPanelView.setVisibility(View.GONE);
        }
        updateTeachPanel();

        Point real = realScreenSize();
        String[] nodeLabel = labelAtPoint(rawX, rawY);
        long now = System.currentTimeMillis();
        LearnedStep step = new LearnedStep();
        step.label = nodeLabel[0];
        step.desc = nodeLabel[1];
        step.absX = rawX;
        step.absY = rawY;
        step.screenW = real.x;
        step.screenH = real.y;
        step.rotation = currentRotation();
        step.x = real.x > 0 ? rawX / (float) real.x : -1f;
        step.y = real.y > 0 ? rawY / (float) real.y : -1f;
        step.delayMs = lastRecordedAt == 0L ? 600L
                : Math.max(500L, Math.min(800L, now - lastRecordedAt));
        step.play = isPlayLabel(normalize(step.label))
                || isPlayLabel(normalize(step.desc));
        step.source = "overlay";
        recording.add(step);
        lastRecordedAt = now;
        saveLearnedSteps(); // cada passo gravado imediatamente
        diag("Ensinar: toque " + recording.size() + " capturado em ("
                + Math.round(rawX) + "," + Math.round(rawY) + ") numa tela "
                + real.x + "x" + real.y
                + (step.label.isEmpty() && step.desc.isEmpty()
                        ? ", sem texto sob o toque."
                        : ", sobre \"" + firstNonEmpty(step.label, step.desc)
                                + "\".")
                + " Passo salvo na hora.");

        teachSignatureBefore = currentTeachSignature();
        teachWaitPolls = 0;
        teachGestureCancelled = false;
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                boolean sent = gestureTap(rawX, rawY, "ensino");
                diagTimed("Ensinar: toque reproduzido " + (teachHome
                        ? "na tela inicial" : "para o GameHub")
                        + (sent ? "." : " (o sistema recusou o gesto)."));
                if (!sent) teachGestureCancelled = true;
                handler.postDelayed(new Runnable() {
                    @Override public void run() { teachAfterReplay(); }
                }, 250L);
            }
        }, 120L);
    }

    /**
     * Depois do toque reproduzido no ensino: avança assim que a tela
     * mudar ou em ~800ms. Se nada mudar, o toque não abriu nada — avisa
     * no painel na hora e pede para tocar de novo, em vez de dizer que
     * aprendeu um caminho que não funciona.
     */
    private void teachAfterReplay() {
        if (!MODE_TEACH.equals(pendingMode) || pendingName.isEmpty()) return;
        AccessibilityNodeInfo root = teachRoot();
        boolean leftWindow = root == null;
        recycle(root);
        String signature = leftWindow ? "" : currentTeachSignature();
        boolean changed = !leftWindow && !signature.isEmpty()
                && !signature.equals(teachSignatureBefore);
        int maxPolls = teachHome ? 9 : 4;
        if (!changed && !teachGestureCancelled && teachWaitPolls < maxPolls) {
            // Transição de janela / jogo carregando: confirma antes de
            // concluir que abriu ou que o toque não fez nada.
            teachWaitPolls++;
            handler.postDelayed(new Runnable() {
                @Override public void run() { teachAfterReplay(); }
            }, 200L);
            return;
        }
        if (leftWindow && !teachGestureCancelled) {
            teachReplayingTap = false;
            diagTimed("Ensinar: o toque abriu o jogo; caminho aprendido "
                    + "com " + recording.size() + " passo(s).");
            finishTeach(true, true);
            return;
        }
        teachReplayingTap = false;
        if (teachPanelView != null) {
            teachPanelView.setVisibility(View.VISIBLE);
        }
        if (!changed) {
            // Toque/gesto não abriu nada: descarta e pede de novo.
            LearnedStep removed = recording.isEmpty() ? null
                    : recording.remove(recording.size() - 1);
            if (recording.isEmpty()) {
                String keyApp = teachHome
                        ? homeLearnedKey(pendingName, pendingAppId)
                        : learnedKey(pendingName, pendingAppId);
                String keyName = teachHome
                        ? homeLearnedNameKey(pendingName)
                        : learnedNameKey(pendingName);
                getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                        .remove(keyApp).remove(keyName).apply();
            } else {
                saveLearnedSteps();
            }
            lastRecordedAt = 0L;
            boolean wasSwipe = removed != null
                    && !"tap".equals(removed.kind);
            teachPanelOverride = wasSwipe
                    ? "A tela não mudou. Tente virar a página de novo "
                            + "ou toque no atalho."
                    : teachHome
                            ? "Esse toque não abriu nada. Toque de novo "
                                    + "no atalho do jogo."
                            : recording.isEmpty()
                                    ? "Esse toque não abriu nada. Toque de novo no jogo."
                                    : "Esse toque não abriu nada. Toque de novo em Jogar.";
            diagTimed("Ensinar: o passo reproduzido não mudou a tela; "
                    + "passo descartado e pedido de novo.");
            teachWaitingChoice = false;
            if (!teachOverlayShown) showTeachOverlay();
            armTeachCapture();
            return;
        }
        teachPanelOverride = "";
        diagTimed("Ensinar: tela mudou depois do passo "
                + recording.size() + ".");
        if (recording.size() >= MAX_LEARNED_STEPS) {
            finishTeach(recording.get(recording.size() - 1).play, true);
            return;
        }
        LearnedStep last = recording.get(recording.size() - 1);
        if (teachHome || recording.size() == 1
                || !"tap".equals(last.kind)) {
            // Atalho: continua capturando (pasta -> jogo). GameHub:
            // segundo toque é o Jogar. Gesto: próximo é o toque.
            if (!teachOverlayShown) showTeachOverlay();
            armTeachCapture();
        } else {
            teachWaitingChoice = true;
            teachCaptureArmed = false;
            if (!teachOverlayShown) showTeachOverlay();
            updateTeachPanel();
        }
    }

    /** Raiz da janela do GameHub, mesmo com o overlay por cima. */
    private AccessibilityNodeInfo targetRoot() {
        return rootForPackages(targetPackages);
    }

    /** Raiz da janela do launcher (tela inicial). */
    private AccessibilityNodeInfo launcherRoot() {
        try {
            List<android.view.accessibility.AccessibilityWindowInfo> windows =
                    getWindows();
            if (windows != null) {
                for (android.view.accessibility.AccessibilityWindowInfo window
                        : windows) {
                    if (window.getType()
                            != android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION) {
                        continue;
                    }
                    AccessibilityNodeInfo root = window.getRoot();
                    if (root == null) continue;
                    CharSequence pkg = root.getPackageName();
                    if (pkg != null && isLauncherPackage(pkg.toString())) {
                        return root;
                    }
                    recycle(root);
                }
            }
        } catch (Exception ignored) {
        }
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root != null) {
            CharSequence pkg = root.getPackageName();
            if (pkg == null || !isLauncherPackage(pkg.toString())) {
                recycle(root);
                return null;
            }
        }
        return root;
    }

    private AccessibilityNodeInfo rootForPackages(Set<String> packages) {
        try {
            List<android.view.accessibility.AccessibilityWindowInfo> windows =
                    getWindows();
            if (windows != null) {
                for (android.view.accessibility.AccessibilityWindowInfo window
                        : windows) {
                    if (window.getType()
                            != android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION) {
                        continue;
                    }
                    AccessibilityNodeInfo root = window.getRoot();
                    if (root == null) continue;
                    CharSequence pkg = root.getPackageName();
                    if (pkg != null && packages.contains(pkg.toString())) {
                        return root;
                    }
                    recycle(root);
                }
            }
        } catch (Exception ignored) {
        }
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root != null) {
            CharSequence pkg = root.getPackageName();
            if (pkg == null || !packages.contains(pkg.toString())) {
                recycle(root);
                return null;
            }
        }
        return root;
    }

    /** Pacote do launcher padrão do aparelho, se der para resolver. */
    private String defaultHomePackage() {
        long now = System.currentTimeMillis();
        if (cachedDefaultHomePkg != null
                && now - cachedDefaultHomeAt < 30000L) {
            return cachedDefaultHomePkg;
        }
        return defaultHomePackageFresh();
    }

    /**
     * Launcher padrão resolvido agora, sem cache: a troca para o modo
     * console (ou a saída dele) precisa valer na hora, sem esperar o
     * cache de 30s vencer.
     */
    private String defaultHomePackageFresh() {
        String resolved = "";
        try {
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_HOME);
            android.content.pm.ResolveInfo info = getPackageManager()
                    .resolveActivity(intent,
                            android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
            if (info != null && info.activityInfo != null) {
                resolved = info.activityInfo.packageName;
            }
        } catch (Exception ignored) {
        }
        cachedDefaultHomePkg = resolved;
        cachedDefaultHomeAt = System.currentTimeMillis();
        return resolved;
    }

    private boolean isLauncherPackage(String pkg) {
        if (pkg == null || pkg.isEmpty()
                || pkg.equals(getPackageName())
                || targetPackages.contains(pkg)) return false;
        if (pkg.equals(defaultHomePackage())) return true;
        String[] known = {
                "com.sec.android.app.launcher",
                "com.google.android.apps.nexuslauncher",
                "com.android.launcher3", "com.android.launcher",
                "com.miui.home", "com.huawei.android.launcher",
                "com.oppo.launcher", "com.oneplus.launcher",
                "com.motorola.launcher3", "org.lineageos.trebuchet",
                "com.teslacoilsw.launcher", "com.microsoft.launcher",
                "com.sonymobile.home", "com.lge.launcher3",
                "com.asus.launcher", "com.vivo.launcher",
                "com.realme.launcher", "com.transsion.hilauncher",
                "com.nothing.launcher", "com.hihonor.android.launcher"
        };
        for (String knownPkg : known) {
            if (knownPkg.equals(pkg)) return true;
        }
        String lower = pkg.toLowerCase(Locale.ROOT);
        return lower.contains(".launcher") || lower.endsWith(".home");
    }

    private String currentTeachSignature() {
        AccessibilityNodeInfo root = teachRoot();
        if (root == null) return "";
        try {
            return signatureOfRoot(root);
        } finally {
            recycle(root);
        }
    }

    /** Assinatura leve: visita no máximo ~300 nós. */
    private String signatureOfRoot(AccessibilityNodeInfo root) {
        int hash = 0;
        int visited = 0;
        ArrayDeque<AccessibilityNodeInfo> queue =
                new ArrayDeque<AccessibilityNodeInfo>();
        queue.add(AccessibilityNodeInfo.obtain(root));
        while (!queue.isEmpty() && visited < 300) {
            AccessibilityNodeInfo node = queue.poll();
            if (node == null) continue;
            visited++;
            String label = normalize(textOf(node.getText()) + " "
                    + textOf(node.getContentDescription()));
            if (!label.isEmpty()) hash = hash * 31 + label.hashCode();
            int count = node.getChildCount();
            for (int i = 0; i < count; i++) {
                AccessibilityNodeInfo child = node.getChild(i);
                if (child != null) queue.add(child);
            }
            recycle(node);
        }
        while (!queue.isEmpty()) recycle(queue.poll());
        return hash + ":" + visited;
    }

    /** Texto/descrição do menor nó sob o ponto, se houver. */
    private String[] labelAtPoint(float x, float y) {
        String[] out = new String[]{"", ""};
        AccessibilityNodeInfo root = teachRoot();
        if (root == null) return out;
        List<AccessibilityNodeInfo> nodes = collect(root);
        try {
            long bestArea = Long.MAX_VALUE;
            for (AccessibilityNodeInfo node : nodes) {
                if (!node.isVisibleToUser()) continue;
                Rect bounds = new Rect();
                node.getBoundsInScreen(bounds);
                if (!bounds.contains(Math.round(x), Math.round(y))) continue;
                String label = textOf(node.getText()).trim();
                String desc = textOf(node.getContentDescription()).trim();
                if (label.isEmpty() && desc.isEmpty()) continue;
                long area = (long) bounds.width() * bounds.height();
                if (area > 0 && area < bestArea) {
                    bestArea = area;
                    out[0] = label;
                    out[1] = desc;
                }
            }
        } finally {
            for (AccessibilityNodeInfo node : nodes) recycle(node);
            recycle(root);
        }
        return out;
    }

    private Point realScreenSize() {
        Point size = new Point();
        try {
            Display display = windowManager().getDefaultDisplay();
            if (display != null) display.getRealSize(size);
        } catch (Exception ignored) {
        }
        if (size.x <= 0 || size.y <= 0) {
            DisplayMetrics dm = getResources().getDisplayMetrics();
            size.set(dm.widthPixels, dm.heightPixels);
        }
        return size;
    }

    private int currentRotation() {
        try {
            Display display = windowManager().getDefaultDisplay();
            if (display != null) return display.getRotation();
        } catch (Exception ignored) {
        }
        return Surface.ROTATION_0;
    }

    /**
     * Converte o ponto aprendido para a tela atual: coordenada absoluta
     * se as dimensões forem as mesmas; senão posição normalizada com
     * transformação de rotação (ensinar deitado, repetir em pé, etc.).
     */
    private float[] transformStepPoint(LearnedStep step) {
        Point real = realScreenSize();
        if (step.absX >= 0f && step.absY >= 0f
                && step.screenW == real.x && step.screenH == real.y) {
            return new float[]{step.absX, step.absY};
        }
        if (step.x < 0f || step.y < 0f) return null;
        float[] canonical = toCanonical(step.x, step.y, step.rotation);
        float[] current = fromCanonical(canonical[0], canonical[1],
                currentRotation());
        return new float[]{current[0] * real.x, current[1] * real.y};
    }

    private float[] toCanonical(float x, float y, int rotation) {
        switch (rotation) {
            case Surface.ROTATION_90: return new float[]{y, 1f - x};
            case Surface.ROTATION_180: return new float[]{1f - x, 1f - y};
            case Surface.ROTATION_270: return new float[]{1f - y, x};
            default: return new float[]{x, y};
        }
    }

    private float[] fromCanonical(float x, float y, int rotation) {
        switch (rotation) {
            case Surface.ROTATION_90: return new float[]{1f - y, x};
            case Surface.ROTATION_180: return new float[]{1f - x, 1f - y};
            case Surface.ROTATION_270: return new float[]{y, 1f - x};
            default: return new float[]{x, y};
        }
    }

    // ------------------------------------------------------------ automação

    private void checkNow() {
        if (checking) return;
        loadPending();
        if (pendingName.isEmpty()) return;
        if (System.currentTimeMillis() > deadline) {
            if (MODE_TEACH.equals(pendingMode)) finishTeach(false, false);
            else finishAuto(false, "tempo esgotado");
            return;
        }
        if (MODE_TEACH.equals(pendingMode)) {
            diagStart();
            teachTick();
            scheduleCheck(300L);
            return;
        }
        if (verifyingEntry) {
            // Quem manda agora é a verificação de entrada.
            handler.removeCallbacks(loadingHoldPoll);
            handler.postDelayed(loadingHoldPoll, 200L);
            return;
        }
        checking = true;
        try {
            diagStart();
            // Tela de carregamento durante toda a abertura, inclusive
            // depois do toque em Jogar (ela só sai no hold/falha).
            showLoading();
            AccessibilityNodeInfo root = foregroundRoot();
            String fgPkg = "";
            if (root != null) {
                CharSequence cs = root.getPackageName();
                fgPkg = cs != null ? cs.toString() : "";
            }
            if (!fgPkg.isEmpty() && !fgPkg.equals(lastForegroundPkg)) {
                lastForegroundPkg = fgPkg;
                diagTimed("Primeiro plano: " + fgPkg + " (rota "
                        + (route == ROUTE_HOME ? "atalho" : "GameHub")
                        + ").");
            }
            try {
                if (route == ROUTE_HOME) {
                    stepHome(root, fgPkg);
                } else if (root != null
                        && targetPackages.contains(fgPkg)) {
                    step(root);
                } else if (chainFromShortcut
                        && !fgPkg.isEmpty()
                        && !isLauncherPackage(fgPkg)
                        && !fgPkg.equals(getPackageName())
                        && !fgPkg.equals("com.android.systemui")) {
                    // Saiu do GameHub: jogo carregando, não interferir.
                    diagTimed("Primeiro plano fora do GameHub ("
                            + fgPkg + "); jogo abrindo/carregando.");
                    finishAuto(true, "");
                } else if (chainFromShortcut
                        && chainGameHubFirstSeenAt > 0L
                        && chainPlayTaps == 0
                        && System.currentTimeMillis()
                                - chainGameHubFirstSeenAt
                                > CHAIN_PLAY_WAIT_MS) {
                    finishAuto(false, "botão Jogar não apareceu no "
                            + "GameHub em "
                            + (CHAIN_PLAY_WAIT_MS / 1000) + "s");
                } else {
                    scheduleCheck(CHECK_EVERY_MS);
                }
            } finally {
                recycle(root);
            }
        } catch (Exception ignored) {
            scheduleCheck(CHECK_EVERY_MS);
        } finally {
            checking = false;
        }
    }

    /**
     * Raiz da janela de aplicativo em primeiro plano, ignorando a tela de carregamento
     * flutuante do próprio Stark e a interface do sistema.
     */
    private AccessibilityNodeInfo foregroundRoot() {
        try {
            List<android.view.accessibility.AccessibilityWindowInfo> windows =
                    getWindows();
            AccessibilityNodeInfo fallback = null;
            if (windows != null) {
                for (android.view.accessibility.AccessibilityWindowInfo window
                        : windows) {
                    if (window.getType()
                            != android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION) {
                        continue;
                    }
                    AccessibilityNodeInfo root = window.getRoot();
                    if (root == null) continue;
                    CharSequence cs = root.getPackageName();
                    String pkg = cs != null ? cs.toString() : "";
                    if (pkg.equals(getPackageName())
                            || pkg.equals("com.android.systemui")) {
                        recycle(root);
                        continue;
                    }
                    if (window.isActive() || window.isFocused()) {
                        recycle(fallback);
                        return root;
                    }
                    if (fallback == null) fallback = root;
                    else recycle(root);
                }
            }
            if (fallback != null) return fallback;
        } catch (Exception ignored) {
        }
        return getRootInActiveWindow();
    }

    // ------------------------------------------------ rota do atalho

    /**
     * Rota principal: ir à tela inicial e tocar no atalho que o GameHub
     * criou para o jogo. O atalho abre o GameHub (geralmente na tela do
     * jogo) e a cadeia continua até tocar em Jogar lá dentro (v11).
     * Teto curto (~8s) no atalho; se não achar, cai para a reserva.
     */
    private void stepHome(AccessibilityNodeInfo root, String fgPkg) {
        long now = System.currentTimeMillis();
        if (!homeActionSent
                && getPackageName().equals(defaultHomePackageFresh())) {
            // Modo console (v17): o M.A.R.K é a tela inicial, então o
            // atalho do GameHub não está na grade dele. Pular a rota
            // do atalho na hora — sem ir para a "tela inicial" (a
            // própria grade), sem procurar/tocar em nada nela e sem
            // esperar o teto da rota — e abrir por dentro do GameHub.
            diagTimed("M.A.R.K é a tela inicial (modo console): "
                    + "atalho do GameHub não fica na grade dele.");
            fallbackToGameHub("modo console: sem atalho na grade "
                    + "do M.A.R.K");
            return;
        }
        if (!homeActionSent) {
            homeActionSent = true;
            routeStartedAt = now;
            diagTimed("Rota do atalho: indo para a tela inicial.");
            boolean ok = false;
            try {
                ok = performGlobalAction(GLOBAL_ACTION_HOME);
            } catch (Exception ignored) {
            }
            diagTimed(ok ? "Tela inicial chamada."
                    : "O sistema recusou ir para a tela inicial.");
            if (!ok) {
                fallbackToGameHub("não conseguiu ir para a tela inicial");
                return;
            }
            scheduleCheck(200L);
            return;
        }

        boolean onLauncher = root != null && isLauncherPackage(fgPkg);
        if (homeTapped && !onLauncher
                && !fgPkg.isEmpty()
                && !fgPkg.equals(getPackageName())
                && !fgPkg.equals("com.android.systemui")
                && now - homeTappedAt > 250L) {
            if (targetPackages.contains(fgPkg)) {
                // Atalho abriu o GameHub: continuar até tocar em Jogar.
                enterGameHubChain(fgPkg);
                scheduleCheck(150L);
            } else {
                diagTimed("Saiu da tela inicial para " + fgPkg
                        + " depois do toque no atalho; jogo abrindo.");
                finishAuto(true, "");
            }
            return;
        }
        if (!onLauncher) {
            if (now - routeStartedAt > HOME_ROUTE_TIMEOUT_MS) {
                fallbackToGameHub("tela inicial não apareceu");
            } else {
                scheduleCheck(250L);
            }
            return;
        }
        if (homeFirstSeenAt == 0L) {
            homeFirstSeenAt = now;
            diagTimed("Tela inicial em primeiro plano (" + fgPkg
                    + "). Procurando o atalho de \"" + pendingName + "\".");
        }

        List<AccessibilityNodeInfo> nodes = collect(root);
        try {
            // Atalho já tocado: espera sair do launcher; se abriu uma
            // pasta, procura o jogo dentro dela; se nada mudou, tenta
            // de novo uma vez e depois cai para a reserva.
            if (homeTapped) {
                long waited = now - homeTappedAt;
                String signature = signatureOf(nodes);
                boolean changed = !signature.equals(homeSignatureBeforeTap);
                if (changed && waited >= 350L) {
                    NodeMatch inside = findGame(nodes);
                    if (inside != null && inside.score >= 74) {
                        diagTimed("Abriu uma pasta; achou \""
                                + inside.label + "\" dentro e tocou.");
                        homeSignatureBeforeTap = signature;
                        homeTappedAt = now;
                        homeTappedLabel = inside.label;
                        if (tap(inside.node)) {
                            scheduleCheck(300L);
                            return;
                        }
                    }
                }
                if (waited < 2200L) {
                    scheduleCheck(250L);
                    return;
                }
                if (homeTapRetries < 1 && !changed) {
                    homeTapRetries++;
                    NodeMatch again = findGame(nodes);
                    diagTimed("O toque no atalho não mudou a tela; "
                            + "tentando de novo.");
                    homeSignatureBeforeTap = signature;
                    homeTappedAt = now;
                    if (again != null && tap(again.node)) {
                        scheduleCheck(300L);
                        return;
                    }
                }
                fallbackToGameHub("tocou no atalho, mas o jogo não abriu");
                return;
            }

            if (now - homeFirstSeenAt < 150L) {
                scheduleCheck(120L);
                return;
            }
            if (now - routeStartedAt > HOME_ROUTE_TIMEOUT_MS) {
                fallbackToGameHub("atalho não encontrado na tela inicial");
                return;
            }

            // Atalho ensinado com virada de página/gaveta: ir direto
            // por ele, sem procurar página por página.
            if (!homeSteps.isEmpty() && !homeLearnedFailed
                    && homeStepsNeedNavigation()
                    && replayHomeStep(nodes, now)) {
                return;
            }

            // 1) Atalho pelo nome na página atual (rápido).
            NodeMatch match = findGame(nodes);
            if (match != null) {
                diagTimed("Achou o atalho \"" + match.label
                        + "\" na tela inicial e tocou.");
                homeTapped = true;
                homeTappedAt = now;
                homeTappedLabel = match.label;
                homeSignatureBeforeTap = signatureOf(nodes);
                if (tap(match.node)) {
                    scheduleCheck(300L);
                    return;
                }
                homeTapped = false;
                diagTimed("O toque no atalho foi recusado.");
            }

            // 2) Caminho do atalho ensinado, se houver.
            if (!homeSteps.isEmpty() && !homeLearnedFailed
                    && replayHomeStep(nodes, now)) {
                return;
            }

            if (now - homeLastActionAt < 450L) {
                scheduleCheck(180L);
                return;
            }

            // 3) Páginas seguintes da tela inicial.
            String signature = signatureOf(nodes);
            if (!homePageSignature.isEmpty()
                    && signature.equals(homePageSignature)
                    && homePagesSwiped > 0) {
                homeSignatureRepeated = true;
            }
            homePageSignature = signature;
            if (homePagesSwiped < 4 && !homeSignatureRepeated) {
                Point real = realScreenSize();
                float y = real.y * 0.55f;
                if (gesture(real.x * 0.82f, y, real.x * 0.18f, y, 340L)) {
                    homePagesSwiped++;
                    homeLastActionAt = now;
                    diagTimed("Atalho não estava aqui; virou para a página "
                            + (homePagesSwiped + 1) + " da tela inicial.");
                    scheduleCheck(450L);
                    return;
                }
                homeSignatureRepeated = true;
            }

            // 4) Gaveta/busca do launcher, se houver caminho simples.
            if (tryHomeDrawerSearch(root, nodes, now)) return;

            fallbackToGameHub("atalho não encontrado na tela inicial");
        } finally {
            for (AccessibilityNodeInfo node : nodes) recycle(node);
        }
    }

    /** Repete o caminho do atalho ensinado (páginas/gaveta + toque). */
    private boolean replayHomeStep(List<AccessibilityNodeInfo> nodes,
                                   long now) {
        if (homeLearnedIndex >= homeSteps.size()) {
            homeLearnedFailed = true;
            return false;
        }
        LearnedStep step = homeSteps.get(homeLearnedIndex);
        if (homeLearnedAwaiting) {
            String signature = signatureOf(nodes);
            boolean changed = !signature.equals(homeLearnedSignatureBefore);
            long waited = now - homeLearnedTappedAt;
            if ((changed && waited >= 250L) || waited >= 1100L) {
                homeLearnedAwaiting = false;
                homeLearnedIndex++;
                homeLastActionAt = now;
                if (homeLearnedIndex >= homeSteps.size()) {
                    // Último passo era o toque no atalho: espera sair
                    // do launcher como um toque comum.
                    homeTapped = true;
                    homeTappedAt = homeLearnedTappedAt;
                    homeSignatureBeforeTap = homeLearnedSignatureBefore;
                    diagTimed("Caminho do atalho repetido até o fim.");
                    scheduleCheck(300L);
                    return true;
                }
                scheduleCheck(200L);
                return true;
            }
            scheduleCheck(200L);
            return true;
        }
        if (!homeLearnedTried) {
            homeLearnedTried = true;
            diagTimed("Repetindo o caminho do atalho ensinado ("
                    + homeSteps.size() + " passo(s)).");
        }
        homeLearnedSignatureBefore = signatureOf(nodes);
        boolean sent;
        if ("swipe_left".equals(step.kind) || "swipe_up".equals(step.kind)) {
            sent = performSwipeKind(step.kind);
            diagTimed("Passo do atalho " + (homeLearnedIndex + 1)
                    + ": " + ("swipe_left".equals(step.kind)
                            ? "virar página." : "abrir gaveta."));
        } else {
            float[] point = transformStepPoint(step);
            NodeMatch byLabel = null;
            if (!step.label.isEmpty() || !step.desc.isEmpty()) {
                byLabel = findByLabel(nodes, step.label, step.desc);
            }
            if (byLabel != null && tap(byLabel.node)) {
                sent = true;
                diagTimed("Passo do atalho " + (homeLearnedIndex + 1)
                        + ": tocou em \"" + byLabel.label + "\".");
            } else if (point != null) {
                sent = gestureTap(point[0], point[1], "atalho aprendido");
                diagTimed("Passo do atalho " + (homeLearnedIndex + 1)
                        + ": tocou na posição aprendida ("
                        + Math.round(point[0]) + ","
                        + Math.round(point[1]) + ").");
            } else {
                sent = false;
            }
        }
        if (!sent) {
            homeLearnedFailed = true;
            diagTimed("Caminho do atalho não casou no passo "
                    + (homeLearnedIndex + 1) + ".");
            return false;
        }
        homeLearnedAwaiting = true;
        homeLearnedTappedAt = now;
        homeLastActionAt = now;
        scheduleCheck(250L);
        return true;
    }

    /**
     * Gaveta de aplicativos / busca do launcher: desliza para cima uma
     * vez, preenche a busca com o nome se houver campo e toca num
     * resultado forte. Sem campo simples, desiste rápido.
     */
    private boolean tryHomeDrawerSearch(AccessibilityNodeInfo root,
                                        List<AccessibilityNodeInfo> nodes,
                                        long now) {
        if (homeSearchStage == 0) {
            AccessibilityNodeInfo field = findSearchField(nodes);
            if (field != null) {
                if (fillSearchField(field)) {
                    homeSearchStage = 2;
                    homeSearchStageAt = now;
                    homeLastActionAt = now;
                    diagTimed("Usou a busca da tela inicial com o nome "
                            + "do jogo.");
                    scheduleCheck(700L);
                    return true;
                }
                homeSearchStage = 3;
                return false;
            }
            if (!homeDrawerTried) {
                homeDrawerTried = true;
                homeSearchStage = 1;
                homeSearchStageAt = now;
                homeLastActionAt = now;
                Point real = realScreenSize();
                float x = real.x * 0.5f;
                boolean sent = gesture(x, real.y * 0.85f, x,
                        real.y * 0.35f, 340L);
                diagTimed("Abriu a gaveta de aplicativos procurando "
                        + "o atalho.");
                scheduleCheck(700L);
                return sent;
            }
            homeSearchStage = 3;
            return false;
        }
        if (homeSearchStage == 1) {
            NodeMatch match = findGame(nodes);
            if (match != null && match.score >= 86) {
                diagTimed("Achou \"" + match.label
                        + "\" na gaveta e tocou.");
                homeTapped = true;
                homeTappedAt = now;
                homeTappedLabel = match.label;
                homeSignatureBeforeTap = signatureOf(nodes);
                if (tap(match.node)) {
                    scheduleCheck(300L);
                    return true;
                }
                homeTapped = false;
            }
            AccessibilityNodeInfo field = findSearchField(nodes);
            if (field != null && fillSearchField(field)) {
                homeSearchStage = 2;
                homeSearchStageAt = now;
                homeLastActionAt = now;
                diagTimed("Preencheu a busca da gaveta com o nome "
                        + "do jogo.");
                scheduleCheck(700L);
                return true;
            }
            if (now - homeSearchStageAt > 1800L) homeSearchStage = 3;
            else {
                scheduleCheck(300L);
                return true;
            }
            return false;
        }
        if (homeSearchStage == 2) {
            NodeMatch match = findGame(nodes);
            if (match != null && match.score >= 86) {
                diagTimed("Achou \"" + match.label
                        + "\" na busca da tela inicial e tocou.");
                homeTapped = true;
                homeTappedAt = now;
                homeTappedLabel = match.label;
                homeSignatureBeforeTap = signatureOf(nodes);
                if (tap(match.node)) {
                    scheduleCheck(300L);
                    return true;
                }
                homeTapped = false;
            }
            if (now - homeSearchStageAt > 1800L) homeSearchStage = 3;
            else {
                scheduleCheck(300L);
                return true;
            }
        }
        return false;
    }


    private boolean homeStepsNeedNavigation() {
        for (LearnedStep step : homeSteps) {
            if ("swipe_left".equals(step.kind)
                    || "swipe_up".equals(step.kind)) return true;
        }
        return false;
    }

    /**
     * O atalho abriu o GameHub (geralmente na tela do jogo). A cadeia
     * continua armada: procurar Jogar e tocar, em vez de encerrar ao
     * sair da tela inicial como a v10 fazia.
     */
    private void enterGameHubChain(String pkg) {
        if (chainFromShortcut && route == ROUTE_GAMEHUB) return;
        long now = System.currentTimeMillis();
        route = ROUTE_GAMEHUB;
        chainFromShortcut = true;
        chainStartedAt = now;
        chainGameHubFirstSeenAt = now;
        gameHubRouteStartedAt = now;
        routeStartedAt = now;
        firstWindowAt = now;
        stableSince = now;
        initialWaitDone = true; // sem espera de "tela estável"
        lastActionAt = 0L;
        clickedGame = false;
        gameClickedAt = 0L;
        verticalScrolls = 0;
        horizontalScrolls = 0;
        detailScrolls = 0;
        tabsTried.clear();
        searchStage = 0;
        searchStageAt = 0L;
        exhaustedSince = 0L;
        learnedIndex = 0;
        learnedStepStartedAt = 0L;
        learnedFailed = false;
        learnedDone = false;
        learnedAwaitingChange = false;
        learnedFailedAt = 0L;
        learnedRetries = 0;
        learnedTriedLabel = false;
        chainPlayTaps = 0;
        chainPlayTappedAt = 0L;
        chainSignatureBeforePlay = "";
        chainLearnedPlayTried = false;
        chainScreenLogged = false;
        // Tempo para o GameHub carregar e o Jogar aparecer.
        deadline = Math.max(deadline, now + CHAIN_PLAY_WAIT_MS + 7000L);
        loadedUntil = deadline;
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putLong(KEY_UNTIL, deadline).apply();
        diagTimed("Atalho abriu o GameHub (" + pkg
                + "). Continuando a cadeia: procurar Jogar e tocar.");
        showLoading();
        scheduleCheck(150L);
    }

    /** Passo Jogar do caminho aprendido dentro do GameHub, se houver. */
    private int learnedPlayStepIndex() {
        for (int i = learnedSteps.size() - 1; i >= 0; i--) {
            LearnedStep step = learnedSteps.get(i);
            if (step.play || isPlayLabel(normalize(step.label))
                    || isPlayLabel(normalize(step.desc))) return i;
        }
        // Ensino em dois toques sem rótulo: o último é o Jogar.
        if (learnedSteps.size() >= 2) return learnedSteps.size() - 1;
        return -1;
    }

    /**
     * Dentro do GameHub depois do atalho: tocar em Jogar assim que ele
     * aparecer. Se abrir na biblioteca, tocar no jogo e depois em
     * Jogar. No máximo dois toques em Jogar.
     */
    private void stepChain(AccessibilityNodeInfo root,
                           List<AccessibilityNodeInfo> nodes, long now) {
        if (chainGameHubFirstSeenAt == 0L) chainGameHubFirstSeenAt = now;
        long elapsed = now - chainGameHubFirstSeenAt;
        NodeMatch play = findPlayButton(nodes);
        NodeMatch game = clickedGame ? null : findGame(nodes);
        NodeMatch install = findInstallButton(nodes);
        boolean detail = looksLikeDetailScreen(nodes);
        if (!chainScreenLogged && nodes.size() >= 6) {
            chainScreenLogged = true;
            diagTimed("Tela do GameHub depois do atalho: "
                    + nodes.size() + " elementos; Jogar "
                    + (play != null ? "visível (\"" + play.label + "\")"
                            : "ainda não")
                    + "; jogo " + (game != null
                            ? "visível (\"" + game.label + "\")" : "não")
                    + (detail ? "; parece tela do jogo" : "")
                    + (install != null
                            ? "; instalar/baixar visível" : "") + ".");
        }

        // Já tocou em Jogar: esperar a tela trocar; se nada mudar e o
        // botão continuar lá, um segundo toque (e só).
        if (chainPlayTaps > 0) {
            String signature = signatureOf(nodes);
            long waited = now - chainPlayTappedAt;
            if (play == null) {
                if (waited >= 600L) {
                    diagTimed("Botão Jogar sumiu depois do toque; "
                            + "jogo iniciando.");
                    finishAuto(true, "");
                } else {
                    scheduleCheck(250L);
                }
                return;
            }
            boolean unchanged = signature.equals(chainSignatureBeforePlay);
            if (chainPlayTaps < 2 && waited >= CHAIN_PLAY_RETRY_MS) {
                if (unchanged) {
                    diagTimed("A tela não mudou depois do primeiro "
                            + "toque em Jogar; tocando de novo (2/2).");
                    if (tap(play.node)) {
                        chainPlayTaps = 2;
                        chainPlayTappedAt = now;
                        chainSignatureBeforePlay = signature;
                        scheduleCheck(500L);
                        return;
                    }
                } else if (waited >= 5000L) {
                    diagTimed("Tela mudou depois do toque em Jogar; "
                            + "não interferir mais.");
                    finishAuto(true, "");
                    return;
                }
            }
            if (chainPlayTaps >= 2 && waited >= 3500L) {
                if (unchanged) {
                    finishAuto(false, "toquei em Jogar duas vezes, "
                            + "mas a tela do GameHub não mudou");
                } else {
                    finishAuto(true, "");
                }
                return;
            }
            scheduleCheck(300L);
            return;
        }

        // Jogar visível na tela do jogo: tocar já.
        if (play != null && (clickedGame || game == null || detail)) {
            diagTimed("Achou o botão \"" + play.label
                    + "\" no GameHub e tocou (1/2).");
            chainSignatureBeforePlay = signatureOf(nodes);
            if (tap(play.node)) {
                chainPlayTaps = 1;
                chainPlayTappedAt = now;
                lastActionAt = now;
                scheduleCheck(400L);
                return;
            }
            diagTimed("O toque em Jogar foi recusado; tentando de novo.");
            scheduleCheck(400L);
            return;
        }

        // Só instalar/baixar: jogo não instalado no GameHub.
        long installGraceBase = clickedGame && gameClickedAt > 0L
                ? gameClickedAt : chainGameHubFirstSeenAt;
        if (play == null && install != null
                && (clickedGame || detail || game == null)
                && now - installGraceBase > 2000L) {
            diagTimed("Na tela do jogo só apareceu \"" + install.label
                    + "\" (instalar/baixar), sem botão Jogar.");
            finishAuto(false, "jogo parece não estar instalado "
                    + "no GameHub");
            return;
        }

        // Abriu na biblioteca: tocar no jogo e depois procurar Jogar.
        if (game != null && !clickedGame) {
            if (now - lastActionAt < 400L) {
                scheduleCheck(200L);
                return;
            }
            diagTimed("GameHub abriu na biblioteca; achou \""
                    + game.label + "\" e tocou. Procurando Jogar.");
            if (tap(game.node)) {
                clickedGame = true;
                gameClickedAt = now;
                lastActionAt = now;
                detailScrolls = 0;
                scheduleCheck(500L);
                return;
            }
            scheduleCheck(400L);
            return;
        }

        // Reserva: passo Jogar do caminho aprendido, se o botão não
        // aparecer pelo nome.
        if (!chainLearnedPlayTried && elapsed >= 3500L
                && (clickedGame || detail || game == null)) {
            int index = learnedPlayStepIndex();
            if (index >= 0) {
                LearnedStep step = learnedSteps.get(index);
                Point real = realScreenSize();
                boolean sameOrientation = step.screenW <= 0
                        || (step.screenW > step.screenH)
                                == (real.x > real.y);
                if (sameOrientation || elapsed >= 10000L) {
                    chainLearnedPlayTried = true;
                    learnedIndex = index;
                    diagTimed("Botão Jogar não achado pelo nome; "
                            + "usando o passo Jogar aprendido.");
                    chainSignatureBeforePlay = signatureOf(nodes);
                    if (tapLearnedStep(nodes, step, false)) {
                        chainPlayTaps = 1;
                        chainPlayTappedAt = now;
                        lastActionAt = now;
                        scheduleCheck(500L);
                        return;
                    }
                    diagTimed("Passo Jogar aprendido não casou.");
                }
            } else {
                chainLearnedPlayTried = true;
            }
        }

        // Procurar sem exagero: rolar a tela do jogo ou explorar a
        // biblioteca (abas/rolagem/busca já existentes).
        if (clickedGame || detail) {
            long base = clickedGame && gameClickedAt > 0L
                    ? gameClickedAt : chainGameHubFirstSeenAt;
            if (now - base > 2500L && detailScrolls < 6
                    && now - lastActionAt >= ACTION_THROTTLE_MS) {
                boolean horizontal = detailScrolls % 2 == 1;
                if (scroll(root, nodes, horizontal)) {
                    detailScrolls++;
                    lastActionAt = now;
                    diagTimed("Rolou a tela do jogo procurando Jogar ("
                            + detailScrolls + ").");
                    scheduleCheck(500L);
                    return;
                }
            }
        } else if (game == null && elapsed >= 1200L
                && now - lastActionAt >= 650L) {
            if (nextExplorationAction(root, nodes, now)) {
                lastActionAt = now;
                scheduleCheck(600L);
                return;
            }
        }

        if (elapsed > CHAIN_PLAY_WAIT_MS) {
            finishAuto(false, "botão Jogar não apareceu no GameHub em "
                    + (CHAIN_PLAY_WAIT_MS / 1000) + "s");
            return;
        }
        scheduleCheck(250L);
    }

    /** Atalho não resolveu: reserva antiga, dentro do GameHub. */
    private void fallbackToGameHub(String reason) {
        if (route == ROUTE_GAMEHUB) {
            finishAuto(false, reason);
            return;
        }
        route = ROUTE_GAMEHUB;
        chainFromShortcut = false;
        chainPlayTaps = 0;
        chainGameHubFirstSeenAt = 0L;
        gameHubRouteStartedAt = System.currentTimeMillis();
        routeStartedAt = gameHubRouteStartedAt;
        firstWindowAt = 0L;
        stableSince = 0L;
        lastSignature = "";
        initialWaitDone = false;
        lastActionAt = 0L;
        clickedGame = false;
        gameClickedAt = 0L;
        verticalScrolls = 0;
        horizontalScrolls = 0;
        detailScrolls = 0;
        tabsTried.clear();
        searchStage = 0;
        exhaustedSince = 0L;
        learnedIndex = 0;
        learnedStepStartedAt = 0L;
        learnedFailed = false;
        learnedDone = false;
        learnedAwaitingChange = false;
        learnedFailedAt = 0L;
        learnedRetries = 0;
        learnedTriedLabel = false;
        // A reserva ganha o tempo dela, sem herdar o relógio do atalho.
        deadline = System.currentTimeMillis() + ACTIVE_TIMEOUT_MS;
        loadedUntil = deadline;
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putLong(KEY_UNTIL, deadline).apply();
        diagTimed("Rota do atalho não resolveu (" + reason
                + "; páginas viradas: " + homePagesSwiped
                + "). Reserva: abrir dentro do GameHub.");
        showLoading();
        openTargetApp();
        scheduleCheck(300L);
    }

    private void step(AccessibilityNodeInfo root) {
        long now = System.currentTimeMillis();
        diagStart();
        List<AccessibilityNodeInfo> nodes = collect(root);
        try {
            if (chainFromShortcut) {
                stepChain(root, nodes, now);
                return;
            }
            if (!waitForStableScreen(nodes, now)) {
                scheduleCheck(200L);
                return;
            }

            // 1) Caminho aprendido, se houver: rápido e com teto. Se não
            // der certo em poucos segundos, para e oferece reensinar —
            // nunca cai para a busca genérica demorada.
            if (!learnedSteps.isEmpty() && !learnedDone && !learnedFailed) {
                if (replayLearnedStep(nodes, now)) return;
                if (!learnedFailed && !learnedDone) {
                    scheduleCheck(200L);
                    return;
                }
            }
            if (!learnedSteps.isEmpty()
                    && now - gameHubRouteStartedAt > LEARNED_BUDGET_MS) {
                finishAuto(false, "caminho aprendido não entrou em "
                        + (LEARNED_BUDGET_MS / 1000) + "s");
                return;
            }
            if (learnedFailed && learnedFailedAt > 0L
                    && now - learnedFailedAt > LEARNED_QUICK_FALLBACK_MS) {
                finishAuto(false, "caminho aprendido não mudou a tela");
                return;
            }

            // 2) Automação genérica.
            NodeMatch play = findPlayButton(nodes);
            NodeMatch game = clickedGame ? null : findGame(nodes);
            NodeMatch install = findInstallButton(nodes);

            if (clickedGame) {
                if (play != null && now - gameClickedAt >= 400L) {
                    diag("Achou o botão \"" + play.label + "\" e tocou.");
                    if (tap(play.node)) {
                        finishAuto(true, "");
                        return;
                    }
                }
                if (play == null && install != null
                        && now - gameClickedAt > 1800L) {
                    diag("Na tela do jogo só apareceu \"" + install.label
                            + "\" (instalar/baixar), sem botão Jogar.");
                    finishAuto(false, "jogo parece não estar instalado "
                            + "no GameHub");
                    return;
                }
                if (now - gameClickedAt > 1800L && detailScrolls < 8
                        && now - lastActionAt >= ACTION_THROTTLE_MS) {
                    boolean horizontal = detailScrolls % 2 == 1;
                    if (scroll(root, nodes, horizontal)) {
                        detailScrolls++;
                        lastActionAt = now;
                        diag("Rolou a tela do jogo procurando Jogar ("
                                + detailScrolls + ").");
                    }
                }
                scheduleCheck(CHECK_EVERY_MS);
                return;
            }

            if (play != null && (game == null || looksLikeDetailScreen(nodes))) {
                diag("Já estava na tela do jogo; tocou em \""
                        + play.label + "\".");
                if (tap(play.node)) {
                    finishAuto(true, "");
                    return;
                }
            }

            if (game != null) {
                if (now - lastActionAt < ACTION_THROTTLE_MS) {
                    scheduleCheck(CHECK_EVERY_MS);
                    return;
                }
                diag("Achou o jogo na tela (\"" + game.label + "\") e tocou.");
                if (tap(game.node)) {
                    clickedGame = true;
                    gameClickedAt = now;
                    lastActionAt = now;
                    detailScrolls = 0;
                    scheduleCheck(600L);
                    return;
                }
            }

            if (now - lastActionAt < ACTION_THROTTLE_MS) {
                scheduleCheck(CHECK_EVERY_MS);
                return;
            }
            if (nextExplorationAction(root, nodes, now)) {
                lastActionAt = now;
                scheduleCheck(700L);
                return;
            }

            // Nada mais para tentar nesta tela: espera carregar mais um
            // pouco e desiste antes do timeout total se nada mudar.
            if (exhaustedSince == 0L) exhaustedSince = now;
            if (now - exhaustedSince > 6000L
                    && now - gameHubRouteStartedAt > 18000L) {
                finishAuto(false, "não achou o jogo nem o botão Jogar "
                        + "na biblioteca/busca do GameHub");
                return;
            }
            scheduleCheck(CHECK_EVERY_MS);
        } finally {
            for (AccessibilityNodeInfo node : nodes) recycle(node);
        }
    }

    /**
     * Espera só o essencial antes de agir (v9). Com caminho aprendido:
     * janela do GameHub em primeiro plano com algum conteúdo, teto de
     * ~1,5s — sem exigir "tela estável" (animação de carregamento muda
     * a assinatura sem parar e travava a v8 por até 7-12s). Sem caminho
     * aprendido: conteúdo razoável e um instante de estabilidade, com
     * tetos bem menores que os da v8.
     */
    private boolean waitForStableScreen(List<AccessibilityNodeInfo> nodes,
                                        long now) {
        if (initialWaitDone) return true;
        if (firstWindowAt == 0L) {
            firstWindowAt = now;
            stableSince = now;
            diagTimed("GameHub em primeiro plano (" + nodes.size()
                    + " elementos).");
        }
        if (!learnedSteps.isEmpty()) {
            boolean someContent = nodes.size() >= 6;
            if ((someContent && now - firstWindowAt >= 250L)
                    || now - firstWindowAt >= 1500L) {
                initialWaitDone = true;
                diagTimed("Começando o caminho aprendido ("
                        + nodes.size() + " elementos).");
                return true;
            }
            return false;
        }
        String signature = signatureOf(nodes);
        if (!signature.equals(lastSignature)) {
            lastSignature = signature;
            stableSince = now;
        }
        boolean meaningful = nodes.size() >= 12;
        boolean stable = now - stableSince >= 350L;
        boolean waitedEnough = now - firstWindowAt >= (meaningful ? 2500L : 5000L);
        if ((meaningful && stable && now - firstWindowAt >= 500L)
                || waitedEnough) {
            initialWaitDone = true;
            diagTimed("Tela carregada (" + nodes.size()
                    + " elementos). Procurando o jogo.");
            return true;
        }
        return false;
    }

    private String signatureOf(List<AccessibilityNodeInfo> nodes) {
        int hash = nodes.size();
        int sampled = 0;
        for (AccessibilityNodeInfo node : nodes) {
            String label = normalize(textOf(node.getText()) + " "
                    + textOf(node.getContentDescription()));
            if (!label.isEmpty()) {
                hash = hash * 31 + label.hashCode();
                if (++sampled >= 60) break;
            }
        }
        return hash + ":" + nodes.size();
    }

    /**
     * Um passo do caminho aprendido (v9: rápido). Toca na posição exata
     * ensinada, espera a tela mudar OU ~1,1s (o que vier primeiro),
     * tenta de novo uma vez se nada mudar e, persistindo, desiste em
     * poucos segundos para oferecer reensinar — sem busca genérica longa.
     * Retorna true se a tentativa acabou ou se uma ação foi disparada.
     */
    private boolean replayLearnedStep(List<AccessibilityNodeInfo> nodes,
                                      long now) {
        if (learnedIndex >= learnedSteps.size()) {
            learnedDone = true;
            finishAuto(true, "");
            return true;
        }
        LearnedStep step = learnedSteps.get(learnedIndex);
        boolean lastStep = learnedIndex >= learnedSteps.size() - 1;

        // Esperando a tela mudar depois do toque deste passo.
        if (learnedAwaitingChange) {
            String signature = signatureOf(nodes);
            boolean changed = !signature.equals(learnedSignatureBefore);
            long waited = now - learnedTappedAt;
            if (changed && waited >= 200L) {
                diagTimed("Passo " + (learnedIndex + 1)
                        + " repetido: a tela mudou em " + waited + "ms.");
                return advanceLearnedStep(step, now, true);
            }
            // Último toque (Jogar): a tela do jogo pode demorar a trocar
            // de janela; depois de ~900ms encerra em silêncio em vez de
            // ficar procurando botão genérico.
            if (lastStep && waited >= 900L) {
                diagTimed("Último toque aprendido feito; encerrando.");
                learnedAwaitingChange = false;
                learnedDone = true;
                finishAuto(true, "");
                return true;
            }
            long limit = learnedRetries < 1 ? 1100L : 900L;
            if (waited < limit) return false;
            if (learnedRetries < 1) {
                learnedRetries++;
                diagTimed("Passo " + (learnedIndex + 1)
                        + ": a tela não mudou em " + waited
                        + "ms; tentando de novo.");
                learnedSignatureBefore = signature;
                learnedTappedAt = now;
                if (tapLearnedStep(nodes, step, true)) {
                    lastActionAt = now;
                    scheduleCheck(200L);
                    return true;
                }
                return false;
            }
            learnedAwaitingChange = false;
            learnedFailed = true;
            learnedFailedAt = now;
            clickedGame = learnedIndex > 0;
            if (clickedGame) gameClickedAt = now;
            diagTimed("Caminho aprendido não mudou a tela no passo "
                    + (learnedIndex + 1)
                    + "; busca rápida de até "
                    + (LEARNED_QUICK_FALLBACK_MS / 1000) + "s e para.");
            return false;
        }

        if (learnedStepStartedAt == 0L) {
            learnedStepStartedAt = now;
            learnedRetries = 0;
            learnedTriedLabel = false;
            diagTimed("Repetindo caminho aprendido: passo "
                    + (learnedIndex + 1) + " de " + learnedSteps.size()
                    + " (" + step.source + ", tela gravada "
                    + step.screenW + "x" + step.screenH + ").");
        }

        // Espera só a tela girar para a orientação do ensino (teto ~2s).
        Point real = realScreenSize();
        boolean recordedLandscape = step.screenW > step.screenH;
        boolean currentLandscape = real.x > real.y;
        boolean sameSize = step.screenW == real.x && step.screenH == real.y;
        if (step.screenW > 0 && !sameSize
                && recordedLandscape != currentLandscape
                && now - gameHubRouteStartedAt < 2000L) {
            if (!learnedOrientationWaitLogged) {
                learnedOrientationWaitLogged = true;
                diagTimed("Esperando a tela girar para a orientação "
                        + "do ensino.");
            }
            return false;
        }

        // Entre passos: 500-800ms desde o toque anterior, nunca os
        // segundos gravados na v8.
        if (learnedIndex > 0 && lastActionAt > 0L) {
            long gap = Math.max(500L, Math.min(800L, step.delayMs));
            if (now < lastActionAt + gap) return false;
        }

        learnedSignatureBefore = signatureOf(nodes);
        if (tapLearnedStep(nodes, step, false)) {
            learnedAwaitingChange = true;
            learnedTappedAt = now;
            lastActionAt = now;
            scheduleCheck(200L);
            return true;
        }
        if (now - learnedStepStartedAt >= 2500L) {
            learnedFailed = true;
            learnedFailedAt = now;
            diagTimed("Caminho aprendido não casou no passo "
                    + (learnedIndex + 1) + "; busca rápida e para.");
        }
        return false;
    }

    /** Toca num passo aprendido: posição exata ensinada primeiro. */
    private boolean tapLearnedStep(List<AccessibilityNodeInfo> nodes,
                                   LearnedStep step, boolean retry) {
        float[] point = transformStepPoint(step);
        if (retry && !learnedTriedLabel
                && (!step.label.isEmpty() || !step.desc.isEmpty())) {
            NodeMatch match = findByLabel(nodes, step.label, step.desc);
            if (match != null) {
                learnedTriedLabel = true;
                if (tap(match.node)) {
                    diagTimed("Passo " + (learnedIndex + 1)
                            + ": tocou em \"" + match.label + "\".");
                    return true;
                }
            }
        }
        if (point != null) {
            if (gestureTap(point[0], point[1],
                    "passo " + (learnedIndex + 1))) {
                diagTimed("Passo " + (learnedIndex + 1)
                        + ": tocou na posição aprendida ("
                        + Math.round(point[0]) + ","
                        + Math.round(point[1]) + ").");
                return true;
            }
        }
        if (!learnedTriedLabel
                && (!step.label.isEmpty() || !step.desc.isEmpty())) {
            NodeMatch match = findByLabel(nodes, step.label, step.desc);
            if (match != null) {
                learnedTriedLabel = true;
                if (tap(match.node)) {
                    diagTimed("Passo " + (learnedIndex + 1)
                            + ": tocou em \"" + match.label + "\".");
                    return true;
                }
            }
        }
        return false;
    }

    private boolean advanceLearnedStep(LearnedStep step, long now,
                                       boolean screenChanged) {
        learnedAwaitingChange = false;
        learnedIndex++;
        learnedStepStartedAt = 0L;
        learnedRetries = 0;
        learnedTriedLabel = false;
        if (learnedIndex >= learnedSteps.size()) {
            // Caminho aprendido terminou (foi ensinado até Jogar):
            // encerra em silêncio, sem procurar botão genérico depois.
            learnedDone = true;
            diagTimed("Caminho aprendido repetido até o fim.");
            finishAuto(true, "");
            return true;
        }
        scheduleCheck(200L);
        return true;
    }

    /**
     * Exploração quando o jogo não está visível: aba da biblioteca,
     * rolagem vertical/horizontal, busca do GameHub, outras abas.
     */
    private boolean nextExplorationAction(AccessibilityNodeInfo root,
                                          List<AccessibilityNodeInfo> nodes,
                                          long now) {
        // Aba preferida da biblioteca, se existir e ainda não tentada.
        NodeMatch tab = findTab(nodes, true);
        if (tab != null) {
            tabsTried.add(normalize(tab.label));
            diag("Tocou na aba \"" + tab.label + "\".");
            if (tap(tab.node)) return true;
        }
        if (verticalScrolls < 4) {
            if (scroll(root, nodes, false)) {
                verticalScrolls++;
                diag("Rolou a biblioteca para baixo (" + verticalScrolls + ").");
                return true;
            }
            verticalScrolls = 4;
        }
        if (horizontalScrolls < 4) {
            if (scroll(root, nodes, true)) {
                horizontalScrolls++;
                diag("Rolou a biblioteca para o lado (" + horizontalScrolls + ").");
                return true;
            }
            horizontalScrolls = 4;
        }
        if (searchStage < 3 && trySearch(nodes, now)) {
            return true;
        }
        NodeMatch otherTab = findTab(nodes, false);
        if (otherTab != null) {
            tabsTried.add(normalize(otherTab.label));
            // Nova aba: vale rolar e buscar de novo nela.
            verticalScrolls = Math.min(verticalScrolls, 2);
            horizontalScrolls = Math.min(horizontalScrolls, 2);
            if (searchStage >= 3) searchStage = 0;
            diag("Tocou na aba \"" + otherTab.label + "\".");
            if (tap(otherTab.node)) return true;
        }
        if (verticalScrolls + horizontalScrolls < 16) {
            boolean horizontal = (verticalScrolls + horizontalScrolls) % 2 == 1;
            if (scroll(root, nodes, horizontal)) {
                if (horizontal) horizontalScrolls++; else verticalScrolls++;
                diag("Continuou rolando a biblioteca procurando o jogo.");
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------ busca

    private boolean trySearch(List<AccessibilityNodeInfo> nodes, long now) {
        if (searchStage == 0) {
            AccessibilityNodeInfo field = findSearchField(nodes);
            if (field != null) {
                if (fillSearchField(field)) {
                    searchStage = 2;
                    searchStageAt = now;
                    diag("Usou a busca do GameHub com o nome do jogo.");
                    return true;
                }
                searchStage = 3;
                diag("Achou a busca do GameHub, mas não conseguiu preencher.");
                return false;
            }
            NodeMatch button = findSearchButton(nodes);
            if (button != null) {
                searchStage = 1;
                searchStageAt = now;
                diag("Tocou na busca do GameHub (\"" + button.label + "\").");
                return tap(button.node);
            }
            searchStage = 3;
            diag("Não achou busca do GameHub nesta tela.");
            return false;
        }
        if (searchStage == 1) {
            AccessibilityNodeInfo field = findSearchField(nodes);
            if (field != null) {
                if (fillSearchField(field)) {
                    searchStage = 2;
                    searchStageAt = now;
                    diag("Preencheu a busca do GameHub com o nome do jogo.");
                    return true;
                }
                searchStage = 3;
                return false;
            }
            if (now - searchStageAt > 2500L) {
                searchStage = 3;
                diag("A busca do GameHub não abriu campo de texto.");
            }
            return false;
        }
        if (searchStage == 2) {
            // Confirma a busca (enter do teclado) e depois só procura o
            // resultado nas próximas verificações.
            submitSearch(nodes);
            searchStage = 3;
            diag("Confirmou a busca e procurou o resultado.");
            return true;
        }
        return false;
    }

    private AccessibilityNodeInfo findSearchField(
            List<AccessibilityNodeInfo> nodes) {
        AccessibilityNodeInfo anyEditable = null;
        for (AccessibilityNodeInfo node : nodes) {
            if (!node.isVisibleToUser() || !node.isEnabled()
                    || node.isPassword()) continue;
            String cls = textOf(node.getClassName())
                    .toLowerCase(Locale.ROOT);
            boolean editable = node.isEditable() || cls.contains("edittext");
            if (!editable) continue;
            String label = normalize(textOf(node.getText()) + " "
                    + textOf(node.getContentDescription()) + " "
                    + textOf(node.getHintText()));
            if (isForbidden(label) || label.contains("senha")
                    || label.contains("password") || label.contains("email")
                    || label.contains("usuario") || label.contains("username")) {
                continue;
            }
            if (label.contains("buscar") || label.contains("search")
                    || label.contains("pesquisar") || label.contains("procurar")
                    || label.isEmpty()) {
                return node;
            }
            if (anyEditable == null) anyEditable = node;
        }
        return anyEditable;
    }

    private NodeMatch findSearchButton(List<AccessibilityNodeInfo> nodes) {
        String[] labels = {"buscar", "search", "pesquisar", "procurar",
                "buscar jogo", "search games", "pesquisar jogo"};
        NodeMatch best = null;
        for (AccessibilityNodeInfo node : nodes) {
            if (!node.isVisibleToUser() || !node.isEnabled()
                    || node.isEditable()) continue;
            String text = normalize(textOf(node.getText()));
            String desc = normalize(textOf(node.getContentDescription()));
            for (String label : labels) {
                if (text.equals(label) || desc.equals(label)
                        || desc.startsWith(label + " ")) {
                    NodeMatch match = new NodeMatch();
                    match.node = node;
                    match.score = 100;
                    match.label = firstNonEmpty(textOf(node.getText()),
                            textOf(node.getContentDescription()));
                    return match;
                }
            }
            if (best == null && (desc.contains("search")
                    || desc.contains("buscar"))) {
                best = new NodeMatch();
                best.node = node;
                best.score = 50;
                best.label = textOf(node.getContentDescription());
            }
        }
        return best;
    }

    private boolean fillSearchField(AccessibilityNodeInfo field) {
        try {
            tap(field);
            field.performAction(AccessibilityNodeInfo.ACTION_FOCUS);
            Bundle args = new Bundle();
            args.putCharSequence(
                    AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                    pendingName);
            if (field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) {
                return true;
            }
        } catch (Exception ignored) {
        }
        // Reserva: colar, restaurando o clipboard do usuário depois.
        try {
            ClipboardManager clipboard = (ClipboardManager)
                    getSystemService(CLIPBOARD_SERVICE);
            if (clipboard == null) return false;
            final ClipData previous = clipboard.hasPrimaryClip()
                    ? clipboard.getPrimaryClip() : null;
            clipboard.setPrimaryClip(
                    ClipData.newPlainText("jogo", pendingName));
            boolean pasted = field.performAction(
                    AccessibilityNodeInfo.ACTION_PASTE);
            handler.postDelayed(new Runnable() {
                @Override public void run() {
                    try {
                        ClipboardManager cm = (ClipboardManager)
                                getSystemService(CLIPBOARD_SERVICE);
                        if (cm == null) return;
                        if (previous != null) cm.setPrimaryClip(previous);
                        else cm.setPrimaryClip(
                                ClipData.newPlainText("", ""));
                    } catch (Exception ignored) {
                    }
                }
            }, 700L);
            return pasted;
        } catch (Exception e) {
            return false;
        }
    }

    private void submitSearch(List<AccessibilityNodeInfo> nodes) {
        if (Build.VERSION.SDK_INT >= 30) {
            for (AccessibilityNodeInfo node : nodes) {
                if (!node.isVisibleToUser() || !node.isEditable()) continue;
                try {
                    if (node.performAction(
                            AccessibilityNodeInfo.AccessibilityAction
                                    .ACTION_IME_ENTER.getId())) {
                        return;
                    }
                } catch (Exception ignored) {
                }
            }
        }
        // Sem enter acessível, os resultados costumam aparecer ao digitar.
    }

    // ------------------------------------------------------------ encontrar nós

    private static class NodeMatch {
        AccessibilityNodeInfo node;
        int score;
        String label = "";
    }

    private List<AccessibilityNodeInfo> collect(AccessibilityNodeInfo root) {
        List<AccessibilityNodeInfo> out = new ArrayList<AccessibilityNodeInfo>();
        ArrayDeque<AccessibilityNodeInfo> queue = new ArrayDeque<AccessibilityNodeInfo>();
        queue.add(AccessibilityNodeInfo.obtain(root));
        while (!queue.isEmpty() && out.size() < MAX_NODES) {
            AccessibilityNodeInfo node = queue.poll();
            if (node == null) continue;
            out.add(node);
            int count = node.getChildCount();
            for (int i = 0; i < count; i++) {
                AccessibilityNodeInfo child = node.getChild(i);
                if (child != null) queue.add(child);
            }
        }
        while (!queue.isEmpty()) recycle(queue.poll());
        return out;
    }

    /** Texto do nó + descrição + filhos diretos + pai, para casar o título. */
    private String combinedLabel(AccessibilityNodeInfo node) {
        StringBuilder sb = new StringBuilder();
        sb.append(textOf(node.getText())).append(' ')
                .append(textOf(node.getContentDescription()));
        int count = Math.min(node.getChildCount(), 8);
        for (int i = 0; i < count; i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child == null) continue;
            sb.append(' ').append(textOf(child.getText()))
                    .append(' ').append(textOf(child.getContentDescription()));
            recycle(child);
        }
        AccessibilityNodeInfo parent = node.getParent();
        if (parent != null) {
            sb.append(' ').append(textOf(parent.getText()))
                    .append(' ').append(textOf(parent.getContentDescription()));
            recycle(parent);
        }
        return sb.toString();
    }

    private NodeMatch findGame(List<AccessibilityNodeInfo> nodes) {
        NodeMatch best = null;
        DisplayMetrics dm = getResources().getDisplayMetrics();
        long screenArea = (long) dm.widthPixels * dm.heightPixels;
        for (AccessibilityNodeInfo node : nodes) {
            if (!node.isVisibleToUser() || node.isEditable()) continue;
            String cls = textOf(node.getClassName())
                    .toLowerCase(Locale.ROOT);
            if (cls.contains("edittext")) continue;
            String own = firstNonEmpty(textOf(node.getText()),
                    textOf(node.getContentDescription()));
            String combined = combinedLabel(node);
            String normalized = normalize(combined);
            if (normalized.isEmpty() || isForbidden(normalize(own))
                    || isTabLabel(normalized) || isSearchLabel(normalized)) {
                continue;
            }
            int score = gameScore(normalized);
            if (score <= 0) continue;
            // Container gigante só vale com casamento exato/forte.
            if (screenArea > 0 && area(node) > screenArea * 7 / 10
                    && score < 90) continue;
            if (best == null || score > best.score
                    || (score == best.score && area(node) < area(best.node))) {
                best = new NodeMatch();
                best.node = node;
                best.score = score;
                best.label = own.isEmpty() ? pendingName : own.trim();
            }
        }
        return best != null && best.score >= 65 ? best : null;
    }

    /** Pontua o quanto um texto da tela parece ser o nome do jogo. */
    private int gameScore(String text) {
        if (text == null || text.isEmpty() || pendingNormalized.isEmpty()) {
            return 0;
        }
        if (isPlayLabel(text) || text.equals("gamehub")) return 0;
        if (text.equals(pendingNormalized)) return 100;
        if (text.contains(pendingNormalized)) return 92;
        if (text.length() >= 8 && pendingNormalized.startsWith(text)) return 86;
        String[] wanted = significantTokens(pendingNormalized);
        if (wanted.length == 0) return 0;
        if (wanted.length >= 2
                && text.contains(wanted[0] + " " + wanted[1])) return 88;
        String[] present = text.split(" ");
        int matched = 0;
        for (String token : wanted) {
            for (String candidate : present) {
                if (candidate.equals(token)
                        || (candidate.length() >= 5
                                && token.startsWith(candidate))) {
                    matched++;
                    break;
                }
            }
        }
        if (matched == wanted.length) return 82;
        if (wanted.length >= 3 && matched >= wanted.length - 1) return 74;
        if (wanted.length >= 2 && matched >= 2) return 68;
        if (wanted[0].length() >= 5 && text.startsWith(wanted[0])) return 66;
        return 0;
    }

    private String[] significantTokens(String normalized) {
        List<String> out = new ArrayList<String>();
        for (String token : normalized.split(" ")) {
            if (token.length() <= 2) continue;
            if (token.equals("edition") || token.equals("edicao")
                    || token.equals("remastered") || token.equals("complete")
                    || token.equals("goty")) continue;
            out.add(token);
        }
        return out.toArray(new String[0]);
    }

    private NodeMatch findPlayButton(List<AccessibilityNodeInfo> nodes) {
        NodeMatch best = null;
        for (AccessibilityNodeInfo node : nodes) {
            if (!node.isVisibleToUser() || !node.isEnabled()) continue;
            String text = normalize(textOf(node.getText()));
            String desc = normalize(textOf(node.getContentDescription()));
            int score = 0;
            String label = "";
            if (isPlayLabel(text)) {
                score = playScore(text);
                label = textOf(node.getText());
            }
            if (isPlayLabel(desc) && playScore(desc) > score) {
                score = playScore(desc);
                label = textOf(node.getContentDescription());
            }
            if (score <= 0 || isForbidden(text) || isForbidden(desc)) continue;
            if (best == null || score > best.score
                    || (score == best.score && area(node) < area(best.node))) {
                best = new NodeMatch();
                best.node = node;
                best.score = score;
                best.label = label.trim();
            }
        }
        return best;
    }

    private NodeMatch findInstallButton(List<AccessibilityNodeInfo> nodes) {
        String[] labels = {"instalar", "install", "baixar", "download",
                "instalar jogo", "baixar jogo", "download game"};
        for (AccessibilityNodeInfo node : nodes) {
            if (!node.isVisibleToUser() || !node.isEnabled()) continue;
            String text = normalize(textOf(node.getText()));
            String desc = normalize(textOf(node.getContentDescription()));
            for (String label : labels) {
                if (text.equals(label) || desc.equals(label)) {
                    NodeMatch match = new NodeMatch();
                    match.node = node;
                    match.score = 100;
                    match.label = firstNonEmpty(textOf(node.getText()),
                            textOf(node.getContentDescription())).trim();
                    return match;
                }
            }
        }
        return null;
    }

    private NodeMatch findTab(List<AccessibilityNodeInfo> nodes,
                              boolean preferredOnly) {
        String[] preferred = {"meus jogos", "my games", "biblioteca",
                "library", "jogos instalados", "installed games",
                "installed", "instalados"};
        String[] others = {"pc games", "jogos de pc", "jogos pc",
                "meus jogos pc", "steam", "epic", "local games",
                "jogos locais"};
        String[] wanted = preferredOnly ? preferred : others;
        for (String label : wanted) {
            if (tabsTried.contains(label)) continue;
            for (AccessibilityNodeInfo node : nodes) {
                if (!node.isVisibleToUser() || !node.isEnabled()
                        || node.isEditable() || node.isSelected()) continue;
                String text = normalize(textOf(node.getText()));
                String desc = normalize(textOf(node.getContentDescription()));
                if (text.equals(label) || desc.equals(label)) {
                    NodeMatch match = new NodeMatch();
                    match.node = node;
                    match.score = 100;
                    match.label = firstNonEmpty(textOf(node.getText()),
                            textOf(node.getContentDescription())).trim();
                    return match;
                }
            }
        }
        return null;
    }

    private boolean isTabLabel(String normalized) {
        String[] labels = {"meus jogos", "my games", "biblioteca",
                "library", "jogos instalados", "installed", "pc games",
                "jogos de pc", "inicio", "home", "recomendados",
                "recommended"};
        for (String label : labels) {
            if (normalized.equals(label)) return true;
        }
        return false;
    }

    private boolean isSearchLabel(String normalized) {
        return normalized.equals("buscar") || normalized.equals("search")
                || normalized.equals("pesquisar")
                || normalized.equals("procurar");
    }

    /** Rótulos em que a automação nunca toca. */
    private boolean isForbidden(String normalized) {
        if (normalized == null || normalized.isEmpty()) return false;
        String[] bad = {"comprar", "compra", "buy", "purchase", "login",
                "sign in", "entrar na conta", "fazer login", "anuncio",
                "configuracoes", "settings", "perfil", "profile",
                "sair da conta", "logout", "excluir", "delete",
                "assinar", "subscribe", "preco", "price", "pagamento",
                "payment", "carteira", "wallet", "senha", "password"};
        for (String term : bad) {
            if (normalized.equals(term)
                    || normalized.startsWith(term + " ")
                    || normalized.contains(" " + term + " ")) return true;
        }
        return false;
    }

    private NodeMatch findByLabel(List<AccessibilityNodeInfo> nodes,
                                  String label, String desc) {
        String wantedLabel = normalize(label);
        String wantedDesc = normalize(desc);
        if (wantedLabel.isEmpty() && wantedDesc.isEmpty()) return null;
        NodeMatch best = null;
        for (AccessibilityNodeInfo node : nodes) {
            if (!node.isVisibleToUser() || !node.isEnabled()) continue;
            String text = normalize(textOf(node.getText()));
            String description = normalize(textOf(node.getContentDescription()));
            int score = 0;
            if (!wantedLabel.isEmpty() && text.equals(wantedLabel)) score = 100;
            if (!wantedDesc.isEmpty() && description.equals(wantedDesc)) {
                score = Math.max(score, 100);
            }
            if (!wantedLabel.isEmpty() && !text.isEmpty()
                    && (text.contains(wantedLabel)
                            || wantedLabel.contains(text))) {
                score = Math.max(score, 80);
            }
            if (!wantedDesc.isEmpty() && !description.isEmpty()
                    && (description.contains(wantedDesc)
                            || wantedDesc.contains(description))) {
                score = Math.max(score, 80);
            }
            if (score <= 0 || isForbidden(text) || isForbidden(description)) {
                continue;
            }
            if (best == null || score > best.score
                    || (score == best.score && area(node) < area(best.node))) {
                best = new NodeMatch();
                best.node = node;
                best.score = score;
                best.label = firstNonEmpty(textOf(node.getText()),
                        textOf(node.getContentDescription())).trim();
            }
        }
        return best;
    }

    private boolean isPlayLabel(String normalized) {
        if (normalized == null || normalized.isEmpty()
                || normalized.length() > 32) return false;
        if (normalized.contains("google") || normalized.contains("gameplay")
                || normalized.contains("playlist")
                || normalized.contains("player")
                || normalized.contains("instalar")
                || normalized.contains("install")
                || normalized.contains("baixar")
                || normalized.contains("download")) return false;
        String[] labels = {
                "jogar agora", "play now", "jogar", "play", "iniciar jogo",
                "start game", "iniciar", "start", "continuar jogando",
                "continuar", "resume", "launch game", "launch",
                "abrir jogo", "abrir"
        };
        for (String label : labels) {
            if (normalized.equals(label)) return true;
            if (!label.equals("abrir") && !label.equals("play")
                    && normalized.startsWith(label + " ")) return true;
        }
        return false;
    }

    private int playScore(String normalized) {
        if (normalized.equals("jogar") || normalized.equals("play")
                || normalized.equals("jogar agora")
                || normalized.equals("play now")) return 100;
        if (normalized.startsWith("jogar") || normalized.startsWith("play")) {
            return 92;
        }
        if (normalized.startsWith("continuar")
                || normalized.startsWith("resume")) return 84;
        if (normalized.equals("abrir")) return 55;
        return 75;
    }

    private boolean looksLikeDetailScreen(
            List<AccessibilityNodeInfo> nodes) {
        return looksLikeDetailScreen(nodes, false);
    }

    private boolean looksLikeDetailScreen(
            List<AccessibilityNodeInfo> nodes, boolean visibleOnly) {
        String[] markers = {
                "detalhes", "details", "sobre", "about", "requisitos",
                "requirements", "configuracoes do jogo", "game settings",
                "desinstalar", "uninstall", "versao", "version",
                "desenvolvedor", "developer"
        };
        int found = 0;
        boolean hasGameName = false;
        for (AccessibilityNodeInfo node : nodes) {
            if (visibleOnly && !node.isVisibleToUser()) continue;
            String text = normalize(textOf(node.getText()) + " "
                    + textOf(node.getContentDescription()));
            if (!pendingNormalized.isEmpty()
                    && text.contains(pendingNormalized)) {
                hasGameName = true;
            }
            for (String marker : markers) {
                if (text.equals(marker) || text.startsWith(marker + " ")) {
                    found++;
                    break;
                }
            }
        }
        return found >= 2 || (found >= 1 && hasGameName);
    }

    // ------------------------------------------------------------ tocar/rolar

    private boolean scroll(AccessibilityNodeInfo root,
                           List<AccessibilityNodeInfo> nodes,
                           boolean horizontal) {
        AccessibilityNodeInfo best = null;
        for (AccessibilityNodeInfo node : nodes) {
            if (!node.isVisibleToUser() || !node.isScrollable()) continue;
            if (best == null || area(node) > area(best)) best = node;
        }
        if (best != null) {
            try {
                if (best.performAction(
                        AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)) {
                    return true;
                }
            } catch (Exception ignored) {
            }
        }
        Rect bounds = new Rect();
        root.getBoundsInScreen(bounds);
        if (bounds.width() <= 0 || bounds.height() <= 0) return false;
        if (horizontal) {
            float y = bounds.top + bounds.height() * 0.55f;
            return gesture(bounds.left + bounds.width() * 0.78f, y,
                    bounds.left + bounds.width() * 0.22f, y, 340L);
        }
        float x = bounds.centerX();
        return gesture(x, bounds.top + bounds.height() * 0.74f,
                x, bounds.top + bounds.height() * 0.30f, 340L);
    }

    /** Toca no ancestral clicável ou, se não houver, no centro do nó. */
    private boolean tap(AccessibilityNodeInfo node) {
        AccessibilityNodeInfo current = node;
        for (int depth = 0; depth < 8 && current != null; depth++) {
            String label = normalize(textOf(current.getText()) + " "
                    + textOf(current.getContentDescription()));
            if (depth > 0 && isForbidden(label)) break;
            if (current.isClickable() && current.isEnabled()) {
                try {
                    if (current.performAction(
                            AccessibilityNodeInfo.ACTION_CLICK)) {
                        if (current != node) recycle(current);
                        return true;
                    }
                } catch (Exception ignored) {
                }
                break;
            }
            AccessibilityNodeInfo parent = current.getParent();
            if (current != node) recycle(current);
            current = parent;
        }
        if (current != null && current != node) recycle(current);
        Rect bounds = new Rect();
        node.getBoundsInScreen(bounds);
        if (bounds.width() <= 0 || bounds.height() <= 0) return false;
        return gestureTap(bounds.centerX(), bounds.centerY(), "nó");
    }

    /**
     * Toque de verdade na coordenada da tela: pressão de ~110ms (telas
     * customizadas ignoram toques curtos demais), ponto único, com
     * callback para o diagnóstico saber se o sistema completou/cancelou.
     */
    private boolean gestureTap(final float x, final float y,
                               final String tag) {
        try {
            Path path = new Path();
            path.moveTo(x, y);
            path.lineTo(x, y);
            GestureDescription description = new GestureDescription.Builder()
                    .addStroke(new GestureDescription.StrokeDescription(
                            path, 0L, 110L))
                    .build();
            return dispatchGestureCovered(description,
                    new GestureResultCallback() {
                        @Override
                        public void onCompleted(
                                GestureDescription gestureDescription) {
                            diagTimed("Gesto de toque (" + tag
                                    + ") completado em (" + Math.round(x)
                                    + "," + Math.round(y) + ").");
                        }

                        @Override
                        public void onCancelled(
                                GestureDescription gestureDescription) {
                            diagTimed("Gesto de toque (" + tag
                                    + ") CANCELADO pelo sistema em ("
                                    + Math.round(x) + "," + Math.round(y)
                                    + ").");
                            if ("ensino".equals(tag)) {
                                teachGestureCancelled = true;
                            }
                        }
                    });
        } catch (Exception ignored) {
            return false;
        }
    }

    private boolean gesture(float fromX, float fromY, float toX, float toY,
                            long durationMs) {
        try {
            Path path = new Path();
            path.moveTo(fromX, fromY);
            path.lineTo(toX, toY);
            GestureDescription description = new GestureDescription.Builder()
                    .addStroke(new GestureDescription.StrokeDescription(
                            path, 0L, durationMs))
                    .build();
            return dispatchGestureCovered(description, null);
        } catch (Exception ignored) {
            return false;
        }
    }

    /**
     * Despacha um gesto da automação. Com a tela de carregamento
     * aberta, o gesto bateria nela (ela captura toque de propósito,
     * para o toque do usuário não cair cego no launcher/GameHub);
     * então a janela fica NÃO tocável só no instante do gesto — ela
     * continua na tela, opaca, cobrindo o corre — e volta a capturar
     * toque logo depois que o gesto completa/cancela. Sem a tela
     * (ensino, por exemplo), despacha direto como antes.
     */
    private boolean dispatchGestureCovered(
            final GestureDescription description,
            final GestureResultCallback callback) {
        if (!loadingShown || loadingState == LOADING_DISMISSING
                || loadingState == LOADING_NONE) {
            return dispatchGesture(description, callback, handler);
        }
        if (!loadingPassThroughLogged) {
            loadingPassThroughLogged = true;
            diagTimed("Gestos da automação passam por baixo da tela "
                    + "de carregamento (janela não tocável só no "
                    + "instante do gesto, sem sair da tela).");
        }
        passThroughCount++;
        final int generation = ++passThroughGeneration;
        setLoadingTouchable(false);
        // Um instante para o sistema aplicar a janela não tocável
        // antes de o gesto ser despachado para a tela de baixo.
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                if (pendingName.isEmpty()
                        && loadingState != LOADING_ACTIVE
                        && loadingState != LOADING_FAILED) {
                    // Cancelaram enquanto o gesto esperava: não toca.
                    restorePassThrough();
                    return;
                }
                boolean sent = false;
                try {
                    sent = dispatchGesture(description,
                            new GestureResultCallback() {
                                @Override public void onCompleted(
                                        GestureDescription g) {
                                    if (callback != null) {
                                        callback.onCompleted(g);
                                    }
                                    handler.postDelayed(new Runnable() {
                                        @Override public void run() {
                                            restorePassThrough();
                                        }
                                    }, 60L);
                                }
                                @Override public void onCancelled(
                                        GestureDescription g) {
                                    if (callback != null) {
                                        callback.onCancelled(g);
                                    }
                                    handler.postDelayed(new Runnable() {
                                        @Override public void run() {
                                            restorePassThrough();
                                        }
                                    }, 60L);
                                }
                            }, handler);
                } catch (Exception ignored) {
                }
                if (!sent) restorePassThrough();
            }
        }, 70L);
        // Rede de segurança: nunca deixar a janela não tocável presa
        // (só age se nenhum gesto mais novo estiver em andamento).
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                if (passThroughCount > 0
                        && generation == passThroughGeneration) {
                    passThroughCount = 0;
                    setLoadingTouchable(true);
                }
            }
        }, 3000L);
        return true;
    }

    // ------------------------------------------------------------ utilidades

    private static String firstNonEmpty(String a, String b) {
        if (a != null && !a.trim().isEmpty()) return a;
        return b != null ? b : "";
    }

    private static String textOf(CharSequence cs) {
        return cs != null ? cs.toString() : "";
    }

    private static long area(AccessibilityNodeInfo node) {
        Rect bounds = new Rect();
        node.getBoundsInScreen(bounds);
        long width = Math.max(0, bounds.width());
        long height = Math.max(0, bounds.height());
        return width == 0 || height == 0 ? Long.MAX_VALUE : width * height;
    }

    private static void recycle(AccessibilityNodeInfo node) {
        if (node == null) return;
        try {
            node.recycle();
        } catch (Exception ignored) {
        }
    }

    /** Minúsculas, sem acentos/pontuação/reticências, espaços simples. */
    static String normalize(String raw) {
        if (raw == null) return "";
        String n = raw.replace("…", " ").replace("...", " ");
        n = Normalizer.normalize(n, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
        n = n.toLowerCase(Locale.ROOT);
        n = n.replace("&", " and ").replace("'", "");
        n = n.replaceAll("[^a-z0-9]+", " ").trim().replaceAll("\\s+", " ");
        return n;
    }
}
