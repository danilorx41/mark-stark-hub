package com.danilo.starkgamehub;

import java.util.HashSet;
import java.util.Set;

/**
 * Pure "did it enter the game or not?" decision (v19 revision).
 *
 * v19 confirmed too early in the cases that matter on the user's
 * device (reproduced in an off-device harness):
 *
 * - the GameHub detail hidden under the opaque overlay (nodes exist,
 *   invisible) confirmed in ~1s: "invisible nodes + window changed"
 *   scored points as if it were the game, with no minimum coverage
 *   time;
 * - any window from another package (dialog, booster) confirmed in
 *   ~1s, even a small one;
 * - the saved signature could be the detail screen itself (saved on
 *   the pragmatic exit or when taking the screen away by hand while
 *   still on the detail) and then matched the detail in ~0.6s —
 *   poisoning that reinforced itself on every opening;
 * - the timeout exit left even with Play visible (a weak signal held
 *   nothing back), showing the scramble;
 * - returning to M.A.R.K/the launcher for an instant ended it at once.
 *
 * New design, less dependent on fragile signals:
 *
 * - MINIMUM COVERAGE TIME per kind of proof: game in another package
 *   full-screen >= 2.5s; proof with a frame >= 5s; node/signature
 *   points alone >= 6s. Before that no score confirms, however high.
 *   The clock starts at the Play tap (the service passes the time
 *   since the tap, not since verification started).
 * - Confirmation requires a score sustained over >= 3 checks spanning
 *   >= 1.1s (not 2 polls of 320ms in a transient window).
 * - VISIBLE Play/Install/UI block confirmation by points and hold back
 *   the timeout exit (a weak signal also counts, with its own
 *   deadline); only the hard cap exits over weak markers, never over
 *   visible Play/Install or a strong signal (those cases end on the
 *   service's failure screen).
 * - A frame only scores while fresh (age <= 3.5s) and each new capture
 *   counts once (frameSeq): a stale frame repeated at every poll does
 *   not become proof. The difference must be large (>= 25) so it is
 *   not the loading screen's own animation.
 * - The signature only scores with evidence that tells screens apart
 *   (non-generic labels in common, or compatible class+title/nodes);
 *   package+orientation+coverage alone are worth zero. And it is only
 *   SAVED from a confirmation with proof (never from the timeout exit)
 *   or from a clearly-game screen (foreign full-screen or sparse
 *   surface) — a dense hidden detail never becomes a signature.
 * - Guaranteed exit with an honest cap: with no strong contrary
 *   signal, it exits by timeout at ~13s (weak signal absent for 4s)
 *   and at ~20s at the latest; with a persistent strong contrary
 *   signal the service ends it, with a failure screen and a
 *   copy-diagnostics button — it never hangs.
 * - Launcher/M.A.R.K only ends it if sustained for >= 1.6s.
 */
final class GameEntryDetector {

    enum Verdict {
        ENTERED_CONFIRMED,
        ENTERING,
        STILL_GAMEHUB,
        BACK_TO_LAUNCHER,
        UNKNOWN_WAIT
    }

    static final class Snapshot {
        String pkg = "";
        boolean targetPkg = false;
        boolean launcher = false;
        boolean self = false;
        boolean systemUi = false;
        int nodeCount = -1;
        int visibleNodeCount = -1;
        boolean playVisible = false;
        int playCount = 0;
        boolean installVisible = false;
        boolean gameHubUi = false;        // VISIBLE markers
        boolean gameHubUiHidden = false;  // markers only hidden
        boolean landscape = false;
        float coverage = 0f;
        String className = "";
        String windowTitle = "";
        String windowBounds = "";
        boolean windowActive = false;
        boolean windowFocused = false;
        boolean titleMatchesGame = false;
        String windowsSummary = "";
        // Recent window events (accessibility service).
        String eventPkg = "";
        String eventClass = "";
        long msSinceWindowEvent = -1L;
        boolean windowChangedAfterPlay = false;
        // In-memory frame (-1 = unavailable/unusable).
        float frameDiff = -1f;    // 0..255 vs baseline
        float frameMotion = -1f;  // 0..255 vs previous frame
        float frameDark = -1f;    // 0..1 fraction of dark pixels
        boolean frameUsable = false;
        long frameSeq = 0L;       // increments on each new capture
        long frameAgeMs = -1L;    // capture age (-1 = no frame)
        final Set<String> labels = new HashSet<String>();

