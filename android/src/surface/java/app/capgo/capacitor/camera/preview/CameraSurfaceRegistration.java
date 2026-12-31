package app.capgo.capacitor.camera.preview;

import android.content.Context;
import androidx.lifecycle.LifecycleOwner;
import app.capgo.nativesurface.core.NativeSurfaceManager;
import app.capgo.nativesurface.core.NativeSurfaceProducerFactory;
import app.capgo.nativesurface.core.NativeSurfaceRegistry;
import java.lang.ref.WeakReference;

final class CameraSurfaceRegistration {

    static void register(Context context) {
        Context appContext = context != null ? context.getApplicationContext() : null;
        if (appContext != null) {
            NativeSurfaceManager.setApplicationContext(appContext);
        }
        // The global factory must not retain an Activity after recreation.
        WeakReference<LifecycleOwner> host = new WeakReference<>(context instanceof LifecycleOwner ? (LifecycleOwner) context : null);
        NativeSurfaceRegistry.registerProducer(
            "camera-preview",
            (NativeSurfaceProducerFactory) () -> new CameraPreviewSurfaceProducer(appContext, host)
        );
    }
}
