package app.capgo.capacitor.camera.preview;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.notNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.webkit.WebView;
import android.widget.FrameLayout;
import androidx.appcompat.app.AppCompatActivity;
import com.getcapacitor.Bridge;
import com.getcapacitor.JSObject;
import com.getcapacitor.MessageHandler;
import com.getcapacitor.PermissionState;
import com.getcapacitor.PluginCall;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class CameraPreviewStopPendingStartTest {

    @Test
    public void stopBeforeInitialBindRejectsPendingStartOnceAndSparesReplacementStart() {
        AppCompatActivity activity = Robolectric.buildActivity(AppCompatActivity.class).get();
        WebView webView = new WebView(activity);
        new FrameLayout(activity).addView(webView);
        Bridge bridge = mock(Bridge.class);
        when(bridge.getActivity()).thenReturn(activity);
        when(bridge.getContext()).thenReturn(activity);
        when(bridge.getWebView()).thenReturn(webView);
        CameraPreview plugin = new CameraPreview() {
            @Override
            public PermissionState getPermissionState(String alias) {
                return PermissionState.GRANTED;
            }
        };
        plugin.setBridge(bridge);

        MessageHandler handler = mock(MessageHandler.class);
        JSObject options = new JSObject().put("position", "front").put("toBack", false).put("enableVideoMode", true);

        // CameraXView is mocked, so the initial bind never reports onCameraStarted: start stays pending,
        // like a stop that lands before the queued bind runs.
        try (var ignored = mockConstruction(CameraXView.class)) {
            PluginCall firstStart = new PluginCall(handler, "CameraPreview", "start-1", "start", options);
            when(bridge.getSavedCall("start-1")).thenReturn(firstStart);
            plugin.start(firstStart);

            PluginCall stopCall = new PluginCall(handler, "CameraPreview", "stop-1", "stop", new JSObject());
            plugin.stop(stopCall);

            // Pending start is rejected and released exactly once; stop itself resolves.
            verify(handler, times(1)).sendResponseMessage(eq(firstStart), isNull(), notNull());
            verify(bridge, times(1)).releaseCall(firstStart);
            verify(handler, times(1)).sendResponseMessage(eq(stopCall), any(), isNull());

            // A replacement start must not be rejected by the earlier teardown or a second stop-less path.
            PluginCall secondStart = new PluginCall(handler, "CameraPreview", "start-2", "start", options);
            when(bridge.getSavedCall("start-2")).thenReturn(secondStart);
            plugin.start(secondStart);
            verify(handler, never()).sendResponseMessage(eq(secondStart), any(), any());

            // The first start is never settled a second time.
            verify(handler, times(1)).sendResponseMessage(eq(firstStart), any(), any());
        }
    }

    private static CameraPreview newPlugin(Bridge bridge) {
        AppCompatActivity activity = Robolectric.buildActivity(AppCompatActivity.class).get();
        WebView webView = new WebView(activity);
        new FrameLayout(activity).addView(webView);
        when(bridge.getActivity()).thenReturn(activity);
        when(bridge.getContext()).thenReturn(activity);
        when(bridge.getWebView()).thenReturn(webView);
        CameraPreview plugin = new CameraPreview() {
            @Override
            public PermissionState getPermissionState(String alias) {
                return PermissionState.GRANTED;
            }
        };
        plugin.setBridge(bridge);
        return plugin;
    }

    @Test
    @SuppressWarnings("unchecked")
    public void lateBarcodeCallbacksAfterStopDoNotSettleTwiceOrClobberReplacementStart() {
        Bridge bridge = mock(Bridge.class);
        CameraPreview plugin = newPlugin(bridge);
        MessageHandler handler = mock(MessageHandler.class);
        JSObject options = new JSObject().put("position", "front").put("toBack", false).put("barcodeScanner", true);

        try (var views = mockConstruction(CameraXView.class)) {
            PluginCall firstStart = new PluginCall(handler, "CameraPreview", "start-1", "start", options);
            when(bridge.getSavedCall("start-1")).thenReturn(firstStart);
            plugin.start(firstStart);
            CameraXView firstView = views.constructed().get(0);

            // Preview is ready; barcode startup is queued and has not reported back yet.
            plugin.onCameraStarted(640, 480, 0, 0);
            var barcodeCallback = ArgumentCaptor.forClass(CameraXView.BarcodeScannerStartCallback.class);
            verify(firstView).startBarcodeScanner(any(List.class), anyInt(), barcodeCallback.capture());

            plugin.stop(new PluginCall(handler, "CameraPreview", "stop-1", "stop", new JSObject()));
            verify(handler, times(1)).sendResponseMessage(eq(firstStart), isNull(), notNull());

            // Replacement start before the stale barcode callbacks arrive.
            PluginCall secondStart = new PluginCall(
                handler,
                "CameraPreview",
                "start-2",
                "start",
                new JSObject().put("position", "front").put("toBack", false)
            );
            when(bridge.getSavedCall("start-2")).thenReturn(secondStart);
            plugin.start(secondStart);

            barcodeCallback.getValue().onError("late barcode failure");
            barcodeCallback.getValue().onStarted();

            // The canceled start is settled exactly once and the replacement is untouched.
            verify(handler, times(1)).sendResponseMessage(eq(firstStart), any(), any());
            verify(handler, never()).sendResponseMessage(eq(secondStart), any(), any());

            // The replacement start still resolves when its camera reports ready.
            plugin.onCameraStarted(640, 480, 0, 0);
            verify(handler, times(1)).sendResponseMessage(eq(secondStart), notNull(), isNull());
            verify(bridge, times(1)).releaseCall(secondStart);
        }
    }

    @Test
    public void forcedRestartRejectsReplacedPendingStartOnce() {
        Bridge bridge = mock(Bridge.class);
        CameraPreview plugin = newPlugin(bridge);
        MessageHandler handler = mock(MessageHandler.class);

        try (var views = mockConstruction(CameraXView.class)) {
            PluginCall firstStart = new PluginCall(handler, "CameraPreview", "start-1", "start", new JSObject().put("toBack", false));
            when(bridge.getSavedCall("start-1")).thenReturn(firstStart);
            plugin.start(firstStart);

            PluginCall forcedStart = new PluginCall(
                handler,
                "CameraPreview",
                "start-2",
                "start",
                new JSObject().put("toBack", false).put("force", true)
            );
            when(bridge.getSavedCall("start-2")).thenReturn(forcedStart);
            plugin.start(forcedStart);

            verify(views.constructed().get(0)).stopSession();
            verify(handler, times(1)).sendResponseMessage(eq(firstStart), isNull(), notNull());
            verify(handler, never()).sendResponseMessage(eq(forcedStart), any(), any());

            plugin.onCameraStarted(640, 480, 0, 0);
            verify(handler, times(1)).sendResponseMessage(eq(forcedStart), notNull(), isNull());
            verify(handler, times(1)).sendResponseMessage(eq(firstStart), any(), any());
        }
    }

    @Test
    public void stopRejectsStartQueuedBehindDeferredStopInsteadOfReplayingIt() {
        Bridge bridge = mock(Bridge.class);
        CameraPreview plugin = newPlugin(bridge);
        MessageHandler handler = mock(MessageHandler.class);

        try (var views = mockConstruction(CameraXView.class)) {
            PluginCall firstStart = new PluginCall(handler, "CameraPreview", "start-1", "start", new JSObject().put("toBack", false));
            when(bridge.getSavedCall("start-1")).thenReturn(firstStart);
            plugin.start(firstStart);
            CameraXView oldView = views.constructed().get(0);
            // A capture keeps teardown deferred, so stop() keeps the reference and later starts queue.
            when(oldView.isStopDeferred()).thenReturn(true);
            when(oldView.isStopping()).thenReturn(true);

            plugin.stop(new PluginCall(handler, "CameraPreview", "stop-1", "stop", new JSObject()));

            PluginCall queuedStart = new PluginCall(handler, "CameraPreview", "start-2", "start", new JSObject().put("toBack", false));
            plugin.start(queuedStart);
            verify(handler, never()).sendResponseMessage(eq(queuedStart), any(), any());

            plugin.stop(new PluginCall(handler, "CameraPreview", "stop-2", "stop", new JSObject().put("force", true)));
            verify(handler, times(1)).sendResponseMessage(eq(queuedStart), isNull(), notNull());

            // Old view finishes tearing down: nothing is replayed and no new camera view is created.
            plugin.onCameraStopped(oldView);
            org.junit.Assert.assertEquals(1, views.constructed().size());
            verify(handler, times(1)).sendResponseMessage(eq(queuedStart), any(), any());
        }
    }
}
