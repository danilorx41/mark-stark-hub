package com.danilo.starkgamehub;

import java.util.HashSet;
import java.util.Set;

/**
 * Pure "did it enter the game or not?" decision (v19).
 *
 * v18 depended too much on accessibility nodes under the opaque
 * overlay: on the user's Samsung they can come back invisible/empty,
 * and GameHub's tree can stay behind the game (hidden detail/tab
 * markers), so "UI gone" and "sparse surface" never matched and the
 * screen hung. v19 combines:
 *
 * - foreground package/window (bounds, title, active/focused);
 * - accessibility window events (package/class change after Play);
 * - STRONG contrary signal: Play/Install visible together with
 *   GameHub UI, or dense visible UI — only that holds the screen and
 *   retries Play. Hidden markers do not count;
 * - empty/invisible nodes with a full-screen window count in favour;
 * - an in-memory frame (diff vs the loading screen's own baseline,
 *   motion, darkness), when the system delivers what is underneath;
 * - the saved teach/manual-confirmation signature;
 * - time: with no strong contrary signal for a few seconds after
 *   Play, the screen fades out instead of hanging. Worst case shows
 *   the game loading, not a stuck screen.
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
        boolean installVisible = false;
        boolean gameHubUi = false;        // marcadores VISÍVEIS
        boolean gameHubUiHidden = false;  // marcadores só escondidos
        boolean landscape = false;
        float coverage = 0f;
        String className = "";
        String windowTitle = "";
        String windowBounds = "";
        boolean windowActive = false;
        boolean windowFocused = false;
        boolean titleMatchesGame = false;
        String windowsSummary = "";
        // Eventos de janela recentes (serviço de acessibilidade).
        String eventPkg = "";
        String eventClass = "";
        long msSinceWindowEvent = -1L;
        boolean windowChangedAfterPlay = false;
        // Quadro em memória (-1 = indisponível/não utilizável).
        float frameDiff = -1f;    // 0..255 vs linha de base do overlay
        float frameMotion = -1f;  // 0..255 vs quadro anterior
        float frameDark = -1f;    // 0..1 fração de pixels escuros
        boolean frameUsable = false;
        final Set<String> labels = new HashSet<String>();

        boolean foreign() {
            return pkg != null && !pkg.isEmpty() && !targetPkg
                    && !launcher && !self && !systemUi;
        }

        boolean sparseSurface() {
            return nodeCount >= 0 && nodeCount <= 6 && !playVisible
                    && !gameHubUi && coverage >= 0.85f;
        }

        /** Nós vazios/invisíveis: típico sob overlay opaco ou jogo. */
        boolean nodesEmptyOrInvisible() {
            return nodeCount <= 1
                    || (visibleNodeCount >= 0 && visibleNodeCount <= 2
                            && nodeCount > 6);
        }

        /**
         * Prova forte de que ainda está na interface do GameHub.
         * Jogar sozinho (pode ser falso positivo de controle do jogo)
         * ou marcador escondido NÃO são prova forte.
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

        Result(Verdict verdict, String reason, int score) {
            this.verdict = verdict;
            this.reason = reason;
            this.score = score;
        }
    }

    static final int CONFIRM_POLLS_STRONG = 2;
    static final int CONFIRM_POLLS_SOFT = 3;
    // Saída pragmática: tempo mínimo desde o toque e tempo contínuo
    // sem sinal contrário forte.
    static final long PRAGMATIC_MIN_ELAPSED_MS = 9000L;
    static final long PRAGMATIC_NO_CONTRARY_MS = 6000L;
    static final long PRAGMATIC_UNREADABLE_ELAPSED_MS = 11000L;

    private int enteringStreak = 0;
    private long noContrarySinceElapsed = -1L;
    private boolean sawStrongContrary = false;

    void reset() {
        enteringStreak = 0;
        noContrarySinceElapsed = -1L;
        sawStrongContrary = false;
    }

    Result evaluate(Snapshot s, SavedSignature saved,
                    boolean playTapped, boolean shortcutTapped) {
        return evaluate(s, saved, playTapped, shortcutTapped, 0L);
    }

    Result evaluate(Snapshot s, SavedSignature saved,
                    boolean playTapped, boolean shortcutTapped,
                    long elapsedMs) {
        if (s == null) return wait("sem snapshot");
        if (!playTapped && !shortcutTapped) {
            reset();
            return new Result(Verdict.STILL_GAMEHUB,
                    "automação ainda não tocou em Jogar/atalho", 0);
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

        boolean unreadable = s.pkg == null || s.pkg.isEmpty()
                || s.systemUi;
        if (s.strongContrary()) {
            sawStrongContrary = true;
            enteringStreak = 0;
            noContrarySinceElapsed = -1L;
            return new Result(Verdict.STILL_GAMEHUB,
                    (s.playVisible ? "Jogar visível"
                            : s.installVisible ? "Instalar visível"
                                    : "interface do GameHub visível")
                            + " com " + s.nodeCount + " nós ("
                            + s.visibleNodeCount + " visíveis)", 0);
        }
        if (noContrarySinceElapsed < 0L) {
            noContrarySinceElapsed = elapsedMs;
        }
        long noContraryFor = Math.max(0L,
                elapsedMs - noContrarySinceElapsed);

        int score = 0;
        StringBuilder why = new StringBuilder();
        if (s.foreign()) {
            score += 60;
            why.append("jogo em outro pacote (").append(s.pkg)
                    .append(")");
            if (s.coverage >= 0.8f) score += 15;
            if (s.nodeCount >= 0 && s.nodeCount <= 12) score += 10;
        } else if (s.targetPkg) {
            if (s.sparseSurface()) {
                score += 55;
                why.append("superfície esparsa do jogo (")
                        .append(s.nodeCount).append(" nós)");
            } else if (s.nodesEmptyOrInvisible()
                    && s.coverage >= 0.8f) {
                score += 50;
                why.append("nós vazios/invisíveis sob o overlay com "
                        + "janela cheia (").append(s.nodeCount)
                        .append(" nós, ").append(s.visibleNodeCount)
                        .append(" visíveis)");
            } else if (!s.weakContrary() && s.coverage >= 0.85f) {
                score += 40;
                why.append("interface do GameHub não detectável em "
                        + "janela cheia (").append(s.nodeCount)
                        .append(" nós)");
                if (s.landscape) score += 8;
            } else if (!s.weakContrary()) {
                score += 25;
                why.append("sem Jogar/interface visíveis (")
                        .append(s.nodeCount).append(" nós, cobertura ")
                        .append(Math.round(s.coverage * 100))
                        .append("%)");
            }
            if (s.gameHubUiHidden && !s.gameHubUi) {
                score += 8;
                why.append("; marcadores do GameHub só escondidos");
            }
        }
        if (s.windowChangedAfterPlay
                && (s.targetPkg || s.foreign())) {
            score += 15;
            if (why.length() > 0) why.append("; ");
            why.append("janela mudou depois do Jogar (")
                    .append(s.eventPkg).append(")");
        }
        if (s.titleMatchesGame) {
            score += 10;
            if (why.length() > 0) why.append("; ");
            why.append("título da janela é o jogo");
        }
        if (s.frameUsable) {
            if (s.frameDiff >= 18f) {
                score += 25;
                if (why.length() > 0) why.append("; ");
                why.append("quadro difere da tela de carregamento ("
                        + Math.round(s.frameDiff) + ")");
            }
            if (s.frameMotion >= 8f) {
                score += 15;
                if (why.length() > 0) why.append("; ");
                why.append("quadro em movimento ("
                        + Math.round(s.frameMotion) + ")");
            } else if (s.frameDark >= 0.85f && elapsedMs >= 3000L) {
                score += 10;
                if (why.length() > 0) why.append("; ");
                why.append("quadro escuro de carregamento do jogo");
            }
        }
        int savedScore = savedMatchScore(s, saved);
        if (savedScore >= 25) {
            score += savedScore;
            if (why.length() > 0) why.append("; ");
            why.append("assinatura salva casou (+")
                    .append(savedScore).append(")");
        }
        if (!s.weakContrary() && !unreadable && elapsedMs >= 3500L
                && s.targetPkg) {
            score += 12;
            if (why.length() > 0) why.append("; ");
            why.append("sem interface há ")
                    .append(noContraryFor / 1000L).append("s");
        }

        if (score >= 55) {
            enteringStreak++;
            int needed = score >= 75
                    ? CONFIRM_POLLS_STRONG : CONFIRM_POLLS_SOFT;
            if (enteringStreak >= needed) {
                return new Result(Verdict.ENTERED_CONFIRMED,
                        why + " — sustentado por " + enteringStreak
                                + " verificações", score);
            }
            return new Result(Verdict.ENTERING,
                    why + " — confirmando (" + enteringStreak + "/"
                            + needed + ")", score);
        }
        enteringStreak = 0;

        // Saída pragmática: tempo típico de entrada já passou e não
        // há prova forte de interface. Sair mostrando o jogo (mesmo
        // carregando) é melhor que pendurar a tela calma.
        boolean eventPointsToGame = s.targetPkg || s.foreign()
                || (s.eventPkg != null && !s.eventPkg.isEmpty()
                        && !s.eventPkg.equals("com.android.systemui"));
        if (!unreadable && elapsedMs >= PRAGMATIC_MIN_ELAPSED_MS
                && noContraryFor >= PRAGMATIC_NO_CONTRARY_MS) {
            return new Result(Verdict.ENTERED_CONFIRMED,
                    "saída por tempo sem sinal contrário forte: "
                            + (elapsedMs / 1000L)
                            + "s desde o Jogar, " + (noContraryFor / 1000L)
                            + "s sem Jogar/interface visíveis (pacote "
                            + s.pkg + ", " + s.nodeCount + " nós, pontos "
                            + score + ")", score);
        }
        if (unreadable && eventPointsToGame
                && elapsedMs >= PRAGMATIC_UNREADABLE_ELAPSED_MS
                && noContraryFor >= PRAGMATIC_NO_CONTRARY_MS) {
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
                            + (s.playVisible ? "Jogar" : "marcadores")
                            + ", " + s.nodeCount + " nós) — aguardando "
                            + "sumir ou confirmar", score);
        }
        return wait("sinais fracos (pacote " + s.pkg + ", "
                + s.nodeCount + " nós, cobertura "
                + Math.round(s.coverage * 100) + "%, pontos " + score
                + ", " + (elapsedMs / 1000L) + "s)");
    }

    private Result wait(String reason) {
        return new Result(Verdict.UNKNOWN_WAIT, reason, 0);
    }

    static int savedMatchScore(Snapshot s, SavedSignature saved) {
        if (s == null || saved == null || saved.isEmpty()) return 0;
        if (!saved.pkg.equals(s.pkg)) return 0;
        if (s.strongContrary()) return 0;
        int score = 20;
        if (saved.landscape == s.landscape) score += 8;
        if (saved.nodeCount >= 0 && s.nodeCount >= 0) {
            int diff = Math.abs(saved.nodeCount - s.nodeCount);
            if (diff <= 3) score += 14;
            else if (diff <= 10) score += 8;
            else if (saved.nodeCount <= 6 && s.nodeCount <= 6) {
                score += 10;
            }
        }
        if (!saved.className.isEmpty()
                && saved.className.equals(s.className)) score += 8;
        if (!saved.windowTitle.isEmpty()
                && saved.windowTitle.equals(s.windowTitle)) score += 8;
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
        if (saved.coverage >= 0.8f && s.coverage >= 0.8f) score += 6;
        return Math.min(score, 55);
    }

    /** Serve para salvar como assinatura (confirmação automática)? */
    static boolean worthSaving(Snapshot s) {
        if (s == null || s.pkg == null || s.pkg.isEmpty()) return false;
        if (s.self || s.launcher || s.systemUi) return false;
        if (s.strongContrary()) return false;
        if (s.foreign()) return s.coverage >= 0.5f;
        return s.targetPkg && s.coverage >= 0.7f
                && !s.playVisible && !s.installVisible;
    }

    /**
     * O usuário tirou a tela na mão já dentro do jogo: isso é
     * confirmação manual e vira assinatura para a próxima, desde que
     * a tela não seja claramente a interface do GameHub.
     */
    static boolean worthSavingManual(Snapshot s) {
        if (s == null || s.pkg == null || s.pkg.isEmpty()) return false;
        if (s.self || s.launcher || s.systemUi) return false;
        if (s.strongContrary()) return false;
        if (s.targetPkg && s.gameHubUi && s.nodeCount > 30) return false;
        return s.coverage >= 0.5f || s.foreign();
    }
}
