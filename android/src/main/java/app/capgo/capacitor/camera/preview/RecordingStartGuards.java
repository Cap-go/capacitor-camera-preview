package app.capgo.capacitor.camera.preview;

/**
 * Validates that the active camera session still matches a recording request after deferred rebinds.
 */
final class RecordingStartGuards {

    static final String SESSION_STOPPED_MESSAGE = "Camera session stopped before recording could start";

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
     * <p>Stop drains {@code pendingBinds} from the camera executor after clearing the running flag,
     * while this runs on the main executor. If stop lands between the caller's deferred-bind read
     * and the enqueue, nothing would ever settle the queued request, so the running flag is
     * re-checked after the enqueue and the queue is rejected when the session already stopped.
     *
     * @return true when the start was queued on {@code pendingBinds} (or rejected because the session
     *     stopped) and must not run now; the queued {@code retryStart} runs after the bind succeeds
     *     and {@code onError} runs if it fails or the session stopped.
     */
    static boolean deferUntilVideoCaptureBound(
        boolean videoCaptureBindDeferred,
        DeferredBindCallbacks pendingBinds,
        Runnable retryStart,
        java.util.function.Consumer<String> onError,
        java.util.function.BooleanSupplier sessionRunning
    ) {
        if (!videoCaptureBindDeferred) {
            return false;
        }
        pendingBinds.enqueue(retryStart, onError);
        if (!sessionRunning.getAsBoolean()) {
            pendingBinds.completeError(SESSION_STOPPED_MESSAGE);
        }
        return true;
    }
}
