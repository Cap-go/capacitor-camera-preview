package app.capgo.capacitor.camera.preview;

/**
 * Remembers the WebView size the preview was last laid out for, and decides when a new WebView
 * size needs a relayout.
 * <p>
 * An orientation change is not the only thing that resizes the WebView: folding or unfolding a
 * foldable (for example the Pixel Fold going from its 1080x2424 px cover screen to its 2076x2152 px
 * inner screen, both portrait), multi-window and freeform resizes change it without any rotation.
 * A soft keyboard with {@code adjustResize} shrinks only the height, and must not move the preview.
 */
final class WebViewResizeTracker {

    private int laidOutWidth;
    private int laidOutHeight;

    /** Records {@code width x height} as the size the preview is laid out for. */
    synchronized void markLaidOut(int width, int height) {
        this.laidOutWidth = width;
        this.laidOutHeight = height;
    }

    /**
     * Whether a WebView of {@code width x height} needs a relayout: its width changed (fold, unfold,
     * rotation, multi-window), or it is taller than the size the preview was laid out for (a
     * keyboard that was open during that layout has closed). A keyboard opening, or closing back
     * to the laid-out height, never does. Empty sizes (a WebView not laid out yet) never do.
     */
    synchronized boolean needsRelayout(int width, int height) {
        if (width <= 0 || height <= 0) {
            return false;
        }
        return width != laidOutWidth || height > laidOutHeight;
    }

    /**
     * Top offset of a {@code previewHeight} preview inside a {@code containerHeight} WebView that
     * keeps its vertical anchor ({@code positioning}: "top", "bottom" or "center") across a resize.
     */
    static int anchoredTop(String positioning, int containerHeight, int previewHeight) {
        int free = Math.max(0, containerHeight - previewHeight);
        if ("top".equals(positioning)) {
            return 0;
        }
        if ("bottom".equals(positioning)) {
            return free;
        }
        return free / 2;
    }
}
