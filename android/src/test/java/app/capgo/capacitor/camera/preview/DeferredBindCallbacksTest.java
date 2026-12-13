package app.capgo.capacitor.camera.preview;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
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
    public void completeError_usesFirstHandlerOnly() {
        DeferredBindCallbacks pending = new DeferredBindCallbacks();
        List<String> errors = new ArrayList<>();
        pending.enqueue(() -> {}, (message) -> errors.add("first:" + message));
        pending.enqueue(() -> {}, (message) -> errors.add("second:" + message));

        assertTrue(pending.completeError("boom"));
        assertEquals(List.of("first:boom"), errors);
    }
}
