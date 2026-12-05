package app.capgo.capacitor.camera.preview;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PreviewRelayoutTest {

    // Pixel 9 Pro Fold WebView heights in px, and a 4:3 preview shorter than each.
    private static final int COVER_H = 2424;
    private static final int INNER_H = 2152;
    private static final int PREVIEW_H = 1557;
    private static final int STATUS_BAR = 118;

    @Test
    public void keepsTheVerticalAnchorAcrossAnUnfold() {
        assertEquals(0, PreviewRelayout.anchoredTop("top", INNER_H, PREVIEW_H, 0));
        assertEquals(INNER_H - PREVIEW_H, PreviewRelayout.anchoredTop("bottom", INNER_H, PREVIEW_H, 0));
        assertEquals((INNER_H - PREVIEW_H) / 2, PreviewRelayout.anchoredTop("center", INNER_H, PREVIEW_H, 0));
        assertEquals(COVER_H - 1440, PreviewRelayout.anchoredTop("bottom", COVER_H, 1440, 0));
    }

    @Test
    public void keepsTheSafeAreaOffsetOfAnEdgeToEdgeWebView() {
        // startCamera adds the top inset with includeSafeAreaInsets on an edge-to-edge WebView.
        assertEquals(STATUS_BAR, PreviewRelayout.anchoredTop("top", INNER_H, PREVIEW_H, STATUS_BAR));
        assertEquals((INNER_H - PREVIEW_H) / 2 + STATUS_BAR, PreviewRelayout.anchoredTop("center", INNER_H, PREVIEW_H, STATUS_BAR));
        assertEquals(INNER_H - PREVIEW_H + STATUS_BAR, PreviewRelayout.anchoredTop("bottom", INNER_H, PREVIEW_H, STATUS_BAR));
        assertEquals(0, PreviewRelayout.anchoredTop("top", INNER_H, PREVIEW_H, -5));
    }

    @Test
    public void anchoredTopNeverGoesNegativeAndCentersUnknownValues() {
        assertEquals(0, PreviewRelayout.anchoredTop("bottom", 1000, 1200, 0));
        assertEquals(0, PreviewRelayout.anchoredTop("center", 1000, 1200, 0));
        assertEquals(100, PreviewRelayout.anchoredTop(null, 1000, 800, 0));
        assertEquals(100, PreviewRelayout.anchoredTop("middle", 1000, 800, 0));
    }

    @Test
    public void keepsTheAnchorForAResizeInTheSameOrientation() {
        assertEquals("top", PreviewRelayout.anchorForRelayout("top", "portrait", "portrait"));
        assertEquals("bottom", PreviewRelayout.anchorForRelayout("bottom", "landscape-left", "landscape-left"));
        assertEquals("center", PreviewRelayout.anchorForRelayout(null, "portrait", "portrait"));
    }

    @Test
    public void recentersAfterQuarterAndHalfTurns() {
        assertEquals("center", PreviewRelayout.anchorForRelayout("top", "portrait", "landscape-left"));
        // 180 degrees: Configuration.orientation stays portrait, the orientation string does not.
        assertEquals("center", PreviewRelayout.anchorForRelayout("top", "portrait", "portrait-upside-down"));
        assertEquals("center", PreviewRelayout.anchorForRelayout("bottom", "landscape-left", "landscape-right"));
        assertEquals("center", PreviewRelayout.anchorForRelayout("top", null, "portrait"));
    }

    @Test
    public void anUnchangedAspectRatioWithoutCoordinatesIsANativeNoOp() {
        assertFalse(PreviewRelayout.setAspectRatioChangesLayout("4:3", "4:3", null, null));
        assertTrue(PreviewRelayout.setAspectRatioChangesLayout("4:3", "16:9", null, null));
        assertTrue(PreviewRelayout.setAspectRatioChangesLayout("4:3", "4:3", 10f, null));
        assertTrue(PreviewRelayout.setAspectRatioChangesLayout("4:3", "4:3", null, 10f));
        assertTrue(PreviewRelayout.setAspectRatioChangesLayout(null, "4:3", null, null));
    }

    @Test
    public void aSkippedSetAspectRatioKeepsTheKeyboardFreeLaidOutSize() {
        // Keyboard open: the WebView shrank to 1500 px without a relayout. A no-op setAspectRatio
        // must not record 1500, or closing the keyboard would relayout (and rebind) for nothing.
        WebViewResizeTracker tracker = new WebViewResizeTracker();
        tracker.markLaidOut(1080, COVER_H);
        assertFalse(tracker.needsRelayout(1080, 1500));
        if (PreviewRelayout.setAspectRatioChangesLayout("4:3", "4:3", null, null)) {
            tracker.markLaidOut(1080, 1500);
        }
        assertFalse(tracker.needsRelayout(1080, COVER_H)); // keyboard closed
    }

    @Test
    public void explicitStartSizeOrPositionPinsThePreview() {
        assertFalse(PreviewRelayout.startGeometryIsExplicit(-1, -1, 0, 0)); // fully auto-placed
        // start({ width: 240, height: 320 }) is centered but keeps its size across a resize.
        assertTrue(PreviewRelayout.startGeometryIsExplicit(-1, -1, 240, 320));
        assertTrue(PreviewRelayout.startGeometryIsExplicit(-1, -1, 240, 0));
        assertTrue(PreviewRelayout.startGeometryIsExplicit(-1, -1, 0, 320));
        assertTrue(PreviewRelayout.startGeometryIsExplicit(0, -1, 0, 0));
        assertTrue(PreviewRelayout.startGeometryIsExplicit(-1, 40, 0, 0));
    }

    @Test
    public void pauseResumeKeepsAnAnchoredOrInsetPlacement() {
        // A top-anchored 1200x1600 preview in a 1200x2400 WebView stays at y=0 after resume.
        assertEquals(0, PreviewRelayout.restorableTop("top", 0, 0));
        assertEquals(800, PreviewRelayout.restorableTop("bottom", 0, 800));
        assertEquals(400 + STATUS_BAR, PreviewRelayout.restorableTop("center", STATUS_BAR, 400 + STATUS_BAR));
        // Centered without an inset (and every rotation) keeps -1: resume centers, as before.
        assertEquals(-1, PreviewRelayout.restorableTop("center", 0, 400));
        assertEquals(-1, PreviewRelayout.restorableTop(null, 0, 400));
        // The layout did not run.
        assertEquals(-1, PreviewRelayout.restorableTop("top", 0, -1));
    }

    @Test
    public void overlappingSetAspectRatioCallsDecideAgainstTheRatioTheViewHolds() {
        // Call A (16:9 at x=10) then call B (4:3, no coordinates), each decided when its UI work
        // runs. Decided up front, B would compare against the old 4:3 and skip clearing A's
        // explicit geometry; decided in order, it sees A's 16:9 and is a real (centering) change.
        assertTrue(PreviewRelayout.setAspectRatioChangesLayout("4:3", "16:9", 10f, null));
        assertFalse(PreviewRelayout.setAspectRatioChangesLayout("4:3", "4:3", null, null));
        assertTrue(PreviewRelayout.setAspectRatioChangesLayout("16:9", "4:3", null, null));
    }

    @Test
    public void aPostedResizeRelayoutRechecksExplicitGeometryWhenItRuns() {
        boolean[] explicit = { false };
        int[] relayouts = { 0 };
        Runnable posted = PreviewRelayout.unlessExplicit(() -> explicit[0], () -> relayouts[0]++);

        // setPreviewSize pins the preview after the resize was seen, before the posted work runs.
        explicit[0] = true;
        posted.run();
        assertEquals(0, relayouts[0]);

        // Still auto-placed when it runs: relayout.
        explicit[0] = false;
        posted.run();
        assertEquals(1, relayouts[0]);
    }

    @Test
    public void aGeometryOperationRechecksTheCameraWhenItRuns() {
        assertTrue(PreviewRelayout.canApplyGeometry(true, true, false));
        // A pause or stop that ran before the queued operation: it must not touch the preview.
        assertFalse(PreviewRelayout.canApplyGeometry(true, false, false));
        assertFalse(PreviewRelayout.canApplyGeometry(true, true, true));
        assertFalse(PreviewRelayout.canApplyGeometry(false, false, false));
    }

    @Test
    public void anAnchoredTopIsKeptOnlyInTheConfigurationItsRelayoutBuilt() {
        Object anchoredConfig = new Object();
        Object laterCenteredConfig = new Object();
        assertEquals(0, PreviewRelayout.topForConfiguration(anchoredConfig, anchoredConfig, 0));
        assertEquals(-1, PreviewRelayout.topForConfiguration(anchoredConfig, laterCenteredConfig, 0));
        assertEquals(-1, PreviewRelayout.topForConfiguration(null, null, 0));
    }

    @Test
    public void queuedGeometryOperationsDecideAgainstTheStateWhenEachRuns() {
        // setPreviewSize, setAspectRatio(16:9, x), setAspectRatio(4:3) queued back to back on the
        // UI thread: each reads the state the previous one left, so the last call wins.
        final String[] ratio = { "4:3" };
        final boolean[] explicit = { false };
        java.util.List<Runnable> uiQueue = new java.util.ArrayList<>();
        uiQueue.add(() -> explicit[0] = true); // setPreviewSize
        uiQueue.add(() -> {
            if (PreviewRelayout.setAspectRatioChangesLayout(ratio[0], "16:9", 10f, null)) {
                explicit[0] = true;
                ratio[0] = "16:9";
            }
        });
        uiQueue.add(() -> {
            if (PreviewRelayout.setAspectRatioChangesLayout(ratio[0], "4:3", null, null)) {
                explicit[0] = false;
                ratio[0] = "4:3";
            }
        });
        Runnable resizeRelayout = PreviewRelayout.unlessExplicit(() -> explicit[0], () -> ratio[0] = "relaid-out");
        for (Runnable operation : uiQueue) {
            operation.run();
        }
        assertEquals("4:3", ratio[0]);
        assertFalse(explicit[0]);
        resizeRelayout.run();
        assertEquals("relaid-out", ratio[0]);
    }
}
