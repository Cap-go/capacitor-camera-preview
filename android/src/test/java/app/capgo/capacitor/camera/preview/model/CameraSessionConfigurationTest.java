package app.capgo.capacitor.camera.preview.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class CameraSessionConfigurationTest {

    private static CameraSessionConfiguration config(int x, int y, String aspectRatio) {
        return new CameraSessionConfiguration(
            "device",
            "front",
            x,
            y,
            1080,
            1440,
            0,
            true,
            false,
            false,
            false,
            true,
            1.0f,
            aspectRatio,
            "contain",
            "none",
            false,
            true,
            "high"
        );
    }

    @Test
    public void aRebuiltConfigurationKeepsTheVideoSettings() {
        // A fold or window resize rebuilds the configuration for the new layout
        // (forceAspectRatioRecalculation): stabilization and mirroring must survive it.
        CameraSessionConfiguration before = config(0, 0, "4:3");
        before.setVideoStabilizationMode("standard");
        before.setMirrorFrontCamera(true);
        before.setVideoCodec("hevc");
        before.setVideoBitrate(8_000_000);
        before.setTargetZoom(2.0f);
        before.setCentered(true);
        before.setEnablePhysicalDeviceSelection(true);
        before.setBarcodeScannerEnabled(true);

        CameraSessionConfiguration after = config(-1, -1, "16:9");
        after.copyMutableStateFrom(before);

        assertEquals("standard", after.getVideoStabilizationMode());
        assertTrue(after.isMirrorFrontCamera());
        assertEquals("hevc", after.getVideoCodec());
        assertEquals(Integer.valueOf(8_000_000), after.getVideoBitrate());
        assertEquals(2.0f, after.getTargetZoom(), 0f);
        assertTrue(after.isCentered());
        assertTrue(after.isPhysicalDeviceSelectionEnabled());
        assertTrue(after.isBarcodeScannerEnabled());
        // Constructor settings come from the new configuration.
        assertEquals("16:9", after.getAspectRatio());
        assertEquals(-1, after.getY());
    }

    @Test
    public void copyingFromNothingKeepsTheDefaults() {
        CameraSessionConfiguration after = config(-1, -1, "4:3");
        after.copyMutableStateFrom(null);
        assertEquals("off", after.getVideoStabilizationMode());
        assertFalse(after.isMirrorFrontCamera());
    }

    @Test
    public void recorderAspectRatioIsNotExplicitUntilTheAppSetsIt() {
        assertFalse(config(0, 0, "4:3").isRecorderAspectRatioExplicit());
    }

    @Test
    public void aRebuiltConfigurationKeepsTheExplicitRecorderAspectRatioFlag() {
        CameraSessionConfiguration explicit = config(0, 0, "4:3");
        explicit.setRecorderAspectRatioExplicit(true);
        CameraSessionConfiguration rebuilt = config(-1, -1, "16:9");
        rebuilt.copyMutableStateFrom(explicit);
        assertTrue(rebuilt.isRecorderAspectRatioExplicit());

        CameraSessionConfiguration defaulted = config(0, 0, "4:3");
        CameraSessionConfiguration rebuiltDefault = config(-1, -1, "16:9");
        rebuiltDefault.setRecorderAspectRatioExplicit(true);
        rebuiltDefault.copyMutableStateFrom(defaulted);
        assertFalse(rebuiltDefault.isRecorderAspectRatioExplicit());
    }
}
