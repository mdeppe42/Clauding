package de.rccars.flitzer;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;

import de.rccars.flitzer.core.GImage;
import de.rccars.flitzer.core.Gfx;

/** Bitmap backed {@link GImage}. Opaque images use RGB_565 to halve memory. */
final class AndroidImage implements GImage {
    Bitmap bitmap;
    /** The bitmap as a filtered shader, for the light program (made when first needed). */
    BitmapShader shader;
    private volatile int version;

    AndroidImage(int w, int h, boolean opaque) {
        bitmap = Bitmap.createBitmap(Math.max(1, w), Math.max(1, h), opaque ? Bitmap.Config.RGB_565 : Bitmap.Config.ARGB_8888);
    }

    @Override
    public int width() {
        Bitmap b = bitmap;
        return b == null ? 0 : b.getWidth();
    }

    @Override
    public int height() {
        Bitmap b = bitmap;
        return b == null ? 0 : b.getHeight();
    }

    @Override
    public Gfx graphics() {
        version++;
        return new AndroidGfx(new Canvas(bitmap));
    }

    @Override
    public void setPixels(int[] argb, int x, int y, int w, int h) {
        bitmap.setPixels(argb, 0, w, x, y, w, h);
        version++;
    }

    @Override
    public void getPixels(int[] argb, int x, int y, int w, int h) {
        bitmap.getPixels(argb, 0, w, x, y, w, h);
    }

    @Override
    public void finishDrawing() {
        bitmap.prepareToDraw();
        version++;
    }

    @Override
    public int version() {
        return version;
    }

    @Override
    public void dispose() {
        shader = null;
        if (bitmap != null) {
            bitmap.recycle();
            bitmap = null;
        }
    }
}
