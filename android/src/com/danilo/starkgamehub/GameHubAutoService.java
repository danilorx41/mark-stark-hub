package com.danilo.starkgamehub;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.accessibilityservice.GestureDescription;
import android.app.ActivityOptions;
import android.app.PendingIntent;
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
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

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
 * v21 (desenho do usuário, depois de a detecção das v18-v20 seguir
 * falhando no aparelho dele): a tela calma sai no instante em que o
 * GameHub entra em primeiro plano; a automação continua por trás até
 * tocar em Jogar. Sem verificação de entrada, sem pendurar. E uma
 * bolinha de retorno discreta fica sobre o jogo/emulador/GameHub
 * aberto pelo M.A.R.K: tocar volta direto para a grade, sem passar
 * pelos recentes e sem matar o jogo; segurar esconde até a próxima
 * abertura; arrastar muda de canto. Ela só aparece na sessão aberta
 * pelo Hub e pode ser desligada nas configurações.
 * v22 (desenho do usuário): "modo console portátil" de sessão — ao
 * abrir jogo/app Android (e também emulador/GameHub) pelo M.A.R.K, a
 * sessão fica armada; se ele sair e cair na tela inicial do Android,
 * o serviço traz o M.A.R.K para a frente na hora, sem recentes; ao
 * chegar na grade, a sessão se desativa sozinha. Limite honesto: o
 * Android não deixa trocar o launcher padrão silenciosamente nem
 * desfazer sozinho, então isto não vira launcher padrão — é só a
 * chegada ao launcher sendo interceptada durante a sessão. Segurar
 * a bolinha desarma (escape para a tela inicial de verdade), trocar
 * para outro app ou abrir os recentes não puxa de volta, e no modo
 * console permanente nada é interceptado (o Início já é a grade).
 * v24 (relato do usuário): mesmo depois de voltar à grade, apertar
 * o botão Início caía no menu do Android, porque a sessão desarmava
 * ao chegar à grade. Agora a sessão NÃO desarma na grade: na grade,
 * Início intercepta e traz a grade de volta, repetidamente, até o
 * escape explícito (segurar a bolinha — visível também na grade
 * durante a sessão —, opção no menu ou desligar o liga/desliga).
 * Desistir de uma chegada ao launcher também não desarma mais: só
 * entra um respiro e a sessão continua para o próximo Home.
 * Mark 30: busca do aGBA corrigida (consultas em sequência,
 * "emerald4" vira "emerald", limpa e volta à lista se não achar)
 * e sair do jogo para a biblioteca do emulador volta à grade do
 * M.A.R.K, igual sair para a tela inicial.
 * Mark 29: correção da automação do aGBA (relato com print em
 * 2026-12-31: parava na biblioteca). O poll do modo console
 * removia os callbacks do poll do emulador a cada ciclo, então a
 * automação armada era cancelada antes de tocar no cartão. Agora
 * os polls são independentes, o toque no aGBA é gesto no
 * centro-esquerda do cartão (ele usa detectTapGestures, sem
 * semântica de clique) longe da engrenagem, com diagnóstico de
 * nós/coordenadas e um segundo toque se continuar na biblioteca.
 * Mark 28: aGBA (port não oficial do mGBA) aceito e preferido em
 * GBA/GBC/GB. A activity de jogo dele não é exportada na versão
 * atual, então a mesma automação entra pelo jogo na biblioteca
 * dele, sem o usuário clicar no emulador.
 * Mark 27: GBA Emulator: Retro Gameboy ignora a intent da ROM e
 * abre na tela inicial dele (relato do Mark 26). Automação separada
 * e limitada a esse pacote: procura o jogo já importado na
 * biblioteca dele pelo nome, toca nele e em Jogar/Continuar se
 * aparecer; nunca toca anúncio/compra/assinatura; se o jogo não
 * estiver importado, diz para escanear/importar uma vez.
 * Mark 25 (pedido do usuário: não curtiu a bolinha branca, quer
 * automático): bolinha removida; entrou num jogo, modo console;
 * saiu do jogo e voltou à grade, modo normal restaurado.
 * A tela calma do GameHub ganhou sinais redundantes simples (evento
 * de janela, checagem periódica do primeiro plano e a cadeia do
 * atalho), saída também a partir do estado de falha e teto curto —
 * sem voltar à detecção de entrada das v18-v20.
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
    // Sessão do modo console automático (Mark 25; sem bolinha).
    // As chaves return_ball_* ficam por compatibilidade de dados.
    private static final String KEY_RETURN_PKG = "return_ball_pkg";
    private static final String KEY_RETURN_NAME = "return_ball_name";
    private static final String KEY_RETURN_AT = "return_ball_at";
    // Liga/desliga e diagnóstico da sessão automática.
    private static final String KEY_PORTABLE_ENABLED =
            "portable_console_enabled";
    private static final String KEY_PORTABLE_DISARMED_AT =
            "portable_console_disarmed_at";
    private static final String KEY_PORTABLE_DIAG =
            "portable_console_diagnostic";
    // v23: "jogo visto" e pacote real persistem, para a sessao
    // sobreviver a reinicio do servico sem perder a interceptacao.
    private static final String KEY_PORTABLE_SAW_AT =
            "portable_console_saw_game_at";
    private static final String KEY_PORTABLE_ACTUAL_PKG =
            "portable_console_actual_pkg";
    // Mark 30: jogo de emulador já entrou; voltar dele para a
    // biblioteca do mesmo emulador retorna à grade do M.A.R.K.
    private static final String KEY_PORTABLE_EMU_PKG =
            "portable_console_emulator_pkg";
    private static final String KEY_PORTABLE_EMU_GAME_AT =
            "portable_console_emulator_game_at";
    // Mark 27: abertura no GBA Emulator: Retro Gameboy.
    private static final String KEY_RETRO_NAME = "retro_gameboy_name";
    private static final String KEY_RETRO_FILE = "retro_gameboy_file";
    private static final String KEY_RETRO_PKG = "retro_gameboy_pkg";
    private static final String KEY_RETRO_UNTIL = "retro_gameboy_until";
    private static final String KEY_RETRO_ARMED_AT =
            "retro_gameboy_armed_at";
    private static final String KEY_RETRO_DIAG = "retro_gameboy_diag";
    private static final String KEY_RETRO_KIND = "retro_gameboy_kind";
    private static final long RETRO_TIMEOUT_MS = 25000L;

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
    // v22: a busca do atalho pode levar ~8s e a reserva abre o
    // GameHub depois; 15s mostrava "não entrou" com a automação
    // ainda trabalhando — e, pior, a tela de falha ficava presa
    // mesmo quando o GameHub entrava logo depois (a saída só valia
    // no estado ativo). 20s para a mensagem, saída de qualquer
    // estado quando o GameHub entra.
    private static final long LOADING_SOFT_TIMEOUT_MS = 20000L;
    // Teto ABSOLUTO desde que a tela abriu (não reinicia a cada fase:
    // na v19 cada transição ganhava +60s e a cobertura podia passar
    // de 2 minutos). v22: teto curto e seguro — a tela calma cobre
    // só o corre do atalho; 35s é mais que qualquer abertura sadia e
    // garante que ela nunca fica presa sobre o jogo.
    private static final long LOADING_WATCHDOG_MS = 35000L;
    // Tempo para ler a falha e tocar em Copiar diagnóstico.
    private static final long LOADING_FAILED_DISMISS_MS = 14000L;
    // v22: checagem periódica curta do primeiro plano enquanto a
    // tela está ativa — rede de segurança se o evento de janela do
    // GameHub se perder (era um dos jeitos de a tela "não funcionar
    // direito": sem evento, ela só saía no teto).
    private static final long LOADING_POLL_MS = 400L;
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
    private long loadingShownAt = 0L;
    private long loadingForAttemptAt = 0L;
    private int loadingFadeGeneration = 0;
    // v21: depois que a tela sai (GameHub entrou), ela não volta na
    // mesma tentativa — checkNow chama showLoading a cada passo.
    private boolean loadingExitedForAttempt = false;
    private long loadingExitedAttemptAt = 0L;
    private String loadingExitReason = "";
    // v22: sinal que fez a tela sair (evento/checagem/cadeia), para
    // o diagnóstico dizer exatamente o que funcionou; e contenção
    // de tentativas de abrir a janela (falha não vira spam a cada
    // passo da automação).
    private String loadingExitSignal = "";
    private int loadingShowFailures = 0;
    private long loadingNextShowTryAt = 0L;
    private final Runnable loadingPoll = new Runnable() {
        @Override public void run() { pollLoadingForeground(); }
    };

    // Sessão automática aberta pelo Hub (Mark 25, sem bolinha).
    private String returnSessionPkg = "";
    private String returnSessionName = "";
    private long returnSessionAt = 0L;
    private String lastSeenForegroundPkg = "";
    private final Runnable portablePoll = new Runnable() {
        @Override public void run() { pollPortableSession(); }
    };
    // Estado da sessão automática (returnSessionPkg/At).
    private boolean portableArmed = false;
    private boolean portableSawGame = false;
    private long portableGameSeenAt = 0L;
    private int portableReturnAttempts = 0;
    private long portableReturnInFlightAt = 0L;
    private long portableReturnStartedAt = 0L;
    private String portableLastForeground = "";
    private String portableActualPkg = "";
    private boolean portableLauncherDiagDone = false;
    private boolean portableBlockedDiagDone = false;
    private boolean portableGiveUpToastShown = false;
    private long portableReturnCooldownUntil = 0L;
    private boolean portableArrivalFailed = false;
    private long portablePollAt = 0L;
    private String portableEmulatorPkg = "";
    private long portableEmulatorGameAt = 0L;
    private long portableEmulatorLibrarySince = 0L;
    private long portableEmulatorCheckAt = 0L;
    private boolean portableEmulatorLibrarySeen = false;
    // Janela mínima invisível durante o retorno (isenção BAL).
    private View returnOverlayView = null;
    private boolean returnOverlayShown = false;
    private final Runnable portableRecentsSearch = new Runnable() {
        @Override public void run() { searchRecentsForHubCard(); }
    };
    private final Runnable returnOverlayCleanup = new Runnable() {
        @Override public void run() { removeReturnOverlay(); }
    };
    private long nextHoldPollAt = 0L;
    // Verificação de entrada (v18): depois que a automação toca em
    // Jogar/atalho, confirmar que o jogo assumiu antes de tirar a tela.
    // Teto total da verificação (desde que ela começa); o relógio da
    // tentativa reinicia a cada novo toque em Jogar.
    private static final long VERIFY_TIMEOUT_MS = 34000L;
    // Eventos de janela e quadro em memória (v19).
    private String lastEventPkg = "";
    private String lastEventClass = "";
    private int lastEventType = 0;
    private long lastEventAt = 0L;
    private boolean windowChangedAfterPlay = false;
    private volatile int[] frameBaseline = null;
    private volatile int[] framePrevious = null;
    private volatile float frameDiff = -1f;
    private volatile float frameMotion = -1f;
    private volatile float frameDark = -1f;
    private volatile boolean frameUsable = false;
    private volatile long frameSeq = 0L;
    private volatile long frameCapturedAt = 0L;
    private boolean frameProbeLogged = false;
    private long lastFrameProbeAt = 0L;
    private volatile boolean frameProbeInFlight = false;
    // Cópia/escala do quadro fora da thread principal (na v19 era na
    // principal: bitmap em tela cheia a cada 1,6s travando a UI).
    private ExecutorService frameExecutor = null;
    private final GameEntryDetector entryDetector = new GameEntryDetector();
    private GameEntryDetector.SavedSignature entrySignature = null;
    private boolean verifyingEntry = false;
    private long verifyStartedAt = 0L;      // toque em Jogar da tentativa
    private long verifyTotalStartedAt = 0L; // início da verificação
    private long verifyLastDiagAt = 0L;
    private boolean verifyLastStrong = false;
    private boolean verifyLastWeakPlay = false;
    private int verifyRetries = 0;
    private long verifyLastRetryAt = 0L;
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
                    + "segurança (" + (LOADING_WATCHDOG_MS / 1000)
                    + "s desde que abriu).");
            diagConclusion("tela removida pelo teto de segurança; "
                    + "veja as últimas verificações abaixo.");
            if (loadingState == LOADING_DISMISSING) {
                removeLoadingNow();
            } else {
                hideLoading(400L);
            }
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


    // Mark 27: estado da abertura no Retro Gameboy.
    private String retroName = "";
    private String retroFile = "";
    private String retroPkg = "";
    private String retroKind = "retrogb"; // retrogb | agba
    private long retroArmedAt = 0L;
    private long retroUntil = 0L;
    private boolean retroSawEmulator = false;
    private long retroEmulatorSeenAt = 0L;
    private int retroStage = 0; // 0 procurar jogo, 1 jogo tocado
    private long retroGameTappedAt = 0L;
    private int retroGameTaps = 0;
    private long retroLastActionAt = 0L;
    private int retroScrolls = 0;
    private boolean retroTabTried = false;
    private boolean retroSearchTried = false;
    private boolean retroSearchTextSet = false;
    private int retroSearchQueryIndex = 0;
    private String retroSearchQuery = "";
    private long retroSearchQueryAt = 0L;
    private boolean retroSearchExhausted = false;
    private boolean retroSearchCleared = false;
    private boolean retroScanSeen = false;
    private String retroLastForeground = "";
    private long retroPollAt = 0L;
    private long retroLastNodeDiagAt = 0L;
    private long retroLeftAt = 0L;
    private final List<String> retroDiagLines =
            new ArrayList<String>();
    private final Runnable retroPoll = new Runnable() {
        @Override public void run() { pollRetroGameboy(); }
    };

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


    // -------------------------------------- Retro Gameboy (Mark 27)

    /**
     * Arma a entrada automática no GBA Emulator: Retro Gameboy.
     * Ele ignora a intent da ROM, então o serviço espera ele abrir,
     * procura o jogo já importado na biblioteca dele pelo nome do
     * jogo/arquivo e toca nele (e em Jogar/Continuar, se aparecer).
     * Só age nesse pacote, por poucos segundos, e nunca toca em
     * anúncio, compra ou assinatura.
     */
    static void armRetroGameboy(Context context, String gameName,
                                String fileName, String pkg) {
        armRetroGameboy(context, gameName, fileName, pkg, "retrogb");
    }

    static void armRetroGameboy(Context context, String gameName,
                                String fileName, String pkg,
                                String kind) {
        if (gameName == null || gameName.trim().isEmpty()
                || pkg == null || pkg.isEmpty()) return;
        long now = System.currentTimeMillis();
        context.getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putString(KEY_RETRO_NAME, gameName.trim())
                .putString(KEY_RETRO_FILE,
                        fileName != null ? fileName.trim() : "")
                .putString(KEY_RETRO_PKG, pkg)
                .putString(KEY_RETRO_KIND,
                        kind != null ? kind : "retrogb")
                .putLong(KEY_RETRO_ARMED_AT, now)
                .putLong(KEY_RETRO_UNTIL, now + RETRO_TIMEOUT_MS)
                .apply();
        final GameHubAutoService svc = instance;
        if (svc != null) {
            svc.handler.post(new Runnable() {
                @Override public void run() {
                    svc.loadRetroGameboy();
                }
            });
        }
    }

    private void loadRetroGameboy() {
        SharedPreferences prefs =
                getSharedPreferences(PREFS, MODE_PRIVATE);
        String name = prefs.getString(KEY_RETRO_NAME, "");
        String pkg = prefs.getString(KEY_RETRO_PKG, "");
        long until = prefs.getLong(KEY_RETRO_UNTIL, 0L);
        long armedAt = prefs.getLong(KEY_RETRO_ARMED_AT, 0L);
        if (name == null || name.isEmpty() || pkg == null
                || pkg.isEmpty()
                || until < System.currentTimeMillis()) {
            if (!retroName.isEmpty()
                    && until < System.currentTimeMillis()
                    && until == retroUntil) {
                finishRetroGameboy(false,
                        "tempo esgotado esperando o emulador");
            } else {
                retroName = "";
                retroPkg = "";
                retroUntil = 0L;
                handler.removeCallbacks(retroPoll);
            }
            return;
        }
        if (name.equals(retroName) && pkg.equals(retroPkg)
                && until == retroUntil) {
            scheduleRetroPoll(0L);
            return;
        }
        retroName = name;
        retroFile = prefs.getString(KEY_RETRO_FILE, "");
        if (retroFile == null) retroFile = "";
        retroPkg = pkg;
        retroKind = prefs.getString(KEY_RETRO_KIND, "retrogb");
        if (retroKind == null || retroKind.isEmpty()) {
            retroKind = "retrogb";
        }
        retroArmedAt = armedAt > 0L ? armedAt
                : System.currentTimeMillis();
        retroUntil = until;
        retroSawEmulator = false;
        retroEmulatorSeenAt = 0L;
        retroStage = 0;
        retroGameTappedAt = 0L;
        retroGameTaps = 0;
        retroLastActionAt = 0L;
        retroScrolls = 0;
        retroTabTried = false;
        retroSearchTried = false;
        retroSearchTextSet = false;
        retroSearchQueryIndex = 0;
        retroSearchQuery = "";
        retroSearchQueryAt = 0L;
        retroSearchExhausted = false;
        retroSearchCleared = false;
        retroScanSeen = false;
        retroLastForeground = "";
        retroLeftAt = 0L;
        retroPollAt = 0L;
        retroLastNodeDiagAt = 0L;
        retroDiagLines.clear();
        String when = new SimpleDateFormat("dd/MM HH:mm", Locale.ROOT)
                .format(new Date());
        retroDiagLines.add("agba".equals(retroKind)
                ? "M.A.R.K — aGBA (última abertura)"
                : "M.A.R.K — Retro Gameboy (última abertura)");
        retroDiagLines.add(when + " · jogo: " + retroName
                + (retroFile.isEmpty() ? ""
                        : " · arquivo: " + retroFile)
                + " · pacote: " + retroPkg);
        retroDiag("Automação armada: procurar o jogo na biblioteca "
                + "do emulador e tocar nele.");
        // Mark 31: poll imediato; o evento de janela do emulador
        // também reagenda para agora, sem esperar o próximo ciclo.
        scheduleRetroPoll(0L);
    }

    private void scheduleRetroPoll(long delayMs) {
        if (retroName.isEmpty()) return;
        long when = System.currentTimeMillis() + delayMs;
        // Coalescer sem adiar: eventos de conteúdo em tempestade
        // (scan/progresso do emulador) não podem empurrar o poll
        // para sempre, como acontecia com remove+post a cada evento.
        if (retroPollAt > System.currentTimeMillis()
                && retroPollAt <= when) {
            return;
        }
        handler.removeCallbacks(retroPoll);
        retroPollAt = when;
        handler.postDelayed(retroPoll, delayMs);
    }

    private void retroDiag(String line) {
        long base = retroArmedAt > 0L ? retroArmedAt
                : System.currentTimeMillis();
        String stamped = "- [" + (System.currentTimeMillis() - base)
                + "ms] " + line;
        if (!retroDiagLines.isEmpty()
                && retroDiagLines.get(retroDiagLines.size() - 1)
                        .equals(stamped)) {
            return;
        }
        retroDiagLines.add(stamped);
        while (retroDiagLines.size() > 50) {
            retroDiagLines.remove(2);
        }
        StringBuilder sb = new StringBuilder();
        for (String l : retroDiagLines) sb.append(l).append('\n');
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putString(KEY_RETRO_DIAG, sb.toString().trim())
                .apply();
    }

    private void finishRetroGameboy(boolean success, String reason) {
        if (retroName.isEmpty()) return;
        String name = retroName;
        String pkg = retroPkg;
        if (success) markEmulatorGameEntered(pkg, name);
        long totalMs = System.currentTimeMillis() - retroArmedAt;
        retroDiag("Tempos: emulador na frente em "
                + (retroEmulatorSeenAt > 0L
                        ? (retroEmulatorSeenAt - retroArmedAt)
                                + "ms"
                        : "não visto")
                + ", toque no jogo em "
                + (retroGameTappedAt > 0L
                        ? (retroGameTappedAt - retroArmedAt) + "ms"
                        : "sem toque")
                + ", total " + totalMs + "ms.");
        retroDiag(success
                ? "Resultado: tocou no jogo dentro do emulador"
                        + (retroGameTaps > 0
                                ? " (" + retroGameTaps + " toque(s))"
                                : "")
                        + "; entrada no jogo é do emulador."
                : "Resultado: não entrou sozinho (" + reason + ").");
        retroName = "";
        retroFile = "";
        retroPkg = "";
        retroUntil = 0L;
        retroPollAt = 0L;
        handler.removeCallbacks(retroPoll);
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .remove(KEY_RETRO_NAME).remove(KEY_RETRO_FILE)
                .remove(KEY_RETRO_PKG).remove(KEY_RETRO_UNTIL)
                .remove(KEY_RETRO_ARMED_AT).apply();
        if (!success) {
            String text;
            if (reason != null && reason.contains("importado")) {
                text = "agba".equals(retroKind)
                        ? "Não achei \"" + name + "\" na biblioteca "
                                + "do aGBA, senhor Stark. Abra ele uma "
                                + "vez, em Settings \u2192 ROM folders "
                                + "aponte a pasta dos jogos de GBA/GBC/GB, "
                                + "e depois abra pelo M.A.R.K de novo."
                        : "Não achei \"" + name + "\" na biblioteca "
                                + "desse emulador, senhor Stark. Abra ele "
                                + "uma vez, toque em Scan Games / escanear "
                                + "para importar a pasta dos jogos, e "
                                + "depois abra pelo M.A.R.K de novo.";
            } else if (reason != null
                    && reason.contains("saiu do emulador")) {
                text = null; // ele mesmo saiu: sem aviso
            } else {
                text = "agba".equals(retroKind)
                        ? "Não consegui entrar em \"" + name
                                + "\" no aGBA. Confira se a pasta do "
                                + "jogo está em Settings \u2192 ROM "
                                + "folders dele. Diagnóstico no M.A.R.K, "
                                + "em Configurações."
                        : "Não consegui entrar em \"" + name
                                + "\" nesse emulador. Se ele ainda não "
                                + "importou o jogo, abra o emulador uma vez "
                                + "e escaneie a pasta (Scan Games). "
                                + "Diagnóstico no M.A.R.K, em Configurações.";
            }
            if (text != null) {
                Toast.makeText(this, text, Toast.LENGTH_LONG).show();
            }
        }
    }

    private void pollRetroGameboy() {
        retroPollAt = 0L;
        if (retroName.isEmpty()) return;
        long now = System.currentTimeMillis();
        if (now > retroUntil) {
            finishRetroGameboy(false, retroStage == 1
                    ? "tocou no jogo, mas a tela de jogar não "
                            + "confirmou a entrada"
                    : "jogo não achado na biblioteca dele "
                            + "(pode não estar importado)");
            return;
        }
        AccessibilityNodeInfo root = foregroundRoot();
        String fg = "";
        if (root != null) {
            CharSequence cs = root.getPackageName();
            fg = cs != null ? cs.toString() : "";
        }
        try {
            if (!fg.equals(retroLastForeground)) {
                retroLastForeground = fg;
                retroDiag("Primeiro plano: "
                        + (fg.isEmpty() ? "(nenhum)" : fg) + ".");
            }
            if (!retroPkg.equals(fg)) {
                // Ainda abrindo, ou o usuário saiu: cancelar se já
                // tinha visto o emulador e ele ficou fora dele.
                if (retroSawEmulator) {
                    if (retroLeftAt == 0L) retroLeftAt = now;
                    if (now - retroLeftAt > 1500L
                            && !fg.equals("com.android.systemui")) {
                        finishRetroGameboy(false,
                                "saiu do emulador antes de entrar "
                                        + "no jogo");
                        return;
                    }
                } else if (now - retroArmedAt > 10000L) {
                    finishRetroGameboy(false,
                            "o emulador não veio para a frente");
                    return;
                }
                // Mark 31: enquanto o emulador abre, conferir em
                // ciclos curtos; depois relaxar para não gastar CPU.
                scheduleRetroPoll(now - retroArmedAt < 3000L
                        ? 60L : 200L);
                return;
            }
            retroLeftAt = 0L;
            if (!retroSawEmulator) {
                retroSawEmulator = true;
                retroEmulatorSeenAt = now;
                retroDiag("Emulador na frente; procurando \""
                        + retroName + "\" na biblioteca dele.");
            }
            List<AccessibilityNodeInfo> nodes = collect(root);
            try {
                if (retroStage == 1) {
                    stepRetroAfterGameTap(nodes, now);
                } else {
                    stepRetroFindGame(root, nodes, now);
                }
            } finally {
                for (AccessibilityNodeInfo node : nodes) {
                    recycle(node);
                }
            }
        } catch (Exception e) {
            retroDiag("Erro na automação: "
                    + e.getClass().getSimpleName() + ".");
            scheduleRetroPoll(400L);
        } finally {
            recycle(root);
        }
    }

    /** Etapa 0: achar o jogo na biblioteca dele e tocar. */
    private void stepRetroFindGame(AccessibilityNodeInfo root,
                                   List<AccessibilityNodeInfo> nodes,
                                   long now) {
        if (!retroScanSeen) {
            for (AccessibilityNodeInfo node : nodes) {
                if (!node.isVisibleToUser()) continue;
                String t = RetroGameboyPolicy.normalize(
                        textOf(node.getText()));
                String d = RetroGameboyPolicy.normalize(
                        textOf(node.getContentDescription()));
                if (RetroGameboyPolicy.isScanLabel(t)
                        || RetroGameboyPolicy.isScanLabel(d)) {
                    retroScanSeen = true;
                    retroDiag("Tela dele mostra escanear/importar; "
                            + "o jogo pode ainda não estar "
                            + "importado.");
                    break;
                }
            }
        }
        NodeMatch game = findRetroGame(nodes);
        if (game != null) {
            if (retroGameTaps > 0
                    && now - retroLastActionAt < 350L) {
                scheduleRetroPoll(80L);
                return;
            }
            retroLastActionAt = now;
            retroDiag("Achou o jogo na tela (\"" + game.label
                    + "\", casamento " + game.score + ", nós "
                    + nodes.size() + "); tocando no cartão.");
            if (tapRetroGame(game)) {
                retroStage = 1;
                retroGameTappedAt = now;
                retroGameTaps++;
                scheduleRetroPoll(120L);
            } else {
                retroDiag("O toque no jogo não foi aceito.");
                scheduleRetroPoll(200L);
            }
            return;
        }
        if (now - retroLastNodeDiagAt > 4000L) {
            retroLastNodeDiagAt = now;
            retroDiag("Jogo ainda não achado; nós visíveis: "
                    + retroNodeSample(nodes) + ".");
        }
        // Jogo não visível: aba da biblioteca, busca dele, rolagem —
        // nessa ordem, um passo por vez, sem inventar UI.
        if (now - retroLastActionAt < 350L) {
            scheduleRetroPoll(80L);
            return;
        }
        if (!retroTabTried) {
            NodeMatch tab = findRetroTab(nodes);
            if (tab != null) {
                retroTabTried = true;
                retroLastActionAt = now;
                retroDiag("Jogo não visível; abrindo a aba \""
                        + tab.label + "\" dele.");
                tap(tab.node);
                scheduleRetroPoll(150L);
                return;
            }
            retroTabTried = true;
        }
        if (tryRetroSearch(nodes, now)) return;
        if (retroScrolls < 4 && scroll(root, nodes, false)) {
            retroScrolls++;
            retroLastActionAt = now;
            retroDiag("Rolando a lista dele (" + retroScrolls
                    + ") procurando o jogo.");
            scheduleRetroPoll(250L);
            return;
        }
        // Sem jogo, sem rolagem: se a tela pede escanear, o jogo
        // ainda não foi importado — dizer isso em vez de fingir.
        if (retroScanSeen
                && now - retroEmulatorSeenAt > 4000L) {
            finishRetroGameboy(false,
                    "jogo não importado na biblioteca dele "
                            + "(tela de escanear visível)");
            return;
        }
        if (now - retroEmulatorSeenAt > 16000L) {
            finishRetroGameboy(false,
                    "jogo não achado na biblioteca dele "
                            + "(pode não estar importado)");
            return;
        }
        scheduleRetroPoll(200L);
    }

    /** Etapa 1: depois do toque no jogo, Jogar/Continuar se houver. */
    private void stepRetroAfterGameTap(
            List<AccessibilityNodeInfo> nodes, long now) {
        NodeMatch play = findRetroPlay(nodes);
        if (play != null && now - retroLastActionAt >= 120L) {
            retroLastActionAt = now;
            retroDiag("Achou \"" + play.label + "\"; tocando.");
            if (tap(play.node)) {
                handler.postDelayed(new Runnable() {
                    @Override public void run() {
                        if (!retroName.isEmpty()
                                && retroStage == 1) {
                            finishRetroGameboy(true, "");
                        }
                    }
                }, 500L);
                scheduleRetroPoll(600L);
                return;
            }
        }
        boolean gameStillListed = findRetroGame(nodes) != null;
        long sinceTap = now - retroGameTappedAt;
        if (!gameStillListed && sinceTap > 600L) {
            retroDiag("A lista saiu da tela depois do toque; "
                    + "jogo abrindo.");
            finishRetroGameboy(true, "");
            return;
        }
        if (gameStillListed && sinceTap > 1200L
                && retroGameTaps < 2
                && now - retroLastActionAt >= 500L) {
            NodeMatch game = findRetroGame(nodes);
            if (game != null) {
                retroLastActionAt = now;
                retroGameTappedAt = now;
                retroGameTaps++;
                retroDiag("Jogo continuava na biblioteca; tocando "
                        + "de novo no cartão (\"" + game.label
                        + "\", casamento " + game.score + ").");
                tapRetroGame(game);
                scheduleRetroPoll(200L);
                return;
            }
        }
        if (sinceTap > 12000L) {
            finishRetroGameboy(false,
                    "tocou no jogo, mas ele continuou na lista "
                            + "dele (anúncio ou tela dele na frente?)");
            return;
        }
        scheduleRetroPoll(100L);
    }

    private NodeMatch findRetroGame(
            List<AccessibilityNodeInfo> nodes) {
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
            int score = RetroGameboyPolicy.gameScore(combined,
                    retroName, retroFile);
            if (score < 86) continue;
            if (screenArea > 0 && area(node) > screenArea * 7 / 10
                    && score < 94) continue;
            if (best == null || score > best.score
                    || (score == best.score
                            && area(node) < area(best.node))) {
                best = new NodeMatch();
                best.node = node;
                best.score = score;
                best.label = own.isEmpty() ? retroName : own.trim();
            }
        }
        return best;
    }


    /**
     * Toca no jogo dentro do emulador. No aGBA o cartão da lista usa
     * detectTapGestures (sem semântica de clique), então ACTION_CLICK
     * não entra: o toque é gesto de acessibilidade no
     * centro-esquerda do cartão (ícone/título), longe da engrenagem
     * da direita. No Retro Gameboy mantém o toque por nó.
     */
    private boolean tapRetroGame(NodeMatch game) {
        if (!"agba".equals(retroKind)) return tap(game.node);
        Rect nodeBounds = new Rect();
        game.node.getBoundsInScreen(nodeBounds);
        Rect card = retroCardBounds(game.node, nodeBounds);
        Rect target = card != null ? card : nodeBounds;
        if (target.width() <= 0 || target.height() <= 0) {
            retroDiag("Cartão sem coordenadas; toque impossível.");
            return false;
        }
        DisplayMetrics dm = getResources().getDisplayMetrics();
        float x;
        float y;
        if (card != null && card.width() > dm.widthPixels * 55 / 100) {
            // Lista: ícone/título à esquerda, engrenagem à direita.
            x = card.left + card.width() * 0.30f;
            y = card.centerY();
        } else if (card != null) {
            // Grade de capas: arte na parte de cima do cartão.
            x = card.left + card.width() * 0.40f;
            y = card.top + card.height() * 0.35f;
        } else {
            x = nodeBounds.left + nodeBounds.width() * 0.35f;
            y = nodeBounds.centerY();
        }
        retroDiag("Toque no cartão: nó " + rectText(nodeBounds)
                + (card != null ? ", cartão " + rectText(card) : "")
                + ", gesto em (" + Math.round(x) + ","
                + Math.round(y) + ").");
        return retroGestureTap(x, y);
    }

    /**
     * Sobe pelos ancestrais até o cartão: largo o bastante, altura
     * de cartão (não a lista/tela inteira) e contendo o título.
     * Escolhe o ancestral mais largo que ainda é cartão.
     */
    private Rect retroCardBounds(AccessibilityNodeInfo node,
                                 Rect nodeBounds) {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        Rect best = null;
        AccessibilityNodeInfo current = node.getParent();
        for (int depth = 0; depth < 8 && current != null; depth++) {
            Rect b = new Rect();
            current.getBoundsInScreen(b);
            boolean cardLike = b.width() >= dm.widthPixels * 35 / 100
                    && b.height() >= dm.heightPixels * 5 / 100
                    && b.height() <= dm.heightPixels * 45 / 100
                    && b.contains(nodeBounds.centerX(),
                            nodeBounds.centerY());
            if (cardLike && (best == null
                    || b.width() > best.width())) {
                best = new Rect(b);
            }
            AccessibilityNodeInfo parent = current.getParent();
            recycle(current);
            current = parent;
        }
        if (current != null) recycle(current);
        return best;
    }

    private boolean retroGestureTap(final float x, final float y) {
        try {
            Path path = new Path();
            path.moveTo(x, y);
            path.lineTo(x, y);
            GestureDescription description =
                    new GestureDescription.Builder()
                            .addStroke(new GestureDescription
                                    .StrokeDescription(path, 0L, 120L))
                            .build();
            return dispatchGesture(description,
                    new GestureResultCallback() {
                        @Override
                        public void onCompleted(
                                GestureDescription g) {
                            retroDiag("Gesto no cartão completado "
                                    + "em (" + Math.round(x) + ","
                                    + Math.round(y) + ").");
                        }

                        @Override
                        public void onCancelled(
                                GestureDescription g) {
                            retroDiag("Gesto no cartão CANCELADO "
                                    + "pelo sistema em ("
                                    + Math.round(x) + ","
                                    + Math.round(y) + ").");
                        }
                    }, handler);
        } catch (Exception e) {
            retroDiag("Gesto no cartão falhou: "
                    + e.getClass().getSimpleName() + ".");
            return false;
        }
    }

    private static String rectText(Rect r) {
        return "[" + r.left + "," + r.top + " " + r.width() + "x"
                + r.height() + "]";
    }

    /** Amostra curta dos textos visíveis, para o diagnóstico. */
    private String retroNodeSample(
            List<AccessibilityNodeInfo> nodes) {
        StringBuilder sb = new StringBuilder();
        sb.append(nodes.size()).append(" nós; ");
        int shown = 0;
        for (AccessibilityNodeInfo node : nodes) {
            if (shown >= 6) break;
            if (!node.isVisibleToUser()) continue;
            String label = firstNonEmpty(textOf(node.getText()),
                    textOf(node.getContentDescription())).trim();
            if (label.isEmpty() || label.length() > 60) continue;
            if (shown > 0) sb.append(" | ");
            sb.append('"').append(label).append('"');
            shown++;
        }
        if (shown == 0) sb.append("(sem texto visível)");
        return sb.toString();
    }

    private boolean retroSearchPlaceholderSeen(
            List<AccessibilityNodeInfo> nodes) {
        for (AccessibilityNodeInfo node : nodes) {
            if (!node.isVisibleToUser()) continue;
            String t = RetroGameboyPolicy.normalize(
                    textOf(node.getText()));
            String d = RetroGameboyPolicy.normalize(
                    textOf(node.getContentDescription()));
            if (RetroGameboyPolicy.isSearchLabel(t)
                    || RetroGameboyPolicy.isSearchLabel(d)) {
                return true;
            }
        }
        return false;
    }

    private NodeMatch findRetroPlay(
            List<AccessibilityNodeInfo> nodes) {
        NodeMatch best = null;
        for (AccessibilityNodeInfo node : nodes) {
            if (!node.isVisibleToUser() || !node.isEnabled()) continue;
            String text = RetroGameboyPolicy.normalize(
                    textOf(node.getText()));
            String desc = RetroGameboyPolicy.normalize(
                    textOf(node.getContentDescription()));
            String label = "";
            if (RetroGameboyPolicy.isPlayLabel(text)) {
                label = textOf(node.getText());
            } else if (RetroGameboyPolicy.isPlayLabel(desc)) {
                label = textOf(node.getContentDescription());
            } else {
                continue;
            }
            if (best == null || area(node) < area(best.node)) {
                best = new NodeMatch();
                best.node = node;
                best.score = 100;
                best.label = label.trim();
            }
        }
        return best;
    }

    private NodeMatch findRetroTab(
            List<AccessibilityNodeInfo> nodes) {
        String[] preferred = {"added games", "jogos adicionados",
                "my games", "meus jogos", "library", "biblioteca",
                "all games", "todos os jogos", "all platforms",
                "todas las plataformas", "toutes les plateformes"};
        for (String wanted : preferred) {
            for (AccessibilityNodeInfo node : nodes) {
                if (!node.isVisibleToUser() || !node.isEnabled()
                        || node.isEditable() || node.isSelected()) {
                    continue;
                }
                String text = RetroGameboyPolicy.normalize(
                        textOf(node.getText()));
                String desc = RetroGameboyPolicy.normalize(
                        textOf(node.getContentDescription()));
                if (text.equals(wanted) || desc.equals(wanted)) {
                    NodeMatch match = new NodeMatch();
                    match.node = node;
                    match.score = 100;
                    match.label = firstNonEmpty(
                            textOf(node.getText()),
                            textOf(node.getContentDescription()))
                            .trim();
                    return match;
                }
            }
        }
        return null;
    }

    /**
     * Busca da biblioteca dele, se existir um campo/botão claro de
     * buscar jogo. Só é chamada quando o jogo NÃO está visível na
     * lista. Consultas em sequência (Mark 30): "emerald4" vira
     * "emerald"; se uma consulta der "No games found", tenta a
     * próxima e, acabando, limpa o campo e volta à lista completa
     * em vez de deixar a tela vazia. Retorna true se fez um passo
     * (quem chama agenda o próximo).
     */
    private boolean tryRetroSearch(
            List<AccessibilityNodeInfo> nodes, long now) {
        String[] queries = "agba".equals(retroKind)
                ? RetroGameboyPolicy.searchQueries(
                        retroName, retroFile)
                : new String[]{RetroGameboyPolicy
                        .cleanTitle(retroName)};
        if (queries.length == 0 || queries[0].isEmpty()) {
            queries = new String[]{RetroGameboyPolicy
                    .cleanTitle(retroFile)};
        }
        if (queries.length == 0 || queries[0].isEmpty()) {
            return false;
        }
        boolean noGames = retroNoGamesVisible(nodes);
        // Campo editável de busca já aberto: escrever/corrigir.
        for (AccessibilityNodeInfo node : nodes) {
            if (!node.isVisibleToUser() || !node.isEnabled()) continue;
            String hint = RetroGameboyPolicy.normalize(
                    textOf(node.getHintText()) + " "
                            + textOf(node.getContentDescription()));
            boolean editable = node.isEditable()
                    || textOf(node.getClassName())
                            .toLowerCase(Locale.ROOT)
                            .contains("edittext");
            Rect eb = new Rect();
            node.getBoundsInScreen(eb);
            boolean topField = eb.top >= 0 && eb.top
                    < getResources().getDisplayMetrics()
                            .heightPixels / 4;
            String current = RetroGameboyPolicy.normalize(
                    textOf(node.getText()));
            // aGBA: campo no topo com placeholder "Search games"
            // (texto irmão). Depois de escrever, o placeholder some:
            // o campo continua sendo o de busca se já buscamos ou
            // se ele tem texto.
            boolean agbaField = "agba".equals(retroKind)
                    && topField
                    && (retroSearchPlaceholderSeen(nodes)
                            || retroSearchTried
                            || !current.isEmpty());
            if (!editable
                    || !(RetroGameboyPolicy.isSearchLabel(hint)
                            || agbaField)) {
                continue;
            }
            if (retroSearchCleared) return false;
            if (retroSearchExhausted) {
                // Consultas acabaram sem achar: limpar e voltar à
                // lista completa para tocar/rolar nela.
                if (current.isEmpty()) {
                    retroSearchCleared = true;
                    return false;
                }
                setRetroSearchText(node, "");
                retroSearchCleared = true;
                retroLastActionAt = now;
                retroDiag("Busca dele sem resultado; limpando o "
                        + "campo e voltando à lista completa.");
                scheduleRetroPoll(250L);
                return true;
            }
            String wanted = queries[Math.min(
                    retroSearchQueryIndex, queries.length - 1)];
            if (current.equals(wanted)) {
                // Consulta atual posta: esperar o filtro agir. Se
                // deu "No games found" ou demorou sem o jogo
                // aparecer, passar para a próxima consulta.
                if (!noGames
                        && now - retroSearchQueryAt < 900L) {
                    scheduleRetroPoll(120L);
                    return true;
                }
                retroDiag("Busca \"" + wanted + "\" não achou o "
                        + "jogo" + (noGames
                                ? " (\"No games found\")" : "")
                        + ".");
                if (retroSearchQueryIndex + 1 < queries.length) {
                    retroSearchQueryIndex++;
                    wanted = queries[retroSearchQueryIndex];
                } else {
                    retroSearchExhausted = true;
                    scheduleRetroPoll(80L);
                    return true;
                }
            }
            // Campo vazio ou com consulta errada herdada (ex.:
            // "emerald4" de uma tentativa anterior): corrigir.
            boolean ok = setRetroSearchText(node, wanted);
            retroSearchTextSet = true;
            retroSearchTried = true;
            retroSearchQuery = wanted;
            retroSearchQueryAt = now;
            retroLastActionAt = now;
            retroDiag("Busca dele: escreveu \"" + wanted + "\""
                    + (ok ? "." : " (o campo recusou o texto)."));
            scheduleRetroPoll(200L);
            return true;
        }
        if (retroSearchTried || retroSearchExhausted) return false;
        // Botão claro de buscar jogo (não busca genérica da web).
        for (AccessibilityNodeInfo node : nodes) {
            if (!node.isVisibleToUser() || !node.isEnabled()
                    || node.isEditable()) continue;
            String text = RetroGameboyPolicy.normalize(
                    textOf(node.getText()));
            String desc = RetroGameboyPolicy.normalize(
                    textOf(node.getContentDescription()));
            boolean clearSearch = text.equals("search games")
                    || text.equals("buscar jogos")
                    || text.equals("search game")
                    || text.equals("buscar jogo")
                    || desc.equals("search games")
                    || desc.equals("buscar jogos")
                    || desc.equals("search game")
                    || desc.equals("buscar jogo");
            // "Search" sozinho só vale como descrição de ícone
            // pequeno, típico da biblioteca dele.
            boolean iconSearch = (desc.equals("search")
                    || desc.equals("buscar"))
                    && text.isEmpty();
            if (clearSearch || iconSearch) {
                if (RetroGameboyPolicy.isForbiddenAction(text)
                        || RetroGameboyPolicy
                                .isForbiddenAction(desc)) {
                    continue;
                }
                retroSearchTried = true;
                retroLastActionAt = now;
                retroDiag("Abrindo a busca da biblioteca dele.");
                tap(node);
                scheduleRetroPoll(200L);
                return true;
            }
        }
        retroSearchTried = true;
        return false;
    }

    private boolean setRetroSearchText(
            AccessibilityNodeInfo node, String query) {
        Bundle args = new Bundle();
        args.putCharSequence(
                AccessibilityNodeInfo
                        .ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                query);
        try {
            node.performAction(
                    AccessibilityNodeInfo.ACTION_FOCUS);
            return node.performAction(
                    AccessibilityNodeInfo.ACTION_SET_TEXT, args);
        } catch (Exception ignored) {
            return false;
        }
    }

    private boolean retroNoGamesVisible(
            List<AccessibilityNodeInfo> nodes) {
        for (AccessibilityNodeInfo node : nodes) {
            if (!node.isVisibleToUser()) continue;
            String t = RetroGameboyPolicy.normalize(
                    textOf(node.getText()));
            String d = RetroGameboyPolicy.normalize(
                    textOf(node.getContentDescription()));
            if (t.equals("no games found")
                    || d.equals("no games found")
                    || t.equals("nenhum jogo encontrado")
                    || d.equals("nenhum jogo encontrado")) {
                return true;
            }
        }
        return false;
    }

    // -------------------------------------- modo console automático

    /** Ligado por padrão; o estado mostrado é o salvo de verdade. */
    static boolean isPortableConsoleEnabled(Context context) {
        return context.getSharedPreferences(PREFS, MODE_PRIVATE)
                .getBoolean(KEY_PORTABLE_ENABLED, true);
    }

    static void setPortableConsoleEnabled(Context context,
                                          boolean enabled) {
        context.getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putBoolean(KEY_PORTABLE_ENABLED, enabled).apply();
        final GameHubAutoService svc = instance;
        if (svc != null) {
            svc.handler.post(new Runnable() {
                @Override public void run() {
                    if (!enabled) {
                        svc.disarmPortableConsole(
                                "desligado nas configurações");
                        svc.clearReturnSession();
                    } else {
                        svc.loadReturnSession();
                        svc.schedulePortablePoll(250L);
                    }
                }
            });
        }
    }

    /**
     * Diagnóstico da última sessão automática (armar, jogo em
     * primeiro plano, chegada ao launcher, retorno, desarme),
     * anexado ao diagnóstico da abertura para o usuário copiar.
     */
    static String portableDiagnosticText(Context context) {
        String text = context.getSharedPreferences(PREFS, MODE_PRIVATE)
                .getString(KEY_PORTABLE_DIAG, "");
        return text != null ? text.trim() : "";
    }

    private void portableDiag(String line) {
        long base = returnSessionAt > 0L ? returnSessionAt
                : System.currentTimeMillis();
        String stamped = "- [" + (System.currentTimeMillis() - base)
                + "ms] " + line;
        SharedPreferences prefs =
                getSharedPreferences(PREFS, MODE_PRIVATE);
        String old = prefs.getString(KEY_PORTABLE_DIAG, "");
        StringBuilder sb = new StringBuilder();
        if (old != null && !old.trim().isEmpty()) {
            String[] lines = old.trim().split("\n");
            // Anel curto: cabeçalho + últimas linhas da sessão.
            int from = Math.max(1, lines.length - 40);
            sb.append(lines[0]).append('\n');
            for (int i = from; i < lines.length; i++) {
                sb.append(lines[i]).append('\n');
            }
        } else {
            sb.append("M.A.R.K — modo console portátil "
                    + "(última sessão)\n");
        }
        sb.append(stamped);
        prefs.edit().putString(KEY_PORTABLE_DIAG, sb.toString())
                .apply();
    }

    private void portableDiagReset(String pkg, String name) {
        String when = new SimpleDateFormat("dd/MM HH:mm", Locale.ROOT)
                .format(new Date());
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putString(KEY_PORTABLE_DIAG,
                        "M.A.R.K — modo console portátil "
                                + "(última sessão)\n" + when
                                + " · jogo: "
                                + (name != null && !name.isEmpty()
                                        ? name : pkg)
                                + " (" + pkg + ")")
                .apply();
    }

    /** Desarma a sessão automática. */
    private void disarmPortableConsole(String reason) {
        if (!portableArmed && portableReturnInFlightAt == 0L) return;
        portableArmed = false;
        portableReturnInFlightAt = 0L;
        portableReturnStartedAt = 0L;
        portableReturnAttempts = 0;
        portableReturnCooldownUntil = 0L;
        handler.removeCallbacks(portableRecentsSearch);
        removeReturnOverlay();
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putLong(KEY_PORTABLE_DISARMED_AT,
                        System.currentTimeMillis())
                .apply();
        portableDiag("Modo console portátil desativado: " + reason
                + ".");
    }

    /**
     * Registra que o Hub abriu este pacote e arma, sozinho, o
     * modo console automático desta sessão (Mark 25, sem bolinha).
     */
    static void armPortableConsole(Context context, String pkg, String name) {
        if (pkg == null || pkg.isEmpty()
                || pkg.equals(context.getPackageName())) return;
        long now = System.currentTimeMillis();
        context.getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putString(KEY_RETURN_PKG, pkg)
                .putString(KEY_RETURN_NAME, name != null ? name : "")
                .putLong(KEY_RETURN_AT, now)
                .remove(KEY_PORTABLE_DISARMED_AT)
                .remove(KEY_PORTABLE_SAW_AT)
                .remove(KEY_PORTABLE_ACTUAL_PKG)
                .remove(KEY_PORTABLE_EMU_PKG)
                .remove(KEY_PORTABLE_EMU_GAME_AT)
                .apply();
        final GameHubAutoService svc = instance;
        if (svc == null && isPortableConsoleEnabled(context)) {
            // Sem acessibilidade nao ha interceptacao: avisar em uma
            // linha, sem bloquear a abertura do jogo.
            try {
                Toast.makeText(context,
                        "Modo console port\u00e1til precisa da "
                                + "acessibilidade do M.A.R.K ligada "
                                + "para voltar ao sair do jogo.",
                        Toast.LENGTH_LONG).show();
            } catch (Exception ignored) {
            }
        }
        if (svc != null) {
            final String fPkg = pkg;
            final String fName = name != null ? name : "";
            svc.handler.post(new Runnable() {
                @Override public void run() {
                    svc.loadReturnSession();
                    svc.portableDiagReset(fPkg, fName);
                    if (svc.portableArmed) {
                        svc.portableDiag("Sessão automática armada "
                                + "ao abrir pelo M.A.R.K (" + fPkg
                                + "); sair do jogo para a tela "
                                + "inicial volta para a grade e lá "
                                + "o modo normal é restaurado.");
                    } else {
                        svc.portableDiag("Sessão não armada (modo "
                                + "console portátil desligado nas "
                                + "configurações).");
                    }
                    svc.schedulePortablePoll(250L);
                }
            });
        }
    }

    private void loadReturnSession() {
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        String pkg = prefs.getString(KEY_RETURN_PKG, "");
        if (pkg == null) pkg = "";
        long at = prefs.getLong(KEY_RETURN_AT, 0L);
        boolean newSession = !pkg.equals(returnSessionPkg)
                || at != returnSessionAt;
        returnSessionPkg = pkg;
        returnSessionName = prefs.getString(KEY_RETURN_NAME, "");
        if (returnSessionName == null) returnSessionName = "";
        returnSessionAt = at;
        long disarmedAt = prefs.getLong(KEY_PORTABLE_DISARMED_AT, 0L);
        portableArmed = isPortableConsoleEnabled(this)
                && !returnSessionPkg.isEmpty()
                && returnSessionAt > 0L
                && disarmedAt < returnSessionAt
                && !PortableConsolePolicy.isExpired(
                        returnSessionAt, System.currentTimeMillis());
        if (newSession) {
            // v23: recuperar "jogo visto" e pacote real salvos, para
            // reinicio do servico nao perder a interceptacao.
            long sawAt = prefs.getLong(KEY_PORTABLE_SAW_AT, 0L);
            portableSawGame = returnSessionAt > 0L
                    && sawAt >= returnSessionAt;
            portableGameSeenAt = portableSawGame ? sawAt : 0L;
            String actual = prefs.getString(
                    KEY_PORTABLE_ACTUAL_PKG, "");
            portableActualPkg = portableSawGame && actual != null
                    ? actual : "";
            portableReturnAttempts = 0;
            portableReturnInFlightAt = 0L;
            portableReturnStartedAt = 0L;
            portableLastForeground = "";
            portableLauncherDiagDone = false;
            portableBlockedDiagDone = false;
            portableGiveUpToastShown = false;
            portableReturnCooldownUntil = 0L;
            portableArrivalFailed = false;
            String emu = prefs.getString(
                    KEY_PORTABLE_EMU_PKG, "");
            long emuAt = prefs.getLong(
                    KEY_PORTABLE_EMU_GAME_AT, 0L);
            portableEmulatorPkg = emuAt >= returnSessionAt
                    && emu != null ? emu : "";
            portableEmulatorGameAt = portableEmulatorPkg.isEmpty()
                    ? 0L : emuAt;
            portableEmulatorLibrarySince = 0L;
        }
    }

    /**
     * Mark 30: o jogo de emulador entrou (automação tocou nele ou
     * a tela de jogo dele foi vista). A partir daí, sair do jogo
     * para a biblioteca do mesmo emulador volta à grade do
     * M.A.R.K, igual sair para a tela inicial.
     */
    private void markEmulatorGameEntered(String pkg, String name) {
        if (pkg == null || pkg.isEmpty()) return;
        long now = System.currentTimeMillis();
        portableEmulatorPkg = pkg;
        portableEmulatorGameAt = now;
        portableEmulatorLibrarySince = 0L;
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putString(KEY_PORTABLE_EMU_PKG, pkg)
                .putLong(KEY_PORTABLE_EMU_GAME_AT, now)
                .apply();
        portableDiag("Jogo entrou no emulador (" + pkg
                + "); sair dele para a biblioteca do emulador "
                + "volta para a grade do M.A.R.K.");
    }

    private boolean emulatorLibraryVisibleThrottled(long now) {
        if (now - portableEmulatorCheckAt < 700L) {
            return portableEmulatorLibrarySeen;
        }
        portableEmulatorCheckAt = now;
        portableEmulatorLibrarySeen = emulatorLibraryVisible();
        return portableEmulatorLibrarySeen;
    }

    /** Biblioteca do emulador na tela (abas/busca dele)? */
    private boolean emulatorLibraryVisible() {
        AccessibilityNodeInfo root = foregroundRoot();
        if (root == null) return false;
        List<AccessibilityNodeInfo> nodes = collect(root);
        try {
            int markers = 0;
            for (AccessibilityNodeInfo node : nodes) {
                if (!node.isVisibleToUser()) continue;
                String t = RetroGameboyPolicy.normalize(
                        textOf(node.getText()));
                String d = RetroGameboyPolicy.normalize(
                        textOf(node.getContentDescription()));
                if (RetroGameboyPolicy
                        .isEmulatorLibraryMarker(t)
                        || RetroGameboyPolicy
                                .isEmulatorLibraryMarker(d)) {
                    markers++;
                    if (markers >= 1
                            && (t.equals("all platforms")
                                    || d.equals(
                                            "all platforms"))) {
                        return true;
                    }
                    if (markers >= 2) return true;
                }
            }
            return false;
        } finally {
            for (AccessibilityNodeInfo node : nodes) {
                recycle(node);
            }
            recycle(root);
        }
    }

    private void clearReturnSession() {
        clearReturnSession(false);
    }

    private void clearReturnSession(boolean keepReturnOverlay) {
        returnSessionPkg = "";
        returnSessionName = "";
        returnSessionAt = 0L;
        portableArmed = false;
        portableSawGame = false;
        portableGameSeenAt = 0L;
        portableReturnAttempts = 0;
        portableReturnInFlightAt = 0L;
        portableReturnStartedAt = 0L;
        portableLastForeground = "";
        portableActualPkg = "";
        portableLauncherDiagDone = false;
        portableBlockedDiagDone = false;
        portableGiveUpToastShown = false;
        portableReturnCooldownUntil = 0L;
        portableArrivalFailed = false;
        portableEmulatorPkg = "";
        portableEmulatorGameAt = 0L;
        portableEmulatorLibrarySince = 0L;
        handler.removeCallbacks(portableRecentsSearch);
        if (!keepReturnOverlay) removeReturnOverlay();
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .remove(KEY_RETURN_PKG).remove(KEY_RETURN_NAME)
                .remove(KEY_RETURN_AT)
                .remove(KEY_PORTABLE_DISARMED_AT)
                .remove(KEY_PORTABLE_SAW_AT)
                .remove(KEY_PORTABLE_ACTUAL_PKG)
                .remove(KEY_PORTABLE_EMU_PKG)
                .remove(KEY_PORTABLE_EMU_GAME_AT)
                .apply();
        handler.removeCallbacks(portablePoll);
        // Mark 29: NÃO remover retroPoll aqui. Era a causa de parar
        // na biblioteca do aGBA: a sessão automática é armada logo
        // depois da automação do emulador e cancelava o poll dela;
        // o poll do modo console repetia o cancelamento a cada
        // ciclo. Os dois polls são independentes.
    }

    private void schedulePortablePoll(long delayMs) {
        handler.removeCallbacks(portablePoll);
        // Poll da sessão automática: rede de segurança se o
        // evento de janela se perder.
        if (!returnSessionPkg.isEmpty()
                && (portableArmed
                        || portableReturnInFlightAt > 0L)) {
            portablePollAt = System.currentTimeMillis() + delayMs;
            handler.postDelayed(portablePoll, delayMs);
        } else {
            portablePollAt = 0L;
        }
    }

    /** Rede de segurança: evento de janela pode não vir; conferir. */
    private void pollPortableSession() {
        if (returnSessionPkg.isEmpty()) return;
        // v23: enxergar também o próprio M.A.R.K e o SystemUI (a
        // raiz antiga os ignorava e o poll podia achar que o
        // launcher continuava na frente com a grade já aberta).
        String[] fgInfo = foregroundWindowInfo();
        String fg = fgInfo[0];
        if (!fg.isEmpty()) {
            if (!fg.equals("com.android.systemui")) {
                lastSeenForegroundPkg = fg;
            }
            observePortableForeground(fg, fgInfo[1]);
        }
        // Sessão armada: conferir rápido, inclusive no launcher.
        // Mark 31: rede de segurança curta; o caminho normal é o
        // evento de janela, que já chama observe na hora.
        schedulePortablePoll(portableArmed ? 120L : 500L);
    }

    /**
     * Pacote/classe da janela de aplicativo ativa ou focada,
     * incluindo o próprio M.A.R.K. Retorna {"", ""} se não der.
     */
    private String[] foregroundWindowInfo() {
        String[] fallback = new String[]{"", ""};
        try {
            java.util.List<android.view.accessibility
                    .AccessibilityWindowInfo> windows = getWindows();
            if (windows != null) {
                for (android.view.accessibility.AccessibilityWindowInfo
                        window : windows) {
                    if (window.getType() != android.view.accessibility
                            .AccessibilityWindowInfo.TYPE_APPLICATION) {
                        continue;
                    }
                    AccessibilityNodeInfo root = window.getRoot();
                    if (root == null) continue;
                    try {
                        CharSequence cs = root.getPackageName();
                        String pkg = cs != null ? cs.toString() : "";
                        if (pkg.isEmpty()) continue;
                        String cls = textOf(root.getClassName());
                        CharSequence title = window.getTitle();
                        if (title != null && title.length() > 0) {
                            cls = cls + " " + title.toString();
                        }
                        if (window.isActive() || window.isFocused()) {
                            return new String[]{pkg, cls};
                        }
                        if (fallback[0].isEmpty()
                                && !pkg.equals("com.android.systemui")) {
                            fallback = new String[]{pkg, cls};
                        }
                    } finally {
                        recycle(root);
                    }
                }
            }
        } catch (Exception ignored) {
        }
        if (!fallback[0].isEmpty()) return fallback;
        AccessibilityNodeInfo root = null;
        try {
            root = getRootInActiveWindow();
            if (root != null) {
                CharSequence cs = root.getPackageName();
                String pkg = cs != null ? cs.toString() : "";
                return new String[]{pkg, textOf(root.getClassName())};
            }
        } catch (Exception ignored) {
        } finally {
            recycle(root);
        }
        return fallback;
    }

    /** Automação do GameHub pendente de verdade (relógio do prefs). */
    private boolean automationPendingFresh() {
        try {
            SharedPreferences prefs =
                    getSharedPreferences(PREFS, MODE_PRIVATE);
            String name = prefs.getString(KEY_NAME, "");
            String mode = prefs.getString(KEY_MODE, MODE_AUTO);
            long until = prefs.getLong(KEY_UNTIL, 0L);
            return name != null && !name.isEmpty()
                    && MODE_AUTO.equals(mode)
                    && until > System.currentTimeMillis();
        } catch (Exception ignored) {
            return !pendingName.isEmpty()
                    && MODE_AUTO.equals(pendingMode);
        }
    }

    private static boolean looksLikeRecents(String className) {
        if (className == null) return false;
        String lower = className.toLowerCase(Locale.ROOT);
        return lower.contains("recent") || lower.contains("overview")
                || lower.contains("taskview")
                || lower.contains("recentsactivity");
    }

    /**
     * Coração do modo console automático (Mark 25): abrir jogo pelo
     * M.A.R.K arma sozinho; sair para o launcher volta à grade por
     * rotas redundantes; chegar à grade encerra a sessão e restaura
     * o modo normal (Início na grade vai ao Android). Sem bolinha.
     * Recentes/outro app não desarmam antes da volta.
     */
    private void observePortableForeground(String fgPkg,
                                           String className) {
        if (fgPkg == null || fgPkg.isEmpty()) return;
        if (!portableArmed) return;
        // Desarme gravado (toggle desligado) vale na hora.
        long disarmedAt = getSharedPreferences(PREFS, MODE_PRIVATE)
                .getLong(KEY_PORTABLE_DISARMED_AT, 0L);
        if (disarmedAt >= returnSessionAt && returnSessionAt > 0L) {
            portableArmed = false;
            return;
        }
        long now = System.currentTimeMillis();
        if (PortableConsolePolicy.isExpired(returnSessionAt, now)) {
            disarmPortableConsole("sessão expirou ("
                    + (PortableConsolePolicy.SESSION_EXPIRY_MS
                            / 3600000L) + "h)");
            clearReturnSession();
            return;
        }
        boolean changed = !fgPkg.equals(portableLastForeground);
        portableLastForeground = fgPkg;
        boolean isRecents = looksLikeRecents(className);
        boolean isLauncher = isLauncherPackage(fgPkg);

        // Chegou à grade depois do jogo: encerra e modo normal.
        // Grade inicial, antes de ver o jogo, não encerra.
        if (fgPkg.equals(getPackageName())) {
            if (PortableConsolePolicy.shouldDisarmOnOwnForeground(
                    portableArmed, portableSawGame,
                    portableReturnAttempts, fgPkg,
                    getPackageName())) {
                String name = returnSessionName;
                portableDiag("Voltou à grade do M.A.R.K; sessão "
                        + "automática encerrada e modo normal "
                        + "restaurado — Início aqui vai para a "
                        + "tela inicial do Android.");
                handler.removeCallbacks(portableRecentsSearch);
                removeReturnOverlay();
                clearReturnSession();
                Toast.makeText(this, "Voltou ao M.A.R.K"
                                + (name != null && !name.isEmpty()
                                        ? ". \"" + name
                                                + "\" continua aberto "
                                                + "em segundo plano."
                                        : "."),
                        Toast.LENGTH_SHORT).show();
            }
            return;
        }
        if (fgPkg.equals("com.android.systemui")) {
            if (isRecents && changed) {
                // Nova passagem: a próxima chegada ao launcher é
                // uma chegada nova, sem respiro herdado.
                portableReturnCooldownUntil = 0L;
                portableArrivalFailed = false;
                if (portableSawGame) {
                    portableDiag("Passou pelos recentes (SystemUI); "
                            + "sessão segue armada.");
                }
            }
            return;
        }

        // Mark 30: mesmo emulador, jogo já entrou e agora a
        // biblioteca dele voltou (saiu do jogo pelo Voltar):
        // trazer a grade do M.A.R.K, sem fechar o emulador.
        if (!portableEmulatorPkg.isEmpty()
                && fgPkg.equals(portableEmulatorPkg)
                && portableEmulatorGameAt >= returnSessionAt
                && now - portableEmulatorGameAt > 1500L
                && !automationPendingFresh()
                && !loadingShown && !teachOverlayShown) {
            if (RetroGameboyPolicy
                    .isEmulatorGameActivity(className)) {
                portableEmulatorLibrarySince = 0L;
            } else if (emulatorLibraryVisibleThrottled(now)) {
                if (portableEmulatorLibrarySince == 0L) {
                    portableEmulatorLibrarySince = now;
                    portableDiag("Saiu do jogo para a biblioteca "
                            + "do emulador (" + fgPkg
                            + "); voltando para a grade do "
                            + "M.A.R.K.");
                }
                // Mark 31: duas conferências seguidas (~120ms de
                // poll) bastam; 600ms era espera sentida na saída.
                if (now - portableEmulatorLibrarySince >= 180L
                        && portableReturnAttempts
                                < PortableConsolePolicy
                                        .MAX_RETURN_ATTEMPTS
                        && (portableReturnInFlightAt == 0L
                                || now - portableReturnInFlightAt
                                        >= PortableConsolePolicy
                                                .retryDelayMs(
                                                        portableReturnAttempts))) {
                    if (portableReturnStartedAt == 0L) {
                        portableReturnStartedAt = now;
                    }
                    portableReturnAttempts++;
                    portableReturnInFlightAt = now;
                    int route = PortableConsolePolicy
                            .routeForAttempt(
                                    portableReturnAttempts);
                    portableDiag("Trazendo o M.A.R.K para a "
                            + "frente da biblioteca do emulador "
                            + "(tentativa "
                            + portableReturnAttempts + "/"
                            + PortableConsolePolicy
                                    .MAX_RETURN_ATTEMPTS
                            + ", rota " + routeName(route)
                            + "); o emulador continua aberto.");
                    executeReturnRoute(route);
                    schedulePortablePoll(100L);
                }
                return;
            } else {
                portableEmulatorLibrarySince = 0L;
            }
        }

        // Entrou no jogo/app/emulador: pacote real registrado.
        if (PortableConsolePolicy.isGameForegroundCandidate(
                fgPkg, getPackageName(), isLauncher, isRecents)) {
            if (!portableSawGame) {
                portableSawGame = true;
                portableGameSeenAt = now;
                portableActualPkg = fgPkg;
                getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                        .putLong(KEY_PORTABLE_SAW_AT, now)
                        .putString(KEY_PORTABLE_ACTUAL_PKG, fgPkg)
                        .apply();
                portableDiag("Jogo em primeiro plano (pacote real: "
                        + fgPkg + (fgPkg.equals(returnSessionPkg)
                                ? "" : "; armado era "
                                        + returnSessionPkg)
                        + "); interceptação da tela inicial ativa.");
            } else if (changed
                    && !fgPkg.equals(portableActualPkg)
                    && !fgPkg.equals(returnSessionPkg)) {
                portableDiag("Primeiro plano agora é " + fgPkg
                        + "; sessão segue armada até voltar à "
                        + "grade ou expirar.");
            }
            if (RetroGameboyPolicy
                    .isEmulatorGameActivity(className)
                    && (portableEmulatorPkg.isEmpty()
                            || !fgPkg.equals(
                                    portableEmulatorPkg))) {
                markEmulatorGameEntered(fgPkg,
                        returnSessionName);
            }
            // No jogo de novo: zera a sequência de retorno para a
            // próxima saída começar da primeira rota.
            portableReturnInFlightAt = 0L;
            portableReturnStartedAt = 0L;
            portableReturnAttempts = 0;
            portableReturnCooldownUntil = 0L;
            portableArrivalFailed = false;
            portableLauncherDiagDone = false;
            handler.removeCallbacks(portableRecentsSearch);
            removeReturnOverlay();
            return;
        }

        if (isRecents) {
            if (changed) {
                portableReturnCooldownUntil = 0L;
                portableArrivalFailed = false;
                if (portableSawGame) {
                    portableDiag("Passou pelos recentes (" + fgPkg
                            + "); sessão segue armada — sair para a "
                            + "tela inicial ainda volta ao M.A.R.K.");
                }
            }
            return;
        }
        if (!isLauncher) return;

        boolean established = PortableConsolePolicy
                .isSessionEstablished(portableSawGame);
        if (established && !portableLauncherDiagDone) {
            portableLauncherDiagDone = true;
            portableDiag("Chegou à tela inicial (" + fgPkg
                    + (className != null && !className.isEmpty()
                            ? ", " + className : "")
                    + ") durante a sessão; trazendo a grade "
                    + "de volta.");
        }
        if (portableArrivalFailed
                && now >= portableReturnCooldownUntil) {
            portableDiag("Launcher continuou na frente após o "
                    + "respiro; sessão encerrada para não deixar "
                    + "interceptação fantasma. Abra o jogo pelo "
                    + "M.A.R.K de novo para rearmar.");
            disarmPortableConsole("rotas de retorno falharam");
            clearReturnSession();
            return;
        }
        boolean automationPending = automationPendingFresh();
        boolean should = PortableConsolePolicy.shouldReturnToHub(
                isPortableConsoleEnabled(this), portableArmed,
                established, returnSessionPkg, fgPkg,
                getPackageName(), isLauncher, isRecents,
                getPackageName().equals(defaultHomePackage()),
                automationPending, loadingShown, teachOverlayShown,
                returnSessionAt, now, portableReturnAttempts,
                portableReturnCooldownUntil);
        if (!should) {
            if (portableSawGame && !portableBlockedDiagDone
                    && (automationPending || loadingShown
                            || teachOverlayShown)) {
                portableBlockedDiagDone = true;
                portableDiag("Na tela inicial, mas aguardando "
                        + (automationPending
                                ? "a automação do GameHub terminar"
                                : loadingShown
                                        ? "a tela de carregamento sair"
                                        : "o ensino terminar")
                        + " para interceptar.");
            }
            if (PortableConsolePolicy.shouldGiveUpArrival(isLauncher,
                    isRecents, portableReturnAttempts,
                    portableReturnStartedAt, now)) {
                // Mark 25: respiro curto; se o launcher continuar
                // na frente, a sessão encerra (sem fantasma).
                portableDiag("Todas as rotas desta chegada falharam "
                        + "e o launcher continua na frente; respiro "
                        + "de " + (PortableConsolePolicy
                                .RETURN_COOLDOWN_MS / 1000L)
                        + "s e, se continuar aqui, a sessão "
                        + "encerra.");
                portableReturnAttempts = 0;
                portableReturnInFlightAt = 0L;
                portableReturnStartedAt = 0L;
                portableArrivalFailed = true;
                portableReturnCooldownUntil = now
                        + PortableConsolePolicy.RETURN_COOLDOWN_MS;
                portableLauncherDiagDone = false;
                handler.removeCallbacks(portableRecentsSearch);
                removeReturnOverlay();
                if (!portableGiveUpToastShown) {
                    portableGiveUpToastShown = true;
                    Toast.makeText(this, "Não consegui voltar ao "
                                    + "M.A.R.K sozinho. Toque no "
                                    + "ícone dele; o diagnóstico "
                                    + "mostra as rotas tentadas.",
                            Toast.LENGTH_LONG).show();
                }
            }
            return;
        }
        portableBlockedDiagDone = false;
        // Espaçar as rotas: cada uma ganha tempo de assumir a frente.
        if (portableReturnInFlightAt > 0L
                && now - portableReturnInFlightAt
                        < PortableConsolePolicy.retryDelayMs(
                                portableReturnAttempts)) {
            return;
        }
        if (portableReturnStartedAt == 0L) {
            portableReturnStartedAt = now;
        }
        portableReturnAttempts++;
        portableReturnInFlightAt = now;
        int route = PortableConsolePolicy.routeForAttempt(
                portableReturnAttempts);
        portableDiag("Trazendo o M.A.R.K para a frente (tentativa "
                + portableReturnAttempts + "/"
                + PortableConsolePolicy.MAX_RETURN_ATTEMPTS
                + ", rota " + routeName(route)
                + "); o jogo continua em segundo plano.");
        executeReturnRoute(route);
        schedulePortablePoll(250L);
    }

    private static String routeName(int route) {
        switch (route) {
            case PortableConsolePolicy.ROUTE_OVERLAY_DIRECT:
                return "overlay+direta";
            case PortableConsolePolicy.ROUTE_PENDING_INTENT:
                return "PendingIntent";
            case PortableConsolePolicy.ROUTE_OVERLAY_REORDER:
                return "overlay+reordenar tarefa";
            case PortableConsolePolicy.ROUTE_RECENTS_CARD:
                return "cartão nos recentes";
            case PortableConsolePolicy.ROUTE_PENDING_INTENT_AGAIN:
                return "PendingIntent de novo";
            default:
                return "overlay+direta final";
        }
    }

    private void executeReturnRoute(int route) {
        switch (route) {
            case PortableConsolePolicy.ROUTE_PENDING_INTENT:
            case PortableConsolePolicy.ROUTE_PENDING_INTENT_AGAIN:
                ensureReturnOverlay();
                startHubViaPendingIntent(route);
                break;
            case PortableConsolePolicy.ROUTE_OVERLAY_REORDER:
                ensureReturnOverlay();
                startHubDirect(route, true);
                break;
            case PortableConsolePolicy.ROUTE_RECENTS_CARD:
                ensureReturnOverlay();
                startHubViaRecents(route);
                break;
            default:
                ensureReturnOverlay();
                startHubDirect(route, false);
                break;
        }
    }

    private Intent hubIntent() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.setAction(Intent.ACTION_MAIN);
        intent.addCategory(Intent.CATEGORY_LAUNCHER);
        intent.putExtra("return_from_game", true);
        return intent;
    }

    private void startHubDirect(int route, boolean reorder) {
        try {
            Intent intent = hubIntent();
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_SINGLE_TOP
                    | (reorder
                            ? Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                                    | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
                            : Intent.FLAG_ACTIVITY_CLEAR_TOP));
            startActivity(intent);
            portableDiag("Rota " + routeName(route)
                    + ": startActivity chamado sem exceção "
                    + "(bloqueio em segundo plano seria silencioso; "
                    + "conferindo quem assume a frente).");
        } catch (Exception e) {
            portableDiag("Rota " + routeName(route)
                    + " falhou com exceção: "
                    + e.getClass().getSimpleName() + ".");
        }
    }

    private void startHubViaPendingIntent(int route) {
        try {
            Intent intent = hubIntent();
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_CLEAR_TOP
                    | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 23) {
                flags |= PendingIntent.FLAG_IMMUTABLE;
            }
            PendingIntent pending = PendingIntent.getActivity(
                    this, 2301, intent, flags);
            ActivityOptions options = ActivityOptions.makeBasic();
            // Opt-in de abertura em segundo plano (API 34+; em
            // aparelhos novos o método de modo também é tentado).
            try {
                java.lang.reflect.Method m = ActivityOptions.class
                        .getMethod(
                                "setPendingIntentBackgroundActivityLaunchAllowed",
                                boolean.class);
                m.invoke(options, Boolean.TRUE);
            } catch (Exception ignored) {
            }
            try {
                java.lang.reflect.Method m = ActivityOptions.class
                        .getMethod(
                                "setPendingIntentCreatorBackgroundActivityLaunchMode",
                                int.class);
                // MODE_BACKGROUND_ACTIVITY_START_ALLOWED = 1.
                m.invoke(options, Integer.valueOf(1));
            } catch (Exception ignored) {
            }
            pending.send(this, 0, null, null, null, null,
                    options.toBundle());
            portableDiag("Rota " + routeName(route)
                    + ": PendingIntent enviado com opt-in de "
                    + "segundo plano; conferindo quem assume.");
        } catch (Exception e) {
            portableDiag("Rota " + routeName(route)
                    + " falhou com exceção: "
                    + e.getClass().getSimpleName() + ".");
        }
    }

    private void startHubViaRecents(int route) {
        boolean ok = false;
        try {
            ok = performGlobalAction(GLOBAL_ACTION_RECENTS);
        } catch (Exception ignored) {
        }
        portableDiag("Rota " + routeName(route) + ": recentes "
                + (ok ? "abertos, procurando o cartão do M.A.R.K."
                        : "recusados pelo sistema."));
        if (ok) {
            handler.removeCallbacks(portableRecentsSearch);
            handler.postDelayed(portableRecentsSearch, 550L);
        }
    }

    /** Último recurso: tocar o cartão do M.A.R.K nos recentes. */
    private void searchRecentsForHubCard() {
        if (!portableArmed || portableReturnAttempts == 0) return;
        String[] fgInfo = foregroundWindowInfo();
        if (fgInfo[0].equals(getPackageName())) return;
        AccessibilityNodeInfo root = null;
        try {
            root = getRootInActiveWindow();
            AccessibilityNodeInfo target =
                    findHubCardNode(root, 0);
            if (target == null) {
                portableDiag("Cartão do M.A.R.K não achado nos "
                        + "recentes; próxima rota assume.");
                schedulePortablePoll(200L);
                return;
            }
            Rect bounds = new Rect();
            target.getBoundsInScreen(bounds);
            boolean clicked = false;
            AccessibilityNodeInfo clickable = target;
            for (int i = 0; i < 4 && clickable != null; i++) {
                if (clickable.isClickable()) {
                    clicked = clickable.performAction(
                            AccessibilityNodeInfo.ACTION_CLICK);
                    if (clicked) break;
                }
                clickable = clickable.getParent();
            }
            if (!clicked && bounds.width() > 0
                    && bounds.height() > 0) {
                clicked = tapAt(bounds.centerX(), bounds.centerY());
            }
            portableDiag("Cartão do M.A.R.K nos recentes "
                    + (clicked ? "tocado." : "achado, mas o toque "
                            + "foi recusado."));
            recycle(target);
        } catch (Exception e) {
            portableDiag("Busca nos recentes falhou: "
                    + e.getClass().getSimpleName() + ".");
        } finally {
            recycle(root);
        }
        schedulePortablePoll(250L);
    }

    private AccessibilityNodeInfo findHubCardNode(
            AccessibilityNodeInfo node, int depth) {
        if (node == null || depth > 12) return null;
        String label = normalize(textOf(node.getText()) + " "
                + textOf(node.getContentDescription()));
        if (label.equals("m a r k") || label.equals("mark")
                || label.contains("stark hub")
                || label.startsWith("m a r k ")) {
            return AccessibilityNodeInfo.obtain(node);
        }
        int count = node.getChildCount();
        for (int i = 0; i < count && i < 80; i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child == null) continue;
            AccessibilityNodeInfo found =
                    findHubCardNode(child, depth + 1);
            recycle(child);
            if (found != null) return found;
        }
        return null;
    }

    private boolean tapAt(float x, float y) {
        try {
            Path path = new Path();
            path.moveTo(x, y);
            GestureDescription gesture =
                    new GestureDescription.Builder()
                            .addStroke(new GestureDescription
                                    .StrokeDescription(path, 0L, 60L))
                            .build();
            return dispatchGesture(gesture, null, null);
        } catch (Exception ignored) {
            return false;
        }
    }

    /**
     * Janela mínima invisível de acessibilidade durante o retorno:
     * app com janela tem isenção ao bloqueio BAL. Nada aparece na
     * tela (1dp, transparente, sem toque); some ao voltar/desistir.
     */
    private void ensureReturnOverlay() {
        handler.removeCallbacks(returnOverlayCleanup);
        handler.postDelayed(returnOverlayCleanup, 12000L);
        if (returnOverlayShown) return;
        WindowManager wm = windowManager();
        if (wm == null) {
            portableDiag("Overlay de retorno indisponível "
                    + "(sem WindowManager).");
            return;
        }
        try {
            if (returnOverlayView == null) {
                View view = new View(this);
                view.setBackgroundColor(Color.TRANSPARENT);
                view.setAlpha(0f);
                returnOverlayView = view;
            }
            int size = Math.max(1, dp(1));
            WindowManager.LayoutParams lp =
                    new WindowManager.LayoutParams(
                            size, size,
                            WindowManager.LayoutParams
                                    .TYPE_ACCESSIBILITY_OVERLAY,
                            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                                    | WindowManager.LayoutParams
                                            .FLAG_NOT_TOUCHABLE
                                    | WindowManager.LayoutParams
                                            .FLAG_LAYOUT_IN_SCREEN
                                    | WindowManager.LayoutParams
                                            .FLAG_LAYOUT_NO_LIMITS,
                            PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.START;
            lp.x = 0;
            lp.y = 0;
            if (returnOverlayView.getParent() != null) {
                wm.removeView(returnOverlayView);
            }
            wm.addView(returnOverlayView, lp);
            returnOverlayShown = true;
            portableDiag("Overlay invisível de retorno ativo "
                    + "para a chamada de retorno.");
        } catch (Exception e) {
            returnOverlayShown = false;
            portableDiag("Overlay de retorno falhou: "
                    + e.getClass().getSimpleName() + ".");
        }
    }

    private void removeReturnOverlay() {
        handler.removeCallbacks(returnOverlayCleanup);
        if (!returnOverlayShown) return;
        returnOverlayShown = false;
        WindowManager wm = windowManager();
        if (wm != null && returnOverlayView != null
                && returnOverlayView.getParent() != null) {
            try {
                wm.removeView(returnOverlayView);
            } catch (Exception ignored) {
            }
        }
    }

    private String foregroundPackage() {
        AccessibilityNodeInfo root = foregroundRoot();
        if (root == null) return "";
        try {
            CharSequence cs = root.getPackageName();
            return cs != null ? cs.toString() : "";
        } finally {
            recycle(root);
        }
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
            // Frente da fila: a tela calma precisa abrir antes de
            // qualquer passo da automação (ir à tela inicial,
            // tocar no atalho), senão o corre aparece primeiro.
            svc.handler.postAtFrontOfQueue(new Runnable() {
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
                    // Se outra abertura já foi armada depois deste
                    // clear, a tela é dela: não derrubar.
                    SharedPreferences prefs = svc.getSharedPreferences(
                            PREFS, MODE_PRIVATE);
                    String name = prefs.getString(KEY_NAME, "");
                    long until = prefs.getLong(KEY_UNTIL, 0L);
                    boolean livePending = name != null
                            && !name.isEmpty()
                            && until > System.currentTimeMillis();
                    if (!livePending) {
                        svc.removeLoadingUnlessHolding();
                    }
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
        String portable = portableDiagnosticText(context);
        StringBuilder sb = new StringBuilder();
        if (text == null || text.trim().isEmpty()) {
            sb.append("Nenhuma abertura automática do GameHub foi "
                    + "tentada ainda.\n\nToque num jogo do GameHub na "
                    + "grade e, se não abrir, volte aqui: este "
                    + "diagnóstico mostra onde a abertura parou, para "
                    + "você mandar para o Jarvis.");
        } else {
            sb.append(text.trim());
        }
        if (!portable.isEmpty()) {
            sb.append("\n\n").append(portable);
        }
        String retro = context.getSharedPreferences(PREFS, MODE_PRIVATE)
                .getString(KEY_RETRO_DIAG, "");
        if (retro != null && !retro.trim().isEmpty()) {
            sb.append("\n\n").append(retro.trim());
        }
        return sb.toString();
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
        // Mark 24: flagRetrieveInteractiveWindows para getWindows
        // enxergar as janelas de verdade (sem ela, o poll podia não
        // ver launcher/grade e o Home caía no menu do Android), e
        // typeWindowsChanged como sinal extra de troca de janela —
        // preservando todas as flags/tipos já declarados.
        try {
            AccessibilityServiceInfo info = getServiceInfo();
            if (info != null) {
                int wantFlags = AccessibilityServiceInfo
                        .FLAG_REQUEST_FILTER_KEY_EVENTS
                        | AccessibilityServiceInfo
                                .FLAG_RETRIEVE_INTERACTIVE_WINDOWS;
                int wantTypes = AccessibilityEvent
                        .TYPE_WINDOW_STATE_CHANGED
                        | AccessibilityEvent
                                .TYPE_WINDOW_CONTENT_CHANGED
                        | AccessibilityEvent.TYPE_VIEW_CLICKED
                        | AccessibilityEvent.TYPE_WINDOWS_CHANGED;
                if ((info.flags & wantFlags) != wantFlags
                        || (info.eventTypes & wantTypes)
                                != wantTypes) {
                    info.flags |= wantFlags;
                    info.eventTypes |= wantTypes;
                    setServiceInfo(info);
                }
            }
        } catch (Exception ignored) {
        }
        running = true;
        instance = this;
        loadRetroGameboy();
        loadPending();
        loadReturnSession();
        if (portableArmed) {
            portableDiag("Servi\u00e7o de acessibilidade conectado com "
                    + "sess\u00e3o armada recuperada ("
                    + returnSessionPkg
                    + (portableSawGame
                            ? ", jogo j\u00e1 visto: "
                                    + portableActualPkg
                            : ", jogo ainda n\u00e3o visto")
                    + ").");
        }
        schedulePortablePoll(300L);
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
        // Modo console automático acompanha o primeiro plano mesmo
        // sem automação pendente. Voltar à grade encerra a sessão;
        // recentes/SystemUI não desarmam antes da volta.
        try {
            if (event.getEventType()
                    == AccessibilityEvent.TYPE_WINDOWS_CHANGED) {
                // Sinal extra de troca de janela: conferir o
                // primeiro plano já, sem adiar um poll já próximo
                // (tempestade de eventos não pode famintar o poll).
                if (portableArmed && !returnSessionPkg.isEmpty()
                        && portablePollAt
                                - System.currentTimeMillis() > 80L) {
                    schedulePortablePoll(0L);
                }
            }
            CharSequence seen = event.getPackageName();
            if (seen != null && seen.length() > 0
                    && event.getEventType()
                            == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                String seenPkg = seen.toString();
                if (seenPkg.equals(getPackageName())) {
                    lastSeenForegroundPkg = seenPkg;
                    observePortableForeground(seenPkg, "");
                } else if (seenPkg.equals("com.android.systemui")) {
                    observePortableForeground(seenPkg,
                            textOf(event.getClassName()));
                } else {
                    lastSeenForegroundPkg = seenPkg;
                    observePortableForeground(seenPkg,
                            textOf(event.getClassName()));
                }
            }
        } catch (Exception ignored) {
        }
        if (!retroName.isEmpty()
                && event.getPackageName() != null
                && retroPkg.equals(event.getPackageName().toString())) {
            // Mark 31: evento do emulador = conferir já, tocar
            // assim que o cartão existir na tela.
            scheduleRetroPoll(0L);
        }
        loadPending();
        if (pendingName.isEmpty()) return;
        CharSequence pkgCs = event.getPackageName();
        if (pkgCs == null) return;
        String eventPkg = pkgCs.toString();
        if (verifyingEntry) {
            // Verificando a entrada: evento novo = conferir já. O
            // agendamento é coalescido: na v19 cada evento removia e
            // reagendava o poll, e uma tempestade de eventos (jogo/
            // GameHub gerando conteúdo sem parar) adiava a
            // verificação indefinidamente.
            scheduleHoldPoll(150L);
            return;
        }
        boolean isTarget = targetPackages.contains(eventPkg);
        boolean isLauncher = isLauncherPackage(eventPkg);
        if (MODE_AUTO.equals(pendingMode) && isTarget
                && event.getEventType() == AccessibilityEvent
                        .TYPE_WINDOW_STATE_CHANGED) {
            // v21, desenho do usuário: entrou no GameHub, a tela
            // calma sai na hora. A automação continua por trás.
            // v22: só evento de troca de janela conta — evento de
            // conteúdo de um GameHub em segundo plano derrubava a
            // tela antes da hora (ou impedia ela de abrir).
            exitLoadingOnGameHub(eventPkg,
                    "evento de janela do GameHub");
        }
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
        if (loadingShown
                && event.getKeyCode() == KeyEvent.KEYCODE_BACK
                && event.getAction() == KeyEvent.ACTION_DOWN) {
            // Segurar o Voltar não pode vazar repetições para o jogo
            // (abriria o menu de pausa logo depois de sair da tela).
            if (event.getRepeatCount() == 0) {
                cancelLoadingByUser();
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean onUnbind(Intent intent) {
        running = false;
        if (instance == this) instance = null;
        handler.removeCallbacks(checker);
        handler.removeCallbacks(portablePoll);
        handler.removeCallbacks(retroPoll);
        removeTeachOverlay();
        removeLoadingNow();
        removeReturnOverlay();
        handler.removeCallbacks(portableRecentsSearch);
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        running = false;
        if (instance == this) instance = null;
        handler.removeCallbacks(checker);
        handler.removeCallbacks(portablePoll);
        handler.removeCallbacks(retroPoll);
        removeTeachOverlay();
        removeLoadingNow();
        removeReturnOverlay();
        handler.removeCallbacks(portableRecentsSearch);
        if (frameExecutor != null) {
            frameExecutor.shutdownNow();
            frameExecutor = null;
        }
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
        loadingExitedForAttempt = false;
        loadingExitedAttemptAt = 0L;
        loadingExitReason = "";
        loadingExitSignal = "";
        loadingShowFailures = 0;
        loadingNextShowTryAt = 0L;
        verifyingEntry = false;
        verifyStartedAt = 0L;
        verifyRetries = 0;
        verifyLastRetryAt = 0L;
        verifyLastReason = "";
        verifyLastSnapshot = "";
        windowChangedAfterPlay = false;
        frameBaseline = null;
        framePrevious = null;
        frameDiff = -1f;
        frameMotion = -1f;
        frameDark = -1f;
        frameUsable = false;
        frameSeq = 0L;
        frameCapturedAt = 0L;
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
        if (loadingExitedForAttempt
                && attemptStartedAt == loadingExitedAttemptAt) {
            // v21: já saiu porque o GameHub entrou; não voltar na
            // mesma tentativa (checkNow chama isto a cada passo).
            return false;
        }
        if (!loadingShown) {
            // v22: o GameHub pode já estar na frente antes de a
            // tela conseguir abrir (modo console abre o GameHub
            // logo depois de armar; serviço pode conectar tarde).
            // Cobrir agora seria esconder o GameHub já aberto e
            // depender de outro sinal para sair — em vez disso,
            // registra a saída e não cobre nada.
            String fgNow = foregroundPackage();
            if (!fgNow.isEmpty() && targetPackages.contains(fgNow)) {
                exitLoadingOnGameHub(fgNow,
                        "GameHub já estava em primeiro plano "
                                + "antes de a tela abrir");
                return false;
            }
            if (System.currentTimeMillis() < loadingNextShowTryAt) {
                return false;
            }
        }
        if (loadingShown) {
            if (loadingState == LOADING_HOLD
                    || loadingState == LOADING_FAILED
                    || loadingState == LOADING_DISMISSING
                    || !pendingName.equals(loadingForName)
                    || attemptStartedAt != loadingForAttemptAt) {
                // Nova tentativa por cima da tela anterior (inclusive
                // o mesmo jogo de novo: na v19 ela herdava os timers
                // da tentativa anterior).
                cancelLoadingTimers();
                loadingFadeGeneration++;
                loadingView.animate().cancel();
                loadingView.setAlpha(1f);
                loadingForName = pendingName;
                loadingForAttemptAt = attemptStartedAt;
                loadingShownAt = System.currentTimeMillis();
                loadingSoftFailed = false;
                loadingPassThroughLogged = false;
                loadingView.setGameName(pendingName);
                loadingView.setStatusText("Abrindo pelo GameHub…");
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
                            @Override
                            public void onCopyDiagnosticRequested() {
                                copyDiagnosticFromLoading();
                            }
                        });
            }
            loadingView.setGameName(pendingName);
            loadingView.setStatusText("Abrindo pelo GameHub…");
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
            // Sem fade-in: alpha subindo de 0 mostrava o corre por
            // baixo durante ~280ms. A tela entra opaca de uma vez.
            loadingView.setAlpha(1f);
            // Janela velha ainda anexada (fade interrompido,
            // serviço reconectado) fazia o addView falhar e a tela
            // nunca abrir nesta tentativa.
            if (loadingView.getParent() != null) {
                try {
                    wm.removeView(loadingView);
                } catch (Exception ignored) {
                }
            }
            wm.addView(loadingView, loadingLp);
            loadingShown = true;
            loadingState = LOADING_ACTIVE;
            loadingForName = pendingName;
            loadingForAttemptAt = attemptStartedAt;
            loadingShownAt = System.currentTimeMillis();
            loadingSoftFailed = false;
            loadingPassThroughLogged = false;
            passThroughCount = 0;
            startLoadingTimers();
            diagTimed("Tela de carregamento aberta sobre a abertura "
                    + "automática (" + real.x + "x" + real.y
                    + ", tamanho real da tela).");
            return true;
        } catch (Exception e) {
            loadingShown = false;
            loadingState = LOADING_NONE;
            // v22: tentar de novo a cada passo da automação só
            // gerava spam; respiro de 1s entre tentativas e uma
            // linha de diagnóstico por tentativa de abertura.
            loadingShowFailures++;
            loadingNextShowTryAt =
                    System.currentTimeMillis() + 1000L;
            if (loadingShowFailures == 1) {
                diagTimed("Não conseguiu abrir a tela de "
                        + "carregamento ("
                        + e.getClass().getSimpleName()
                        + "); abertura segue sem ela e tenta de "
                        + "novo com respiro.");
            }
            return false;
        }
    }

    /**
     * v21, à prova de falhas do jeito que o usuário desenhou: a tela
     * calma cobre só o corre do atalho/launcher e sai com fade no
     * instante em que o GameHub entra em primeiro plano. A automação
     * continua por trás até tocar em Jogar. Nada de detecção de
     * entrada no jogo, teto ou pendurar.
     */
    private void exitLoadingOnGameHub(String pkg, String signal) {
        if (!MODE_AUTO.equals(pendingMode) || pendingName.isEmpty()) {
            return;
        }
        if (loadingExitedForAttempt
                && attemptStartedAt == loadingExitedAttemptAt) {
            return;
        }
        loadingExitedForAttempt = true;
        loadingExitedAttemptAt = attemptStartedAt;
        loadingExitReason = pkg;
        loadingExitSignal = signal != null ? signal : "";
        diagTimed("GameHub entrou em primeiro plano (" + pkg
                + ", sinal: " + loadingExitSignal
                + "); tela de carregamento saiu na hora e a automação "
                + "continua por trás até tocar em Jogar.");
        diagConclusion("tela de carregamento saiu ao entrar no "
                + "GameHub (sinal: " + loadingExitSignal
                + "); automação segue até o Jogar.");
        // v22: sai de QUALQUER estado visível — inclusive da tela
        // de falha do teto brando, que na v21 ficava presa sobre o
        // GameHub mesmo depois de ele entrar.
        if (loadingShown
                && (loadingState == LOADING_ACTIVE
                        || loadingState == LOADING_FAILED
                        || loadingState == LOADING_HOLD)) {
            hideLoading(350L);
        }
    }

    /**
     * v22, rede de segurança da tela calma: enquanto ela está
     * ativa, conferir o primeiro plano a cada 400ms. Se o evento
     * de janela do GameHub se perder, a checagem tira a tela no
     * mesmo espírito (sair ao entrar no GameHub); se a abertura
     * voltar para a grade do M.A.R.K sem GameHub, a tela sai em
     * vez de ficar cobrindo o menu. Nada de detecção de entrada
     * no jogo — só pacote em primeiro plano.
     */
    private void pollLoadingForeground() {
        if (!loadingShown || loadingState != LOADING_ACTIVE
                || !MODE_AUTO.equals(pendingMode)
                || pendingName.isEmpty()) {
            return;
        }
        String fg = foregroundPackage();
        // foregroundRoot ignora a janela do próprio M.A.R.K; para
        // perceber a volta à grade, olhar a janela ativa também.
        if (fg.isEmpty() || isLauncherPackage(fg)) {
            AccessibilityNodeInfo active = getRootInActiveWindow();
            if (active != null) {
                try {
                    CharSequence cs = active.getPackageName();
                    // Só a grade conta: a janela do overlay também
                    // é do pacote do M.A.R.K e não pode fingir que
                    // voltou ao menu.
                    if (cs != null
                            && getPackageName().equals(cs.toString())
                            && textOf(active.getClassName())
                                    .endsWith("MainActivity")) {
                        fg = getPackageName();
                    }
                } finally {
                    recycle(active);
                }
            }
        }
        if (!fg.isEmpty()) {
            lastSeenForegroundPkg = fg;
            if (targetPackages.contains(fg)) {
                exitLoadingOnGameHub(fg,
                        "checagem periódica do primeiro plano");
                return;
            }
            long attemptAge = System.currentTimeMillis()
                    - attemptStartedAt;
            if (fg.equals(getPackageName()) && homeActionSent
                    && attemptAge > 3000L) {
                loadingExitedForAttempt = true;
                loadingExitedAttemptAt = attemptStartedAt;
                loadingExitSignal =
                        "voltou ao M.A.R.K sem o GameHub entrar";
                diagTimed("Abertura voltou para a grade sem o "
                        + "GameHub entrar; tela de carregamento "
                        + "saiu (sinal: " + loadingExitSignal + ").");
                diagConclusion("tela de carregamento saiu: voltou "
                        + "ao M.A.R.K sem o GameHub entrar.");
                hideLoading(300L);
                return;
            }
        }
        handler.removeCallbacks(loadingPoll);
        handler.postDelayed(loadingPoll, LOADING_POLL_MS);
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
        handler.postDelayed(loadingSoftTimeout, LOADING_SOFT_TIMEOUT_MS);
        handler.removeCallbacks(loadingPoll);
        handler.postDelayed(loadingPoll, LOADING_POLL_MS);
        armLoadingWatchdog();
    }

    /** Watchdog pelo relógio absoluto de quando a tela abriu. */
    private void armLoadingWatchdog() {
        handler.removeCallbacks(loadingWatchdog);
        long base = loadingShownAt > 0L ? loadingShownAt
                : System.currentTimeMillis();
        long remaining = base + LOADING_WATCHDOG_MS
                - System.currentTimeMillis();
        // A tela de falha sempre tem o tempo de ler/copiar.
        long floor = loadingState == LOADING_FAILED
                ? LOADING_FAILED_DISMISS_MS : 5000L;
        handler.postDelayed(loadingWatchdog,
                Math.max(floor, remaining));
    }

    private void cancelLoadingTimers() {
        handler.removeCallbacks(loadingSoftTimeout);
        handler.removeCallbacks(loadingWatchdog);
        handler.removeCallbacks(loadingHoldPoll);
        handler.removeCallbacks(loadingFailedDismiss);
        handler.removeCallbacks(loadingPoll);
        nextHoldPollAt = 0L;
    }

    /**
     * Agenda a próxima verificação sem deixar eventos adiá-la: se já
     * há poll marcado para antes (ou no mesmo instante), mantém.
     */
    private void scheduleHoldPoll(long delayMs) {
        long target = System.currentTimeMillis() + delayMs;
        if (nextHoldPollAt > 0L && nextHoldPollAt <= target) return;
        handler.removeCallbacks(loadingHoldPoll);
        handler.postDelayed(loadingHoldPoll, delayMs);
        nextHoldPollAt = target;
    }

    /** Demorou demais: mensagem + Fechar, sem prender a pessoa. */
    private void onLoadingSoftTimeout() {
        if (!loadingShown || loadingState != LOADING_ACTIVE) return;
        loadingState = LOADING_FAILED;
        loadingSoftFailed = true;
        loadingView.setFailed("O GameHub não entrou.",
                "Fechar cancela; Copiar diagnóstico ajuda o Jarvis.");
        handler.removeCallbacks(loadingFailedDismiss);
        handler.postDelayed(loadingFailedDismiss,
                LOADING_FAILED_DISMISS_MS);
        diagTimed("Tela de carregamento: GameHub não entrou em "
                + (LOADING_SOFT_TIMEOUT_MS / 1000)
                + "s; mostrando mensagem com Fechar/Copiar "
                + "diagnóstico (a automação continua por baixo; se "
                + "o GameHub entrar depois, a tela sai na hora).");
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
        long now = System.currentTimeMillis();
        verifyTotalStartedAt = now;
        // O relógio da cobertura começa no toque em Jogar, não agora:
        // a cadeia pode ter esperado segundos depois do toque, e esse
        // tempo o jogo já teve para compilar/carregar.
        long playTappedAt = Math.max(chainPlayTappedAt, learnedTappedAt);
        verifyStartedAt = playTappedAt > 0L
                && now - playTappedAt < 20000L ? playTappedAt : now;
        verifyRetries = 0;
        verifyLastRetryAt = 0L;
        verifyLastReason = "";
        verifyLastSnapshot = "";
        verifyLastDiagAt = 0L;
        verifyLastStrong = false;
        verifyLastWeakPlay = false;
        if (loadingView != null) {
            loadingView.setStatusText("Confirmando que o jogo entrou…");
        }
        entryDetector.reset();
        if (entrySignature == null) {
            entrySignature = loadEntrySignature(pendingName, pendingAppId);
        }
        // A pendência continua viva durante a verificação (para poder
        // tocar em Jogar de novo e salvar a assinatura); o prazo dela
        // vira o prazo da verificação.
        // Prazo da pendência um pouco além do da verificação, para o
        // loadPending não expirar a tentativa no meio da conferência.
        loadingHoldUntil = now + VERIFY_TIMEOUT_MS;
        deadline = loadingHoldUntil + 15000L;
        loadedUntil = deadline;
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putLong(KEY_UNTIL, deadline).apply();
        windowChangedAfterPlay = false;
        frameBaseline = null;
        framePrevious = null;
        frameDiff = -1f;
        frameMotion = -1f;
        frameDark = -1f;
        frameUsable = false;
        frameSeq = 0L;
        frameCapturedAt = 0L;
        frameProbeLogged = false;
        // Linha de base do quadro: a própria tela de carregamento.
        // Se o sistema capturar o overlay, os quadros seguintes serão
        // quase iguais a ela e o sinal é descartado; se capturar o
        // que está embaixo, a diferença vira sinal de jogo.
        probeFrame(true);
        armLoadingWatchdog();
        scheduleHoldPoll(300L);
        diagTimed("Verificando se entrou no jogo (assinatura do ensino: "
                + (entrySignature != null && !entrySignature.isEmpty()
                        ? "presente, pacote " + entrySignature.pkg
                        : "ainda não há — vou salvar quando confirmar")
                + ").");
        return true;
    }

    private void pollLoadingHold() {
        nextHoldPollAt = 0L;
        if (!loadingShown || loadingState != LOADING_HOLD
                || !verifyingEntry) return;
        long now = System.currentTimeMillis();
        if (now - lastFrameProbeAt >= 2000L) probeFrame(false);
        GameEntryDetector.Snapshot snap = snapshotForeground();
        long elapsed = now - verifyStartedAt;
        long totalElapsed = now - verifyTotalStartedAt;
        GameEntryDetector.Result result = entryDetector.evaluate(
                snap, entrySignature, true, homeTapped, elapsed);
        verifyLastStrong = snap.strongContrary();
        verifyLastWeakPlay = snap.playVisible || snap.installVisible;
        if (loadingView != null) {
            loadingView.setStatusText(elapsed < 6000L
                    ? "Confirmando que o jogo entrou…"
                    : elapsed < 13000L
                            ? "O jogo pode estar compilando; aguardando…"
                            : "Quase lá; se não entrar, mostro o que houve.");
        }
        String summary = snap.pkg + " · janela " + snap.windowBounds
                + " (" + Math.round(snap.coverage * 100) + "%)"
                + (snap.windowTitle.isEmpty() ? ""
                        : " · título \"" + snap.windowTitle + "\"")
                + " · " + snap.nodeCount + " nós ("
                + snap.visibleNodeCount + " visíveis)"
                + (snap.landscape ? " · deitado" : " · em pé")
                + (snap.playVisible
                        ? " · Jogar visível x" + snap.playCount : "")
                + (snap.installVisible ? " · Instalar visível" : "")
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
                                + " idade " + snap.frameAgeMs + "ms"
                        : " · quadro indisponível")
                + " · janelas [" + snap.windowsSummary + "]"
                + " · " + (elapsed / 1000L) + "s";
        // Diagnóstico enxuto: na v19 cada poll com segundo/nó diferente
        // virava linha e enchia o teto de 90, descartando justamente
        // as linhas finais da decisão.
        if (!result.reason.equals(verifyLastReason)
                || now - verifyLastDiagAt >= 5000L) {
            verifyLastSnapshot = summary;
            verifyLastReason = result.reason;
            verifyLastDiagAt = now;
            diagTimed("Verificação: " + summary + " → " + result.verdict
                    + " (" + result.reason + ").");
        }

        switch (result.verdict) {
            case ENTERED_CONFIRMED: {
                diagTimed("Entrou confirmado: " + result.reason + ".");
                diagConclusion(result.proofConfirmed
                        ? "entrou no jogo (confirmado por sinais, "
                                + (elapsed / 1000L)
                                + "s desde o Jogar); tela saiu com fade."
                        : "tela saiu por tempo sem prova de entrada ("
                                + (elapsed / 1000L)
                                + "s desde o Jogar); se o jogo não tinha "
                                + "entrado, é este o ponto a corrigir.");
                // Assinatura só de confirmação com prova: salvar a
                // tela da saída por tempo envenenava a próxima
                // abertura (podia ser o detalhe do GameHub).
                if (result.proofConfirmed
                        && GameEntryDetector.worthSavingProven(snap)) {
                    saveEntrySignature(pendingName, pendingAppId, snap,
                            "confirmação automática com prova");
                } else if (!result.proofConfirmed) {
                    diagTimed("Assinatura não salva: saída por tempo "
                            + "não prova que a tela é o jogo.");
                }
                verifyingEntry = false;
                hideLoading(500L);
                clearAttemptState();
                return;
            }
            case BACK_TO_LAUNCHER: {
                diagTimed("Voltou para "
                        + (snap.self ? "o M.A.R.K" : "a tela inicial")
                        + " e ficou.");
                if (snap.self) {
                    diagConclusion("o jogo não assumiu: voltou para "
                            + "o M.A.R.K.");
                    verifyingEntry = false;
                    hideLoading(400L);
                    clearAttemptState();
                } else {
                    failVerification("Voltou para a tela inicial.",
                            "O jogo não assumiu. Copie o diagnóstico "
                                    + "e mande para o Jarvis.");
                }
                return;
            }
            case STILL_GAMEHUB: {
                boolean retryDue = snap.strongContrary()
                        && verifyRetries < 2
                        && elapsed >= 3000L
                        && now - verifyLastRetryAt >= 4000L;
                // Só tocar em Jogar de novo se houver UM Jogar na tela
                // (o do detalhe). Na biblioteca há um por jogo e a v19
                // podia abrir o jogo errado.
                if (retryDue && snap.playVisible && snap.playCount == 1) {
                    verifyRetries++;
                    verifyLastRetryAt = now;
                    boolean tapped = tapPlayAgain();
                    diagTimed("Continuava no GameHub com um Jogar "
                            + "visível; " + (tapped
                                    ? "toquei em Jogar de novo"
                                    : "tentei tocar em Jogar de novo, "
                                            + "mas o toque falhou")
                            + " (" + verifyRetries + "/2).");
                    if (tapped) restartVerifyAttempt(now);
                    break;
                }
                if (retryDue && !snap.playVisible && elapsed >= 6000L) {
                    verifyRetries++;
                    verifyLastRetryAt = now;
                    boolean tapped = tapGameAgain();
                    diagTimed("Continuava na interface do GameHub sem "
                            + "Jogar; " + (tapped
                                    ? "toquei no jogo de novo"
                                    : "tentei tocar no jogo de novo, "
                                            + "mas não casou")
                            + " (" + verifyRetries + "/2).");
                    if (tapped) restartVerifyAttempt(now);
                    break;
                }
                if (snap.strongContrary()
                        && ((verifyRetries >= 2 && totalElapsed >= 20000L)
                            || totalElapsed >= 30000L)) {
                    failVerification("Não entrou no jogo.",
                            "O GameHub continuou na tela. Copie o "
                                    + "diagnóstico e mande para o Jarvis.");
                    return;
                }
                break;
            }
            default:
                break;
        }

        if (now >= loadingHoldUntil) {
            if (verifyLastStrong || verifyLastWeakPlay) {
                failVerification("Não entrou no jogo.",
                        "O GameHub continuou na tela. Copie o "
                                + "diagnóstico e mande para o Jarvis.");
            } else {
                failVerification("Não confirmei a entrada.",
                        "Se o jogo abriu, segure a tela para sair. "
                                + "Copie o diagnóstico para o Jarvis.");
            }
            return;
        }
        scheduleHoldPoll(320L);
    }

    /**
     * Novo toque em Jogar = nova tentativa: relógio de cobertura,
     * detector e sinais latched recomeçam (na v19 o relógio seguia
     * do primeiro toque e a saída por tempo podia cair logo depois
     * do segundo toque). O teto total da verificação não muda.
     */
    private void restartVerifyAttempt(long now) {
        verifyStartedAt = now;
        entryDetector.reset();
        windowChangedAfterPlay = false;
        framePrevious = null;
        frameMotion = -1f;
    }

    /** Falha explicada na própria tela, com oferta de ensinar. */
    private void failVerification(String title, String sub) {
        diagTimed("Verificação falhou: " + title + " " + sub);
        diagConclusion("não confirmou a entrada: " + title
                + " Último sinal: " + verifyLastReason);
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
        snap.frameSeq = frameSeq;
        snap.frameAgeMs = frameCapturedAt > 0L
                ? System.currentTimeMillis() - frameCapturedAt : -1L;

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
                    float cover = 0f;
                    long screenArea0 = (long) real.x * real.y;
                    if (screenArea0 > 0 && wb.width() > 0
                            && wb.height() > 0) {
                        cover = Math.min(1f, (float) ((long) wb.width()
                                * wb.height()) / screenArea0);
                    }
                    int score = (w.isActive() ? 100 : 0)
                            + (w.isFocused() ? 50 : 0)
                            + Math.round(cover * 40f);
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
                snap.playCount = countPlayButtons(nodes);
                snap.playVisible = snap.playCount > 0;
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
        // Se o callback nunca voltar, não prender o sinal para sempre.
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                if (frameProbeInFlight
                        && System.currentTimeMillis()
                                - lastFrameProbeAt >= 4000L) {
                    frameProbeInFlight = false;
                    frameUsable = false;
                }
            }
        }, 4200L);
        try {
            if (frameExecutor == null || frameExecutor.isShutdown()) {
                frameExecutor = Executors.newSingleThreadExecutor();
            }
            Executor executor = frameExecutor;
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
                                    frameSeq++;
                                    frameCapturedAt =
                                            System.currentTimeMillis();
                                    return;
                                }
                                frameDiff = meanAbsDiff(thumb,
                                        frameBaseline);
                                frameMotion = framePrevious != null
                                        ? meanAbsDiff(thumb,
                                                framePrevious) : 0f;
                                frameDark = darkRatio(thumb);
                                framePrevious = thumb;
                                frameSeq++;
                                frameCapturedAt =
                                        System.currentTimeMillis();
                                // Quadro quase igual à base = o sistema
                                // capturou o overlay; não usar como
                                // sinal. Diferente = é o que está em
                                //baixo (jogo/GameHub).
                                frameUsable = frameDiff >= 6f;
                                if (!frameProbeLogged) {
                                    frameProbeLogged = true;
                                    final String line =
                                            "Quadro em memória: diff "
                                            + Math.round(frameDiff)
                                            + " vs tela de carregamento"
                                            + (frameUsable
                                                    ? " (utilizável)"
                                                    : " (capturou o "
                                                            + "overlay; "
                                                            + "descartado)")
                                            + ". Nenhuma imagem salva.";
                                    handler.post(new Runnable() {
                                        @Override public void run() {
                                            diagTimed(line);
                                        }
                                    });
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
                                final String line = "Quadro em memória "
                                        + "indisponível (erro "
                                        + errorCode + "); seguindo sem "
                                        + "esse sinal.";
                                handler.post(new Runnable() {
                                    @Override public void run() {
                                        diagTimed(line);
                                    }
                                });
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
            if (captureSigStreak >= 3) {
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
        String sub = "Copie o diagnóstico e mande para o Jarvis.";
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
        armLoadingWatchdog();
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
        armLoadingWatchdog();
        handler.postDelayed(loadingFailedDismiss,
                LOADING_FAILED_DISMISS_MS);
        diagTimed("Tela de carregamento mostrando: " + title);
        return true;
    }

    /**
     * Botão Copiar diagnóstico da tela de falha: o texto já vai curto
     * e com a conclusão no topo, pronto para colar para o Jarvis.
     * A tela continua aberta (com o prazo de sumir renovado).
     */
    private void copyDiagnosticFromLoading() {
        try {
            ClipboardManager clipboard = (ClipboardManager)
                    getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboard != null) {
                clipboard.setPrimaryClip(ClipData.newPlainText(
                        "M.A.R.K diagnóstico", diagnosticText(this)));
            }
            Toast.makeText(this,
                    "Diagnóstico copiado. Cole para o Jarvis.",
                    Toast.LENGTH_LONG).show();
            diagTimed("Diagnóstico copiado da tela de falha.");
        } catch (Exception ignored) {
            Toast.makeText(this,
                    "Não consegui copiar; está em bolinha → "
                            + "Configurações → Diagnóstico.",
                    Toast.LENGTH_LONG).show();
        }
        if (loadingShown && loadingState == LOADING_FAILED) {
            handler.removeCallbacks(loadingFailedDismiss);
            handler.postDelayed(loadingFailedDismiss,
                    LOADING_FAILED_DISMISS_MS);
        }
    }

    /**
     * Toque longo ou Voltar: cancela a automação pendente e sai.
     * Se a tela por baixo já é o jogo, isso é confirmação manual:
     * salvar a assinatura para a próxima abertura confirmar sozinha.
     */
    private void cancelLoadingByUser() {
        if (!loadingShown) return;
        if (loadingState == LOADING_DISMISSING) {
            // Fade travado: toque longo/Voltar remove já.
            removeLoadingNow();
            return;
        }
        boolean wasFailed = loadingState == LOADING_FAILED;
        try {
            if (!wasFailed && !pendingName.isEmpty()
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
        if (!wasFailed) {
            diagConclusion("tela tirada na mão pelo usuário antes "
                    + "de confirmar.");
        }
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
        final int generation = ++loadingFadeGeneration;
        view.animate().cancel();
        view.animate().alpha(0f).setDuration(fadeMs)
                .withEndAction(new Runnable() {
                    @Override public void run() {
                        if (generation == loadingFadeGeneration
                                && loadingView == view
                                && loadingState == LOADING_DISMISSING) {
                            removeLoadingNow();
                        }
                    }
                }).start();
        // Rede de segurança: se o fade travar (animação cancelada,
        // janela desanexada, tela apagada), a janela sai mesmo assim.
        // Na v19 o watchdog era cancelado aqui e um fade travado
        // prendia o overlay semitransparente sobre o jogo, sem
        // toque longo/Voltar funcionarem.
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                if (generation == loadingFadeGeneration
                        && loadingShown
                        && loadingState == LOADING_DISMISSING) {
                    diagTimed("Fade de saída travou; removendo a tela "
                            + "de carregamento na marra.");
                    removeLoadingNow();
                }
            }
        }, fadeMs + 1500L);
    }

    /** Remove já, sem fade (ensinar, serviço desligando). */
    private void removeLoadingNow() {
        verifyingEntry = false;
        loadingFadeGeneration++;
        cancelLoadingTimers();
        loadingShown = false;
        loadingState = LOADING_NONE;
        loadingForName = "";
        loadingShownAt = 0L;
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
        // Quadro de antes do giro não vale: a linha de base em outra
        // orientação gerava diff/movimento enormes e pontuava como
        // se o jogo tivesse entrado.
        frameBaseline = null;
        framePrevious = null;
        frameUsable = false;
        frameMotion = -1f;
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
        diagLines.add("- " + line);
        // Anel: cabeçalho + conclusão ficam; o miolo antigo sai para
        // as linhas finais (a decisão) nunca serem descartadas.
        while (diagLines.size() > 70) {
            int drop = diagLines.size() > 2
                    && diagLines.get(2).startsWith("CONCLUSÃO:") ? 3 : 2;
            if (drop >= diagLines.size()) break;
            diagLines.remove(drop);
        }
        saveDiagnostic();
    }

    /** Conclusão curta logo abaixo do cabeçalho, fácil de ler/colar. */
    private void diagConclusion(String text) {
        diagStart();
        String line = "CONCLUSÃO: " + text;
        if (diagLines.size() > 2
                && diagLines.get(2).startsWith("CONCLUSÃO:")) {
            diagLines.set(2, line);
        } else {
            diagLines.add(Math.min(2, diagLines.size()), line);
        }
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
        // Automação acabou: sessão automática segue observando.
        schedulePortablePoll(300L);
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
                                + " vez(es))."
                        : chainFromShortcut
                                ? "Automação: saiu do GameHub depois do "
                                        + "atalho; jogo abrindo."
                                : homeTapped
                                        ? "Automação: tocou no atalho da "
                                                + "tela inicial."
                                        : "Automação: tocou em Jogar.")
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
            // Sem verificação de entrada: a tela calma já saiu ao
            // entrar no GameHub; se ainda estiver aqui, sai agora.
            // A sessão automática fica armada, sem bolinha.
            if (name != null && !name.isEmpty()) {
                armPortableConsole(this, pkg, name);
            }
            if (loadingShown
                    && (loadingState == LOADING_ACTIVE
                            || loadingState == LOADING_FAILED)) {
                hideLoading(350L);
            }
            diagConclusion("automação terminou; tela de "
                    + "carregamento fora e modo console "
                    + "automático ativo.");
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
                "com.samsung.android.launcher",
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
            scheduleHoldPoll(200L);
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
            if (!fgPkg.isEmpty()) {
                lastSeenForegroundPkg = fgPkg;
                if (targetPackages.contains(fgPkg)) {
                    exitLoadingOnGameHub(fgPkg,
                            "checagem da automação (primeiro plano)");
                }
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
        exitLoadingOnGameHub(pkg, "cadeia do atalho");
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

    /** Quantos botões Jogar visíveis (biblioteca tem um por jogo). */
    private int countPlayButtons(List<AccessibilityNodeInfo> nodes) {
        int count = 0;
        for (AccessibilityNodeInfo node : nodes) {
            if (!node.isVisibleToUser() || !node.isEnabled()) continue;
            String text = normalize(textOf(node.getText()));
            String desc = normalize(textOf(node.getContentDescription()));
            if ((isPlayLabel(text) && !isForbidden(text))
                    || (isPlayLabel(desc) && !isForbidden(desc))) {
                count++;
            }
        }
        return count;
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
