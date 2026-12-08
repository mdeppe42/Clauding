package de.rccars.flitzer.core;

/** An offscreen image that can be drawn into and drawn with {@link Gfx#image}. */
public interface GImage {
    int width();

    int height();

    /** A drawing context for this image (pixel coordinates). */
    Gfx graphics();

    /** Call when finished drawing into the image. */
    void finishDrawing();

    void dispose();
}
