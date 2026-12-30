package app.capgo.capacitor.camera.preview;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.util.Range;
import android.util.Size;
import android.view.Display;
import android.view.Surface;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.camera.core.Camera;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.FocusMeteringAction;
import androidx.camera.core.MeteringPoint;
import androidx.camera.core.Preview;
import androidx.camera.core.SurfaceOrientedMeteringPointFactory;
import androidx.camera.core.ZoomState;
import androidx.camera.core.resolutionselector.ResolutionSelector;
import androidx.camera.core.resolutionselector.ResolutionStrategy;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleEventObserver;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LifecycleRegistry;
import app.capgo.nativesurface.core.NativeSurfaceConfig;
import app.capgo.nativesurface.core.NativeSurfaceManager;
import app.capgo.nativesurface.core.NativeSurfaceProducer;
import app.capgo.nativesurface.core.SurfaceInputEvent;
import app.capgo.nativesurface.core.SurfaceWire;
import com.google.common.util.concurrent.ListenableFuture;
import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.IntPredicate;
import kotlin.Unit;
import kotlin.jvm.functions.Function0;

/**
 * Zero-copy CameraX {@link Preview} producer ({@code camera-preview}) for {@code @capgo/capacitor-native-surface}.
 * Transforms camera frames on the GPU into the hardware MediaCodec input {@link Surface}, falling back to a live
 * SMPTE color-bar stream when running on an emulator or device without a camera.
 */
public class CameraPreviewSurfaceProducer implements NativeSurfaceProducer {

    @Nullable
    private DisplayManager displayManager;

    private final DisplayManager.DisplayListener rotationListener = new DisplayManager.DisplayListener() {
        @Override
        public void onDisplayAdded(int id) {}

        @Override
        public void onDisplayRemoved(int id) {}

        @Override
        public void onDisplayChanged(int id) {
            if (id == Display.DEFAULT_DISPLAY) updateTargetRotation();
        }
    };

    private void updateTargetRotation() {
        Display display = displayManager == null ? null : displayManager.getDisplay(Display.DEFAULT_DISPLAY);
        if (boundPreview != null && display != null) boundPreview.setTargetRotation(display.getRotation());
    }

    private static final String TAG = "CameraPreviewSurface";
    private static final String PRODUCER_TYPE = "camera-preview";
    private static final int[] COLOR_BARS = {
        Color.rgb(235, 235, 235),
        Color.rgb(235, 235, 16),
        Color.rgb(16, 235, 235),
        Color.rgb(16, 235, 16),
        Color.rgb(235, 16, 235),
        Color.rgb(235, 16, 16),
        Color.rgb(16, 16, 235)
    };

    static final class SurfaceLifecycleOwner implements LifecycleOwner, LifecycleEventObserver {

        @Override
        public void onStateChanged(@NonNull LifecycleOwner source, @NonNull Lifecycle.Event event) {
            if (event == Lifecycle.Event.ON_RESUME) moveToState(Lifecycle.State.RESUMED);
            if (event == Lifecycle.Event.ON_PAUSE) moveToState(Lifecycle.State.CREATED);
            if (event == Lifecycle.Event.ON_DESTROY) moveToState(Lifecycle.State.DESTROYED);
        }

        private final LifecycleRegistry registry = new LifecycleRegistry(this);

        @NonNull
        @Override
        public Lifecycle getLifecycle() {
            return registry;
        }

        void moveToState(@NonNull Lifecycle.State state) {
            if (registry.getCurrentState() != state) {
                registry.setCurrentState(state);
            }
        }
    }

    @Nullable
    private final Context initialContext;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final AtomicBoolean running = new AtomicBoolean(false);

    @Nullable
    private volatile NativeSurfaceConfig config;

    @Nullable
    private volatile Surface inputSurface;

    @Nullable
    private volatile Function0<Unit> onFrameSubmitted;

    @Nullable
    private Preview boundPreview;

    @Nullable
    private volatile CameraSurfaceRenderer renderer;

