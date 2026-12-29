package com.danilo.starkgamehub;

/**
 * Pure rule for the return ball (v21): it only appears over the
 * game/emulator/GameHub that M.A.R.K itself opened in this session.
 * Never on the grid, home screen, system UI or apps opened elsewhere.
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
        if (!enabled || hiddenForSession || loadingShown
                || automationPending || teachOverlayShown) {
            return false;
        }
        if (sessionPackage == null || sessionPackage.isEmpty()
                || foregroundPackage == null
                || foregroundPackage.isEmpty()) {
            return false;
        }
        if (foregroundPackage.equals(ownPackage)
                || foregroundPackage.equals("com.android.systemui")
                || foregroundIsLauncher) {
            return false;
        }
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