        boolean foreign() {
            return pkg != null && !pkg.isEmpty() && !targetPkg
                    && !launcher && !self && !systemUi;
        }

        boolean sparseSurface() {
            return nodeCount >= 0 && nodeCount <= 6 && !playVisible
                    && !gameHubUi && coverage >= 0.85f;
        }

        /** Empty/invisible nodes: typical under an opaque overlay or a game. */
        boolean nodesEmptyOrInvisible() {
            return nodeCount <= 1
                    || (visibleNodeCount >= 0 && visibleNodeCount <= 2
                            && nodeCount > 6);
        }

        /**
         * Strong proof it is still in the GameHub UI.
         * Play alone (could be a false positive from a game control)
         * or a hidden marker are NOT strong proof.
         */
        boolean strongContrary() {
            if (!targetPkg) return false;
            boolean dense = nodeCount > 30 || visibleNodeCount > 25;
            if ((playVisible || installVisible)
                    && (gameHubUi || dense || visibleNodeCount > 12)) {
                return true;
            }
            return gameHubUi && dense;
        }

        boolean weakContrary() {
            return targetPkg && (playVisible || installVisible
                    || gameHubUi);
        }

        /** Frame fresh enough to score. */
        boolean frameFresh() {
            return frameUsable && frameSeq > 0L
                    && frameAgeMs >= 0L && frameAgeMs <= FRAME_MAX_AGE_MS;
        }
    }

    static final class SavedSignature {
        String pkg = "";
        int nodeCount = -1;
        boolean landscape = false;
        float coverage = 0f;
        String className = "";
        String windowTitle = "";
        final Set<String> labels = new HashSet<String>();

        boolean isEmpty() {
            return pkg == null || pkg.isEmpty();
        }

        static SavedSignature from(Snapshot s) {
            SavedSignature sig = new SavedSignature();
            sig.pkg = s.pkg;
            sig.nodeCount = s.nodeCount;
            sig.landscape = s.landscape;
            sig.coverage = s.coverage;
            sig.className = s.className;
            sig.windowTitle = s.windowTitle;
            sig.labels.addAll(s.labels);
            return sig;
        }
    }

    static final class Result {
        final Verdict verdict;
        final String reason;
        final int score;
        /** Confirmed with proof (it was not a timeout exit). */
        final boolean proofConfirmed;

        Result(Verdict verdict, String reason, int score) {
            this(verdict, reason, score, false);
        }

        Result(Verdict verdict, String reason, int score,
               boolean proofConfirmed) {
            this.verdict = verdict;
            this.reason = reason;
            this.score = score;
            this.proofConfirmed = proofConfirmed;
        }
    }

    // Minimum coverage times since the Play tap, per kind of proof.
    static final long MIN_COVER_FOREIGN_MS = 2500L;
    static final long MIN_COVER_FRAME_MS = 5000L;
    static final long MIN_COVER_SCORE_MS = 6000L;
    // Sustained score: polls and minimum streak duration.
    static final int CONFIRM_POLLS = 3;
    static final long CONFIRM_SPAN_MS = 1100L;
    static final int CONFIRM_SCORE = 60;
    // Timeout exit (guaranteed, but without showing the scramble for nothing).
    static final long PRAGMATIC_MIN_ELAPSED_MS = 13000L;
    static final long PRAGMATIC_NO_STRONG_MS = 8000L;
    static final long PRAGMATIC_NO_WEAK_MS = 4000L;
    static final long PRAGMATIC_HARD_MS = 20000L;
    static final long PRAGMATIC_HARD_NO_STRONG_MS = 6000L;
    static final long UNREADABLE_MIN_ELAPSED_MS = 15000L;
    static final long UNREADABLE_HARD_MS = 21000L;
    // Launcher/M.A.R.K sustained, to end it.
    static final long BACK_SUSTAIN_MS = 1600L;
    // Frame: freshness and minimum difference so it is not the overlay itself.
    static final long FRAME_MAX_AGE_MS = 3500L;
    static final float FRAME_DIFF_MIN = 25f;

