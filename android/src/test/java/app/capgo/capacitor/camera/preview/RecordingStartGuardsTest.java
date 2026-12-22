package app.capgo.capacitor.camera.preview;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;

public class RecordingStartGuardsTest {

    @Test
    public void mirrorSessionMatches_rejectsStaleRecordingRequest() {
        assertTrue(RecordingStartGuards.mirrorSessionMatches(true, true));
        assertFalse(RecordingStartGuards.mirrorSessionMatches(false, true));
    }

    @Test
    public void frameRateMatches_rejectsStaleRecordingRequest() {
        assertTrue(RecordingStartGuards.frameRateMatches(30, 30));
        assertFalse(RecordingStartGuards.frameRateMatches(60, 30));
        assertFalse(RecordingStartGuards.frameRateMatches(null, 30));
    }

    @Test
    public void deferUntilVideoCaptureBound_startsImmediatelyWhenVideoCaptureIsBound() {
        DeferredBindCallbacks pending = new DeferredBindCallbacks();
        List<String> events = new ArrayList<>();

        boolean deferred = RecordingStartGuards.deferUntilVideoCaptureBound(
            false,
            pending,
            () -> events.add("start"),
            (m) -> events.add("error")
        );

        assertFalse(deferred);
        assertFalse(pending.hasPending());
        assertTrue(events.isEmpty());
    }

    @Test
    public void deferUntilVideoCaptureBound_holdsStartUntilDeferredBindSucceeds() {
        DeferredBindCallbacks pending = new DeferredBindCallbacks();
        List<String> events = new ArrayList<>();

        boolean deferred = RecordingStartGuards.deferUntilVideoCaptureBound(
            true,
            pending,
            () -> events.add("start"),
            (m) -> events.add("error")
        );

        assertTrue(deferred);
        assertTrue(pending.hasPending());
        assertTrue("recording must not start on an unbound VideoCapture", events.isEmpty());

        assertTrue(pending.completeSuccess());
        assertEquals(List.of("start"), events);
        assertFalse(pending.hasPending());
    }

    @Test
    public void deferUntilVideoCaptureBound_rejectsStartWhenDeferredBindFails() {
        DeferredBindCallbacks pending = new DeferredBindCallbacks();
        List<String> events = new ArrayList<>();
        AtomicReference<String> error = new AtomicReference<>();

        RecordingStartGuards.deferUntilVideoCaptureBound(true, pending, () -> events.add("start"), error::set);
        pending.completeError("Camera session stopped before camera rebind completed");

        assertTrue(events.isEmpty());
        assertEquals("Camera session stopped before camera rebind completed", error.get());
    }

    @Test
    public void deferUntilVideoCaptureBound_runsAfterEarlierQueuedRebindCallbacks() {
        DeferredBindCallbacks pending = new DeferredBindCallbacks();
        List<String> events = new ArrayList<>();
        AtomicReference<String> error = new AtomicReference<>();
        pending.enqueue(() -> events.add("frameRate"), (m) -> events.add("frameRateError"));

        RecordingStartGuards.deferUntilVideoCaptureBound(true, pending, () -> events.add("start"), error::set);
        pending.completeSuccess();

        assertEquals(List.of("frameRate", "start"), events);
        assertNull(error.get());
    }

    @Test
    public void deferUntilVideoCaptureBound_retryCanWaitForASecondDeferredBind() {
        DeferredBindCallbacks pending = new DeferredBindCallbacks();
        List<String> events = new ArrayList<>();
        boolean[] bindStillDeferred = { true };
        Runnable[] start = new Runnable[1];
        start[0] = () -> {
            if (RecordingStartGuards.deferUntilVideoCaptureBound(bindStillDeferred[0], pending, start[0], (m) -> events.add("error"))) {
                events.add("waiting");
                return;
            }
            events.add("start");
        };

        start[0].run();
        pending.completeSuccess();
        bindStillDeferred[0] = false;
        pending.completeSuccess();

        assertEquals(List.of("waiting", "waiting", "start"), events);
    }
}
