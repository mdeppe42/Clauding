package de.rccars.flitzer;

import android.graphics.Bitmap;
import android.graphics.LinearGradient;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.os.Build;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;

import de.rccars.flitzer.core.Fx;
import de.rccars.flitzer.core.GImage;
import de.rccars.flitzer.core.Gfx;

/** {@link Gfx} on top of an Android {@link Canvas}. */
final class AndroidGfx implements Gfx {
    private Canvas canvas;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint bitmapPaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Rect src = new Rect();
    private final RectF dst = new RectF();
    private static final float RAD2DEG = (float) (180.0 / Math.PI);

    AndroidGfx() {
        fill.setStyle(Paint.Style.FILL);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        text.setStyle(Paint.Style.FILL);
        fillStroke.setStyle(Paint.Style.FILL_AND_STROKE);
        fillStroke.setStrokeJoin(Paint.Join.ROUND);
    }

    AndroidGfx(Canvas c) {
        this();
        canvas = c;
    }

    void setCanvas(Canvas c) {
        canvas = c;
    }

    @Override
    public void save() {
        canvas.save();
    }

    @Override
    public void restore() {
        canvas.restore();
    }

    @Override
    public void translate(float dx, float dy) {
        canvas.translate(dx, dy);
    }

    @Override
    public void rotate(float rad) {
        canvas.rotate(rad * RAD2DEG);
    }

    @Override
    public void scale(float sx, float sy) {
        canvas.scale(sx, sy);
    }

    private final android.graphics.Matrix matrix = new android.graphics.Matrix();
    private final float[] mv = new float[9];

    @Override
    public void transform(float a, float b, float c, float d, float e, float f) {
        mv[0] = a;
        mv[1] = c;
        mv[2] = e;
        mv[3] = b;
        mv[4] = d;
        mv[5] = f;
        mv[6] = 0;
        mv[7] = 0;
        mv[8] = 1;
        matrix.setValues(mv);
        canvas.concat(matrix);
    }

    @Override
    public void clipRect(float l, float t, float r, float b) {
        canvas.clipRect(l, t, r, b);
    }

    private float alphaMul = 1f;

    private int mulAlpha(int argb) {
        if (alphaMul >= 1f) return argb;
        int a = Math.round(((argb >>> 24) & 0xFF) * alphaMul);
        return (a << 24) | (argb & 0xFFFFFF);
    }

    @Override
    public void setAlpha(float a) {
        alphaMul = Math.max(0f, Math.min(1f, a));
        bitmapPaint.setAlpha(Math.round(alphaMul * 255));
    }

    @Override
    public float alpha() {
        return alphaMul;
    }

    @Override
    public void setColor(int argb) {
        argb = mulAlpha(argb);
        if (fill.getShader() != null) {
            fill.setShader(null);
            fillStroke.setShader(null);
        }
        fill.setColor(argb);
        fillStroke.setColor(argb);
        stroke.setColor(argb);
        text.setColor(argb);
    }

    @Override
    public void linearGradient(float x0, float y0, int c0, float x1, float y1, int c1) {
        Shader sh = new LinearGradient(x0, y0, x1, y1, mulAlpha(c0), mulAlpha(c1), Shader.TileMode.CLAMP);
        fill.setColor(0xFFFFFFFF);
        fill.setShader(sh);
        fillStroke.setColor(0xFFFFFFFF);
        fillStroke.setShader(sh);
    }

    @Override
    public void radialGradient(float cx, float cy, float r, int c0, int c1) {
        Shader sh = new RadialGradient(cx, cy, Math.max(1e-3f, r), mulAlpha(c0), mulAlpha(c1), Shader.TileMode.CLAMP);
        fill.setColor(0xFFFFFFFF);
        fill.setShader(sh);
        fillStroke.setColor(0xFFFFFFFF);
        fillStroke.setShader(sh);
    }

    @Override
    public void setStrokeWidth(float w) {
        stroke.setStrokeWidth(w);
        fillStroke.setStrokeWidth(w);
    }

    @Override
    public void fillRect(float l, float t, float r, float b) {
        canvas.drawRect(l, t, r, b, fill);
    }

    @Override
    public void fillRoundRect(float l, float t, float r, float b, float radius) {
        canvas.drawRoundRect(l, t, r, b, radius, radius, fill);
    }

    @Override
    public void strokeRoundRect(float l, float t, float r, float b, float radius) {
        canvas.drawRoundRect(l, t, r, b, radius, radius, stroke);
    }