    private int enteringStreak = 0;
    private long enteringSinceElapsed = -1L;
    private long lastStrongElapsed = -1L;
    private long lastWeakElapsed = -1L;
    private long backSinceElapsed = -1L;
    private long lastFrameSeqCounted = 0L;
    private int frameProofs = 0;

    void reset() {
        enteringStreak = 0;
        enteringSinceElapsed = -1L;
        lastStrongElapsed = -1L;
        lastWeakElapsed = -1L;
        backSinceElapsed = -1L;
        lastFrameSeqCounted = 0L;
        frameProofs = 0;
    }

    Result evaluate(Snapshot s, SavedSignature saved,
                    boolean playTapped, boolean shortcutTapped) {
        return evaluate(s, saved, playTapped, shortcutTapped, 0L);
    }

    /**
     * elapsedMs = time since the Play/shortcut tap that opened this
     * attempt (the service restarts this clock on each new tap).
     */
    Result evaluate(Snapshot s, SavedSignature saved,
                    boolean playTapped, boolean shortcutTapped,
                    long elapsedMs) {
        if (s == null) return wait("sem snapshot");
        if (!playTapped && !shortcutTapped) {
            reset();
            return new Result(Verdict.STILL_GAMEHUB,
                    "automação ainda não tocou em Jogar/atalho", 0);
        }
        if (s.self || s.launcher) {
            enteringStreak = 0;
            enteringSinceElapsed = -1L;
            if (backSinceElapsed < 0L) backSinceElapsed = elapsedMs;
            if (elapsedMs - backSinceElapsed >= BACK_SUSTAIN_MS) {
                return new Result(Verdict.BACK_TO_LAUNCHER,
                        s.self ? "voltou para o M.A.R.K e ficou"
                                : "voltou para a tela inicial e ficou", 0);
            }
            return wait((s.self ? "M.A.R.K" : "tela inicial")
                    + " em primeiro plano há "
                    + (elapsedMs - backSinceElapsed)
                    + "ms (pode ser transição; aguardando sustentar)");
        }
        backSinceElapsed = -1L;

        boolean unreadable = s.pkg == null || s.pkg.isEmpty()
                || s.systemUi;
        if (s.strongContrary()) {
            lastStrongElapsed = elapsedMs;
            lastWeakElapsed = elapsedMs;
            enteringStreak = 0;
            enteringSinceElapsed = -1L;
            return new Result(Verdict.STILL_GAMEHUB,
                    (s.playVisible ? "Jogar visível"
                            : s.installVisible ? "Instalar visível"
                                    : "interface do GameHub visível")
                            + " com " + s.nodeCount + " nós ("
                            + s.visibleNodeCount + " visíveis)", 0);
        }
        if (s.weakContrary()) lastWeakElapsed = elapsedMs;
        long noStrongFor = lastStrongElapsed < 0L
                ? elapsedMs : elapsedMs - lastStrongElapsed;
        long noWeakFor = lastWeakElapsed < 0L
                ? elapsedMs : elapsedMs - lastWeakElapsed;

        // A new frame counts only once as proof.
        if (s.frameFresh() && s.frameSeq != lastFrameSeqCounted) {
            lastFrameSeqCounted = s.frameSeq;
            if (s.frameDiff >= FRAME_DIFF_MIN
                    && (s.frameMotion >= 5f || s.frameMotion <= 2f)) {
                frameProofs++;
            }
        }

        int score = 0;
        StringBuilder why = new StringBuilder();
        if (s.foreign()) {
            if (s.coverage >= 0.8f) score += 60;
            else if (s.coverage >= 0.65f) score += 50;
            else if (s.coverage >= 0.4f) score += 25;
            else score += 10;
            why.append("janela em outro pacote (").append(s.pkg)
                    .append(", cobertura ")
                    .append(Math.round(s.coverage * 100)).append("%)");
            if (s.nodeCount >= 0 && s.nodeCount <= 12) score += 10;
            if (s.landscape) score += 5;
            if (s.windowActive) score += 5;
        } else if (s.targetPkg) {
            if (s.sparseSurface()) {
                score += 45;
                why.append("superfície esparsa do jogo (")
                        .append(s.nodeCount).append(" nós)");
            } else if (s.nodesEmptyOrInvisible()
                    && s.coverage >= 0.8f) {
                // Worth less than in v19: a detail hidden under the
                // overlay looks exactly like this.
                score += 40;
                why.append("nós vazios/invisíveis sob o overlay com "
                        + "janela cheia (").append(s.nodeCount)
                        .append(" nós, ").append(s.visibleNodeCount)
                        .append(" visíveis)");
            } else if (!s.weakContrary() && s.coverage >= 0.85f) {
                score += 30;
                why.append("interface do GameHub não detectável em "
                        + "janela cheia (").append(s.nodeCount)
                        .append(" nós)");
                if (s.landscape) score += 5;
            } else if (!s.weakContrary()) {
                score += 18;
                why.append("sem Jogar/interface visíveis (")
                        .append(s.nodeCount).append(" nós, cobertura ")
                        .append(Math.round(s.coverage * 100))
                        .append("%)");
            }
            if (s.gameHubUiHidden && !s.gameHubUi) {
                score += 5;
                why.append("; marcadores do GameHub só escondidos");
            }
        }
        if (s.windowChangedAfterPlay
                && (s.targetPkg || s.foreign())
                && s.msSinceWindowEvent >= 0L
                && s.msSinceWindowEvent <= 6000L) {
            score += 8;
            if (why.length() > 0) why.append("; ");
            why.append("janela mudou depois do Jogar (")
                    .append(s.eventPkg).append(")");
        }
        if (s.frameFresh()) {
            if (s.frameDiff >= FRAME_DIFF_MIN) {
                score += 15;
                if (why.length() > 0) why.append("; ");
                why.append("quadro fresco difere da linha de base ("
                        + Math.round(s.frameDiff) + ")");
                if (s.frameMotion >= 6f) {
                    score += 10;
                    why.append("; quadro em movimento ("
                            + Math.round(s.frameMotion) + ")");
                } else if (s.frameDark >= 0.9f
                        && elapsedMs >= MIN_COVER_FRAME_MS) {
                    score += 5;
                    why.append("; quadro escuro (compilando/carregando)");
                }
            }
        }
        int savedScore = savedMatchScore(s, saved);
        if (savedScore >= 12 && !s.weakContrary()) {
            score += savedScore;
            if (why.length() > 0) why.append("; ");
            why.append("assinatura salva casou (+")
                    .append(savedScore).append(")");
        }
        if (!s.weakContrary() && !unreadable
                && elapsedMs >= MIN_COVER_SCORE_MS && s.targetPkg) {
            score += 10;
            if (why.length() > 0) why.append("; ");
            why.append("sem interface visível há ")
                    .append(noWeakFor / 1000L).append("s");
        }

        // Kind of proof and its minimum coverage time.
        boolean foreignProof = s.foreign() && s.coverage >= 0.65f
                && !s.installVisible;
        boolean frameProof = s.targetPkg && frameProofs >= 2;
        long minCover = foreignProof ? MIN_COVER_FOREIGN_MS
                : frameProof ? MIN_COVER_FRAME_MS
                        : MIN_COVER_SCORE_MS;
        // After strong proof of UI, require a breather without
        // it: visibility flickering under the overlay must not confirm
        // during the detail's hidden phase.
        boolean candidate = score >= CONFIRM_SCORE
                && !unreadable
                && (s.foreign() ? foreignProof
                        : !s.weakContrary() && noStrongFor >= 3000L)
                && elapsedMs >= minCover;

        if (candidate) {
            if (enteringStreak == 0) enteringSinceElapsed = elapsedMs;
            enteringStreak++;
            long span = elapsedMs - enteringSinceElapsed;
            if (enteringStreak >= CONFIRM_POLLS
                    && span >= CONFIRM_SPAN_MS) {
                return new Result(Verdict.ENTERED_CONFIRMED,
                        why + " — sustentado por " + enteringStreak
                                + " verificações em " + span + "ms, "
                                + (elapsedMs / 1000L)
                                + "s desde o Jogar",
                        score, true);
            }
            return new Result(Verdict.ENTERING,
                    why + " — confirmando (" + enteringStreak + "/"
                            + CONFIRM_POLLS + ", " + span + "/"
                            + CONFIRM_SPAN_MS + "ms)", score);
        }
        enteringStreak = 0;
        enteringSinceElapsed = -1L;

        // Timeout exit: guaranteed, but only after decent coverage
        // and with no recent visible Play/UI. The hard cap
        // exits over a weak signal (never over Install or a
        // strong contrary signal) so it never hangs.
        boolean eventPointsToGame = s.targetPkg || s.foreign()
                || (s.eventPkg != null && !s.eventPkg.isEmpty()
                        && !s.eventPkg.equals("com.android.systemui")
                        && !s.eventPkg.equals("com.danilo.starkgamehub"));
        if (!unreadable && !s.installVisible
                && elapsedMs >= PRAGMATIC_MIN_ELAPSED_MS
                && noStrongFor >= PRAGMATIC_NO_STRONG_MS
                && noWeakFor >= PRAGMATIC_NO_WEAK_MS) {
            return new Result(Verdict.ENTERED_CONFIRMED,
                    "saída por tempo sem sinal contrário: "
                            + (elapsedMs / 1000L)
                            + "s desde o Jogar, " + (noStrongFor / 1000L)
                            + "s sem prova forte e "
                            + (noWeakFor / 1000L)
                            + "s sem Jogar/interface visíveis (pacote "
                            + s.pkg + ", " + s.nodeCount + " nós, pontos "
                            + score + ")", score);
        }
        if (!unreadable && !s.installVisible && !s.playVisible
                && elapsedMs >= PRAGMATIC_HARD_MS
                && noStrongFor >= PRAGMATIC_HARD_NO_STRONG_MS) {
            return new Result(Verdict.ENTERED_CONFIRMED,
                    "saída pelo teto de tempo: "
                            + (elapsedMs / 1000L)
                            + "s desde o Jogar sem prova forte de "
                            + "interface há " + (noStrongFor / 1000L)
                            + "s (pacote " + s.pkg + ", " + s.nodeCount
                            + " nós, pontos " + score + ")", score);
        }
        if (unreadable && eventPointsToGame
                && ((elapsedMs >= UNREADABLE_MIN_ELAPSED_MS
                        && noStrongFor >= PRAGMATIC_NO_STRONG_MS)
                    || elapsedMs >= UNREADABLE_HARD_MS)) {
            return new Result(Verdict.ENTERED_CONFIRMED,
                    "saída por tempo com janela ilegível sob o overlay: "
                            + (elapsedMs / 1000L)
                            + "s desde o Jogar e nenhum sinal contrário "
                            + "forte (último evento: " + s.eventPkg + ")",
                    score);
        }
        if (unreadable) {
            return wait("janela ilegível sob o overlay (pacote \""
                    + s.pkg + "\", último evento " + s.eventPkg + ", "
                    + (elapsedMs / 1000L) + "s)");
        }
        if (s.weakContrary()) {
            return new Result(Verdict.STILL_GAMEHUB,
                    "sinal fraco de interface ("
                            + (s.playVisible ? "Jogar visível"
                                    : s.installVisible
                                            ? "Instalar visível"
                                            : "marcadores visíveis")
                            + ", " + s.nodeCount + " nós, "
                            + (elapsedMs / 1000L)
                            + "s) — aguardando sumir", score);
        }
        return wait("sinais fracos (pacote " + s.pkg + ", "
                + s.nodeCount + " nós, cobertura "
                + Math.round(s.coverage * 100) + "%, pontos " + score
                + ", " + (elapsedMs / 1000L) + "s desde o Jogar"
                + (score >= CONFIRM_SCORE
                        ? "; aguardando cobertura mínima de "
                                + (minCover / 1000L) + "s"
                        : "") + ")");
    }

