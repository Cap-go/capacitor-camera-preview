package app.capgo.capacitor.camera.preview;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import app.capgo.capacitor.camera.preview.BindDecisions.BindAttempt;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class BindDecisionsTest {

    @Test
    public void forcedRecorder_triesUnforcedWithViewPortBeforeDroppingTheViewPort() {
        List<BindAttempt> attempts = BindDecisions.bindAttempts(true, true);
        assertEquals(
            Arrays.asList(
                new BindAttempt(true, true),
                new BindAttempt(true, false),
                new BindAttempt(false, true),
                new BindAttempt(false, false)
            ),
            attempts
        );
    }

    @Test
    public void unforcedRecorder_triesViewPortThenNoViewPort() {
        assertEquals(Arrays.asList(new BindAttempt(true, false), new BindAttempt(false, false)), BindDecisions.bindAttempts(true, false));
    }

    @Test
    public void noViewPortYet_onlyTheNoViewPortAttemptsRemain() {
        assertEquals(Arrays.asList(new BindAttempt(false, true), new BindAttempt(false, false)), BindDecisions.bindAttempts(false, true));
        assertEquals(Arrays.asList(new BindAttempt(false, false)), BindDecisions.bindAttempts(false, false));
    }

    @Test
    public void firstAttemptAlwaysKeepsTheForcedRatioAndTheViewPort() {
        BindAttempt first = BindDecisions.bindAttempts(true, true).get(0);
        assertTrue(first.useViewPort);
        assertTrue(first.forceRecorderRatio);
    }

    @Test
    public void barcodeAnalysis_videoModeRestoresItOnlyForARunningScanner() {
        assertTrue(BindDecisions.needsBarcodeAnalysis(true, false, true, true));
        assertTrue(BindDecisions.needsBarcodeAnalysis(true, true, true, true));
        assertFalse(BindDecisions.needsBarcodeAnalysis(true, true, false, true));
        assertFalse(BindDecisions.needsBarcodeAnalysis(true, false, false, false));
        assertFalse(BindDecisions.needsBarcodeAnalysis(true, true, true, false));
    }

    @Test
    public void barcodeAnalysis_photoModeFollowsTheSessionFlag() {
        assertTrue(BindDecisions.needsBarcodeAnalysis(false, true, false, false));
        assertFalse(BindDecisions.needsBarcodeAnalysis(false, false, true, true));
    }

    @Test
    public void recorderChange_restoresForcedRatioBeforeTheForcedNoViewPortAttempt() {
        List<BindAttempt> attempts = BindDecisions.bindAttempts(true, true);
        boolean forced = true;
        for (int i = 0; i < attempts.size(); i++) {
            BindAttempt attempt = attempts.get(i);
            if (i > 0) {
                BindDecisions.RecorderChange change = BindDecisions.recorderChangeFor(attempt, forced);
                if (change == BindDecisions.RecorderChange.DROP_RATIO) forced = false;
                if (change == BindDecisions.RecorderChange.RESTORE_RATIO) forced = true;
            }
            assertEquals("recorder state for " + attempt, attempt.forceRecorderRatio, forced);
        }
        assertEquals(BindDecisions.RecorderChange.RESTORE_RATIO, BindDecisions.recorderChangeFor(new BindAttempt(false, true), false));
    }

    @Test
    public void recorderChange_keepsRecorderWhenStateAlreadyMatches() {
        assertEquals(BindDecisions.RecorderChange.KEEP, BindDecisions.recorderChangeFor(new BindAttempt(false, true), true));
        assertEquals(BindDecisions.RecorderChange.KEEP, BindDecisions.recorderChangeFor(new BindAttempt(false, false), false));
        assertEquals(BindDecisions.RecorderChange.DROP_RATIO, BindDecisions.recorderChangeFor(new BindAttempt(true, false), true));
    }
}
