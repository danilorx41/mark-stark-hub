package com.danilo.starkgamehub;

/**
 * Pure rule for the "portable console mode" (v22), the user's own
 * design: opening a game/app from M.A.R.K arms the session; if he
 * leaves the game and lands on the Android home screen (launcher),
 * M.A.R.K comes forward at once, without going through recents;
 * once the grid is reached, the session disarms by itself.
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
    /** Attempts to bring M.A.R.K forward before giving up (anti-loop). */
    static final int MAX_RETURN_ATTEMPTS = 2;

    static boolean isExpired(long armedAt, long now) {
        return armedAt <= 0L || now - armedAt > SESSION_EXPIRY_MS;
    }

    /**
     * Should this foreground arrival be intercepted to bring
     * M.A.R.K forward? Only arriving at the launcher counts —
     * deliberately switching to another app, opening recents, the
     * system panel or returning to the game itself never pulls
     * back at once.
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
        // Permanent console mode: Home already lands on the M.A.R.K
        // grid; intercepting would duplicate it (and risk a loop).
        if (ownIsDefaultHome) return false;
        if (sessionPackage == null || sessionPackage.isEmpty()
                || foregroundPackage == null
                || foregroundPackage.isEmpty()) {
            return false;
        }
        if (!foregroundIsLauncher || foregroundIsRecents) return false;
        if (foregroundPackage.equals(ownPackage)
                || foregroundPackage.equals(sessionPackage)
                || foregroundPackage.equals("com.android.systemui")) {
            return false;
        }
        if (now - armedAt < MIN_SESSION_AGE_MS) return false;
        if (isExpired(armedAt, now)) return false;
        return returnAttempts < MAX_RETURN_ATTEMPTS;
    }

    /**
     * Reached the M.A.R.K grid after the game had been in the
     * foreground: the portable session ends here (disarmed on
     * returning to the menu, as the user asked).
     */
    static boolean shouldDisarmOnOwnForeground(
            boolean armed, boolean sawGameForeground,
            String foregroundPackage, String ownPackage) {
        return armed && sawGameForeground
                && foregroundPackage != null
                && foregroundPackage.equals(ownPackage);
    }
}
