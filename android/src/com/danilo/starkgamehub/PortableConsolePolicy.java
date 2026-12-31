package com.danilo.starkgamehub;

/**
 * Regra pura do modo console automático (Mark 25), desenho do
 * usuário: sem bolinha branca e sem toque dele — entrou num jogo
 * aberto pelo M.A.R.K, muda para o modo console; saiu do jogo e
 * voltou à grade, volta ao modo normal (Início na grade vai para
 * a tela inicial do Android). Uma sessão por abertura de jogo.
 *
 * O pacote real em primeiro plano não precisa ser igual ao pacote
 * pedido ao armar (splash/fork/emulador). O retorno usa rotas
 * espaçadas contra bloqueio silencioso de abertura em segundo
 * plano. Se todas falharem, respiro curto e, continuando no
 * launcher, a sessão encerra — nada de interceptação fantasma.
 * Recentes/outro app não desarmam antes da volta à grade.
 *
 * Limite honesto: isto não troca o launcher padrão; é a
 * acessibilidade percebendo a chegada ao launcher durante a
 * sessão e trazendo o M.A.R.K para a frente.
 */
final class PortableConsolePolicy {

    private PortableConsolePolicy() {
    }

    /** Janela mínima desde armar: transições da abertura não contam. */
    static final long MIN_SESSION_AGE_MS = 1200L;
    /** Sessão esquecida expira: nada de puxar o M.A.R.K dias depois. */
    static final long SESSION_EXPIRY_MS = 6L * 60L * 60L * 1000L;
    /** Rotas de retorno tentadas por chegada ao launcher. */
    static final int MAX_RETURN_ATTEMPTS = 6;
    /** Teto total da sequência de retorno, desde a 1ª tentativa. */
    static final long RETURN_WINDOW_MS = 10000L;
    /**
     * Respiro curto depois de desistir de uma chegada: se o
     * launcher continuar na frente depois dele, a sessão encerra.
     */
    static final long RETURN_COOLDOWN_MS = 5000L;

    // Rotas de retorno, em ordem. O serviço registra cada uma no
    // diagnóstico com o resultado observado.
    static final int ROUTE_OVERLAY_DIRECT = 1;
    static final int ROUTE_PENDING_INTENT = 2;
    static final int ROUTE_OVERLAY_REORDER = 3;
    static final int ROUTE_RECENTS_CARD = 4;
    static final int ROUTE_PENDING_INTENT_AGAIN = 5;
    static final int ROUTE_OVERLAY_DIRECT_FINAL = 6;

    static boolean isExpired(long armedAt, long now) {
        return armedAt <= 0L || now - armedAt > SESSION_EXPIRY_MS;
    }

    /**
     * Este primeiro plano conta como "entrou no jogo"? Não precisa
     * ser o pacote armado: basta não ser o próprio M.A.R.K, o
     * launcher, os recentes nem a interface do sistema.
     */
    static boolean isGameForegroundCandidate(
            String foregroundPackage, String ownPackage,
            boolean foregroundIsLauncher, boolean foregroundIsRecents) {
        if (foregroundPackage == null || foregroundPackage.isEmpty()) {
            return false;
        }
        if (foregroundPackage.equals(ownPackage)
                || foregroundPackage.equals("com.android.systemui")) {
            return false;
        }
        return !foregroundIsLauncher && !foregroundIsRecents;
    }

    /** Rota da tentativa n (1-based), limitada à última rota. */
    static int routeForAttempt(int attempt) {
        if (attempt < 1) return ROUTE_OVERLAY_DIRECT;
        if (attempt > MAX_RETURN_ATTEMPTS) {
            return ROUTE_OVERLAY_DIRECT_FINAL;
        }
        return attempt;
    }

    /** Espera mínima entre tentativas (Mark 31: rotas mais
     *  espaçadas só o bastante para assumir a frente). */
    static long retryDelayMs(int attemptsDone) {
        switch (attemptsDone) {
            case 1: return 350L;
            case 2: return 450L;
            case 3: return 600L;
            case 4: return 900L;
            case 5: return 800L;
            default: return 700L;
        }
    }

    /** Desistir desta chegada: rotas tentadas e janela vencida. */
    static boolean shouldGiveUpArrival(boolean foregroundIsLauncher,
                                       boolean foregroundIsRecents,
                                       int returnAttempts,
                                       long firstAttemptAt, long now) {
        return foregroundIsLauncher && !foregroundIsRecents
                && returnAttempts >= MAX_RETURN_ATTEMPTS
                && firstAttemptAt > 0L
                && now - firstAttemptAt >= RETURN_WINDOW_MS;
    }

    /** Estabelecida só depois de o jogo ser visto em primeiro plano. */
    static boolean isSessionEstablished(boolean sawGameForeground) {
        return sawGameForeground;
    }

    /**
     * Deve interceptar esta chegada ao launcher e trazer o
     * M.A.R.K? Só durante a sessão do jogo: já na grade, sem
     * sessão, o Home é o normal do Android e nada intercepta.
     * Recentes/outro app não puxam nem desarmam antes da volta.
     * ownIsDefaultHome NÃO bloqueia: se o launcher real está na
     * frente, ele manda, não o resolver.
     * cooldownUntil: respiro após desistir de uma chegada; durante
     * ele não tenta de novo na mesma permanência no launcher.
     */
    static boolean shouldReturnToHub(
            boolean enabled, boolean armed, boolean sessionEstablished,
            String sessionPackage, String foregroundPackage,
            String ownPackage, boolean foregroundIsLauncher,
            boolean foregroundIsRecents, boolean ownIsDefaultHome,
            boolean automationPending, boolean loadingShown,
            boolean teachOverlayShown, long armedAt, long now,
            int returnAttempts, long cooldownUntil) {
        if (!enabled || !armed || !sessionEstablished) return false;
        if (automationPending || loadingShown || teachOverlayShown) {
            return false;
        }
        if (sessionPackage == null || sessionPackage.isEmpty()
                || foregroundPackage == null
                || foregroundPackage.isEmpty()) {
            return false;
        }
        if (!foregroundIsLauncher || foregroundIsRecents) return false;
        if (foregroundPackage.equals(ownPackage)
                || foregroundPackage.equals("com.android.systemui")) {
            return false;
        }
        if (now - armedAt < MIN_SESSION_AGE_MS) return false;
        if (isExpired(armedAt, now)) return false;
        if (now < cooldownUntil) return false;
        return returnAttempts < MAX_RETURN_ATTEMPTS;
    }

    /**
     * Chegar à grade depois do jogo encerra a sessão e restaura o
     * modo normal. A grade inicial, antes de o jogo ser visto, não
     * encerra (é o ponto de partida da abertura).
     */
    static boolean shouldDisarmOnOwnForeground(
            boolean armed, boolean sawGameForeground,
            int returnAttempts, String foregroundPackage,
            String ownPackage) {
        return armed && foregroundPackage != null
                && foregroundPackage.equals(ownPackage)
                && (sawGameForeground || returnAttempts > 0);
    }
}
