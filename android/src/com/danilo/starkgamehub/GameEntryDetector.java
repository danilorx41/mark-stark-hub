package com.danilo.starkgamehub;

import java.util.HashSet;
import java.util.Set;

/**
 * Pure "did it enter the game or not?" decision (v18).
 *
 * Android-free: the service builds a Snapshot of the foreground
 * window on each check and this detector classifies it, with
 * readable reasons for the diagnostic. The loading screen only
 * leaves on ENTERED_CONFIRMED — never on "don't know". Signals:
 *
 * - foreground package (game in another package, GameHub, launcher,
 *   M.A.R.K itself);
 * - Play button and GameHub UI markers still visible (if they are
 *   there, it did NOT enter — that is the GameHub screen);
 * - sparse full-screen surface (a game running inside the GameHub
 *   package becomes almost no accessible nodes);
 * - saved teach signature: how the opened game's screen looked when
 *   the user taught it (package, orientation, node count,
 *   characteristic texts, coverage) — the user's own suggestion;
 * - sustaining: the signal must hold for a few checks, so a
 *   transient window never becomes a false confirmation.
 */
final class GameEntryDetector {

    enum Verdict {
        /** Entrou: pode tirar a tela de carregamento com fade. */
        ENTERED_CONFIRMED,
        /** Sinais de jogo, ainda sustentando para confirmar. */
        ENTERING,
        /** Continua na interface do GameHub (Jogar/biblioteca/detalhe). */
        STILL_GAMEHUB,
        /** Voltou para a tela inicial ou para o M.A.R.K. */
        BACK_TO_LAUNCHER,
        /** Sem janela legível agora; esperar mais um pouco. */
        UNKNOWN_WAIT
    }

    /** Foto da janela em primeiro plano numa verificação. */
    static final class Snapshot {
        String pkg = "";
        boolean targetPkg = false;   // pacote do GameHub/variantes
        boolean launcher = false;
        boolean self = false;        // o próprio M.A.R.K
        boolean systemUi = false;
        int nodeCount = -1;
        boolean playVisible = false;
        boolean installVisible = false;
        boolean gameHubUi = false;   // biblioteca/detalhe/abas do GameHub
        boolean landscape = false;
        float coverage = 0f;         // fração da tela que a janela ocupa
        String className = "";
        final Set<String> labels = new HashSet<String>();

        boolean foreign() {
            return pkg != null && !pkg.isEmpty() && !targetPkg
                    && !launcher && !self && !systemUi;
        }

        boolean sparseSurface() {
            return nodeCount >= 0 && nodeCount <= 6 && !playVisible
                    && !gameHubUi && coverage >= 0.85f;
        }
    }