    @Nullable
    private SurfaceLifecycleOwner lifecycleOwner;

    @Nullable
    private volatile ProcessCameraProvider cameraProvider;

    @Nullable
    private volatile Camera camera;

    private volatile CompletableFuture<IntPredicate> cameraAvailability = new CompletableFuture<>();

    @Nullable
    private Thread fallbackThread;

    private volatile int lensFacing = CameraSelector.LENS_FACING_BACK;
    private volatile float currentZoomRatio = 1.0f;
    private volatile float pinchBaseZoomRatio = 1.0f;
    private volatile SurfaceGesture gesture = new SurfaceGesture();

    static final class SurfaceGesture {

        private final Set<Integer> pointers = new HashSet<>();
        private boolean suppressTap;
        private boolean pinching;

        void down(int id) {
            pointers.add(id);
            if (pointers.size() > 1) suppressTap = true;
        }

        boolean beginPinch() {
            suppressTap = true;
            if (pinching) return false;
            pinching = true;
            return true;
        }

        boolean end(int id, boolean cancelled) {
            if (!pointers.remove(id)) return false;
            // Zoom restarts when a finger is replaced, but focus waits for a new gesture.
            pinching = false;
            boolean tap = !cancelled && !suppressTap;
            if (pointers.isEmpty()) suppressTap = false;
            return tap;
        }
    }

    @NonNull
    private volatile String currentFlashMode = "off";

    private final WeakReference<LifecycleOwner> host;

    public CameraPreviewSurfaceProducer(@Nullable Context context) {
        this(context, new WeakReference<>(context instanceof LifecycleOwner ? (LifecycleOwner) context : null));
    }

    CameraPreviewSurfaceProducer(@Nullable Context context, WeakReference<LifecycleOwner> host) {
        this.host = host;
        this.initialContext = context != null ? context.getApplicationContext() : null;
    }

    @NonNull
    @Override
    public String getProducerType() {
        return PRODUCER_TYPE;
    }

    @Override
    public void start(@NonNull NativeSurfaceConfig config, @NonNull Surface inputSurface, @NonNull Function0<Unit> onFrameSubmitted) {
        // NativeSurfaceSession creates one producer per session. Never reuse a draining encoder.
        if (this.inputSurface != null) throw new IllegalStateException("Camera surface is still active");
        this.config = config;
        this.inputSurface = inputSurface;
        this.onFrameSubmitted = onFrameSubmitted;
        cameraAvailability = new CompletableFuture<>();
        this.running.set(true);
        this.gesture = new SurfaceGesture();

        Map<String, String> options = config.getOptions();
        this.lensFacing = parseLensFacing(options.get("position"));
        String flashOpt = options.get("flashMode");
        this.currentFlashMode = flashOpt != null ? flashOpt.toLowerCase(Locale.ROOT) : "off";
        this.currentZoomRatio = parseZoom(options.get("zoom"), 1.0f);

        startCameraOrFallback(cameraAvailability);
    }

    // NativeSurfaceSession with deferred release calls this overload. Keep the session's
    // release callback alive until the last EGL swap or fallback canvas post completes.
    @Override
    public void stop(@NonNull Runnable releaseEncoder) {
        markStopped();
        new Thread(() -> {
            drainSurface();
            releaseEncoder.run();
        }, "CameraPreview-Drain").start();
    }

    @Override
    public void stop() {
        // Legacy sessions release the encoder immediately on return and have no completion hook.
        markStopped();
        drainSurface();
    }

    private void markStopped() {
        running.set(false);
        cameraAvailability.completeExceptionally(new IllegalStateException("Camera stopped"));
    }

