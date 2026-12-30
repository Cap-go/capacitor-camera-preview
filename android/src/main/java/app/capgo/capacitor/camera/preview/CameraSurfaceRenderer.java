package app.capgo.capacitor.camera.preview;

import static android.opengl.EGL14.*;
import static android.opengl.GLES30.*;

import android.graphics.Rect;
import android.graphics.SurfaceTexture;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLExt;
import android.opengl.EGLSurface;
import android.opengl.GLES11Ext;
import android.opengl.Matrix;
import android.os.Handler;
import android.os.HandlerThread;
import android.util.Log;
import android.util.Size;
import android.view.Surface;
import androidx.camera.core.SurfaceRequest;
import java.util.function.Consumer;

/** Owns the encoder EGL window on a dedicated thread. CameraX only ever owns the texture input. */
final class CameraSurfaceRenderer {

    private static final String VERTEX =
        "#version 300 es\nuniform mat4 transform; out vec2 uv; void main() {" +
        "vec2 p = vec2(gl_VertexID & 1, gl_VertexID >> 1);" +
        "gl_Position = vec4(p * 2.0 - 1.0, 0.0, 1.0); uv = (transform * vec4(p, 0.0, 1.0)).xy; }";
    private static final String FRAGMENT =
        "#version 300 es\n#extension GL_OES_EGL_image_external_essl3 : require\n" +
        "precision mediump float; uniform samplerExternalOES imageTexture; in vec2 uv; out vec4 color;" +
        "void main() { color = texture(imageTexture, uv); }";

    private final HandlerThread thread = new HandlerThread("CameraPreview-GL");
    private final Handler handler;
    private EGLDisplay display = EGL_NO_DISPLAY;
    private EGLContext context = EGL_NO_CONTEXT;
    private EGLSurface window = EGL_NO_SURFACE;
    private final float[] textureMatrix = new float[16];
    private final float[] combined = new float[16];
    private float[] correction;
    private volatile float[] metering;
    private int transformLocation;
    private volatile boolean closed;

    CameraSurfaceRenderer(
        SurfaceRequest request,
        Surface encoder,
        int width,
        int height,
        int sensorRotation,
        boolean front,
        Runnable submitted,
        Consumer<CameraSurfaceRenderer> onFailure
    ) {
        thread.start();
        handler = new Handler(thread.getLooper());
        handler.post(() -> {
            SurfaceTexture pendingTexture = null;
            Surface pendingInput = null;
            try {
                initialize(encoder, width, height);
                Size size = request.getResolution();
                pendingTexture = new SurfaceTexture(createTexture());
                SurfaceTexture texture = pendingTexture;
                texture.setDefaultBufferSize(size.getWidth(), size.getHeight());
                pendingInput = new Surface(texture);
                Surface input = pendingInput;
                request.setTransformationInfoListener(handler::post, (info) -> configure(size, info, width, height, sensorRotation, front));
                texture.setOnFrameAvailableListener((frame) -> {
                    if (closed) return;
                    try {
                        frame.updateTexImage();
                        if (correction == null) return;
                        frame.getTransformMatrix(textureMatrix);
                        Matrix.multiplyMM(combined, 0, textureMatrix, 0, correction, 0);
                        glUniformMatrix4fv(transformLocation, 1, false, combined, 0);
                        glDrawArrays(GL_TRIANGLE_STRIP, 0, 4);
                        EGLExt.eglPresentationTimeANDROID(display, window, frame.getTimestamp());
                        if (eglSwapBuffers(display, window)) submitted.run();
                    } catch (RuntimeException error) {
                        Log.e("CameraPreview-GL", "Camera frame failed", error);
                        texture.setOnFrameAvailableListener(null);
                    }
                }, handler);
                request.provideSurface(input, Runnable::run, (result) -> {
                    input.release();
                    texture.release();
                });
            } catch (RuntimeException error) {
                Log.e("CameraPreview-GL", "Could not initialize encoder renderer", error);
                if (pendingInput != null) pendingInput.release();
                if (pendingTexture != null) pendingTexture.release();
                request.willNotProvideSurface();
                closed = true;
                releaseOnRenderThread();
                onFailure.accept(this);
            }
        });
    }

