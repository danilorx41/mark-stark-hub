package com.danilo.starkgamehub;

/**
 * Pure rule for the "portable console mode" (v22; hardened in v23),
 * the user's own design: opening a game/app from M.A.R.K arms
 * the session; if he leaves the game and lands on the Android
 * home screen (launcher), M.A.R.K comes forward, without going
 * through recents; once the grid is reached, it disarms.
 *
 * v23: the real foreground package does not need to equal the
 * package requested when arming (a splash, fork, process or
 * activity from another package is common in Android apps and
 * emulators). After arming, any foreground that is not M.A.R.K,
 * the launcher, recents or SystemUI counts as "entered the game".
 * The return tries several spaced routes before giving up, because
 * startActivity from a background service can be silently blocked
 * (background activity launch). The real foreground wins: even if
 * the resolver says M.A.R.K is the default home, a launcher that
 * actually appears in front during the session is intercepted.
 *
 * Honest Android limit: no app silently swaps the default launcher
 * or undoes that by itself. This does NOT become the default
 * launcher — it is the existing accessibility service noticing the
 * arrival at the launcher during the session and bringing M.A.R.K
 * forward. Outside the armed session, nothing is intercepted.
 */
final class PortableConsolePolicy {

    private PortableConsolePolicy() {
    }

    /** Minimum window since arming: launch transitions do not count. */
    static final long MIN_SESSION_AGE_MS = 1200L;
    /** A forgotten session expires: no pulling M.A.R.K days later. */
    static final long SESSION_EXPIRY_MS = 6L * 60L * 60L * 1000L;
    /** Return routes tried before giving up (anti-loop). */
    static final int MAX_RETURN_ATTEMPTS = 6;
    /** Total cap for the return sequence, from the 1st attempt. */
    static final long RETURN_WINDOW_MS = 10000L;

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

    /**
     * Give up: every route tried, launcher still in front and the
     * total window elapsed. Disarms so the user is never trapped
     * outside the home screen or pulled back in a loop.
     */
    static boolean shouldGiveUp(boolean foregroundIsLauncher,
                                boolean foregroundIsRecents,
                                int returnAttempts,
                                long firstAttemptAt, long now) {
        return foregroundIsLauncher && !foregroundIsRecents
                && returnAttempts >= MAX_RETURN_ATTEMPTS
                && firstAttemptAt > 0L
                && now - firstAttemptAt >= RETURN_WINDOW_MS;
    }

    /**
     * Should this foreground arrival be intercepted to bring
     * M.A.R.K forward? Only arriving at the launcher counts —
     * deliberately switching to another app, opening recents or the
     * system panel never pulls back at once (but does not disarm
     * either: leaving recents to the home screen still intercepts).
     * ownIsDefaultHome does NOT block: if the real launcher is in
     * front, it wins, not the resolver.
     */
    static boolean shouldReturnToHub(
            boolean enabled, boolean armed, boolean sawGameForeground,
            String sessionPackage, String foregroundPackage,
            String ownPackage, boolean foregroundIsLauncher,
            boolean foregroundIsRecents, boolean ownIsDefaultHome,
            boolean automationPending, boolean loadingShown,
            boolean teachOverlayShown, long armedAt, long now,
            int returnAttempts) {
        if (!enabled || !armed || !sawGameForeground) return false;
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
        return returnAttempts < MAX_RETURN_ATTEMPTS;
    }

    /**
     * Reached the M.A.R.K grid after the game had been in the
     * foreground (or with a return in flight): the portable session
     * ends here, disarmed on returning to the menu.
     */
    static boolean shouldDisarmOnOwnForeground(
            boolean armed, boolean sawGameForeground,
            String foregroundPackage, String ownPackage) {
        return armed && sawGameForeground
                && foregroundPackage != null
                && foregroundPackage.equals(ownPackage);
    }
}
