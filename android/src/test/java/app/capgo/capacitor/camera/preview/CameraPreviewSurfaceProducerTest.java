package app.capgo.capacitor.camera.preview;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import android.graphics.SurfaceTexture;
import android.os.Looper;
import android.util.Size;
import android.view.Surface;
import androidx.annotation.NonNull;
import androidx.camera.core.CameraSelector;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LifecycleRegistry;
import app.capgo.nativesurface.core.NativeSurfaceConfig;
import java.util.Collections;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.IntPredicate;
import kotlin.Unit;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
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
    public void immediateFlipWaitsForCameraAvailability() throws Exception {
        class DelayedCamera extends CameraPreviewSurfaceProducer {

            CompletableFuture<IntPredicate> pending;
            boolean failRebind;

            @Override
            void rebindPreview(boolean switching) {
                if (failRebind) throw new IllegalStateException("Previous renderer did not stop");
            }

            DelayedCamera() {
                super(null);
            }

            @Override
            void startCameraOrFallback(CompletableFuture<IntPredicate> ready) {
                pending = ready;
            }
        }
        DelayedCamera producer = new DelayedCamera();
        SurfaceTexture texture = new SurfaceTexture(0);
        Surface surface = new Surface(texture);
        try {
            producer.start(
                new NativeSurfaceConfig("test", 640, 480, 30, 1000000, false, Collections.emptyMap()),
                surface,
                () -> Unit.INSTANCE
            );
            FutureTask<Object> flip = new FutureTask<>(() -> producer.handleCommand("flip", Collections.emptyMap()).get("position"));
            new Thread(flip).start();
            assertThrows(TimeoutException.class, () -> flip.get(100, TimeUnit.MILLISECONDS));
            producer.pending.complete((facing) -> facing == CameraSelector.LENS_FACING_FRONT);
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (!flip.isDone() && System.nanoTime() < deadline) {
                Shadows.shadowOf(Looper.getMainLooper()).idle();
                Thread.sleep(1);
            }
            assertEquals("front", flip.get(5, TimeUnit.SECONDS));
            assertThrows(IllegalStateException.class, () -> producer.handleCommand("flip", Collections.emptyMap()));
            producer.failRebind = true;
            assertEquals(
                "Camera preview rebind failed",
                producer.handleCommand("flip", Collections.singletonMap("position", "front")).get("error")
            );
            assertThrows(IllegalStateException.class, () -> producer.handleCommand("flip", Collections.singletonMap("position", "front")));
        } finally {
            producer.stop();
            surface.release();
            texture.release();
        }
    }

    @Test
    public void flipRejectsMissingFacingBeforeChangingPosition() {
        int rear = CameraSelector.LENS_FACING_BACK;
        int front = CameraSelector.LENS_FACING_FRONT;
        assertThrows(IllegalStateException.class, () -> CameraPreviewSurfaceProducer.requireFlipFacing(rear, "front", (f) -> f == rear));
        assertThrows(IllegalStateException.class, () -> CameraPreviewSurfaceProducer.requireFlipFacing(front, null, (f) -> f == front));
        assertEquals(rear, CameraPreviewSurfaceProducer.requireFlipFacing(rear, "rear", (f) -> f == rear));
        assertEquals(front, CameraPreviewSurfaceProducer.requireFlipFacing(rear, null, (f) -> true));
    }

    @Test
    public void pinchReleasesNeverFocusAndNextTapWorks() {
        CameraPreviewSurfaceProducer.SurfaceGesture gesture = new CameraPreviewSurfaceProducer.SurfaceGesture();
        gesture.down(4);
        gesture.down(7);
        assertEquals(true, gesture.beginPinch());
        assertEquals(false, gesture.end(4, false));
        assertEquals(false, gesture.end(7, false));
        gesture.down(4);
        assertEquals(true, gesture.end(4, false));
        gesture.down(4);
        gesture.down(7);
        gesture.beginPinch();
        assertEquals(false, gesture.end(7, true));
        assertEquals(false, gesture.end(4, false));
    }

    @Test
    public void deferredStopReturnsBeforeDrainAndReleasesOnlyAfterWorkerExit() throws Exception {
        CameraPreviewSurfaceProducer producer = new CameraPreviewSurfaceProducer(null);
        CountDownLatch draining = new CountDownLatch(1);
        CountDownLatch stalled = new CountDownLatch(1);
        CountDownLatch released = new CountDownLatch(1);
        AtomicBoolean aliveAtRelease = new AtomicBoolean(true);
        Thread writer = new Thread(() -> {
            while (stalled.getCount() > 0) {
                try {
                    stalled.await();
                } catch (InterruptedException ignored) {
                    draining.countDown();
                }
            }
        });
        java.lang.reflect.Field field = CameraPreviewSurfaceProducer.class.getDeclaredField("fallbackThread");
        field.setAccessible(true);
        field.set(producer, writer);
        writer.start();
        try {
            producer.stop(() -> {
                aliveAtRelease.set(writer.isAlive());
                released.countDown();
            });
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (draining.getCount() > 0 && System.nanoTime() < deadline) {
                Shadows.shadowOf(Looper.getMainLooper()).idle();
                Thread.sleep(1);
            }
            assertEquals(0L, draining.getCount());
            assertEquals(1L, released.getCount());
        } finally {
            stalled.countDown();
        }
        assertEquals(true, released.await(5, TimeUnit.SECONDS));
        assertEquals(false, aliveAtRelease.get());
    }

    @Test
    public void interruptedStopWaitsForMainThreadAndRestoresInterrupt() throws Exception {
        CameraPreviewSurfaceProducer producer = new CameraPreviewSurfaceProducer(null);
        FutureTask<Boolean> stop = new FutureTask<>(() -> {
            Thread.currentThread().interrupt();
            producer.stop();
            return Thread.currentThread().isInterrupted();
        });
        Thread worker = new Thread(stop);
        worker.start();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (worker.getState() != Thread.State.WAITING && !stop.isDone() && System.nanoTime() < deadline) {
            Thread.sleep(1);
        }
        boolean waiting = !stop.isDone();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertEquals(true, stop.get(5, TimeUnit.SECONDS));
        assertEquals(true, waiting);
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
