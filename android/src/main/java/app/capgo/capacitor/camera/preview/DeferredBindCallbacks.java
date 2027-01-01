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
