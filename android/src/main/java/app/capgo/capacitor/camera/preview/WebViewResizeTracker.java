package app.capgo.capacitor.camera.preview;

/**
 * Remembers the last WebView size the preview was laid out for.
 * <p>
 * An orientation change is not the only thing that resizes the WebView: folding or unfolding a
 * foldable (for example the Pixel Fold going from its 1080x2424 px cover screen to its 2076x2152 px
 * inner screen, both portrait), multi-window and freeform resizes change it without any rotation.
 * The preview has to be recomputed for every such change, but only once per new size.
 */
final class WebViewResizeTracker {

    private int width;
    private int height;

    /** Records {@code width x height} as laid out, without reporting a change. */
    synchronized void reset(int width, int height) {
        this.width = width;
        this.height = height;
    }

    /**
     * Records a new WebView size and returns whether it differs from the last one recorded.
     * Empty sizes (a WebView that is not laid out yet) are ignored.
     */
    synchronized boolean update(int width, int height) {
        if (width <= 0 || height <= 0) {
            return false;
        }
        if (width == this.width && height == this.height) {
            return false;
        }
        this.width = width;
        this.height = height;
        return true;
    }
}