    private void drainSurface() {
        FutureTask<Void> task = new FutureTask<>(() -> {
            try {
                detachCamera();
            } finally {
                cameraProvider = null;
                if (lifecycleOwner != null) {
                    SurfaceLifecycleOwner owner = lifecycleOwner;
                    lifecycleOwner = null;
                    LifecycleOwner activity = host.get();
                    if (activity != null) activity.getLifecycle().removeObserver(owner);
                    owner.moveToState(Lifecycle.State.DESTROYED);
                }
            }
        }, null);
        if (Looper.myLooper() == Looper.getMainLooper() || !mainHandler.post(task)) task.run();
        boolean interrupted = false;
        while (true) {
            try {
                task.get();
                break;
            } catch (InterruptedException retry) {
                interrupted = true;
            } catch (ExecutionException error) {
                Log.e(TAG, "Camera cleanup failed", error.getCause());
                break;
            }
        }
        if (interrupted) Thread.currentThread().interrupt();
        if (renderer != null) {
            renderer.closeAndWait();
            renderer = null;
        }
        stopFallbackThread(true);
        onFrameSubmitted = null;
        inputSurface = null;
    }

    @Override
    public void handleInput(@NonNull SurfaceInputEvent event) {
        if (!running.get()) {
            return;
        }
        int type = event.getType();
        SurfaceGesture input = gesture;
        if (type == SurfaceWire.INPUT_POINTER_DOWN) {
            input.down(event.getPointerId());
        } else if (type == SurfaceWire.INPUT_PINCH) {
            float scale = event.getParam1();
            if (!Float.isFinite(scale) || scale <= 0f) {
                return;
            }
            if (input.beginPinch()) {
                pinchBaseZoomRatio = currentZoomRatio;
            }
            applyZoom(pinchBaseZoomRatio * scale);
        } else if (type == SurfaceWire.INPUT_POINTER_UP || type == SurfaceWire.INPUT_POINTER_CANCEL) {
            if (input.end(event.getPointerId(), type == SurfaceWire.INPUT_POINTER_CANCEL)) {
                focusAt(clamp01(event.getX()), clamp01(event.getY()));
            }
        }
    }

    @Nullable
    @Override
    public Map<String, Object> handleCommand(@NonNull String command, @NonNull Map<String, String> payload) {
        switch (command) {
            case "flip":
            case "switchCamera": {
                IntPredicate available = awaitCameraAvailability();
                int facing = requireFlipFacing(lensFacing, payload.get("position"), available);
                return flipCamera(facing);
            }
            case "setZoom": {
                String raw = payload.containsKey("level") ? payload.get("level") : payload.get("zoom");
                float target = parseZoom(raw, 1.0f);
                float applied = applyZoom(target);
                return Collections.singletonMap("zoom", applied);
            }
            case "setFlash":
            case "setFlashMode": {
                String raw = payload.containsKey("mode") ? payload.get("mode") : payload.get("flashMode");
                String mode = raw != null ? raw.toLowerCase(Locale.ROOT) : "off";
                currentFlashMode = mode;
                applyFlash(mode);
                return Collections.singletonMap("flashMode", mode);
            }
            case "focus":
            case "setFocus": {
                float pointX = clamp01(parseFloat(payload.get("x"), 0.5f));
                float pointY = clamp01(parseFloat(payload.get("y"), 0.5f));
                focusAt(pointX, pointY);
                Map<String, Object> result = new HashMap<>();
                result.put("x", pointX);
                result.put("y", pointY);
                return result;
            }
            default:
                return null;
        }
    }

    private IntPredicate awaitCameraAvailability() {
        // Capacitor dispatches commands on its plugin thread. The CameraX listener needs the main looper.
        CompletableFuture<IntPredicate> ready = cameraAvailability;
        if (!running.get()) throw new IllegalStateException("Camera stopped");
        if (!ready.isDone() && Looper.myLooper() == Looper.getMainLooper()) {
            throw new IllegalStateException("Cannot wait for CameraX on the main thread");
        }
        try {
            IntPredicate available = ready.get(10, TimeUnit.SECONDS);
            if (!running.get() || ready != cameraAvailability) throw new IllegalStateException("Camera stopped");
            return available;
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Camera initialization interrupted", error);
        } catch (ExecutionException | TimeoutException error) {
            throw new IllegalStateException("Camera unavailable", error);
        }
    }

