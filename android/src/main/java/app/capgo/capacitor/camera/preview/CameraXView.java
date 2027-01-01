package app.capgo.capacitor.camera.preview;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.location.Location;
import android.media.Image;
import android.media.MediaCodecList;
import android.media.MediaFormat;
import android.media.MediaScannerConnection;
import android.os.Build;
import android.os.Environment;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Base64;
import android.util.DisplayMetrics;
import android.util.Log;
import android.util.Range;
import android.util.Rational;
import android.util.Size;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.WindowMetrics;
import android.view.animation.PathInterpolator;
import android.webkit.WebView;
import android.widget.FrameLayout;
import androidx.annotation.NonNull;
import androidx.annotation.OptIn;
import androidx.camera.camera2.interop.Camera2CameraControl;
import androidx.camera.camera2.interop.Camera2CameraInfo;
import androidx.camera.camera2.interop.Camera2Interop;
import androidx.camera.camera2.interop.CaptureRequestOptions;
import androidx.camera.camera2.interop.ExperimentalCamera2Interop;
import androidx.camera.core.AspectRatio;
import androidx.camera.core.Camera;
import androidx.camera.core.CameraInfo;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ExperimentalGetImage;
import androidx.camera.core.ExposureState;
import androidx.camera.core.FocusMeteringAction;
import androidx.camera.core.FocusMeteringResult;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.MeteringPoint;
import androidx.camera.core.MeteringPointFactory;
import androidx.camera.core.MirrorMode;
import androidx.camera.core.Preview;
import androidx.camera.core.ResolutionInfo;
import androidx.camera.core.TorchState;
import androidx.camera.core.UseCaseGroup;
import androidx.camera.core.ViewPort;
import androidx.camera.core.ZoomState;
import androidx.camera.core.resolutionselector.AspectRatioStrategy;
import androidx.camera.core.resolutionselector.ResolutionSelector;
import androidx.camera.core.resolutionselector.ResolutionStrategy;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.video.FallbackStrategy;
import androidx.camera.video.FileOutputOptions;
import androidx.camera.video.Quality;
import androidx.camera.video.QualitySelector;
import androidx.camera.video.Recorder;
import androidx.camera.video.Recording;
import androidx.camera.video.VideoCapture;
import androidx.camera.video.VideoRecordEvent;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.exifinterface.media.ExifInterface;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleObserver;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LifecycleRegistry;
import app.capgo.capacitor.camera.preview.model.CameraSessionConfiguration;
import app.capgo.capacitor.camera.preview.model.LensInfo;
import app.capgo.capacitor.camera.preview.model.ZoomFactors;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.barcode.BarcodeScanner;
import com.google.mlkit.vision.barcode.BarcodeScannerOptions;
import com.google.mlkit.vision.barcode.BarcodeScanning;
import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.common.InputImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import org.json.JSONArray;
import org.json.JSONObject;

public class CameraXView implements LifecycleOwner, LifecycleObserver {

    private static final String TAG = "CameraPreview CameraXView";
    private static final String FOCUS_INDICATOR_TAG = "cpcp_focus_indicator";
    // Focus indicator motion, kept in sync with the iOS implementation (CameraController.showFocusIndicator)
    private static final long FOCUS_INDICATOR_ENTER_MS = 250;
    private static final long FOCUS_INDICATOR_EXIT_MS = 150;
    private static final long FOCUS_INDICATOR_MIN_VISIBLE_MS = 500;
    private static final float FOCUS_INDICATOR_START_SCALE = 1.5f;
    // View tag marking that the entrance animation finished; until then the tag may hold a pending exit Runnable
    private static final Object FOCUS_INDICATOR_ENTRANCE_DONE = new Object();

    public interface CameraXViewListener {
        void onPictureTaken(String base64, JSONObject exif);
        void onPictureTakenError(String message);
        void onSampleTaken(String result);
        void onSampleTakenError(String message);
        void onBarcodesScanned(JSONArray barcodes);
        void onBarcodeScanError(String message);
        void onVideoRecordingFinished(String filePath, String reason);
        void onCameraStarted(int width, int height, int x, int y);
        void onCameraStartError(CameraXView source, String message);
        void onCameraStopped(CameraXView source);
    }

    public interface BarcodeScannerStartCallback {
        void onStarted();
        void onError(String message);
    }

    public interface VideoRecordingCallback {
        void onSuccess(String filePath, String reason);
        void onError(String message);
    }

    private ProcessCameraProvider cameraProvider;
    private Camera camera;
    private ImageCapture imageCapture;
    private ImageCapture sampleImageCapture;
    private ImageAnalysis barcodeAnalysis;
    private BarcodeScanner barcodeScanner;
    private VideoCapture<Recorder> videoCapture;
    private QualitySelector videoQualitySelector;
    private boolean recorderAspectRatioForced = false;
    private Recording currentRecording;
    private File currentVideoFile;
    private VideoRecordingCallback currentVideoCallback;
    private PreviewView previewView;
    private GridOverlayView gridOverlayView;
    private FrameLayout previewContainer;
    private View focusIndicatorView;
    private long focusIndicatorAnimationId = 0; // Incrementing token to invalidate previous animations
    private long focusIndicatorShownAtMs = 0;
    private CameraSelector currentCameraSelector;
    private String currentDeviceId;
    private String currentPhysicalDeviceId;
    private String currentLogicalDeviceId;
    private int currentFlashMode = ImageCapture.FLASH_MODE_OFF;
    private boolean torchRequested = false;
    private CameraSessionConfiguration sessionConfig;
    private CameraXViewListener listener;
    private final Context context;
    private final WebView webView;
    // WebView's default background is white; we store this to restore on error or cleanup
    // Note: WebView doesn't provide a way to query its current background color, so we assume
    // the default white background. This is consistent across Android versions.
    private int originalWebViewBackground = android.graphics.Color.WHITE;
    private final LifecycleRegistry lifecycleRegistry;
    private final Executor mainExecutor;
    private ExecutorService cameraExecutor;
    private static volatile Map<String, app.capgo.capacitor.camera.preview.model.CameraDevice> enumeratedDeviceCache =
        new ConcurrentHashMap<>();
    private static final Object enumeratedDeviceCacheLock = new Object();
    private static volatile boolean enumeratedDeviceCacheRefreshInProgress = false;
    private volatile boolean isRunning = false;
    private Size currentPreviewResolution = null;
    private volatile boolean viewportCropEnabled = false;
    private volatile boolean pendingViewportRebind = false;
    // True while bindCameraUseCases() deferred a rebind, so the use cases for the new config are not bound yet.
    private volatile boolean videoCaptureBindDeferred = false;
    private volatile Size viewportBoundSize = null;
    private View.OnLayoutChangeListener viewportRebindListener = null;
    private ListenableFuture<FocusMeteringResult> currentFocusFuture = null; // Track current focus operation
    private Integer configuredVideoFrameRate = null;
    private Range<Integer> configuredVideoFrameRateRange = null;
    private final DeferredBindCallbacks pendingRebindCallbacks = new DeferredBindCallbacks();
    private String currentExposureMode = "CONTINUOUS"; // Default behavior
    private String currentWhiteBalanceMode = "CONTINUOUS"; // Default behavior
    // Capture/stop coordination
    private final Object captureLock = new Object();
    private volatile boolean isCapturingPhoto = false;
    private volatile int pendingSampleCaptures;
    private volatile boolean viewportRebindInFlight = false;
    private volatile boolean stopRequested = false;
    private volatile boolean previewDetachedOnDeferredStop = false;
    private volatile boolean isBarcodeScannerActive = false;
    private volatile boolean isBarcodeFrameProcessing = false;
    private volatile long lastBarcodeFrameAtMs = 0L;
    private volatile long barcodeDetectionIntervalMs = 500L;
    private boolean cameraStartedCallbackSent = false;

    // Operation coordination (acts like a semaphore to prevent stop during active ops)
    private final Object operationLock = new Object();
    private int activeOperations = 0;
    private boolean stopPending = false;

    // Sensor Fields
    private SensorManager sensorManager;
    private Sensor accelerometer;
    private final float[] lastAccelerometerValues = new float[3]; // x,y, and z
    private final Object accelerometerLock = new Object();
    private volatile int lastCaptureRotation = -1; // -1 unknown
    private volatile int lastReliableCaptureRotation = -1;

    // Compass heading (degrees, 0-360, true north); -1 means not yet available
    private Sensor rotationVectorSensor;
    private volatile float lastCompassHeading = -1f;

    private final SensorEventListener rotationVectorListener = new SensorEventListener() {
        @Override
        public void onSensorChanged(SensorEvent event) {
            if (event.sensor.getType() == Sensor.TYPE_ROTATION_VECTOR) {
                float[] rotationMatrix = new float[9];
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values);
                float[] orientation = new float[3];
                SensorManager.getOrientation(rotationMatrix, orientation);
                float azimuthDeg = (float) Math.toDegrees(orientation[0]);
                lastCompassHeading = (azimuthDeg + 360) % 360;
            }
        }