    /** Assinatura da tela do jogo aberto, salva no ensino/confirmação. */
    static final class SavedSignature {
        String pkg = "";
        int nodeCount = -1;
        boolean landscape = false;
        float coverage = 0f;
        String className = "";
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
            sig.labels.addAll(s.labels);
            return sig;
        }
    }

    static final class Result {
        final Verdict verdict;
        final String reason;
        final int score;

        Result(Verdict verdict, String reason, int score) {
            this.verdict = verdict;
            this.reason = reason;
            this.score = score;
        }
    }

    // Sustaining: how many consecutive game-signal checks before
    // confirming (checks run every ~300-350ms).
    static final int CONFIRM_POLLS_FOREIGN = 2;  // ~0,6s em outro pacote
    static final int CONFIRM_POLLS_SURFACE = 3;  // ~0,9s de superfície
    static final int CONFIRM_POLLS_SAVED = 2;    // assinatura casando

    private int enteringStreak = 0;
    private String streakKind = "";

    void reset() {
        enteringStreak = 0;
        streakKind = "";
    }

    /**
     * Classifies a snapshot. playTapped/shortcutTapped say the
     * automation already did its part; without that, "entered" is
     * not even considered (still in the scramble).
     */
    Result evaluate(Snapshot s, SavedSignature saved,
                    boolean playTapped, boolean shortcutTapped) {
        if (s == null || s.pkg == null || s.pkg.isEmpty()
                || s.systemUi) {
            return wait("sem janela de aplicativo legível");
        }
        if (s.self) {
            reset();
            return new Result(Verdict.BACK_TO_LAUNCHER,
                    "voltou para o M.A.R.K", 0);
        }
        if (s.launcher) {
            reset();
            return new Result(Verdict.BACK_TO_LAUNCHER,
                    "voltou para a tela inicial", 0);
        }
        if (!playTapped && !shortcutTapped) {
            reset();
            return new Result(Verdict.STILL_GAMEHUB,
                    "automação ainda não tocou em Jogar/atalho", 0);
        }

        // GameHub UI still on screen = did not enter, period.
        // (True even if the saved signature partly matches: a visible
        // Play button is stronger counter-evidence.)
        if (s.targetPkg && (s.playVisible || s.installVisible)) {
            reset();
            return new Result(Verdict.STILL_GAMEHUB,
                    s.playVisible
                            ? "botão Jogar ainda visível no GameHub"
                            : "instalar/baixar visível no GameHub", 0);
        }
        if (s.targetPkg && s.gameHubUi && !s.sparseSurface()) {
            reset();
            return new Result(Verdict.STILL_GAMEHUB,
                    "interface do GameHub ainda visível (" + s.nodeCount
                            + " nós)", 0);
        }

        int score = 0;
        StringBuilder why = new StringBuilder();
        String kind = "";

        if (s.foreign()) {
            score += 60;
            kind = "foreign";
            why.append("jogo em outro pacote (").append(s.pkg).append(")");
            if (s.coverage >= 0.85f) {
                score += 15;
                why.append(", tela cheia");
            }
            if (s.nodeCount >= 0 && s.nodeCount <= 12) {
                score += 10;
                why.append(", poucos nós (").append(s.nodeCount).append(")");
            }
        } else if (s.targetPkg && s.sparseSurface()) {
            score += 55;
            kind = "surface";
            why.append("superfície do jogo dentro do GameHub (")
                    .append(s.nodeCount).append(" nós, cobertura ")
                    .append(Math.round(s.coverage * 100)).append("%)");
            if (s.landscape) {
                score += 10;
                why.append(", deitado");
            }
        }

        // Saved teach signature: a strong boost when it matches.
        int savedScore = savedMatchScore(s, saved);
        if (savedScore > 0) {
            score += savedScore;
            if (kind.isEmpty()) kind = "saved";
            else kind = "saved+" + kind;
            if (why.length() > 0) why.append("; ");
            why.append("assinatura do ensino casou (+")
                    .append(savedScore).append(")");
        }

        if (score < 55) {
            // Neither clear GameHub nor clear game: wait, don't fake it.
            enteringStreak = 0;
            streakKind = "";
            return wait("sinais fracos (pacote " + s.pkg + ", "
                    + s.nodeCount + " nós, cobertura "
                    + Math.round(s.coverage * 100) + "%, pontos "
                    + score + ")");
        }

        if (!kind.equals(streakKind)) {
            streakKind = kind;
            enteringStreak = 1;
        } else {
            enteringStreak++;
        }
        int needed = kind.startsWith("saved")
                ? CONFIRM_POLLS_SAVED
                : "foreign".equals(kind)
                        ? CONFIRM_POLLS_FOREIGN : CONFIRM_POLLS_SURFACE;
        if (enteringStreak >= needed) {
            return new Result(Verdict.ENTERED_CONFIRMED,
                    why + " — sustentado por " + enteringStreak
                            + " verificações", score);
        }
        return new Result(Verdict.ENTERING,
                why + " — confirmando (" + enteringStreak + "/"
                        + needed + ")", score);
    }

    private Result wait(String reason) {
        return new Result(Verdict.UNKNOWN_WAIT, reason, 0);
    }

    /**
     * How well the current screen matches the saved opened-game
     * signature. A different package zeroes it; orientation, nodes,
     * window class and characteristic texts add up. Capped so it
     * never confirms alone a GameHub screen sharing some texts.
     */
    static int savedMatchScore(Snapshot s, SavedSignature saved) {
        if (s == null || saved == null || saved.isEmpty()) return 0;
        if (!saved.pkg.equals(s.pkg)) return 0;
        if (s.playVisible || s.installVisible) return 0;
        int score = 20;
        if (saved.landscape == s.landscape) score += 8;
        if (saved.nodeCount >= 0 && s.nodeCount >= 0) {
            int diff = Math.abs(saved.nodeCount - s.nodeCount);
            if (diff <= 3) score += 14;
            else if (diff <= 10) score += 8;
            else if (saved.nodeCount <= 6 && s.nodeCount <= 6) score += 10;
        }
        if (!saved.className.isEmpty()
                && saved.className.equals(s.className)) score += 8;
        if (!saved.labels.isEmpty() && !s.labels.isEmpty()) {
            int common = 0;
            for (String label : saved.labels) {
                if (s.labels.contains(label)) common++;
            }
            if (common > 0) {
                score += Math.min(20,
                        6 + common * 14 / Math.max(1, saved.labels.size()));
            }
        }
        if (saved.coverage >= 0.85f && s.coverage >= 0.85f) score += 6;
        return Math.min(score, 55);
    }

    /**
     * Is this screen worth SAVING as the opened-game signature?
     * Only when it already looks like a real game (another package
     * full-screen or a sparse surface), never the GameHub UI.
     */
    static boolean worthSaving(Snapshot s) {
        if (s == null || s.pkg == null || s.pkg.isEmpty()) return false;
        if (s.self || s.launcher || s.systemUi) return false;
        if (s.playVisible || s.installVisible || s.gameHubUi) return false;
        if (s.foreign()) return s.coverage >= 0.7f;
        return s.targetPkg && s.sparseSurface();
    }
}
