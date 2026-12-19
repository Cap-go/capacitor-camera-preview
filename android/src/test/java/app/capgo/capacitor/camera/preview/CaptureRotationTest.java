package app.capgo.capacitor.camera.preview;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.view.Surface;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class CaptureRotationTest {

    @Test
    public void omittedRotationReturnsNull() throws Exception {
        assertNull(CaptureRotation.parseDegrees(new JSONObject()));
        assertNull(CaptureRotation.parseDegrees(new JSONObject("{\"rotation\":null}")));
    }

    @Test
    public void validRotationValues() throws Exception {
        assertEquals(Integer.valueOf(0), CaptureRotation.parseDegrees(new JSONObject("{\"rotation\":0}")));
        assertEquals(Integer.valueOf(90), CaptureRotation.parseDegrees(new JSONObject("{\"rotation\":90}")));
        assertEquals(Integer.valueOf(-90), CaptureRotation.parseDegrees(new JSONObject("{\"rotation\":-90}")));
        assertEquals(Integer.valueOf(180), CaptureRotation.parseDegrees(new JSONObject("{\"rotation\":180}")));
    }

    @Test
    public void invalidRotationUsesSentinel() throws Exception {
        assertTrue(CaptureRotation.isInvalidSentinel(CaptureRotation.parseDegrees(new JSONObject("{\"rotation\":45}"))));
        assertTrue(CaptureRotation.isInvalidSentinel(CaptureRotation.parseDegrees(new JSONObject("{\"rotation\":\"90\"}"))));
    }

    @Test
    public void mapsDegreesToSurfaceRotation() {
        assertEquals(Surface.ROTATION_0, CaptureRotation.toSurfaceRotation(0));
        assertEquals(Surface.ROTATION_90, CaptureRotation.toSurfaceRotation(90));
        assertEquals(Surface.ROTATION_270, CaptureRotation.toSurfaceRotation(-90));
        assertEquals(Surface.ROTATION_180, CaptureRotation.toSurfaceRotation(180));
    }

    @Test
    public void explicitRotationOverridesOrientationResolver() {
        assertEquals(
            Surface.ROTATION_270,
            CaptureOrientationResolver.resolveRotation("preview", Surface.ROTATION_0, Surface.ROTATION_90, -90)
        );
    }

    @Test
    public void invalidRotationIsDetectedBeforeCaptureWork() throws Exception {
        assertTrue(
            CaptureRotation.isInvalidSentinel(CaptureRotation.parseDegrees(new JSONObject("{\"rotation\":45,\"withExifLocation\":true}")))
        );
        assertTrue(
            CaptureRotation.isInvalidSentinel(CaptureRotation.parseDegrees(new JSONObject("{\"rotation\":45,\"videoCodec\":\"hvc1\"}")))
        );
    }

    @Test
    public void explicitRotationSkipsDeviceRotationSampling() {
        assertTrue(CaptureOrientationResolver.needsDeviceRotation(null));
        assertFalse(CaptureOrientationResolver.needsDeviceRotation(0));
        assertFalse(CaptureOrientationResolver.needsDeviceRotation(180));
    }

    @Test
    public void softwareCropUsesThePhotoCaptureRotation() {
        // 4000x3000 landscape photo, 300x400 portrait preview.
        int[] landscapeCapture = SoftwarePreviewCrop.cropRect(4000, 3000, 300, 400, Surface.ROTATION_90);
        assertArrayEquals(new int[] { 0, 0, 4000, 3000 }, landscapeCapture);

        int[] portraitCapture = SoftwarePreviewCrop.cropRect(4000, 3000, 300, 400, Surface.ROTATION_0);
        assertArrayEquals(new int[] { 875, 0, 2250, 3000 }, portraitCapture);
    }

    @Test
    public void softwareCropForMinusNinetyMatchesNinety() {
        assertArrayEquals(
            SoftwarePreviewCrop.cropRect(4000, 3000, 300, 400, Surface.ROTATION_90),
            SoftwarePreviewCrop.cropRect(4000, 3000, 300, 400, CaptureRotation.toSurfaceRotation(-90))
        );
    }

    @Test
    public void softwareCropTrimsHeightForTallImages() {
        int[] crop = SoftwarePreviewCrop.cropRect(3000, 4000, 300, 300, Surface.ROTATION_0);
        assertArrayEquals(new int[] { 0, 500, 3000, 3000 }, crop);
    }
}
