package com.hbisoft.hbrecorder;

import android.graphics.SurfaceTexture;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLExt;
import android.opengl.EGLSurface;
import android.opengl.GLES11Ext;
import android.opengl.GLES20;
import android.os.Handler;
import android.os.HandlerThread;
import android.util.Log;
import android.view.Surface;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Sits between the virtual display and the encoder. Connected directly, the
 * encoder gets every frame the screen draws (up to 120 fps, whatever frame
 * rate was asked for) and always the same picture shape. The relay
 * <ul>
 *   <li>drops frames above the chosen frame rate, and</li>
 *   <li>turns the picture a quarter while the screen is in the other
 *       orientation, so it fills the frame instead of getting black bars.</li>
 * </ul>
 * All GL work happens on its own thread.
 */
final class FrameRelay {
    private static final String TAG = "FrameRelay";
    // While the screen rotates, Android mirrors it cropped and shrunk for a moment
    private static final long ROTATION_SETTLE_NS = 700_000_000L;
    private static final int EGL_RECORDABLE_ANDROID = 0x3142;

    private static final String VERTEX_SHADER =
            "attribute vec4 aPosition;\n"
                    + "attribute vec4 aTexCoord;\n"
                    + "uniform mat4 uTexMatrix;\n"
                    + "varying vec2 vTexCoord;\n"
                    + "void main() {\n"
                    + "  gl_Position = aPosition;\n"
                    + "  vTexCoord = (uTexMatrix * aTexCoord).xy;\n"
                    + "}\n";
    private static final String FRAGMENT_SHADER =
            "#extension GL_OES_EGL_image_external : require\n"
                    + "precision mediump float;\n"
                    + "varying vec2 vTexCoord;\n"
                    + "uniform samplerExternalOES uTexture;\n"
                    + "void main() {\n"
                    + "  gl_FragColor = texture2D(uTexture, vTexCoord);\n"
                    + "}\n";

    // Triangle strip: bottom-left, bottom-right, top-left, top-right
    private static final FloatBuffer POSITIONS = floats(-1, -1, 1, -1, -1, 1, 1, 1);
    private static final FloatBuffer UPRIGHT = floats(0, 0, 1, 0, 0, 1, 1, 1);
    // Top of the picture at the right edge of the frame
    private static final FloatBuffer TURNED_CW = floats(1, 0, 1, 1, 0, 0, 0, 1);
    // Top of the picture at the left edge of the frame
    private static final FloatBuffer TURNED_CCW = floats(0, 1, 0, 0, 1, 1, 1, 0);

    private final Surface output;
    private final int width;
    private final int height;
    private final FramePacer pacer;
    private final HandlerThread thread = new HandlerThread("FrameRelay");
    private Handler handler;

    private EGLDisplay eglDisplay = EGL14.EGL_NO_DISPLAY;
    private EGLContext eglContext = EGL14.EGL_NO_CONTEXT;
    private EGLSurface eglSurface = EGL14.EGL_NO_SURFACE;
    private SurfaceTexture texture;
    private Surface input;
    private int program;
    private int texMatrixLocation;
    private final float[] texMatrix = new float[16];

    private boolean turned = false;
    private boolean released = false;
    private long lastWrittenNs = 0;
    private Exception setupError;
    // The screen may go still right after a dropped frame; without this its final
    // state would be missing until something moves again.
    private final Runnable drawSkipped = () -> draw(System.nanoTime());

    FrameRelay(Surface output, int width, int height, int fps) {
        this.output = output;
        this.width = width;
        this.height = height;
        this.pacer = new FramePacer(fps);
    }

    /** Starts the relay and returns the surface the virtual display must draw to. */
    Surface start() throws Exception {
        thread.start();
        handler = new Handler(thread.getLooper());
        CountDownLatch ready = new CountDownLatch(1);
        handler.post(() -> {
            try {
                setUp();
            } catch (Exception e) {
                setupError = e;
            }
            ready.countDown();
        });
        if (!ready.await(3, TimeUnit.SECONDS)) {
            throw new IllegalStateException("GL setup timed out");
        }
        if (setupError != null) throw setupError;
        return input;
    }

    /** The surface returned by start(). */
    Surface getInput() {
        return input;
    }

    /**
     * The screen is now in the other orientation than the video frame (or back).
     * The next buffers have the new size when this returns. Not after release().
     */
    void setTurned(boolean turned) {
        texture.setDefaultBufferSize(turned ? height : width, turned ? width : height);
        handler.post(() -> {
            this.turned = turned;
            // The frame waiting to be drawn has the old shape. A new one follows,
            // and onFrame() schedules it for the end of the hold.
            handler.removeCallbacks(drawSkipped);
            pacer.holdUntil(System.nanoTime() + ROTATION_SETTLE_NS);
        });
    }

