package de.rccars.flitzer.core;

/**
 * Minimal 2D drawing interface. Implemented by the Android canvas and by Java2D
 * (desktop test harness), so the whole game renders through the same code.
 * Angles are in radians, colors are ARGB ints.
 */
public interface Gfx {
    int ALIGN_LEFT = 0;
    int ALIGN_CENTER = 1;
    int ALIGN_RIGHT = 2;

    void save();

    void restore();

    void translate(float dx, float dy);

    void rotate(float rad);

    void scale(float sx, float sy);

    /** Multiplies the current transform by the affine matrix x' = a x + c y + e, y' = b x + d y + f. */
    void transform(float a, float b, float c, float d, float e, float f);

    void clipRect(float l, float t, float r, float b);

    /** Solid color for fills, strokes and text; also ends a gradient. */
    void setColor(int argb);

    /** Global opacity (0..1) for everything drawn afterwards, until it is set back to 1. */
    void setAlpha(float a);

    /** The opacity set with {@link #setAlpha}. */
    float alpha();

    /** Following fills use a linear gradient (local coordinates) until {@link #setColor} is called. */
    void linearGradient(float x0, float y0, int c0, float x1, float y1, int c1);

    /** Following fills use a radial gradient (local coordinates) until {@link #setColor} is called. */
    void radialGradient(float cx, float cy, float r, int c0, int c1);

    void setStrokeWidth(float w);

    void fillRect(float l, float t, float r, float b);

    void fillRoundRect(float l, float t, float r, float b, float radius);

    void strokeRoundRect(float l, float t, float r, float b, float radius);

    void fillOval(float cx, float cy, float rx, float ry);

    void fillCircle(float cx, float cy, float r);

    void strokeCircle(float cx, float cy, float r);

    /** Line with round caps using the current stroke width. */
    void line(float x1, float y1, float x2, float y2);

    /** Draws {@code count} independent segments from pts (x1,y1,x2,y2 per segment). */
    void lines(float[] pts, int count);

    /** Fills a polygon of n points stored as x0,y0,x1,y1,... */
    void fillPoly(float[] xy, int n);

    /** Fills a polygon and strokes its outline with the current stroke width (closes seams between faces). */
    void fillStrokePoly(float[] xy, int n);

    /** Strokes a polyline of n points with round joins and caps. */
    void strokePoly(float[] xy, int n, boolean closed);

    /** Draws text with the baseline at y. */
    void text(String s, float x, float y, float size, int align, boolean bold);

    float textWidth(String s, float size, boolean bold);

    /** Draws the source rectangle of img into the destination rectangle (filtered). */
    void image(GImage img, float sx, float sy, float sw, float sh, float dx, float dy, float dw, float dh);

    /** Normal painting (source over). */
    int BLEND_NORMAL = 0;
    /** Lightens what is below like light falling on it (screen): glows, lamps, flames. */
    int BLEND_LIGHT = 1;
    /** Removes what is below in proportion to the drawn alpha: cuts light holes into a darkness layer. */
    int BLEND_ERASE = 2;

    /** Blend mode for everything drawn afterwards, until it is set back to {@link #BLEND_NORMAL}. */
    void setBlend(int mode);

    /** Starts a transparent offscreen layer as big as the target; drawing goes there until {@link #endLayer}. */
    void beginLayer();

    /** Composites the layer started by {@link #beginLayer} onto what was below it. */
    void endLayer();

    /** No screen effects. */
    int FX_NONE = 0;
    /** Blur only (Android 12): the miniature look. */
    int FX_BLUR = 1;
    /** Programmable shaders (Android 13 and newer): all screen effects. */
    int FX_SHADERS = 2;

    /** Which screen effects this target can show. */
    int fxLevel();

    /**
     * Starts capturing a picture for screen effects: {@link Fx#GROUND} (inside {@link Fx#SCENE} or
     * alone) or {@link Fx#SCENE}. Drawing goes into the capture until {@link #endFx}. Returns false
     * (and captures nothing) where the platform cannot do it.
     */
    boolean beginFx(int layer);

    /** Shows the captured picture of the layer with the effects in fx. */
    void endFx(int layer, Fx fx);

    /**
     * Draws the whole picture img into the rectangle (dx, dy, dw, dh) like {@link #image}, lit by the
     * lights through the normal picture nrm, which is stretched over (nx, ny, nw, nh) (see
     * {@link Shaders#CAR_LIGHT}). Only where {@link #fxLevel} is {@link #FX_SHADERS}; returns false
     * and draws nothing otherwise.
     */
    boolean imageLit(GImage img, float dx, float dy, float dw, float dh, GImage nrm, float nx, float ny, float nw, float nh,
                     CarLights lights);

    /** The OpenGL renderer behind this target (3D scenes can be drawn into it), or null. */
    de.rccars.flitzer.core.gl.GlGfx gl();
}
