package app.capgo.capacitor.camera.preview.model;

/**
 * Configuration for a camera session.
 */
public class CameraSessionConfiguration {

    private final String deviceId;
    private final String position;
    private final int x;
    private final int y;
    private final int width;
    private final int height;
    private final int paddingBottom;
    private final boolean toBack;
    private final boolean storeToFile;
    private final boolean enableOpacity;
    private final boolean disableExifHeaderStripping;
    private final boolean disableAudio;
    private final float zoomFactor;
    private final String aspectRatio;
    private final String aspectMode;
    private final String gridMode;
    private final boolean disableFocusIndicator;
    private final boolean enableVideoMode;
    private float targetZoom = 1.0f;
    private boolean isCentered = false;
    private String videoQuality;
    private String videoCodec = "avc1";
    private Integer videoBitrate;
    private String videoStabilizationMode = "off";
    private boolean enablePhysicalDeviceSelection = false;
    private boolean barcodeScannerEnabled = false;
    private boolean mirrorFrontCamera = false;
    private Integer captureResolutionWidth;
    private Integer captureResolutionHeight;
    private boolean recorderAspectRatioExplicit = false;

    public CameraSessionConfiguration(
        String deviceId,
        String position,
        int x,
        int y,
        int width,
        int height,
        int paddingBottom,
        boolean toBack,
        boolean storeToFile,
        boolean enableOpacity,
        boolean disableExifHeaderStripping,
        boolean disableAudio,
        float zoomFactor,
        String aspectRatio,
        String aspectMode,
        String gridMode,
        boolean disableFocusIndicator,
        boolean enableVideoMode,
        String videoQuality
    ) {
        this.deviceId = deviceId;
        this.position = position;
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.paddingBottom = paddingBottom;
        this.toBack = toBack;
        this.storeToFile = storeToFile;
        this.enableOpacity = enableOpacity;
        this.disableExifHeaderStripping = disableExifHeaderStripping;
        this.disableAudio = disableAudio;
        this.zoomFactor = zoomFactor;
        this.aspectRatio = aspectRatio;
        this.aspectMode = aspectMode != null ? aspectMode : "contain";
        this.gridMode = gridMode != null ? gridMode : "none";
        this.disableFocusIndicator = disableFocusIndicator;
        this.enableVideoMode = enableVideoMode;
        this.videoQuality = videoQuality != null ? videoQuality : "high";
    }

    public void setTargetZoom(float zoom) {
        this.targetZoom = zoom;
    }

    public float getTargetZoom() {
        return this.targetZoom;
    }

    public String getDeviceId() {
        return deviceId;
    }

