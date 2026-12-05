package app.capgo.capacitor.camera.preview;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class WebViewResizeTrackerTest {

    @Test
    public void reportsFoldAndUnfoldOnce() {
        WebViewResizeTracker tracker = new WebViewResizeTracker();
        tracker.reset(1080, 2424); // Pixel 9 Pro Fold cover screen

        assertTrue(tracker.update(2076, 2152)); // unfolded, still portrait
        assertFalse(tracker.update(2076, 2152)); // same layout pass again
        assertTrue(tracker.update(1080, 2424)); // folded back
    }

    @Test
    public void ignoresHeightOnlyChangesLikeAKeyboard() {
        WebViewResizeTracker tracker = new WebViewResizeTracker();
        tracker.reset(1080, 2424);

        assertFalse(tracker.update(1080, 1500)); // keyboard shown (adjustResize)
        assertFalse(tracker.update(1080, 2424)); // keyboard hidden
        assertTrue(tracker.update(2076, 2152)); // unfolded
    }

    @Test
    public void ignoresEmptySizes() {
        WebViewResizeTracker tracker = new WebViewResizeTracker();
        tracker.reset(1080, 2424);

        assertFalse(tracker.update(0, 0));
        assertFalse(tracker.update(1080, 0));
        assertFalse(tracker.update(1080, 2424));
    }

    @Test
    public void reportsFirstRealSizeAfterEmptyReset() {
        WebViewResizeTracker tracker = new WebViewResizeTracker();
        tracker.reset(0, 0);

        assertTrue(tracker.update(1080, 2424));
    }
}