    @Override
    public void fillOval(float cx, float cy, float rx, float ry) {
        canvas.drawOval(cx - rx, cy - ry, cx + rx, cy + ry, fill);
    }

    @Override
    public void fillCircle(float cx, float cy, float r) {
        canvas.drawCircle(cx, cy, r, fill);
    }

    @Override
    public void strokeCircle(float cx, float cy, float r) {
        canvas.drawCircle(cx, cy, r, stroke);
    }

    @Override
    public void line(float x1, float y1, float x2, float y2) {
        canvas.drawLine(x1, y1, x2, y2, stroke);
    }

    @Override
    public void lines(float[] pts, int count) {
        if (count > 0) canvas.drawLines(pts, 0, count * 4, stroke);
    }

    private void buildPath(float[] xy, int n, boolean closed) {
        path.reset();
        path.moveTo(xy[0], xy[1]);
        for (int i = 1; i < n; i++) path.lineTo(xy[i * 2], xy[i * 2 + 1]);
        if (closed) path.close();
    }

    @Override
    public void fillPoly(float[] xy, int n) {
        buildPath(xy, n, true);
        canvas.drawPath(path, fill);
    }

    @Override
    public void fillStrokePoly(float[] xy, int n) {
        buildPath(xy, n, true);
        canvas.drawPath(path, fillStroke);
    }

    @Override
    public void strokePoly(float[] xy, int n, boolean closed) {
        buildPath(xy, n, closed);
        canvas.drawPath(path, stroke);
    }

    private void textStyle(float size, boolean bold, int align) {
        text.setTextSize(size);
        text.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        text.setTextAlign(align == ALIGN_CENTER ? Paint.Align.CENTER : (align == ALIGN_RIGHT ? Paint.Align.RIGHT : Paint.Align.LEFT));
    }

    @Override
    public void text(String s, float x, float y, float size, int align, boolean bold) {
        textStyle(size, bold, align);
        canvas.drawText(s, x, y, text);
    }

    @Override
    public float textWidth(String s, float size, boolean bold) {
        textStyle(size, bold, ALIGN_LEFT);
        return text.measureText(s);
    }

    @Override
    public void image(GImage img, float sx, float sy, float sw, float sh, float dx, float dy, float dw, float dh) {
        Bitmap b = ((AndroidImage) img).bitmap;
        if (b == null) return;
        src.set(Math.round(sx), Math.round(sy), Math.round(sx + sw), Math.round(sy + sh));
        dst.set(dx, dy, dx + dw, dy + dh);
        canvas.drawBitmap(b, src, dst, bitmapPaint);
    }

    // ------------------------------------------------------------------ blending and layers

    private static final PorterDuffXfermode SCREEN = new PorterDuffXfermode(PorterDuff.Mode.SCREEN);
    private static final PorterDuffXfermode DST_OUT = new PorterDuffXfermode(PorterDuff.Mode.DST_OUT);
    private static final PorterDuffXfermode DST_IN = new PorterDuffXfermode(PorterDuff.Mode.DST_IN);
    private int blend;

    @Override
    public void setBlend(int mode) {
        if (mode == blend) return;
        blend = mode;
        PorterDuffXfermode x = mode == BLEND_LIGHT ? SCREEN : (mode == BLEND_ERASE ? DST_OUT : null);
        fill.setXfermode(x);
        stroke.setXfermode(x);
        fillStroke.setXfermode(x);
        bitmapPaint.setXfermode(x);
    }

    private final int[] layers = new int[8];
    private int layerDepth;

    @Override
    public void beginLayer() {
        int sc = canvas.saveLayer(null, null);
        if (layerDepth < layers.length) layers[layerDepth] = sc;
        layerDepth++;
    }

    @Override
    public void endLayer() {
        if (layerDepth <= 0) return;
        layerDepth--;
        if (layerDepth < layers.length) canvas.restoreToCount(layers[layerDepth]);
        else canvas.restore();
    }

    // ------------------------------------------------------------------ tilt-shift (Android 12+)
    // RenderNode and RenderEffect are newer than the API level this is compiled against, so they are
    // reached by reflection. The scene is recorded into a render node, drawn sharp, then drawn again
    // through a GPU blur, masked to fade in towards the top and the bottom.

    private static boolean tsChecked, tsOk;
    private static java.lang.reflect.Constructor<?> newNode;
    private static java.lang.reflect.Method beginRec, endRec, setPos, setEffect, drawNode, createBlur;
    private Object scene, blurred;
    private Canvas tsMain;
    private int tsW, tsH;
    private float tsRadius = -1f;
    private final Paint mask = new Paint();
    private final android.graphics.Matrix tsMatrix = new android.graphics.Matrix(), tsInverse = new android.graphics.Matrix();

