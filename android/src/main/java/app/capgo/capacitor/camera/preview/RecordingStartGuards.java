package app.capgo.capacitor.camera.preview;

/**
 * Validates that the active camera session still matches a recording request after deferred rebinds.
 */
final class RecordingStartGuards {

    private RecordingStartGuards() {}

    static boolean mirrorSessionMatches(boolean sessionMirror, boolean requestedMirror) {
        return sessionMirror == requestedMirror;
    }

    static boolean frameRateMatches(Integer configuredFrameRate, int requestedFrameRate) {
        return configuredFrameRate != null && configuredFrameRate == requestedFrameRate;
    }
}