    void startCameraOrFallback(CompletableFuture<IntPredicate> ready) {
        Context context = resolveContext();
        if (context == null) {
            ready.complete((candidate) -> false);
            startFallbackRenderer();
            return;
        }
        boolean hasPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED;
        if (!hasPermission) {
            running.set(false);
            throw new SecurityException("Grant camera permission before starting the preview");
        }

        try {
            ListenableFuture<ProcessCameraProvider> future = ProcessCameraProvider.getInstance(context);
            future.addListener(() -> {
                if (!running.get() || ready != cameraAvailability) return;
                try {
                    ProcessCameraProvider provider = future.get();
                    cameraProvider = provider;
                    rebindPreview(false);
                    ready.complete((candidate) -> {
                        try {
                            return provider.hasCamera(new CameraSelector.Builder().requireLensFacing(candidate).build());
                        } catch (androidx.camera.core.CameraInfoUnavailableException error) {
                            throw new IllegalStateException("Cannot query camera availability", error);
                        }
                    });
                } catch (Throwable t) {
                    ready.completeExceptionally(t);
                    Log.w(TAG, "CameraX unavailable; falling back to synthetic test stream", t);
                    startFallbackRenderer();
                }
            }, ContextCompat.getMainExecutor(context));
        } catch (Throwable t) {
            ready.completeExceptionally(t);
            Log.w(TAG, "Failed to initialize CameraX; falling back to synthetic test stream", t);
            startFallbackRenderer();
        }
    }

    static Size sensorBound(int width, int height) {
        int longer = Math.max(width, height);
        int shorter = Math.min(width, height);
        double scale = Math.min(1.0, Math.min(1920.0 / longer, 1080.0 / shorter));
        return new Size(Math.max(1, (int) Math.round(longer * scale)), Math.max(1, (int) Math.round(shorter * scale)));
    }

    private Map<String, Object> flipCamera(int facing) {
        FutureTask<Void> task = new FutureTask<>(() -> {
            if (!running.get()) throw new IllegalStateException("Camera stopped");
            lensFacing = facing;
            currentZoomRatio = 1.0f;
            rebindPreview(true);
        }, null);
        if (Looper.myLooper() == Looper.getMainLooper()) task.run();
        else if (!mainHandler.post(task)) throw new IllegalStateException("Cannot schedule camera switch");
        try {
            task.get(10, TimeUnit.SECONDS);
            return Collections.singletonMap("position", facing == CameraSelector.LENS_FACING_FRONT ? "front" : "rear");
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException | TimeoutException error) {
            Log.w(TAG, "Cannot switch camera preview safely", error);
        }
        // The client stops this session on a fatal result. Only the stop path may drain a stalled writer.
        markStopped();
        task.cancel(false);
        return Collections.singletonMap("error", "Camera preview rebind failed");
    }

