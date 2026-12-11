package de.rccars.flitzer;

import android.annotation.SuppressLint;
import android.content.Context;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.view.MotionEvent;

import de.rccars.flitzer.core.Game;
import de.rccars.flitzer.core.gl.Gl;
import de.rccars.flitzer.core.gl.GlGfx;

import javax.microedition.khronos.egl.EGL10;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.egl.EGLDisplay;
import javax.microedition.khronos.opengles.GL10;

/**
 * The game on OpenGL ES 3: its own render thread updates and draws the game every vsync (every
 * second one in the battery saver). Touches are handed to that thread, so the game is only ever
 * touched by one thread. Anything that goes wrong in GL is reported to the activity, which then
 * switches to the canvas view.
 */
final class GlGameView extends GLSurfaceView implements GLSurfaceView.Renderer {
    /** Called on the UI thread when OpenGL failed. */
    interface Failure {
        void glFailed(Throwable t);
    }

    private final Game game;
    private final Failure failure;
    private final AndroidGl gl = new AndroidGl();
    private final GlTimer timer = new GlTimer();
    private GlGfx gfx;
    private int width, height;
    private long last;
    private volatile boolean running;
    private volatile boolean failed;

    GlGameView(Context context, Game game, Failure failure) {
        super(context);
        this.game = game;
        this.failure = failure;
        setEGLContextClientVersion(3);
        setEGLConfigChooser(new Chooser());
        setPreserveEGLContextOnPause(true);
        setRenderer(this);
        setRenderMode(RENDERMODE_CONTINUOUSLY);
        setFocusable(true);
        setFocusableInTouchMode(true);
        setKeepScreenOn(true);
    }

    void resumeGame() {
        onResume();
        queueEvent(new Runnable() {
            @Override
            public void run() {
                running = true;
                last = 0;
            }
        });
    }

    void pauseGame() {
        running = false;
        onPause();
    }

    // ------------------------------------------------------------------ renderer (GL thread)

    @Override
    public void onSurfaceCreated(GL10 unused, EGLConfig config) {
        if (failed) return;
        try {
            if (gfx == null) gfx = new GlGfx(gl);
            gfx.samples = Math.max(1, gl.getInteger(Gl.SAMPLES));
            gfx.contextCreated();
            timer.init();
            GpuStats.renderer = GLES20.glGetString(GLES20.GL_RENDERER);
            game.glContextCreated(gfx);
        } catch (Throwable t) {
            fail(t);
        }
    }

    @Override
    public void onSurfaceChanged(GL10 unused, int w, int h) {
        width = w;
        height = h;
    }

    @Override
    public void onDrawFrame(GL10 unused) {
        if (failed || gfx == null) return;
        try {
            long now = System.nanoTime();
            float dt = last == 0 ? 1f / 60f : (now - last) / 1e9f;
            last = now;
            if (running) game.update(dt);
            // the performance test times the GPU work of each frame
            if (GpuStats.timing) timer.begin();
            gfx.beginFrame(0, width, height);
            game.render(gfx, width, height);
            gfx.endFrame();
            timer.end();
            int interval = game.frameIntervalMs();
            if (interval > 0) {
                long spent = (System.nanoTime() - now) / 1000000L;
                long wait = interval - spent - 6;
                if (wait > 0) Thread.sleep(wait);
            }
        } catch (Throwable t) {
            fail(t);
        }
    }

    private void fail(final Throwable t) {
        if (failed) return;
        failed = true;
        post(new Runnable() {
            @Override
            public void run() {
                failure.glFailed(t);
            }
        });
    }

    // ------------------------------------------------------------------ input (UI thread -> GL thread)

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        final int action = e.getActionMasked();
        final int index = e.getActionIndex();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN: {
                final int id = e.getPointerId(index);
                final float x = e.getX(index), y = e.getY(index);
                queueEvent(new Runnable() {
                    @Override
                    public void run() {
                        game.touchDown(id, x, y);
                    }
                });
                break;
            }
            case MotionEvent.ACTION_MOVE: {
                final int n = e.getPointerCount();
                final int[] ids = new int[n];
                final float[] xy = new float[n * 2];
                for (int i = 0; i < n; i++) {
                    ids[i] = e.getPointerId(i);
                    xy[i * 2] = e.getX(i);
                    xy[i * 2 + 1] = e.getY(i);
                }
                queueEvent(new Runnable() {
                    @Override
                    public void run() {
                        for (int i = 0; i < n; i++) game.touchMove(ids[i], xy[i * 2], xy[i * 2 + 1]);
                    }
                });
                break;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP: {
                final int id = e.getPointerId(index);
                final float x = e.getX(index), y = e.getY(index);
                queueEvent(new Runnable() {
                    @Override
                    public void run() {
                        game.touchUp(id, x, y);
                    }
                });
                break;
            }
            case MotionEvent.ACTION_CANCEL:
                queueEvent(new Runnable() {
                    @Override
                    public void run() {
                        game.touchCancelAll();
                    }
                });
                break;
            default:
                break;
        }
        return true;
    }

    // ------------------------------------------------------------------ EGL config: RGBA8, depth, stencil, 4x MSAA if possible

    private static final class Chooser implements EGLConfigChooser {
        private static final int EGL_OPENGL_ES3_BIT = 0x40;

        @Override
        public EGLConfig chooseConfig(EGL10 egl, EGLDisplay display) {
            int[][] wishes = {
                    {8, 24, 8, 4}, {8, 24, 8, 2}, {8, 24, 8, 0}, {8, 16, 8, 0}, {8, 16, 0, 0}, {5, 16, 0, 0}};
            for (int[] w : wishes) {
                EGLConfig c = pick(egl, display, w[0], w[1], w[2], w[3]);
                if (c != null) return c;
            }
            throw new IllegalArgumentException("no OpenGL ES 3 configuration");
        }

        private static EGLConfig pick(EGL10 egl, EGLDisplay d, int bits, int depth, int stencil, int samples) {
            int[] attr = {
                    EGL10.EGL_RED_SIZE, bits, EGL10.EGL_GREEN_SIZE, bits + (bits == 5 ? 1 : 0), EGL10.EGL_BLUE_SIZE, bits,
                    EGL10.EGL_DEPTH_SIZE, depth, EGL10.EGL_STENCIL_SIZE, stencil,
                    EGL10.EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT,
                    EGL10.EGL_SAMPLE_BUFFERS, samples > 0 ? 1 : 0, EGL10.EGL_SAMPLES, samples,
                    EGL10.EGL_NONE};
            int[] num = new int[1];
            if (!egl.eglChooseConfig(d, attr, null, 0, num) || num[0] <= 0) return null;
            EGLConfig[] cs = new EGLConfig[num[0]];
            if (!egl.eglChooseConfig(d, attr, cs, cs.length, num)) return null;
            // the first config with exactly the wanted color size (some drivers list deeper ones first)
            int[] v = new int[1];
            for (EGLConfig c : cs) {
                egl.eglGetConfigAttrib(d, c, EGL10.EGL_RED_SIZE, v);
                if (v[0] != bits) continue;
                egl.eglGetConfigAttrib(d, c, EGL10.EGL_DEPTH_SIZE, v);
                if (v[0] < depth) continue;
                return c;
            }
            return cs.length > 0 ? cs[0] : null;
        }
    }
}