        @Override
        public void onAccuracyChanged(Sensor sensor, int accuracy) {
            // Not needed
        }
    };

    private final SensorEventListener accelerometerListener = new SensorEventListener() {
        @Override
        public void onSensorChanged(SensorEvent event) {
            if (event.sensor.getType() == Sensor.TYPE_ACCELEROMETER) {
                synchronized (accelerometerLock) {
                    lastAccelerometerValues[0] = event.values[0];
                    lastAccelerometerValues[1] = event.values[1];
                    lastAccelerometerValues[2] = event.values[2];
                }
            }
        }

        @Override
        public void onAccuracyChanged(Sensor sensor, int accuracy) {
            // Not Needed
        }
    };

    private static final class PhysicalCameraBindingTarget {

        private final CameraInfo logicalCameraInfo;
        private final String logicalCameraId;
        private final int requiredFacing;

        private PhysicalCameraBindingTarget(CameraInfo logicalCameraInfo, String logicalCameraId, int requiredFacing) {
            this.logicalCameraInfo = logicalCameraInfo;
            this.logicalCameraId = logicalCameraId;
            this.requiredFacing = requiredFacing;
        }
    }

    private static final class PhysicalDeviceMetadata {

        private final String position;
        private final float fallbackZoom;

        private PhysicalDeviceMetadata(String position, float fallbackZoom) {
            this.position = position;
            this.fallbackZoom = fallbackZoom;
        }
    }

    private static final class CameraBindingPlan {

        private final CameraSelector selector;
        private final String reportedDeviceId;
        private final String logicalCameraId;
        private final String physicalCameraId;
        private final float fallbackZoom;
        private final boolean usesPhysicalSelection;

        private CameraBindingPlan(
            CameraSelector selector,
            String reportedDeviceId,
            String logicalCameraId,
            String physicalCameraId,
            float fallbackZoom,
            boolean usesPhysicalSelection
        ) {
            this.selector = selector;
            this.reportedDeviceId = reportedDeviceId;
            this.logicalCameraId = logicalCameraId;
            this.physicalCameraId = physicalCameraId;
            this.fallbackZoom = fallbackZoom;
            this.usesPhysicalSelection = usesPhysicalSelection;
        }
    }

    private boolean IsOperationRunning(String name) {
        synchronized (operationLock) {
            if (stopPending) {
                Log.d(TAG, "beginOperation: blocked '" + name + "' due to stopPending");
                return true;
            }
            activeOperations++;
            Log.v(TAG, "beginOperation: '" + name + "' (active=" + activeOperations + ")");
            return false;
        }
    }

    private void endOperation(String name) {
        boolean shouldStop = false;
        synchronized (operationLock) {
            if (activeOperations > 0) activeOperations--;
            Log.v(TAG, "endOperation: '" + name + "' (active=" + activeOperations + ")");
            if (activeOperations == 0 && stopPending) {
                shouldStop = true;
            }
        }
        if (shouldStop) {
            Log.d(TAG, "endOperation: all operations complete; performing deferred stop");
            performImmediateStop();
        }
    }

    public boolean isCapturing() {
        return isCapturingPhoto;
    }

    public boolean isBusy() {
        synchronized (captureLock) {
            return isCapturingPhoto || stopRequested;
        }
    }

    public boolean isStopDeferred() {
        synchronized (operationLock) {
            return stopPending && activeOperations > 0;
        }
    }

    public boolean isStopping() {
        synchronized (operationLock) {
            return stopPending;
        }
    }

    /**
     * True only while the session is running and no stop has been requested. A deferred stop keeps
     * {@code isRunning} true until in-flight operations finish, but the plugin already resolved the
     * stop call, so new or posted work must be rejected as soon as the stop is pending.
     */
    private boolean isSessionActive() {
        synchronized (operationLock) {
            return isRunning && !stopPending;
        }
    }

    public CameraXView(Context context, WebView webView) {
        this.context = context;
        this.webView = webView;
        this.lifecycleRegistry = new LifecycleRegistry(this);
        this.mainExecutor = ContextCompat.getMainExecutor(context);

        mainExecutor.execute(() -> {
            if (lifecycleRegistry.getCurrentState() != Lifecycle.State.DESTROYED) {
                lifecycleRegistry.setCurrentState(Lifecycle.State.CREATED);
            }
        });
    }

    @NonNull
    @Override
    public Lifecycle getLifecycle() {
        return lifecycleRegistry;
    }

    public CameraSessionConfiguration getSessionConfig() {
        return sessionConfig;
    }

    public void setListener(CameraXViewListener listener) {
        this.listener = listener;
    }

    public boolean isRunning() {
        return isRunning;
    }

    public View getPreviewContainer() {
        return previewContainer;
    }

    private void saveImageToGallery(byte[] data) {
        try {
            // Detect image format from byte array header
            String extension = ".jpg";
            String mimeType = "image/jpeg";

            if (data.length >= 8) {
                // Check for PNG signature (89 50 4E 47 0D 0A 1A 0A)
                if (data[0] == (byte) 0x89 && data[1] == 0x50 && data[2] == 0x4E && data[3] == 0x47) {
                    extension = ".png";
                    mimeType = "image/png";
                }
                // Check for JPEG signature (FF D8 FF)
                else if (data[0] == (byte) 0xFF && data[1] == (byte) 0xD8 && data[2] == (byte) 0xFF) {
                    extension = ".jpg";
                    mimeType = "image/jpeg";
                }
                // Check for WebP signature (RIFF ... WEBP)
                else if (
                    data[0] == 0x52 &&
                    data[1] == 0x49 &&
                    data[2] == 0x46 &&
                    data[3] == 0x46 &&
                    data.length >= 12 &&
                    data[8] == 0x57 &&
                    data[9] == 0x45 &&
                    data[10] == 0x42 &&
                    data[11] == 0x50
                ) {
                    extension = ".webp";
                    mimeType = "image/webp";
                }
            }

            File photo = new File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                "IMG_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new java.util.Date()) + extension
            );
            FileOutputStream fos = new FileOutputStream(photo);
            fos.write(data);
            fos.close();

            // Notify the gallery of the new image
            MediaScannerConnection.scanFile(this.context, new String[] { photo.getAbsolutePath() }, new String[] { mimeType }, null);
        } catch (IOException e) {
            Log.e(TAG, "Error saving image to gallery", e);
        }
    }

    private void saveImageToGallery(byte[] data, ExifInterface sourceExif, Integer finalWidth, Integer finalHeight) {
        try {
            // First, write the bytes to a file
            String extension = ".jpg";
            String mimeType = "image/jpeg";
            if (data.length >= 8) {
                if (data[0] == (byte) 0x89 && data[1] == 0x50 && data[2] == 0x4E && data[3] == 0x47) {
                    extension = ".png";
                    mimeType = "image/png";
                } else if (data[0] == (byte) 0xFF && data[1] == (byte) 0xD8 && data[2] == (byte) 0xFF) {
                    extension = ".jpg";
                    mimeType = "image/jpeg";
                } else if (
                    data[0] == 0x52 &&
                    data[1] == 0x49 &&
                    data[2] == 0x46 &&
                    data[3] == 0x46 &&
                    data.length >= 12 &&
                    data[8] == 0x57 &&
                    data[9] == 0x45 &&
                    data[10] == 0x42 &&
                    data[11] == 0x50
                ) {
                    extension = ".webp";
                    mimeType = "image/webp";
                }
            }

            File photo = new File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                "IMG_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new java.util.Date()) + extension
            );

            FileOutputStream fos = new FileOutputStream(photo);
            fos.write(data);
            fos.flush();
            fos.close();

            // No EXIF rewrite here; bytes already contain EXIF when needed

            // Notify the gallery of the new image
            MediaScannerConnection.scanFile(this.context, new String[] { photo.getAbsolutePath() }, new String[] { mimeType }, null);
        } catch (IOException e) {
            Log.e(TAG, "Error saving image to gallery (with exif)", e);
        }
    }

    public void startSession(CameraSessionConfiguration config) {
        mainExecutor.execute(() -> {
            // Stop may run first (e.g. activity pause) and move the registry to DESTROYED while this
            // runnable is still queued — never transition backward from DESTROYED.
            if (lifecycleRegistry.getCurrentState() == Lifecycle.State.DESTROYED) {
                if (listener != null) {
                    listener.onCameraStartError(this, "Camera start aborted: lifecycle destroyed");
                }
                return;
            }
            if (stopRequested) {
                if (listener != null) {
                    listener.onCameraStartError(this, "Camera start aborted: stop requested");
                }
                return;
            }
            Lifecycle.State state = lifecycleRegistry.getCurrentState();
            if (state == Lifecycle.State.INITIALIZED) {
                lifecycleRegistry.setCurrentState(Lifecycle.State.CREATED);
                if (lifecycleRegistry.getCurrentState() == Lifecycle.State.DESTROYED) {
                    if (listener != null) {
                        listener.onCameraStartError(this, "Camera start aborted: lifecycle destroyed");
                    }
                    return;
                }
                if (stopRequested) {
                    if (listener != null) {
                        listener.onCameraStartError(this, "Camera start aborted: stop requested");
                    }
                    return;
                }
            }
            if (lifecycleRegistry.getCurrentState() == Lifecycle.State.DESTROYED) {
                if (listener != null) {
                    listener.onCameraStartError(this, "Camera start aborted: lifecycle destroyed");
                }
                return;
            }
            if (stopRequested) {
                if (listener != null) {
                    listener.onCameraStartError(this, "Camera start aborted: stop requested");
                }
                return;
            }
            lifecycleRegistry.setCurrentState(Lifecycle.State.STARTED);
            if (lifecycleRegistry.getCurrentState() == Lifecycle.State.DESTROYED) {
                if (listener != null) {
                    listener.onCameraStartError(this, "Camera start aborted: lifecycle destroyed");
                }
                return;
            }
            if (stopRequested) {
                if (listener != null) {
                    listener.onCameraStartError(this, "Camera start aborted: stop requested");
                }
                return;
            }

            this.sessionConfig = config;
            cameraStartedCallbackSent = false;
            cameraExecutor = Executors.newSingleThreadExecutor();
            requestEnumeratedDeviceCacheRefresh();

            // Reset cached orientation so we don't reuse stale values across sessions
            synchronized (accelerometerLock) {
                lastAccelerometerValues[0] = 0f;
                lastAccelerometerValues[1] = 0f;
                lastAccelerometerValues[2] = 0f;
            }
            lastCaptureRotation = -1;
            lastReliableCaptureRotation = -1;

            // Start accelerometer for orientation detection regardless of lock
            if (sensorManager == null) {
                sensorManager = (SensorManager) context.getSystemService(Context.SENSOR_SERVICE);
                accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
                rotationVectorSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
            }
            if (accelerometer != null) {
                sensorManager.registerListener(accelerometerListener, accelerometer, SensorManager.SENSOR_DELAY_UI);
            }
            if (rotationVectorSensor != null) {
                sensorManager.registerListener(rotationVectorListener, rotationVectorSensor, SensorManager.SENSOR_DELAY_NORMAL);
            }
            lastCompassHeading = -1f;
            synchronized (operationLock) {
                activeOperations = 0;
                stopPending = false;
            }
            setupCamera();
        });
    }

    public void stopSession() {
        // Mark stop pending; reject new operations and wait for active ones to finish
        synchronized (operationLock) {
            stopPending = true;
        }
        stopRequested = true;

        boolean hasOps;
        synchronized (operationLock) {
            hasOps = activeOperations > 0;
        }
        if (hasOps) {
            // The plugin resolves stop now, so settle queued rebinds (and roll back their config) instead
            // of waiting for the outstanding operation to finish.
            rejectPendingFrameRateBindOnStop();
            // Detach preview so UI can close
            if (!previewDetachedOnDeferredStop) {
                mainExecutor.execute(() -> {
                    try {
                        if (previewContainer != null) {
                            ViewGroup parent = (ViewGroup) previewContainer.getParent();
                            if (parent != null) {
                                parent.removeView(previewContainer);
                            }
                        }
                        previewDetachedOnDeferredStop = true;
                    } catch (Exception ignored) {}
                });
            }
            // Cancel focus to hasten completion
            if (currentFocusFuture != null && !currentFocusFuture.isDone()) {
                try {
                    currentFocusFuture.cancel(true);
                } catch (Exception ignored) {}
            }
            return;
        }

        performImmediateStop();
    }

    private void performImmediateStop() {
        isRunning = false;
        rejectPendingFrameRateBindOnStop();
        viewportCropEnabled = false;
        pendingViewportRebind = false;
        videoCaptureBindDeferred = false;
        viewportBoundSize = null;
        currentDeviceId = null;
        currentPhysicalDeviceId = null;
        currentLogicalDeviceId = null;
        // Stop accelerometer and rotation vector sensor
        if (sensorManager != null && accelerometer != null) {
            sensorManager.unregisterListener(accelerometerListener);
        }
        if (sensorManager != null && rotationVectorSensor != null) {
            sensorManager.unregisterListener(rotationVectorListener);
        }
        // Cancel any ongoing focus operation when stopping session
        if (currentFocusFuture != null && !currentFocusFuture.isDone()) {
            currentFocusFuture.cancel(true);
        }
        currentFocusFuture = null;

        mainExecutor.execute(() -> {
            try {
                stopBarcodeScannerInternal(false);
                lifecycleRegistry.setCurrentState(Lifecycle.State.DESTROYED);
                if (cameraProvider != null) {
                    cameraProvider.unbindAll();
                }
                barcodeAnalysis = null;
                if (cameraExecutor != null) {
                    cameraExecutor.shutdown();
                }
                removePreviewView();
            } catch (Exception e) {
                Log.w(TAG, "performImmediateStop: error during stop", e);
            } finally {
                stopRequested = false;
                previewDetachedOnDeferredStop = false;
                synchronized (operationLock) {
                    activeOperations = 0;
                    stopPending = false;
                }
                if (listener != null) {
                    try {
                        listener.onCameraStopped(this);
                    } catch (Exception ignored) {}
                }
            }
        });
    }

    private void restoreWebViewBackground() {
        // Capture sessionConfig reference once to avoid race conditions
        CameraSessionConfiguration config = sessionConfig;
        boolean shouldRestore = config == null || !config.isToBack();
        if (shouldRestore) {
            // Capture background color before posting to UI thread
            final int backgroundColorToRestore = originalWebViewBackground;
            webView.post(() -> {
                // Additional safety check in case webView context changed
                if (webView != null) {
                    webView.setBackgroundColor(backgroundColorToRestore);
                }
            });
        }
    }

    private void setupCamera() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture = ProcessCameraProvider.getInstance(context);
        cameraProviderFuture.addListener(() -> {
            try {
                if (lifecycleRegistry.getCurrentState() == Lifecycle.State.DESTROYED) {
                    if (listener != null) {
                        listener.onCameraStartError(this, "Camera binding cancelled: lifecycle destroyed (before provider)");
                    }
                    return;
                }
                if (stopRequested) {
                    if (listener != null) {
                        listener.onCameraStartError(this, "Camera binding cancelled: stop requested (before provider)");
                    }
                    return;
                }
                cameraProvider = cameraProviderFuture.get();
                if (lifecycleRegistry.getCurrentState() == Lifecycle.State.DESTROYED) {
                    if (listener != null) {
                        listener.onCameraStartError(this, "Camera binding cancelled: lifecycle destroyed (after provider)");
                    }
                    return;
                }
                if (stopRequested) {
                    if (listener != null) {
                        listener.onCameraStartError(this, "Camera binding cancelled: stop requested (after provider)");
                    }
                    return;
                }
                setupPreviewView();
                bindCameraUseCases();
            } catch (Exception e) {
                // Restore webView background on error
                restoreWebViewBackground();
                if (listener != null) {
                    listener.onCameraStartError(this, "Error initializing camera: " + e.getMessage());
                }
            }
        }, mainExecutor);
    }

    private void setupPreviewView() {
        if (previewView != null) {
            removePreviewView();
        }
        // Create a container to hold both the preview and grid overlay
        previewContainer = new FrameLayout(context);
        if (sessionConfig != null && sessionConfig.isToBack()) {
            previewContainer.setBackgroundColor(Color.TRANSPARENT);
        }
        // Ensure container can receive touch events
        previewContainer.setClickable(true);
        previewContainer.setFocusable(true);

        // Disable any potential drawing artifacts that might cause 1px offset
        boolean toBack = sessionConfig != null && sessionConfig.isToBack();
        if (ToBackCompositorHelper.shouldUseHardwareLayerOnPreviewContainer(toBack)) {
            previewContainer.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        } else {
            previewContainer.setLayerType(View.LAYER_TYPE_NONE, null);
        }

        // Ensure no clip bounds that might cause visual offset
        previewContainer.setClipChildren(false);
        previewContainer.setClipToPadding(false);

        // Create and setup the preview view
        previewView = new PreviewView(context);
        if (sessionConfig != null && sessionConfig.isToBack()) {
            previewView.setBackgroundColor(Color.TRANSPARENT);
        }
        PreviewView.ImplementationMode implementationMode = choosePreviewImplementationMode();
        previewView.setImplementationMode(implementationMode);
        // Set scale type based on aspectMode: 'contain' uses FIT, 'cover' uses FILL
        String aspectMode = sessionConfig != null ? sessionConfig.getAspectMode() : "contain";
        previewView.setScaleType("cover".equals(aspectMode) ? PreviewView.ScaleType.FILL_CENTER : PreviewView.ScaleType.FIT_CENTER);
        // Also make preview view touchable as backup
        previewView.setClickable(true);
        previewView.setFocusable(true);

        // Intentionally no native gesture handling (tap-to-focus, pinch-to-zoom)
        // Focus and zoom are controlled exclusively via JS API calls for parity with iOS.

        previewContainer.addView(
            previewView,
            new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        );

        previewView.getPreviewStreamState().observe(this, (streamState) -> {
            if (sessionConfig != null && sessionConfig.isToBack() && streamState == PreviewView.StreamState.STREAMING) {
                notifyCameraStartedIfNeeded("streaming");
            }
        });

        // Create and setup the grid overlay
        gridOverlayView = new GridOverlayView(context);
        // Make grid overlay not intercept touch events
        gridOverlayView.setClickable(false);
        gridOverlayView.setFocusable(false);
        previewContainer.addView(
            gridOverlayView,
            new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        );
        // Set grid mode after adding to container to ensure proper layout
        gridOverlayView.post(() -> {
            String currentGridMode = sessionConfig.getGridMode();
            Log.d(TAG, "setupPreviewView: Setting grid mode to: " + currentGridMode);
            gridOverlayView.setGridMode(currentGridMode);
        });

        // Add a layout listener to update grid bounds when preview view changes size
        previewView.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
            if (left != oldLeft || top != oldTop || right != oldRight || bottom != oldBottom) {
                Log.d(TAG, "PreviewView layout changed, updating grid bounds");
                updateGridOverlayBounds();
                if (
                    isRunning &&
                    viewportCropEnabled &&
                    viewportBoundSize != null &&
                    (v.getWidth() != viewportBoundSize.getWidth() || v.getHeight() != viewportBoundSize.getHeight())
                ) {
                    pendingViewportRebind = true;
                    if (!shouldDeferViewportRebind()) {
                        pendingViewportRebind = false;
                        bindCameraUseCases();
                    }
                }
            }
        });

        ViewGroup parent = (ViewGroup) webView.getParent();
        if (parent != null) {
            FrameLayout.LayoutParams layoutParams = calculatePreviewLayoutParams();
            parent.addView(previewContainer, layoutParams);
            if (sessionConfig.isToBack()) {
                webView.bringToFront();
                parent.requestTransparentRegion(webView);
                webView.post(() -> {
                    webView.bringToFront();
                    ViewGroup currentParent = (ViewGroup) webView.getParent();
                    if (currentParent != null) {
                        currentParent.requestTransparentRegion(webView);
                    }
                });
            }

            // Log the actual position after layout
            previewContainer.post(() -> {
                Log.d(TAG, "========================");
                Log.d(TAG, "ACTUAL CAMERA VIEW POSITION (after layout):");
                Log.d(
                    TAG,
                    "Container position - Left: " +
                        previewContainer.getLeft() +
                        ", Top: " +
                        previewContainer.getTop() +
                        ", Right: " +
                        previewContainer.getRight() +
                        ", Bottom: " +
                        previewContainer.getBottom()
                );
                Log.d(TAG, "Container size - Width: " + previewContainer.getWidth() + ", Height: " + previewContainer.getHeight());

                // Get parent info
                ViewGroup containerParent = (ViewGroup) previewContainer.getParent();
                if (containerParent != null) {
                    Log.d(TAG, "Parent class: " + containerParent.getClass().getSimpleName());
                    Log.d(TAG, "Parent size - Width: " + containerParent.getWidth() + ", Height: " + containerParent.getHeight());
                }
                Log.d(TAG, "========================");
            });
        }
    }

    private PreviewView.ImplementationMode choosePreviewImplementationMode() {
        return PreviewView.ImplementationMode.COMPATIBLE;
    }

    /**
     * Compute layout parameters for the camera preview container based on the current session configuration,
     * device screen size, WebView/parent geometry, and optional aspect-ratio centering.
     *
     * The returned FrameLayout.LayoutParams contains width, height, leftMargin (x) and topMargin (y)
     * for placing the preview. When an aspect ratio is specified and sessionConfig is in centered mode,
     * the preview size is scaled to the largest area that fits the aspect ratio within the screen and
     * any axis with a coordinate equal to -1 is auto-centered for that axis; axes explicitly provided
     * in sessionConfig are preserved. Coordinates supplied by sessionConfig are assumed to already
     * include WebView insets.
     *
     * @return a FrameLayout.LayoutParams configured with the computed preview width, height, leftMargin and topMargin
     */
    private FrameLayout.LayoutParams calculatePreviewLayoutParams() {
        // sessionConfig already contains pixel-converted coordinates with webview offsets applied
        int x = sessionConfig.getX();
        int y = sessionConfig.getY();
        int width = sessionConfig.getWidth();
        int height = sessionConfig.getHeight();
        String aspectRatio = sessionConfig.getAspectRatio();

        // Get comprehensive display information
        int screenWidthPx, screenHeightPx;
        float density;

        // Get density using DisplayMetrics (available on all API levels)
        WindowManager windowManager = (WindowManager) this.context.getSystemService(Context.WINDOW_SERVICE);
        DisplayMetrics displayMetrics = new DisplayMetrics();
        windowManager.getDefaultDisplay().getMetrics(displayMetrics);
        density = displayMetrics.density;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // API 30+ (Android 11+) - use WindowMetrics for screen dimensions
            WindowMetrics metrics = windowManager.getCurrentWindowMetrics();
            Rect bounds = metrics.getBounds();
            screenWidthPx = bounds.width();
            screenHeightPx = bounds.height();
        } else {
            // API < 30 - use legacy DisplayMetrics for screen dimensions
            screenWidthPx = displayMetrics.widthPixels;
            screenHeightPx = displayMetrics.heightPixels;
        }

        int screenWidthDp = (int) (screenWidthPx / density);
        int screenHeightDp = (int) (screenHeightPx / density);

        // Get WebView dimensions
        int webViewWidth = webView != null ? webView.getWidth() : 0;
        int webViewHeight = webView != null ? webView.getHeight() : 0;

        // Get parent dimensions
        assert webView != null;
        ViewGroup parent = (ViewGroup) webView.getParent();
        int parentWidth = parent != null ? parent.getWidth() : 0;
        int parentHeight = parent != null ? parent.getHeight() : 0;

        Log.d(TAG, "======================== CALCULATE PREVIEW LAYOUT PARAMS ========================");
        Log.d(
            TAG,
            "Screen dimensions - Pixels: " +
                screenWidthPx +
                "x" +
                screenHeightPx +
                ", DP: " +
                screenWidthDp +
                "x" +
                screenHeightDp +
                ", Density: " +
                density
        );
        Log.d(TAG, "WebView dimensions: " + webViewWidth + "x" + webViewHeight);
        Log.d(TAG, "Parent dimensions: " + parentWidth + "x" + parentHeight);
        Log.d(
            TAG,
            "SessionConfig values - x:" +
                x +
                " y:" +
                y +
                " width:" +
                width +
                " height:" +
                height +
                " aspectRatio:" +
                aspectRatio +
                " isCentered:" +
                sessionConfig.isCentered()
        );

        // Apply aspect ratio if specified
        if (aspectRatio != null && !aspectRatio.isEmpty() && sessionConfig.isCentered()) {
            String[] ratios = aspectRatio.split(":");
            if (ratios.length == 2) {
                try {
                    // Match iOS logic exactly
                    double ratioWidth = Double.parseDouble(ratios[0]);
                    double ratioHeight = Double.parseDouble(ratios[1]);
                    boolean isPortrait = context.getResources().getConfiguration().orientation == Configuration.ORIENTATION_PORTRAIT;

                    Log.d(
                        TAG,
                        "Aspect ratio parsing - Original: " + aspectRatio + " (width=" + ratioWidth + ", height=" + ratioHeight + ")"
                    );
                    Log.d(TAG, "Device orientation: " + (isPortrait ? "PORTRAIT" : "LANDSCAPE"));

                    // iOS: let ratio = !isPortrait ? ratioParts[0] / ratioParts[1] : ratioParts[1] / ratioParts[0]
                    double ratio = !isPortrait ? ratioWidth / ratioHeight : ratioHeight / ratioWidth;

                    Log.d(TAG, "Computed ratio: " + ratio + " (iOS formula: " + (!isPortrait ? "width/height" : "height/width") + ")");

                    // For centered mode with aspect ratio, calculate maximum size that fits

                    Log.d(TAG, "Available space for preview: " + screenWidthPx + "x" + screenHeightPx);

                    // Calculate maximum size that fits the aspect ratio in available space
                    double maxWidthByHeight = screenHeightPx * ratio;
                    double maxHeightByWidth = screenWidthPx / ratio;

                    Log.d(
                        TAG,
                        "Aspect ratio calculations - maxWidthByHeight: " + maxWidthByHeight + ", maxHeightByWidth: " + maxHeightByWidth
                    );

                    if (maxWidthByHeight <= screenWidthPx) {
                        // Height is the limiting factor
                        width = (int) maxWidthByHeight;
                        height = screenHeightPx;
                        Log.d(TAG, "Height-limited sizing: " + width + "x" + height);
                    } else {
                        // Width is the limiting factor
                        width = screenWidthPx;
                        height = (int) maxHeightByWidth;
                        Log.d(TAG, "Width-limited sizing: " + width + "x" + height);
                    }

                    // Center the preview only overwrite what was not explicitly set
                    if (sessionConfig.getX() == -1) {
                        x = (screenWidthPx - width) / 2;
                    }
                    if (sessionConfig.getY() == -1) {
                        y = (screenHeightPx - height) / 2;
                    }

                    Log.d(TAG, "Auto-centered position: x=" + x + ", y=" + y);
                } catch (NumberFormatException e) {
                    Log.e(TAG, "Invalid aspect ratio format: " + aspectRatio, e);
                }
            }
        }

        FrameLayout.LayoutParams layoutParams = new FrameLayout.LayoutParams(width, height);

        // The X and Y positions passed from CameraPreview already include webView insets
        // when edge-to-edge is active, so we don't need to add them again here
        layoutParams.leftMargin = x;
        layoutParams.topMargin = y;

        Log.d(
            TAG,
            "Final layout params - Margins: left=" +
                layoutParams.leftMargin +
                ", top=" +
                layoutParams.topMargin +
                ", Size: " +
                width +
                "x" +
                height
        );
        Log.d(TAG, "================================================================================");

        return layoutParams;
    }

    private void removePreviewView() {
        if (previewContainer != null) {
            ViewGroup parent = (ViewGroup) previewContainer.getParent();
            if (parent != null) {
                parent.removeView(previewContainer);
            }
            previewContainer = null;
        }
        clearViewportRebindListener();
        if (previewView != null) {
            previewView = null;
        }
        if (gridOverlayView != null) {
            gridOverlayView = null;
        }
        if (focusIndicatorView != null) {
            focusIndicatorView = null;
        }
        if (sessionConfig == null || !sessionConfig.isToBack()) {
            webView.setBackgroundColor(originalWebViewBackground);
        }
    }

    @OptIn(markerClass = ExperimentalCamera2Interop.class)
    private void bindCameraUseCases() {
        if (cameraProvider == null) return;
        mainExecutor.execute(() -> {
            // Stop can run after enqueue. The initial bind also runs before isRunning becomes true.
            if (isStopping() || lifecycleRegistry.getCurrentState() == Lifecycle.State.DESTROYED) {
                return;
            }
            boolean acquiredRebindGuard = false;
            try {
                if (previewView != null && (previewView.getWidth() <= 0 || previewView.getHeight() <= 0) && !isRunning) {
                    pendingViewportRebind = true;
                    scheduleViewportRebindWhenLayoutReady();
                    return;
                }

                // Keep the bound use cases intact until all photo, sample and recording requests finish.
                synchronized (captureLock) {
                    if (shouldDeferViewportRebind()) {
                        pendingViewportRebind = true;
                        videoCaptureBindDeferred = true;
                        return;
                    }
                    viewportRebindInFlight = true;
                    acquiredRebindGuard = true;
                }

                Log.d(
                    TAG,
                    "Building camera selector with deviceId: " +
                        sessionConfig.getDeviceId() +
                        " and position: " +
                        sessionConfig.getPosition()
                );
                CameraBindingPlan bindingPlan = buildCameraBindingPlan(sessionConfig);
                currentCameraSelector = bindingPlan.selector;

                ResolutionSelector previewResolutionSelector = buildPreviewResolutionSelector();
                ResolutionSelector imageCaptureResolutionSelector = buildImageCaptureResolutionSelector();

                int rotation =
                    previewView != null && previewView.getDisplay() != null
                        ? previewView.getDisplay().getRotation()
                        : android.view.Surface.ROTATION_0;

                Preview.Builder previewBuilder = new Preview.Builder()
                    .setResolutionSelector(previewResolutionSelector)
                    .setTargetRotation(rotation);
                previewBuilder = applyTargetFpsToPreviewBuilder(previewBuilder);
                Preview preview = previewBuilder.build();
                // Keep reference to preview use case for later re-binding (e.g., when enabling video)
                imageCapture = new ImageCapture.Builder()
                    .setResolutionSelector(imageCaptureResolutionSelector)
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .setFlashMode(currentFlashMode)
                    .setJpegQuality(CaptureResolutionSupport.DEFAULT_IMAGE_CAPTURE_JPEG_QUALITY)
                    .setTargetRotation(rotation)
                    .build();
                sampleImageCapture = imageCapture;
                barcodeAnalysis = null;

                boolean barcodeScannerReady = barcodeScanner != null && cameraExecutor != null;
                if (
                    BindDecisions.needsBarcodeAnalysis(
                        sessionConfig.isVideoModeEnabled(),
                        sessionConfig.isBarcodeScannerEnabled(),
                        isBarcodeScannerActive,
                        barcodeScannerReady
                    )
                ) {
                    barcodeAnalysis = createBarcodeAnalysisUseCase();
                    if (isBarcodeScannerActive && barcodeScannerReady) {
                        barcodeAnalysis.setAnalyzer(cameraExecutor, this::analyzeBarcodeImage);
                    }
                }

                // Only setup VideoCapture if enableVideoMode is true
                if (sessionConfig.isVideoModeEnabled()) {
                    QualitySelector qualitySelector;

                    // Get quality from sessionConfig default to high if null
                    String videoQuality = sessionConfig.getVideoQuality() != null ? sessionConfig.getVideoQuality() : "high";

                    switch (videoQuality.toLowerCase(Locale.US)) {
                        case "2160p":
                            qualitySelector = QualitySelector.fromOrderedList(
                                Arrays.asList(Quality.UHD, Quality.FHD, Quality.HD, Quality.SD),
                                FallbackStrategy.lowerQualityOrHigherThan(Quality.UHD)
                            );
                            break;
                        case "1080p":
                            qualitySelector = QualitySelector.fromOrderedList(
                                Arrays.asList(Quality.FHD, Quality.HD, Quality.SD),
                                FallbackStrategy.higherQualityOrLowerThan(Quality.FHD)
                            );
                            break;
                        case "720p":
                        case "medium":
                            qualitySelector = QualitySelector.fromOrderedList(
                                Arrays.asList(Quality.HD, Quality.SD),
                                FallbackStrategy.lowerQualityOrHigherThan(Quality.HD)
                            );
                            break;
                        case "480p":
                        case "low":
                            qualitySelector = QualitySelector.fromOrderedList(
                                Arrays.asList(Quality.SD, Quality.LOWEST),
                                FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)
                            );
                            break;
                        case "high":
                        case "4:3":
                        default:
                            qualitySelector = QualitySelector.fromOrderedList(
                                Arrays.asList(Quality.FHD, Quality.HD, Quality.SD),
                                FallbackStrategy.higherQualityOrLowerThan(Quality.FHD)
                            );
                            break;
                    }

                    videoQualitySelector = qualitySelector;
                    Integer recorderAspectRatio = SessionAspectRatio.recorderRatio(
                        sessionConfig.getAspectRatio(),
                        sessionConfig.isRecorderAspectRatioExplicit()
                    );
                    videoCapture = buildVideoCapture(qualitySelector, recorderAspectRatio);
                    recorderAspectRatioForced = recorderAspectRatio != null;
                }

                Integer exposureCompensationIndexToRestore = null;
                if (camera != null) {
                    try {
                        exposureCompensationIndexToRestore = camera.getCameraInfo().getExposureState().getExposureCompensationIndex();
                    } catch (Exception e) {
                        Log.w(TAG, "bindCameraUseCases: Failed to read exposure compensation before rebind", e);
                    }
                }

                // Unbind any existing use cases and bind new ones
                cameraProvider.unbindAll();

                // Re-set the surface provider after unbinding to ensure the preview
                // is connected and video frames are captured correctly
                preview.setSurfaceProvider(previewView.getSurfaceProvider());

                try {
                    bindConfiguredUseCasesWithRecorderFallback(bindingPlan, preview);
                } catch (Exception initialBindError) {
                    if (!bindingPlan.usesPhysicalSelection) {
                        throw initialBindError;
                    }

                    Log.w(
                        TAG,
                        "bindCameraUseCases: Physical camera binding failed for " +
                            bindingPlan.physicalCameraId +
                            ", falling back to logical camera behavior",
                        initialBindError
                    );

                    bindingPlan = buildLogicalFallbackPlan(sessionConfig, bindingPlan);
                    currentCameraSelector = bindingPlan.selector;
                    cameraProvider.unbindAll();
                    restoreExplicitRecorderAspectRatio();
                    bindConfiguredUseCasesWithRecorderFallback(bindingPlan, preview);
                }
                videoCaptureBindDeferred = false;

                restoreCameraControlStateAfterRebind(exposureCompensationIndexToRestore);

                // Log details about the active camera
                Log.d(TAG, "Use cases bound. Inspecting active camera and use cases.");
                CameraInfo cameraInfo = camera.getCameraInfo();
                Log.d(TAG, "Bound Camera ID: " + currentLogicalDeviceId);
                if (currentPhysicalDeviceId != null) {
                    Log.d(TAG, "Bound Physical Camera ID: " + currentPhysicalDeviceId);
                }

                // Log zoom state
                ZoomState zoomState = cameraInfo.getZoomState().getValue();
                if (zoomState != null) {
                    Log.d(
                        TAG,
                        "Active Zoom State: " +
                            "min=" +
                            zoomState.getMinZoomRatio() +
                            ", " +
                            "max=" +
                            zoomState.getMaxZoomRatio() +
                            ", " +
                            "current=" +
                            zoomState.getZoomRatio()
                    );
                }

                // Log physical cameras of the active camera
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    Set<CameraInfo> physicalCameras = cameraInfo.getPhysicalCameraInfos();
                    Log.d(TAG, "Active camera has " + physicalCameras.size() + " physical cameras.");
                    for (CameraInfo physical : physicalCameras) {
                        Log.d(TAG, "  - Physical camera ID: " + Camera2CameraInfo.from(physical).getCameraId());
                    }
                }

                // Log resolution info
                ResolutionInfo previewResolution = preview.getResolutionInfo();
                if (previewResolution != null) {
                    currentPreviewResolution = previewResolution.getResolution();
                    Log.d(TAG, "Preview resolution: " + currentPreviewResolution);

                    // Log the actual aspect ratio of the selected resolution
                    if (currentPreviewResolution != null) {
                        double actualRatio = (double) currentPreviewResolution.getWidth() / (double) currentPreviewResolution.getHeight();
                        Log.d(
                            TAG,
                            "Actual preview aspect ratio: " +
                                actualRatio +
                                " (width=" +
                                currentPreviewResolution.getWidth() +
                                ", height=" +
                                currentPreviewResolution.getHeight() +
                                ")"
                        );

                        // Compare with requested ratio
                        if ("4:3".equals(sessionConfig.getAspectRatio())) {
                            double expectedRatio = 4.0 / 3.0;
                            double difference = Math.abs(actualRatio - expectedRatio);
                            Log.d(
                                TAG,
                                "4:3 ratio check - Expected: " + expectedRatio + ", Actual: " + actualRatio + ", Difference: " + difference
                            );
                        } else if ("16:9".equals(sessionConfig.getAspectRatio())) {
                            double expectedRatio = 16.0 / 9.0;
                            double difference = Math.abs(actualRatio - expectedRatio);
                            Log.d(
                                TAG,
                                "16:9 ratio check - Expected: " + expectedRatio + ", Actual: " + actualRatio + ", Difference: " + difference
                            );
                        }
                    }
                }
                ResolutionInfo imageCaptureResolution = imageCapture.getResolutionInfo();
                if (imageCaptureResolution != null) {
                    Log.d(TAG, "Image capture resolution: " + imageCaptureResolution.getResolution());
                }

                // Update scale type based on aspectMode
                String aspectMode = sessionConfig != null ? sessionConfig.getAspectMode() : "contain";
                previewView.setScaleType("cover".equals(aspectMode) ? PreviewView.ScaleType.FILL_CENTER : PreviewView.ScaleType.FIT_CENTER);

                // Set initial zoom if specified, prioritizing targetZoom over default zoomFactor
                float initialZoom =
                    !bindingPlan.usesPhysicalSelection && bindingPlan.fallbackZoom != 1.0f && sessionConfig.getTargetZoom() == 1.0f
                        ? bindingPlan.fallbackZoom
                        : sessionConfig.getTargetZoom() != 1.0f
                          ? sessionConfig.getTargetZoom()
                          : sessionConfig.getZoomFactor();
                if (initialZoom != 1.0f) {
                    Log.d(TAG, "Applying initial zoom of " + initialZoom);

                    // Validate zoom is within bounds
                    if (zoomState != null) {
                        float minZoom = zoomState.getMinZoomRatio();
                        float maxZoom = zoomState.getMaxZoomRatio();

                        if (initialZoom < minZoom || initialZoom > maxZoom) {
                            if (listener != null) {
                                listener.onCameraStartError(
                                    this,
                                    "Initial zoom level " +
                                        initialZoom +
                                        " is not available. " +
                                        "Valid range is " +
                                        minZoom +
                                        " to " +
                                        maxZoom
                                );
                                return;
                            }
                        }
                    }

                    setZoom(initialZoom);
                }

                isRunning = true;
                completePendingFrameRateBindSuccess();
                Log.d(TAG, "bindCameraUseCases: Camera bound successfully");
                if (listener != null) {
                    if (sessionConfig != null && sessionConfig.isToBack()) {
                        PreviewView.StreamState streamState = previewView != null ? previewView.getPreviewStreamState().getValue() : null;
                        if (streamState == PreviewView.StreamState.STREAMING) {
                            notifyCameraStartedIfNeeded("already-streaming");
                        } else if (previewContainer != null) {
                            previewContainer.postDelayed(() -> {
                                PreviewView.StreamState latestState =
                                    previewView != null ? previewView.getPreviewStreamState().getValue() : null;
                                if (latestState == PreviewView.StreamState.STREAMING) {
                                    notifyCameraStartedIfNeeded("watchdog-streaming");
                                }
                            }, 300);
                            previewContainer.postDelayed(() -> {
                                PreviewView.StreamState latestState =
                                    previewView != null ? previewView.getPreviewStreamState().getValue() : null;
                                if (!cameraStartedCallbackSent && latestState == PreviewView.StreamState.STREAMING) {
                                    notifyCameraStartedIfNeeded("fallback-streaming");
                                }
                            }, 1500);
                        }
                    } else {
                        notifyCameraStartedIfNeeded("bound");
                    }
                }
            } catch (Exception e) {
                // Restore webView background on error
                restoreWebViewBackground();
                completePendingFrameRateBindError("Error binding camera: " + e.getMessage());
                if (listener != null) listener.onCameraStartError(this, "Error binding camera: " + e.getMessage());
            } finally {
                if (acquiredRebindGuard) {
                    synchronized (captureLock) {
                        viewportRebindInFlight = false;
                    }
                    maybePerformPendingViewportRebind();
                }
            }
        });
    }

    private void notifyCameraStartedIfNeeded(String reason) {
        if (cameraStartedCallbackSent || listener == null || previewContainer == null) {
            return;
        }
        cameraStartedCallbackSent = true;
        previewContainer.post(() -> {
            if (listener == null || previewContainer == null) {
                return;
            }

            int actualWidth = getPreviewWidth();
            int actualHeight = getPreviewHeight();
            int actualX = getPreviewX();
            int actualY = getPreviewY();

            Log.d(
                TAG,
                "onCameraStarted callback - actualX=" +
                    actualX +
                    ", actualY=" +
                    actualY +
                    ", actualWidth=" +
                    actualWidth +
                    ", actualHeight=" +
                    actualHeight
            );

            updateGridOverlayBounds();
            listener.onCameraStarted(actualWidth, actualHeight, actualX, actualY);
        });
    }

    @OptIn(markerClass = ExperimentalCamera2Interop.class)
    private CameraSelector buildCameraSelector() {
        return buildCameraBindingPlan(sessionConfig).selector;
    }

    @OptIn(markerClass = ExperimentalCamera2Interop.class)
    private CameraBindingPlan buildCameraBindingPlan(CameraSessionConfiguration config) {
        final String deviceId = config.getDeviceId();
        final String position = config.getPosition();

        if (deviceId != null && !deviceId.isEmpty()) {
            CameraInfo directCameraInfo = findAvailableCameraInfoById(deviceId);
            if (directCameraInfo != null) {
                CameraSelector.Builder directBuilder = new CameraSelector.Builder();
                directBuilder.addCameraFilter((cameraInfos) -> {
                    for (CameraInfo cameraInfo : cameraInfos) {
                        if (deviceId.equals(Camera2CameraInfo.from(cameraInfo).getCameraId())) {
                            return Collections.singletonList(cameraInfo);
                        }
                    }
                    return Collections.emptyList();
                });

                return new CameraBindingPlan(directBuilder.build(), deviceId, deviceId, null, 1.0f, false);
            }

            CameraBindingPlan logicalFallbackPlan = buildLogicalFallbackPlanForDeviceId(deviceId);
            if (config.isPhysicalDeviceSelectionEnabled()) {
                PhysicalCameraBindingTarget physicalTarget = findPhysicalCameraBindingTarget(deviceId);
                if (physicalTarget != null) {
                    CameraSelector.Builder physicalBuilder = new CameraSelector.Builder()
                        .requireLensFacing(physicalTarget.requiredFacing)
                        .setPhysicalCameraId(deviceId)
                        .addCameraFilter((cameraInfos) -> {
                            for (CameraInfo cameraInfo : cameraInfos) {
                                if (physicalTarget.logicalCameraId.equals(Camera2CameraInfo.from(cameraInfo).getCameraId())) {
                                    return Collections.singletonList(cameraInfo);
                                }
                            }
                            return Collections.emptyList();
                        });

                    return new CameraBindingPlan(
                        physicalBuilder.build(),
                        deviceId,
                        physicalTarget.logicalCameraId,
                        deviceId,
                        logicalFallbackPlan != null ? logicalFallbackPlan.fallbackZoom : getFallbackZoomForDeviceId(deviceId),
                        true
                    );
                }
            }

            if (logicalFallbackPlan != null) {
                return logicalFallbackPlan;
            }

            throw invalidDeviceId(deviceId);
        }

        return buildPositionPlan(position);
    }

    private CameraBindingPlan buildLogicalFallbackPlan(CameraSessionConfiguration config, CameraBindingPlan failedPhysicalPlan) {
        String fallbackPosition = config.getPosition();

        if (failedPhysicalPlan.logicalCameraId != null) {
            CameraInfo logicalCameraInfo = findAvailableCameraInfoById(failedPhysicalPlan.logicalCameraId);
            if (logicalCameraInfo != null) {
                fallbackPosition = isBackCamera(logicalCameraInfo) ? "rear" : "front";
            }
        }

        CameraBindingPlan positionPlan = buildPositionPlan(fallbackPosition);
        return new CameraBindingPlan(
            positionPlan.selector,
            failedPhysicalPlan.reportedDeviceId,
            positionPlan.logicalCameraId,
            null,
            failedPhysicalPlan.fallbackZoom,
            false
        );
    }

    private CameraBindingPlan buildLogicalFallbackPlanForDeviceId(String deviceId) {
        String fallbackPosition = resolveFallbackPositionForDeviceId(deviceId);
        if (fallbackPosition == null) {
            return null;
        }

        CameraBindingPlan positionPlan = buildPositionPlan(fallbackPosition);
        return new CameraBindingPlan(
            positionPlan.selector,
            deviceId,
            positionPlan.logicalCameraId,
            null,
            getFallbackZoomForDeviceId(deviceId),
            false
        );
    }

    private CameraBindingPlan buildPositionPlan(String position) {
        int requiredFacing = "front".equals(position) ? CameraSelector.LENS_FACING_FRONT : CameraSelector.LENS_FACING_BACK;
        CameraSelector selector = new CameraSelector.Builder().requireLensFacing(requiredFacing).build();
        return new CameraBindingPlan(selector, null, null, null, 1.0f, false);
    }

    private IllegalArgumentException invalidDeviceId(String deviceId) {
        return new IllegalArgumentException("Unknown or unsupported deviceId: " + deviceId);
    }

    private CameraInfo findAvailableCameraInfoById(String deviceId) {
        if (cameraProvider == null || deviceId == null || deviceId.isEmpty()) {
            return null;
        }

        for (CameraInfo cameraInfo : cameraProvider.getAvailableCameraInfos()) {
            if (deviceId.equals(Camera2CameraInfo.from(cameraInfo).getCameraId())) {
                return cameraInfo;
            }
        }

        return null;
    }

    @OptIn(markerClass = ExperimentalCamera2Interop.class)
    private PhysicalCameraBindingTarget findPhysicalCameraBindingTarget(String physicalDeviceId) {
        if (
            cameraProvider == null ||
            physicalDeviceId == null ||
            physicalDeviceId.isEmpty() ||
            Build.VERSION.SDK_INT < Build.VERSION_CODES.P
        ) {
            return null;
        }

        CameraManager cameraManager = (CameraManager) context.getSystemService(Context.CAMERA_SERVICE);
        if (cameraManager == null) {
            return null;
        }

        for (CameraInfo cameraInfo : cameraProvider.getAvailableCameraInfos()) {
            String logicalCameraId = Camera2CameraInfo.from(cameraInfo).getCameraId();
            try {
                CameraCharacteristics characteristics = cameraManager.getCameraCharacteristics(logicalCameraId);
                if (characteristics.getPhysicalCameraIds().contains(physicalDeviceId)) {
                    int requiredFacing = isBackCamera(cameraInfo) ? CameraSelector.LENS_FACING_BACK : CameraSelector.LENS_FACING_FRONT;
                    return new PhysicalCameraBindingTarget(cameraInfo, logicalCameraId, requiredFacing);
                }
            } catch (CameraAccessException e) {
                Log.w(TAG, "findPhysicalCameraBindingTarget: Failed to inspect logical camera " + logicalCameraId, e);
            }
        }

        return null;
    }

    private PhysicalDeviceMetadata resolvePhysicalDeviceMetadata(String deviceId) {
        if (deviceId == null || deviceId.isEmpty()) {
            return null;
        }

        CameraManager cameraManager = (CameraManager) context.getSystemService(Context.CAMERA_SERVICE);
        if (cameraManager == null) {
            return null;
        }

        try {
            CameraCharacteristics characteristics = cameraManager.getCameraCharacteristics(deviceId);
            Integer lensFacing = characteristics.get(CameraCharacteristics.LENS_FACING);
            String position = lensFacing != null && lensFacing == CameraCharacteristics.LENS_FACING_FRONT ? "front" : "rear";
            return new PhysicalDeviceMetadata(position, getFallbackZoomForCharacteristics(characteristics));
        } catch (CameraAccessException | IllegalArgumentException e) {
            Log.w(TAG, "resolvePhysicalDeviceMetadata: Failed to inspect camera " + deviceId, e);
            return null;
        }
    }

    private String resolveFallbackPositionForDeviceId(String deviceId) {
        app.capgo.capacitor.camera.preview.model.CameraDevice device = findEnumeratedDeviceById(deviceId);
        if (device != null) {
            return device.getPosition();
        }

        PhysicalDeviceMetadata metadata = resolvePhysicalDeviceMetadata(deviceId);
        return metadata != null ? metadata.position : null;
    }

    private app.capgo.capacitor.camera.preview.model.CameraDevice findEnumeratedDeviceById(String deviceId) {
        if (deviceId == null || deviceId.isEmpty()) {
            return null;
        }

        app.capgo.capacitor.camera.preview.model.CameraDevice cachedDevice = enumeratedDeviceCache.get(deviceId);
        if (cachedDevice != null) {
            return cachedDevice;
        }

        requestEnumeratedDeviceCacheRefresh();
        return null;
    }

    private float getFallbackZoomForDeviceId(String deviceId) {
        app.capgo.capacitor.camera.preview.model.CameraDevice device = findEnumeratedDeviceById(deviceId);
        if (device != null) {
            for (LensInfo lens : device.getLenses()) {
                if ("ultraWide".equals(lens.getDeviceType())) {
                    return 0.5f;
                }
                if ("telephoto".equals(lens.getDeviceType())) {
                    return 2.0f;
                }
            }
        }

        PhysicalDeviceMetadata metadata = resolvePhysicalDeviceMetadata(deviceId);
        if (metadata != null) {
            return metadata.fallbackZoom;
        }

        return 1.0f;
    }

    private float getFallbackZoomForCharacteristics(CameraCharacteristics characteristics) {
        float[] focalLengths = characteristics.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS);
        android.util.SizeF sensorSize = characteristics.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE);

        if (focalLengths != null && focalLengths.length > 0) {
            float focalLength = focalLengths[0];
            if (sensorSize != null && sensorSize.getWidth() > 0) {
                double fov = 2 * Math.toDegrees(Math.atan(sensorSize.getWidth() / (2 * focalLength)));
                if (fov > 90) {
                    return 0.5f;
                }
                if (fov < 40) {
                    return 2.0f;
                }
            } else {
                if (focalLength < 3.0f) {
                    return 0.5f;
                }
                if (focalLength > 5.0f) {
                    return 2.0f;
                }
            }
        }

        return 1.0f;
    }

    private ResolutionSelector buildPreviewResolutionSelector() {
        ResolutionSelector.Builder resolutionSelectorBuilder = new ResolutionSelector.Builder().setResolutionStrategy(
            ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY
        );
        applySessionAspectRatioStrategy(resolutionSelectorBuilder);
        return resolutionSelectorBuilder.build();
    }

    private ResolutionSelector buildImageCaptureResolutionSelector() {
        ResolutionSelector.Builder resolutionSelectorBuilder = new ResolutionSelector.Builder();
        if (sessionConfig == null || !sessionConfig.hasCaptureResolution()) {
            resolutionSelectorBuilder.setResolutionStrategy(ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY);
            applySessionAspectRatioStrategy(resolutionSelectorBuilder);
            return resolutionSelectorBuilder.build();
        }

        int configuredWidth = sessionConfig.getCaptureResolutionWidth();
        int configuredHeight = sessionConfig.getCaptureResolutionHeight();
        Size targetResolution = CaptureResolutionSupport.normalizedCaptureTargetResolution(configuredWidth, configuredHeight);
        int maxCaptureLongEdge = Math.max(configuredWidth, configuredHeight);
        resolutionSelectorBuilder.setResolutionFilter((supportedSizes, rotationDegrees) ->
            CaptureResolutionSupport.filterCaptureResolutionCandidates(supportedSizes, maxCaptureLongEdge)
        );
        resolutionSelectorBuilder.setResolutionStrategy(
            new ResolutionStrategy(targetResolution, ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER)
        );
        applySessionAspectRatioStrategy(resolutionSelectorBuilder);
        return resolutionSelectorBuilder.build();
    }

    private void applySessionAspectRatioStrategy(ResolutionSelector.Builder resolutionSelectorBuilder) {
        if (sessionConfig == null || sessionConfig.getAspectRatio() == null) {
            return;
        }

        int aspectRatio;
        if ("16:9".equals(sessionConfig.getAspectRatio())) {
            aspectRatio = AspectRatio.RATIO_16_9;
        } else {
            aspectRatio = AspectRatio.RATIO_4_3;
        }
        resolutionSelectorBuilder.setAspectRatioStrategy(new AspectRatioStrategy(aspectRatio, AspectRatioStrategy.FALLBACK_RULE_AUTO));
    }

    private ViewPort buildViewPort(int rotation) {
        if (previewView == null || previewView.getWidth() <= 0 || previewView.getHeight() <= 0) {
            return null;
        }
        ViewPort viewPort = previewView.getViewPort(rotation);
        if (viewPort != null) {
            viewportBoundSize = new Size(previewView.getWidth(), previewView.getHeight());
        }
        return viewPort;
    }

    private boolean isViewportCropCurrent() {
        return (
            viewportCropEnabled &&
            viewportBoundSize != null &&
            previewView != null &&
            previewView.getWidth() == viewportBoundSize.getWidth() &&
            previewView.getHeight() == viewportBoundSize.getHeight()
        );
    }

    private boolean shouldDeferViewportRebind() {
        return isCapturingPhoto || pendingSampleCaptures > 0 || currentRecording != null;
    }

    private void clearViewportRebindListener() {
        if (previewView != null && viewportRebindListener != null) {
            previewView.removeOnLayoutChangeListener(viewportRebindListener);
            viewportRebindListener = null;
        }
    }

    private void maybePerformPendingViewportRebind() {
        mainExecutor.execute(() -> {
            if (!pendingViewportRebind || !isRunning || stopRequested || shouldDeferViewportRebind()) {
                return;
            }
            pendingViewportRebind = false;
            bindCameraUseCases();
        });
    }

    private void scheduleViewportRebindWhenLayoutReady() {
        if (previewView == null || !pendingViewportRebind || viewportRebindListener != null) {
            return;
        }

        viewportRebindListener = new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(
                View v,
                int left,
                int top,
                int right,
                int bottom,
                int oldLeft,
                int oldTop,
                int oldRight,
                int oldBottom
            ) {
                if (!pendingViewportRebind || previewView == null || stopRequested) {
                    v.removeOnLayoutChangeListener(this);
                    viewportRebindListener = null;
                    return;
                }
                if (previewView.getWidth() > 0 && previewView.getHeight() > 0) {
                    v.removeOnLayoutChangeListener(this);
                    viewportRebindListener = null;
                    if (shouldDeferViewportRebind()) {
                        Log.d(
                            TAG,
                            "scheduleViewportRebindWhenLayoutReady: Layout ready but deferring ViewPort rebind (capture/recording active)"
                        );
                        return;
                    }
                    Log.d(TAG, "scheduleViewportRebindWhenLayoutReady: PreviewView layout ready, rebinding with ViewPort");
                    bindCameraUseCases();
                }
            }
        };
        previewView.addOnLayoutChangeListener(viewportRebindListener);
    }

    private boolean captureRequiresSoftwareTransform(
        Integer width,
        Integer height,
        boolean embedTimestamp,
        boolean embedLocation,
        boolean mirrorFrontCamera
    ) {
        return CaptureResolutionSupport.captureRequiresSoftwareTransform(
            width,
            height,
            embedTimestamp,
            embedLocation,
            mirrorFrontCamera,
            shouldMirrorFrontCamera(mirrorFrontCamera)
        );
    }

    private VideoCapture<Recorder> buildVideoCapture(QualitySelector qualitySelector, Integer recorderAspectRatio) {
        Recorder.Builder recorderBuilder = new Recorder.Builder().setQualitySelector(qualitySelector);
        if (recorderAspectRatio != null) {
            recorderBuilder.setAspectRatio(recorderAspectRatio);
        }
        String videoCodec = sessionConfig.getVideoCodec() != null ? sessionConfig.getVideoCodec() : "avc1";
        if ("hvc1".equalsIgnoreCase(videoCodec)) {
            recorderBuilder.setVideoCapabilitiesSource(Recorder.VIDEO_CAPABILITIES_SOURCE_CODEC_CAPABILITIES);
        }
        Integer videoBitrate = sessionConfig.getVideoBitrate();
        if (videoBitrate != null && videoBitrate > 0) {
            recorderBuilder.setTargetVideoEncodingBitRate(videoBitrate);
        }
        Recorder recorder = recorderBuilder.build();
        VideoCapture.Builder<Recorder> videoCaptureBuilder = new VideoCapture.Builder<>(recorder);
        videoCaptureBuilder = applyTargetFpsToVideoCaptureBuilder(videoCaptureBuilder);
        videoCaptureBuilder.setVideoStabilizationEnabled(isVideoStabilizationEnabledForSession());
        videoCaptureBuilder.setMirrorMode(
            sessionConfig.isMirrorFrontCamera() ? MirrorMode.MIRROR_MODE_ON_FRONT_ONLY : MirrorMode.MIRROR_MODE_OFF
        );
        return videoCaptureBuilder.build();
    }

    /**
     * Binds the configured use cases, walking the attempts from {@link BindDecisions#bindAttempts}. The recorder was built with a
     * forced session aspect ratio; if binding fails (for example no video size matches that ratio at the selected quality) the
     * shared ViewPort crop is kept first by rebuilding VideoCapture without the ratio and binding again with the ViewPort, and
     * only then is the ViewPort dropped, first with the forced ratio rebuilt and then without it. Trade-off: the unset ratio lets
     * CameraX pick its default (often 16:9) video size.
     */
    private void bindConfiguredUseCasesWithRecorderFallback(CameraBindingPlan bindingPlan, Preview preview) {
        int rotation =
            previewView != null && previewView.getDisplay() != null
                ? previewView.getDisplay().getRotation()
                : android.view.Surface.ROTATION_0;
        ViewPort viewPort = buildViewPort(rotation);
        boolean forcedRecorderRebuildable =
            sessionConfig.isVideoModeEnabled() && videoCapture != null && recorderAspectRatioForced && videoQualitySelector != null;
        List<BindDecisions.BindAttempt> attempts = BindDecisions.bindAttempts(viewPort != null, forcedRecorderRebuildable);
        // Saved before any attempt drops it, so a later forced attempt (forced without ViewPort) can put the ratio back.
        Integer forcedRecorderRatio = forcedRecorderRebuildable
            ? SessionAspectRatio.recorderRatio(sessionConfig.getAspectRatio(), sessionConfig.isRecorderAspectRatioExplicit())
            : null;

        RuntimeException lastError = null;
        for (int i = 0; i < attempts.size(); i++) {
            BindDecisions.BindAttempt attempt = attempts.get(i);
            if (i > 0) {
                Log.w(
                    TAG,
                    "bindConfiguredUseCases: Binding failed; retrying with " + attempt + " (video may use the device default ratio)",
                    lastError
                );
                cameraProvider.unbindAll();
                switch (BindDecisions.recorderChangeFor(attempt, recorderAspectRatioForced)) {
                    case DROP_RATIO:
                        videoCapture = buildVideoCapture(videoQualitySelector, null);
                        recorderAspectRatioForced = false;
                        break;
                    case RESTORE_RATIO:
                        if (forcedRecorderRatio != null) {
                            videoCapture = buildVideoCapture(videoQualitySelector, forcedRecorderRatio);
                            recorderAspectRatioForced = true;
                        }
                        break;
                    default:
                        break;
                }
            }
            try {
                bindUseCaseGroup(bindingPlan, preview, attempt.useViewPort ? viewPort : null, viewPort == null);
                lastError = null;
                break;
            } catch (RuntimeException bindError) {
                lastError = bindError;
            }
        }
        if (lastError != null) {
            throw lastError;
        }
        finishBinding(bindingPlan);
    }

    /**
     * The recorder fallback above drops the forced ratio when the physical lens binding fails.
     * Before the logical camera retry, put the app's explicit ratio back so that retry still
     * records at it (the retry has its own recorder fallback if the ratio does not fit there either).
     */
    private void restoreExplicitRecorderAspectRatio() {
        if (!sessionConfig.isVideoModeEnabled() || videoQualitySelector == null || recorderAspectRatioForced) {
            return;
        }
        Integer explicitRatio = SessionAspectRatio.recorderRatio(
            sessionConfig.getAspectRatio(),
            sessionConfig.isRecorderAspectRatioExplicit()
        );
        if (explicitRatio == null) {
            return;
        }
        videoCapture = buildVideoCapture(videoQualitySelector, explicitRatio);
        recorderAspectRatioForced = true;
    }

    private void bindUseCaseGroup(CameraBindingPlan bindingPlan, Preview preview, ViewPort viewPort, boolean viewPortUnavailable) {
        boolean withVideo = sessionConfig.isVideoModeEnabled() && videoCapture != null;
        if (viewPort != null) {
            UseCaseGroup.Builder groupBuilder = new UseCaseGroup.Builder()
                .setViewPort(viewPort)
                .addUseCase(preview)
                .addUseCase(imageCapture);
            if (withVideo) {
                groupBuilder.addUseCase(videoCapture);
            }
            camera = cameraProvider.bindToLifecycle(this, bindingPlan.selector, groupBuilder.build());
            viewportCropEnabled = true;
            pendingViewportRebind = false;
            Log.d(TAG, "bindConfiguredUseCases: Bound use cases with shared ViewPort");
            return;
        }

        viewportCropEnabled = false;
        viewportBoundSize = null;
        if (viewPortUnavailable) {
            pendingViewportRebind = true;
            scheduleViewportRebindWhenLayoutReady();
            Log.w(TAG, "bindConfiguredUseCases: ViewPort unavailable, falling back to legacy binding without viewport crop");
        } else {
            pendingViewportRebind = false;
        }
        if (withVideo) {
            camera = cameraProvider.bindToLifecycle(this, bindingPlan.selector, preview, imageCapture, videoCapture);
        } else {
            camera = cameraProvider.bindToLifecycle(this, bindingPlan.selector, preview, imageCapture);
        }
    }

    private void finishBinding(CameraBindingPlan bindingPlan) {
        if (barcodeAnalysis != null) {
            bindBarcodeAnalysis(bindingPlan);
        }

        CameraInfo cameraInfo = camera.getCameraInfo();
        currentLogicalDeviceId = Camera2CameraInfo.from(cameraInfo).getCameraId();
        currentPhysicalDeviceId = bindingPlan.physicalCameraId;
        currentDeviceId = currentPhysicalDeviceId != null ? currentPhysicalDeviceId : currentLogicalDeviceId;

        Log.d(
            TAG,
            "bindConfiguredUseCases: Camera successfully bound. activeDeviceId=" +
                currentDeviceId +
                ", logicalCameraId=" +
                currentLogicalDeviceId +
                ", physicalCameraId=" +
                currentPhysicalDeviceId
        );
    }

    /**
     * Binds the barcode analysis next to the already bound use cases. In video mode a combination the device cannot run is
     * reported through the scanner callback and the scanner is marked inactive, the rest of the session stays bound as is.
     */
    private void bindBarcodeAnalysis(CameraBindingPlan bindingPlan) {
        try {
            cameraProvider.bindToLifecycle(this, bindingPlan.selector, barcodeAnalysis);
            Log.d(TAG, "bindBarcodeAnalysis: Barcode analysis bound (videoMode=" + sessionConfig.isVideoModeEnabled() + ")");
        } catch (RuntimeException analysisError) {
            if (!sessionConfig.isVideoModeEnabled()) {
                throw analysisError;
            }
            Log.w(TAG, "bindBarcodeAnalysis: Barcode analysis cannot be bound together with VideoCapture", analysisError);
            boolean wasActive = isBarcodeScannerActive;
            stopBarcodeScannerInternal(true);
            if (wasActive && listener != null) {
                listener.onBarcodeScanError(
                    "Barcode scanning stopped: it cannot run together with video mode on this device (" + analysisError.getMessage() + ")"
                );
            }
        }
    }

    public void startBarcodeScanner(List<String> formats, int detectionIntervalMs, BarcodeScannerStartCallback callback) {
        if (!isRunning || cameraProvider == null || currentCameraSelector == null || cameraExecutor == null) {
            callback.onError("Camera is not running");
            return;
        }

        mainExecutor.execute(() -> {
            try {
                stopBarcodeScannerInternal(false);
                barcodeScanner = createBarcodeScanner(formats);
                barcodeDetectionIntervalMs = Math.max(100L, detectionIntervalMs);
                lastBarcodeFrameAtMs = 0L;
                isBarcodeFrameProcessing = false;
                isBarcodeScannerActive = true;

                if (barcodeAnalysis == null) {
                    barcodeAnalysis = createBarcodeAnalysisUseCase();
                    barcodeAnalysis.setAnalyzer(cameraExecutor, this::analyzeBarcodeImage);
                    cameraProvider.bindToLifecycle(this, currentCameraSelector, barcodeAnalysis);
                } else {
                    barcodeAnalysis.setAnalyzer(cameraExecutor, this::analyzeBarcodeImage);
                }
                callback.onStarted();
            } catch (Exception e) {
                stopBarcodeScannerInternal(true);
                callback.onError("Failed to start barcode scanner: " + e.getMessage());
            }
        });
    }

    public void stopBarcodeScanner() {
        mainExecutor.execute(() -> stopBarcodeScannerInternal(true));
    }

    private ImageAnalysis createBarcodeAnalysisUseCase() {
        ResolutionSelector barcodeResolutionSelector = new ResolutionSelector.Builder()
            .setResolutionStrategy(new ResolutionStrategy(new Size(1280, 720), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER))
            .build();

        return new ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setResolutionSelector(barcodeResolutionSelector)
            .build();
    }

    private void stopBarcodeScannerInternal(boolean unbindAnalysis) {
        isBarcodeScannerActive = false;
        isBarcodeFrameProcessing = false;
        lastBarcodeFrameAtMs = 0L;

        if (barcodeAnalysis != null) {
            barcodeAnalysis.clearAnalyzer();
            if (unbindAnalysis && cameraProvider != null) {
                try {
                    cameraProvider.unbind(barcodeAnalysis);
                } catch (Exception e) {
                    Log.w(TAG, "stopBarcodeScannerInternal: failed to unbind barcode analysis", e);
                } finally {
                    barcodeAnalysis = null;
                }
            }
        }

        if (barcodeScanner != null) {
            try {
                barcodeScanner.close();
            } catch (Exception e) {
                Log.w(TAG, "stopBarcodeScannerInternal: failed to close scanner", e);
            }
            barcodeScanner = null;
        }
    }

    private BarcodeScanner createBarcodeScanner(List<String> formats) {
        if (formats == null || formats.isEmpty()) {
            return BarcodeScanning.getClient();
        }

        int[] mlKitFormats = toMlKitBarcodeFormats(formats);
        if (mlKitFormats.length == 0) {
            throw new IllegalArgumentException("No supported barcode formats requested");
        }

        BarcodeScannerOptions.Builder builder = new BarcodeScannerOptions.Builder();
        int[] extraFormats = Arrays.copyOfRange(mlKitFormats, 1, mlKitFormats.length);
        builder.setBarcodeFormats(mlKitFormats[0], extraFormats);
        return BarcodeScanning.getClient(builder.build());
    }

    private int[] toMlKitBarcodeFormats(List<String> formats) {
        if (formats == null || formats.isEmpty()) {
            return new int[0];
        }

        List<Integer> mappedFormats = new ArrayList<>();
        for (String format : formats) {
            int mappedFormat = toMlKitBarcodeFormat(format);
            if (mappedFormat != -1 && !mappedFormats.contains(mappedFormat)) {
                mappedFormats.add(mappedFormat);
            }
        }

        int[] result = new int[mappedFormats.size()];
        for (int i = 0; i < mappedFormats.size(); i++) {
            result[i] = mappedFormats.get(i);
        }
        return result;
    }

    private int toMlKitBarcodeFormat(String format) {
        if (format == null) {
            return -1;
        }

        switch (format) {
            case "aztec":
                return Barcode.FORMAT_AZTEC;
            case "codabar":
                return Barcode.FORMAT_CODABAR;
            case "code_39":
                return Barcode.FORMAT_CODE_39;
            case "code_93":
                return Barcode.FORMAT_CODE_93;
            case "code_128":
                return Barcode.FORMAT_CODE_128;
            case "data_matrix":
                return Barcode.FORMAT_DATA_MATRIX;
            case "ean_8":
                return Barcode.FORMAT_EAN_8;
            case "ean_13":
                return Barcode.FORMAT_EAN_13;
            case "itf":
                return Barcode.FORMAT_ITF;
            case "pdf417":
                return Barcode.FORMAT_PDF417;
            case "qr_code":
                return Barcode.FORMAT_QR_CODE;
            case "upc_a":
                return Barcode.FORMAT_UPC_A;
            case "upc_e":
                return Barcode.FORMAT_UPC_E;
            default:
                return -1;
        }
    }

    @OptIn(markerClass = ExperimentalGetImage.class)
    private void analyzeBarcodeImage(@NonNull ImageProxy imageProxy) {
        BarcodeScanner scanner = barcodeScanner;
        long now = SystemClock.elapsedRealtime();

        if (
            !isBarcodeScannerActive ||
            scanner == null ||
            isBarcodeFrameProcessing ||
            now - lastBarcodeFrameAtMs < barcodeDetectionIntervalMs
        ) {
            imageProxy.close();
            return;
        }

        Image mediaImage = imageProxy.getImage();
        if (mediaImage == null) {
            imageProxy.close();
            return;
        }

        isBarcodeFrameProcessing = true;
        lastBarcodeFrameAtMs = now;

        InputImage image = InputImage.fromMediaImage(mediaImage, imageProxy.getImageInfo().getRotationDegrees());
        scanner
            .process(image)
            .addOnSuccessListener((barcodes) -> {
                if (!isBarcodeScannerActive || barcodes.isEmpty() || listener == null) {
                    return;
                }

                JSONArray result = new JSONArray();
                for (Barcode barcode : barcodes) {
                    JSONObject barcodeJson = barcodeToJson(barcode);
                    if (barcodeJson != null) {
                        result.put(barcodeJson);
                    }
                }

                if (result.length() > 0) {
                    listener.onBarcodesScanned(result);
                }
            })
            .addOnFailureListener((e) -> {
                if (isBarcodeScannerActive && listener != null) {
                    listener.onBarcodeScanError("Barcode scan failed: " + e.getMessage());
                }
            })
            .addOnCompleteListener((task) -> {
                isBarcodeFrameProcessing = false;
                imageProxy.close();
            });
    }

    private JSONObject barcodeToJson(Barcode barcode) {
        String value = barcode.getRawValue();
        if (value == null || value.isEmpty()) {
            return null;
        }

        JSONObject barcodeJson = new JSONObject();
        try {
            barcodeJson.put("value", value);
            barcodeJson.put("format", fromMlKitBarcodeFormat(barcode.getFormat()));

            String displayValue = barcode.getDisplayValue();
            if (displayValue != null) {
                barcodeJson.put("displayValue", displayValue);
            }

            byte[] rawBytes = barcode.getRawBytes();
            if (rawBytes != null && rawBytes.length > 0) {
                barcodeJson.put("rawBytes", Base64.encodeToString(rawBytes, Base64.NO_WRAP));
            }
        } catch (Exception e) {
            Log.w(TAG, "barcodeToJson: failed to serialize barcode", e);
            return null;
        }

        return barcodeJson;
    }

    private String fromMlKitBarcodeFormat(int format) {
        switch (format) {
            case Barcode.FORMAT_AZTEC:
                return "aztec";
            case Barcode.FORMAT_CODABAR:
                return "codabar";
            case Barcode.FORMAT_CODE_39:
                return "code_39";
            case Barcode.FORMAT_CODE_93:
                return "code_93";
            case Barcode.FORMAT_CODE_128:
                return "code_128";
            case Barcode.FORMAT_DATA_MATRIX:
                return "data_matrix";
            case Barcode.FORMAT_EAN_8:
                return "ean_8";
            case Barcode.FORMAT_EAN_13:
                return "ean_13";
            case Barcode.FORMAT_ITF:
                return "itf";
            case Barcode.FORMAT_PDF417:
                return "pdf417";
            case Barcode.FORMAT_QR_CODE:
                return "qr_code";
            case Barcode.FORMAT_UPC_A:
                return "upc_a";
            case Barcode.FORMAT_UPC_E:
                return "upc_e";
            default:
                return "unknown";
        }
    }

    /**
     * Runs preview geometry work (layout plus session configuration) inline when already on the
     * main thread, so a caller's UI-thread operation applies atomically and in call order with the
     * other geometry operations (setPreviewSize, setAspectRatio, resize relayout, pause/resume);
     * posts it to the main thread otherwise.
     */
    private void runGeometryOnMainThread(Runnable work) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            work.run();
        } else {
            mainExecutor.execute(work);
        }
    }

    /** A copy of {@code source} placed at {@code top} px, with every other setting kept. */
    private CameraSessionConfiguration copyWithTop(CameraSessionConfiguration source, int top) {
        CameraSessionConfiguration copy = new CameraSessionConfiguration(
            source.getDeviceId(),
            source.getPosition(),
            source.getX(),
            top,
            source.getWidth(),
            source.getHeight(),
            source.getPaddingBottom(),
            source.getToBack(),
            source.getStoreToFile(),
            source.getEnableOpacity(),
            source.getDisableExifHeaderStripping(),
            source.getDisableAudio(),
            source.getZoomFactor(),
            source.getAspectRatio(),
            source.getAspectMode(),
            source.getGridMode(),
            source.getDisableFocusIndicator(),
            source.isVideoModeEnabled(),
            source.getVideoQuality()
        );
        copyMutableSessionConfigState(source, copy);
        return copy;
    }

    private void copyMutableSessionConfigState(CameraSessionConfiguration source, CameraSessionConfiguration target) {
        target.copyMutableStateFrom(source);
    }

    private void requestEnumeratedDeviceCacheRefresh() {
        synchronized (enumeratedDeviceCacheLock) {
            if (enumeratedDeviceCacheRefreshInProgress) {
                return;
            }
            enumeratedDeviceCacheRefreshInProgress = true;
        }

        Runnable refreshTask = () -> {
            try {
                getAvailableDevicesStatic(context);
            } finally {
                synchronized (enumeratedDeviceCacheLock) {
                    enumeratedDeviceCacheRefreshInProgress = false;
                }
            }
        };

        if (cameraExecutor != null && !cameraExecutor.isShutdown()) {
            try {
                cameraExecutor.execute(refreshTask);
                return;
            } catch (RejectedExecutionException e) {
                Log.w(TAG, "requestEnumeratedDeviceCacheRefresh: cameraExecutor rejected refresh task", e);
            }
        }

        try {
            Thread refreshThread = new Thread(refreshTask, "CameraPreview-DeviceCacheRefresh");
            refreshThread.setDaemon(true);
            refreshThread.start();
        } catch (RuntimeException e) {
            synchronized (enumeratedDeviceCacheLock) {
                enumeratedDeviceCacheRefreshInProgress = false;
            }
            throw e;
        }
    }

    private static boolean isBackCamera(androidx.camera.core.CameraInfo cameraInfo) {
        try {
            // Check if this camera matches the back camera selector
            CameraSelector backSelector = new CameraSelector.Builder().requireLensFacing(CameraSelector.LENS_FACING_BACK).build();

            // Try to filter cameras with back selector - if this camera is included, it's a back camera
            List<androidx.camera.core.CameraInfo> backCameras = backSelector.filter(Collections.singletonList(cameraInfo));
            return !backCameras.isEmpty();
        } catch (Exception e) {
            Log.w(TAG, "Error determining camera direction, assuming back camera", e);
            return true; // Default to back camera
        }
    }

    /**
     * Get device rotation from accelerometer data.
     * This works even when portrait lock is enabled.
     * Falls back to display rotation if accelerometer data is not available.
     */
    private int getDisplayRotationFallback() {
        if (previewView != null && previewView.getDisplay() != null) {
            return previewView.getDisplay().getRotation();
        }
        return android.view.Surface.ROTATION_0;
    }

    private int getRotationFromAccelerometer() {
        float x, y, z;
        synchronized (accelerometerLock) {
            x = lastAccelerometerValues[0];
            y = lastAccelerometerValues[1];
            z = lastAccelerometerValues[2];
        }

        final float gravityEarth = SensorManager.GRAVITY_EARTH;
        final float epsilonG = 0.1f;
        if (Math.abs(x) < gravityEarth * epsilonG && Math.abs(y) < gravityEarth * epsilonG && Math.abs(z) < gravityEarth * epsilonG) {
            return getDisplayRotationFallback();
        }

        PhysicalOrientationResolver.Result result = PhysicalOrientationResolver.resolve(
            x / gravityEarth,
            y / gravityEarth,
            z / gravityEarth,
            lastReliableCaptureRotation,
            getDisplayRotationFallback()
        );
        if (result.reliable) {
            lastReliableCaptureRotation = result.rotation;
        }
        return result.rotation;
    }

    public void capturePhoto(
        int quality,
        final boolean saveToGallery,
        Integer width,
        Integer height,
        Location location,
        final boolean embedTimestamp,
        final boolean embedLocation,
        final boolean mirrorFrontCamera,
        String orientationMode
    ) {
        if (imageCapture == null) {
            if (listener != null) {
                listener.onPictureTakenError("Camera not ready");
            }
            return;
        }

        // Prevent capture if a stop is pending
        if (IsOperationRunning("capturePhoto")) {
            Log.d(TAG, "capturePhoto: Ignored because stop is pending");
            return;
        }

        int displayRotation = getDisplayRotationFallback();
        int deviceRotation = getRotationFromAccelerometer();
        int rotation = CaptureOrientationResolver.resolveRotation(orientationMode, displayRotation, deviceRotation);
        lastCaptureRotation = rotation;
        imageCapture.setTargetRotation(rotation);
        Log.d(
            TAG,
            "capturePhoto: Set target rotation to " +
                rotation +
                " (mode=" +
                orientationMode +
                ", display=" +
                displayRotation +
                ", device=" +
                deviceRotation +
                ")"
        );

        Log.d(
            TAG,
            "capturePhoto: Starting photo capture with: " +
                quality +
                ", width: " +
                width +
                ", height: " +
                height +
                ", saveToGallery: " +
                saveToGallery +
                ", embedTimestamp: " +
                embedTimestamp +
                ", embedLocation: " +
                embedLocation +
                ", mirrorFrontCamera: " +
                mirrorFrontCamera
        );

        boolean dispatched = false;
        try {
            synchronized (captureLock) {
                if (viewportRebindInFlight) {
                    if (listener != null) {
                        listener.onPictureTakenError("Camera is reconfiguring, try again");
                    }
                    return;
                }
                isCapturingPhoto = true;
            }

            final ByteArrayOutputStream imageStream = new ByteArrayOutputStream();
            ImageCapture.Metadata metadata = new ImageCapture.Metadata();
            if (location != null) {
                metadata.setLocation(location);
            }
            ImageCapture.OutputFileOptions outputFileOptions = new ImageCapture.OutputFileOptions.Builder(imageStream)
                .setMetadata(metadata)
                .build();

            imageCapture.takePicture(
                outputFileOptions,
                cameraExecutor,
                new ImageCapture.OnImageSavedCallback() {
                    @Override
                    public void onError(@NonNull ImageCaptureException exception) {
                        Log.e(TAG, "capturePhoto: Photo capture failed", exception);
                        if (listener != null) {
                            listener.onPictureTakenError("Photo capture failed: " + exception.getMessage());
                        }
                        // End of capture lifecycle
                        synchronized (captureLock) {
                            isCapturingPhoto = false;
                            if (stopRequested) {
                                performImmediateStop();
                            }
                        }
                        maybePerformPendingViewportRebind();
                        endOperation("capturePhoto");
                    }

                    @Override
                    public void onImageSaved(@NonNull ImageCapture.OutputFileResults output) {
                        try {
                            byte[] originalCaptureBytes = imageStream.toByteArray();
                            byte[] bytes = originalCaptureBytes; // will be replaced if we transform
                            int finalWidthOut = -1;
                            int finalHeightOut = -1;
                            boolean transformedPixels = false;
                            // Snapshot compass heading at capture time for EXIF injection
                            final float captureCompassHeading = lastCompassHeading;

                            ExifInterface exifInterface = new ExifInterface(new ByteArrayInputStream(originalCaptureBytes));
                            // Build EXIF JSON from captured bytes (location applied by metadata if provided)
                            JSONObject exifData = getExifData(exifInterface);

                            boolean requiresSoftwareTransform = captureRequiresSoftwareTransform(
                                width,
                                height,
                                embedTimestamp,
                                embedLocation,
                                mirrorFrontCamera
                            );

                            int exifOrientation = exifInterface.getAttributeInt(
                                ExifInterface.TAG_ORIENTATION,
                                ExifInterface.ORIENTATION_UNDEFINED
                            );
                            if (
                                CaptureResolutionSupport.canUseViewportCaptureFastPath(
                                    quality,
                                    CaptureResolutionSupport.DEFAULT_IMAGE_CAPTURE_JPEG_QUALITY,
                                    requiresSoftwareTransform,
                                    isViewportCropCurrent(),
                                    exifOrientation
                                )
                            ) {
                                Log.d(TAG, "capturePhoto: Using ViewPort fast path without software decode/crop/re-encode");
                            } else if (width != null || height != null) {
                                Bitmap bitmap = CaptureBitmapDecoding.decodeJpegSubsamplingToMaxDimensions(
                                    originalCaptureBytes,
                                    width,
                                    height
                                );
                                if (bitmap == null) {
                                    if (listener != null) {
                                        listener.onPictureTakenError("Failed to decode captured image");
                                    }
                                    synchronized (captureLock) {
                                        isCapturingPhoto = false;
                                        if (stopRequested) {
                                            performImmediateStop();
                                        }
                                    }
                                    maybePerformPendingViewportRebind();
                                    endOperation("capturePhoto");
                                    return;
                                }
                                bitmap = applyExifOrientation(bitmap, exifInterface);
                                bitmap = maybeMirrorFrontCameraBitmap(bitmap, mirrorFrontCamera);
                                Bitmap resizedBitmap = resizeBitmapToMaxDimensions(bitmap, width, height);
                                if (embedTimestamp || embedLocation) {
                                    resizedBitmap = drawTimestampAndLocationOntoBitmap(
                                        resizedBitmap,
                                        exifInterface,
                                        embedTimestamp,
                                        embedLocation
                                    );
                                }
                                ByteArrayOutputStream stream = new ByteArrayOutputStream();
                                resizedBitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream);
                                bytes = stream.toByteArray();
                                transformedPixels = true;

                                // Update EXIF JSON to reflect new dimensions; no in-place EXIF write to bytes
                                try {
                                    exifData.put("PixelXDimension", resizedBitmap.getWidth());
                                    exifData.put("PixelYDimension", resizedBitmap.getHeight());
                                    exifData.put("ImageWidth", resizedBitmap.getWidth());
                                    exifData.put("ImageLength", resizedBitmap.getHeight());
                                    exifData.put("Orientation", Integer.toString(ExifInterface.ORIENTATION_NORMAL));
                                } catch (Exception ignore) {}
                                finalWidthOut = resizedBitmap.getWidth();
                                finalHeightOut = resizedBitmap.getHeight();
                            } else {
                                // No explicit size: crop to preview unless ViewPort already matched FOV
                                Bitmap originalBitmap = BitmapFactory.decodeByteArray(originalCaptureBytes, 0, originalCaptureBytes.length);
                                originalBitmap = applyExifOrientation(originalBitmap, exifInterface);
                                originalBitmap = maybeMirrorFrontCameraBitmap(originalBitmap, mirrorFrontCamera);
                                Bitmap processedBitmap = isViewportCropCurrent()
                                    ? originalBitmap
                                    : cropBitmapToMatchPreview(originalBitmap);
                                if (isViewportCropCurrent()) {
                                    Log.d(TAG, "capturePhoto: Skipping software preview crop (ViewPort active)");
                                }
                                if (embedTimestamp || embedLocation) {
                                    processedBitmap = drawTimestampAndLocationOntoBitmap(
                                        processedBitmap,
                                        exifInterface,
                                        embedTimestamp,
                                        embedLocation
                                    );
                                }
                                ByteArrayOutputStream stream = new ByteArrayOutputStream();
                                processedBitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream);
                                bytes = stream.toByteArray();
                                transformedPixels = true;
                                // Update EXIF JSON to reflect cropped dimensions; no in-place EXIF write to bytes
                                try {
                                    exifData.put("PixelXDimension", processedBitmap.getWidth());
                                    exifData.put("PixelYDimension", processedBitmap.getHeight());
                                    exifData.put("ImageWidth", processedBitmap.getWidth());
                                    exifData.put("ImageLength", processedBitmap.getHeight());
                                    exifData.put("Orientation", Integer.toString(ExifInterface.ORIENTATION_NORMAL));
                                } catch (Exception ignore) {}
                                finalWidthOut = processedBitmap.getWidth();
                                finalHeightOut = processedBitmap.getHeight();
                            }

                            // After any transform, inject EXIF back into the in-memory JPEG bytes (no temp file)
                            if (transformedPixels) {
                                Integer fW = finalWidthOut > 0 ? finalWidthOut : null;
                                Integer fH = finalHeightOut > 0 ? finalHeightOut : null;
                                bytes = injectExifInMemory(bytes, originalCaptureBytes, fW, fH);
                            }

                            // Inject GPS image direction (compass heading) when a location was requested
                            if (location != null && captureCompassHeading >= 0) {
                                bytes = injectGpsHeadingIntoExif(bytes, captureCompassHeading);
                                try {
                                    exifData.put("GPSImgDirection", String.valueOf(captureCompassHeading));
                                    exifData.put("GPSImgDirectionRef", "T");
                                } catch (Exception e) {
                                    Log.d(TAG, "capturePhoto: Failed to update EXIF JSON with heading data", e);
                                }
                            }

                            // Save to gallery asynchronously if requested, copy EXIF to file
                            if (saveToGallery) {
                                final byte[] finalBytes = bytes;
                                final ExifInterface exifForFile = exifInterface;
                                final Integer fW = finalWidthOut > 0 ? finalWidthOut : null;
                                final Integer fH = finalHeightOut > 0 ? finalHeightOut : null;
                                new Thread(() -> saveImageToGallery(finalBytes, exifForFile, fW, fH)).start();
                            }

                            String resultValue;
                            boolean returnFileUri = sessionConfig != null && sessionConfig.isStoreToFile();
                            if (returnFileUri) {
                                // Persist processed image to a file and return its URI to avoid heavy base64 bridging
                                try {
                                    String fileName =
                                        "cpcp_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new java.util.Date()) + ".jpg";
                                    File outDir = context.getCacheDir();
                                    File outFile = new File(outDir, fileName);
                                    FileOutputStream outFos = new FileOutputStream(outFile);
                                    outFos.write(bytes);
                                    outFos.close();

                                    // No EXIF rewrite here; bytes already contain EXIF when needed

                                    // Return a file path; apps can convert via Capacitor.convertFileSrc on JS side
                                    resultValue = outFile.getAbsolutePath();
                                } catch (IOException ioEx) {
                                    Log.e(TAG, "capturePhoto: Failed to write image file", ioEx);
                                    // Fallback to base64 if file write fails
                                    resultValue = Base64.encodeToString(bytes, Base64.NO_WRAP);
                                }
                            } else {
                                // Backward-compatible behavior
                                resultValue = Base64.encodeToString(bytes, Base64.NO_WRAP);
                            }

                            if (listener != null) {
                                listener.onPictureTaken(resultValue, exifData);
                            }
                        } catch (Exception e) {
                            Log.e(TAG, "capturePhoto: Error processing image", e);
                            if (listener != null) {
                                listener.onPictureTakenError("Error processing image: " + e.getMessage());
                            }
                        } finally {
                            // End of capture lifecycle
                            synchronized (captureLock) {
                                isCapturingPhoto = false;
                                if (stopRequested) {
                                    performImmediateStop();
                                }
                            }
                            maybePerformPendingViewportRebind();
                            endOperation("capturePhoto");
                        }
                    }
                }
            );

            dispatched = true;
        } catch (Exception e) {
            Log.e(TAG, "capturePhoto: Failed to start photo capture", e);
            if (listener != null) {
                listener.onPictureTakenError("Photo capture failed: " + e.getMessage());
            }
        } finally {
            if (!dispatched) {
                synchronized (captureLock) {
                    isCapturingPhoto = false;
                    if (stopRequested) {
                        performImmediateStop();
                    }
                }
                maybePerformPendingViewportRebind();
                endOperation("capturePhoto");
            }
        }
    }

    private Bitmap drawTimestampAndLocationOntoBitmap(Bitmap src, ExifInterface exif, boolean embedTimestamp, boolean embedLocation) {
        if (src == null) return null;

        // Build strings (null-safe)
        final String when = embedTimestamp ? buildTimestampStringFromExif(exif) : null;
        final String where = embedLocation ? buildLocationStringFromExif(exif) : null;

        // Nothing to draw?
        if ((when == null || when.isEmpty()) && (where == null || where.isEmpty())) {
            Log.d(TAG, "capturePhoto:... embedTimestamp: " + embedTimestamp + ", embedLocation: " + embedLocation);
            Log.d(TAG, "capturePhoto: nothing to draw");
            return src;
        }

        final Bitmap bmp = src.isMutable() ? src : src.copy(Bitmap.Config.ARGB_8888, true);
        final Canvas canvas = new Canvas(bmp);

        // ---- Visual constants (match timestamp style) ----
        final float fontPx = Math.max(10f, bmp.getWidth() * 0.035f); // ~3.5% of width
        final float paddingH = 16f; // horizontal inner padding
        final float paddingV = 10f; // vertical inner padding
        final float margin = 12f; // margin from image edges
        final float gap = 8f; // vertical gap between stacked pills
        final float corner = 10f; // corner radius
        final int bgColor = Color.argb(56, 31, 31, 31); // ~iOS gray at ~22% alpha

        // Text paint
        final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG | Paint.LINEAR_TEXT_FLAG);
        text.setColor(Color.WHITE);
        text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        text.setTextSize(fontPx);
        text.setTextAlign(Paint.Align.LEFT);
        text.setDither(true);
        text.setFilterBitmap(true);
        text.setHinting(Paint.HINTING_ON);
        final Paint.FontMetrics fm = text.getFontMetrics();
        final float lineHeight = fm.descent - fm.ascent;

        // Background paint
        final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(bgColor);
        bg.setStyle(Paint.Style.FILL);
        bg.setShadowLayer(6f, 0f, 2f, Color.argb(64, 0, 0, 0));

        float nextTop = margin;

        // Helper to draw a pill aligned to the top-right, returns the bottom Y used
        java.util.function.BiFunction<String, Float, Float> drawPill = (label, top) -> {
            if (label == null || label.isEmpty()) return top;
            float textW = text.measureText(label);
            float bgW = textW + paddingH * 2f;
            float bgH = lineHeight + paddingV * 2f;

            float left = Math.max(0, bmp.getWidth() - bgW - margin);
            float right = left + bgW;
            float bottom = top + bgH;

            // Background
            canvas.drawRoundRect(left, top, right, bottom, corner, corner, bg);

            // Text baseline
            float textX = left + paddingH;
            float textY = top + paddingV - fm.ascent; // convert top-left to baseline
            canvas.drawText(label, textX, textY, text);

            return bottom;
        };

        // 1) Timestamp (if any)
        if (when != null && !when.isEmpty()) {
            nextTop = drawPill.apply(when, nextTop);
            // add gap below
            nextTop += gap;
        }

        // 2) Location (if any)
        if (where != null && !where.isEmpty()) {
            // If there was no timestamp drawn, we still start at top margin.
            // If there was, we use the accumulated nextTop (= bottom + gap).
            drawPill.apply(where, when != null && !when.isEmpty() ? nextTop : margin);
        }

        return bmp;
    }

    /** Build "yyyy-MM-dd HH:mm:ss" from EXIF, fallback to now. */
    private String buildTimestampStringFromExif(ExifInterface exif) {
        final String out = "yyyy-MM-dd HH:mm:ss";
        try {
            if (exif != null) {
                String exifDate = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL);
                if (exifDate == null || exifDate.trim().isEmpty()) {
                    exifDate = exif.getAttribute(ExifInterface.TAG_DATETIME);
                }
                if (exifDate != null && !exifDate.trim().isEmpty()) {
                    java.text.SimpleDateFormat in = new java.text.SimpleDateFormat("yyyy:MM:dd HH:mm:ss", java.util.Locale.US);
                    java.util.Date d = in.parse(exifDate);
                    if (d != null) {
                        return new java.text.SimpleDateFormat(out, java.util.Locale.getDefault()).format(d);
                    }
                }
            }
        } catch (Throwable ignored) {}
        // Fallback to "now" if EXIF missing/invalid
        return new java.text.SimpleDateFormat(out, java.util.Locale.getDefault()).format(new java.util.Date());
    }

    /** Build "lat, lon" from EXIF GPS. Returns null if absent (so caller can skip). */
    private String buildLocationStringFromExif(ExifInterface exif) {
        if (exif == null) return null;
        try {
            float[] latLong = new float[2];
            if (exif.getLatLong(latLong)) {
                // Keep a compact but readable precision (5 decimals ≈ ~1 m–10 m)
                String lat = String.format(java.util.Locale.US, "%.5f", latLong[0]);
                String lon = String.format(java.util.Locale.US, "%.5f", latLong[1]);
                return lat + ", " + lon;
            }
        } catch (Throwable ignored) {}
        return null; // No EXIF GPS → skip
    }

    private int exifToDegrees(int exifOrientation) {
        switch (exifOrientation) {
            case ExifInterface.ORIENTATION_ROTATE_90:
            case ExifInterface.ORIENTATION_TRANSPOSE:
                return 90;
            case ExifInterface.ORIENTATION_ROTATE_180:
                return 180;
            case ExifInterface.ORIENTATION_ROTATE_270:
            case ExifInterface.ORIENTATION_TRANSVERSE:
                return 270;
            default:
                return 0;
        }
    }

    private boolean shouldMirrorFrontCamera(boolean mirrorFrontCamera) {
        return mirrorFrontCamera && sessionConfig != null && "front".equals(sessionConfig.getPosition());
    }

    private Bitmap maybeMirrorFrontCameraBitmap(Bitmap bitmap, boolean mirrorFrontCamera) {
        if (bitmap == null || !shouldMirrorFrontCamera(mirrorFrontCamera)) {
            return bitmap;
        }
        return mirrorBitmapHorizontally(bitmap);
    }

    private Bitmap mirrorBitmapHorizontally(Bitmap bitmap) {
        Matrix matrix = new Matrix();
        matrix.preScale(-1.0f, 1.0f);
        Bitmap mirrored = Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
        if (mirrored != bitmap) {
            try {
                bitmap.recycle();
            } catch (Exception ignore) {}
        }
        return mirrored;
    }

    private Bitmap applyExifOrientation(Bitmap bitmap, ExifInterface exif) {
        try {
            int orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_UNDEFINED);
            int rotation = exifToDegrees(orientation);
            if (rotation == 0) return bitmap;
            Matrix m = new Matrix();
            m.postRotate(rotation);
            Bitmap rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), m, true);
            if (rotated != bitmap) {
                try {
                    bitmap.recycle();
                } catch (Exception ignore) {}
            }
            return rotated;
        } catch (Exception e) {
            return bitmap;
        }
    }

    private Bitmap resizeBitmapToMaxDimensions(Bitmap bitmap, Integer maxWidth, Integer maxHeight) {
        int originalWidth = bitmap.getWidth();
        int originalHeight = bitmap.getHeight();
        float originalAspectRatio = (float) originalWidth / originalHeight;
        int boundedMaxWidth = maxWidth != null ? Math.min(maxWidth, originalWidth) : originalWidth;
        int boundedMaxHeight = maxHeight != null ? Math.min(maxHeight, originalHeight) : originalHeight;

        int targetWidth;
        int targetHeight = originalHeight;

        if (maxWidth != null && maxHeight != null) {
            // Both dimensions specified - fit within both maximums
            float maxAspectRatio = (float) boundedMaxWidth / boundedMaxHeight;
            if (originalAspectRatio > maxAspectRatio) {
                // Original is wider - fit by width
                targetWidth = boundedMaxWidth;
                targetHeight = (int) (boundedMaxWidth / originalAspectRatio);
            } else {
                // Original is taller - fit by height
                targetWidth = (int) (boundedMaxHeight * originalAspectRatio);
                targetHeight = boundedMaxHeight;
            }
        } else if (maxWidth != null) {
            // Only width specified - maintain aspect ratio
            targetWidth = boundedMaxWidth;
            targetHeight = (int) (boundedMaxWidth / originalAspectRatio);
        } else {
            // Only height specified - maintain aspect ratio
            targetWidth = (int) (boundedMaxHeight * originalAspectRatio);
            targetHeight = boundedMaxHeight;
        }

        return Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true);
    }

    private JSONObject getExifData(ExifInterface exifInterface) {
        JSONObject exifData = new JSONObject();
        try {
            // Add all available exif tags to a JSON object
            for (String[] tag : EXIF_TAGS) {
                String value = exifInterface.getAttribute(tag[0]);
                if (value != null) {
                    exifData.put(tag[1], value);
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "getExifData: Error reading exif data", e);
        }
        return exifData;
    }

    // Inject EXIF into a JPEG byte[] fully in-memory using Apache Commons Imaging (no temp files)
    // Copies EXIF from sourceJpeg (original capture) and updates orientation/dimensions if provided.
    private byte[] injectExifInMemory(byte[] targetJpeg, byte[] sourceJpegWithExif, Integer finalWidth, Integer finalHeight) {
        try {
            // Quick signature check for JPEG (FF D8 FF)
            if (
                targetJpeg == null ||
                targetJpeg.length < 3 ||
                (targetJpeg[0] & 0xFF) != 0xFF ||
                (targetJpeg[1] & 0xFF) != 0xD8 ||
                (targetJpeg[2] & 0xFF) != 0xFF
            ) {
                return targetJpeg; // Not a JPEG; nothing to do
            }

            // Use Commons Imaging to read EXIF from the original capture bytes
            org.apache.commons.imaging.formats.jpeg.JpegImageMetadata jpegMetadata =
                (org.apache.commons.imaging.formats.jpeg.JpegImageMetadata) org.apache.commons.imaging.Imaging.getMetadata(
                    sourceJpegWithExif
                );
            org.apache.commons.imaging.formats.tiff.TiffImageMetadata exif = jpegMetadata != null ? jpegMetadata.getExif() : null;

            org.apache.commons.imaging.formats.tiff.write.TiffOutputSet outputSet =
                exif != null ? exif.getOutputSet() : new org.apache.commons.imaging.formats.tiff.write.TiffOutputSet();

            // Update orientation if requested (normalize to 1)
            org.apache.commons.imaging.formats.tiff.write.TiffOutputDirectory rootDir = outputSet.getOrCreateRootDirectory();
            rootDir.removeField(org.apache.commons.imaging.formats.tiff.constants.TiffTagConstants.TIFF_TAG_ORIENTATION);
            rootDir.add(org.apache.commons.imaging.formats.tiff.constants.TiffTagConstants.TIFF_TAG_ORIENTATION, (short) 1);

            if (finalWidth != null || finalHeight != null) {
                try {
                    updateResizedDimensions(outputSet, finalWidth, finalHeight);
                } catch (Exception dimensionUpdateError) {
                    Log.w(TAG, "injectExifInMemory: Failed to update resized dimensions", dimensionUpdateError);
                }
            }

            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            new org.apache.commons.imaging.formats.jpeg.exif.ExifRewriter().updateExifMetadataLossless(
                new java.io.ByteArrayInputStream(targetJpeg),
                out,
                outputSet
            );
            return out.toByteArray();
        } catch (Throwable t) {
            Log.w(TAG, "injectExifInMemory: Failed to write EXIF in memory", t);
            return targetJpeg; // Fallback: return original bytes
        }
    }

    // Inject GPS image direction (compass heading) into a JPEG in memory using Apache Commons Imaging
    private byte[] injectGpsHeadingIntoExif(byte[] jpeg, float headingDegrees) {
        try {
            org.apache.commons.imaging.formats.jpeg.JpegImageMetadata jpegMetadata =
                (org.apache.commons.imaging.formats.jpeg.JpegImageMetadata) org.apache.commons.imaging.Imaging.getMetadata(jpeg);
            org.apache.commons.imaging.formats.tiff.TiffImageMetadata exif = jpegMetadata != null ? jpegMetadata.getExif() : null;

            org.apache.commons.imaging.formats.tiff.write.TiffOutputSet outputSet =
                exif != null ? exif.getOutputSet() : new org.apache.commons.imaging.formats.tiff.write.TiffOutputSet();

            org.apache.commons.imaging.formats.tiff.write.TiffOutputDirectory gpsDir = outputSet.getOrCreateGpsDirectory();

            gpsDir.removeField(org.apache.commons.imaging.formats.tiff.constants.GpsTagConstants.GPS_TAG_GPS_IMG_DIRECTION_REF);
            gpsDir.add(
                org.apache.commons.imaging.formats.tiff.constants.GpsTagConstants.GPS_TAG_GPS_IMG_DIRECTION_REF,
                org.apache.commons.imaging.formats.tiff.constants.GpsTagConstants.GPS_TAG_GPS_IMG_DIRECTION_REF_VALUE_MAGNETIC_NORTH
            );

            gpsDir.removeField(org.apache.commons.imaging.formats.tiff.constants.GpsTagConstants.GPS_TAG_GPS_IMG_DIRECTION);
            gpsDir.add(
                org.apache.commons.imaging.formats.tiff.constants.GpsTagConstants.GPS_TAG_GPS_IMG_DIRECTION,
                org.apache.commons.imaging.common.RationalNumber.valueOf(headingDegrees)
            );

            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            new org.apache.commons.imaging.formats.jpeg.exif.ExifRewriter().updateExifMetadataLossless(
                new java.io.ByteArrayInputStream(jpeg),
                out,
                outputSet
            );
            return out.toByteArray();
        } catch (Throwable t) {
            Log.w(TAG, "injectGpsHeadingIntoExif: Failed to inject heading EXIF", t);
            return jpeg;
        }
    }

    private void updateResizedDimensions(
        org.apache.commons.imaging.formats.tiff.write.TiffOutputSet outputSet,
        Integer finalWidth,
        Integer finalHeight
    ) throws org.apache.commons.imaging.ImagingException {
        org.apache.commons.imaging.formats.tiff.write.TiffOutputDirectory rootDir = outputSet.getOrCreateRootDirectory();
        if (finalWidth != null) {
            replaceShortOrLongTag(
                rootDir,
                org.apache.commons.imaging.formats.tiff.constants.TiffTagConstants.TIFF_TAG_IMAGE_WIDTH,
                finalWidth
            );
        }
        if (finalHeight != null) {
            replaceShortOrLongTag(
                rootDir,
                org.apache.commons.imaging.formats.tiff.constants.TiffTagConstants.TIFF_TAG_IMAGE_LENGTH,
                finalHeight
            );
        }

        org.apache.commons.imaging.formats.tiff.write.TiffOutputDirectory exifDir = outputSet.getOrCreateExifDirectory();
        if (finalWidth != null) {
            replaceShortTag(
                exifDir,
                org.apache.commons.imaging.formats.tiff.constants.ExifTagConstants.EXIF_TAG_EXIF_IMAGE_WIDTH,
                finalWidth
            );
        }
        if (finalHeight != null) {
            replaceShortTag(
                exifDir,
                org.apache.commons.imaging.formats.tiff.constants.ExifTagConstants.EXIF_TAG_EXIF_IMAGE_LENGTH,
                finalHeight
            );
        }
    }

    private void replaceShortOrLongTag(
        org.apache.commons.imaging.formats.tiff.write.TiffOutputDirectory directory,
        org.apache.commons.imaging.formats.tiff.taginfos.TagInfoShortOrLong tagInfo,
        int value
    ) throws org.apache.commons.imaging.ImagingException {
        directory.removeField(tagInfo);
        directory.add(tagInfo, value);
    }

    private void replaceShortTag(
        org.apache.commons.imaging.formats.tiff.write.TiffOutputDirectory directory,
        org.apache.commons.imaging.formats.tiff.taginfos.TagInfoShort tagInfo,
        int value
    ) throws org.apache.commons.imaging.ImagingException {
        int sanitizedValue = Math.max(0, Math.min(value, 0xFFFF));
        directory.removeField(tagInfo);
        directory.add(tagInfo, (short) sanitizedValue);
    }

    private static final String[][] EXIF_TAGS = new String[][] {
        { ExifInterface.TAG_APERTURE_VALUE, "ApertureValue" },
        { ExifInterface.TAG_ARTIST, "Artist" },
        { ExifInterface.TAG_BITS_PER_SAMPLE, "BitsPerSample" },
        { ExifInterface.TAG_BRIGHTNESS_VALUE, "BrightnessValue" },
        { ExifInterface.TAG_CFA_PATTERN, "CFAPattern" },
        { ExifInterface.TAG_COLOR_SPACE, "ColorSpace" },
        { ExifInterface.TAG_COMPONENTS_CONFIGURATION, "ComponentsConfiguration" },
        { ExifInterface.TAG_COMPRESSED_BITS_PER_PIXEL, "CompressedBitsPerPixel" },
        { ExifInterface.TAG_COMPRESSION, "Compression" },
        { ExifInterface.TAG_CONTRAST, "Contrast" },
        { ExifInterface.TAG_COPYRIGHT, "Copyright" },
        { ExifInterface.TAG_CUSTOM_RENDERED, "CustomRendered" },
        { ExifInterface.TAG_DATETIME, "DateTime" },
        { ExifInterface.TAG_DATETIME_DIGITIZED, "DateTimeDigitized" },
        { ExifInterface.TAG_DATETIME_ORIGINAL, "DateTimeOriginal" },
        { ExifInterface.TAG_DEVICE_SETTING_DESCRIPTION, "DeviceSettingDescription" },
        { ExifInterface.TAG_DIGITAL_ZOOM_RATIO, "DigitalZoomRatio" },
        { ExifInterface.TAG_DNG_VERSION, "DNGVersion" },
        { ExifInterface.TAG_EXIF_VERSION, "ExifVersion" },
        { ExifInterface.TAG_EXPOSURE_BIAS_VALUE, "ExposureBiasValue" },
        { ExifInterface.TAG_EXPOSURE_INDEX, "ExposureIndex" },
        { ExifInterface.TAG_EXPOSURE_MODE, "ExposureMode" },
        { ExifInterface.TAG_EXPOSURE_PROGRAM, "ExposureProgram" },
        { ExifInterface.TAG_EXPOSURE_TIME, "ExposureTime" },
        { ExifInterface.TAG_FILE_SOURCE, "FileSource" },
        { ExifInterface.TAG_FLASH, "Flash" },
        { ExifInterface.TAG_FLASHPIX_VERSION, "FlashpixVersion" },
        { ExifInterface.TAG_FLASH_ENERGY, "FlashEnergy" },
        { ExifInterface.TAG_FOCAL_LENGTH, "FocalLength" },
        { ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM, "FocalLengthIn35mmFilm" },
        { ExifInterface.TAG_FOCAL_PLANE_RESOLUTION_UNIT, "FocalPlaneResolutionUnit" },
        { ExifInterface.TAG_FOCAL_PLANE_X_RESOLUTION, "FocalPlaneXResolution" },
        { ExifInterface.TAG_FOCAL_PLANE_Y_RESOLUTION, "FocalPlaneYResolution" },
        { ExifInterface.TAG_F_NUMBER, "FNumber" },
        { ExifInterface.TAG_GAIN_CONTROL, "GainControl" },
        { ExifInterface.TAG_GPS_ALTITUDE, "GPSAltitude" },
        { ExifInterface.TAG_GPS_ALTITUDE_REF, "GPSAltitudeRef" },
        { ExifInterface.TAG_GPS_AREA_INFORMATION, "GPSAreaInformation" },
        { ExifInterface.TAG_GPS_DATESTAMP, "GPSDateStamp" },
        { ExifInterface.TAG_GPS_DEST_BEARING, "GPSDestBearing" },
        { ExifInterface.TAG_GPS_DEST_BEARING_REF, "GPSDestBearingRef" },
        { ExifInterface.TAG_GPS_DEST_DISTANCE, "GPSDestDistance" },
        { ExifInterface.TAG_GPS_DEST_DISTANCE_REF, "GPSDestDistanceRef" },
        { ExifInterface.TAG_GPS_DEST_LATITUDE, "GPSDestLatitude" },
        { ExifInterface.TAG_GPS_DEST_LATITUDE_REF, "GPSDestLatitudeRef" },
        { ExifInterface.TAG_GPS_DEST_LONGITUDE, "GPSDestLongitude" },
        { ExifInterface.TAG_GPS_DEST_LONGITUDE_REF, "GPSDestLongitudeRef" },
        { ExifInterface.TAG_GPS_DIFFERENTIAL, "GPSDifferential" },
        { ExifInterface.TAG_GPS_DOP, "GPSDOP" },
        { ExifInterface.TAG_GPS_IMG_DIRECTION, "GPSImgDirection" },
        { ExifInterface.TAG_GPS_IMG_DIRECTION_REF, "GPSImgDirectionRef" },
        { ExifInterface.TAG_GPS_LATITUDE, "GPSLatitude" },
        { ExifInterface.TAG_GPS_LATITUDE_REF, "GPSLatitudeRef" },
        { ExifInterface.TAG_GPS_LONGITUDE, "GPSLongitude" },
        { ExifInterface.TAG_GPS_LONGITUDE_REF, "GPSLongitudeRef" },
        { ExifInterface.TAG_GPS_MAP_DATUM, "GPSMapDatum" },
        { ExifInterface.TAG_GPS_MEASURE_MODE, "GPSMeasureMode" },
        { ExifInterface.TAG_GPS_PROCESSING_METHOD, "GPSProcessingMethod" },
        { ExifInterface.TAG_GPS_SATELLITES, "GPSSatellites" },
        { ExifInterface.TAG_GPS_SPEED, "GPSSpeed" },
        { ExifInterface.TAG_GPS_SPEED_REF, "GPSSpeedRef" },
        { ExifInterface.TAG_GPS_STATUS, "GPSStatus" },
        { ExifInterface.TAG_GPS_TIMESTAMP, "GPSTimeStamp" },
        { ExifInterface.TAG_GPS_TRACK, "GPSTrack" },
        { ExifInterface.TAG_GPS_TRACK_REF, "GPSTrackRef" },
        { ExifInterface.TAG_GPS_VERSION_ID, "GPSVersionID" },
        { ExifInterface.TAG_IMAGE_DESCRIPTION, "ImageDescription" },
        { ExifInterface.TAG_IMAGE_LENGTH, "ImageLength" },
        { ExifInterface.TAG_IMAGE_UNIQUE_ID, "ImageUniqueID" },
        { ExifInterface.TAG_IMAGE_WIDTH, "ImageWidth" },
        { ExifInterface.TAG_INTEROPERABILITY_INDEX, "InteroperabilityIndex" },
        { ExifInterface.TAG_ISO_SPEED, "ISOSpeed" },
        { ExifInterface.TAG_ISO_SPEED_LATITUDE_YYY, "ISOSpeedLatitudeyyy" },
        { ExifInterface.TAG_ISO_SPEED_LATITUDE_ZZZ, "ISOSpeedLatitudezzz" },
        { ExifInterface.TAG_JPEG_INTERCHANGE_FORMAT, "JPEGInterchangeFormat" },
        { ExifInterface.TAG_JPEG_INTERCHANGE_FORMAT_LENGTH, "JPEGInterchangeFormatLength" },
        { ExifInterface.TAG_LIGHT_SOURCE, "LightSource" },
        { ExifInterface.TAG_MAKE, "Make" },
        { ExifInterface.TAG_MAKER_NOTE, "MakerNote" },
        { ExifInterface.TAG_MAX_APERTURE_VALUE, "MaxApertureValue" },
        { ExifInterface.TAG_METERING_MODE, "MeteringMode" },
        { ExifInterface.TAG_MODEL, "Model" },
        { ExifInterface.TAG_NEW_SUBFILE_TYPE, "NewSubfileType" },
        { ExifInterface.TAG_OECF, "OECF" },
        { ExifInterface.TAG_OFFSET_TIME, "OffsetTime" },
        { ExifInterface.TAG_OFFSET_TIME_DIGITIZED, "OffsetTimeDigitized" },
        { ExifInterface.TAG_OFFSET_TIME_ORIGINAL, "OffsetTimeOriginal" },
        { ExifInterface.TAG_ORF_ASPECT_FRAME, "ORFAspectFrame" },
        { ExifInterface.TAG_ORF_PREVIEW_IMAGE_LENGTH, "ORFPreviewImageLength" },
        { ExifInterface.TAG_ORF_PREVIEW_IMAGE_START, "ORFPreviewImageStart" },
        { ExifInterface.TAG_ORF_THUMBNAIL_IMAGE, "ORFThumbnailImage" },
        { ExifInterface.TAG_ORIENTATION, "Orientation" },
        { ExifInterface.TAG_PHOTOMETRIC_INTERPRETATION, "PhotometricInterpretation" },
        { ExifInterface.TAG_PIXEL_X_DIMENSION, "PixelXDimension" },
        { ExifInterface.TAG_PIXEL_Y_DIMENSION, "PixelYDimension" },
        { ExifInterface.TAG_PLANAR_CONFIGURATION, "PlanarConfiguration" },
        { ExifInterface.TAG_PRIMARY_CHROMATICITIES, "PrimaryChromaticities" },
        { ExifInterface.TAG_RECOMMENDED_EXPOSURE_INDEX, "RecommendedExposureIndex" },
        { ExifInterface.TAG_REFERENCE_BLACK_WHITE, "ReferenceBlackWhite" },
        { ExifInterface.TAG_RELATED_SOUND_FILE, "RelatedSoundFile" },
        { ExifInterface.TAG_RESOLUTION_UNIT, "ResolutionUnit" },
        { ExifInterface.TAG_ROWS_PER_STRIP, "RowsPerStrip" },
        { ExifInterface.TAG_RW2_ISO, "RW2ISO" },
        { ExifInterface.TAG_RW2_JPG_FROM_RAW, "RW2JpgFromRaw" },
        { ExifInterface.TAG_RW2_SENSOR_BOTTOM_BORDER, "RW2SensorBottomBorder" },
        { ExifInterface.TAG_RW2_SENSOR_LEFT_BORDER, "RW2SensorLeftBorder" },
        { ExifInterface.TAG_RW2_SENSOR_RIGHT_BORDER, "RW2SensorRightBorder" },
        { ExifInterface.TAG_RW2_SENSOR_TOP_BORDER, "RW2SensorTopBorder" },
        { ExifInterface.TAG_SAMPLES_PER_PIXEL, "SamplesPerPixel" },
        { ExifInterface.TAG_SATURATION, "Saturation" },
        { ExifInterface.TAG_SCENE_CAPTURE_TYPE, "SceneCaptureType" },
        { ExifInterface.TAG_SCENE_TYPE, "SceneType" },
        { ExifInterface.TAG_SENSING_METHOD, "SensingMethod" },
        { ExifInterface.TAG_SENSITIVITY_TYPE, "SensitivityType" },
        { ExifInterface.TAG_SHARPNESS, "Sharpness" },
        { ExifInterface.TAG_SHUTTER_SPEED_VALUE, "ShutterSpeedValue" },
        { ExifInterface.TAG_SOFTWARE, "Software" },
        { ExifInterface.TAG_SPATIAL_FREQUENCY_RESPONSE, "SpatialFrequencyResponse" },
        { ExifInterface.TAG_SPECTRAL_SENSITIVITY, "SpectralSensitivity" },
        { ExifInterface.TAG_STANDARD_OUTPUT_SENSITIVITY, "StandardOutputSensitivity" },
        { ExifInterface.TAG_STRIP_BYTE_COUNTS, "StripByteCounts" },
        { ExifInterface.TAG_STRIP_OFFSETS, "StripOffsets" },
        { ExifInterface.TAG_SUBFILE_TYPE, "SubfileType" },
        { ExifInterface.TAG_SUBJECT_AREA, "SubjectArea" },
        { ExifInterface.TAG_SUBJECT_DISTANCE, "SubjectDistance" },
        { ExifInterface.TAG_SUBJECT_DISTANCE_RANGE, "SubjectDistanceRange" },
        { ExifInterface.TAG_SUBJECT_LOCATION, "SubjectLocation" },
        { ExifInterface.TAG_SUBSEC_TIME, "SubSecTime" },
        { ExifInterface.TAG_SUBSEC_TIME_DIGITIZED, "SubSecTimeDigitized" },
        { ExifInterface.TAG_SUBSEC_TIME_ORIGINAL, "SubSecTimeOriginal" },
        { ExifInterface.TAG_THUMBNAIL_IMAGE_LENGTH, "ThumbnailImageLength" },
        { ExifInterface.TAG_THUMBNAIL_IMAGE_WIDTH, "ThumbnailImageWidth" },
        { ExifInterface.TAG_TRANSFER_FUNCTION, "TransferFunction" },
        { ExifInterface.TAG_USER_COMMENT, "UserComment" },
        { ExifInterface.TAG_WHITE_BALANCE, "WhiteBalance" },
        { ExifInterface.TAG_WHITE_POINT, "WhitePoint" },
        { ExifInterface.TAG_X_RESOLUTION, "XResolution" },
        { ExifInterface.TAG_Y_CB_CR_COEFFICIENTS, "YCbCrCoefficients" },
        { ExifInterface.TAG_Y_CB_CR_POSITIONING, "YCbCrPositioning" },
        { ExifInterface.TAG_Y_CB_CR_SUB_SAMPLING, "YCbCrSubSampling" },
        { ExifInterface.TAG_Y_RESOLUTION, "YResolution" }
    };

    // Note: We avoid temporary files for EXIF writes. When we transform pixels (resize/crop),
    // we recompress JPEG in-memory and update EXIF info only in the returned JSON, not in the bytes.

    private void finishSampleCapture() {
        synchronized (captureLock) {
            pendingSampleCaptures--;
        }
        endOperation("captureSample");
        maybePerformPendingViewportRebind();
    }

    public void captureSample(int quality, final boolean mirrorFrontCamera) {
        if (IsOperationRunning("captureSample")) {
            Log.d(TAG, "captureSample: Ignored because stop is pending");
            return;
        }

        final ImageCapture capture;
        synchronized (captureLock) {
            capture = viewportRebindInFlight ? null : sampleImageCapture;
            if (capture != null) {
                pendingSampleCaptures++;
            }
        }
        if (capture == null) {
            endOperation("captureSample");
            if (listener != null) {
                listener.onSampleTakenError("Camera not ready");
            }
            return;
        }
        Log.d(TAG, "captureSample: Starting sample capture with quality: " + quality + ", mirrorFrontCamera: " + mirrorFrontCamera);

        boolean dispatched = false;
        try {
            capture.takePicture(
                cameraExecutor,
                new ImageCapture.OnImageCapturedCallback() {
                    @Override
                    public void onError(@NonNull ImageCaptureException exception) {
                        Log.e(TAG, "captureSample: Sample capture failed", exception);
                        try {
                            if (listener != null) {
                                listener.onSampleTakenError("Sample capture failed: " + exception.getMessage());
                            }
                        } finally {
                            finishSampleCapture();
                        }
                    }

                    @Override
                    public void onCaptureSuccess(@NonNull ImageProxy image) {
                        //noinspection TryFinallyCanBeTryWithResources
                        try {
                            // Convert ImageProxy to byte array
                            byte[] bytes = imageProxyToByteArray(image);
                            if (shouldMirrorFrontCamera(mirrorFrontCamera)) {
                                Bitmap bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                                if (bitmap != null) {
                                    Bitmap mirrored = mirrorBitmapHorizontally(bitmap);
                                    ByteArrayOutputStream stream = new ByteArrayOutputStream();
                                    mirrored.compress(Bitmap.CompressFormat.JPEG, quality, stream);
                                    bytes = stream.toByteArray();
                                    if (mirrored != bitmap) {
                                        try {
                                            bitmap.recycle();
                                        } catch (Exception ignore) {}
                                    }
                                }
                            }
                            String base64 = Base64.encodeToString(bytes, Base64.NO_WRAP);

                            if (listener != null) {
                                listener.onSampleTaken(base64);
                            }
                        } catch (Exception e) {
                            Log.e(TAG, "captureSample: Error processing sample", e);
                            if (listener != null) {
                                listener.onSampleTakenError("Error processing sample: " + e.getMessage());
                            }
                        } finally {
                            try {
                                image.close();
                            } finally {
                                finishSampleCapture();
                            }
                        }
                    }
                }
            );

            dispatched = true;
        } catch (Exception e) {
            Log.e(TAG, "captureSample: Failed to start sample capture", e);
            if (listener != null) {
                listener.onSampleTakenError("Sample capture failed: " + e.getMessage());
            }
        } finally {
            if (!dispatched) {
                finishSampleCapture();
            }
        }
    }

    private byte[] imageProxyToByteArray(ImageProxy image) {
        ImageProxy.PlaneProxy[] planes = image.getPlanes();
        ByteBuffer buffer = planes[0].getBuffer();
        byte[] bytes = new byte[buffer.remaining()];
        buffer.get(bytes);
        return bytes;
    }

    private Bitmap cropBitmapToMatchPreview(Bitmap image) {
        if (previewContainer == null || previewView == null) {
            return image;
        }
        int containerWidth = previewContainer.getWidth();
        int containerHeight = previewContainer.getHeight();
        if (containerWidth == 0 || containerHeight == 0) {
            return image;
        }
        // Compute preview aspect based on actual camera content bounds
        Rect bounds = getActualCameraBounds();
        int previewW = Math.max(1, bounds.width());
        int previewH = Math.max(1, bounds.height());

        // Check if device physical orientation differs from UI orientation
        int rotation = lastCaptureRotation != -1 ? lastCaptureRotation : getRotationFromAccelerometer();
        boolean physicalInLandscape = rotation == android.view.Surface.ROTATION_90 || rotation == android.view.Surface.ROTATION_270;
        boolean previewIsPortrait = previewH > previewW;

        // If physical orientation doesn't match preview orientation swap ratio
        if (physicalInLandscape == previewIsPortrait) {
            int temp = previewW;
            previewW = previewH;
            previewH = temp;
        }

        float previewRatio = (float) previewW / (float) previewH;

        int imgW = image.getWidth();
        int imgH = image.getHeight();
        float imgRatio = (float) imgW / (float) imgH;

        int targetW = imgW;
        int targetH = imgH;
        if (imgRatio > previewRatio) {
            // Image wider than preview: crop width
            targetW = Math.round(imgH * previewRatio);
        } else if (imgRatio < previewRatio) {
            // Image taller than preview: crop height
            targetH = Math.round(imgW / previewRatio);
        }
        int x = Math.max(0, (imgW - targetW) / 2);
        int y = Math.max(0, (imgH - targetH) / 2);
        try {
            return Bitmap.createBitmap(image, x, y, Math.min(targetW, imgW - x), Math.min(targetH, imgH - y));
        } catch (Exception ignore) {
            return image;
        }
    }

    // not working for xiaomi https://xiaomi.eu/community/threads/mi-11-ultra-unable-to-access-camera-lenses-in-apps-camera2-api.61456/
    @OptIn(markerClass = ExperimentalCamera2Interop.class)
    public static List<app.capgo.capacitor.camera.preview.model.CameraDevice> getAvailableDevicesStatic(Context context) {
        Log.d(TAG, "=== Starting Camera Enumeration ===");
        List<app.capgo.capacitor.camera.preview.model.CameraDevice> devices = new ArrayList<>();
        try {
            ListenableFuture<ProcessCameraProvider> cameraProviderFuture = ProcessCameraProvider.getInstance(context);
            ProcessCameraProvider cameraProvider = cameraProviderFuture.get();
            CameraManager cameraManager = (CameraManager) context.getSystemService(Context.CAMERA_SERVICE);

            List<CameraInfo> availableCameras = cameraProvider.getAvailableCameraInfos();

            for (CameraInfo cameraInfo : availableCameras) {
                String logicalCameraId = Camera2CameraInfo.from(cameraInfo).getCameraId();
                String position = isBackCamera(cameraInfo) ? "rear" : "front";

                // Add logical camera
                ZoomState zoomState = cameraInfo.getZoomState().getValue();
                float minZoom = zoomState != null ? zoomState.getMinZoomRatio() : 1.0f;
                float maxZoom = zoomState != null ? zoomState.getMaxZoomRatio() : 1.0f;

                // Determine device type by analyzing camera characteristics
                String deviceType = "wideAngle";
                float focalLength = 4.25f;

                try {
                    CameraCharacteristics characteristics = cameraManager.getCameraCharacteristics(logicalCameraId);
                    float[] focalLengths = characteristics.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS);
                    android.util.SizeF sensorSize = characteristics.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE);

                    if (focalLengths != null && focalLengths.length > 0) {
                        focalLength = focalLengths[0];

                        // Calculate FOV to determine camera type
                        if (sensorSize != null && sensorSize.getWidth() > 0) {
                            double fov = 2 * Math.toDegrees(Math.atan(sensorSize.getWidth() / (2 * focalLength)));
                            if (fov > 90) {
                                deviceType = "ultraWide";
                            } else if (fov < 40) {
                                deviceType = "telephoto";
                            }
                        } else {
                            // Fallback: classify by focal length alone
                            if (focalLength < 3.0f) {
                                deviceType = "ultraWide";
                            } else if (focalLength > 5.0f) {
                                deviceType = "telephoto";
                            }
                        }
                    }
                } catch (CameraAccessException e) {
                    Log.e(TAG, "Failed to get characteristics for " + logicalCameraId, e);
                }
                List<LensInfo> logicalLenses = new ArrayList<>();
                logicalLenses.add(new LensInfo(focalLength, deviceType, 1.0f, maxZoom));

                String label = "Logical " + deviceType + " (" + position + ")";

                devices.add(
                    new app.capgo.capacitor.camera.preview.model.CameraDevice(
                        logicalCameraId,
                        label,
                        position,
                        logicalLenses,
                        minZoom,
                        maxZoom,
                        true
                    )
                );
                Log.d(TAG, "Added logical camera: " + logicalCameraId + " zoom: " + minZoom + "-" + maxZoom);

                // Get and add physical cameras
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    Set<CameraInfo> physicalCameraInfos = cameraInfo.getPhysicalCameraInfos();
                    Log.d(TAG, "Physical camera count from CameraX: " + physicalCameraInfos.size());

                    if (physicalCameraInfos.isEmpty()) {
                        Log.w(TAG, "No physical cameras exposed through CameraX for " + logicalCameraId);

                        // Try to get physical IDs from CameraManager
                        try {
                            CameraCharacteristics chars = cameraManager.getCameraCharacteristics(logicalCameraId);
                            Set<String> physicalIds = chars.getPhysicalCameraIds();
                            Log.d(TAG, "CameraManager reports " + physicalIds.size() + " physical cameras for " + logicalCameraId);
                            for (String pid : physicalIds) {
                                Log.d(TAG, "  Physical camera ID: " + pid);
                            }
                        } catch (CameraAccessException e) {
                            Log.e(TAG, "Failed to get characteristics", e);
                        }
                        continue;
                    }

                    for (CameraInfo physicalCameraInfo : physicalCameraInfos) {
                        String physicalId = Camera2CameraInfo.from(physicalCameraInfo).getCameraId();
                        Log.d(TAG, "Processing physical camera: " + physicalId);

                        if (physicalId.equals(logicalCameraId)) {
                            Log.d(TAG, "Skipping - same as logical ID");
                            continue;
                        }

                        try {
                            CameraCharacteristics characteristics = cameraManager.getCameraCharacteristics(physicalId);
                            String physicalDeviceType = "wideAngle";
                            float[] focalLengths = characteristics.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS);
                            android.util.SizeF sensorSize = characteristics.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE);

                            Log.d(TAG, "  Focal lengths: " + (focalLengths != null ? Arrays.toString(focalLengths) : "null"));
                            Log.d(
                                TAG,
                                "  Sensor size: " + (sensorSize != null ? sensorSize.getWidth() + "x" + sensorSize.getHeight() : "null")
                            );

                            if (focalLengths != null && focalLengths.length > 0 && sensorSize != null && sensorSize.getWidth() > 0) {
                                double fov = 2 * Math.toDegrees(Math.atan(sensorSize.getWidth() / (2 * focalLengths[0])));
                                Log.d(TAG, "  Calculated FOV: " + fov);
                                if (fov > 90) physicalDeviceType = "ultraWide";
                                else if (fov < 40) physicalDeviceType = "telephoto";
                            } else if (focalLengths != null && focalLengths.length > 0) {
                                if (focalLengths[0] < 3.0f) physicalDeviceType = "ultraWide";
                                else if (focalLengths[0] > 5.0f) physicalDeviceType = "telephoto";
                            }

                            float physicalMinZoom = 1.0f;
                            float physicalMaxZoom = 1.0f;
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                                android.util.Range<Float> zoomRange = characteristics.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE);
                                if (zoomRange != null) {
                                    physicalMinZoom = zoomRange.getLower();
                                    physicalMaxZoom = zoomRange.getUpper();
                                }
                            }
                            float physicalFocalLength = focalLengths != null && focalLengths.length > 0 ? focalLengths[0] : 4.25f;
                            String physicalLabel = "Physical " + physicalDeviceType + " (" + position + ")";
                            List<LensInfo> physicalLenses = new ArrayList<>();
                            physicalLenses.add(new LensInfo(physicalFocalLength, physicalDeviceType, 1.0f, physicalMaxZoom));

                            devices.add(
                                new app.capgo.capacitor.camera.preview.model.CameraDevice(
                                    physicalId,
                                    physicalLabel,
                                    position,
                                    physicalLenses,
                                    physicalMinZoom,
                                    physicalMaxZoom,
                                    false
                                )
                            );
                            Log.d(TAG, "Added physical camera: " + physicalId + " (" + physicalDeviceType + ")");
                        } catch (CameraAccessException e) {
                            Log.e(TAG, "Failed to access characteristics for physical camera " + physicalId, e);
                        }
                    }
                }
            }

            Log.d(TAG, "=== Enumeration Complete: " + devices.size() + " cameras ===");
            updateEnumeratedDeviceCache(devices);
            return devices;
        } catch (Exception e) {
            Log.e(TAG, "getAvailableDevicesStatic: Error getting devices", e);
            return Collections.emptyList();
        }
    }

    private static void updateEnumeratedDeviceCache(List<app.capgo.capacitor.camera.preview.model.CameraDevice> devices) {
        Map<String, app.capgo.capacitor.camera.preview.model.CameraDevice> newCache = new ConcurrentHashMap<>();
        for (app.capgo.capacitor.camera.preview.model.CameraDevice device : devices) {
            newCache.put(device.getDeviceId(), device);
        }
        enumeratedDeviceCache = newCache;
    }

    public static ZoomFactors getZoomFactorsStatic() {
        try {
            // For static method, return default zoom factors
            // We can try to detect if ultra-wide is available by checking device list

            float minZoom = 1.0f;
            float maxZoom = 10.0f;

            Log.d(TAG, "getZoomFactorsStatic: Final range - minZoom: " + minZoom + ", maxZoom: " + maxZoom);
            LensInfo defaultLens = new LensInfo(4.25f, "wideAngle", 1.0f, 1.0f);
            return new ZoomFactors(minZoom, maxZoom, 1.0f, defaultLens);
        } catch (Exception e) {
            Log.e(TAG, "getZoomFactorsStatic: Error getting zoom factors", e);
            LensInfo defaultLens = new LensInfo(4.25f, "wideAngle", 1.0f, 1.0f);
            return new ZoomFactors(1.0f, 10.0f, 1.0f, defaultLens);
        }
    }

    public ZoomFactors getZoomFactors() {
        if (camera == null) {
            return getZoomFactorsStatic();
        }

        try {
            // Get the current zoom from active camera
            float currentZoom = Objects.requireNonNull(camera.getCameraInfo().getZoomState().getValue()).getZoomRatio();
            float minZoom = camera.getCameraInfo().getZoomState().getValue().getMinZoomRatio();
            float maxZoom = camera.getCameraInfo().getZoomState().getValue().getMaxZoomRatio();

            Log.d(TAG, "getZoomFactors: Combined range - minZoom: " + minZoom + ", maxZoom: " + maxZoom + ", currentZoom: " + currentZoom);

            return new ZoomFactors(minZoom, maxZoom, currentZoom, getCurrentLensInfo());
        } catch (Exception e) {
            Log.e(TAG, "getZoomFactors: Error getting zoom factors", e);
            return new ZoomFactors(1.0f, 1.0f, 1.0f, getCurrentLensInfo());
        }
    }

    private LensInfo getCurrentLensInfo() {
        if (camera == null) {
            return new LensInfo(4.25f, "wideAngle", 1.0f, 1.0f);
        }

        try {
            float currentZoom = Objects.requireNonNull(camera.getCameraInfo().getZoomState().getValue()).getZoomRatio();

            // Determine device type based on zoom capabilities
            String deviceType = "wideAngle";
            float baseZoomRatio = 1.0f;

            float digitalZoom = currentZoom / baseZoomRatio;

            return new LensInfo(4.25f, deviceType, baseZoomRatio, digitalZoom);
        } catch (Exception e) {
            Log.e(TAG, "getCurrentLensInfo: Error getting lens info", e);
            return new LensInfo(4.25f, "wideAngle", 1.0f, 1.0f);
        }
    }

    public void setZoom(float zoomRatio) throws Exception {
        if (camera == null) {
            throw new Exception("Camera not initialized");
        }

        Log.d(TAG, "setZoom: Requested zoom ratio: " + zoomRatio);

        // Just let CameraX handle everything - it should automatically switch lenses
        try {
            ZoomFactors zoomFactors = getZoomFactors();

            if (zoomRatio < zoomFactors.getMin()) {
                zoomRatio = zoomFactors.getMin();
            } else if (zoomRatio > zoomFactors.getMax()) {
                zoomRatio = zoomFactors.getMax();
            }

            camera.getCameraControl().setZoomRatio(zoomRatio);
            if (sessionConfig != null) {
                sessionConfig.setTargetZoom(zoomRatio);
            }
            // Note: autofocus is intentionally not triggered on zoom because it's done by CameraX
        } catch (Exception e) {
            Log.e(TAG, "Failed to set zoom: " + e.getMessage());
            throw e;
        }
    }

    public void setFocus(float x, float y) throws Exception {
        // Ignore focus if capture/stop is in progress or view is gone
        synchronized (captureLock) {
            if (isCapturingPhoto || stopRequested) {
                Log.d(TAG, "setFocus: Ignored because capture/stop in progress");
                return;
            }
        }
        if (!isRunning || camera == null || previewView == null || previewContainer == null) {
            Log.d(TAG, "setFocus: Ignored because camera/view not ready or not running");
            return;
        }
        // Validate that coordinates are within bounds (0-1 range)
        if (x < 0f || x > 1f || y < 0f || y > 1f) {
            Log.w(TAG, "setFocus: Coordinates out of bounds - x: " + x + ", y: " + y);
            throw new Exception("Focus coordinates must be between 0 and 1");
        }

        // Cancel any ongoing focus operation
        if (currentFocusFuture != null && !currentFocusFuture.isDone()) {
            Log.d(TAG, "setFocus: Cancelling previous focus operation");
            currentFocusFuture.cancel(true);
        }

        //If locked don't auto adjust exposure
        if (!"LOCK".equals(currentExposureMode)) {
            // Reset exposure compensation to 0 on tap-to-focus
            try {
                ExposureState state = camera.getCameraInfo().getExposureState();
                Range<Integer> range = state.getExposureCompensationRange();
                int zeroIdx = 0;
                if (!range.contains(0)) {
                    // Choose the closest index to 0 if 0 is not available
                    zeroIdx = Math.abs(range.getLower()) < Math.abs(range.getUpper()) ? range.getLower() : range.getUpper();
                }
                camera.getCameraControl().setExposureCompensationIndex(zeroIdx);
            } catch (Exception e) {
                Log.w(TAG, "setFocus: Failed to reset exposure compensation to 0", e);
            }
        }

        int viewWidth = previewView.getWidth();
        int viewHeight = previewView.getHeight();

        if (viewWidth <= 0 || viewHeight <= 0) {
            throw new Exception("Preview view has invalid dimensions: " + viewWidth + "x" + viewHeight);
        }

        MeteringPointFactory factory = previewView.getMeteringPointFactory();
        MeteringPoint point = factory.createPoint(x * viewWidth, y * viewHeight);

        // Create focus and metering action (resets after time to allow for auto focusing on movement later)
        FocusMeteringAction action = new FocusMeteringAction.Builder(
            point,
            FocusMeteringAction.FLAG_AF | FocusMeteringAction.FLAG_AE
        ).build();

        if (IsOperationRunning("setFocus")) {
            Log.d(TAG, "setFocus: Ignored because stop is pending");
            return;
        }

        // Only show focus indicator after validation passes and operation is accepted
        float indicatorX = x * viewWidth;
        float indicatorY = y * viewHeight;
        long indicatorToken = focusIndicatorAnimationId;
        try {
            indicatorToken = showFocusIndicator(indicatorX, indicatorY);
        } catch (Exception ignore) {
            // If we can't show the indicator (e.g., view is gone), still proceed with metering
        }

        ListenableFuture<FocusMeteringResult> future = null;
        boolean dispatched = false;
        try {
            future = camera.getCameraControl().startFocusAndMetering(action);
            currentFocusFuture = future;
            dispatched = true;

            final ListenableFuture<FocusMeteringResult> capturedFuture = future;
            final long tokenForListener = indicatorToken;
            future.addListener(() -> {
                try {
                    FocusMeteringResult result = capturedFuture.get();
                } catch (Exception e) {
                    // Handle cancellation gracefully - this is expected when rapid taps occur
                    if (
                        e.getMessage() != null &&
                        (e.getMessage().contains("Cancelled by another startFocusAndMetering") ||
                            e.getMessage().contains("OperationCanceledException") ||
                            e.getClass().getSimpleName().contains("OperationCanceledException"))
                    ) {
                        Log.d(TAG, "Focus operation was cancelled by a newer focus request");
                    } else {
                        Log.e(TAG, "Error during focus: " + e.getMessage());
                    }
                } finally {
                    if (currentFocusFuture == capturedFuture && currentFocusFuture.isDone()) {
                        currentFocusFuture = null;
                    }
                    hideFocusIndicator(tokenForListener);
                    endOperation("setFocus");
                }
            }, ContextCompat.getMainExecutor(context));
        } catch (Exception e) {
            currentFocusFuture = null;
            Log.e(TAG, "Failed to set focus: " + e.getMessage());
            throw e;
        } finally {
            if (!dispatched) {
                if (currentFocusFuture == future) {
                    currentFocusFuture = null;
                }
                hideFocusIndicator(indicatorToken);
                endOperation("setFocus");
            }
        }
    }

    // ===================== Exposure APIs =====================
    public java.util.List<String> getExposureModes() {
        return Arrays.asList("LOCK", "CONTINUOUS");
    }

    public String getExposureMode() {
        return currentExposureMode;
    }

    @OptIn(markerClass = ExperimentalCamera2Interop.class)
    public void setExposureMode(String mode) throws Exception {
        if (mode == null) {
            throw new Exception("mode is required");
        }
        String normalized = mode.toUpperCase(Locale.US);
        if (!"LOCK".equals(normalized) && !"CONTINUOUS".equals(normalized)) {
            throw new Exception("Unsupported exposure mode: " + mode);
        }
        final String modeToApply = normalized;
        mainExecutor.execute(() -> {
            try {
                applyExposureMode(modeToApply);
                currentExposureMode = modeToApply;
            } catch (Exception e) {
                Log.e(TAG, "setExposureMode: Failed to apply mode", e);
            }
        });
    }

    @OptIn(markerClass = ExperimentalCamera2Interop.class)
    private void applyExposureMode(String normalized) throws Exception {
        if (camera == null) {
            throw new Exception("Camera not initialized");
        }

        Camera2CameraControl c2 = Camera2CameraControl.from(camera.getCameraControl());
        switch (normalized) {
            case "LOCK": {
                CaptureRequestOptions opts = new CaptureRequestOptions.Builder()
                    .setCaptureRequestOption(CaptureRequest.CONTROL_AE_LOCK, true)
                    .setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                    .build();
                c2.setCaptureRequestOptions(opts);
                break;
            }
            case "CONTINUOUS": {
                CaptureRequestOptions opts = new CaptureRequestOptions.Builder()
                    .setCaptureRequestOption(CaptureRequest.CONTROL_AE_LOCK, false)
                    .setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                    .build();
                c2.setCaptureRequestOptions(opts);
                break;
            }
            default:
                throw new Exception("Unsupported exposure mode: " + normalized);
        }
    }

    // ===================== White Balance APIs =====================
    public java.util.List<String> getWhiteBalanceModes() {
        if (camera == null) {
            return Arrays.asList("LOCK", "CONTINUOUS");
        }

        java.util.List<String> modes = new java.util.ArrayList<>();
        try {
            Camera2CameraInfo c2Info = Camera2CameraInfo.from(camera.getCameraInfo());
            int[] available = c2Info.getCameraCharacteristic(CameraCharacteristics.CONTROL_AWB_AVAILABLE_MODES);
            Boolean lockAvailable = c2Info.getCameraCharacteristic(CameraCharacteristics.CONTROL_AWB_LOCK_AVAILABLE);

            if (available != null) {
                for (int awbMode : available) {
                    if (awbMode == CaptureRequest.CONTROL_AWB_MODE_AUTO && !modes.contains("CONTINUOUS")) {
                        modes.add("CONTINUOUS");
                    }
                }
            }
            if (Boolean.TRUE.equals(lockAvailable) && !modes.contains("LOCK")) {
                modes.add("LOCK");
            }
        } catch (Exception e) {
            Log.w(TAG, "getWhiteBalanceModes: Failed to query capabilities, using defaults", e);
            return Arrays.asList("LOCK", "CONTINUOUS");
        }

        if (modes.isEmpty()) {
            return Arrays.asList("LOCK", "CONTINUOUS");
        }
        return modes;
    }

    public String getWhiteBalanceMode() {
        return currentWhiteBalanceMode;
    }

    @OptIn(markerClass = ExperimentalCamera2Interop.class)
    public void setWhiteBalanceMode(String mode) throws Exception {
        if (mode == null) {
            throw new Exception("mode is required");
        }
        String normalized = mode.toUpperCase(Locale.US);
        if ("CUSTOM".equals(normalized)) {
            throw new Exception("CUSTOM white balance is not supported; manual gains are not yet exposed");
        }
        if (!"LOCK".equals(normalized) && !"AUTO".equals(normalized) && !"CONTINUOUS".equals(normalized)) {
            throw new Exception("Unsupported white balance mode: " + mode);
        }
        final String modeToApply = normalized;
        mainExecutor.execute(() -> {
            try {
                applyWhiteBalanceMode(modeToApply);
                currentWhiteBalanceMode = modeToApply;
            } catch (Exception e) {
                Log.e(TAG, "setWhiteBalanceMode: Failed to apply mode", e);
            }
        });
    }

    @OptIn(markerClass = ExperimentalCamera2Interop.class)
    private void applyWhiteBalanceMode(String normalized) throws Exception {
        if (camera == null) {
            throw new Exception("Camera not initialized");
        }

        Camera2CameraControl c2 = Camera2CameraControl.from(camera.getCameraControl());
        switch (normalized) {
            case "LOCK": {
                CaptureRequestOptions opts = new CaptureRequestOptions.Builder()
                    .setCaptureRequestOption(CaptureRequest.CONTROL_AWB_LOCK, true)
                    .setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_AUTO)
                    .build();
                c2.setCaptureRequestOptions(opts);
                break;
            }
            case "AUTO":
            case "CONTINUOUS": {
                CaptureRequestOptions opts = new CaptureRequestOptions.Builder()
                    .setCaptureRequestOption(CaptureRequest.CONTROL_AWB_LOCK, false)
                    .setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_AUTO)
                    .build();
                c2.setCaptureRequestOptions(opts);
                break;
            }
            default:
                throw new Exception("Unsupported white balance mode: " + normalized);
        }
    }

    private void reapplyCameraControlModes() {
        if (camera == null) {
            return;
        }
        try {
            applyExposureMode(currentExposureMode);
        } catch (Exception e) {
            Log.w(TAG, "reapplyCameraControlModes: Failed to reapply exposure mode", e);
        }
        try {
            applyWhiteBalanceMode(currentWhiteBalanceMode);
        } catch (Exception e) {
            Log.w(TAG, "reapplyCameraControlModes: Failed to reapply white balance mode", e);
        }
    }

    private void restoreCameraControlStateAfterRebind(Integer exposureCompensationIndex) {
        if (camera == null) {
            return;
        }
        if (exposureCompensationIndex != null) {
            try {
                ExposureState state = camera.getCameraInfo().getExposureState();
                Range<Integer> range = state.getExposureCompensationRange();
                int idx = exposureCompensationIndex;
                if (idx < range.getLower()) {
                    idx = range.getLower();
                }
                if (idx > range.getUpper()) {
                    idx = range.getUpper();
                }
                camera.getCameraControl().setExposureCompensationIndex(idx);
            } catch (Exception e) {
                Log.w(TAG, "restoreCameraControlStateAfterRebind: Failed to restore exposure compensation", e);
            }
        } else {
            resetExposureCompensationToDefault();
        }
        reapplyCameraControlModes();
        if (torchRequested) {
            try {
                camera.getCameraControl().enableTorch(true);
            } catch (Exception e) {
                Log.w(TAG, "restoreCameraControlStateAfterRebind: Failed to restore torch", e);
            }
        }
    }

    public float[] getExposureCompensationRange() throws Exception {
        if (camera == null) {
            throw new Exception("Camera not initialized");
        }
        ExposureState state = camera.getCameraInfo().getExposureState();
        Range<Integer> idxRange = state.getExposureCompensationRange();
        Rational step = state.getExposureCompensationStep();
        float evStep = (float) step.getNumerator() / (float) step.getDenominator();
        float min = idxRange.getLower() * evStep;
        float max = idxRange.getUpper() * evStep;
        return new float[] { min, max, evStep };
    }

    public float getExposureCompensation() throws Exception {
        if (camera == null) {
            throw new Exception("Camera not initialized");
        }
        ExposureState state = camera.getCameraInfo().getExposureState();
        int idx = state.getExposureCompensationIndex();
        Rational step = state.getExposureCompensationStep();
        float evStep = (float) step.getNumerator() / (float) step.getDenominator();
        return idx * evStep;
    }

    public void setExposureCompensation(float ev) throws Exception {
        if (camera == null) {
            throw new Exception("Camera not initialized");
        }
        ExposureState state = camera.getCameraInfo().getExposureState();
        Range<Integer> idxRange = state.getExposureCompensationRange();
        Rational step = state.getExposureCompensationStep();
        float evStep = (float) step.getNumerator() / (float) step.getDenominator();
        if (evStep <= 0f) evStep = 1.0f;
        int idx = Math.round(ev / evStep);
        // clamp
        if (idx < idxRange.getLower()) idx = idxRange.getLower();
        if (idx > idxRange.getUpper()) idx = idxRange.getUpper();
        camera.getCameraControl().setExposureCompensationIndex(idx);
    }

    private void resetExposureCompensationToDefault() {
        if (camera == null) {
            return;
        }
        try {
            ExposureState state = camera.getCameraInfo().getExposureState();
            Range<Integer> range = state.getExposureCompensationRange();
            int neutralIdx = 0;
            if (!range.contains(0)) {
                int lower = range.getLower();
                int upper = range.getUpper();
                neutralIdx = Math.abs(lower) <= Math.abs(upper) ? lower : upper;
            }
            camera.getCameraControl().setExposureCompensationIndex(neutralIdx);
        } catch (Exception e) {
            Log.w(TAG, "resetExposureCompensationToDefault: Failed to reset exposure compensation", e);
        }
    }

    private void clearConfiguredVideoFrameRate() {
        configuredVideoFrameRate = null;
        configuredVideoFrameRateRange = null;
    }

    private Range<Integer>[] getAdvertisedFpsRanges() throws Exception {
        CameraManager manager = (CameraManager) context.getSystemService(Context.CAMERA_SERVICE);
        String cameraId = resolveActiveCameraIdForCharacteristics();
        CameraCharacteristics characteristics = manager.getCameraCharacteristics(cameraId);
        return characteristics.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES);
    }

    private Range<Integer> findAdvertisedFpsRangeForRate(int frameRate, Range<Integer>[] ranges) {
        if (ranges == null) {
            return null;
        }

        Range<Integer> containingRange = null;
        for (Range<Integer> range : ranges) {
            if (range.getLower() > frameRate || range.getUpper() < frameRate) {
                continue;
            }
            if (range.getLower().equals(range.getUpper()) && range.getLower() == frameRate) {
                return range;
            }
            containingRange = range;
        }
        return containingRange;
    }

    private Range<Integer> resolveConfiguredVideoFrameRateRange() {
        if (configuredVideoFrameRate == null) {
            return null;
        }
        try {
            Range<Integer>[] ranges = getAdvertisedFpsRanges();
            return findAdvertisedFpsRangeForRate(configuredVideoFrameRate, ranges);
        } catch (Exception e) {
            Log.w(TAG, "resolveConfiguredVideoFrameRateRange: Failed to resolve FPS range", e);
            return null;
        }
    }

    private void applyMirrorFrontCamera(boolean mirrorFrontCamera, Runnable onSuccess, java.util.function.Consumer<String> onError) {
        mainExecutor.execute(() -> {
            try {
                if (sessionConfig == null) {
                    throw new Exception("Camera session is not running");
                }
                if (currentRecording != null) {
                    throw new Exception("Cannot change mirror mode while recording is in progress");
                }
                if (sessionConfig.isMirrorFrontCamera() == mirrorFrontCamera) {
                    if (pendingRebindCallbacks.hasPending()) {
                        pendingRebindCallbacks.enqueueWhileRunning(onSuccess, onError, this::isSessionActive, REBIND_STOPPED_MESSAGE);
                        return;
                    }
                    onSuccess.run();
                    return;
                }
                final CameraSessionConfiguration config = sessionConfig;
                final boolean previousMirror = config.isMirrorFrontCamera();
                // Check and write under the stop lock so a stopped or stopping session never keeps an
                // override that was rejected; pause and screen-off reuse this config on resume.
                synchronized (operationLock) {
                    if (!isRunning || stopPending) {
                        throw new Exception(RecordingStartGuards.SESSION_STOPPED_MESSAGE);
                    }
                    config.setMirrorFrontCamera(mirrorFrontCamera);
                }
                if (config.isVideoModeEnabled() && cameraProvider != null) {
                    // Roll back on failure so a retry with the same value rebinds instead of skipping it.
                    java.util.function.Consumer<String> rollbackAndError = (message) -> {
                        if (sessionConfig != null && sessionConfig.isMirrorFrontCamera() == mirrorFrontCamera) {
                            sessionConfig.setMirrorFrontCamera(previousMirror);
                        }
                        onError.accept(message);
                    };
                    if (
                        pendingRebindCallbacks.enqueueWhileRunning(
                            onSuccess,
                            rollbackAndError,
                            this::isSessionActive,
                            REBIND_STOPPED_MESSAGE
                        )
                    ) {
                        bindCameraUseCases();
                    }
                    return;
                }
                if (!isSessionActive()) {
                    // A stop raced the write; restore the previous value before rejecting.
                    if (config.isMirrorFrontCamera() == mirrorFrontCamera) {
                        config.setMirrorFrontCamera(previousMirror);
                    }
                    throw new Exception(RecordingStartGuards.SESSION_STOPPED_MESSAGE);
                }
                onSuccess.run();
            } catch (Exception e) {
                onError.accept(e.getMessage());
            }
        });
    }

    private static final String REBIND_STOPPED_MESSAGE = "Camera session stopped before camera rebind completed";
    static final String FRAME_RATE_STOPPED_MESSAGE = "Camera session stopped before the video frame rate could be changed";

    private void rejectPendingFrameRateBindOnStop() {
        completePendingFrameRateBindError(REBIND_STOPPED_MESSAGE);
    }

    private void completePendingFrameRateBindSuccess() {
        pendingRebindCallbacks.completeSuccess();
    }

    private void completePendingFrameRateBindError(String message) {
        pendingRebindCallbacks.completeError(message);
    }

    @OptIn(markerClass = ExperimentalCamera2Interop.class)
    private Preview.Builder applyTargetFpsToPreviewBuilder(Preview.Builder builder) {
        Range<Integer> fpsRange = resolveConfiguredVideoFrameRateRange();
        if (fpsRange == null) {
            return builder;
        }

        Camera2Interop.Extender<Preview> extender = new Camera2Interop.Extender<>(builder);
        extender.setCaptureRequestOption(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, fpsRange);
        return builder;
    }

    @OptIn(markerClass = ExperimentalCamera2Interop.class)
    private VideoCapture.Builder<Recorder> applyTargetFpsToVideoCaptureBuilder(VideoCapture.Builder<Recorder> builder) {
        Range<Integer> fpsRange = resolveConfiguredVideoFrameRateRange();
        if (fpsRange == null) {
            return builder;
        }

        Camera2Interop.Extender<VideoCapture<Recorder>> extender = new Camera2Interop.Extender<>(builder);
        extender.setCaptureRequestOption(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, fpsRange);
        return builder;
    }

    private String resolveActiveCameraIdForCharacteristics() throws Exception {
        if (currentLogicalDeviceId != null) {
            return currentLogicalDeviceId;
        }
        if (camera != null) {
            return Camera2CameraInfo.from(camera.getCameraInfo()).getCameraId();
        }
        throw new Exception("Camera not initialized");
    }

    private List<Integer> frameRatesFromFpsRanges(Range<Integer>[] ranges) {
        TreeSet<Integer> rates = new TreeSet<>();
        int[] standardRates = new int[] { 24, 25, 30, 50, 60, 120 };

        if (ranges == null) {
            return new ArrayList<>();
        }

        for (Range<Integer> range : ranges) {
            int min = range.getLower();
            int max = range.getUpper();
            if (min == max) {
                rates.add(min);
                continue;
            }

            rates.add(min);
            rates.add(max);
            for (int standardRate : standardRates) {
                if (standardRate >= min && standardRate <= max) {
                    rates.add(standardRate);
                }
            }
        }

        return new ArrayList<>(rates);
    }

    public List<Integer> getSupportedVideoFrameRates() throws Exception {
        return frameRatesFromFpsRanges(getAdvertisedFpsRanges());
    }

    public int getVideoFrameRate() throws Exception {
        if (configuredVideoFrameRate != null) {
            return configuredVideoFrameRate;
        }
        return 30;
    }

    public void setVideoFrameRate(int frameRate, Runnable onSuccess, java.util.function.Consumer<String> onError) {
        mainExecutor.execute(() -> {
            Integer previousFrameRate = configuredVideoFrameRate;
            Range<Integer> previousRange = configuredVideoFrameRateRange;
            // A pending stop was already resolved by the plugin, so reject before the same-rate
            // shortcut or any state change; a not-yet-started session still stores the rate.
            if (isStopping()) {
                onError.accept(FRAME_RATE_STOPPED_MESSAGE);
                return;
            }
            try {
                if (currentRecording != null) {
                    throw new Exception("Cannot change video frame rate while recording");
                }
                if (frameRate <= 0) {
                    throw new Exception("frameRate must be greater than 0");
                }

                List<Integer> supportedRates = getSupportedVideoFrameRates();
                if (!supportedRates.contains(frameRate)) {
                    throw new Exception("Unsupported frame rate " + frameRate + ". Supported values: " + supportedRates);
                }

                Range<Integer> advertisedRange = findAdvertisedFpsRangeForRate(frameRate, getAdvertisedFpsRanges());
                if (advertisedRange == null) {
                    throw new Exception("Unsupported frame rate " + frameRate + " for the active camera");
                }

                // A later setVideoFrameRate can replace this request while a deferred rebind is pending.
                // Only report success if this request's rate is still the configured one after the bind.
                Runnable settleIfCurrent = () -> {
                    if (!RecordingStartGuards.frameRateMatches(configuredVideoFrameRate, frameRate)) {
                        onError.accept("Video frame rate request was superseded before the camera rebind completed");
                        return;
                    }
                    onSuccess.run();
                };

                boolean sameConfiguredRate =
                    java.util.Objects.equals(configuredVideoFrameRate, frameRate) &&
                    java.util.Objects.equals(configuredVideoFrameRateRange, advertisedRange);
                if (sameConfiguredRate && isRunning && cameraProvider != null) {
                    if (pendingRebindCallbacks.hasPending()) {
                        pendingRebindCallbacks.enqueueWhileRunning(settleIfCurrent, onError, this::isSessionActive, REBIND_STOPPED_MESSAGE);
                        return;
                    }
                    onSuccess.run();
                    return;
                }

                configuredVideoFrameRate = frameRate;
                configuredVideoFrameRateRange = advertisedRange;
                if (isRunning && cameraProvider != null) {
                    boolean stillRunning = pendingRebindCallbacks.enqueueWhileRunning(
                        settleIfCurrent,
                        (message) -> {
                            configuredVideoFrameRate = previousFrameRate;
                            configuredVideoFrameRateRange = previousRange;
                            onError.accept(message);
                        },
                        this::isSessionActive,
                        REBIND_STOPPED_MESSAGE
                    );
                    if (stillRunning) {
                        bindCameraUseCases();
                    }
                    return;
                }
                onSuccess.run();
            } catch (Exception e) {
                configuredVideoFrameRate = previousFrameRate;
                configuredVideoFrameRateRange = previousRange;
                onError.accept(e.getMessage());
            }
        });
    }

    private long showFocusIndicator(float x, float y) {
        // If preview is gone (e.g., stopping/closing), bail out safely
        if (previewContainer == null) {
            Log.w(TAG, "showFocusIndicator: previewContainer is null");
            return focusIndicatorAnimationId;
        }
        if (sessionConfig.getDisableFocusIndicator()) {
            return focusIndicatorAnimationId;
        }

        // Check if container has been laid out
        if (previewContainer.getWidth() == 0 || previewContainer.getHeight() == 0) {
            Log.w(TAG, "showFocusIndicator: previewContainer not laid out yet, posting to run after layout");
            previewContainer.post(() -> showFocusIndicator(x, y));
            return focusIndicatorAnimationId;
        }

        // Remove any existing focus indicators (ensure only one is visible)
        try {
            for (int i = previewContainer.getChildCount() - 1; i >= 0; i--) {
                View child = previewContainer.getChildAt(i);
                CharSequence desc = child.getContentDescription();
                if (desc != null && FOCUS_INDICATOR_TAG.contentEquals(desc)) {
                    // Cancel any running enter/exit animation so a new tap retargets cleanly
                    child.animate().cancel();
                    previewContainer.removeViewAt(i);
                }
            }
            if (focusIndicatorView != null) {
                focusIndicatorView.animate().cancel();
                ViewGroup parent = (ViewGroup) focusIndicatorView.getParent();
                if (parent != null) parent.removeView(focusIndicatorView);
                focusIndicatorView = null;
            }
        } catch (Exception ignore) {}

        // Create an elegant focus indicator
        FrameLayout container = new FrameLayout(context);
        int size = (int) (80 * context.getResources().getDisplayMetrics().density); // match iOS size
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(size, size);

        // Center the indicator on the touch point with bounds checking
        int containerWidth = previewContainer.getWidth();
        int containerHeight = previewContainer.getHeight();

        params.leftMargin = Math.max(0, Math.min((int) (x - (float) size / 2), containerWidth - size));
        params.topMargin = Math.max(0, Math.min((int) (y - (float) size / 2), containerHeight - size));

        // iOS Camera style: square with mid-edge ticks
        GradientDrawable border = new GradientDrawable();
        border.setShape(GradientDrawable.RECTANGLE);
        int stroke = (int) (2 * context.getResources().getDisplayMetrics().density);
        border.setStroke(stroke, Color.YELLOW);
        border.setCornerRadius(0);
        border.setColor(Color.TRANSPARENT);
        container.setBackground(border);

        // Add 4 tiny mid-edge ticks inside the square
        int tickLen = (int) (12 * context.getResources().getDisplayMetrics().density);
        // ticks should touch the sides
        // Top tick (perpendicular): vertical inward from top edge
        View topTick = new View(context);
        FrameLayout.LayoutParams topParams = new FrameLayout.LayoutParams(stroke, tickLen);
        topParams.leftMargin = (size - stroke) / 2;
        topParams.topMargin = stroke;
        topTick.setLayoutParams(topParams);
        topTick.setBackgroundColor(Color.YELLOW);
        container.addView(topTick);
        // Bottom tick (perpendicular): vertical inward from bottom edge
        View bottomTick = new View(context);
        FrameLayout.LayoutParams bottomParams = new FrameLayout.LayoutParams(stroke, tickLen);
        bottomParams.leftMargin = (size - stroke) / 2;
        bottomParams.topMargin = size - stroke - tickLen;
        bottomTick.setLayoutParams(bottomParams);
        bottomTick.setBackgroundColor(Color.YELLOW);
        container.addView(bottomTick);
        // Left tick (perpendicular): horizontal inward from left edge
        View leftTick = new View(context);
        FrameLayout.LayoutParams leftParams = new FrameLayout.LayoutParams(tickLen, stroke);
        leftParams.leftMargin = stroke;
        leftParams.topMargin = (size - stroke) / 2;
        leftTick.setLayoutParams(leftParams);
        leftTick.setBackgroundColor(Color.YELLOW);
        container.addView(leftTick);
        // Right tick (perpendicular): horizontal inward from right edge
        View rightTick = new View(context);
        FrameLayout.LayoutParams rightParams = new FrameLayout.LayoutParams(tickLen, stroke);
        rightParams.leftMargin = size - stroke - tickLen;
        rightParams.topMargin = (size - stroke) / 2;
        rightTick.setLayoutParams(rightParams);
        rightTick.setBackgroundColor(Color.YELLOW);
        container.addView(rightTick);

        container.setContentDescription(FOCUS_INDICATOR_TAG);
        focusIndicatorView = container;
        // Bump animation token; everything after this must validate against this token
        final long thisAnimationId = ++focusIndicatorAnimationId;
        final View thisIndicatorView = focusIndicatorView;

        // Start state for the entrance animation (static if system animations are disabled)
        final boolean animate = areSystemAnimationsEnabled();
        focusIndicatorView.setAlpha(animate ? 0f : 1f);
        focusIndicatorView.setScaleX(animate ? FOCUS_INDICATOR_START_SCALE : 1f);
        focusIndicatorView.setScaleY(animate ? FOCUS_INDICATOR_START_SCALE : 1f);
        focusIndicatorView.setVisibility(View.VISIBLE);

        // Ensure container doesn't intercept touch events
        container.setClickable(false);
        container.setFocusable(false);

        // Ensure the focus indicator has a high elevation for visibility
        focusIndicatorView.setElevation(10f);

        // Add to container first
        previewContainer.addView(focusIndicatorView, params);

        // Fix z-ordering: ensure focus indicator is always on top
        focusIndicatorView.bringToFront();

        // Force a layout pass to ensure the view is properly positioned
        previewContainer.requestLayout();

        // Short ease-out scale + fade in, matching the iOS focus box
        focusIndicatorShownAtMs = SystemClock.uptimeMillis();
        if (animate) {
            thisIndicatorView
                .animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(FOCUS_INDICATOR_ENTER_MS)
                .setInterpolator(new PathInterpolator(0.23f, 1f, 0.32f, 1f))
                .withEndAction(() -> {
                    // Run an exit that was requested while the entrance was still playing
                    // (e.g. with a large system animator duration scale)
                    Object pendingExit = thisIndicatorView.getTag();
                    thisIndicatorView.setTag(FOCUS_INDICATOR_ENTRANCE_DONE);
                    if (pendingExit instanceof Runnable) {
                        ((Runnable) pendingExit).run();
                    }
                })
                .start();
        } else {
            thisIndicatorView.setTag(FOCUS_INDICATOR_ENTRANCE_DONE);
        }

        // Do not schedule delayed cleanup; indicator will be removed when focus completes
        return thisAnimationId;
    }

    private void hideFocusIndicator(long token) {
        // If we're stopping or not running anymore, don't attempt to touch the view tree
        if (stopRequested || !isRunning) {
            focusIndicatorView = null;
            return;
        }
        try {
            mainExecutor.execute(() -> {
                try {
                    if (focusIndicatorView == null || previewContainer == null || token != focusIndicatorAnimationId) {
                        return;
                    }
                    // If the view hierarchy is already being torn down, skip safely
                    if (!previewContainer.isAttachedToWindow()) {
                        focusIndicatorView = null;
                        return;
                    }
                    final View indicator = focusIndicatorView;
                    focusIndicatorView = null;
                    if (!areSystemAnimationsEnabled()) {
                        removeFocusIndicatorView(indicator);
                        return;
                    }
                    // Keep the indicator on screen briefly even when focus resolves instantly, then fade out fast.
                    // The exit is requested only after both the hold and the entrance end: calling animate().alpha()
                    // earlier would cancel the still-running entrance alpha animation and freeze the indicator mid-fade.
                    long elapsed = SystemClock.uptimeMillis() - focusIndicatorShownAtMs;
                    long delay = Math.max(0, FOCUS_INDICATOR_MIN_VISIBLE_MS - elapsed);
                    Runnable startExit = () -> {
                        // A newer tap replaced (and removed) this indicator, or the preview was torn down
                        if (indicator.getParent() == null || token != focusIndicatorAnimationId) {
                            return;
                        }
                        Runnable exit = () ->
                            indicator
                                .animate()
                                .alpha(0f)
                                .setDuration(FOCUS_INDICATOR_EXIT_MS)
                                .setInterpolator(new PathInterpolator(0.23f, 1f, 0.32f, 1f))
                                .withEndAction(() -> removeFocusIndicatorView(indicator))
                                .start();
                        if (indicator.getTag() == FOCUS_INDICATOR_ENTRANCE_DONE) {
                            exit.run();
                        } else {
                            // Entrance still running: chain the exit after it instead of cancelling it
                            indicator.setTag(exit);
                        }
                    };
                    if (delay > 0) {
                        previewContainer.postDelayed(startExit, delay);
                    } else {
                        startExit.run();
                    }
                } catch (Exception ignore) {
                    focusIndicatorView = null;
                }
            });
        } catch (Exception ignore) {
            // Executor or Looper not available; just null out the reference
            focusIndicatorView = null;
        }
    }

    private static void removeFocusIndicatorView(View indicator) {
        if (indicator == null) return;
        try {
            ViewGroup parent = (ViewGroup) indicator.getParent();
            if (parent != null) {
                parent.removeView(indicator);
            }
        } catch (Exception ignore) {}
    }

    private boolean areSystemAnimationsEnabled() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                return android.animation.ValueAnimator.areAnimatorsEnabled();
            }
            return Settings.Global.getFloat(context.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f;
        } catch (Exception ignore) {
            return true;
        }
    }

    public static List<Size> getSupportedPictureSizes(String facing) {
        List<Size> sizes = new ArrayList<>();
        try {
            CameraSelector.Builder builder = new CameraSelector.Builder();
            if ("front".equals(facing)) {
                builder.requireLensFacing(CameraSelector.LENS_FACING_FRONT);
            } else {
                builder.requireLensFacing(CameraSelector.LENS_FACING_BACK);
            }

            // This part is complex because we need characteristics, which are not directly on CameraInfo.
            // For now, returning a static list of common sizes.
            // A more advanced implementation would use Camera2interop to get StreamConfigurationMap.
            sizes.add(new Size(4032, 3024));
            sizes.add(new Size(1920, 1080));
            sizes.add(new Size(1280, 720));
            sizes.add(new Size(640, 480));
        } catch (Exception e) {
            Log.e(TAG, "Error getting supported picture sizes", e);
        }
        return sizes;
    }

    public static List<String> getSupportedFlashModesStatic() {
        try {
            // For static method, we can return common flash modes
            // Most modern cameras support these modes
            return Arrays.asList("off", "on", "auto", "torch");
        } catch (Exception e) {
            Log.e(TAG, "getSupportedFlashModesStatic: Error getting flash modes", e);
            return Collections.singletonList("off");
        }
    }

    public List<String> getSupportedFlashModes() {
        if (camera == null) {
            return getSupportedFlashModesStatic();
        }

        try {
            boolean hasFlash = camera.getCameraInfo().hasFlashUnit();
            if (hasFlash) {
                // Include torch for devices with a flash unit
                return Arrays.asList("off", "on", "auto", "torch");
            } else {
                return Collections.singletonList("off");
            }
        } catch (Exception e) {
            Log.e(TAG, "getSupportedFlashModes: Error getting flash modes", e);
            return Collections.singletonList("off");
        }
    }

    public String getFlashMode() {
        // If torch is enabled, report torch regardless of ImageCapture flash mode
        try {
            if (camera != null) {
                Integer torch = camera.getCameraInfo().getTorchState().getValue();
                if (torch != null && torch == TorchState.ON) {
                    return "torch";
                }
            }
        } catch (Exception ignore) {}

        switch (currentFlashMode) {
            case ImageCapture.FLASH_MODE_ON:
                return "on";
            case ImageCapture.FLASH_MODE_AUTO:
                return "auto";
            default:
                return "off";
        }
    }

    public void setFlashMode(String mode) {
        // Handle torch separately via CameraControl
        if ("torch".equals(mode)) {
            torchRequested = true;
            try {
                if (camera != null) {
                    camera.getCameraControl().enableTorch(true);
                }
            } catch (Exception e) {
                Log.e(TAG, "setFlashMode: Failed to enable torch", e);
            }
            // Keep ImageCapture flash mode OFF to avoid conflicts with torch
            currentFlashMode = ImageCapture.FLASH_MODE_OFF;
            if (imageCapture != null) {
                imageCapture.setFlashMode(ImageCapture.FLASH_MODE_OFF);
            }
            if (sampleImageCapture != null) {
                sampleImageCapture.setFlashMode(ImageCapture.FLASH_MODE_OFF);
            }
            return;
        }

        torchRequested = false;
        // For non-torch modes, ensure torch is disabled
        try {
            if (camera != null) {
                camera.getCameraControl().enableTorch(false);
            }
        } catch (Exception e) {
            Log.w(TAG, "setFlashMode: Failed to disable torch", e);
        }

        int flashMode;
        switch (mode) {
            case "on":
                flashMode = ImageCapture.FLASH_MODE_ON;
                break;
            case "auto":
                flashMode = ImageCapture.FLASH_MODE_AUTO;
                break;
            default:
                flashMode = ImageCapture.FLASH_MODE_OFF;
                break;
        }

        currentFlashMode = flashMode;

        if (imageCapture != null) {
            imageCapture.setFlashMode(flashMode);
        }
        if (sampleImageCapture != null) {
            sampleImageCapture.setFlashMode(flashMode);
        }
    }

    public String getCurrentDeviceId() {
        return currentDeviceId != null ? currentDeviceId : "unknown";
    }

    @OptIn(markerClass = ExperimentalCamera2Interop.class)
    public void switchToDevice(String deviceId) {
        Log.d(TAG, "======================== SWITCH TO DEVICE ========================");
        Log.d(TAG, "switchToDevice: Attempting to switch to device " + deviceId);

        mainExecutor.execute(() -> {
            try {
                String previousDeviceId = currentDeviceId;
                CameraSessionConfiguration previousConfig = sessionConfig;
                CameraInfo targetCameraInfo = findAvailableCameraInfoById(deviceId);
                String fallbackPosition = resolveFallbackPositionForDeviceId(deviceId);
                String position = fallbackPosition != null ? fallbackPosition : previousConfig.getPosition();
                if (targetCameraInfo != null) {
                    position = isBackCamera(targetCameraInfo) ? "rear" : "front";
                } else if (previousConfig.isPhysicalDeviceSelectionEnabled()) {
                    PhysicalCameraBindingTarget physicalTarget = findPhysicalCameraBindingTarget(deviceId);
                    if (physicalTarget != null) {
                        position = physicalTarget.requiredFacing == CameraSelector.LENS_FACING_FRONT ? "front" : "rear";
                    } else if (fallbackPosition == null) {
                        Log.e(TAG, "switchToDevice: Could not resolve deviceId: " + deviceId);
                        return;
                    }
                } else if (fallbackPosition == null) {
                    Log.e(TAG, "switchToDevice: Could not find any CameraInfo matching deviceId: " + deviceId);
                    return;
                }

                CameraSessionConfiguration updatedConfig = new CameraSessionConfiguration(
                    deviceId,
                    position,
                    previousConfig.getX(),
                    previousConfig.getY(),
                    previousConfig.getWidth(),
                    previousConfig.getHeight(),
                    previousConfig.getPaddingBottom(),
                    previousConfig.getToBack(),
                    previousConfig.getStoreToFile(),
                    previousConfig.getEnableOpacity(),
                    previousConfig.getDisableExifHeaderStripping(),
                    previousConfig.getDisableAudio(),
                    previousConfig.getZoomFactor(),
                    previousConfig.getAspectRatio(),
                    previousConfig.getAspectMode(),
                    previousConfig.getGridMode(),
                    previousConfig.getDisableFocusIndicator(),
                    previousConfig.isVideoModeEnabled(),
                    previousConfig.getVideoQuality()
                );
                copyMutableSessionConfigState(previousConfig, updatedConfig);
                updatedConfig.setTargetZoom(1.0f);
                if (!Objects.equals(deviceId, previousDeviceId)) {
                    clearConfiguredVideoFrameRate();
                }
                sessionConfig = updatedConfig;

                Log.d(TAG, "switchToDevice: Updated sessionConfig with deviceId: " + deviceId);
                bindCameraUseCases();
            } catch (Exception e) {
                Log.e(TAG, "switchToDevice: Error switching camera", e);
            }
            Log.d(TAG, "================================================================");
        });
    }

    public void flipCamera() {
        Log.d(TAG, "flipCamera: Flipping camera");
        clearConfiguredVideoFrameRate();

        // Determine current position based on session config and flip it
        String currentPosition = sessionConfig.getPosition();
        String newPosition = "front".equals(currentPosition) ? "rear" : "front";
        // Maintain centered config
        boolean wasCentered = sessionConfig.isCentered();
        Log.d(TAG, "flipCamera: Switching from " + currentPosition + " to " + newPosition);

        CameraSessionConfiguration previousConfig = sessionConfig;
        sessionConfig = new CameraSessionConfiguration(
            null, // deviceId - clear device ID to force position-based selection
            newPosition, // position
            previousConfig.getX(), // x
            previousConfig.getY(), // y
            previousConfig.getWidth(), // width
            previousConfig.getHeight(), // height
            previousConfig.getPaddingBottom(), // paddingBottom
            previousConfig.isToBack(), // toBack
            previousConfig.isStoreToFile(), // storeToFile
            previousConfig.isEnableOpacity(), // enableOpacity
            previousConfig.isDisableExifHeaderStripping(), // disableExifHeaderStripping
            previousConfig.isDisableAudio(), // disableAudio
            previousConfig.getZoomFactor(), // zoomFactor
            previousConfig.getAspectRatio(), // aspectRatio
            previousConfig.getAspectMode(), // aspectMode
            previousConfig.getGridMode(), // gridMode
            previousConfig.getDisableFocusIndicator(), // disableFocusIndicator
            previousConfig.isVideoModeEnabled(), // enableVideoMode
            previousConfig.getVideoQuality() // videoQuality
        );
        copyMutableSessionConfigState(previousConfig, sessionConfig);
        sessionConfig.setTargetZoom(1.0f);
        sessionConfig.setCentered(wasCentered);

        // Clear current device IDs to force position-based selection
        currentDeviceId = null;
        currentPhysicalDeviceId = null;
        currentLogicalDeviceId = null;

        // Rebind camera with the new position
        bindCameraUseCases();
    }

    public void setOpacity(float opacity) {
        if (previewView != null) {
            previewView.setAlpha(opacity);
        }
    }

    private void updateLayoutParams() {
        if (sessionConfig == null) return;

        FrameLayout.LayoutParams layoutParams = new FrameLayout.LayoutParams(sessionConfig.getWidth(), sessionConfig.getHeight());
        layoutParams.leftMargin = sessionConfig.getX();
        layoutParams.topMargin = sessionConfig.getY();

        if (sessionConfig.getAspectRatio() != null) {
            String[] ratios = sessionConfig.getAspectRatio().split(":");
            // For camera, use portrait orientation: 4:3 becomes 3:4, 16:9 becomes 9:16
            float ratio = Float.parseFloat(ratios[1]) / Float.parseFloat(ratios[0]);
            if (sessionConfig.getWidth() > 0) {
                layoutParams.height = (int) (sessionConfig.getWidth() / ratio);
            } else if (sessionConfig.getHeight() > 0) {
                layoutParams.width = (int) (sessionConfig.getHeight() * ratio);
            }
        }

        previewView.setLayoutParams(layoutParams);

        if (listener != null) {
            listener.onCameraStarted(sessionConfig.getWidth(), sessionConfig.getHeight(), sessionConfig.getX(), sessionConfig.getY());
        }
    }

    public String getAspectRatio() {
        if (sessionConfig != null) {
            return sessionConfig.getAspectRatio();
        }
        return "4:3";
    }

    public String getGridMode() {
        if (sessionConfig != null) {
            return sessionConfig.getGridMode();
        }
        return "none";
    }

    public void setAspectRatio(String aspectRatio) {
        setAspectRatio(aspectRatio, null, null);
    }

    public void setAspectRatio(String aspectRatio, Float x, Float y) {
        setAspectRatio(aspectRatio, x, y, null);
    }

    public void setAspectRatio(String aspectRatio, Float x, Float y, Runnable callback) {
        Log.d(TAG, "======================== SET ASPECT RATIO ========================");
        Log.d(TAG, "Input parameters - aspectRatio: " + aspectRatio + ", x: " + x + ", y: " + y);

        if (sessionConfig == null) {
            Log.d(TAG, "SessionConfig is null, returning");
            if (callback != null) callback.run();
            return;
        }

        String currentAspectRatio = sessionConfig.getAspectRatio();

        // Get current display information
        DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        int screenWidthPx = metrics.widthPixels;
        int screenHeightPx = metrics.heightPixels;
        boolean isPortrait = context.getResources().getConfiguration().orientation == Configuration.ORIENTATION_PORTRAIT;

        Log.d(TAG, "Current screen: " + screenWidthPx + "x" + screenHeightPx + " (" + (isPortrait ? "PORTRAIT" : "LANDSCAPE") + ")");
        Log.d(TAG, "Current aspect ratio: " + currentAspectRatio);

        // Don't restart camera if aspect ratio hasn't changed and no position specified
        if (aspectRatio != null && aspectRatio.equals(currentAspectRatio) && x == null && y == null) {
            // The ratio may only be the start() default. An explicit request for that same ratio
            // still has to force the recorder, so flip the flag and rebuild video without touching
            // the preview layout or position.
            boolean rebuildRecorder = SessionAspectRatio.unchangedRatioNeedsRecorderRebuild(
                sessionConfig.isVideoModeEnabled(),
                sessionConfig.isRecorderAspectRatioExplicit()
            );
            sessionConfig.setRecorderAspectRatioExplicit(true);
            if (rebuildRecorder && isRunning && previewContainer != null) {
                Log.d(TAG, "Aspect ratio unchanged but now explicit, rebuilding the video recorder at " + aspectRatio);
                runGeometryOnMainThread(() -> {
                    if (!isRunning || previewContainer == null) {
                        if (callback != null) callback.run();
                        return;
                    }
                    bindCameraUseCases();
                    // A failed bind detaches the preview. Queue behind the bind on its executor
                    // so the bridge can still reject the call after the view is removed.
                    if (callback != null) {
                        mainExecutor.execute(callback);
                    }
                });
                return;
            }
            Log.d(TAG, "Aspect ratio unchanged and no position specified, skipping");
            if (callback != null) callback.run();
            return;
        }

        CameraSessionConfiguration previousConfig = sessionConfig;
        String currentGridMode = previousConfig.getGridMode();
        Log.d(TAG, "Changing aspect ratio from " + currentAspectRatio + " to " + aspectRatio);
        Log.d(TAG, "Auto-centering will be applied (matching iOS behavior)");

        // Match iOS behavior: when aspect ratio changes, always auto-center
        sessionConfig = new CameraSessionConfiguration(
            previousConfig.getDeviceId(),
            previousConfig.getPosition(),
            -1, // Force auto-center X (iOS: self.posX = -1)
            -1, // Force auto-center Y (iOS: self.posY = -1)
            previousConfig.getWidth(),
            previousConfig.getHeight(),
            previousConfig.getPaddingBottom(),
            previousConfig.getToBack(),
            previousConfig.getStoreToFile(),
            previousConfig.getEnableOpacity(),
            previousConfig.getDisableExifHeaderStripping(),
            previousConfig.getDisableAudio(),
            previousConfig.getZoomFactor(),
            aspectRatio,
            previousConfig.getAspectMode(),
            currentGridMode,
            previousConfig.getDisableFocusIndicator(),
            previousConfig.isVideoModeEnabled(),
            previousConfig.getVideoQuality()
        );
        copyMutableSessionConfigState(previousConfig, sessionConfig);
        sessionConfig.setCentered(true);
        sessionConfig.setRecorderAspectRatioExplicit(true);

        // Update layout and rebind camera with new aspect ratio
        if (isRunning && previewContainer != null) {
            runGeometryOnMainThread(() -> {
                if (!isRunning || previewContainer == null) {
                    if (callback != null) callback.run();
                    return;
                }
                // First update the UI layout - always pass null for x,y to force auto-centering (matching iOS)
                updatePreviewLayoutForAspectRatio(aspectRatio);

                // Then rebind the camera with new aspect ratio configuration
                Log.d(TAG, "setAspectRatio: Rebinding camera with new aspect ratio: " + aspectRatio);
                bindCameraUseCases();

                // Preserve grid mode and wait for completion
                if (gridOverlayView != null) {
                    gridOverlayView.post(() -> {
                        Log.d(TAG, "setAspectRatio: Re-applying grid mode: " + currentGridMode);
                        gridOverlayView.setGridMode(currentGridMode);

                        // Wait one more frame for grid to be applied, then call callback
                        if (callback != null) {
                            gridOverlayView.post(callback);
                        }
                    });
                } else {
                    // No grid overlay, wait one frame for layout completion then call callback
                    if (callback != null) {
                        previewContainer.post(callback);
                    }
                }

                Log.d(TAG, "==================================================================");
            });
        } else {
            Log.d(TAG, "Camera not running, just saving configuration");
            Log.d(TAG, "==================================================================");
            if (callback != null) callback.run();
        }
    }

    // Force aspect ratio recalculation (used during orientation changes)
    public void forceAspectRatioRecalculation(String aspectRatio, Float x, Float y, Runnable callback) {
        forceAspectRatioRecalculation(aspectRatio, x, y, PreviewRelayout.CENTER, 0, callback);
    }

    /**
     * Same as {@link #forceAspectRatioRecalculation(String, Float, Float, Runnable)}, with the preview
     * centered horizontally and placed vertically by {@code verticalPositioning} ("top", "bottom" or
     * "center"), shifted down by {@code topInsetPx} (see {@link PreviewRelayout#anchoredTop}).
     */
    public void forceAspectRatioRecalculation(
        String aspectRatio,
        Float x,
        Float y,
        String verticalPositioning,
        int topInsetPx,
        Runnable callback
    ) {
        Log.d(TAG, "======================== FORCE ASPECT RATIO RECALCULATION ========================");
        Log.d(TAG, "Input parameters - aspectRatio: " + aspectRatio + ", x: " + x + ", y: " + y);

        if (sessionConfig == null) {
            Log.d(TAG, "SessionConfig is null, returning");
            if (callback != null) callback.run();
            return;
        }

        CameraSessionConfiguration previousConfig = sessionConfig;
        String currentGridMode = previousConfig.getGridMode();
        Log.d(TAG, "Forcing aspect ratio recalculation for: " + aspectRatio);
        Log.d(TAG, "Auto-centering will be applied (matching iOS behavior)");

        // Match iOS behavior: when aspect ratio changes, always auto-center
        sessionConfig = new CameraSessionConfiguration(
            previousConfig.getDeviceId(),
            previousConfig.getPosition(),
            -1, // Force auto-center X (iOS: self.posX = -1)
            -1, // Force auto-center Y (iOS: self.posY = -1)
            previousConfig.getWidth(),
            previousConfig.getHeight(),
            previousConfig.getPaddingBottom(),
            previousConfig.getToBack(),
            previousConfig.getStoreToFile(),
            previousConfig.getEnableOpacity(),
            previousConfig.getDisableExifHeaderStripping(),
            previousConfig.getDisableAudio(),
            previousConfig.getZoomFactor(),
            aspectRatio,
            previousConfig.getAspectMode(),
            currentGridMode,
            previousConfig.getDisableFocusIndicator(),
            previousConfig.isVideoModeEnabled(),
            previousConfig.getVideoQuality()
        );
        copyMutableSessionConfigState(previousConfig, sessionConfig);
        sessionConfig.setCentered(true);
        final CameraSessionConfiguration relayoutConfig = sessionConfig;

        // Update layout and rebind camera with new aspect ratio
        if (isRunning && previewContainer != null) {
            runGeometryOnMainThread(() -> {
                if (!isRunning || previewContainer == null) {
                    if (callback != null) callback.run();
                    return;
                }
                // First update the UI layout: auto-centered horizontally, vertically per verticalPositioning
                int placedTop = updatePreviewLayoutForAspectRatio(aspectRatio, verticalPositioning, topInsetPx);
                // Keep a top/bottom (or safe-area offset) placement in the configuration that
                // pause/resume restores, which would otherwise center the y = -1 it holds. Only in
                // the configuration this relayout built: a later call may have replaced it.
                int restorableTop = PreviewRelayout.topForConfiguration(
                    relayoutConfig,
                    sessionConfig,
                    PreviewRelayout.restorableTop(verticalPositioning, topInsetPx, placedTop)
                );
                if (restorableTop != -1) {
                    sessionConfig = copyWithTop(sessionConfig, restorableTop);
                }

                // Then rebind the camera with new aspect ratio configuration
                Log.d(TAG, "forceAspectRatioRecalculation: Rebinding camera with aspect ratio: " + aspectRatio);
                bindCameraUseCases();

                // Preserve grid mode and wait for completion
                if (gridOverlayView != null) {
                    gridOverlayView.post(() -> {
                        Log.d(TAG, "forceAspectRatioRecalculation: Re-applying grid mode: " + currentGridMode);
                        gridOverlayView.setGridMode(currentGridMode);

                        // Wait one more frame for grid to be applied, then call callback
                        if (callback != null) {
                            gridOverlayView.post(callback);
                        }
                    });
                } else {
                    // No grid overlay, wait one frame for layout completion then call callback
                    if (callback != null) {
                        previewContainer.post(callback);
                    }
                }

                Log.d(TAG, "==================================================================");
            });
        } else {
            Log.d(TAG, "Camera not running, just saving configuration");
            Log.d(TAG, "==================================================================");
            if (callback != null) callback.run();
        }
    }

    public void setGridMode(String gridMode) {
        if (sessionConfig != null) {
            Log.d(TAG, "setGridMode: Changing grid mode to: " + gridMode);
            CameraSessionConfiguration previousConfig = sessionConfig;
            sessionConfig = new CameraSessionConfiguration(
                previousConfig.getDeviceId(),
                previousConfig.getPosition(),
                previousConfig.getX(),
                previousConfig.getY(),
                previousConfig.getWidth(),
                previousConfig.getHeight(),
                previousConfig.getPaddingBottom(),
                previousConfig.getToBack(),
                previousConfig.getStoreToFile(),
                previousConfig.getEnableOpacity(),
                previousConfig.getDisableExifHeaderStripping(),
                previousConfig.getDisableAudio(),
                previousConfig.getZoomFactor(),
                previousConfig.getAspectRatio(),
                previousConfig.getAspectMode(),
                gridMode,
                previousConfig.getDisableFocusIndicator(),
                previousConfig.isVideoModeEnabled(),
                previousConfig.getVideoQuality()
            );
            copyMutableSessionConfigState(previousConfig, sessionConfig);

            // Update the grid overlay immediately
            if (gridOverlayView != null) {
                gridOverlayView.post(() -> {
                    Log.d(TAG, "setGridMode: Applying grid mode to overlay: " + gridMode);
                    gridOverlayView.setGridMode(gridMode);
                });
            }
        }
    }

    public int getPreviewX() {
        if (previewContainer == null) return 0;

        // Get the container position
        ViewGroup.LayoutParams layoutParams = previewContainer.getLayoutParams();
        if (layoutParams instanceof ViewGroup.MarginLayoutParams) {
            int containerX = ((ViewGroup.MarginLayoutParams) layoutParams).leftMargin;

            // Get the actual camera bounds within the container
            Rect cameraBounds = getActualCameraBounds();
            int actualX = containerX + cameraBounds.left;

            Log.d(TAG, "getPreviewX: containerX=" + containerX + ", cameraBounds.left=" + cameraBounds.left + ", actualX=" + actualX);

            return actualX;
        }
        return previewContainer.getLeft();
    }

    public int getPreviewY() {
        if (previewContainer == null) return 0;

        // Get the container position
        ViewGroup.LayoutParams layoutParams = previewContainer.getLayoutParams();
        if (layoutParams instanceof ViewGroup.MarginLayoutParams) {
            int containerY = ((ViewGroup.MarginLayoutParams) layoutParams).topMargin;

            // Get the actual camera bounds within the container
            Rect cameraBounds = getActualCameraBounds();
            int actualY = containerY + cameraBounds.top;

            Log.d(TAG, "getPreviewY: containerY=" + containerY + ", cameraBounds.top=" + cameraBounds.top + ", actualY=" + actualY);

            return actualY;
        }
        return previewContainer.getTop();
    }

    // Get the actual camera content bounds within the PreviewView
    private Rect getActualCameraBounds() {
        if (previewView == null || previewContainer == null) {
            return new Rect(0, 0, 0, 0);
        }

        // Get the container bounds
        int containerWidth = previewContainer.getWidth();
        int containerHeight = previewContainer.getHeight();

        // Get the preview transformation info to understand how the camera is scaled/positioned
        // For FIT_CENTER, the camera content is scaled to fit within the container
        // This might create letterboxing (black bars) on top/bottom or left/right

        // Get the actual preview resolution
        if (currentPreviewResolution == null) {
            // If we don't have the resolution yet, assume the container is filled
            return new Rect(0, 0, containerWidth, containerHeight);
        }

        // CameraX delivers preview in sensor orientation (always landscape)
        // But PreviewView internally rotates it to match device orientation
        // So we need to swap dimensions in portrait mode
        int cameraWidth = currentPreviewResolution.getWidth();
        int cameraHeight = currentPreviewResolution.getHeight();

        // Check if we're in portrait mode
        boolean isPortrait = context.getResources().getConfiguration().orientation == Configuration.ORIENTATION_PORTRAIT;

        // Swap dimensions if in portrait mode to match how PreviewView displays it
        if (isPortrait) {
            int temp = cameraWidth;
            //noinspection SuspiciousNameCombination,ReassignedVariable
            cameraWidth = cameraHeight;
            cameraHeight = temp;
        }

        // When we have an aspect ratio set, we use FILL_CENTER which scales to fill
        // the container while maintaining aspect ratio, potentially cropping
        boolean usesFillCenter = sessionConfig != null && sessionConfig.getAspectRatio() != null;

        // For FILL_CENTER with aspect ratio, we need to calculate the actual visible bounds
        // The preview might extend beyond the container bounds and get clipped
        if (usesFillCenter) {
            // Calculate how the camera preview is scaled to fill the container
            float widthScale = (float) containerWidth / cameraWidth;
            float heightScale = (float) containerHeight / cameraHeight;
            float scale = Math.max(widthScale, heightScale); // max for FILL_CENTER

            // Calculate the scaled dimensions
            int scaledWidth = Math.round(cameraWidth * scale);
            int scaledHeight = Math.round(cameraHeight * scale);

            // Calculate how much is clipped on each side
            int excessWidth = Math.max(0, scaledWidth - containerWidth);
            int excessHeight = Math.max(0, scaledHeight - containerHeight);

            // For the actual visible bounds, we need to account for potential
            // internal misalignment of PreviewView's SurfaceView
            int adjustedWidth = containerWidth;
            int adjustedHeight = containerHeight;

            // Apply small adjustments for 4:3 ratio to prevent blue line
            // This compensates for PreviewView's internal SurfaceView misalignment
            String aspectRatio = sessionConfig != null ? sessionConfig.getAspectRatio() : null;
            if ("4:3".equals(aspectRatio)) {
                // For 4:3, reduce the reported width slightly to account for
                // the SurfaceView drawing outside its bounds
                adjustedWidth = containerWidth - 2;
                adjustedHeight = containerHeight - 2;
            }

            Log.d(
                TAG,
                "getActualCameraBounds FILL_CENTER: container=" +
                    containerWidth +
                    "x" +
                    containerHeight +
                    ", camera=" +
                    cameraWidth +
                    "x" +
                    cameraHeight +
                    " (portrait=" +
                    isPortrait +
                    ")" +
                    ", scale=" +
                    scale +
                    ", scaled=" +
                    scaledWidth +
                    "x" +
                    scaledHeight +
                    ", excess=" +
                    excessWidth +
                    "x" +
                    excessHeight +
                    ", adjusted=" +
                    adjustedWidth +
                    "x" +
                    adjustedHeight +
                    ", ratio=" +
                    aspectRatio
            );

            // Return slightly inset bounds for 4:3 to avoid blue line
            if ("4:3".equals(aspectRatio)) {
                return new Rect(1, 1, adjustedWidth + 1, adjustedHeight + 1);
            } else {
                return new Rect(0, 0, containerWidth, containerHeight);
            }
        }

        // For FIT_CENTER (no aspect ratio), calculate letterboxing
        float widthScale = (float) containerWidth / cameraWidth;
        float heightScale = (float) containerHeight / cameraHeight;
        float scale = Math.min(widthScale, heightScale);

        // Calculate the actual size of the camera content after scaling
        int scaledWidth = Math.round(cameraWidth * scale);
        int scaledHeight = Math.round(cameraHeight * scale);

        // Calculate the offset to center the content
        int offsetX = (containerWidth - scaledWidth) / 2;
        int offsetY = (containerHeight - scaledHeight) / 2;

        Log.d(
            TAG,
            "getActualCameraBounds FIT_CENTER: container=" +
                containerWidth +
                "x" +
                containerHeight +
                ", camera=" +
                cameraWidth +
                "x" +
                cameraHeight +
                " (swapped=" +
                isPortrait +
                ")" +
                ", scale=" +
                scale +
                ", scaled=" +
                scaledWidth +
                "x" +
                scaledHeight +
                ", offset=(" +
                offsetX +
                "," +
                offsetY +
                ")"
        );

        // Return the bounds relative to the container
        return new Rect(
            Math.max(0, offsetX),
            Math.max(0, offsetY),
            Math.min(containerWidth, offsetX + scaledWidth),
            Math.min(containerHeight, offsetY + scaledHeight)
        );
    }

    public int getPreviewWidth() {
        if (previewContainer == null) return 0;
        Rect bounds = getActualCameraBounds();
        return bounds.width();
    }

    public int getPreviewHeight() {
        if (previewContainer == null) return 0;
        Rect bounds = getActualCameraBounds();
        return bounds.height();
    }

    public void setPreviewSize(int x, int y, int width, int height) {
        setPreviewSize(x, y, width, height, null);
    }

    public void setPreviewSize(int x, int y, int width, int height, Runnable callback) {
        if (previewContainer == null) {
            if (callback != null) callback.run();
            return;
        }

        // On the main thread, applied now: the size, its configuration and the caller's state change
        // form one ordered operation that a later aspect-ratio request cannot interleave with.
        runGeometryOnMainThread(() -> {
            if (!isRunning || previewContainer == null) {
                // Stopped or paused before this ran: nothing to lay out.
                if (callback != null) callback.run();
                return;
            }
            ViewGroup.LayoutParams layoutParams = previewContainer.getLayoutParams();
            if (layoutParams instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) layoutParams;

                // Only add insets for positioning coordinates, not for full-screen sizes
                int webViewTopInset = getWebViewTopInset();
                int webViewLeftInset = getWebViewLeftInset();

                // Handle positioning - preserve current values if new values are not specified (negative)
                if (x >= 0) {
                    // Don't add insets if this looks like a calculated full-screen coordinate (x=0, y=0)
                    if (x == 0 && y == 0) {
                        params.leftMargin = x;
                        Log.d(TAG, "setPreviewSize: Full-screen mode - keeping x=0 without insets");
                    } else {
                        params.leftMargin = x + webViewLeftInset;
                        Log.d(
                            TAG,
                            "setPreviewSize: Positioned mode - x=" + x + " + inset=" + webViewLeftInset + " = " + (x + webViewLeftInset)
                        );
                    }
                }
                if (y >= 0) {
                    // Don't add insets if this looks like a calculated full-screen coordinate (x=0, y=0)
                    if (x == 0 && y == 0) {
                        params.topMargin = y;
                        Log.d(TAG, "setPreviewSize: Full-screen mode - keeping y=0 without insets");
                    } else {
                        params.topMargin = y + webViewTopInset;
                        Log.d(
                            TAG,
                            "setPreviewSize: Positioned mode - y=" + y + " + inset=" + webViewTopInset + " = " + (y + webViewTopInset)
                        );
                    }
                }
                if (width > 0) params.width = width;
                if (height > 0) params.height = height;

                previewContainer.setLayoutParams(params);
                previewContainer.requestLayout();

                Log.d(
                    TAG,
                    "setPreviewSize: Updated to " +
                        params.width +
                        "x" +
                        params.height +
                        " at (" +
                        params.leftMargin +
                        "," +
                        params.topMargin +
                        ")"
                );

                // Update session config to reflect actual layout
                if (sessionConfig != null) {
                    String currentAspectRatio = sessionConfig.getAspectRatio();

                    // Calculate aspect ratio from actual dimensions if both width and height are provided
                    String calculatedAspectRatio = currentAspectRatio;
                    if (params.width > 0 && params.height > 0) {
                        // Always use larger dimension / smaller dimension for consistent comparison
                        float ratio = Math.max(params.width, params.height) / (float) Math.min(params.width, params.height);
                        // Standard ratios: 16:9 ≈ 1.778, 4:3 ≈ 1.333
                        float ratio16_9 = 16f / 9f; // 1.778
                        float ratio4_3 = 4f / 3f; // 1.333

                        // Determine closest standard aspect ratio
                        if (Math.abs(ratio - ratio16_9) < Math.abs(ratio - ratio4_3)) {
                            calculatedAspectRatio = "16:9";
                        } else {
                            calculatedAspectRatio = "4:3";
                        }
                        Log.d(
                            TAG,
                            "setPreviewSize: Calculated aspect ratio from " +
                                params.width +
                                "x" +
                                params.height +
                                " = " +
                                calculatedAspectRatio +
                                " (normalized ratio=" +
                                ratio +
                                ")"
                        );
                    }

                    CameraSessionConfiguration previousConfig = sessionConfig;
                    sessionConfig = new CameraSessionConfiguration(
                        previousConfig.getDeviceId(),
                        previousConfig.getPosition(),
                        params.leftMargin,
                        params.topMargin,
                        params.width,
                        params.height,
                        previousConfig.getPaddingBottom(),
                        previousConfig.getToBack(),
                        previousConfig.getStoreToFile(),
                        previousConfig.getEnableOpacity(),
                        previousConfig.getDisableExifHeaderStripping(),
                        previousConfig.getDisableAudio(),
                        previousConfig.getZoomFactor(),
                        calculatedAspectRatio,
                        previousConfig.getAspectMode(),
                        previousConfig.getGridMode(),
                        previousConfig.getDisableFocusIndicator(),
                        previousConfig.isVideoModeEnabled(),
                        previousConfig.getVideoQuality()
                    );
                    copyMutableSessionConfigState(previousConfig, sessionConfig);

                    // If aspect ratio changed due to size update, rebind camera
                    if (isRunning && !Objects.equals(currentAspectRatio, calculatedAspectRatio)) {
                        Log.d(
                            TAG,
                            "setPreviewSize: Aspect ratio changed from " +
                                currentAspectRatio +
                                " to " +
                                calculatedAspectRatio +
                                ", rebinding camera"
                        );
                        bindCameraUseCases();

                        // Wait for camera rebinding to complete, then call callback
                        if (callback != null) {
                            previewContainer.post(() -> {
                                updateGridOverlayBounds();
                                previewContainer.post(callback);
                            });
                        } else {
                            previewContainer.post(this::updateGridOverlayBounds);
                        }
                    } else {
                        // No camera rebinding needed, wait for layout to complete then call callback
                        previewContainer.post(() -> {
                            updateGridOverlayBounds();
                            if (callback != null) {
                                callback.run();
                            }
                        });
                    }
                } else {
                    // No sessionConfig, just wait for layout then call callback
                    previewContainer.post(() -> {
                        updateGridOverlayBounds();
                        if (callback != null) {
                            callback.run();
                        }
                    });
                }
            } else {
                Log.w(TAG, "setPreviewSize: Cannot set margins on layout params of type " + layoutParams.getClass().getSimpleName());
                // Fallback: just set width and height if specified
                if (width > 0) layoutParams.width = width;
                if (height > 0) layoutParams.height = height;
                previewContainer.setLayoutParams(layoutParams);
                previewContainer.requestLayout();

                // Wait for layout then call callback
                if (callback != null) {
                    previewContainer.post(callback);
                }
            }
        });
    }

    private void updatePreviewLayoutForAspectRatio(String aspectRatio) {
        updatePreviewLayoutForAspectRatio(aspectRatio, PreviewRelayout.CENTER, 0);
    }

    private int updatePreviewLayoutForAspectRatio(String aspectRatio, String verticalPositioning, int topInsetPx) {
        if (previewContainer == null || aspectRatio == null) return -1;
        int placedTop = -1;

        Log.d(TAG, "======================== UPDATE PREVIEW LAYOUT FOR ASPECT RATIO ========================");
        Log.d(TAG, "Input parameters - aspectRatio: " + aspectRatio);

        // Get comprehensive display information
        WindowManager windowManager = (WindowManager) this.context.getSystemService(Context.WINDOW_SERVICE);
        int screenWidthPx, screenHeightPx;
        float density;

        // Get density using DisplayMetrics (available on all API levels)
        DisplayMetrics displayMetrics = new DisplayMetrics();
        windowManager.getDefaultDisplay().getMetrics(displayMetrics);
        density = displayMetrics.density;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // API 30+ (Android 11+) - use WindowMetrics for screen dimensions
            WindowMetrics metrics = windowManager.getCurrentWindowMetrics();
            Rect bounds = metrics.getBounds();
            screenWidthPx = bounds.width();
            screenHeightPx = bounds.height();
        } else {
            // API < 30 - use legacy DisplayMetrics for screen dimensions
            screenWidthPx = displayMetrics.widthPixels;
            screenHeightPx = displayMetrics.heightPixels;
        }

        // Get WebView dimensions
        int webViewWidth = webView.getWidth();
        int webViewHeight = webView.getHeight();

        // Get current preview container info
        ViewGroup.LayoutParams currentParams = previewContainer.getLayoutParams();
        int currentWidth = currentParams != null ? currentParams.width : 0;
        int currentHeight = currentParams != null ? currentParams.height : 0;
        int currentX = 0;
        int currentY = 0;
        if (currentParams instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams marginParams = (ViewGroup.MarginLayoutParams) currentParams;
            currentX = marginParams.leftMargin;
            currentY = marginParams.topMargin;
        }

        Log.d(TAG, "Screen dimensions: " + screenWidthPx + "x" + screenHeightPx + " pixels, density: " + density);
        Log.d(TAG, "WebView dimensions: " + webViewWidth + "x" + webViewHeight);
        Log.d(TAG, "Current preview position: " + currentX + "," + currentY + " size: " + currentWidth + "x" + currentHeight);

        // Parse aspect ratio as width:height (e.g., 4:3 -> r=4/3)
        String[] ratios = aspectRatio.split(":");
        if (ratios.length != 2) {
            Log.e(TAG, "Invalid aspect ratio format: " + aspectRatio);
            return -1;
        }

        try {
            // Match iOS logic exactly
            double ratioWidth = Double.parseDouble(ratios[0]);
            double ratioHeight = Double.parseDouble(ratios[1]);
            boolean isPortrait = context.getResources().getConfiguration().orientation == Configuration.ORIENTATION_PORTRAIT;

            Log.d(TAG, "Aspect ratio parsing - Original: " + aspectRatio + " (width=" + ratioWidth + ", height=" + ratioHeight + ")");
            Log.d(TAG, "Device orientation: " + (isPortrait ? "PORTRAIT" : "LANDSCAPE"));

            // iOS: let ratio = !isPortrait ? ratioParts[0] / ratioParts[1] : ratioParts[1] / ratioParts[0]
            double ratio = !isPortrait ? ratioWidth / ratioHeight : ratioHeight / ratioWidth;

            Log.d(TAG, "Computed ratio: " + ratio + " (iOS formula: " + (!isPortrait ? "width/height" : "height/width") + ")");

            // Get available space from webview dimensions

            Log.d(TAG, "Available space from WebView: " + webViewWidth + "x" + webViewHeight);

            // Calculate position and size
            int finalX, finalY, finalWidth, finalHeight;
            // Auto-center mode - match iOS behavior exactly
            Log.d(TAG, "Auto-center mode");

            // Calculate maximum size that fits the aspect ratio in available space
            double maxWidthByHeight = webViewHeight * ratio;
            double maxHeightByWidth = webViewWidth / ratio;

            Log.d(TAG, "Aspect ratio calculations - maxWidthByHeight: " + maxWidthByHeight + ", maxHeightByWidth: " + maxHeightByWidth);

            if (maxWidthByHeight <= webViewWidth) {
                // Height is the limiting factor
                finalWidth = (int) maxWidthByHeight;
                finalHeight = webViewHeight;
                Log.d(TAG, "Height-limited sizing: " + finalWidth + "x" + finalHeight);
            } else {
                // Width is the limiting factor
                finalWidth = webViewWidth;
                finalHeight = (int) maxHeightByWidth;
                Log.d(TAG, "Width-limited sizing: " + finalWidth + "x" + finalHeight);
            }

            // Center the preview horizontally; place it vertically per verticalPositioning
            finalX = (webViewWidth - finalWidth) / 2;
            finalY = PreviewRelayout.anchoredTop(verticalPositioning, webViewHeight, finalHeight, topInsetPx);

            Log.d(
                TAG,
                "Auto-center mode: calculated size " + finalWidth + "x" + finalHeight + " at position (" + finalX + ", " + finalY + ")"
            );

            Log.d(TAG, "Final calculated layout - Position: (" + finalX + "," + finalY + "), Size: " + finalWidth + "x" + finalHeight);

            // Calculate and log the actual displayed aspect ratio
            double displayedRatio = (double) finalWidth / (double) finalHeight;
            Log.d(TAG, "Displayed aspect ratio: " + displayedRatio + " (width=" + finalWidth + ", height=" + finalHeight + ")");

            // Compare with expected ratio based on orientation
            String[] parts = aspectRatio.split(":");
            if (parts.length == 2) {
                double expectedDisplayRatio = isPortrait ? ratioHeight / ratioWidth : ratioWidth / ratioHeight;
                double difference = Math.abs(displayedRatio - expectedDisplayRatio);
                Log.d(
                    TAG,
                    "Display ratio check - Expected: " +
                        expectedDisplayRatio +
                        ", Actual: " +
                        displayedRatio +
                        ", Difference: " +
                        difference +
                        " (tolerance should be < 0.01)"
                );
            }

            // Update layout params
            ViewGroup.LayoutParams layoutParams = previewContainer.getLayoutParams();
            if (layoutParams instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) layoutParams;
                params.width = finalWidth;
                params.height = finalHeight;
                params.leftMargin = finalX;
                params.topMargin = finalY;
                previewContainer.setLayoutParams(params);
                previewContainer.requestLayout();
                placedTop = finalY;

                Log.d(TAG, "Layout params applied successfully");

                // Update grid overlay bounds after aspect ratio change
                previewContainer.post(() -> {
                    Log.d(
                        TAG,
                        "Post-layout verification - Actual position: " +
                            previewContainer.getLeft() +
                            "," +
                            previewContainer.getTop() +
                            ", Actual size: " +
                            previewContainer.getWidth() +
                            "x" +
                            previewContainer.getHeight()
                    );
                    updateGridOverlayBounds();
                });
            }
        } catch (NumberFormatException e) {
            Log.e(TAG, "Invalid aspect ratio format: " + aspectRatio, e);
        }

        Log.d(TAG, "========================================================================================");
        return placedTop;
    }

    private int getWebViewTopInset() {
        try {
            if (webView != null) {
                // Get the actual WebView position on screen
                int[] location = new int[2];
                webView.getLocationOnScreen(location);
                return location[1]; // Y position is the top inset
            }
        } catch (Exception e) {
            Log.w(TAG, "Failed to get WebView top inset", e);
        }
        return 0;
    }

    private int getWebViewLeftInset() {
        try {
            if (webView != null) {
                // Get the actual WebView position on screen for consistency
                int[] location = new int[2];
                webView.getLocationOnScreen(location);
                return location[0]; // X position is the left inset
            }
        } catch (Exception e) {
            Log.w(TAG, "Failed to get WebView left inset", e);
        }
        return 0;
    }

    /**
     * Get the current preview position and size in DP units (without insets)
     */
    public int[] getCurrentPreviewBounds() {
        if (previewContainer == null) {
            return new int[] { 0, 0, 0, 0 }; // x, y, width, height
        }

        // Get actual camera preview bounds (accounts for letterboxing/pillarboxing)
        int actualX = getPreviewX();
        int actualY = getPreviewY();
        int actualWidth = getPreviewWidth();
        int actualHeight = getPreviewHeight();

        // Convert to logical pixels for JavaScript
        DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        float pixelRatio = metrics.density;

        // Remove WebView insets from coordinates
        int webViewTopInset = getWebViewTopInset();
        int webViewLeftInset = getWebViewLeftInset();

        // Use proper rounding strategy to avoid gaps:
        // - For positions (x, y): floor to avoid gaps at top/left
        // - For dimensions (width, height): ceil to avoid gaps at bottom/right
        int x = Math.max(0, (int) Math.ceil((actualX - webViewLeftInset) / pixelRatio));
        int y = Math.max(0, (int) Math.ceil((actualY - webViewTopInset) / pixelRatio));
        int width = (int) Math.floor(actualWidth / pixelRatio);
        int height = (int) Math.floor(actualHeight / pixelRatio);

        // Debug logging to understand the blue line issue
        Log.d(
            TAG,
            "getCurrentPreviewBounds DEBUG: " +
                "actualBounds=(" +
                actualX +
                "," +
                actualY +
                "," +
                actualWidth +
                "x" +
                actualHeight +
                "), " +
                "logicalBounds=(" +
                x +
                "," +
                y +
                "," +
                width +
                "x" +
                height +
                "), " +
                "pixelRatio=" +
                pixelRatio +
                ", " +
                "insets=(" +
                webViewLeftInset +
                "," +
                webViewTopInset +
                ")"
        );

        return new int[] { x, y, width, height };
    }

    private void updateGridOverlayBounds() {
        if (gridOverlayView != null && previewView != null) {
            // Get the actual camera bounds
            Rect cameraBounds = getActualCameraBounds();

            // Update the grid overlay with the camera bounds
            gridOverlayView.setCameraBounds(cameraBounds);

            Log.d(TAG, "updateGridOverlayBounds: Updated grid bounds to " + cameraBounds);
        }
    }

    public void startRecordVideo(
        Long maxDurationMillis,
        Long maxFileSize,
        Integer frameRate,
        boolean mirrorFrontCamera,
        Runnable onSuccess,
        java.util.function.Consumer<String> onError
    ) {
        final boolean requestedMirror = mirrorFrontCamera;
        final Integer requestedFrameRate = frameRate;

        Runnable startRecording = new Runnable() {
            @Override
            public void run() {
                if (!isSessionActive()) {
                    onError.accept(RecordingStartGuards.SESSION_STOPPED_MESSAGE);
                    return;
                }
                if (!isSessionMirrorReadyForRecording(requestedMirror)) {
                    onError.accept("Camera mirror configuration changed before recording could start");
                    return;
                }
                if (requestedFrameRate != null && !isConfiguredFrameRateReadyForRecording(requestedFrameRate)) {
                    onError.accept("Camera frame rate configuration changed before recording could start");
                    return;
                }
                // A rebind for the new config was deferred, so videoCapture does not match it yet. Wait for
                // the bind so the call only resolves once recording runs on the rebound VideoCapture.
                if (
                    RecordingStartGuards.deferUntilVideoCaptureBound(
                        videoCaptureBindDeferred,
                        pendingRebindCallbacks,
                        this,
                        onError,
                        CameraXView.this::isSessionActive
                    )
                ) {
                    if (!isSessionActive()) {
                        return;
                    }
                    pendingViewportRebind = true;
                    maybePerformPendingViewportRebind();
                    return;
                }
                try {
                    startRecordVideo(maxDurationMillis, maxFileSize);
                    onSuccess.run();
                } catch (Exception e) {
                    onError.accept(e.getMessage());
                }
            }
        };

        Runnable afterMirrorConfigured = () -> {
            if (!isSessionActive()) {
                onError.accept(RecordingStartGuards.SESSION_STOPPED_MESSAGE);
                return;
            }
            if (!isSessionMirrorReadyForRecording(requestedMirror)) {
                onError.accept("Camera mirror configuration changed before recording could start");
                return;
            }
            if (requestedFrameRate == null) {
                mainExecutor.execute(startRecording);
                return;
            }
            setVideoFrameRate(requestedFrameRate, startRecording, onError);
        };

        applyMirrorFrontCamera(requestedMirror, afterMirrorConfigured, onError);
    }

    private boolean isSessionMirrorReadyForRecording(boolean requestedMirror) {
        return sessionConfig != null && RecordingStartGuards.mirrorSessionMatches(sessionConfig.isMirrorFrontCamera(), requestedMirror);
    }

    private boolean isConfiguredFrameRateReadyForRecording(int requestedFrameRate) {
        return RecordingStartGuards.frameRateMatches(configuredVideoFrameRate, requestedFrameRate);
    }

    /** @noinspection ResultOfMethodCallIgnored*/
    public void startRecordVideo(Long maxDurationMillis, Long maxFileSize) throws Exception {
        if (videoCapture == null) {
            throw new Exception("VideoCapture is not initialized");
        }

        if (currentRecording != null) {
            throw new Exception("Video recording is already in progress");
        }

        // Update video capture rotation from accelerometer for device orientation
        int rotation = getRotationFromAccelerometer();
        lastCaptureRotation = rotation;
        videoCapture.setTargetRotation(rotation);
        Log.d(TAG, "startRecordVideo: Using rotation " + rotation + " from accelerometer");

        // Create output file
        String fileName = "video_" + System.currentTimeMillis() + ".mp4";
        File outputDir = new File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES), "CameraPreview");
        if (!outputDir.exists()) {
            outputDir.mkdirs();
        }
        currentVideoFile = new File(outputDir, fileName);

        FileOutputOptions.Builder outputOptionsBuilder = new FileOutputOptions.Builder(currentVideoFile);
        if (maxDurationMillis != null && maxDurationMillis > 0) {
            outputOptionsBuilder.setDurationLimitMillis(maxDurationMillis);
        }
        if (maxFileSize != null && maxFileSize > 0) {
            outputOptionsBuilder.setFileSizeLimit(maxFileSize);
        }
        FileOutputOptions outputOptions = outputOptionsBuilder.build();

        // Create recording event listener
        androidx.core.util.Consumer<VideoRecordEvent> videoRecordEventListener = (videoRecordEvent) -> {
            if (videoRecordEvent instanceof VideoRecordEvent.Start) {
                Log.d(TAG, "Video recording started");
            } else if (videoRecordEvent instanceof VideoRecordEvent.Finalize) {
                VideoRecordEvent.Finalize finalizeEvent = (VideoRecordEvent.Finalize) videoRecordEvent;
                handleRecordingFinalized(finalizeEvent);
            }
        };

        // Start recording
        if (sessionConfig != null && !sessionConfig.isDisableAudio()) {
            if (ActivityCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                return;
            }
            currentRecording = videoCapture
                .getOutput()
                .prepareRecording(context, outputOptions)
                .withAudioEnabled()
                .start(ContextCompat.getMainExecutor(context), videoRecordEventListener);
        } else {
            currentRecording = videoCapture
                .getOutput()
                .prepareRecording(context, outputOptions)
                .start(ContextCompat.getMainExecutor(context), videoRecordEventListener);
        }

        Log.d(TAG, "Video recording started to: " + currentVideoFile.getAbsolutePath());
    }

    public void stopRecordVideo(VideoRecordingCallback callback) {
        if (currentRecording == null) {
            callback.onError("No video recording in progress");
            return;
        }

        // Store the callback to use when recording is finalized
        currentVideoCallback = callback;
        currentRecording.stop();

        Log.d(TAG, "Video recording stop requested");
    }

    private void handleRecordingFinalized(VideoRecordEvent.Finalize finalizeEvent) {
        String reason = getRecordingFinishReason(finalizeEvent.getError());
        boolean hasVideoFile = currentVideoFile != null && currentVideoFile.exists();
        boolean finishedWithUsableFile = !finalizeEvent.hasError() || isRecordingLimitReached(finalizeEvent.getError());

        if (finishedWithUsableFile && hasVideoFile) {
            String filePath = "file://" + currentVideoFile.getAbsolutePath();
            Log.d(TAG, "Video recording completed: " + reason);
            if (currentVideoCallback != null) {
                currentVideoCallback.onSuccess(filePath, reason);
            }
            if (listener != null) {
                listener.onVideoRecordingFinished(filePath, reason);
            }
        } else {
            Log.e(TAG, "Video recording failed: " + finalizeEvent.getError());
            if (currentVideoCallback != null) {
                currentVideoCallback.onError("Video recording failed: " + finalizeEvent.getError());
            }
        }

        // Clean up
        currentRecording = null;
        currentVideoFile = null;
        currentVideoCallback = null;
        maybePerformPendingViewportRebind();
    }

    private boolean isRecordingLimitReached(int error) {
        return (
            error == VideoRecordEvent.Finalize.ERROR_DURATION_LIMIT_REACHED ||
            error == VideoRecordEvent.Finalize.ERROR_FILE_SIZE_LIMIT_REACHED
        );
    }

    private String getRecordingFinishReason(int error) {
        if (error == VideoRecordEvent.Finalize.ERROR_DURATION_LIMIT_REACHED) {
            return "maxDuration";
        }
        if (error == VideoRecordEvent.Finalize.ERROR_FILE_SIZE_LIMIT_REACHED) {
            return "maxFileSize";
        }
        return "manual";
    }

    private static final List<String> ALL_VIDEO_QUALITIES = Arrays.asList("low", "medium", "high", "2160p", "1080p", "720p", "480p", "4:3");

    private static final List<String> ALL_VIDEO_CODECS = Arrays.asList("avc1", "hvc1");
    private static final List<String> ALL_VIDEO_STABILIZATION_MODES = Arrays.asList("off", "standard");
    private static final List<String> IOS_ONLY_VIDEO_STABILIZATION_MODES = Arrays.asList(
        "cinematic",
        "cinematicExtended",
        "previewOptimized",
        "cinematicExtendedEnhanced",
        "auto",
        "lowLatency"
    );

    public String getVideoQualitySetting() {
        if (sessionConfig == null) {
            return "high";
        }
        return sessionConfig.getVideoQuality();
    }

    public void setVideoQualitySetting(String quality) {
        if (sessionConfig == null) {
            throw new IllegalStateException("Camera session is not running");
        }
        String normalized = quality != null ? quality.toLowerCase(Locale.US) : "high";
        if (!ALL_VIDEO_QUALITIES.contains(normalized)) {
            throw new IllegalArgumentException("Unsupported video quality: " + quality);
        }
        if (normalized.equals(sessionConfig.getVideoQuality())) {
            return;
        }
        sessionConfig.setVideoQuality(normalized);
        if (sessionConfig.isVideoModeEnabled() && isRunning) {
            mainExecutor.execute(this::bindCameraUseCases);
        }
    }

    public List<String> getSupportedVideoQualities() {
        return new ArrayList<>(ALL_VIDEO_QUALITIES);
    }

    public String getVideoCodecSetting() {
        if (sessionConfig == null) {
            return "avc1";
        }
        return sessionConfig.getVideoCodec();
    }

    public void setVideoCodecSetting(String codec) {
        if (sessionConfig == null) {
            throw new IllegalStateException("Camera session is not running");
        }
        String normalized = codec != null ? codec.toLowerCase(Locale.US) : "avc1";
        if (!ALL_VIDEO_CODECS.contains(normalized)) {
            throw new IllegalArgumentException("Unsupported video codec: " + codec);
        }
        if (normalized.equals(sessionConfig.getVideoCodec())) {
            return;
        }
        sessionConfig.setVideoCodec(normalized);
        if (sessionConfig.isVideoModeEnabled() && isRunning) {
            mainExecutor.execute(this::bindCameraUseCases);
        }
    }

    public void setVideoBitrateSetting(Integer videoBitrate) {
        if (sessionConfig == null) {
            throw new IllegalStateException("Camera session is not running");
        }
        Integer normalized = videoBitrate != null && videoBitrate > 0 ? videoBitrate : null;
        Integer current = sessionConfig.getVideoBitrate();
        if ((current == null && normalized == null) || (current != null && current.equals(normalized))) {
            return;
        }
        sessionConfig.setVideoBitrate(normalized);
        if (sessionConfig.isVideoModeEnabled() && isRunning) {
            mainExecutor.execute(this::bindCameraUseCases);
        }
    }

    public List<String> getSupportedVideoCodecs() {
        List<String> codecs = new ArrayList<>();
        codecs.add("avc1");
        if (isVideoCodecSupported(MediaFormat.MIMETYPE_VIDEO_HEVC)) {
            codecs.add("hvc1");
        }
        return codecs;
    }

    private boolean isVideoCodecSupported(String mimeType) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) {
            return false;
        }
        MediaCodecList codecList = new MediaCodecList(MediaCodecList.REGULAR_CODECS);
        for (android.media.MediaCodecInfo codecInfo : codecList.getCodecInfos()) {
            if (!codecInfo.isEncoder()) {
                continue;
            }
            for (String type : codecInfo.getSupportedTypes()) {
                if (mimeType.equalsIgnoreCase(type)) {
                    return true;
                }
            }
        }
        return false;
    }

    public boolean isVideoStabilizationSupported() {
        return isStandardVideoStabilizationSupported();
    }

    public List<String> getSupportedVideoStabilizationModes() {
        List<String> modes = new ArrayList<>();
        modes.add("off");
        if (isStandardVideoStabilizationSupported()) {
            modes.add("standard");
        }
        return modes;
    }

    public String getVideoStabilizationModeSetting() {
        if (sessionConfig == null) {
            return "off";
        }
        return sessionConfig.getVideoStabilizationMode();
    }

    public void setVideoStabilizationModeSetting(String mode) {
        if (sessionConfig == null) {
            throw new IllegalStateException("Camera session is not running");
        }
        if (currentRecording != null) {
            throw new IllegalStateException("Cannot change video stabilization while recording is in progress");
        }
        String normalized = mode != null ? mode : "off";
        if (IOS_ONLY_VIDEO_STABILIZATION_MODES.contains(normalized)) {
            throw new IllegalArgumentException(
                "Video stabilization mode '" + normalized + "' is only supported on iOS. Use 'off' or 'standard' on Android."
            );
        }
        if (!ALL_VIDEO_STABILIZATION_MODES.contains(normalized)) {
            throw new IllegalArgumentException("Unsupported video stabilization mode: " + mode);
        }
        if ("standard".equals(normalized) && !isStandardVideoStabilizationSupported()) {
            throw new IllegalArgumentException("Video stabilization mode 'standard' is not supported on this device");
        }
        if (normalized.equals(sessionConfig.getVideoStabilizationMode())) {
            return;
        }
        sessionConfig.setVideoStabilizationMode(normalized);
        if (sessionConfig.isVideoModeEnabled() && isRunning) {
            mainExecutor.execute(this::bindCameraUseCases);
        }
    }

    private boolean isVideoStabilizationEnabledForSession() {
        if (sessionConfig == null) {
            return false;
        }
        return "standard".equalsIgnoreCase(sessionConfig.getVideoStabilizationMode());
    }

    private boolean isStandardVideoStabilizationSupported() {
        if (camera == null) {
            return false;
        }
        try {
            String cameraId = Camera2CameraInfo.from(camera.getCameraInfo()).getCameraId();
            CameraManager cameraManager = (CameraManager) context.getSystemService(Context.CAMERA_SERVICE);
            if (cameraManager == null) {
                return false;
            }
            int[] modes = cameraManager
                .getCameraCharacteristics(cameraId)
                .get(CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES);
            if (modes == null) {
                return false;
            }
            for (int availableMode : modes) {
                if (availableMode == CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_ON) {
                    return true;
                }
            }
        } catch (CameraAccessException e) {
            Log.w(TAG, "Failed to read video stabilization modes", e);
        }
        return false;
    }
}