    void rebindPreview(boolean switching) {
        if (!running.get()) throw new IllegalStateException("Camera stopped");
        ProcessCameraProvider provider = cameraProvider;
        NativeSurfaceConfig activeConfig = config;
        unbindPreview();
        if (provider == null || activeConfig == null) {
            if (switching) throw new IllegalStateException("Camera unavailable");
            startFallbackRenderer();
            return;
        }

        CameraSelector selector = switching
            ? new CameraSelector.Builder().requireLensFacing(lensFacing).build()
            : selectAvailableCamera(provider);
        if (selector == null) {
            Log.w(TAG, "No camera found on device; falling back to synthetic test stream");
            startFallbackRenderer();
            return;
        }

        stopFallbackThread(false);
        LifecycleOwner activity = host.get();
        if (activity == null || activity.getLifecycle().getCurrentState() == Lifecycle.State.DESTROYED) {
            if (switching) throw new IllegalStateException("Camera host unavailable");
            return;
        }
        if (lifecycleOwner == null) {
            lifecycleOwner = new SurfaceLifecycleOwner();
            lifecycleOwner.moveToState(Lifecycle.State.CREATED);
            // addObserver replays ON_RESUME only if the host is currently resumed.
            activity.getLifecycle().addObserver(lifecycleOwner);
        }

        ResolutionSelector resolutionSelector = new ResolutionSelector.Builder()
            .setResolutionStrategy(
                new ResolutionStrategy(
                    sensorBound(activeConfig.getAlignedWidth(), activeConfig.getAlignedHeight()),
                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER
                )
            )
            .build();

        Preview.Builder previewBuilder = new Preview.Builder().setResolutionSelector(resolutionSelector);
        Range<Integer> targetFpsRange = selectTargetFrameRateRange(provider, selector, activeConfig.getFps());
        if (targetFpsRange != null) {
            previewBuilder.setTargetFrameRate(targetFpsRange);
        }
        Preview preview = previewBuilder.build();
        final boolean front = lensFacing == CameraSelector.LENS_FACING_FRONT;
        preview.setSurfaceProvider(mainHandler::post, (request) -> {
            Surface target = inputSurface;
            Function0<Unit> callback = onFrameSubmitted;
            if (!running.get() || preview != boundPreview || camera == null || target == null || !target.isValid() || callback == null) {
                request.willNotProvideSurface();
                return;
            }
            try {
                if (renderer != null) renderer.close();
            } catch (IllegalStateException error) {
                Log.w(TAG, "Previous renderer did not stop", error);
                request.willNotProvideSurface();
                return;
            }
            renderer = new CameraSurfaceRenderer(
                request,
                target,
                activeConfig.getAlignedWidth(),
                activeConfig.getAlignedHeight(),
                camera.getCameraInfo().getSensorRotationDegrees(),
                front,
                callback::invoke,
                (failed) ->
                    mainHandler.post(() -> {
                        if (!running.get() || renderer != failed) return;
                        unbindPreview();
                        startFallbackRenderer();
                    })
            );
        });

        try {
            camera = provider.bindToLifecycle(lifecycleOwner, selector, preview);
            boundPreview = preview;
            Context context = resolveContext();
            displayManager = context == null ? null : context.getSystemService(DisplayManager.class);
            if (displayManager != null) {
                displayManager.registerDisplayListener(rotationListener, mainHandler);
                updateTargetRotation();
            }
            applyZoom(currentZoomRatio);
            applyFlash(currentFlashMode);
        } catch (Throwable t) {
            if (switching) throw new IllegalStateException("Failed to bind CameraX preview", t);
            Log.w(TAG, "Failed to bind CameraX Preview to inputSurface; using synthetic fallback", t);
            unbindPreview();
            startFallbackRenderer();
        }
    }

    private void unbindPreview() {
        detachCamera();
        if (renderer != null) {
            renderer.close();
            renderer = null;
        }
    }

    private void detachCamera() {
        Preview previous = boundPreview;
        boundPreview = null;
        camera = null;
        if (displayManager != null) {
            displayManager.unregisterDisplayListener(rotationListener);
            displayManager = null;
        }
        if (cameraProvider != null && previous != null) cameraProvider.unbind(previous);
    }

