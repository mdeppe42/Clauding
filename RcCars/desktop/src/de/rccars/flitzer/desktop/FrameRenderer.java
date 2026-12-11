package de.rccars.flitzer.desktop;

import de.rccars.flitzer.core.Game;

import java.awt.image.BufferedImage;

/**
 * Renders a frame of the game into a picture. The Java2D one is built in; the OpenGL one (desktop/gl,
 * needs LWJGL) is loaded by name so the rest of the desktop tools compile without it.
 */
public interface FrameRenderer {
    BufferedImage render(Game game, int w, int h);

    /** What the renderer holds on the GPU (empty when it cannot tell). */
    default String stats() {
        return "";
    }

    /** The OpenGL renderer if it is on the class path and a context can be made, else null. */
    static FrameRenderer openGl() {
        try {
            return (FrameRenderer) Class.forName("de.rccars.flitzer.desktopgl.GlHarness").getConstructor().newInstance();
        } catch (Throwable e) {
            System.err.println("OpenGL harness not available: " + e);
            return null;
        }
    }
}
