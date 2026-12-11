package de.rccars.flitzer.desktop;

import de.rccars.flitzer.core.GImage;
import de.rccars.flitzer.core.Perf;
import de.rccars.flitzer.core.Platform;
import de.rccars.flitzer.core.Storage;
import de.rccars.flitzer.core.Synth;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.Properties;

/** Platform services for the desktop: Java2D images, a properties file and Java Sound. */
public final class DesktopPlatform implements Platform, Storage {
    private final Properties props = new Properties();
    private final File file;
    private Synth synth;
    private volatile boolean audioOn;
    private Thread audioThread;

    public DesktopPlatform(File storageFile) {
        this.file = storageFile;
        if (file != null && file.exists()) {
            try (FileInputStream in = new FileInputStream(file)) {
                props.load(in);
            } catch (Exception ignored) {
                // start with defaults
            }
        }
    }

    /** Enables real audio output through Java Sound (only for the interactive window). */
    public void attachSynth(Synth s) {
        synth = s;
    }

    @Override
    public GImage createImage(int w, int h, boolean opaque) {
        return new J2DImage(w, h, opaque);
    }

    @Override
    public Storage storage() {
        return this;
    }

    @Override
    public void setAudioEnabled(boolean on) {
        audioOn = on;
        if (on && synth != null && audioThread == null) {
            audioThread = new Thread(new Runnable() {
                @Override
                public void run() {
                    audioLoop();
                }
            }, "audio");
            audioThread.setDaemon(true);
            audioThread.start();
        }
    }

    private void audioLoop() {
        try {
            AudioFormat fmt = new AudioFormat(Synth.RATE, 16, 1, true, false);
            SourceDataLine line = AudioSystem.getSourceDataLine(fmt);
            line.open(fmt, 4096);
            line.start();
            short[] buf = new short[512];
            byte[] bytes = new byte[1024];
            while (true) {
                if (audioOn) synth.render(buf, buf.length);
                else java.util.Arrays.fill(buf, (short) 0);
                for (int i = 0; i < buf.length; i++) {
                    bytes[i * 2] = (byte) buf[i];
                    bytes[i * 2 + 1] = (byte) (buf[i] >> 8);
                }
                line.write(bytes, 0, bytes.length);
            }
        } catch (Exception e) {
            System.err.println("No audio: " + e);
        }
    }

    @Override
    public void setTiltEnabled(boolean on) {
    }

    @Override
    public void vibrate(int millis) {
    }

    @Override
    public void quit() {
        System.exit(0);
    }

    @Override
    public int getInt(String key, int def) {
        String v = props.getProperty(key);
        if (v == null) return def;
        try {
            return Integer.parseInt(v);
        } catch (NumberFormatException e) {
            return def;
        }
    }

    @Override
    public void putInt(String key, int value) {
        putString(key, Integer.toString(value));
    }

    @Override
    public String getString(String key, String def) {
        return props.getProperty(key, def);
    }

    @Override
    public void putString(String key, String value) {
        props.setProperty(key, value);
        if (file == null) return;
        try (FileOutputStream out = new FileOutputStream(file)) {
            props.store(out, "RC Flitzer");
        } catch (Exception ignored) {
            // not critical
        }
    }

    /** Where {@link #share} saves the text. */
    public File shareFile = new File("bench-ergebnis.txt");

    @Override
    public void perf(Perf p) {
        try {
            java.lang.management.OperatingSystemMXBean os = java.lang.management.ManagementFactory.getOperatingSystemMXBean();
            p.cpuNs = os instanceof com.sun.management.OperatingSystemMXBean
                    ? ((com.sun.management.OperatingSystemMXBean) os).getProcessCpuTime() : -1;
        } catch (Throwable t) {
            p.cpuNs = -1;
        }
        java.lang.management.ThreadMXBean tm = java.lang.management.ManagementFactory.getThreadMXBean();
        p.threadNs = tm.isCurrentThreadCpuTimeSupported() ? tm.getCurrentThreadCpuTime() : -1;
        p.cores = Runtime.getRuntime().availableProcessors();
        p.gpuNs = -1;
        p.gpuFrames = 0;
        p.gpuTimeSource = "";
        p.gpuBusy = -1;
        p.gpuBusySource = "";
        p.refreshHz = 60f;
    }

    @Override
    public void perfTiming(boolean on) {
    }

    /** Name of the OpenGL renderer, set by tools that draw with it. */
    public String renderer;

    @Override
    public String deviceInfo() {
        return "Desktop · " + System.getProperty("os.name") + " · Java " + System.getProperty("java.version") + " · "
                + Runtime.getRuntime().availableProcessors() + " Kerne" + (renderer != null ? " · " + renderer : "");
    }

    @Override
    public void netLock(boolean on) {
    }

    /** Answers for {@link #askText} in tests and headless runs (null: keep the initial text). */
    public final java.util.ArrayDeque<String> textAnswers = new java.util.ArrayDeque<String>();

    @Override
    public void askText(String title, String hint, String initial, TextReply reply) {
        if (!textAnswers.isEmpty()) {
            reply.text(textAnswers.poll());
            return;
        }
        if (java.awt.GraphicsEnvironment.isHeadless()) {
            reply.text(initial);
            return;
        }
        Object s = javax.swing.JOptionPane.showInputDialog(null, hint == null ? title : hint, title,
                javax.swing.JOptionPane.QUESTION_MESSAGE, null, null, initial);
        reply.text(s == null ? null : s.toString());
    }

    @Override
    public void wifiDirect(boolean on, WifiReply reply) {
        if (on && reply != null) reply.group(null, null, "Wi-Fi Direct gibt es nur auf dem Handy.");
    }

    @Override
    public void share(String subject, String text) {
        try (FileOutputStream out = new FileOutputStream(shareFile)) {
            out.write(text.getBytes("UTF-8"));
            System.out.println("shared to " + shareFile.getAbsolutePath());
        } catch (Exception e) {
            System.err.println("share failed: " + e);
        }
    }
}