    /** Stops drawing. Call before the encoder is stopped; the output isn't touched afterwards. */
    void release() {
        if (handler == null) return;
        CountDownLatch done = new CountDownLatch(1);
        handler.post(() -> {
            tearDown();
            done.countDown();
        });
        thread.quitSafely();
        try {
            if (!done.await(2, TimeUnit.SECONDS)) Log.w(TAG, "Relay didn't stop in time");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void setUp() {
        eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
        int[] version = new int[2];
        check(EGL14.eglInitialize(eglDisplay, version, 0, version, 1), "eglInitialize");
        int[] attributes = {
                EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL_RECORDABLE_ANDROID, 1,
                EGL14.EGL_NONE};
        EGLConfig[] configs = new EGLConfig[1];
        int[] count = new int[1];
        check(EGL14.eglChooseConfig(eglDisplay, attributes, 0, configs, 0, 1, count, 0) && count[0] > 0, "eglChooseConfig");
        eglContext = EGL14.eglCreateContext(eglDisplay, configs[0], EGL14.EGL_NO_CONTEXT,
                new int[]{EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE}, 0);
        check(eglContext != EGL14.EGL_NO_CONTEXT, "eglCreateContext");
        eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, configs[0], output, new int[]{EGL14.EGL_NONE}, 0);
        check(eglSurface != EGL14.EGL_NO_SURFACE, "eglCreateWindowSurface");
        check(EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext), "eglMakeCurrent");

        program = GLES20.glCreateProgram();
        GLES20.glAttachShader(program, compile(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER));
        GLES20.glAttachShader(program, compile(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER));
        GLES20.glLinkProgram(program);
        int[] linked = new int[1];
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, linked, 0);
        check(linked[0] == GLES20.GL_TRUE, "glLinkProgram");
        texMatrixLocation = GLES20.glGetUniformLocation(program, "uTexMatrix");

        int[] textures = new int[1];
        GLES20.glGenTextures(1, textures, 0);
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textures[0]);
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);

        texture = new SurfaceTexture(textures[0]);
        texture.setDefaultBufferSize(width, height);
        texture.setOnFrameAvailableListener(t -> onFrame(), handler);
        input = new Surface(texture);
    }

    private void onFrame() {
        if (released) return;
        try {
            // Always consume the frame, or the virtual display stops producing
            texture.updateTexImage();
        } catch (RuntimeException e) {
            Log.w(TAG, "updateTexImage failed: " + e.getMessage());
            return;
        }
        long timestamp = texture.getTimestamp();
        handler.removeCallbacks(drawSkipped);
        if (pacer.accept(timestamp)) {
            write(timestamp);
        } else {
            handler.postDelayed(drawSkipped, pacer.untilDueNs(System.nanoTime()) / 1_000_000 + 1);
        }
    }

    private void draw(long timestamp) {
        if (!released && pacer.accept(timestamp)) write(timestamp);
    }

    private void write(long timestamp) {
        if (timestamp <= lastWrittenNs) return; // the encoder needs increasing times
        lastWrittenNs = timestamp;
        texture.getTransformMatrix(texMatrix);
        GLES20.glViewport(0, 0, width, height);
        GLES20.glUseProgram(program);
        GLES20.glUniformMatrix4fv(texMatrixLocation, 1, false, texMatrix, 0);
        attribute("aPosition", POSITIONS);
        attribute("aTexCoord", !turned ? UPRIGHT : height >= width ? TURNED_CW : TURNED_CCW);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
        EGLExt.eglPresentationTimeANDROID(eglDisplay, eglSurface, timestamp);
        EGL14.eglSwapBuffers(eglDisplay, eglSurface);
    }

    private void attribute(String name, FloatBuffer values) {
        int location = GLES20.glGetAttribLocation(program, name);
        GLES20.glEnableVertexAttribArray(location);
        GLES20.glVertexAttribPointer(location, 2, GLES20.GL_FLOAT, false, 0, values);
    }

    private void tearDown() {
        released = true;
        handler.removeCallbacks(drawSkipped);
        if (texture != null) {
            texture.setOnFrameAvailableListener(null);
            input.release();
            texture.release();
        }
        if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
            EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
            if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(eglDisplay, eglSurface);
            if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(eglDisplay, eglContext);
            EGL14.eglReleaseThread();
            // No eglTerminate: the display is shared with the app's own UI rendering
        }
    }

    private static int compile(int type, String source) {
        int shader = GLES20.glCreateShader(type);
        GLES20.glShaderSource(shader, source);
        GLES20.glCompileShader(shader);
        int[] ok = new int[1];
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, ok, 0);
        check(ok[0] == GLES20.GL_TRUE, "glCompileShader " + GLES20.glGetShaderInfoLog(shader));
        return shader;
    }

    private static void check(boolean ok, String step) {
        if (!ok) throw new IllegalStateException(step + " failed (EGL 0x" + Integer.toHexString(EGL14.eglGetError()) + ")");
    }

    private static FloatBuffer floats(float... values) {
        FloatBuffer buffer = ByteBuffer.allocateDirect(values.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        buffer.put(values).position(0);
        return buffer;
    }
}
