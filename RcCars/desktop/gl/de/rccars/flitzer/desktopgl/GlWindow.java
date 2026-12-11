package de.rccars.flitzer.desktopgl;

import de.rccars.flitzer.core.Game;
import de.rccars.flitzer.core.gl.Gl;
import de.rccars.flitzer.core.gl.GlGfx;
import de.rccars.flitzer.desktop.DesktopPlatform;

import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengles.GLES;
import org.lwjgl.system.Configuration;
import org.lwjgl.system.FunctionProvider;

import java.io.File;
import java.nio.ByteBuffer;

/**
 * Playable desktop window (OpenGL ES 3 through GLFW and LWJGL): arrow keys / WASD steer and drive,
 * Enter confirms, Esc or P pauses, Backspace goes back, Shift or E fires, Ctrl or T turbo; the mouse
 * acts as one finger. Argument: the settings file (default ~/.rcflitzer.properties), so that two
 * windows on one computer can be two players.
 */
public final class GlWindow {
    private final Game game;
    private final DesktopPlatform platform;
    private long window;
    private boolean mouseDown;
    private double mx, my;

    private GlWindow(File settings) {
        platform = new DesktopPlatform(settings);
        game = new Game(platform);
        platform.attachSynth(game.synth);
        platform.setAudioEnabled(game.settings().sound || game.settings().music);
    }

    public static void main(String[] args) {
        File f = args.length > 0 ? new File(args[0]) : new File(System.getProperty("user.home"), ".rcflitzer.properties");
        new GlWindow(f).run(args.length > 0 ? " – " + f.getName() : "");
    }

    private static int mapKey(int key) {
        switch (key) {
            case GLFW.GLFW_KEY_LEFT:
            case GLFW.GLFW_KEY_A:
                return Game.KEY_LEFT;
            case GLFW.GLFW_KEY_RIGHT:
            case GLFW.GLFW_KEY_D:
                return Game.KEY_RIGHT;
            case GLFW.GLFW_KEY_UP:
            case GLFW.GLFW_KEY_W:
                return Game.KEY_UP;
            case GLFW.GLFW_KEY_DOWN:
            case GLFW.GLFW_KEY_S:
                return Game.KEY_DOWN;
            case GLFW.GLFW_KEY_ENTER:
            case GLFW.GLFW_KEY_SPACE:
                return Game.KEY_ENTER;
            case GLFW.GLFW_KEY_ESCAPE:
            case GLFW.GLFW_KEY_P:
                return Game.KEY_PAUSE;
            case GLFW.GLFW_KEY_BACKSPACE:
                return Game.KEY_BACK;
            case GLFW.GLFW_KEY_LEFT_SHIFT:
            case GLFW.GLFW_KEY_RIGHT_SHIFT:
            case GLFW.GLFW_KEY_E:
                return Game.KEY_FIRE;
            case GLFW.GLFW_KEY_LEFT_CONTROL:
            case GLFW.GLFW_KEY_RIGHT_CONTROL:
            case GLFW.GLFW_KEY_T:
                return Game.KEY_TURBO;
            default:
                return 0;
        }
    }

    /** Mouse position in framebuffer pixels (they differ from window units on high-density screens). */
    private float[] toPixels(double x, double y) {
        int[] ww = new int[1], wh = new int[1], fw = new int[1], fh = new int[1];
        GLFW.glfwGetWindowSize(window, ww, wh);
        GLFW.glfwGetFramebufferSize(window, fw, fh);
        float sx = ww[0] > 0 ? fw[0] / (float) ww[0] : 1f, sy = wh[0] > 0 ? fh[0] / (float) wh[0] : 1f;
        return new float[]{(float) x * sx, (float) y * sy};
    }

    private void run(String titleSuffix) {
        Configuration.OPENGLES_EXPLICIT_INIT.set(true);
        if (!GLFW.glfwInit()) throw new IllegalStateException("glfwInit failed (no display?)");
        GLFW.glfwWindowHint(GLFW.GLFW_CLIENT_API, GLFW.GLFW_OPENGL_ES_API);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_CREATION_API, GLFW.GLFW_NATIVE_CONTEXT_API);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR, 3);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR, 0);
        GLFW.glfwWindowHint(GLFW.GLFW_SAMPLES, 4);
        GLFW.glfwWindowHint(GLFW.GLFW_DEPTH_BITS, 24);
        GLFW.glfwWindowHint(GLFW.GLFW_STENCIL_BITS, 8);
        window = GLFW.glfwCreateWindow(1280, 640, "RC Flitzer" + titleSuffix, 0, 0);
        if (window == 0) throw new IllegalStateException("no OpenGL ES 3 window");
        GLFW.glfwMakeContextCurrent(window);
        GLFW.glfwSwapInterval(1);
        GLES.create(new FunctionProvider() {
            @Override
            public long getFunctionAddress(ByteBuffer name) {
                return GLFW.glfwGetProcAddress(name);
            }

            @Override
            public long getFunctionAddress(CharSequence name) {
                return GLFW.glfwGetProcAddress(name);
            }
        });
        GLES.createCapabilities();
        GlGfx gfx = new GlGfx(GlHarness.GL);
        gfx.samples = Math.max(1, GlHarness.GL.getInteger(Gl.SAMPLES));
        gfx.contextCreated();
        game.glContextCreated(gfx);
        platform.renderer = GlHarness.GL.getString(Gl.RENDERER);

        GLFW.glfwSetKeyCallback(window, (w, key, scancode, action, mods) -> {
            int k = mapKey(key);
            if (k == 0 || action == GLFW.GLFW_REPEAT) return;
            if (k == Game.KEY_BACK && action == GLFW.GLFW_PRESS) {
                if (!game.back()) GLFW.glfwSetWindowShouldClose(window, true);
                return;
            }
            game.key(k, action == GLFW.GLFW_PRESS);
        });
        GLFW.glfwSetMouseButtonCallback(window, (w, button, action, mods) -> {
            if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return;
            float[] p = toPixels(mx, my);
            if (action == GLFW.GLFW_PRESS) {
                mouseDown = true;
                game.touchDown(0, p[0], p[1]);
            } else if (action == GLFW.GLFW_RELEASE && mouseDown) {
                mouseDown = false;
                game.touchUp(0, p[0], p[1]);
            }
        });
        GLFW.glfwSetCursorPosCallback(window, (w, x, y) -> {
            mx = x;
            my = y;
            if (mouseDown) {
                float[] p = toPixels(x, y);
                game.touchMove(0, p[0], p[1]);
            }
        });
        GLFW.glfwSetWindowFocusCallback(window, (w, focused) -> {
            if (!focused) game.touchCancelAll();
        });

        int[] fw = new int[1], fh = new int[1];
        long last = System.nanoTime();
        while (!GLFW.glfwWindowShouldClose(window)) {
            GLFW.glfwPollEvents();
            long now = System.nanoTime();
            float dt = (now - last) / 1e9f;
            last = now;
            GLFW.glfwGetFramebufferSize(window, fw, fh);
            if (fw[0] <= 0 || fh[0] <= 0) continue;
            game.update(dt);
            gfx.beginFrame(0, fw[0], fh[0]);
            game.render(gfx, fw[0], fh[0]);
            gfx.endFrame();
            GLFW.glfwSwapBuffers(window);
        }
        game.onPause();
        GLFW.glfwTerminate();
        System.exit(0);
    }
}
