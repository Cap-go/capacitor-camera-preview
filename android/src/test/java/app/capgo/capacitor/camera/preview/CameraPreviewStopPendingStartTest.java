package app.capgo.capacitor.camera.preview;

import static org.mockito.ArgumentMatchers.any;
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
import org.junit.Test;
import org.junit.runner.RunWith;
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
}
