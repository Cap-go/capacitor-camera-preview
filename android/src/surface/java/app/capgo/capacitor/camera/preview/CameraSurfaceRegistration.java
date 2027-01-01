package app.capgo.capacitor.camera.preview;

import android.content.Context;
import androidx.lifecycle.LifecycleOwner;
import app.capgo.nativesurface.core.NativeSurfaceManager;
import app.capgo.nativesurface.core.NativeSurfaceProducerFactory;
import app.capgo.nativesurface.core.NativeSurfaceRegistry;
import app.capgo.nativesurface.plugin.CapacitorNativeSurfacePlugin;
import com.getcapacitor.Bridge;
import java.lang.ref.WeakReference;

final class CameraSurfaceRegistration {

    static void register(Context context, Bridge bridge) {
        // Apps turn this on with plugins.CameraPreview.nativeSurface; they never register NativeSurface themselves.
        // Same as CapacitorNativeSurfacePlugin.ensureRegistered (Native Surface 9.1.0+), written out so it also
        // compiles when an app still links an older 9.0.x Native Surface.
        if (bridge != null && bridge.getPlugin("NativeSurface") == null) {
            bridge.registerPlugin(CapacitorNativeSurfacePlugin.class);
        }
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
