package app.capgo.capacitor.camera.preview;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.robolectric.util.ReflectionHelpers.getField;
import static org.robolectric.util.ReflectionHelpers.setField;

import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.os.Looper;
import android.util.Range;
import androidx.camera.core.ImageCapture;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.lifecycle.Lifecycle;
import app.capgo.capacitor.camera.preview.model.CameraSessionConfiguration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowCameraCharacteristics;

/**
 * Stop ordering for recording starts: a stop that the plugin already resolved must reject posted or
 * queued recording work and must not leave a rejected mirror override in the session config.
 */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class RecordingStopOrderingTest {

    private static final String STOPPED = "rejected: " + RecordingStartGuards.SESSION_STOPPED_MESSAGE;

    private final Queue<Runnable> main = new ArrayDeque<>();
    private final List<String> events = new ArrayList<>();
    private CameraXView view;
    private CameraSessionConfiguration config;

    @Before
    public void setUp() {
        view = new CameraXView(RuntimeEnvironment.getApplication(), null) {
            @Override
            public void startRecordVideo(Long maxDurationMillis, Long maxFileSize) {
                events.add("recorder called");
            }
        };
        config = new CameraSessionConfiguration(
            null, // Select by position so a stale bind can reach the provider without a physical device.
            "front",
            0,
            0,
            1080,
            1440,
            0,
            true,
            false,
            false,
            false,
            true,
            1f,
            "4:3",
            "contain",
            "none",
            false,
            true,
            "high"
        );
        setField(view, "sessionConfig", config);
        setField(view, "isRunning", true);
        setField(view, "cameraProvider", mock(ProcessCameraProvider.class));
        setField(view, "sampleImageCapture", mock(ImageCapture.class));
        setField(view, "cameraExecutor", mock(ExecutorService.class));
        setField(view, "mainExecutor", (Executor) main::add);
    }

    private void requestRecording(boolean mirror) {
        view.startRecordVideo(null, null, null, mirror, () -> events.add("resolved"), (error) -> events.add("rejected: " + error));
    }

    @Test
    public void startMirroredSessionThenMatchingRecordingDoesNotRebind() {
        config.setMirrorFrontCamera(true);
        requestRecording(true);
        main.remove().run();
        assertEquals(1, main.size()); // only the posted start, no bind
        main.remove().run();
        assertTrue(main.isEmpty());
        assertEquals(List.of("recorder called", "resolved"), events);
        assertTrue(config.isMirrorFrontCamera());
    }

    @Test
    public void deferredStopRejectsPostedStartWithCurrentMirror() {
        view.captureSample(85, false);
        requestRecording(false);
        main.remove().run(); // mirror callback posts the start
        view.stopSession();
        assertTrue(view.isStopDeferred());
        while (!main.isEmpty()) {
            main.remove().run();
        }
        assertEquals(List.of(STOPPED), events);
    }

    @Test
    public void stopBeforeQueuedMirrorOverrideKeepsConfig() {
        requestRecording(true);
        view.stopSession();
        main.remove().run();
        assertFalse(config.isMirrorFrontCamera());
        assertEquals(List.of(STOPPED), events);
    }

    @Test
    public void deferredStopBeforeQueuedMirrorOverrideKeepsConfig() {
        view.captureSample(85, false);
        requestRecording(true);
        view.stopSession();
        assertTrue(view.isStopDeferred());
        main.remove().run();
        assertFalse(config.isMirrorFrontCamera());
        assertEquals(List.of(STOPPED), events);
    }

    @Test
    public void deferredStopAfterEnqueueRollsBackMirrorImmediately() {
        view.captureSample(85, false);
        requestRecording(true);
        main.remove().run();
        assertTrue(config.isMirrorFrontCamera());
        view.stopSession();
        assertTrue(view.isStopDeferred());
        assertFalse(config.isMirrorFrontCamera());
        assertEquals(1, events.size());
        assertTrue(events.get(0).startsWith("rejected: "));
    }

    @Test
    public void stopAfterEnqueueRollsBackMirrorAndSkipsQueuedBind() {
        ProcessCameraProvider provider = getField(view, "cameraProvider");
        requestRecording(true);
        main.remove().run();
        assertTrue(config.isMirrorFrontCamera());
        view.stopSession();
        assertFalse(config.isMirrorFrontCamera());
        assertEquals(1, events.size());
        assertTrue(events.get(0).startsWith("rejected: "));

        assertFalse(view.isRunning());
        main.remove().run(); // Run the queued bind before teardown, which legitimately calls unbindAll.
        verifyNoInteractions(provider);
        assertFalse(view.isRunning());
        assertFalse(config.isMirrorFrontCamera());
        assertEquals(1, events.size());
    }

    @Test
    public void queuedMirrorBindAfterTeardownDoesNotTouchProvider() {
        Shadows.shadowOf(Looper.getMainLooper()).idle(); // Let the view lifecycle reach CREATED.
        ProcessCameraProvider provider = getField(view, "cameraProvider");
        config.setMirrorFrontCamera(true);
        requestRecording(false);
        main.remove().run();
        assertFalse(config.isMirrorFrontCamera());
        Runnable bind = main.remove();
        view.stopSession();
        main.remove().run(); // Teardown clears the pending stop flag.
        verify(provider).unbindAll();
        assertFalse(view.isStopping());
        assertEquals(Lifecycle.State.DESTROYED, view.getLifecycle().getCurrentState());

        bind.run();
        verifyNoMoreInteractions(provider);
        assertFalse(view.isRunning());
        assertTrue(config.isMirrorFrontCamera());
        assertEquals(1, events.size());
        assertTrue(events.get(0).startsWith("rejected: "));
    }

    @Test
    public void bindErrorRollsBackMirror() {
        requestRecording(true);
        main.remove().run();
        assertTrue(config.isMirrorFrontCamera());
        DeferredBindCallbacks pending = getField(view, "pendingRebindCallbacks");
        pending.completeError("simulated failure");
        assertFalse(config.isMirrorFrontCamera());
        assertEquals(List.of("rejected: simulated failure"), events);
    }

    private static final String FPS_STOPPED = "rejected: " + CameraXView.FRAME_RATE_STOPPED_MESSAGE;

    /** Advertises 30 and 60 FPS for the active camera and configures 30 FPS as the current rate. */
    private void configureFrameRates() {
        CameraManager manager = RuntimeEnvironment.getApplication().getSystemService(CameraManager.class);
        CameraCharacteristics characteristics = ShadowCameraCharacteristics.newCameraCharacteristics();
        Range<Integer> thirty = new Range<>(30, 30);
        Shadows.shadowOf(characteristics).set(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES, new Range[] {
            thirty,
            new Range<>(60, 60)
        });
        Shadows.shadowOf(manager).addCamera("0", characteristics);
        setField(view, "currentLogicalDeviceId", "0");
        setField(view, "configuredVideoFrameRate", 30);
        setField(view, "configuredVideoFrameRateRange", thirty);
    }

    private void requestFrameRate(int frameRate) {
        view.setVideoFrameRate(frameRate, () -> events.add("resolved"), (error) -> events.add("rejected: " + error));
    }

    @Test
    public void activeMatchingFrameRateResolvesWithoutRebind() {
        configureFrameRates();
        requestFrameRate(30);
        main.remove().run();
        assertEquals(List.of("resolved"), events);
        assertTrue(main.isEmpty());
    }

    @Test
    public void deferredStopRejectsMatchingFrameRate() {
        configureFrameRates();
        view.captureSample(85, false);
        view.stopSession();
        assertTrue(view.isStopDeferred());
        assertTrue(view.isRunning());
        requestFrameRate(30);
        while (!main.isEmpty()) {
            main.remove().run();
        }
        assertEquals(List.of(FPS_STOPPED), events);
    }

    @Test
    public void deferredStopRejectsChangedFrameRateAndKeepsConfig() {
        configureFrameRates();
        view.captureSample(85, false);
        view.stopSession();
        assertTrue(view.isStopDeferred());
        requestFrameRate(60);
        while (!main.isEmpty()) {
            main.remove().run();
        }
        assertEquals(List.of(FPS_STOPPED), events);
        assertEquals(Integer.valueOf(30), getField(view, "configuredVideoFrameRate"));
    }
}
