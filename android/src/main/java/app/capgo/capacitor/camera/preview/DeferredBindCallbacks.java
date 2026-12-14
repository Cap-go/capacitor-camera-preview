package app.capgo.capacitor.camera.preview;

import java.util.function.Consumer;

/**
 * Queues success and error callbacks across multiple deferred {@code bindCameraUseCases()} runs.
 * Later enqueues chain after earlier ones on success. On error every queued handler runs, newest
 * first, so each request settles and state rollbacks unwind back to the original values.
 */
final class DeferredBindCallbacks {

    private Runnable pendingSuccess;
    private Consumer<String> pendingError;

    void enqueue(Runnable onSuccess, Consumer<String> onError) {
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
        if (pendingSuccess == null) {
            return false;
        }
        Runnable callback = pendingSuccess;
        clear();
        callback.run();
        return true;
    }

    boolean completeError(String message) {
        if (pendingError == null) {
            return false;
        }
        Consumer<String> callback = pendingError;
        clear();
        callback.accept(message);
        return true;
    }

    void clear() {
        pendingSuccess = null;
        pendingError = null;
    }

    boolean hasPending() {
        return pendingSuccess != null;
    }
}
