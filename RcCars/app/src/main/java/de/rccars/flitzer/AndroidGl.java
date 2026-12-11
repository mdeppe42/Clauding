package de.rccars.flitzer;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.opengl.GLES20;
import android.opengl.GLES30;
import android.opengl.GLUtils;

import de.rccars.flitzer.core.GImage;
import de.rccars.flitzer.core.gl.Gl;
import de.rccars.flitzer.core.gl.Glyph;

import java.nio.Buffer;
import java.nio.ByteBuffer;

/** {@link Gl} on Android's GLES30 bindings. */
final class AndroidGl implements Gl {
    private final int[] one = new int[1];
    private final Paint glyphPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Rect bounds = new Rect();

    AndroidGl() {
        glyphPaint.setColor(0xFFFFFFFF);
    }

    @Override public void viewport(int x, int y, int w, int h) { GLES30.glViewport(x, y, w, h); }
    @Override public void scissor(int x, int y, int w, int h) { GLES30.glScissor(x, y, w, h); }
    @Override public void enable(int cap) { GLES30.glEnable(cap); }
    @Override public void disable(int cap) { GLES30.glDisable(cap); }
    @Override public void clearColor(float r, float g, float b, float a) { GLES30.glClearColor(r, g, b, a); }
    @Override public void clear(int mask) { GLES30.glClear(mask); }
    @Override public void clearDepthf(float d) { GLES30.glClearDepthf(d); }
    @Override public void clearStencil(int s) { GLES30.glClearStencil(s); }
    @Override public void depthFunc(int func) { GLES30.glDepthFunc(func); }
    @Override public void depthMask(boolean on) { GLES30.glDepthMask(on); }
    @Override public void colorMask(boolean r, boolean g, boolean b, boolean a) { GLES30.glColorMask(r, g, b, a); }
    @Override public void blendFunc(int src, int dst) { GLES30.glBlendFunc(src, dst); }
    @Override public void blendFuncSeparate(int a, int b, int c, int d) { GLES30.glBlendFuncSeparate(a, b, c, d); }
    @Override public void blendEquation(int mode) { GLES30.glBlendEquation(mode); }
    @Override public void cullFace(int face) { GLES30.glCullFace(face); }
    @Override public void frontFace(int dir) { GLES30.glFrontFace(dir); }
    @Override public void stencilFunc(int func, int ref, int mask) { GLES30.glStencilFunc(func, ref, mask); }
    @Override public void stencilOp(int fail, int zfail, int zpass) { GLES30.glStencilOp(fail, zfail, zpass); }
    @Override public void stencilMask(int mask) { GLES30.glStencilMask(mask); }
    @Override public void polygonOffset(float factor, float units) { GLES30.glPolygonOffset(factor, units); }

    @Override public int createShader(int type) { return GLES30.glCreateShader(type); }
    @Override public void shaderSource(int shader, String src) { GLES30.glShaderSource(shader, src); }
    @Override public void compileShader(int shader) { GLES30.glCompileShader(shader); }

    @Override
    public int getShaderi(int shader, int pname) {
        GLES30.glGetShaderiv(shader, pname, one, 0);
        return one[0];
    }

    @Override public String getShaderInfoLog(int shader) { return GLES30.glGetShaderInfoLog(shader); }
    @Override public int createProgram() { return GLES30.glCreateProgram(); }
    @Override public void attachShader(int program, int shader) { GLES30.glAttachShader(program, shader); }
    @Override public void bindAttribLocation(int program, int index, String name) { GLES30.glBindAttribLocation(program, index, name); }
    @Override public void linkProgram(int program) { GLES30.glLinkProgram(program); }

    @Override
    public int getProgrami(int program, int pname) {
        GLES30.glGetProgramiv(program, pname, one, 0);
        return one[0];
    }

