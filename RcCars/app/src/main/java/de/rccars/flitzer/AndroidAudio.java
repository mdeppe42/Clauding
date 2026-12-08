package de.rccars.flitzer;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Process;

import de.rccars.flitzer.core.Synth;

/** Streams the procedurally generated sound of {@link Synth} through an AudioTrack. */
final class AndroidAudio implements Runnable {
    private final Synth synth;
    private volatile boolean running;
    private Thread thread;

    AndroidAudio(Synth synth) {
        this.synth = synth;
    }

    synchronized void start() {
        if (running) return;
        running = true;
        thread = new Thread(this, "rc-audio");
        thread.start();
    }

    synchronized void stop() {
        running = false;
        Thread t = thread;
        thread = null;
        if (t != null) {
            try {
                t.join(500);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        }
    }

    @Override
    public void run() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO);
        AudioTrack track = null;
        try {
            int min = AudioTrack.getMinBufferSize(Synth.RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
            int size = Math.max(min, 4096);
            track = new AudioTrack(AudioManager.STREAM_MUSIC, Synth.RATE, AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, size, AudioTrack.MODE_STREAM);
            if (track.getState() != AudioTrack.STATE_INITIALIZED) return;
            track.play();
            short[] buf = new short[512];
            while (running) {
                synth.render(buf, buf.length);
                int w = track.write(buf, 0, buf.length);
                if (w < 0) break;
            }
            track.pause();
            track.flush();
        } catch (RuntimeException e) {
            // audio is optional: keep the game running without it
        } finally {
            if (track != null) track.release();
        }
    }
}
