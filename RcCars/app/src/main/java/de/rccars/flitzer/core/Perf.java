package de.rccars.flitzer.core;

/**
 * Load counters the platform reports for the benchmark. Times are totals since some fixed moment,
 * so the benchmark works with differences between two readings; -1 means "not measurable here".
 */
public final class Perf {
    /** CPU time of the whole app process (all threads), nanoseconds. */
    public long cpuNs = -1;
    /** CPU time of the calling thread (the one that runs the game), nanoseconds. */
    public long threadNs = -1;
    /** Processor cores. */
    public int cores = 1;
    /** Summed GPU time of the frames that were timed, nanoseconds, and how many frames that was. */
    public long gpuNs = -1, gpuFrames;
    /** How the GPU time is measured (empty if it is not). */
    public String gpuTimeSource = "";
    /** GPU utilisation reported by the graphics driver, 0..1, or -1. */
    public float gpuBusy = -1;
    /** Where the utilisation comes from (empty if it cannot be read). */
    public String gpuBusySource = "";
    /** Refresh rate of the display, Hz. */
    public float refreshHz = 60f;

    void copyFrom(Perf o) {
        cpuNs = o.cpuNs;
        threadNs = o.threadNs;
        cores = o.cores;
        gpuNs = o.gpuNs;
        gpuFrames = o.gpuFrames;
        gpuTimeSource = o.gpuTimeSource;
        gpuBusy = o.gpuBusy;
        gpuBusySource = o.gpuBusySource;
        refreshHz = o.refreshHz;
    }
}
