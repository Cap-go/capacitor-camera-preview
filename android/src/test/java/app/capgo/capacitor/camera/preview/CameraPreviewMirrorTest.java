package app.capgo.capacitor.camera.preview;

import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.webkit.WebView;
import android.widget.FrameLayout;
import androidx.appcompat.app.AppCompatActivity;
import app.capgo.capacitor.camera.preview.model.CameraSessionConfiguration;
import com.getcapacitor.Bridge;
import com.getcapacitor.JSObject;
import com.getcapacitor.PermissionState;
import com.getcapacitor.PluginCall;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28)
public class CameraPreviewMirrorTest {

    @Test
    public void mirroredStartPassesSameMirrorToInheritedAndExplicitRecordings() {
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

        // Exercise both bridge methods and intercept only the handoff to CameraX.
        try (var views = mockConstruction(CameraXView.class)) {
            JSObject options = new JSObject()
                .put("position", "front")
                .put("toBack", false)
                .put("enableVideoMode", true)
                .put("mirrorFrontCamera", true);
            plugin.start(new PluginCall(null, "CameraPreview", "1", "start", options));
            CameraXView view = views.constructed().get(0);
            var session = ArgumentCaptor.forClass(CameraSessionConfiguration.class);
            verify(view).startSession(session.capture());
            assertTrue(session.getValue().isMirrorFrontCamera());

            when(view.isRunning()).thenReturn(true);
            plugin.startRecordVideo(new PluginCall(null, "CameraPreview", "2", "startRecordVideo", new JSObject()));
            plugin.startRecordVideo(
                new PluginCall(null, "CameraPreview", "3", "startRecordVideo", new JSObject().put("mirrorFrontCamera", true))
            );
            verify(view, times(2)).startRecordVideo(isNull(), isNull(), isNull(), eq(true), any(), any());
        }
    }
}
