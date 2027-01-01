package app.capgo.capacitor.camera.preview;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicIntegerArray;
import org.junit.Test;

public class DeferredBindCallbacksTest {

    @Test
    public void enqueue_chainsSuccessWithoutDroppingEarlierCallbacks() {
        DeferredBindCallbacks pending = new DeferredBindCallbacks();
        List<String> order = new ArrayList<>();
        pending.enqueue(() -> order.add("mirror"), (message) -> order.add("error:" + message));
        pending.enqueue(() -> order.add("fps"), (message) -> order.add("error:" + message));

        assertTrue(pending.completeSuccess());
        assertEquals(List.of("mirror", "fps"), order);
        assertFalse(pending.hasPending());
    }

    @Test
    public void completeError_settlesEveryQueuedHandlerNewestFirst() {
        DeferredBindCallbacks pending = new DeferredBindCallbacks();
        List<String> errors = new ArrayList<>();
        pending.enqueue(() -> {}, (message) -> errors.add("first:" + message));
        pending.enqueue(() -> {}, (message) -> errors.add("second:" + message));
        pending.enqueue(() -> {}, (message) -> errors.add("third:" + message));

        assertTrue(pending.completeError("boom"));
        assertEquals(List.of("third:boom", "second:boom", "first:boom"), errors);
        assertFalse(pending.hasPending());
    }

    @Test
    public void completeError_unwindsFrameRateRollbacksToOriginalValue() {
        DeferredBindCallbacks pending = new DeferredBindCallbacks();
        int[] frameRate = { 30 };
        int firstPrevious = frameRate[0];
        frameRate[0] = 60;
        pending.enqueue(() -> {}, (message) -> frameRate[0] = firstPrevious);
        int secondPrevious = frameRate[0];
        frameRate[0] = 120;
        pending.enqueue(() -> {}, (message) -> frameRate[0] = secondPrevious);

        assertTrue(pending.completeError("rebind failed"));
        assertEquals(30, frameRate[0]);
    }

    @Test
    public void completeError_runsEarlierHandlersEvenIfLaterOneThrows() {
        DeferredBindCallbacks pending = new DeferredBindCallbacks();
        List<String> errors = new ArrayList<>();
        pending.enqueue(() -> {}, (message) -> errors.add("first:" + message));
        pending.enqueue(
            () -> {},
            (message) -> {
                throw new IllegalStateException("handler failed");
            }
        );

        try {
            pending.completeError("boom");
        } catch (IllegalStateException expected) {
            // the later handler failure still propagates
        }
        assertEquals(List.of("first:boom"), errors);
        assertFalse(pending.hasPending());
    }

    @Test
    public void concurrentEnqueueAndStop_settlesEveryRequestExactlyOnce() throws Exception {
        DeferredBindCallbacks pending = new DeferredBindCallbacks();
        final int requests = 2000;
        AtomicIntegerArray settled = new AtomicIntegerArray(requests);
        CountDownLatch start = new CountDownLatch(1);
        Thread producer = new Thread(() -> {
            try {
                start.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            for (int i = 0; i < requests; i++) {
                final int id = i;
                pending.enqueue(() -> settled.incrementAndGet(id), (message) -> settled.incrementAndGet(id));
            }
        });
        Thread stopper = new Thread(() -> {
            try {
                start.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            for (int i = 0; i < requests; i++) {
                pending.completeError("stopped");
            }
        });
        producer.start();
        stopper.start();
        start.countDown();
        producer.join();
        stopper.join();
        pending.completeError("stopped");

        for (int i = 0; i < requests; i++) {
            assertEquals("request " + i + " settled count", 1, settled.get(i));
        }
        assertFalse(pending.hasPending());
    }

    @Test
    public void enqueueWhileRunning_rejectsRequestEnqueuedAfterStopDrained() {
        DeferredBindCallbacks callbacks = new DeferredBindCallbacks();
        List<String> events = new ArrayList<>();
        // Stop already cleared the running flag and drained the (empty) queue on the camera executor.
        callbacks.completeError("drained");

        boolean running = callbacks.enqueueWhileRunning(
            () -> events.add("success"),
            (m) -> events.add("error:" + m),
            () -> false,
            "stopped"
        );

        assertFalse(running);
        assertEquals(List.of("error:stopped"), events);
        assertFalse(callbacks.hasPending());
        assertFalse("a later bind must not run the stale request", callbacks.completeSuccess());
        assertEquals(List.of("error:stopped"), events);
    }

    @Test
    public void enqueueWhileRunning_rejectsEveryStaleRequestOnceWhenChainedBehindPending() {
        DeferredBindCallbacks callbacks = new DeferredBindCallbacks();
        List<String> events = new ArrayList<>();
        boolean[] running = { true };
        callbacks.enqueue(() -> events.add("first"), (m) -> events.add("firstError:" + m));
        // Stop clears the flag between the caller's hasPending() read and its enqueue.
        running[0] = false;

        boolean stillRunning = callbacks.enqueueWhileRunning(
            () -> events.add("second"),
            (m) -> events.add("secondError:" + m),
            () -> running[0],
            "stopped"
        );
        // Stop's own drain then finds nothing left.
        assertFalse(callbacks.completeError("drained"));

        assertFalse(stillRunning);
        assertEquals(List.of("secondError:stopped", "firstError:stopped"), events);
        assertFalse(callbacks.hasPending());
    }

    @Test
    public void enqueueWhileRunning_keepsRequestQueuedWhileSessionRuns() {
        DeferredBindCallbacks callbacks = new DeferredBindCallbacks();
        List<String> events = new ArrayList<>();

        assertTrue(callbacks.enqueueWhileRunning(() -> events.add("success"), (m) -> events.add("error"), () -> true, "stopped"));
        assertTrue(callbacks.hasPending());
        assertTrue(events.isEmpty());

        assertTrue(callbacks.completeSuccess());
        assertEquals(List.of("success"), events);
    }
}