    private Result wait(String reason) {
        return new Result(Verdict.UNKNOWN_WAIT, reason, 0);
    }

    private static boolean isGenericLabel(String label) {
        String[] generic = {"jogar", "play", "iniciar", "start",
                "continuar", "resume", "voltar", "back", "menu",
                "opcoes", "options", "configuracoes", "settings",
                "sair", "exit", "pausar", "pause", "gamehub",
                "biblioteca", "library", "inicio", "home"};
        for (String g : generic) {
            if (g.equals(label)) return true;
        }
        return label.length() < 4;
    }

    /**
     * The signature only scores with evidence that tells one screen
     * from another. In v19, package+orientation+nodes+class+title+
     * coverage added up to the cap with no label in common — the
     * detail screen matched itself.
     */
    static int savedMatchScore(Snapshot s, SavedSignature saved) {
        if (s == null || saved == null || saved.isEmpty()) return 0;
        if (!saved.pkg.equals(s.pkg)) return 0;
        if (s.strongContrary() || s.weakContrary()) return 0;
        int common = 0;
        if (!saved.labels.isEmpty() && !s.labels.isEmpty()) {
            for (String label : saved.labels) {
                if (!isGenericLabel(label) && s.labels.contains(label)) {
                    common++;
                }
            }
        }
        boolean classMatch = !saved.className.isEmpty()
                && saved.className.equals(s.className);
        boolean titleMatch = !saved.windowTitle.isEmpty()
                && saved.windowTitle.equals(s.windowTitle);
        int nodeDiff = (saved.nodeCount >= 0 && s.nodeCount >= 0)
                ? Math.abs(saved.nodeCount - s.nodeCount) : -1;
        boolean discriminating = common >= 1
                || (classMatch && saved.nodeCount >= 0
                        && saved.nodeCount <= 12
                        && s.nodeCount >= 0 && s.nodeCount <= 12)
                || (titleMatch && nodeDiff >= 0 && nodeDiff <= 10
                        && s.nodeCount <= 30);
        if (!discriminating) return 0;
        int score = 0;
        if (common >= 2) score += 18;
        else if (common == 1) score += 10;
        if (classMatch) score += 8;
        if (titleMatch) score += 6;
        if (saved.nodeCount >= 0 && saved.nodeCount <= 6
                && s.nodeCount >= 0 && s.nodeCount <= 6) score += 8;
        else if (nodeDiff >= 0 && nodeDiff <= 3) score += 6;
        else if (nodeDiff >= 0 && nodeDiff <= 10) score += 3;
        if (saved.landscape == s.landscape) score += 3;
        if (saved.coverage >= 0.8f && s.coverage >= 0.8f) score += 3;
        return Math.min(score, 30);
    }

