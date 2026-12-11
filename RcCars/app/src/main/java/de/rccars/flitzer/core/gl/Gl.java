package de.rccars.flitzer.core.gl;

import de.rccars.flitzer.core.GImage;

import java.nio.Buffer;

/**
 * The part of OpenGL ES 3.0 the game uses, so the same renderer runs on Android (GLES30) and on the
 * desktop test harness (LWJGL on Mesa). Names follow GL without the "gl" prefix; all calls must come
 * from the thread that owns the context.
 */
public interface Gl {
    int DEPTH_BUFFER_BIT = 0x100, STENCIL_BUFFER_BIT = 0x400, COLOR_BUFFER_BIT = 0x4000;
    int POINTS = 0, LINES = 1, LINE_STRIP = 3, TRIANGLES = 4, TRIANGLE_STRIP = 5, TRIANGLE_FAN = 6;
    int ZERO = 0, ONE = 1, SRC_COLOR = 0x300, ONE_MINUS_SRC_COLOR = 0x301, SRC_ALPHA = 0x302, ONE_MINUS_SRC_ALPHA = 0x303,
            DST_ALPHA = 0x304, ONE_MINUS_DST_ALPHA = 0x305, DST_COLOR = 0x306, ONE_MINUS_DST_COLOR = 0x307;
    int FUNC_ADD = 0x8006, FUNC_REVERSE_SUBTRACT = 0x800B, MIN = 0x8007, MAX = 0x8008;
    int ARRAY_BUFFER = 0x8892, ELEMENT_ARRAY_BUFFER = 0x8893, STREAM_DRAW = 0x88E0, STATIC_DRAW = 0x88E4, DYNAMIC_DRAW = 0x88E8;
    int FRONT = 0x404, BACK = 0x405, CW = 0x900, CCW = 0x901;
    int TEXTURE_2D = 0xDE1, CULL_FACE = 0xB44, BLEND = 0xBE2, DITHER = 0xBD0, STENCIL_TEST = 0xB90, DEPTH_TEST = 0xB71,
            SCISSOR_TEST = 0xC11, POLYGON_OFFSET_FILL = 0x8037, SAMPLE_ALPHA_TO_COVERAGE = 0x809E;
    int NO_ERROR = 0;
    int BYTE = 0x1400, UNSIGNED_BYTE = 0x1401, SHORT = 0x1402, UNSIGNED_SHORT = 0x1403, INT = 0x1404, UNSIGNED_INT = 0x1405,
            FLOAT = 0x1406, HALF_FLOAT = 0x140B;
    int UNSIGNED_SHORT_5_6_5 = 0x8363, UNSIGNED_INT_24_8 = 0x84FA;
    int DEPTH_COMPONENT = 0x1902, RED = 0x1903, ALPHA = 0x1906, RGB = 0x1907, RGBA = 0x1908, LUMINANCE = 0x1909, RG = 0x8227,
            R8 = 0x8229, RG8 = 0x822B, RGB8 = 0x8051, RGBA8 = 0x8058, RGB565 = 0x8D62, RGBA16F = 0x881A, R16F = 0x822D,
            R11F_G11F_B10F = 0x8C3A, DEPTH_COMPONENT16 = 0x81A5, DEPTH_COMPONENT24 = 0x81A6, DEPTH_COMPONENT32F = 0x8CAC,
            DEPTH24_STENCIL8 = 0x88F0, DEPTH_STENCIL = 0x84F9, STENCIL_INDEX8 = 0x8D48;
    int FRAGMENT_SHADER = 0x8B30, VERTEX_SHADER = 0x8B31, COMPILE_STATUS = 0x8B81, LINK_STATUS = 0x8B82;
    int NEVER = 0x200, LESS = 0x201, EQUAL = 0x202, LEQUAL = 0x203, GREATER = 0x204, NOTEQUAL = 0x205, GEQUAL = 0x206, ALWAYS = 0x207;
    int KEEP = 0x1E00, REPLACE = 0x1E01, INCR = 0x1E02, DECR = 0x1E03, INVERT = 0x150A, INCR_WRAP = 0x8507, DECR_WRAP = 0x8508;
    int NEAREST = 0x2600, LINEAR = 0x2601, NEAREST_MIPMAP_NEAREST = 0x2700, LINEAR_MIPMAP_NEAREST = 0x2701,
            NEAREST_MIPMAP_LINEAR = 0x2702, LINEAR_MIPMAP_LINEAR = 0x2703;
    int TEXTURE_MAG_FILTER = 0x2800, TEXTURE_MIN_FILTER = 0x2801, TEXTURE_WRAP_S = 0x2802, TEXTURE_WRAP_T = 0x2803,
            REPEAT = 0x2901, CLAMP_TO_EDGE = 0x812F, MIRRORED_REPEAT = 0x8370, TEXTURE_MAX_LEVEL = 0x813D;
    int TEXTURE_COMPARE_MODE = 0x884C, TEXTURE_COMPARE_FUNC = 0x884D, COMPARE_REF_TO_TEXTURE = 0x884E;
    int TEXTURE0 = 0x84C0;
    int FRAMEBUFFER = 0x8D40, READ_FRAMEBUFFER = 0x8CA8, DRAW_FRAMEBUFFER = 0x8CA9, RENDERBUFFER = 0x8D41,
            COLOR_ATTACHMENT0 = 0x8CE0, DEPTH_ATTACHMENT = 0x8D00, STENCIL_ATTACHMENT = 0x8D20,
            DEPTH_STENCIL_ATTACHMENT = 0x821A, FRAMEBUFFER_COMPLETE = 0x8CD5, COLOR = 0x1800, DEPTH = 0x1801, STENCIL = 0x1802;
    int UNPACK_ALIGNMENT = 0xCF5, PACK_ALIGNMENT = 0xD05;
    int VENDOR = 0x1F00, RENDERER = 0x1F01, VERSION = 0x1F02, SHADING_LANGUAGE_VERSION = 0x8B8C;
    int MAX_TEXTURE_SIZE = 0xD33, MAX_SAMPLES = 0x8D57, SAMPLES = 0x80A9, FRAMEBUFFER_BINDING = 0x8CA6;

