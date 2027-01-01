package app.capgo.capacitor.camera.preview;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class VideoRecordingOptionsTest {

    @Test
    public void parseVideoBitrate_omittedOrNull() throws Exception {
        assertNull(VideoRecordingOptions.parseVideoBitrate(null));
        assertNull(VideoRecordingOptions.parseVideoBitrate(new JSONObject()));
        assertNull(VideoRecordingOptions.parseVideoBitrate(new JSONObject("{\"videoBitrate\":null}")));
    }

    @Test
    public void parseVideoBitrate_positiveInteger() throws Exception {
        assertEquals(Integer.valueOf(2_500_000), VideoRecordingOptions.parseVideoBitrate(new JSONObject("{\"videoBitrate\":2500000}")));
        assertEquals(Integer.valueOf(900_000), VideoRecordingOptions.parseVideoBitrate(new JSONObject("{\"videoBitrate\":\"900000\"}")));
    }

    @Test
    public void parseVideoBitrate_invalidValuesIgnored() throws Exception {
        assertNull(VideoRecordingOptions.parseVideoBitrate(new JSONObject("{\"videoBitrate\":0}")));
        assertNull(VideoRecordingOptions.parseVideoBitrate(new JSONObject("{\"videoBitrate\":-1}")));
        assertNull(VideoRecordingOptions.parseVideoBitrate(new JSONObject("{\"videoBitrate\":\"bad\"}")));
        assertNull(VideoRecordingOptions.parseVideoBitrate(new JSONObject("{\"videoBitrate\":9223372036854775808}")));
        assertNull(VideoRecordingOptions.parseVideoBitrate(new JSONObject("{\"videoBitrate\":1000000.5}")));
        assertNull(VideoRecordingOptions.parseVideoBitrate(new JSONObject("{\"videoBitrate\":0.4}")));
    }

    @Test
    public void resolveRecordingVideoBitrate_restoresPreviewAfterPerCallOverride() throws Exception {
        Integer previewBitrate = 1_000_000;
        assertEquals(
            Integer.valueOf(5_000_000),
            VideoRecordingOptions.resolveRecordingVideoBitrate(previewBitrate, new JSONObject("{\"videoBitrate\":5000000}"))
        );
        assertEquals(previewBitrate, VideoRecordingOptions.resolveRecordingVideoBitrate(previewBitrate, new JSONObject()));
        assertEquals(
            previewBitrate,
            VideoRecordingOptions.resolveRecordingVideoBitrate(previewBitrate, new JSONObject("{\"videoBitrate\":null}"))
        );
    }

    @Test
    public void resolveRecordingVideoBitrate_invalidPerCallValueRestoresPreview() throws Exception {
        Integer previewBitrate = 1_000_000;
        assertEquals(
            previewBitrate,
            VideoRecordingOptions.resolveRecordingVideoBitrate(previewBitrate, new JSONObject("{\"videoBitrate\":0}"))
        );
        assertEquals(
            previewBitrate,
            VideoRecordingOptions.resolveRecordingVideoBitrate(previewBitrate, new JSONObject("{\"videoBitrate\":\"bad\"}"))
        );
    }

    @Test
    public void parseMirrorFrontCamera_startOptions() throws Exception {
        assertFalse(VideoRecordingOptions.parseMirrorFrontCamera(null, false));
        assertFalse(VideoRecordingOptions.parseMirrorFrontCamera(new JSONObject(), false));
        assertTrue(VideoRecordingOptions.parseMirrorFrontCamera(new JSONObject("{\"mirrorFrontCamera\":true}"), false));
        assertFalse(VideoRecordingOptions.parseMirrorFrontCamera(new JSONObject("{\"mirrorFrontCamera\":false}"), true));
        assertTrue(VideoRecordingOptions.parseMirrorFrontCamera(new JSONObject("{\"mirrorFrontCamera\":null}"), true));
    }

    @Test
    public void resolveMirrorFrontCamera_usesStartDefaultWhenOmittedOnRecord() throws Exception {
        assertTrue(VideoRecordingOptions.resolveMirrorFrontCamera(true, new JSONObject()));
        assertFalse(VideoRecordingOptions.resolveMirrorFrontCamera(false, null));
        assertFalse(VideoRecordingOptions.resolveMirrorFrontCamera(true, new JSONObject("{\"mirrorFrontCamera\":false}")));
        assertTrue(VideoRecordingOptions.resolveMirrorFrontCamera(false, new JSONObject("{\"mirrorFrontCamera\":true}")));
    }

    @Test
    public void resolveMirrorFrontCamera_restoresStartDefaultAfterPerCallOverride() throws Exception {
        boolean startDefault = false;
        assertTrue(VideoRecordingOptions.resolveMirrorFrontCamera(startDefault, new JSONObject("{\"mirrorFrontCamera\":true}")));
        assertFalse(VideoRecordingOptions.resolveMirrorFrontCamera(startDefault, new JSONObject()));
    }
}
