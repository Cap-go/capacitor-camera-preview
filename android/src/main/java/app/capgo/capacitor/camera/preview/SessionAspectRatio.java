package app.capgo.capacitor.camera.preview;

import androidx.camera.core.AspectRatio;

/**
 * Maps the session aspect-ratio string to the CameraX ratio forced on the video recorder.
 * The recorder is only forced when the app explicitly chose a ratio. A ratio that is only the
 * start() default, or a missing value, stays unset so the recorder keeps its own default.
 * When forced, 16:9 stays 16:9 and every other ratio is 4:3, matching the photo resolution strategy.
 */
final class SessionAspectRatio {

    private SessionAspectRatio() {}

    static Integer recorderRatio(String sessionAspectRatio, boolean explicitlyRequested) {
        if (!explicitlyRequested || sessionAspectRatio == null) {
            return null;
        }
        if ("16:9".equals(sessionAspectRatio)) {
            return AspectRatio.RATIO_16_9;
        }
        return AspectRatio.RATIO_4_3;
    }

    /**
     * setAspectRatio() with the ratio the session already holds is normally a no-op. When video mode
     * is on and that ratio was only the start() default, the explicit request must still rebuild the
     * recorder so it follows the ratio. An already explicit, unchanged ratio stays a no-op.
     */
    static boolean unchangedRatioNeedsRecorderRebuild(boolean videoModeEnabled, boolean alreadyExplicit) {
        return videoModeEnabled && !alreadyExplicit;
    }
}
