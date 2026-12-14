package app.capgo.capacitor.camera.preview;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RecordingStartGuardsTest {

    @Test
    public void mirrorSessionMatches_rejectsStaleRecordingRequest() {
        assertTrue(RecordingStartGuards.mirrorSessionMatches(true, true));
        assertFalse(RecordingStartGuards.mirrorSessionMatches(false, true));
    }

    @Test
    public void frameRateMatches_rejectsStaleRecordingRequest() {
        assertTrue(RecordingStartGuards.frameRateMatches(30, 30));
        assertFalse(RecordingStartGuards.frameRateMatches(60, 30));
        assertFalse(RecordingStartGuards.frameRateMatches(null, 30));
    }
}