    private void configure(Size size, SurfaceRequest.TransformationInfo info, int width, int height, int sensorRotation, boolean front) {
        // Remove the HAL rotation/mirror already embedded in getTransformMatrix, preserving its sampling inset.
        float[] hal = new float[16];
        Matrix.setIdentityM(hal, 0);
        Matrix.translateM(hal, 0, 0.5f, 0.5f, 0);
        Matrix.scaleM(hal, 0, 1, -1, 1);
        if (info.hasCameraTransform()) {
            Matrix.rotateM(hal, 0, sensorRotation, 0, 0, 1);
            if (front) Matrix.scaleM(hal, 0, -1, 1, 1);
        }
        Matrix.translateM(hal, 0, -0.5f, -0.5f, 0);
        float[] inverse = new float[16];
        Matrix.invertM(inverse, 0, hal, 0);

        // Map normalized canvas coordinates back to the centered, aspect-filled camera crop.
        Rect crop = info.getCropRect();
        int rotation = info.getRotationDegrees();
        float aspect = rotation % 180 == 0 ? (float) width / height : (float) height / width;
        float[] mapping = new float[16];
        Matrix.setIdentityM(mapping, 0);
        Matrix.translateM(mapping, 0, crop.exactCenterX() / size.getWidth(), crop.exactCenterY() / size.getHeight(), 0);
        Matrix.scaleM(
            mapping,
            0,
            Math.min(crop.width(), crop.height() * aspect) / size.getWidth(),
            Math.min(crop.height(), crop.width() / aspect) / size.getHeight(),
            1
        );
        Matrix.rotateM(mapping, 0, -rotation, 0, 0, 1);
        if (front || info.isMirroring()) Matrix.scaleM(mapping, 0, -1, 1, 1);
        Matrix.translateM(mapping, 0, -0.5f, -0.5f, 0);
        metering = mapping;
        correction = new float[16];
        Matrix.multiplyMM(correction, 0, inverse, 0, mapping, 0);
        Matrix.translateM(correction, 0, 0, 1, 0);
        Matrix.scaleM(correction, 0, 1, -1, 1);
    }

    float[] cameraPoint(float x, float y) {
        float[] point = { x, y, 0, 1 };
        float[] mapping = metering;
        if (mapping == null) return point;
        float[] result = new float[4];
        Matrix.multiplyMV(result, 0, mapping, 0, point, 0);
        return result;
    }

    private void initialize(Surface encoder, int width, int height) {
        display = eglGetDisplay(EGL_DEFAULT_DISPLAY);
        if (!eglInitialize(display, null, 0, null, 0)) throw new IllegalStateException("EGL initialization failed");
        EGLConfig[] configs = new EGLConfig[1];
        int[] attributes = {
            EGL_RED_SIZE,
            8,
            EGL_GREEN_SIZE,
            8,
            EGL_BLUE_SIZE,
            8,
            EGL_RENDERABLE_TYPE,
            0x40,
            EGL_SURFACE_TYPE,
            EGL_WINDOW_BIT,
            0x3142,
            EGL_TRUE,
            EGL_NONE
        };
        int[] count = new int[1];
        if (!eglChooseConfig(display, attributes, 0, configs, 0, 1, count, 0) || count[0] == 0) {
            throw new IllegalStateException("No recordable GLES3 configuration");
        }
        context = eglCreateContext(display, configs[0], EGL_NO_CONTEXT, new int[] { EGL_CONTEXT_CLIENT_VERSION, 3, EGL_NONE }, 0);
        window = eglCreateWindowSurface(display, configs[0], encoder, new int[] { EGL_NONE }, 0);
        if (context == EGL_NO_CONTEXT || window == EGL_NO_SURFACE || !eglMakeCurrent(display, window, window, context)) {
            throw new IllegalStateException("Cannot bind encoder window");
        }
        int program = glCreateProgram();
        attach(program, GL_VERTEX_SHADER, VERTEX);
        attach(program, GL_FRAGMENT_SHADER, FRAGMENT);
        glLinkProgram(program);
        int[] status = new int[1];
        glGetProgramiv(program, GL_LINK_STATUS, status, 0);
        if (status[0] == 0) throw new IllegalStateException(glGetProgramInfoLog(program));
        glUseProgram(program);
        transformLocation = glGetUniformLocation(program, "transform");
        glViewport(0, 0, width, height);
    }

    private static void attach(int program, int type, String source) {
        int shader = glCreateShader(type);
        glShaderSource(shader, source);
        glCompileShader(shader);
        glAttachShader(program, shader);
        glDeleteShader(shader);
    }

    private static int createTexture() {
        int[] names = new int[1];
        glGenTextures(1, names, 0);
        int target = GLES11Ext.GL_TEXTURE_EXTERNAL_OES;
        glBindTexture(target, names[0]);
        glTexParameteri(target, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
        glTexParameteri(target, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        glTexParameteri(target, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(target, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        return names[0];
    }

    void close() {
        requestClose();
        CameraPreviewSurfaceProducer.joinThread(thread);
    }

    void closeAndWait() {
        requestClose();
        CameraPreviewSurfaceProducer.awaitTermination(thread);
    }

    private void requestClose() {
        if (closed) return;
        closed = true;
        handler.post(this::releaseOnRenderThread);
    }

    private void releaseOnRenderThread() {
        try {
            if (display != EGL_NO_DISPLAY) {
                eglMakeCurrent(display, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT);
                if (window != EGL_NO_SURFACE) eglDestroySurface(display, window);
                if (context != EGL_NO_CONTEXT) eglDestroyContext(display, context);
                eglReleaseThread();
                eglTerminate(display);
            }
        } finally {
            thread.quit();
        }
    }
}
