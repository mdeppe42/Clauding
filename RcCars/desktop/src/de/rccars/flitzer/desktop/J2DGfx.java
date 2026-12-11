package de.rccars.flitzer.desktop;

import de.rccars.flitzer.core.CarLights;
import de.rccars.flitzer.core.GImage;
import de.rccars.flitzer.core.Fx;
import de.rccars.flitzer.core.Gfx;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.MultipleGradientPaint;
import java.awt.Paint;
import java.awt.RadialGradientPaint;
import java.awt.geom.Point2D;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.HashMap;

/** Java2D implementation of {@link Gfx} for the desktop test harness. */
public final class J2DGfx implements Gfx {
    private Graphics2D g;
    private float alpha = 1f;
    private int blend;
    private final ArrayDeque<AffineTransform> transforms = new ArrayDeque<AffineTransform>();
    private final ArrayDeque<Shape> clips = new ArrayDeque<Shape>();
    private final HashMap<Integer, Font> fonts = new HashMap<Integer, Font>();
    private float strokeWidth = 1f;
    private Color color = Color.BLACK;
    private Paint fillPaint;
    private static final Font BASE = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
    private static final Font BASE_BOLD = new Font(Font.SANS_SERIF, Font.BOLD, 12);

    private int targetW, targetH;

    public J2DGfx(Graphics2D g) {
        this(g, 0, 0);
    }

    /** w, h: size of the drawing target in pixels (for offscreen layers). */
    public J2DGfx(Graphics2D g, int w, int h) {
        targetW = w;
        targetH = h;
        this.g = g;
        hints(g);
        setStrokeWidth(1f);
    }

    private static void hints(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
    }

    public Graphics2D graphics() {
        return g;
    }

    @Override
    public void save() {
        transforms.push(g.getTransform());
        clips.push(g.getClip() == null ? new Rectangle2D.Float(-1e7f, -1e7f, 2e7f, 2e7f) : g.getClip());
    }

    @Override
    public void restore() {
        g.setTransform(transforms.pop());
        g.setClip(clips.pop());
    }

    @Override
    public void translate(float dx, float dy) {
        g.translate(dx, dy);
    }

    @Override
    public void rotate(float rad) {
        g.rotate(rad);
    }

    @Override
    public void transform(float a, float b, float c, float d, float e, float f) {
        g.transform(new AffineTransform(a, b, c, d, e, f));
    }

    @Override
    public void scale(float sx, float sy) {
        g.scale(sx, sy);
    }

    @Override
    public void clipRect(float l, float t, float r, float b) {
        g.clip(new Rectangle2D.Float(l, t, r - l, b - t));
    }

    @Override
    public void setAlpha(float a) {
        alpha = Math.max(0f, Math.min(1f, a));
        applyComposite();
    }

    @Override
    public float alpha() {
        return alpha;
    }

