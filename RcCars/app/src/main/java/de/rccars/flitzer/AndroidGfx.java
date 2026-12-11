package de.rccars.flitzer;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Matrix;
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

import de.rccars.flitzer.core.CarLights;
import de.rccars.flitzer.core.Fx;
import de.rccars.flitzer.core.GImage;
import de.rccars.flitzer.core.Gfx;
import de.rccars.flitzer.core.Proj;
import de.rccars.flitzer.core.Shaders;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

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

    // ------------------------------------------------------------------ screen effects
    // RenderNode and RenderEffect (Android 12) and RuntimeShader (Android 13) are newer than the API
    // level this is compiled against, so they are reached by reflection. A layer is recorded into a
    // render node and drawn back through GPU effects: the AGSL programs of Shaders (water, glow, color
    // mood) and a blur for the miniature look. Whatever fails falls back to the plain picture.

    private static boolean fxChecked, blurOk, shaderOk;
    private static Constructor<?> newNode, newShader;
    private static Method beginRec, endRec, setPos, setEffect, drawNode, createBlur, createBlurOf, createShaderEffect,
            createChain, createBlend, createOffset, uniform1, uniform2, uniform3, uniform4, setInput, setFilterMode;
    private static Object blendScreen;

    private static void fxCheck() {
        fxChecked = true;
        if (Build.VERSION.SDK_INT < 31) return;
        Class<?> rn, re;
        try {
            rn = Class.forName("android.graphics.RenderNode");
            re = Class.forName("android.graphics.RenderEffect");
            newNode = rn.getConstructor(String.class);
            beginRec = rn.getMethod("beginRecording", int.class, int.class);
            endRec = rn.getMethod("endRecording");
            setPos = rn.getMethod("setPosition", int.class, int.class, int.class, int.class);
            setEffect = rn.getMethod("setRenderEffect", re);
            drawNode = Canvas.class.getMethod("drawRenderNode", rn);
            createBlur = re.getMethod("createBlurEffect", float.class, float.class, Shader.TileMode.class);
            blurOk = true;
        } catch (Throwable e) {
            blurOk = false;
            return;
        }
        if (Build.VERSION.SDK_INT < 33) return;
        try {
            Class<?> rs = Class.forName("android.graphics.RuntimeShader");
            Class<?> bm = Class.forName("android.graphics.BlendMode");
            newShader = rs.getConstructor(String.class);
            uniform1 = rs.getMethod("setFloatUniform", String.class, float.class);
            uniform2 = rs.getMethod("setFloatUniform", String.class, float.class, float.class);
            uniform3 = rs.getMethod("setFloatUniform", String.class, float.class, float.class, float.class);
            uniform4 = rs.getMethod("setFloatUniform", String.class, float.class, float.class, float.class, float.class);
            setInput = rs.getMethod("setInputShader", String.class, Shader.class);
            createShaderEffect = re.getMethod("createRuntimeShaderEffect", rs, String.class);
            createChain = re.getMethod("createChainEffect", re, re);
            createBlend = re.getMethod("createBlendModeEffect", re, re, bm);
            createOffset = re.getMethod("createOffsetEffect", float.class, float.class);
            createBlurOf = re.getMethod("createBlurEffect", float.class, float.class, re, Shader.TileMode.class);
            setFilterMode = BitmapShader.class.getMethod("setFilterMode", int.class);
            blendScreen = bm.getField("SCREEN").get(null);
            shaderOk = true;
        } catch (Throwable e) {
            shaderOk = false;
        }
    }

    /** One captured layer: its render node, the canvas it interrupts and the transform at the start. */
    private static final class FxLayer {
        Object node;
        Canvas parent;
        final Matrix m = new Matrix(), inv = new Matrix();
        int w, h;
        boolean active;
    }

    private final FxLayer[] fxLayers = {new FxLayer(), new FxLayer()};
    private Object blurred, groundShader, brightShader, gradeShader;
    private float blurRadius = -1f;
    private final Paint mask = new Paint();
    private final float[] fxv = new float[9];
    private final Matrix maskMatrix = new Matrix();
    private BitmapShader maskShader;
    private Bitmap maskBitmap;

    @Override
    public int fxLevel() {
        if (!fxChecked) fxCheck();
        if (!blurOk || !canvas.isHardwareAccelerated()) return FX_NONE;
        return shaderOk ? FX_SHADERS : FX_BLUR;
    }

    @Override
    public boolean beginFx(int layer) {
        if (fxLevel() < (layer == Fx.GROUND ? FX_SHADERS : FX_BLUR)) return false;
        FxLayer l = fxLayers[layer == Fx.GROUND ? 0 : 1];
        if (l.active) return false;
        try {
            if (l.node == null) l.node = newNode.newInstance(layer == Fx.GROUND ? "ground" : "scene");
            l.w = Math.max(1, canvas.getWidth());
            l.h = Math.max(1, canvas.getHeight());
            setPos.invoke(l.node, 0, 0, l.w, l.h);
            canvas.getMatrix(l.m);
            Canvas rec = (Canvas) beginRec.invoke(l.node, l.w, l.h);
            rec.concat(l.m);
            l.parent = canvas;
            canvas = rec;
            l.active = true;
            return true;
        } catch (Throwable e) {
            blurOk = false;
            shaderOk = false;
            return false;
        }
    }

    @Override
    public void endFx(int layer, Fx fx) {
        FxLayer l = fxLayers[layer == Fx.GROUND ? 0 : 1];
        if (!l.active) return;
        l.active = false;
        Canvas parent = l.parent;
        l.parent = null;
        canvas = parent;
        int sc = parent.save();
        try {
            endRec.invoke(l.node);
            // the recording already holds the transform: draw it in pixels
            if (l.m.invert(l.inv)) parent.concat(l.inv);
            Object effect = null;
            if (shaderOk) {
                try {
                    if (layer == Fx.GROUND) effect = groundEffect(fx, l);
                    else if (fx.shaders) effect = sceneEffect(fx, l);
                } catch (Throwable e) {
                    // a program did not compile or run on this device: keep the plain picture
                    shaderOk = false;
                    effect = null;
                }
            }
            setEffect.invoke(l.node, new Object[]{effect});
            drawNode.invoke(parent, l.node);
            if (layer == Fx.SCENE) tiltShift(parent, l, fx);
        } catch (Throwable e) {
            blurOk = false;
            shaderOk = false;
        } finally {
            parent.restoreToCount(sc);
        }
    }

    private void uniform(Object sh, String name, float a) throws Exception {
        uniform1.invoke(sh, name, a);
    }

    private void uniform(Object sh, String name, float a, float b) throws Exception {
        uniform2.invoke(sh, name, a, b);
    }

    private void uniform(Object sh, String name, float a, float b, float c) throws Exception {
        uniform3.invoke(sh, name, a, b, c);
    }

    private void uniform(Object sh, String name, float a, float b, float c, float d) throws Exception {
        uniform4.invoke(sh, name, a, b, c, d);
    }

    private static float red(int c) {
        return ((c >> 16) & 0xFF) / 255f;
    }

    private static float green(int c) {
        return ((c >> 8) & 0xFF) / 255f;
    }

    private static float blue(int c) {
        return (c & 0xFF) / 255f;
    }

    /** Water waves, glints and rain rings on the ground layer. */
    private Object groundEffect(Fx fx, FxLayer l) throws Exception {
        if (!(fx.mask instanceof AndroidImage)) return null;
        Bitmap mb = ((AndroidImage) fx.mask).bitmap;
        if (mb == null) return null;
        if (groundShader == null) groundShader = newShader.newInstance(Shaders.GROUND);
        Object sh = groundShader;
        l.m.getValues(fxv);
        float s = fxv[Matrix.MSCALE_X], sy = fxv[Matrix.MSCALE_Y];
        if (s <= 0 || Math.abs(s - sy) > 0.01f * s) return null;
        uniform(sh, "time", fx.time);
        uniform(sh, "origin", -fxv[Matrix.MTRANS_X] / s, -fxv[Matrix.MTRANS_Y] / s);
        uniform(sh, "scale", s);
        uniform(sh, "rain", fx.rain);
        uniform(sh, "sky", red(fx.sky), green(fx.sky), blue(fx.sky));
        uniform(sh, "sun", fx.sunX, fx.sunY);
        uniform(sh, "night", fx.night);
        if (maskShader == null || maskBitmap != mb) {
            maskShader = new BitmapShader(mb, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            setFilterMode.invoke(maskShader, 2); // linear
            maskBitmap = mb;
        }
        // mask pixel (u, v) shows the view point (x0 + u / q, y0 + v / q)
        maskMatrix.setScale(1f / fx.maskQ, 1f / fx.maskQ);
        maskMatrix.postTranslate(fx.maskX0, fx.maskY0);
        maskMatrix.postConcat(l.m);
        maskShader.setLocalMatrix(maskMatrix);
        setInput.invoke(sh, "mask", maskShader);
        return createShaderEffect.invoke(null, sh, "ground");
    }

    /** Glow around bright things, then the color mood, shock waves and drops on the lens. */
    private Object sceneEffect(Fx fx, FxLayer l) throws Exception {
        if (gradeShader == null) gradeShader = newShader.newInstance(Shaders.GRADE);
        Object gs = gradeShader;
        l.m.getValues(fxv);
        float s = fxv[Matrix.MSCALE_X], tx = fxv[Matrix.MTRANS_X], ty = fxv[Matrix.MTRANS_Y];
        uniform(gs, "res", l.w, l.h);
        uniform(gs, "time", fx.time);
        uniform(gs, "saturation", fx.saturation);
        uniform(gs, "contrast", fx.contrast);
        uniform(gs, "vignette", fx.vignette);
        uniform(gs, "shadowTint", fx.shadowTint[0], fx.shadowTint[1], fx.shadowTint[2]);
        uniform(gs, "lightTint", fx.lightTint[0], fx.lightTint[1], fx.lightTint[2]);
        uniform(gs, "lensRain", fx.lensRain);
        for (int i = 0; i < 4; i++) {
            int o = i * 4;
            boolean on = i < fx.shocks;
            uniform(gs, "shock" + i, on ? fx.shock[o] * s + tx : 0f, on ? fx.shock[o + 1] * s + ty : 0f,
                    on ? fx.shock[o + 2] * s : 0f, on ? fx.shock[o + 3] * s : 0f);
        }
        Object grade = createShaderEffect.invoke(null, gs, "scene");
        if (fx.bloom <= 0.01f) return grade;
        if (brightShader == null) brightShader = newShader.newInstance(Shaders.BRIGHT);
        Object bs = brightShader;
        uniform(bs, "threshold", fx.bloomThreshold);
        uniform(bs, "strength", fx.bloom);
        Object bright = createShaderEffect.invoke(null, bs, "scene");
        float r = Math.max(4f, l.h * 0.014f);
        Object glow = createBlurOf.invoke(null, r, r, bright, Shader.TileMode.CLAMP);
        Object lit = createBlend.invoke(null, createOffset.invoke(null, 0f, 0f), glow, blendScreen);
        return createChain.invoke(null, grade, lit);
    }

    // ------------------------------------------------------------------ lit car pictures

    private Object litShader;
    private boolean litOk = true;
    private final Paint litPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix litMatrix = new Matrix();
    private static final String[] LP = {"lp0", "lp1", "lp2", "lp3"}, LC = {"lc0", "lc1", "lc2", "lc3"};

    @Override
    public boolean imageLit(GImage img, float dx, float dy, float dw, float dh, GImage nrm, float nx, float ny, float nw,
                            float nh, CarLights lights) {
        if (!litOk || fxLevel() < FX_SHADERS) return false;
        AndroidImage ci = (AndroidImage) img, ni = (AndroidImage) nrm;
        if (ci.bitmap == null || ni.bitmap == null) return false;
        try {
            if (litShader == null) litShader = newShader.newInstance(Shaders.CAR_LIGHT);
            Object sh = litShader;
            uniform(sh, "zmid", lights.zMid);
            uniform(sh, "proj", Proj.K, Proj.H);
            uniform(sh, "view", 0f, Proj.CY, Proj.CZ);
            uniform(sh, "shine", lights.shine);
            for (int i = 0; i < CarLights.MAX; i++) {
                int o = i * 4;
                boolean on = i < lights.n;
                uniform(sh, LP[i], on ? lights.pos[o] : 0f, on ? lights.pos[o + 1] : 0f, on ? lights.pos[o + 2] : 0f,
                        on ? Math.max(1f, lights.pos[o + 3]) : 1f);
                uniform(sh, LC[i], on ? lights.col[o] : 0f, on ? lights.col[o + 1] : 0f, on ? lights.col[o + 2] : 0f,
                        on ? lights.col[o + 3] : 0f);
            }
            setInput.invoke(sh, "carColor", placed(ci, dx, dy, dw, dh));
            setInput.invoke(sh, "carNormals", placed(ni, nx, ny, nw, nh));
            litPaint.setShader((Shader) sh);
            litPaint.setAlpha(Math.round(alphaMul * 255));
            canvas.drawRect(dx, dy, dx + dw, dy + dh, litPaint);
            return true;
        } catch (Throwable e) {
            // the light program does not run here: draw the plain pictures from now on
            litOk = false;
            litPaint.setShader(null);
            return false;
        }
    }

    /** The image as a filtered shader stretched over (x, y, w, h). */
    private BitmapShader placed(AndroidImage im, float x, float y, float w, float h) throws Exception {
        if (im.shader == null) {
            im.shader = new BitmapShader(im.bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            setFilterMode.invoke(im.shader, 2); // linear
        }
        litMatrix.setScale(w / im.bitmap.getWidth(), h / im.bitmap.getHeight());
        litMatrix.postTranslate(x, y);
        im.shader.setLocalMatrix(litMatrix);
        return im.shader;
    }

    /** Miniature look: the finished picture blurred, faded in towards the top and the bottom. */
    private void tiltShift(Canvas main, FxLayer l, Fx fx) throws Exception {
        float band = fx.tiltBand * l.h, radius = Math.max(2f, fx.tiltRadius * l.h);
        if (band < 1f) return;
        if (blurred == null) {
            blurred = newNode.newInstance("tiltshift");
            mask.setXfermode(DST_IN);
        }
        if (radius != blurRadius) {
            setEffect.invoke(blurred, createBlur.invoke(null, radius, radius, Shader.TileMode.CLAMP));
            blurRadius = radius;
        }
        setPos.invoke(blurred, 0, 0, l.w, l.h);
        Canvas rec = (Canvas) beginRec.invoke(blurred, l.w, l.h);
        drawNode.invoke(rec, l.node);
        endRec.invoke(blurred);
        blurBand(main, l.w, 0, Math.min(band, l.h * 0.5f), true);
        blurBand(main, l.w, Math.max(l.h - band, l.h * 0.5f), l.h, false);
    }

    private void blurBand(Canvas c, int w, float top, float bottom, boolean fadeDown) throws Exception {
        int sc = c.saveLayer(0, top, w, bottom, null);
        c.clipRect(0, top, w, bottom);
        drawNode.invoke(c, blurred);
        int[] cols = fadeDown ? new int[]{0xFFFFFFFF, 0xB0FFFFFF, 0x40FFFFFF, 0x00FFFFFF}
                : new int[]{0x00FFFFFF, 0x40FFFFFF, 0xB0FFFFFF, 0xFFFFFFFF};
        mask.setShader(new LinearGradient(0, top, 0, bottom, cols, new float[]{0f, 0.3f, 0.65f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, top, w, bottom, mask);
        c.restoreToCount(sc);
    }

    @Override
    public de.rccars.flitzer.core.gl.GlGfx gl() {
        return null;
    }
}
