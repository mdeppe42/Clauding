package de.rccars.flitzer.desktopgl;

import de.rccars.flitzer.core.Game;
import de.rccars.flitzer.core.gl.Gl;
import de.rccars.flitzer.core.gl.GlGfx;
import de.rccars.flitzer.desktop.FrameRenderer;

import org.lwjgl.BufferUtils;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengles.GLES;
import org.lwjgl.system.Configuration;
import org.lwjgl.system.FunctionProvider;

import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;

/**
 * An offscreen OpenGL ES 3 context (hidden GLFW window, Mesa) that renders frames of the game through
 * {@link GlGfx} into a 4x multisampled framebuffer like the phone's screen, and reads them back.
 */
public final class GlHarness implements FrameRenderer {
    private static boolean ready;
    private static long window;
    public static final LwjglGl GL = new LwjglGl();
    private final GlGfx gfx = new GlGfx(GL);
    private int msFbo, resolveFbo, colorRb, depthRb, resolveRb, fw, fh;

    public GlHarness() {
        init();
        gfx.contextCreated();
    }

    /** Makes the context current on this thread (once). */
    public static synchronized void init() {
        if (ready) return;
        Configuration.OPENGLES_EXPLICIT_INIT.set(true);
        if (!GLFW.glfwInit()) throw new IllegalStateException("glfwInit failed (no X display? run under xvfb-run)");
        GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_CLIENT_API, GLFW.GLFW_OPENGL_ES_API);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_CREATION_API, GLFW.GLFW_NATIVE_CONTEXT_API);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR, 3);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR, 0);
        window = GLFW.glfwCreateWindow(64, 64, "gl", 0, 0);
        if (window == 0) throw new IllegalStateException("no OpenGL ES 3 context");
        GLFW.glfwMakeContextCurrent(window);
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
        System.out.println("GL: " + GL.getString(Gl.VERSION) + " / " + GL.getString(Gl.RENDERER));
        ready = true;
    }

    public GlGfx gfx() {
        return gfx;
    }

    private void target(int w, int h) {
        if (w == fw && h == fh) return;
        if (msFbo != 0) {
            GL.deleteFramebuffer(msFbo);
            GL.deleteFramebuffer(resolveFbo);
            GL.deleteRenderbuffer(colorRb);
            GL.deleteRenderbuffer(depthRb);
            GL.deleteRenderbuffer(resolveRb);
        }
        fw = w;
        fh = h;
        msFbo = GL.genFramebuffer();
        GL.bindFramebuffer(Gl.FRAMEBUFFER, msFbo);
        colorRb = GL.genRenderbuffer();
        GL.bindRenderbuffer(Gl.RENDERBUFFER, colorRb);
        GL.renderbufferStorageMultisample(Gl.RENDERBUFFER, 4, Gl.RGBA8, w, h);
        GL.framebufferRenderbuffer(Gl.FRAMEBUFFER, Gl.COLOR_ATTACHMENT0, Gl.RENDERBUFFER, colorRb);
        depthRb = GL.genRenderbuffer();
        GL.bindRenderbuffer(Gl.RENDERBUFFER, depthRb);
        GL.renderbufferStorageMultisample(Gl.RENDERBUFFER, 4, Gl.DEPTH24_STENCIL8, w, h);
        GL.framebufferRenderbuffer(Gl.FRAMEBUFFER, Gl.DEPTH_STENCIL_ATTACHMENT, Gl.RENDERBUFFER, depthRb);
        if (GL.checkFramebufferStatus(Gl.FRAMEBUFFER) != Gl.FRAMEBUFFER_COMPLETE) throw new IllegalStateException("ms fbo");
        resolveFbo = GL.genFramebuffer();
        GL.bindFramebuffer(Gl.FRAMEBUFFER, resolveFbo);
        resolveRb = GL.genRenderbuffer();
        GL.bindRenderbuffer(Gl.RENDERBUFFER, resolveRb);
        GL.renderbufferStorage(Gl.RENDERBUFFER, Gl.RGBA8, w, h);
        GL.framebufferRenderbuffer(Gl.FRAMEBUFFER, Gl.COLOR_ATTACHMENT0, Gl.RENDERBUFFER, resolveRb);
        if (GL.checkFramebufferStatus(Gl.FRAMEBUFFER) != Gl.FRAMEBUFFER_COMPLETE) throw new IllegalStateException("resolve fbo");
    }

    /** The multisampled framebuffer frames are drawn into (for tools that draw without the game). */
    public int begin(int w, int h) {
        target(w, h);
        gfx.beginFrame(msFbo, w, h);
        return msFbo;
    }

    /** Resolves and reads the frame begun with {@link #begin}. */
    public BufferedImage end() {
        gfx.endFrame();
        GL.bindFramebuffer(Gl.READ_FRAMEBUFFER, msFbo);
        GL.bindFramebuffer(Gl.DRAW_FRAMEBUFFER, resolveFbo);
        GL.disable(Gl.SCISSOR_TEST);
        GL.blitFramebuffer(0, 0, fw, fh, 0, 0, fw, fh, Gl.COLOR_BUFFER_BIT, Gl.NEAREST);
        GL.bindFramebuffer(Gl.FRAMEBUFFER, resolveFbo);
        ByteBuffer px = BufferUtils.createByteBuffer(fw * fh * 4);
        GL.readPixels(0, 0, fw, fh, Gl.RGBA, Gl.UNSIGNED_BYTE, px);
        int err = GL.getError();
        if (err != 0) System.err.println("GL error 0x" + Integer.toHexString(err));
        BufferedImage img = new BufferedImage(fw, fh, BufferedImage.TYPE_INT_RGB);
        int[] row = new int[fw];
        for (int y = 0; y < fh; y++) {
            int o = (fh - 1 - y) * fw * 4;
            for (int x = 0; x < fw; x++) {
                int r = px.get(o + x * 4) & 255, g = px.get(o + x * 4 + 1) & 255, b = px.get(o + x * 4 + 2) & 255;
                row[x] = (r << 16) | (g << 8) | b;
            }
            img.setRGB(0, y, fw, 1, row, 0, fw);
        }
        return img;
    }

    @Override
    public BufferedImage render(Game game, int w, int h) {
        if (!game.usesGl()) game.glContextCreated(gfx);
        begin(w, h);
        game.render(gfx, w, h);
        return end();
    }

    @Override
    public String stats() {
        return GL.stats();
    }
}
