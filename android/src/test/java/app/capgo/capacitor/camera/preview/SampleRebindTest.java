package app.capgo.capacitor.camera.preview;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.robolectric.util.ReflectionHelpers.setField;

import android.content.Context;
import android.widget.FrameLayout;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.ImageProxy;
import androidx.camera.lifecycle.ProcessCameraProvider;
import app.capgo.capacitor.camera.preview.model.CameraSessionConfiguration;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class SampleRebindTest {

    private final Queue<Runnable> main = new ArrayDeque<>();

    private final CameraXView.CameraXViewListener listener = mock(CameraXView.CameraXViewListener.class);

    private List<ImageCapture.OnImageCapturedCallback> requestRatioDuringSamples(int count) {
        Context context = RuntimeEnvironment.getApplication();
        CameraXView view = new CameraXView(context, null);
        view.setListener(listener);
        ImageCapture capture = mock(ImageCapture.class);
        ProcessCameraProvider provider = mock(ProcessCameraProvider.class);
        CameraSessionConfiguration config = new CameraSessionConfiguration(
            "device",
            "rear",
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
        setField(view, "previewContainer", new FrameLayout(context));
        setField(view, "cameraProvider", provider);
        setField(view, "sampleImageCapture", capture);
        setField(view, "cameraExecutor", mock(ExecutorService.class));
        setField(view, "mainExecutor", (Executor) main::add);

        for (int i = 0; i < count; i++) {
            view.captureSample(85, false);
        }
        ArgumentCaptor<ImageCapture.OnImageCapturedCallback> callback = ArgumentCaptor.forClass(ImageCapture.OnImageCapturedCallback.class);
        verify(capture, times(count)).takePicture(any(Executor.class), callback.capture());
        view.setAspectRatio("4:3");
        assertTrue(config.isRecorderAspectRatioExplicit());
        main.remove().run();
        verifyNoInteractions(provider);
        assertTrue(main.isEmpty());
        return callback.getAllValues();
    }

    private void assertRebindScheduled() {
        // Run the pending-rebind check and leave the actual hardware bind queued.
        main.remove().run();
        assertEquals(1, main.size());
    }

    @Test
    public void explicitDefaultRatioWaitsForSampleSuccess() {
        ImageCapture.OnImageCapturedCallback callback = requestRatioDuringSamples(1).get(0);
        ImageProxy image = mock(ImageProxy.class);
        ImageProxy.PlaneProxy plane = mock(ImageProxy.PlaneProxy.class);
        when(image.getPlanes()).thenReturn(new ImageProxy.PlaneProxy[] { plane });
        when(plane.getBuffer()).thenReturn(ByteBuffer.wrap(new byte[] { 1 }));
        callback.onCaptureSuccess(image);
        verify(listener).onSampleTaken("AQ==");
        verify(image).close();
        assertRebindScheduled();
    }

    @Test
    public void explicitDefaultRatioRetriesAfterSampleError() {
        requestRatioDuringSamples(1)
            .get(0)
            .onError(new ImageCaptureException(ImageCapture.ERROR_UNKNOWN, "failed", null));
        assertRebindScheduled();
    }

    @Test
    public void rebindWaitsForTheLastPendingSample() {
        List<ImageCapture.OnImageCapturedCallback> callbacks = requestRatioDuringSamples(2);
        callbacks.get(0).onError(new ImageCaptureException(ImageCapture.ERROR_UNKNOWN, "first", null));
        main.remove().run();
        assertTrue(main.isEmpty());
        callbacks.get(1).onError(new ImageCaptureException(ImageCapture.ERROR_UNKNOWN, "second", null));
        assertRebindScheduled();
    }
}