    public String getPosition() {
        return position;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public int getPaddingBottom() {
        return paddingBottom;
    }

    public boolean isToBack() {
        return toBack;
    }

    public boolean isStoreToFile() {
        return storeToFile;
    }

    public boolean isEnableOpacity() {
        return enableOpacity;
    }

    public boolean isDisableExifHeaderStripping() {
        return disableExifHeaderStripping;
    }

    public boolean isDisableAudio() {
        return disableAudio;
    }

    public float getZoomFactor() {
        return zoomFactor;
    }

    public String getAspectRatio() {
        return aspectRatio;
    }

    public String getAspectMode() {
        return aspectMode;
    }

    public String getGridMode() {
        return gridMode;
    }

    public String getVideoQuality() {
        return videoQuality;
    }

    public void setVideoQuality(String quality) {
        this.videoQuality = quality != null ? quality : "high";
    }

    public String getVideoCodec() {
        return videoCodec;
    }

    public void setVideoCodec(String codec) {
        this.videoCodec = codec != null ? codec : "avc1";
    }

    public Integer getVideoBitrate() {
        return videoBitrate;
    }

    public void setVideoBitrate(Integer videoBitrate) {
        this.videoBitrate = videoBitrate != null && videoBitrate > 0 ? videoBitrate : null;
    }

    public String getVideoStabilizationMode() {
        return videoStabilizationMode;
    }

    public void setVideoStabilizationMode(String mode) {
        this.videoStabilizationMode = mode != null ? mode : "off";
    }

    public boolean isMirrorFrontCamera() {
        return mirrorFrontCamera;
    }

    public void setMirrorFrontCamera(boolean mirrorFrontCamera) {
        this.mirrorFrontCamera = mirrorFrontCamera;
    }

    public boolean isPhysicalDeviceSelectionEnabled() {
        return enablePhysicalDeviceSelection;
    }

    public boolean getEnablePhysicalDeviceSelection() {
        return enablePhysicalDeviceSelection;
    }

    public void setEnablePhysicalDeviceSelection(boolean enablePhysicalDeviceSelection) {
        this.enablePhysicalDeviceSelection = enablePhysicalDeviceSelection;
    }

    public boolean isBarcodeScannerEnabled() {
        return barcodeScannerEnabled;
    }

    public void setBarcodeScannerEnabled(boolean barcodeScannerEnabled) {
        this.barcodeScannerEnabled = barcodeScannerEnabled;
    }

    public boolean hasCaptureResolution() {
        return (
            captureResolutionWidth != null && captureResolutionHeight != null && captureResolutionWidth > 0 && captureResolutionHeight > 0
        );
    }

    public Integer getCaptureResolutionWidth() {
        return captureResolutionWidth;
    }

    public Integer getCaptureResolutionHeight() {
        return captureResolutionHeight;
    }

    public void setCaptureResolution(Integer width, Integer height) {
        this.captureResolutionWidth = width;
        this.captureResolutionHeight = height;
    }

    /**
     * Copies the settings that are not constructor arguments (they are set after construction)
     * from {@code source}, so a configuration rebuilt for a new layout or aspect ratio keeps them.
     */
    public void copyMutableStateFrom(CameraSessionConfiguration source) {
        if (source == null) {
            return;
        }
        setCentered(source.isCentered());
        setTargetZoom(source.getTargetZoom());
        setEnablePhysicalDeviceSelection(source.isPhysicalDeviceSelectionEnabled());
        setBarcodeScannerEnabled(source.isBarcodeScannerEnabled());
        copyCaptureResolutionFrom(source);
        setVideoCodec(source.getVideoCodec());
        setVideoBitrate(source.getVideoBitrate());
        setVideoStabilizationMode(source.getVideoStabilizationMode());
        setMirrorFrontCamera(source.isMirrorFrontCamera());
        setRecorderAspectRatioExplicit(source.isRecorderAspectRatioExplicit());
    }

    /**
     * True only when the app itself asked for an aspect ratio (start() with aspectRatio, or
     * setAspectRatio). The "4:3" start() default does not count, so apps that never chose a ratio
     * keep the recorder's own default.
     */
    public boolean isRecorderAspectRatioExplicit() {
        return recorderAspectRatioExplicit;
    }

    public void setRecorderAspectRatioExplicit(boolean recorderAspectRatioExplicit) {
        this.recorderAspectRatioExplicit = recorderAspectRatioExplicit;
    }

    public void copyCaptureResolutionFrom(CameraSessionConfiguration source) {
        if (source == null) {
            this.captureResolutionWidth = null;
            this.captureResolutionHeight = null;
            return;
        }
        this.captureResolutionWidth = source.captureResolutionWidth;
        this.captureResolutionHeight = source.captureResolutionHeight;
    }

    // Additional getters with "get" prefix for compatibility
    public boolean getToBack() {
        return toBack;
    }

    public boolean getStoreToFile() {
        return storeToFile;
    }

    public boolean getEnableOpacity() {
        return enableOpacity;
    }

    public boolean getDisableExifHeaderStripping() {
        return disableExifHeaderStripping;
    }

    public boolean getDisableAudio() {
        return disableAudio;
    }

    public boolean isCentered() {
        return isCentered;
    }

    public void setCentered(boolean centered) {
        isCentered = centered;
    }

    public boolean getDisableFocusIndicator() {
        return disableFocusIndicator;
    }

    public boolean isVideoModeEnabled() {
        return enableVideoMode;
    }

    public boolean getEnableVideoMode() {
        return enableVideoMode;
    }
}
