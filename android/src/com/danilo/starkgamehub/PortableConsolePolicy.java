package com.danilo.starkgamehub;

/**
 * Pure rule for the automatic console mode (Mark 25), the user's
 * own design: no white return ball and no tap from him — entering
 * a game opened from M.A.R.K switches to console mode; leaving
 * the game and returning to the grid restores normal mode (Home
 * on the grid goes to the Android home screen). One session per
 * game launch.
 *
 * The real foreground package does not need to equal the package
 * requested when arming (splash/fork/emulator). The return uses
 * spaced routes against silent background-launch blocking. If
 * they all fail, a short cooldown and, if the launcher is still
 * in front, the session ends — no ghost interception. Recents/
 * another app do not disarm before returning to the grid.
 *
 * Honest limit: this does not swap the default launcher; it is
 * the accessibility service noticing the arrival at the launcher
 * during the session and bringing M.A.R.K forward.
 */
final class PortableConsolePolicy {

    private PortableConsolePolicy() {
    }

    /** Minimum window since arming: launch transitions do not count. */
    static final long MIN_SESSION_AGE_MS = 1200L;
    /** A forgotten session expires: no pulling M.A.R.K days later. */
    static final long SESSION_EXPIRY_MS = 6L * 60L * 60L * 1000L;
    /** Return routes tried per launcher arrival. */
    static final int MAX_RETURN_ATTEMPTS = 6;
    /** Total cap for the return sequence, from the 1st attempt. */
    static final long RETURN_WINDOW_MS = 10000L;
    /**
     * Short cooldown after giving up on an arrival: if the
     * launcher is still in front after it, the session ends.
     */
    static final long RETURN_COOLDOWN_MS = 5000L;

    // Return routes, in order. The service logs each one in the
    // diagnostic with the observed result.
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
     * Does this foreground count as "entered the game"? It does not
     * need to be the armed package: it only must not be M.A.R.K
     * itself, the launcher, recents or the system UI.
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

    /** Route for attempt n (1-based), clamped to the last route. */
    static int routeForAttempt(int attempt) {
        if (attempt < 1) return ROUTE_OVERLAY_DIRECT;
        if (attempt > MAX_RETURN_ATTEMPTS) {
            return ROUTE_OVERLAY_DIRECT_FINAL;
        }
        return attempt;
    }

    /** Minimum wait between attempts, per route already tried. */
    static long retryDelayMs(int attemptsDone) {
        switch (attemptsDone) {
            case 1: return 800L;
            case 2: return 900L;
            case 3: return 1100L;
            case 4: return 1600L;
            case 5: return 1400L;
            default: return 1200L;
        }
    }

    /** Give up on this arrival: routes tried and window elapsed. */
    static boolean shouldGiveUpArrival(boolean foregroundIsLauncher,
                                       boolean foregroundIsRecents,
                                       int returnAttempts,
                                       long firstAttemptAt, long now) {
        return foregroundIsLauncher && !foregroundIsRecents
                && returnAttempts >= MAX_RETURN_ATTEMPTS
                && firstAttemptAt > 0L
                && now - firstAttemptAt >= RETURN_WINDOW_MS;
    }

    /** Established only after the game is seen in the foreground. */
    static boolean isSessionEstablished(boolean sawGameForeground) {
        return sawGameForeground;
    }

    /**
     * Should this launcher arrival be intercepted to bring
     * M.A.R.K forward? Only during the game session: already on
     * the grid, with no session, Home is the normal Android one
     * and nothing intercepts. Recents/another app neither pull
     * back nor disarm before the return.
     * ownIsDefaultHome does NOT block: if the real launcher is in
     * front, it wins, not the resolver.
     * cooldownUntil: cooldown after giving up on an arrival;
     * during it, no new try on the same launcher stay.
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
     * Reaching the grid after the game ends the session and
     * restores normal mode. The initial grid, before the game is
     * seen, does not end it (it is the launch starting point).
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
