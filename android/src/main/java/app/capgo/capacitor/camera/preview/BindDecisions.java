package app.capgo.capacitor.camera.preview;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Pure decisions for how CameraXView binds its use cases, kept free of CameraX types so they can be unit tested.
 */
final class BindDecisions {

    private BindDecisions() {}

    /** One way of binding the session: with or without the shared ViewPort, with the forced recorder ratio or the default one. */
    static final class BindAttempt {

        final boolean useViewPort;
        final boolean forceRecorderRatio;

        BindAttempt(boolean useViewPort, boolean forceRecorderRatio) {
            this.useViewPort = useViewPort;
            this.forceRecorderRatio = forceRecorderRatio;
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof BindAttempt)) return false;
            BindAttempt other = (BindAttempt) o;
            return useViewPort == other.useViewPort && forceRecorderRatio == other.forceRecorderRatio;
        }

        @Override
        public int hashCode() {
            return (useViewPort ? 2 : 0) + (forceRecorderRatio ? 1 : 0);
        }

        @Override
        public String toString() {
            return "BindAttempt{viewPort=" + useViewPort + ", forcedRecorder=" + forceRecorderRatio + "}";
        }
    }

    /**
     * Ordered bind attempts. The shared ViewPort crop is kept as long as possible: with a forced recorder ratio the order is
     * forced + ViewPort, unforced + ViewPort, forced without ViewPort, unforced without ViewPort. Without a forced ratio it is
     * ViewPort, then no ViewPort. When no ViewPort can be built yet only the no-ViewPort attempts remain.
     */
    static List<BindAttempt> bindAttempts(boolean viewPortAvailable, boolean recorderRatioForced) {
        List<BindAttempt> attempts = new ArrayList<>();
        if (viewPortAvailable) {
            attempts.add(new BindAttempt(true, recorderRatioForced));
            if (recorderRatioForced) attempts.add(new BindAttempt(true, false));
        }
        attempts.add(new BindAttempt(false, recorderRatioForced));
        if (recorderRatioForced) attempts.add(new BindAttempt(false, false));
        return Collections.unmodifiableList(attempts);
    }

    /** How the recorder must change before a bind attempt. */
    enum RecorderChange {
        KEEP,
        DROP_RATIO,
        RESTORE_RATIO
    }

    /**
     * What to do with the recorder before running {@code attempt}, given whether it is currently built with the forced ratio.
     * The unforced ViewPort attempt drops the ratio, so the following forced attempt without the ViewPort has to restore it,
     * otherwise the last two attempts both run with the unforced recorder.
     */
    static RecorderChange recorderChangeFor(BindAttempt attempt, boolean recorderCurrentlyForced) {
        if (attempt.forceRecorderRatio && !recorderCurrentlyForced) return RecorderChange.RESTORE_RATIO;
        if (!attempt.forceRecorderRatio && recorderCurrentlyForced) return RecorderChange.DROP_RATIO;
        return RecorderChange.KEEP;
    }

    /**
     * Whether bindCameraUseCases must create (and bind) the barcode ImageAnalysis. Without video mode it follows the session
     * flag. In video mode the analysis is only added on demand by startBarcodeScanner, so a rebind has to restore it for a
     * scanner that is currently running, otherwise the rebind silently drops it.
     */
    static boolean needsBarcodeAnalysis(
        boolean videoModeEnabled,
        boolean barcodeScannerEnabledInConfig,
        boolean scannerActive,
        boolean scannerReady
    ) {
        if (videoModeEnabled) {
            return scannerActive && scannerReady;
        }
        return barcodeScannerEnabledInConfig;
    }
}
