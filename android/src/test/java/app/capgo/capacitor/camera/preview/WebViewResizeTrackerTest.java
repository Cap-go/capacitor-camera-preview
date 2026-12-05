package app.capgo.capacitor.camera.preview;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class WebViewResizeTrackerTest {

    // Pixel 9 Pro Fold WebView sizes in px.
    private static final int COVER_W = 1080;
    private static final int COVER_H = 2424;
    private static final int INNER_W = 2076;
    private static final int INNER_H = 2152;

    /** Mirrors CameraPreview: relayout (and record the size) only when the tracker asks for it. */
    private static boolean resize(WebViewResizeTracker tracker, int width, int height) {
        if (!tracker.needsRelayout(width, height)) {
            return false;
        }
        tracker.markLaidOut(width, height);
        return true;
    }

    @Test
    public void reportsFoldAndUnfoldOnce() {
        WebViewResizeTracker tracker = new WebViewResizeTracker();
        tracker.markLaidOut(COVER_W, COVER_H);

        assertTrue(resize(tracker, INNER_W, INNER_H)); // unfolded, still portrait
        assertFalse(resize(tracker, INNER_W, INNER_H)); // same layout pass again
        assertTrue(resize(tracker, COVER_W, COVER_H)); // folded back
    }

    @Test
    public void ignoresAKeyboardOpeningAndClosing() {
        WebViewResizeTracker tracker = new WebViewResizeTracker();
        tracker.markLaidOut(COVER_W, COVER_H);

        assertFalse(resize(tracker, COVER_W, 1500)); // keyboard shown (adjustResize)
        assertFalse(resize(tracker, COVER_W, COVER_H)); // keyboard hidden
        assertTrue(resize(tracker, INNER_W, INNER_H)); // unfolded
    }

    @Test
    public void relayoutsWhenAKeyboardOpenDuringAnUnfoldCloses() {
        WebViewResizeTracker tracker = new WebViewResizeTracker();
        tracker.markLaidOut(COVER_W, 1500); // keyboard open on the cover screen

        assertTrue(resize(tracker, INNER_W, 1000)); // unfolded with the keyboard still open
        assertTrue(resize(tracker, INNER_W, INNER_H)); // keyboard closed: the full height is back
        assertFalse(resize(tracker, INNER_W, 1000)); // keyboard opened again: keep the preview
    }

    @Test
    public void ignoresEmptySizes() {
        WebViewResizeTracker tracker = new WebViewResizeTracker();
        tracker.markLaidOut(COVER_W, COVER_H);

        assertFalse(tracker.needsRelayout(0, 0));
        assertFalse(tracker.needsRelayout(COVER_W, 0));
        assertFalse(tracker.needsRelayout(COVER_W, COVER_H));
    }

    @Test
    public void reportsFirstRealSizeAfterEmptyLayout() {
        WebViewResizeTracker tracker = new WebViewResizeTracker();
        tracker.markLaidOut(0, 0);

        assertTrue(tracker.needsRelayout(COVER_W, COVER_H));
    }

    @Test
    public void keepsTheVerticalAnchorAcrossAnUnfold() {
        // A preview shorter than the WebView stays at its configured edge after the fold changes size.
        assertEquals(0, WebViewResizeTracker.anchoredTop("top", INNER_H, 1557));
        assertEquals(INNER_H - 1557, WebViewResizeTracker.anchoredTop("bottom", INNER_H, 1557));
        assertEquals((INNER_H - 1557) / 2, WebViewResizeTracker.anchoredTop("center", INNER_H, 1557));
        assertEquals(COVER_H - 1440, WebViewResizeTracker.anchoredTop("bottom", COVER_H, 1440));
    }

    @Test
    public void anchoredTopNeverGoesNegativeAndCentersUnknownValues() {
        assertEquals(0, WebViewResizeTracker.anchoredTop("bottom", 1000, 1200));
        assertEquals(0, WebViewResizeTracker.anchoredTop("center", 1000, 1200));
        assertEquals(100, WebViewResizeTracker.anchoredTop(null, 1000, 800));
        assertEquals(100, WebViewResizeTracker.anchoredTop("middle", 1000, 800));
    }
}
