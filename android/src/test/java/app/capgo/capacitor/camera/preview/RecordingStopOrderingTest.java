package app.capgo.capacitor.camera.preview;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.robolectric.util.ReflectionHelpers.getField;
import static org.robolectric.util.ReflectionHelpers.setField;

import androidx.camera.core.ImageCapture;
import androidx.camera.lifecycle.ProcessCameraProvider;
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
import org.robolectric.annotation.Config;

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
            "device",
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
    public void stopAfterEnqueueRollsBackMirror() {
        requestRecording(true);
        main.remove().run();
        assertTrue(config.isMirrorFrontCamera());
        view.stopSession();
        assertFalse(config.isMirrorFrontCamera());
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
}