    @Override public String getProgramInfoLog(int program) { return GLES30.glGetProgramInfoLog(program); }
    @Override public void useProgram(int program) { GLES30.glUseProgram(program); }
    @Override public int getUniformLocation(int program, String name) { return GLES30.glGetUniformLocation(program, name); }
    @Override public void deleteShader(int shader) { GLES30.glDeleteShader(shader); }
    @Override public void deleteProgram(int program) { GLES30.glDeleteProgram(program); }
    @Override public void uniform1i(int loc, int v) { GLES30.glUniform1i(loc, v); }
    @Override public void uniform1f(int loc, float v) { GLES30.glUniform1f(loc, v); }
    @Override public void uniform2f(int loc, float x, float y) { GLES30.glUniform2f(loc, x, y); }
    @Override public void uniform3f(int loc, float x, float y, float z) { GLES30.glUniform3f(loc, x, y, z); }
    @Override public void uniform4f(int loc, float x, float y, float z, float w) { GLES30.glUniform4f(loc, x, y, z, w); }
    @Override public void uniform3fv(int loc, int count, float[] v, int offset) { GLES30.glUniform3fv(loc, count, v, offset); }
    @Override public void uniform4fv(int loc, int count, float[] v, int offset) { GLES30.glUniform4fv(loc, count, v, offset); }
    @Override public void uniformMatrix4fv(int loc, int count, float[] m, int offset) { GLES30.glUniformMatrix4fv(loc, count, false, m, offset); }

    @Override
    public int genBuffer() {
        GLES30.glGenBuffers(1, one, 0);
        return one[0];
    }

    @Override
    public void deleteBuffer(int id) {
        one[0] = id;
        GLES30.glDeleteBuffers(1, one, 0);
    }

    @Override public void bindBuffer(int target, int id) { GLES30.glBindBuffer(target, id); }
    @Override public void bufferData(int target, int size, Buffer data, int usage) { GLES30.glBufferData(target, size, data, usage); }
    @Override public void bufferSubData(int target, int offset, int size, Buffer data) { GLES30.glBufferSubData(target, offset, size, data); }

    @Override
    public int genVertexArray() {
        GLES30.glGenVertexArrays(1, one, 0);
        return one[0];
    }

    @Override
    public void deleteVertexArray(int id) {
        one[0] = id;
        GLES30.glDeleteVertexArrays(1, one, 0);
    }

    @Override public void bindVertexArray(int id) { GLES30.glBindVertexArray(id); }
    @Override public void enableVertexAttribArray(int index) { GLES30.glEnableVertexAttribArray(index); }
    @Override public void disableVertexAttribArray(int index) { GLES30.glDisableVertexAttribArray(index); }

    @Override
    public void vertexAttribPointer(int index, int size, int type, boolean normalized, int stride, int offset) {
        GLES30.glVertexAttribPointer(index, size, type, normalized, stride, offset);
    }

    @Override public void vertexAttribDivisor(int index, int divisor) { GLES30.glVertexAttribDivisor(index, divisor); }
    @Override public void vertexAttrib4f(int index, float x, float y, float z, float w) { GLES30.glVertexAttrib4f(index, x, y, z, w); }
    @Override public void drawArrays(int mode, int first, int count) { GLES30.glDrawArrays(mode, first, count); }
    @Override public void drawElements(int mode, int count, int type, int offset) { GLES30.glDrawElements(mode, count, type, offset); }
    @Override public void drawArraysInstanced(int mode, int first, int count, int n) { GLES30.glDrawArraysInstanced(mode, first, count, n); }
    @Override public void drawElementsInstanced(int mode, int count, int type, int offset, int n) { GLES30.glDrawElementsInstanced(mode, count, type, offset, n); }

    @Override
    public int genTexture() {
        GLES30.glGenTextures(1, one, 0);
        return one[0];
    }

    @Override
    public void deleteTexture(int id) {
        one[0] = id;
        GLES30.glDeleteTextures(1, one, 0);
    }

    @Override public void bindTexture(int target, int id) { GLES30.glBindTexture(target, id); }
    @Override public void activeTexture(int unit) { GLES30.glActiveTexture(unit); }

    @Override
    public void texImage2D(int target, int level, int ifmt, int w, int h, int fmt, int type, Buffer data) {
        GLES30.glTexImage2D(target, level, ifmt, w, h, 0, fmt, type, data);
    }

    @Override
    public void texSubImage2D(int target, int level, int x, int y, int w, int h, int fmt, int type, Buffer data) {
        GLES30.glTexSubImage2D(target, level, x, y, w, h, fmt, type, data);
    }

    @Override public void texParameteri(int target, int pname, int param) { GLES30.glTexParameteri(target, pname, param); }
    @Override public void generateMipmap(int target) { GLES30.glGenerateMipmap(target); }
    @Override public void pixelStorei(int pname, int param) { GLES30.glPixelStorei(pname, param); }