    private void applyComposite() {
        java.awt.Composite c;
        if (blend == BLEND_LIGHT) c = new ScreenComposite(alpha);
        else if (blend == BLEND_ERASE) c = java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.DST_OUT, alpha);
        else c = alpha >= 1f ? java.awt.AlphaComposite.SrcOver : java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, alpha);
        g.setComposite(c);
    }

    @Override
    public void setColor(int argb) {
        color = new Color(argb, true);
        fillPaint = null;
        g.setPaint(color);
    }

    @Override
    public void linearGradient(float x0, float y0, int c0, float x1, float y1, int c1) {
        if (Math.abs(x1 - x0) + Math.abs(y1 - y0) < 1e-4f) x1 += 1e-3f;
        fillPaint = new GradientPaint(x0, y0, new Color(c0, true), x1, y1, new Color(c1, true));
    }

    @Override
    public void radialGradient(float cx, float cy, float r, int c0, int c1) {
        fillPaint = new RadialGradientPaint(new Point2D.Float(cx, cy), Math.max(1e-3f, r), new float[]{0f, 1f},
                new Color[]{new Color(c0, true), new Color(c1, true)}, MultipleGradientPaint.CycleMethod.NO_CYCLE);
    }

    private void fillMode() {
        g.setPaint(fillPaint != null ? fillPaint : color);
    }

    private void strokeMode() {
        g.setPaint(color);
    }

    @Override
    public void setStrokeWidth(float w) {
        strokeWidth = w;
        g.setStroke(new BasicStroke(w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    }

    @Override
    public void fillRect(float l, float t, float r, float b) {
        fillMode();
        g.fill(new Rectangle2D.Float(l, t, r - l, b - t));
    }

    @Override
    public void fillRoundRect(float l, float t, float r, float b, float radius) {
        fillMode();
        g.fill(new RoundRectangle2D.Float(l, t, r - l, b - t, radius * 2, radius * 2));
    }

    @Override
    public void strokeRoundRect(float l, float t, float r, float b, float radius) {
        strokeMode();
        g.draw(new RoundRectangle2D.Float(l, t, r - l, b - t, radius * 2, radius * 2));
    }

    @Override
    public void fillOval(float cx, float cy, float rx, float ry) {
        fillMode();
        g.fill(new Ellipse2D.Float(cx - rx, cy - ry, rx * 2, ry * 2));
    }

    @Override
    public void fillCircle(float cx, float cy, float r) {
        fillMode();
        g.fill(new Ellipse2D.Float(cx - r, cy - r, r * 2, r * 2));
    }

    @Override
    public void strokeCircle(float cx, float cy, float r) {
        strokeMode();
        g.draw(new Ellipse2D.Float(cx - r, cy - r, r * 2, r * 2));
    }

    @Override
    public void line(float x1, float y1, float x2, float y2) {
        strokeMode();
        g.draw(new Line2D.Float(x1, y1, x2, y2));
    }

    @Override
    public void lines(float[] pts, int count) {
        strokeMode();
        for (int i = 0; i < count; i++) {
            g.draw(new Line2D.Float(pts[i * 4], pts[i * 4 + 1], pts[i * 4 + 2], pts[i * 4 + 3]));
        }
    }

    private static Path2D.Float path(float[] xy, int n, boolean closed) {
        Path2D.Float p = new Path2D.Float();
        p.moveTo(xy[0], xy[1]);
        for (int i = 1; i < n; i++) p.lineTo(xy[i * 2], xy[i * 2 + 1]);
        if (closed) p.closePath();
        return p;
    }

    @Override
    public void fillPoly(float[] xy, int n) {
        fillMode();
        g.fill(path(xy, n, true));
    }

    @Override
    public void fillStrokePoly(float[] xy, int n) {
        Path2D.Float p = path(xy, n, true);
        fillMode();
        g.fill(p);
        g.draw(p);
    }

    @Override
    public void strokePoly(float[] xy, int n, boolean closed) {
        strokeMode();
        g.draw(path(xy, n, closed));
    }

    private Font font(float size, boolean bold) {
        int key = Math.round(size * 10) * 2 + (bold ? 1 : 0);
        Font f = fonts.get(key);
        if (f == null) {
            f = (bold ? BASE_BOLD : BASE).deriveFont(size);
            fonts.put(key, f);
        }
        return f;
    }

    @Override
    public void text(String s, float x, float y, float size, int align, boolean bold) {
        strokeMode();
        Font f = font(size, bold);
        g.setFont(f);
        float w = textWidth(s, size, bold);
        if (align == ALIGN_CENTER) x -= w / 2;
        else if (align == ALIGN_RIGHT) x -= w;
        g.drawString(s, x, y);
    }

    @Override
    public float textWidth(String s, float size, boolean bold) {
        Font f = font(size, bold);
        FontRenderContext frc = new FontRenderContext(null, true, true);
        return (float) f.getStringBounds(s, frc).getWidth();
    }

    @Override
    public void image(GImage img, float sx, float sy, float sw, float sh, float dx, float dy, float dw, float dh) {
        BufferedImage bi = ((J2DImage) img).image;
        int isx = Math.round(sx), isy = Math.round(sy), isw = Math.round(sw), ish = Math.round(sh);
        BufferedImage sub = bi.getSubimage(isx, isy, isw, ish);
        AffineTransform at = new AffineTransform();
        at.translate(dx, dy);
        at.scale(dw / isw, dh / ish);
        g.drawImage(sub, at, null);
    }

    @Override
    public boolean imageLit(GImage img, float dx, float dy, float dw, float dh, GImage nrm, float nx, float ny, float nw,
                            float nh, CarLights lights) {
        if (fxLevel() < FX_SHADERS || !SoftShaders.carLights) return false;
        int[] o = new int[2];
        AffineTransform t = g.getTransform();
        BufferedImage out = SoftShaders.carLight(((J2DImage) img).image, dx, dy, dw, dh, ((J2DImage) nrm).image, nx, ny, nw, nh,
                lights, t, o);
        if (out == null) return true;
        g.setTransform(new AffineTransform());
        g.drawImage(out, o[0], o[1], null);
        g.setTransform(t);
        return true;
    }

    public float strokeWidth() {
        return strokeWidth;
    }

    // ------------------------------------------------------------------ blending, layers, tilt-shift

    @Override
    public void setBlend(int mode) {
        if (mode == blend) return;
        blend = mode;
        applyComposite();
    }

    private final ArrayDeque<Graphics2D> below = new ArrayDeque<Graphics2D>();
    private final ArrayDeque<BufferedImage> layerImages = new ArrayDeque<BufferedImage>();

    private Graphics2D redirect(BufferedImage img) {
        Graphics2D lg = img.createGraphics();
        hints(lg);
        lg.setTransform(g.getTransform());
        lg.setClip(g.getClip());
        lg.setStroke(g.getStroke());
        lg.setPaint(g.getPaint());
        lg.setComposite(g.getComposite());
        below.push(g);
        layerImages.push(img);
        g = lg;
        return lg;
    }

    private BufferedImage restoreTarget() {
        Graphics2D lg = g;
        g = below.pop();
        g.setStroke(lg.getStroke());
        g.setPaint(lg.getPaint());
        lg.dispose();
        return layerImages.pop();
    }

    @Override
    public void beginLayer() {
        int w = targetW, h = targetH;
        if (w <= 0 || h <= 0) {
            java.awt.Rectangle r = g.getDeviceConfiguration().getBounds();
            w = Math.min(4096, r.width);
            h = Math.min(4096, r.height);
        }
        redirect(new BufferedImage(Math.max(1, w), Math.max(1, h), BufferedImage.TYPE_INT_ARGB));
    }

    @Override
    public void endLayer() {
        if (below.isEmpty()) return;
        BufferedImage img = restoreTarget();
        AffineTransform t = g.getTransform();
        Shape clip = g.getClip();
        java.awt.Composite c = g.getComposite();
        g.setTransform(new AffineTransform());
        g.setClip(null);
        g.setComposite(java.awt.AlphaComposite.SrcOver);
        g.drawImage(img, 0, 0, null);
        g.setComposite(c);
        g.setTransform(t);
        g.setClip(clip);
    }

    private final boolean[] fxActive = new boolean[2];
    private final AffineTransform[] fxMatrix = {new AffineTransform(), new AffineTransform()};

    @Override
    public int fxLevel() {
        return SoftShaders.preview ? FX_SHADERS : FX_BLUR;
    }

    @Override
    public boolean beginFx(int layer) {
        int i = layer == Fx.GROUND ? 0 : 1;
        if (targetW <= 0 || fxActive[i] || fxLevel() < (layer == Fx.GROUND ? FX_SHADERS : FX_BLUR)) return false;
        fxActive[i] = true;
        fxMatrix[i].setTransform(g.getTransform());
        redirect(new BufferedImage(targetW, targetH, layer == Fx.GROUND ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB));
        return true;
    }

    @Override
    public void endFx(int layer, Fx fx) {
        int i = layer == Fx.GROUND ? 0 : 1;
        if (!fxActive[i]) return;
        fxActive[i] = false;
        BufferedImage img = restoreTarget();
        if (SoftShaders.preview) {
            if (layer == Fx.GROUND) img = SoftShaders.ground(img, fx, fxMatrix[0]);
            else if (fx.shaders) img = SoftShaders.scene(img, fx, fxMatrix[1]);
        }
        AffineTransform t = g.getTransform();
        Shape clip = g.getClip();
        java.awt.Composite c = g.getComposite();
        g.setTransform(new AffineTransform());
        g.setClip(null);
        g.setComposite(java.awt.AlphaComposite.SrcOver);
        g.drawImage(img, 0, 0, null);
        if (layer == Fx.SCENE) {
            // miniature look: the finished picture blurred, faded in towards the top and the bottom
            int w = img.getWidth(), h = img.getHeight();
            int bh = (int) Math.min(fx.tiltBand * h, h * 0.5f);
            float radius = Math.max(2f, fx.tiltRadius * h);
            if (bh > 2) {
                BufferedImage blur = blurred(img, radius);
                int strips = 24;
                for (int k = 0; k < strips; k++) {
                    int y0 = bh * k / strips, y1 = bh * (k + 1) / strips;
                    float f = 1f - (k + 0.5f) / strips;
                    float a = f * f * (3 - 2 * f);
                    g.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, a));
                    g.drawImage(blur, 0, y0, w, y1, 0, y0, w, y1, null);
                    g.drawImage(blur, 0, h - y1, w, h - y0, 0, h - y1, w, h - y0, null);
                }
            }
        }
        g.setComposite(c);
        g.setTransform(t);
        g.setClip(clip);
    }

    /** Cheap blur: shrink in halving steps, then scale back up with bilinear filtering. */
    private static BufferedImage blurred(BufferedImage src, float radius) {
        int w = src.getWidth(), h = src.getHeight();
        float f = Math.max(1f, radius * 0.7f);
        BufferedImage cur = src;
        int cw = w, ch = h;
        while (cw > w / f * 1.5f && cw > 8) {
            int nw = Math.max(4, cw / 2), nh = Math.max(4, ch / 2);
            BufferedImage n = new BufferedImage(nw, nh, BufferedImage.TYPE_INT_RGB);
            Graphics2D g2 = n.createGraphics();
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g2.drawImage(cur, 0, 0, nw, nh, null);
            g2.dispose();
            cur = n;
            cw = nw;
            ch = nh;
        }
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2 = out.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g2.drawImage(cur, 0, 0, w, h, null);
        g2.dispose();
        return out;
    }

    /** Screen blending (1 - (1 - a)(1 - b)) with extra opacity, for lights and glows. */
    @Override
    public de.rccars.flitzer.core.gl.GlGfx gl() {
        return null;
    }

    private static final class ScreenComposite implements java.awt.Composite {
        private final float alpha;

        ScreenComposite(float alpha) {
            this.alpha = alpha;
        }

        @Override
        public java.awt.CompositeContext createContext(final java.awt.image.ColorModel srcCM, final java.awt.image.ColorModel dstCM,
                                                       RenderingHints hints) {
            return new java.awt.CompositeContext() {
                @Override
                public void dispose() {
                }

                @Override
                public void compose(java.awt.image.Raster src, java.awt.image.Raster dstIn, java.awt.image.WritableRaster dstOut) {
                    int w = Math.min(src.getWidth(), dstIn.getWidth()), h = Math.min(src.getHeight(), dstIn.getHeight());
                    Object sp = null, dp = null;
                    for (int y = 0; y < h; y++) {
                        for (int x = 0; x < w; x++) {
                            sp = src.getDataElements(src.getMinX() + x, src.getMinY() + y, sp);
                            dp = dstIn.getDataElements(dstIn.getMinX() + x, dstIn.getMinY() + y, dp);
                            int s = srcCM.getRGB(sp), d = dstCM.getRGB(dp);
                            float a = ((s >>> 24) & 0xFF) / 255f * alpha;
                            if (a <= 0f) {
                                dstOut.setDataElements(dstOut.getMinX() + x, dstOut.getMinY() + y, dp);
                                continue;
                            }
                            int out = 0;
                            for (int sh = 0; sh <= 16; sh += 8) {
                                int sc = (s >> sh) & 0xFF, dc = (d >> sh) & 0xFF;
                                int scr = 255 - (255 - sc) * (255 - dc) / 255;
                                out |= Math.min(255, Math.round(dc + (scr - dc) * a)) << sh;
                            }
                            int da = (d >>> 24) & 0xFF;
                            int oa = Math.min(255, Math.round(da + (255 - da) * a));
                            out |= oa << 24;
                            dstOut.setDataElements(dstOut.getMinX() + x, dstOut.getMinY() + y, dstCM.getDataElements(out, null));
                        }
                    }
                }
            };
        }
    }
}
