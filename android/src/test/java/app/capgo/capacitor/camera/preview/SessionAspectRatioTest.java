package app.capgo.capacitor.camera.preview;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.camera.core.AspectRatio;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class SessionAspectRatioTest {

    @Test
    public void recorderRatio_nullStaysUnsetEvenWhenExplicit() {
        assertNull(SessionAspectRatio.recorderRatio(null, true));
        assertNull(SessionAspectRatio.recorderRatio(null, false));
    }

    @Test
    public void recorderRatio_defaultedRatioStaysUnset() {
        // start() fills in "4:3" when the app passed no aspectRatio. That must not force the recorder,
        // so enableVideoMode apps that never chose a ratio keep their old recorder behavior.
        assertNull(SessionAspectRatio.recorderRatio("4:3", false));
        assertNull(SessionAspectRatio.recorderRatio("16:9", false));
        assertNull(SessionAspectRatio.recorderRatio("1:1", false));
    }

    @Test
    public void recorderRatio_explicitSixteenNine() {
        assertEquals(Integer.valueOf(AspectRatio.RATIO_16_9), SessionAspectRatio.recorderRatio("16:9", true));
    }

    @Test
    public void recorderRatio_explicitFourThreeAndUnknown() {
        assertEquals(Integer.valueOf(AspectRatio.RATIO_4_3), SessionAspectRatio.recorderRatio("4:3", true));
        assertEquals(Integer.valueOf(AspectRatio.RATIO_4_3), SessionAspectRatio.recorderRatio("1:1", true));
    }

    @Test
    public void unchangedRatio_firstExplicitRequestRebuildsTheRecorderInVideoMode() {
        // start({ enableVideoMode: true }) without aspectRatio holds the "4:3" default unforced.
        // setAspectRatio({ aspectRatio: "4:3" }) must then rebuild the recorder at 4:3.
        assertTrue(SessionAspectRatio.unchangedRatioNeedsRecorderRebuild(true, false));
    }

    @Test
    public void unchangedRatio_alreadyExplicitOrPhotoOnlyStaysANoOp() {
        assertFalse(SessionAspectRatio.unchangedRatioNeedsRecorderRebuild(true, true));
        assertFalse(SessionAspectRatio.unchangedRatioNeedsRecorderRebuild(false, false));
        assertFalse(SessionAspectRatio.unchangedRatioNeedsRecorderRebuild(false, true));
    }
}
