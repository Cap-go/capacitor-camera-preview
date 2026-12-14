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

    /**
     * Holds a recording start until the deferred camera rebind binds the replacement VideoCapture.
     *
     * @return true when the start was queued on {@code pendingBinds} and must not run now; the
     *     queued {@code retryStart} runs after the bind succeeds and {@code onError} runs if it fails.
     */
    static boolean deferUntilVideoCaptureBound(
        boolean videoCaptureBindDeferred,
        DeferredBindCallbacks pendingBinds,
        Runnable retryStart,
        java.util.function.Consumer<String> onError
    ) {
        if (!videoCaptureBindDeferred) {
            return false;
        }
        pendingBinds.enqueue(retryStart, onError);
        return true;
    }
}