    @Nullable
    private CameraSelector selectAvailableCamera(@NonNull ProcessCameraProvider provider) {
        CameraSelector preferred = new CameraSelector.Builder().requireLensFacing(lensFacing).build();
        try {
            if (provider.hasCamera(preferred)) {
                return preferred;
            }
            int alternateFacing =
                lensFacing == CameraSelector.LENS_FACING_FRONT ? CameraSelector.LENS_FACING_BACK : CameraSelector.LENS_FACING_FRONT;
            CameraSelector alternate = new CameraSelector.Builder().requireLensFacing(alternateFacing).build();
            if (provider.hasCamera(alternate)) {
                lensFacing = alternateFacing;
                return alternate;
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private float applyZoom(float requested) {
        float clamped = Math.max(1.0f, Math.min(requested, 10.0f));
        Camera activeCamera = camera;
        if (activeCamera != null) {
            ZoomState zoomState = activeCamera.getCameraInfo().getZoomState().getValue();
            if (zoomState != null) {
                clamped = Math.max(zoomState.getMinZoomRatio(), Math.min(requested, zoomState.getMaxZoomRatio()));
            }
            try {
                activeCamera.getCameraControl().setZoomRatio(clamped);
            } catch (Throwable ignored) {}
        }
        currentZoomRatio = clamped;
        return clamped;
    }

    private void applyFlash(@NonNull String mode) {
        Camera activeCamera = camera;
        if (activeCamera == null) {
            return;
        }
        boolean enableTorch = "on".equals(mode) || "torch".equals(mode);
        try {
            if (activeCamera.getCameraInfo().hasFlashUnit()) {
                activeCamera.getCameraControl().enableTorch(enableTorch);
            }
        } catch (Throwable ignored) {}
    }

    private void focusAt(float pointX, float pointY) {
        Camera activeCamera = camera;
        if (activeCamera == null) {
            return;
        }
        try {
            SurfaceOrientedMeteringPointFactory factory = new SurfaceOrientedMeteringPointFactory(1.0f, 1.0f);
            CameraSurfaceRenderer activeRenderer = renderer;
            if (activeRenderer == null) return;
            float[] location = activeRenderer.cameraPoint(pointX, pointY);
            MeteringPoint point = factory.createPoint(location[0], location[1]);
            FocusMeteringAction action = new FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF | FocusMeteringAction.FLAG_AE)
                .setAutoCancelDuration(3, TimeUnit.SECONDS)
                .build();
            activeCamera.getCameraControl().startFocusAndMetering(action);
        } catch (Throwable ignored) {}
    }

    private void startFallbackRenderer() {
        if (!running.get() || fallbackThread != null) {
            return;
        }
        NativeSurfaceConfig activeConfig = config;
        Surface targetSurface = inputSurface;
        if (activeConfig == null || targetSurface == null) {
            return;
        }

        final int width = activeConfig.getAlignedWidth();
        final int height = activeConfig.getAlignedHeight();
        final long frameIntervalMs = Math.max(8L, 1000L / Math.max(1, activeConfig.getFps()));

        Thread thread = new Thread(() -> {
            Paint barPaint = new Paint();
            Paint scanPaint = new Paint();
            scanPaint.setColor(Color.WHITE);
            int frameIndex = 0;

            while (running.get() && !Thread.currentThread().isInterrupted() && targetSurface.isValid()) {
                long frameStart = System.nanoTime();
                Canvas canvas = null;
                try {
                    canvas =
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                            ? targetSurface.lockHardwareCanvas()
                            : targetSurface.lockCanvas(null);
                    if (canvas != null) {
                        drawFallbackBars(canvas, barPaint, scanPaint, width, height, frameIndex);
                    }
                } catch (Throwable ignored) {
                    break;
                } finally {
                    if (canvas != null) {
                        try {
                            targetSurface.unlockCanvasAndPost(canvas);
                            Function0<Unit> callback = onFrameSubmitted;
                            if (callback != null) {
                                callback.invoke();
                            }
                        } catch (Throwable ignored) {}
                    }
                }

                frameIndex++;
                long elapsedMs = (System.nanoTime() - frameStart) / 1_000_000L;
                long sleepMs = frameIntervalMs - elapsedMs;
                if (sleepMs > 0) {
                    try {
                        Thread.sleep(sleepMs);
                    } catch (InterruptedException e) {
                        break;
                    }
                }
            }
        }, "CameraPreviewSurface-Fallback");
        thread.setDaemon(true);
        fallbackThread = thread;
        thread.start();
    }

    private void drawFallbackBars(
        @NonNull Canvas canvas,
        @NonNull Paint barPaint,
        @NonNull Paint scanPaint,
        int width,
        int height,
        int frameIndex
    ) {
        boolean reversed = lensFacing == CameraSelector.LENS_FACING_FRONT;
        int count = COLOR_BARS.length;
        float barWidth = (float) width / count;
        for (int i = 0; i < count; i++) {
            int colorIndex = reversed ? count - 1 - i : i;
            barPaint.setColor(COLOR_BARS[colorIndex]);
            canvas.drawRect(i * barWidth, 0f, (i + 1) * barWidth, height, barPaint);
        }
        int scanY = (frameIndex * 6) % Math.max(1, height);
        canvas.drawRect(0f, Math.max(0, scanY - 3), width, Math.min(height, scanY + 3), scanPaint);
    }

    private void stopFallbackThread(boolean draining) {
        Thread thread = fallbackThread;
        if (thread != null) {
            thread.interrupt();
            // A concurrent stop can clear running during a main-thread rebind. Only final cleanup owns the encoder.
            if (draining) awaitTermination(thread);
            else joinThread(thread);
            fallbackThread = null;
        }
    }

    static void joinThread(Thread thread) {
        try {
            thread.join(1500);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while stopping " + thread.getName(), interrupted);
        }
        if (thread.isAlive()) throw new IllegalStateException("Timed out stopping " + thread.getName());
    }

    static void awaitTermination(Thread thread) {
        boolean interrupted = false;
        while (thread.isAlive()) {
            try {
                thread.join();
            } catch (InterruptedException retry) {
                interrupted = true;
            }
        }
        if (interrupted) Thread.currentThread().interrupt();
    }

    @Nullable
    private Context resolveContext() {
        if (initialContext != null) {
            return initialContext;
        }
        return NativeSurfaceManager.getApplicationContext();
    }

    @Nullable
    private static Range<Integer> selectTargetFrameRateRange(ProcessCameraProvider provider, CameraSelector selector, int requestedFps) {
        if (requestedFps <= 0) {
            return null;
        }
        try {
            Set<Range<Integer>> supported = provider.getCameraInfo(selector).getSupportedFrameRateRanges();
            if (supported == null || supported.isEmpty()) {
                return null;
            }
            Range<Integer> best = null;
            int bestUpperDiff = Integer.MAX_VALUE;
            int bestLower = -1;
            for (Range<Integer> range : supported) {
                int upper = range.getUpper();
                int lower = range.getLower();
                int upperDiff = Math.abs(upper - requestedFps);
                boolean closer = upperDiff < bestUpperDiff;
                boolean tiePreferHigherCap = upperDiff == bestUpperDiff && best != null && upper > best.getUpper();
                boolean tiePreferHigherFloor = upperDiff == bestUpperDiff && best != null && upper == best.getUpper() && lower > bestLower;
                if (best == null || closer || tiePreferHigherCap || tiePreferHigherFloor) {
                    best = range;
                    bestUpperDiff = upperDiff;
                    bestLower = lower;
                }
            }
            return best;
        } catch (Exception e) {
            Log.w(TAG, "Unable to query supported FPS ranges", e);
            return null;
        }
    }

    static int requireFlipFacing(int current, @Nullable String requested, IntPredicate available) {
        int facing =
            requested == null || requested.isEmpty()
                ? current == CameraSelector.LENS_FACING_FRONT
                    ? CameraSelector.LENS_FACING_BACK
                    : CameraSelector.LENS_FACING_FRONT
                : parseLensFacing(requested);
        if (!available.test(facing)) throw new IllegalStateException("Requested camera is unavailable");
        return facing;
    }

    private static int parseLensFacing(@Nullable String position) {
        if (position != null && "front".equalsIgnoreCase(position)) {
            return CameraSelector.LENS_FACING_FRONT;
        }
        return CameraSelector.LENS_FACING_BACK;
    }

    private static float parseZoom(@Nullable String raw, float fallback) {
        float parsed = parseFloat(raw, fallback);
        return Math.max(1.0f, Math.min(parsed, 10.0f));
    }

    private static float parseFloat(@Nullable String raw, float fallback) {
        if (raw == null || raw.isEmpty()) {
            return fallback;
        }
        try {
            float value = Float.parseFloat(raw);
            return Float.isFinite(value) ? value : fallback;
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private static float clamp01(float value) {
        if (!Float.isFinite(value)) {
            return 0.5f;
        }
        return Math.max(0f, Math.min(1f, value));
    }
}
