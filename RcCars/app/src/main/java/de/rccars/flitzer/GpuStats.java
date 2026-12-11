package de.rccars.flitzer;

import java.io.BufferedReader;
import java.io.FileReader;
import java.util.concurrent.atomic.AtomicLong;

/**
 * GPU figures for the performance test, filled by whichever view draws: the OpenGL view times its
 * frames with timer queries, the canvas view gets the GPU time of its frames from the system
 * (Android 12+). The driver's utilisation is read from the kernel where the device allows it.
 */
final class GpuStats {
    /** True while the test measures: the views time their frames only then. */
    static volatile boolean timing;
    /** Summed GPU time and number of timed frames of the OpenGL view. */
    static final AtomicLong glNs = new AtomicLong(), glFrames = new AtomicLong();
    /** The device times OpenGL frames (GL_EXT_disjoint_timer_query works). */
    static volatile boolean glTimer;
    /** Name of the graphics chip as OpenGL reports it, once the OpenGL view ran. */
    static volatile String renderer;
    /** Summed GPU time and number of frames of the canvas view (FrameMetrics). */
    static final AtomicLong hwuiNs = new AtomicLong(), hwuiFrames = new AtomicLong();
    /** The canvas view's GPU time is reported (Android 12+). */
    static volatile boolean hwuiGpu;

    private GpuStats() {
    }

    // ------------------------------------------------------------------ driver utilisation

    /** Kernel files that hold the GPU utilisation on common chips, with a name for the results. */
    private static final String[][] FILES = {
            {"/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage", "Adreno"},
            {"/sys/class/kgsl/kgsl-3d0/gpubusy", "Adreno"},
            {"/sys/kernel/gpu/gpu_busy", "Kernel"},
            {"/sys/class/misc/mali0/device/utilization", "Mali"},
            {"/sys/kernel/ged/hal/gpu_utilization", "MediaTek"},
            {"/sys/module/ged/parameters/gpu_loading", "MediaTek"},
    };
    /** Index of the readable file, -1 if none is, -2 before the first try. */
    private static int found = -2;

    /** GPU utilisation 0..1 from the driver, or -1 if this device does not let apps read it. */
    static synchronized float busy() {
        if (found == -1) return -1;
        if (found >= 0) {
            float v = read(found);
            if (v < 0) found = -1;
            return v;
        }
        for (int i = 0; i < FILES.length; i++) {
            float v = read(i);
            if (v >= 0) {
                found = i;
                return v;
            }
        }
        found = -1;
        return -1;
    }

    static synchronized String busySource() {
        return found >= 0 ? FILES[found][1] + ", " + FILES[found][0] : "";
    }

    private static float read(int i) {
        String line;
        try (BufferedReader r = new BufferedReader(new FileReader(FILES[i][0]), 128)) {
            line = r.readLine();
        } catch (Throwable t) {
            return -1;
        }
        if (line == null) return -1;
        long[] nums = new long[2];
        int n = 0;
        long cur = -1;
        for (int k = 0; k <= line.length() && n < 2; k++) {
            char c = k < line.length() ? line.charAt(k) : ' ';
            if (c >= '0' && c <= '9') {
                cur = (cur < 0 ? 0 : cur * 10) + (c - '0');
            } else if (cur >= 0) {
                nums[n++] = cur;
                cur = -1;
            }
        }
        if (n == 0) return -1;
        if (FILES[i][0].endsWith("gpubusy")) {
            // "busy total" of the driver's last sampling period
            if (n < 2) return -1;
            return nums[1] > 0 ? Math.min(1f, nums[0] / (float) nums[1]) : 0f;
        }
        return nums[0] <= 100 ? nums[0] / 100f : -1;
    }
}
