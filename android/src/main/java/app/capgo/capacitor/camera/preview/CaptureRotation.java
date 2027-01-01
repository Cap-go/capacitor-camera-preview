package app.capgo.capacitor.camera.preview;

import android.view.Surface;
import com.getcapacitor.PluginCall;
import org.json.JSONObject;

/**
 * Maps app-provided capture rotation degrees to platform capture rotation constants.
 * Degrees match {@link PhysicalOrientationResolver} outputs when the device is held in that pose:
 * {@code 0} portrait upright, {@code 90} landscape with top edge to the left ({@link Surface#ROTATION_90}),
 * {@code -90} landscape with top edge to the right ({@link Surface#ROTATION_270}), {@code 180} upside-down portrait.
 * {@link Surface#ROTATION_0} is relative to the device's natural orientation (portrait on most phones, landscape on
 * landscape-natural tablets); CameraX applies it the same way as display rotation.
 */
public final class CaptureRotation {

    public static final String INVALID_ROTATION_MESSAGE = "Invalid rotation: expected 0, 90, -90, or 180";

    private CaptureRotation() {}

    /**
     * @return degrees when {@code rotation} is present and valid; {@code null} when omitted.
     */
    public static Integer parseDegrees(JSONObject data) {
        if (data == null || !data.has("rotation") || data.isNull("rotation")) {
            return null;
        }
        Object raw = data.opt("rotation");
        if (!(raw instanceof Number)) {
            return invalidSentinel();
        }
        double value = ((Number) raw).doubleValue();
        if (!Double.isFinite(value) || value != Math.rint(value)) {
            return invalidSentinel();
        }
        int degrees = (int) value;
        if (degrees == 0 || degrees == 90 || degrees == -90 || degrees == 180) {
            return degrees;
        }
        return invalidSentinel();
    }

    public static Integer parseDegrees(PluginCall call) {
        return parseDegrees(call != null ? call.getData() : null);
    }

    /**
     * Marker return value for invalid explicit rotation (distinct from omitted).
     */
    public static Integer invalidSentinel() {
        return Integer.MIN_VALUE;
    }

    public static boolean isInvalidSentinel(Integer parsed) {
        return parsed != null && parsed == Integer.MIN_VALUE;
    }

    /**
     * @param degrees validated {@code 0}, {@code 90}, {@code -90}, or {@code 180}
     * @return {@link Surface#ROTATION_0} for {@code 0} (natural orientation), {@link Surface#ROTATION_90} for
     *     {@code 90}, {@link Surface#ROTATION_270} for {@code -90}, {@link Surface#ROTATION_180} for {@code 180}
     */
    public static int toSurfaceRotation(int degrees) {
        switch (degrees) {
            case 0:
                return Surface.ROTATION_0;
            case 90:
                return Surface.ROTATION_90;
            case -90:
                return Surface.ROTATION_270;
            case 180:
                return Surface.ROTATION_180;
            default:
                throw new IllegalArgumentException(INVALID_ROTATION_MESSAGE);
        }
    }
}
