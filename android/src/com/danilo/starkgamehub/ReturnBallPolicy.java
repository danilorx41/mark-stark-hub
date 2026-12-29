package com.danilo.starkgamehub;

/**
 * Pure rule for the return ball (v21; grid in Mark 24): it appears
 * over the game/emulator/GameHub that M.A.R.K itself opened in this
 * session — tapping returns straight to the grid without killing
 * the game — and, since Mark 24, also over the grid itself while
 * the portable console session is active, because long-pressing it
 * is how the user leaves the mode (escape to the real home
 * screen). Never on the home screen, system UI or apps opened
 * elsewhere.
 */
final class ReturnBallPolicy {

    private ReturnBallPolicy() {
    }

    static boolean shouldShow(boolean enabled, boolean hiddenForSession,
                              String sessionPackage, String actualPackage,
                              String foregroundPackage,
                              String ownPackage, boolean foregroundIsLauncher,
                              boolean loadingShown,
                              boolean automationPending,
                              boolean teachOverlayShown) {
        return shouldShow(enabled, hiddenForSession, sessionPackage,
                actualPackage, foregroundPackage, ownPackage,
                foregroundIsLauncher, loadingShown, automationPending,
                teachOverlayShown, false);
    }

    /**
     * portableArmed (Mark 24): portable console session active —
     * the ball stays visible on the grid too (long-press escape),
     * even if the in-game ball switch is off: without it, the user
     * would have no visible way out of the mode. Hidden by the
     * escape stays hidden.
     */
    static boolean shouldShow(boolean enabled, boolean hiddenForSession,
                              String sessionPackage, String actualPackage,
                              String foregroundPackage,
                              String ownPackage, boolean foregroundIsLauncher,
                              boolean loadingShown,
                              boolean automationPending,
                              boolean teachOverlayShown,
                              boolean portableArmed) {
        if (hiddenForSession || loadingShown
                || automationPending || teachOverlayShown) {
            return false;
        }
        if (sessionPackage == null || sessionPackage.isEmpty()
                || foregroundPackage == null
                || foregroundPackage.isEmpty()) {
            return false;
        }
        if (foregroundPackage.equals("com.android.systemui")
                || foregroundIsLauncher) {
            return false;
        }
        if (foregroundPackage.equals(ownPackage)) {
            // On the grid: only during the active portable session.
            return portableArmed;
        }
        if (!enabled) return false;
        // v23: the real foreground package counts, which may
        // differ from the requested one (splash/fork/emulator).
        return foregroundPackage.equals(sessionPackage)
                || (actualPackage != null && !actualPackage.isEmpty()
                        && foregroundPackage.equals(actualPackage));
    }

    /** Saved normalized position, always inside the screen. */
    static float clamp01(float value, float fallback) {
        if (Float.isNaN(value) || Float.isInfinite(value)) return fallback;
        if (value < 0f) return 0f;
        if (value > 1f) return 1f;
        return value;
    }
}