    @Override
    public int genFramebuffer() {
        GLES30.glGenFramebuffers(1, one, 0);
        return one[0];
    }

    @Override
    public void deleteFramebuffer(int id) {
        one[0] = id;
        GLES30.glDeleteFramebuffers(1, one, 0);
    }

    @Override public void bindFramebuffer(int target, int id) { GLES30.glBindFramebuffer(target, id); }
    @Override public void framebufferTexture2D(int target, int att, int tt, int tex, int level) { GLES30.glFramebufferTexture2D(target, att, tt, tex, level); }
    @Override public void framebufferRenderbuffer(int target, int att, int rbt, int rb) { GLES30.glFramebufferRenderbuffer(target, att, rbt, rb); }
    @Override public int checkFramebufferStatus(int target) { return GLES30.glCheckFramebufferStatus(target); }

    @Override
    public int genRenderbuffer() {
        GLES30.glGenRenderbuffers(1, one, 0);
        return one[0];
    }

    @Override
    public void deleteRenderbuffer(int id) {
        one[0] = id;
        GLES30.glDeleteRenderbuffers(1, one, 0);
    }

    @Override public void bindRenderbuffer(int target, int id) { GLES30.glBindRenderbuffer(target, id); }
    @Override public void renderbufferStorage(int target, int fmt, int w, int h) { GLES30.glRenderbufferStorage(target, fmt, w, h); }
    @Override public void renderbufferStorageMultisample(int target, int s, int fmt, int w, int h) { GLES30.glRenderbufferStorageMultisample(target, s, fmt, w, h); }

    @Override
    public void blitFramebuffer(int sx0, int sy0, int sx1, int sy1, int dx0, int dy0, int dx1, int dy1, int mask, int filter) {
        GLES30.glBlitFramebuffer(sx0, sy0, sx1, sy1, dx0, dy0, dx1, dy1, mask, filter);
    }

    @Override public void drawBuffers(int n, int[] bufs) { GLES30.glDrawBuffers(n, bufs, 0); }

    @Override
    public void invalidateFramebuffer(int target, int n, int[] att) {
        GLES30.glInvalidateFramebuffer(target, n, att, 0);
    }

    @Override public void readPixels(int x, int y, int w, int h, int fmt, int type, Buffer data) { GLES30.glReadPixels(x, y, w, h, fmt, type, data); }
    @Override public int getError() { return GLES30.glGetError(); }
    @Override public String getString(int name) { return GLES30.glGetString(name); }

    @Override
    public int getInteger(int pname) {
        GLES30.glGetIntegerv(pname, one, 0);
        return one[0];
    }

    // ------------------------------------------------------------------ platform services

    @Override
    public void uploadImage(GImage img) {
        Bitmap b = ((AndroidImage) img).bitmap;
        if (b == null) return;
        GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT, 1);
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, b, 0);
        GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT, 4);
    }

    @Override
    public Glyph glyph(int codepoint, float sizePx, boolean bold) {
        glyphPaint.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        glyphPaint.setTextSize(sizePx);
        String s = new String(Character.toChars(codepoint));
        Glyph g = new Glyph();
        g.advance = glyphPaint.measureText(s);
        glyphPaint.getTextBounds(s, 0, s.length(), bounds);
        if (bounds.width() <= 0 || bounds.height() <= 0 || Character.isWhitespace(codepoint)) return g;
        int pad = 2;
        int w = bounds.width() + 2 * pad, h = bounds.height() + 2 * pad;
        Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ALPHA_8);
        Canvas c = new Canvas(bm);
        c.drawText(s, pad - bounds.left, pad - bounds.top, glyphPaint);
        int stride = bm.getRowBytes();
        ByteBuffer buf = ByteBuffer.allocate(stride * h);
        bm.copyPixelsToBuffer(buf);
        bm.recycle();
        g.alpha = new byte[w * h];
        byte[] src = buf.array();
        for (int y = 0; y < h; y++) System.arraycopy(src, y * stride, g.alpha, y * w, w);
        g.w = w;
        g.h = h;
        g.left = bounds.left - pad;
        g.top = bounds.top - pad;
        return g;
    }
}
