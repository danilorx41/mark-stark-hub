package com.danilo.starkgamehub;

/**
 * Pure rule for the "portable console mode" (v22; hardened in v23;
 * continuous session in Mark 24), the user's own design: opening a
 * game/app from M.A.R.K arms the session; leaving the game to the
 * Android home screen (launcher) brings M.A.R.K back, without
 * going through recents.
 *
 * Mark 24 (user report with a recents screenshot): even after
 * leaving the game and returning to the grid, pressing Home fell
 * into the Android menu — exactly what he does not want. The cause
 * was the previous design: the session disarmed on reaching the
 * grid. Now the session does NOT disarm on the grid: already on
 * the grid, pressing Home (landing on the launcher) intercepts
 * and brings the grid back, repeatedly, while the session is
 * active. Repeated Home->grid returns are the requested behavior,
 * not a loop to punish. The exit is explicit: long-press the ball
 * (visible on the grid during the session too), the menu option,
 * or turning the switch off in settings.
 *
 * v23 (kept): the real foreground package does not need to equal
 * the package requested when arming (a splash, fork, process or
 * activity from another package is common in Android apps and
 * emulators). After arming, any foreground that is not M.A.R.K,
 * the launcher, recents or SystemUI counts as "entered the game".
 * The return tries several spaced routes before giving up on that
 * arrival, because startActivity from a background service can be
 * silently blocked (background activity launch). Giving up on one
 * arrival does NOT disarm the session: it stays active for the
 * next attempt/Home, after a cooldown. The real foreground wins:
 * even if the resolver says M.A.R.K is the default home, a
 * launcher that actually appears in front during the session is
 * intercepted.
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
    /** Return routes tried per launcher arrival. */
    static final int MAX_RETURN_ATTEMPTS = 6;
    /** Total cap for the return sequence, from the 1st attempt. */
    static final long RETURN_WINDOW_MS = 10000L;
    /**
     * Cooldown after giving up on an arrival (every route failed
     * and the launcher is still in front): the session stays
     * active, but the next sequence only starts after this — or
     * sooner if the foreground changes and comes back to the
     * launcher (a new Home). Avoids hammering routes on one screen.
     */
    static final long RETURN_COOLDOWN_MS = 15000L;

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
     * Give up on THIS arrival: every route tried, launcher still in
     * front and the total window elapsed. In Mark 24 this does not
     * disarm the session — it only ends the sequence and starts
     * the cooldown; the session stays active for the next
     * Home/attempt.
     */
    static boolean shouldGiveUpArrival(boolean foregroundIsLauncher,
                                       boolean foregroundIsRecents,
                                       int returnAttempts,
                                       long firstAttemptAt, long now) {
        return foregroundIsLauncher && !foregroundIsRecents
                && returnAttempts >= MAX_RETURN_ATTEMPTS
                && firstAttemptAt > 0L
                && now - firstAttemptAt >= RETURN_WINDOW_MS;
    }

    /**
     * Is the session established enough to intercept the launcher?
     * Yes if the game was already seen in the foreground OR if it
     * already returned to the grid once in this session (Mark 24:
     * on the grid, Home also comes back to the grid). With neither,
     * a launcher arrival may just be the launch transition (e.g.
     * the GameHub shortcut route) and does not intercept.
     */
    static boolean isSessionEstablished(boolean sawGameForeground,
                                        boolean returnedToGrid) {
        return sawGameForeground || returnedToGrid;
    }

    /**
     * Should this foreground arrival be intercepted to bring
     * M.A.R.K forward? Only arriving at the launcher counts —
     * deliberately switching to another app, opening recents or the
     * system panel never pulls back at once (but does not disarm
     * either: leaving recents to the home screen still intercepts,
     * and on the grid Home intercepts the same way, repeatedly).
     * ownIsDefaultHome does NOT block: if the real launcher is in
     * front, it wins, not the resolver.
     * cooldownUntil: cooldown after giving up on an arrival; during
     * it, no new try on the same launcher stay.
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
     * Reaching the grid NEVER disarms the session (Mark 24): it is
     * exactly on the grid that Home must keep coming back to
     * M.A.R.K. Only the explicit escape (long-press the ball, menu
     * option, turning the switch off) or expiry ends the session.
     */
    static boolean shouldDisarmOnOwnForeground(
            boolean armed, boolean sawGameForeground,
            String foregroundPackage, String ownPackage) {
        return false;
    }

    /** Is this arrival the M.A.R.K grid during the active session? */
    static boolean isGridArrival(boolean armed,
                                 String foregroundPackage,
                                 String ownPackage) {
        return armed && foregroundPackage != null
                && foregroundPackage.equals(ownPackage);
    }
}
