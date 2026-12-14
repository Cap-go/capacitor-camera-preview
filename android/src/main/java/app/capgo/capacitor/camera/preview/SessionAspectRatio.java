package app.capgo.capacitor.camera.preview;

import androidx.camera.core.AspectRatio;

/**
 * Maps the session aspect-ratio string to a CameraX ratio.
 * A missing value stays unset. 16:9 stays 16:9. Every other session ratio is 4:3,
 * matching the photo resolution strategy.
 */
final class SessionAspectRatio {

    private SessionAspectRatio() {}

    static Integer cameraXRatio(String sessionAspectRatio) {
        if (sessionAspectRatio == null) {
            return null;
        }
        if ("16:9".equals(sessionAspectRatio)) {
            return AspectRatio.RATIO_16_9;
        }
        return AspectRatio.RATIO_4_3;
    }
}
