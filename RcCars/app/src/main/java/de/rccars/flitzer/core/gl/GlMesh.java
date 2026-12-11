package de.rccars.flitzer.core.gl;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;

/**
 * Static triangles in GPU buffers: interleaved 32 bit words per vertex (floats and packed bytes) and
 * 32 bit indices. The CPU copy is kept so the mesh can be uploaded again after a lost context.
 * Attributes are described as (location, components, type, normalized, word offset).
 */
public final class GlMesh {
    public final int stride;           // words per vertex
    public final int[] verts;          // raw words
    public final int[] idx;
    public final int vertexCount, indexCount;
    private final int[] attrs;         // groups of 5
    private int vao, vbo, ibo, gen = -1;

    public GlMesh(int stride, int[] verts, int vertexCount, int[] idx, int indexCount, int... attrs) {
        this.stride = stride;
        this.verts = verts;
        this.vertexCount = vertexCount;
        this.idx = idx;
        this.indexCount = indexCount;
        this.attrs = attrs;
    }

    /** Uploads the mesh if this context has not got it yet. */
    public void bind(Gl gl, int generation) {
        if (gen != generation) {
            gen = generation;
            vao = gl.genVertexArray();
            vbo = gl.genBuffer();
            ibo = gl.genBuffer();
            gl.bindVertexArray(vao);
            ByteBuffer vb = ByteBuffer.allocateDirect(Math.max(4, vertexCount * stride * 4)).order(ByteOrder.nativeOrder());
            IntBuffer vi = vb.asIntBuffer();
            vi.put(verts, 0, vertexCount * stride);
            gl.bindBuffer(Gl.ARRAY_BUFFER, vbo);
            gl.bufferData(Gl.ARRAY_BUFFER, vertexCount * stride * 4, vb, Gl.STATIC_DRAW);
            ByteBuffer ib = ByteBuffer.allocateDirect(Math.max(4, indexCount * 4)).order(ByteOrder.nativeOrder());
            ib.asIntBuffer().put(idx, 0, indexCount);
            gl.bindBuffer(Gl.ELEMENT_ARRAY_BUFFER, ibo);
            gl.bufferData(Gl.ELEMENT_ARRAY_BUFFER, indexCount * 4, ib, Gl.STATIC_DRAW);
            for (int i = 0; i < attrs.length; i += 5) {
                gl.enableVertexAttribArray(attrs[i]);
                gl.vertexAttribPointer(attrs[i], attrs[i + 1], attrs[i + 2], attrs[i + 3] != 0, stride * 4, attrs[i + 4] * 4);
            }
        } else {
            gl.bindVertexArray(vao);
        }
    }

    public void draw(Gl gl) {
        if (indexCount > 0) gl.drawElements(Gl.TRIANGLES, indexCount, Gl.UNSIGNED_INT, 0);
    }

    /** Frees the GPU buffers (only for the context they were made in). */
    public void release(Gl gl, int generation) {
        if (gen == generation) {
            gl.deleteVertexArray(vao);
            gl.deleteBuffer(vbo);
            gl.deleteBuffer(ibo);
        }
        gen = -1;
    }
}
