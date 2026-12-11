package de.rccars.flitzer.core;

/** An offscreen image that can be drawn into and drawn with {@link Gfx#image}. */
public interface GImage {
    int width();

    int height();

    /** A drawing context for this image (pixel coordinates). */
    Gfx graphics();

    /** Writes a block of ARGB pixels (row stride = w). */
    void setPixels(int[] argb, int x, int y, int w, int h);

    /** Reads a block of ARGB pixels (row stride = w). */
    void getPixels(int[] argb, int x, int y, int w, int h);

    /** Call when finished drawing into the image. */
    void finishDrawing();

    void dispose();

    /** Changes whenever the pixels may have changed (drawing started or finished, pixels set). */
    int version();
}