    void viewport(int x, int y, int w, int h);

    void scissor(int x, int y, int w, int h);

    void enable(int cap);

    void disable(int cap);

    void clearColor(float r, float g, float b, float a);

    void clear(int mask);

    void clearDepthf(float d);

    void clearStencil(int s);

    void depthFunc(int func);

    void depthMask(boolean on);

    void colorMask(boolean r, boolean g, boolean b, boolean a);

    void blendFunc(int src, int dst);

    void blendFuncSeparate(int srcRgb, int dstRgb, int srcA, int dstA);

    void blendEquation(int mode);

    void cullFace(int face);

    void frontFace(int dir);

    void stencilFunc(int func, int ref, int mask);

    void stencilOp(int fail, int zfail, int zpass);

    void stencilMask(int mask);

    void polygonOffset(float factor, float units);

    // shaders

    int createShader(int type);

    void shaderSource(int shader, String src);

    void compileShader(int shader);

    int getShaderi(int shader, int pname);

    String getShaderInfoLog(int shader);

    int createProgram();

    void attachShader(int program, int shader);

    void bindAttribLocation(int program, int index, String name);

    void linkProgram(int program);

    int getProgrami(int program, int pname);

    String getProgramInfoLog(int program);

    void useProgram(int program);

    int getUniformLocation(int program, String name);

    void deleteShader(int shader);

    void deleteProgram(int program);

    void uniform1i(int loc, int v);

    void uniform1f(int loc, float v);

    void uniform2f(int loc, float x, float y);

    void uniform3f(int loc, float x, float y, float z);

    void uniform4f(int loc, float x, float y, float z, float w);

    void uniform3fv(int loc, int count, float[] v, int offset);

    void uniform4fv(int loc, int count, float[] v, int offset);

    void uniformMatrix4fv(int loc, int count, float[] m, int offset);

    // buffers and vertex arrays

    int genBuffer();

    void deleteBuffer(int id);

    void bindBuffer(int target, int id);

    /** Direct buffer data (position..limit bytes are not used: size gives the byte count). */
    void bufferData(int target, int size, Buffer data, int usage);

    void bufferSubData(int target, int offset, int size, Buffer data);

    int genVertexArray();

    void deleteVertexArray(int id);

    void bindVertexArray(int id);

    void enableVertexAttribArray(int index);

    void disableVertexAttribArray(int index);

    void vertexAttribPointer(int index, int size, int type, boolean normalized, int stride, int offset);

    void vertexAttribDivisor(int index, int divisor);

    void vertexAttrib4f(int index, float x, float y, float z, float w);

    void drawArrays(int mode, int first, int count);

    void drawElements(int mode, int count, int type, int offset);

    void drawArraysInstanced(int mode, int first, int count, int instances);

    void drawElementsInstanced(int mode, int count, int type, int offset, int instances);

    // textures

    int genTexture();

    void deleteTexture(int id);

    void bindTexture(int target, int id);

    void activeTexture(int unit);

    void texImage2D(int target, int level, int internalFormat, int w, int h, int format, int type, Buffer data);

    void texSubImage2D(int target, int level, int x, int y, int w, int h, int format, int type, Buffer data);

    void texParameteri(int target, int pname, int param);

    void generateMipmap(int target);

    void pixelStorei(int pname, int param);

    // framebuffers

    int genFramebuffer();

    void deleteFramebuffer(int id);

    void bindFramebuffer(int target, int id);

    void framebufferTexture2D(int target, int attachment, int texTarget, int tex, int level);

    void framebufferRenderbuffer(int target, int attachment, int rbTarget, int rb);

    int checkFramebufferStatus(int target);

    int genRenderbuffer();

    void deleteRenderbuffer(int id);

    void bindRenderbuffer(int target, int id);

    void renderbufferStorage(int target, int format, int w, int h);

    void renderbufferStorageMultisample(int target, int samples, int format, int w, int h);

    void blitFramebuffer(int sx0, int sy0, int sx1, int sy1, int dx0, int dy0, int dx1, int dy1, int mask, int filter);

    void drawBuffers(int n, int[] bufs);

    /** Tells a tiling GPU that the attachments need not be written back (a no-op where unsupported). */
    void invalidateFramebuffer(int target, int n, int[] attachments);

    void readPixels(int x, int y, int w, int h, int format, int type, Buffer data);

    int getError();

    String getString(int name);

    int getInteger(int pname);

    // platform services

    /**
     * Uploads the pixels of img into level 0 of the bound TEXTURE_2D as premultiplied RGBA8 (the
     * image's own size).
     */
    void uploadImage(GImage img);

    /** Rasterizes one character of the platform's sans serif font (bold or regular) at sizePx pixels. */
    Glyph glyph(int codepoint, float sizePx, boolean bold);
}
