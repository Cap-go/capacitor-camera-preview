package app.capgo.capacitor.camera.preview;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import androidx.camera.core.AspectRatio;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class SessionAspectRatioTest {

    @Test
    public void cameraXRatio_nullStaysUnset() {
        assertNull(SessionAspectRatio.cameraXRatio(null));
    }

    @Test
    public void cameraXRatio_sixteenNine() {
        assertEquals(Integer.valueOf(AspectRatio.RATIO_16_9), SessionAspectRatio.cameraXRatio("16:9"));
    }

    @Test
    public void cameraXRatio_fourThreeAndUnknown() {
        assertEquals(Integer.valueOf(AspectRatio.RATIO_4_3), SessionAspectRatio.cameraXRatio("4:3"));
        assertEquals(Integer.valueOf(AspectRatio.RATIO_4_3), SessionAspectRatio.cameraXRatio("1:1"));
    }
}
