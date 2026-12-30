package app.capgo.capacitor.camera.preview;

import static org.junit.Assert.assertEquals;

import android.util.Size;
import androidx.annotation.NonNull;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LifecycleRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 31)
public class CameraPreviewSurfaceProducerTest implements LifecycleOwner {

    private final LifecycleRegistry host = new LifecycleRegistry(this);

    @Override
    @NonNull
    public Lifecycle getLifecycle() {
        return host;
    }

    @Test
    public void normalizesPortraitAndCapsLargeSensorBounds() {
        assertEquals(new Size(1280, 720), CameraPreviewSurfaceProducer.sensorBound(720, 1280));
        assertEquals(new Size(1920, 1080), CameraPreviewSurfaceProducer.sensorBound(3840, 2160));
        assertEquals(new Size(1440, 1080), CameraPreviewSurfaceProducer.sensorBound(3000, 4000));
    }

    @Test
    public void cameraOnlyRunsWhileHostIsResumed() {
        CameraPreviewSurfaceProducer.SurfaceLifecycleOwner owner = new CameraPreviewSurfaceProducer.SurfaceLifecycleOwner();
        owner.moveToState(Lifecycle.State.CREATED);
        host.setCurrentState(Lifecycle.State.STARTED);
        host.addObserver(owner);
        assertEquals(Lifecycle.State.CREATED, owner.getLifecycle().getCurrentState());
        host.setCurrentState(Lifecycle.State.RESUMED);
        assertEquals(Lifecycle.State.RESUMED, owner.getLifecycle().getCurrentState());
        host.setCurrentState(Lifecycle.State.STARTED);
        assertEquals(Lifecycle.State.CREATED, owner.getLifecycle().getCurrentState());
        host.setCurrentState(Lifecycle.State.RESUMED);
        assertEquals(Lifecycle.State.RESUMED, owner.getLifecycle().getCurrentState());
        host.setCurrentState(Lifecycle.State.DESTROYED);
        assertEquals(Lifecycle.State.DESTROYED, owner.getLifecycle().getCurrentState());
    }
}
