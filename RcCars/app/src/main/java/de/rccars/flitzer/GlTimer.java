package de.rccars.flitzer;

import android.opengl.GLES20;
import android.opengl.GLES30;

/**
 * Times the GPU work of OpenGL frames with timer queries (GL_EXT_disjoint_timer_query): a small ring
 * of queries, read back a few frames later so nothing waits for the GPU. Only on the GL thread.
 */
final class GlTimer {
    private static final int TIME_ELAPSED = 0x88BF, GPU_DISJOINT = 0x8FBB;
    private static final int QUERY_RESULT = 0x8866, QUERY_RESULT_AVAILABLE = 0x8867;
    private final int[] ids = new int[4];
    private final boolean[] pending = new boolean[4];
    private final int[] tmp = new int[1];
    private int next;
    private boolean ok, active, checked;

    /** A new context: whether frames can be timed depends on its extensions. */
    void init() {
        ok = false;
        active = false;
        checked = false;
        next = 0;
        for (int i = 0; i < pending.length; i++) pending[i] = false;
        try {
            String ext = GLES20.glGetString(GLES20.GL_EXTENSIONS);
            if (ext != null && ext.contains("GL_EXT_disjoint_timer_query")) {
                GLES30.glGenQueries(ids.length, ids, 0);
                ok = true;
            }
        } catch (Throwable t) {
            ok = false;
        }
        GpuStats.glTimer = ok;
    }

    /** Before the frame's first GL call. */
    void begin() {
        if (!ok) return;
        collect();
        if (pending[next]) return;
        if (!checked) {
            // the first query shows whether the driver really takes the target
            for (int i = 0; i < 8 && GLES20.glGetError() != GLES20.GL_NO_ERROR; i++) {
                // clear older errors
            }
        }
        GLES30.glBeginQuery(TIME_ELAPSED, ids[next]);
        if (!checked) {
            checked = true;
            if (GLES20.glGetError() != GLES20.GL_NO_ERROR) {
                ok = false;
                GpuStats.glTimer = false;
                return;
            }
        }
        active = true;
    }

    /** After the frame's last GL call. */
    void end() {
        if (!active) return;
        active = false;
        GLES30.glEndQuery(TIME_ELAPSED);
        pending[next] = true;
        next = (next + 1) % ids.length;
    }

    private void collect() {
        for (int i = 0; i < ids.length; i++) {
            if (!pending[i]) continue;
            GLES30.glGetQueryObjectuiv(ids[i], QUERY_RESULT_AVAILABLE, tmp, 0);
            if (tmp[0] == 0) continue;
            GLES30.glGetQueryObjectuiv(ids[i], QUERY_RESULT, tmp, 0);
            pending[i] = false;
            long ns = tmp[0] & 0xFFFFFFFFL;
            // a disjoint event (clock change, power state) makes the result useless
            GLES20.glGetIntegerv(GPU_DISJOINT, tmp, 0);
            if (tmp[0] != 0) continue;
            GpuStats.glNs.addAndGet(ns);
            GpuStats.glFrames.incrementAndGet();
        }
    }
}
