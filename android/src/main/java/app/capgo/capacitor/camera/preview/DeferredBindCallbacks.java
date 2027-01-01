package app.capgo.capacitor.camera.preview;

import java.util.function.Consumer;

/**
 * Queues success and error callbacks across multiple deferred {@code bindCameraUseCases()} runs.
 * Later enqueues chain after earlier ones on success. On error every queued handler runs, newest
 * first, so each request settles and state rollbacks unwind back to the original values.
 * Queue mutations are synchronized because stop can settle the queue from the camera executor
 * while the main executor enqueues; callbacks always run outside the lock.
 */
final class DeferredBindCallbacks {

    private Runnable pendingSuccess;
    private Consumer<String> pendingError;

    synchronized void enqueue(Runnable onSuccess, Consumer<String> onError) {
        if (onSuccess == null) {
            throw new IllegalArgumentException("onSuccess is required");
        }
        if (onError == null) {
            throw new IllegalArgumentException("onError is required");
        }
        if (pendingSuccess == null) {
            pendingSuccess = onSuccess;
            pendingError = onError;
            return;
        }
        Runnable priorSuccess = pendingSuccess;
        pendingSuccess = () -> {
            try {
                priorSuccess.run();
            } finally {
                onSuccess.run();
            }
        };
        Consumer<String> priorError = pendingError;
        pendingError = (message) -> {
            try {
                onError.accept(message);
            } finally {
                priorError.accept(message);
            }
        };
    }

    /**
     * Enqueues like {@link #enqueue} and then re-checks {@code sessionRunning}. Stop clears the running
     * flag on the camera executor before it drains this queue, while callers enqueue from the main
     * executor. A request enqueued after that drain would never settle, so when the session is no
     * longer running the queue is rejected with {@code stoppedMessage}. Each request still settles
     * exactly once because draining is synchronized.
     *
     * @return true when the session was still running after the enqueue; false when the queue was
     *     rejected and the caller must not schedule a bind.
     */
    boolean enqueueWhileRunning(
        Runnable onSuccess,
        Consumer<String> onError,
        java.util.function.BooleanSupplier sessionRunning,
        String stoppedMessage
    ) {
        enqueue(onSuccess, onError);
        if (sessionRunning.getAsBoolean()) {
            return true;
        }
        completeError(stoppedMessage);
        return false;
    }

    boolean completeSuccess() {
        Runnable callback;
        synchronized (this) {
            if (pendingSuccess == null) {
                return false;
            }
            callback = pendingSuccess;
            clear();
        }
        callback.run();
        return true;
    }

    boolean completeError(String message) {
        Consumer<String> callback;
        synchronized (this) {
            if (pendingError == null) {
                return false;
            }
            callback = pendingError;
            clear();
        }
        callback.accept(message);
        return true;
    }

    synchronized void clear() {
        pendingSuccess = null;
        pendingError = null;
    }

    synchronized boolean hasPending() {
        return pendingSuccess != null;
    }
}
