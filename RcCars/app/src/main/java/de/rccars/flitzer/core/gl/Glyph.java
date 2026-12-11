package de.rccars.flitzer.core.gl;

/** One rasterized character: an 8 bit coverage bitmap and where it sits relative to the pen. */
public final class Glyph {
    /** Bitmap size in pixels (0 for blanks). */
    public int w, h;
    /** Offset of the bitmap's top left corner from the pen position on the baseline (top is negative above). */
    public float left, top;
    /** How far the pen moves on (pixels). */
    public float advance;
    /** Coverage, row by row (w * h bytes). */
    public byte[] alpha;
}
