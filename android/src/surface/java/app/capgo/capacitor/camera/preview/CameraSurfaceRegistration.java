package app.capgo.capacitor.camera.preview;

import android.content.Context;
import app.capgo.nativesurface.core.NativeSurfaceManager;
import app.capgo.nativesurface.core.NativeSurfaceProducerFactory;
import app.capgo.nativesurface.core.NativeSurfaceRegistry;

final class CameraSurfaceRegistration {

    static void register(Context context) {
        Context appContext = context != null ? context.getApplicationContext() : null;
        if (appContext != null) {
            NativeSurfaceManager.setApplicationContext(appContext);
        }
        NativeSurfaceRegistry.registerProducer(
            "camera-preview",
            (NativeSurfaceProducerFactory) () -> new CameraPreviewSurfaceProducer(appContext)
        );
    }
}
