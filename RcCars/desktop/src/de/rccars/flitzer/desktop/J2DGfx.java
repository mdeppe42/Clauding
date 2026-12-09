package de.rccars.flitzer.desktop;

import de.rccars.flitzer.core.GImage;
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
    private final Graphics2D g;
    private final ArrayDeque<AffineTransform> transforms = new ArrayDeque<AffineTransform>();
    private final ArrayDeque<Shape> clips = new ArrayDeque<Shape>();
    private final HashMap<Integer, Font> fonts = new HashMap<Integer, Font>();
    private float strokeWidth = 1f;
    private Color color = Color.BLACK;
    private Paint fillPaint;
    private static final Font BASE = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
    private static final Font BASE_BOLD = new Font(Font.SANS_SERIF, Font.BOLD, 12);

    public J2DGfx(Graphics2D g) {
        this.g = g;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        setStrokeWidth(1f);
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
    public void scale(float sx, float sy) {
        g.scale(sx, sy);
    }

    @Override
    public void clipRect(float l, float t, float r, float b) {
        g.clip(new Rectangle2D.Float(l, t, r - l, b - t));
    }

    @Override
    public void setAlpha(float a) {
        a = Math.max(0f, Math.min(1f, a));
        g.setComposite(a >= 1f ? java.awt.AlphaComposite.SrcOver : java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, a));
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

    public float strokeWidth() {
        return strokeWidth;
    }
}
