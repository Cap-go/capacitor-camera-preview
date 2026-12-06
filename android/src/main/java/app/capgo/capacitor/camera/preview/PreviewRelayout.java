package app.capgo.capacitor.camera.preview;

import java.util.Objects;
import java.util.function.BooleanSupplier;

/**
 * Placement rules for relayouts of an auto-placed preview after the WebView changes size or the
 * device rotates.
 * <p>
 * A WebView-only resize (fold, unfold, multi-window) keeps the vertical anchor and safe-area
 * offset that {@code startCamera} applied. A rotation, including a 180 degree one that keeps the
 * configuration orientation, recenters the preview as before.
 */
final class PreviewRelayout {

    static final String CENTER = "center";

    private PreviewRelayout() {}

    /**
     * Top offset of a {@code previewHeight} preview inside a {@code containerHeight} WebView,
     * placed per {@code positioning} ("top", "bottom", anything else centers) and shifted down by
     * {@code topInsetPx}, the safe-area inset {@code startCamera} adds for an edge-to-edge WebView
     * with {@code includeSafeAreaInsets} (0 otherwise).
     */
    static int anchoredTop(String positioning, int containerHeight, int previewHeight, int topInsetPx) {
        int free = Math.max(0, containerHeight - previewHeight);
        int top;
        if ("top".equals(positioning)) {
            top = 0;
        } else if ("bottom".equals(positioning)) {
            top = free;
        } else {
            top = free / 2;
        }
        return top + Math.max(0, topInsetPx);
    }

    /**
     * The vertical anchor for a relayout in {@code orientation}, given the anchor of the current
     * layout and the orientation it was made in: kept for a resize in the same orientation,
     * {@link #CENTER} after any rotation (90 or 180 degrees).
     */
    static String anchorForRelayout(String currentAnchor, String laidOutOrientation, String orientation) {
        if (!Objects.equals(laidOutOrientation, orientation)) {
            return CENTER;
        }
        return currentAnchor == null ? CENTER : currentAnchor;
    }

    /**
     * A deferred resize relayout that runs {@code relayout} only if the preview is still not
     * explicitly placed or sized when it executes: a setter that pins it between the resize and
     * the posted work must win.
     */
    static Runnable unlessExplicit(BooleanSupplier geometryExplicit, Runnable relayout) {
        return () -> {
            if (!geometryExplicit.getAsBoolean()) {
                relayout.run();
            }
        };
    }

    /**
     * Whether a geometry operation may touch the preview when it runs: the view exists and is
     * running, and no stop (or pause) is under way. A pause or stop that ran first wins.
     */
    static boolean canApplyGeometry(boolean viewPresent, boolean running, boolean stopping) {
        return viewPresent && running && !stopping;
    }

    /**
     * {@code restorableTop} for the configuration a relayout built, or -1 when a later call has
     * replaced it ({@code current} is not {@code built}): a stale anchored top must not leak into
     * a newer, centered configuration.
     */
    static int topForConfiguration(Object built, Object current, int restorableTop) {
        return built != null && built == current ? restorableTop : -1;
    }

    /**
     * The y (px) to keep in the restorable session configuration after a relayout placed the
     * preview at {@code placedTop}: -1 (center on resume) for a centered preview without an inset,
     * or when the layout did not run; otherwise the placed top, so pause/resume keeps the anchor.
     */
    static int restorableTop(String positioning, int topInsetPx, int placedTop) {
        if (placedTop < 0) {
            return -1;
        }
        boolean anchored = "top".equals(positioning) || "bottom".equals(positioning);
        return anchored || topInsetPx > 0 ? placedTop : -1;
    }

    /**
     * Whether {@code startCamera} placed or sized the preview explicitly ({@code x}/{@code y} are -1
     * and {@code width}/{@code height} 0 when omitted). A WebView resize relayouts only previews
     * that are neither, since it recenters them at the largest aspect-ratio fit.
     */
    static boolean startGeometryIsExplicit(int x, int y, int width, int height) {
        return x != -1 || y != -1 || width > 0 || height > 0;
    }

    /**
     * Whether {@code CameraXView.setAspectRatio} relayouts the preview: it skips an unchanged ratio
     * without coordinates, which must leave the resize state (laid-out size, anchor, explicit
     * geometry) untouched.
     */
    static boolean setAspectRatioChangesLayout(String currentAspectRatio, String requestedAspectRatio, Float x, Float y) {
        return x != null || y != null || requestedAspectRatio == null || !requestedAspectRatio.equals(currentAspectRatio);
    }
}