    private static void tsCheck() {
        tsChecked = true;
        if (Build.VERSION.SDK_INT < 31) return;
        try {
            Class<?> rn = Class.forName("android.graphics.RenderNode");
            Class<?> re = Class.forName("android.graphics.RenderEffect");
            newNode = rn.getConstructor(String.class);
            beginRec = rn.getMethod("beginRecording", int.class, int.class);
            endRec = rn.getMethod("endRecording");
            setPos = rn.getMethod("setPosition", int.class, int.class, int.class, int.class);
            setEffect = rn.getMethod("setRenderEffect", re);
            drawNode = Canvas.class.getMethod("drawRenderNode", rn);
            createBlur = re.getMethod("createBlurEffect", float.class, float.class, Shader.TileMode.class);
            tsOk = true;
        } catch (Throwable e) {
            tsOk = false;
        }
    }

    @Override
    public int fxLevel() {
        if (!tsChecked) tsCheck();
        return tsOk && canvas.isHardwareAccelerated() ? FX_BLUR : FX_NONE;
    }

    @Override
    public boolean beginFx(int layer) {
        if (layer != Fx.SCENE) return false;
        return beginTiltShift(canvas.getWidth(), canvas.getHeight());
    }

    @Override
    public void endFx(int layer, Fx fx) {
        if (layer != Fx.SCENE) return;
        endTiltShift(fx.tiltBand * tsH, Math.max(2f, fx.tiltRadius * tsH));
    }

    private boolean beginTiltShift(float w, float h) {
        if (!tsChecked) tsCheck();
        if (!tsOk || tsMain != null || !canvas.isHardwareAccelerated()) return false;
        try {
            if (scene == null) {
                scene = newNode.newInstance("scene");
                blurred = newNode.newInstance("tiltshift");
                mask.setXfermode(DST_IN);
            }
            tsW = Math.max(1, (int) Math.ceil(w));
            tsH = Math.max(1, (int) Math.ceil(h));
            setPos.invoke(scene, 0, 0, tsW, tsH);
            canvas.getMatrix(tsMatrix);
            Canvas rec = (Canvas) beginRec.invoke(scene, tsW, tsH);
            rec.concat(tsMatrix);
            tsMain = canvas;
            canvas = rec;
            return true;
        } catch (Throwable e) {
            tsOk = false;
            return false;
        }
    }

    private void endTiltShift(float band, float radius) {
        if (tsMain == null) return;
        Canvas main = tsMain;
        tsMain = null;
        canvas = main;
        int sc = main.save();
        try {
            // the recording already holds the transform: draw it in pixels
            if (tsMatrix.invert(tsInverse)) main.concat(tsInverse);
            endRec.invoke(scene);
            drawNode.invoke(main, scene);
            if (band < 1f || radius < 0.5f) return;
            if (radius != tsRadius) {
                setEffect.invoke(blurred, createBlur.invoke(null, radius, radius, Shader.TileMode.CLAMP));
                tsRadius = radius;
            }
            setPos.invoke(blurred, 0, 0, tsW, tsH);
            Canvas rec = (Canvas) beginRec.invoke(blurred, tsW, tsH);
            drawNode.invoke(rec, scene);
            endRec.invoke(blurred);
            blurBand(main, 0, Math.min(band, tsH * 0.5f), true);
            blurBand(main, Math.max(tsH - band, tsH * 0.5f), tsH, false);
        } catch (Throwable e) {
            tsOk = false;
        } finally {
            main.restoreToCount(sc);
        }
    }

    private void blurBand(Canvas c, float top, float bottom, boolean fadeDown) throws Exception {
        int sc = c.saveLayer(0, top, tsW, bottom, null);
        c.clipRect(0, top, tsW, bottom);
        drawNode.invoke(c, blurred);
        int[] cols = fadeDown ? new int[]{0xFFFFFFFF, 0xB0FFFFFF, 0x40FFFFFF, 0x00FFFFFF}
                : new int[]{0x00FFFFFF, 0x40FFFFFF, 0xB0FFFFFF, 0xFFFFFFFF};
        mask.setShader(new LinearGradient(0, top, 0, bottom, cols, new float[]{0f, 0.3f, 0.65f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, top, tsW, bottom, mask);
        c.restoreToCount(sc);
    }
}