    /**
     * Fit to save as a signature with no other proof? Only a clearly-
     * game screen: another package full-screen or a sparse surface.
     * A dense detail hidden under the overlay does NOT qualify —
     * that is how the signature got poisoned (v19).
     */
    static boolean worthSaving(Snapshot s) {
        if (s == null || s.pkg == null || s.pkg.isEmpty()) return false;
        if (s.self || s.launcher || s.systemUi) return false;
        if (s.strongContrary() || s.weakContrary()) return false;
        if (s.foreign()) {
            return s.coverage >= 0.8f && !s.installVisible;
        }
        return s.targetPkg && s.sparseSurface();
    }

    /**
     * Confirmation with proof (sustained score) may save even with
     * invisible nodes: the proof already separated game from detail
     * by time/signals. The timeout exit never calls this.
     */
    static boolean worthSavingProven(Snapshot s) {
        if (s == null || s.pkg == null || s.pkg.isEmpty()) return false;
        if (s.self || s.launcher || s.systemUi) return false;
        if (s.strongContrary() || s.weakContrary()) return false;
        if (s.foreign()) return s.coverage >= 0.65f;
        return s.targetPkg && s.coverage >= 0.7f;
    }

    /**
     * The user took the screen away by hand already inside the game:
     * manual confirmation only becomes a signature if the screen is
     * clearly the game. If underneath it is still the detail (dense,
     * hidden markers), do not save — otherwise the next opening
     * confirms on the detail.
     */
    static boolean worthSavingManual(Snapshot s) {
        if (!worthSaving(s)) return false;
        if (s.targetPkg && s.gameHubUiHidden && s.nodeCount > 30) {
            return false;
        }
        return true;
    }
}
