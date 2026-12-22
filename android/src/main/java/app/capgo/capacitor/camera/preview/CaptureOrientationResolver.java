package app.capgo.capacitor.camera.preview;

/**
 * Chooses whether still capture uses on-screen preview rotation or physical device rotation.
 */
public final class CaptureOrientationResolver {

    public static final String ORIENTATION_PREVIEW = "preview";
    public static final String ORIENTATION_DEVICE = "device";

    private CaptureOrientationResolver() {}

    /**
     * @param orientationMode {@link #ORIENTATION_PREVIEW}, {@link #ORIENTATION_DEVICE}, or null/empty for device.
     * @param displayRotation rotation matching the preview (typically {@link android.view.Display#getRotation()}).
     * @param deviceRotation rotation from the accelerometer / physical resolver.
     */
    public static int resolveRotation(String orientationMode, int displayRotation, int deviceRotation) {
        return resolveRotation(orientationMode, displayRotation, deviceRotation, null);
    }

    /**
     * @param rotationDegrees when non-null, maps to {@link android.view.Surface} rotation and ignores {@code orientationMode}.
     */
    public static int resolveRotation(String orientationMode, int displayRotation, int deviceRotation, Integer rotationDegrees) {
        if (rotationDegrees != null) {
            return CaptureRotation.toSurfaceRotation(rotationDegrees);
        }
        if (ORIENTATION_PREVIEW.equals(orientationMode)) {
            return displayRotation;
        }
        return deviceRotation;
    }

    /**
     * @return {@code false} when an explicit rotation is given, so callers can skip sampling the accelerometer.
     */
    public static boolean needsDeviceRotation(Integer rotationDegrees) {
        return rotationDegrees == null;
    }

    public static boolean usesDeviceOrientation(String orientationMode) {
        return !ORIENTATION_PREVIEW.equals(orientationMode);
    }
}
