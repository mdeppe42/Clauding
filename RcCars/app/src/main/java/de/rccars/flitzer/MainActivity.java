package de.rccars.flitzer;

import android.app.Activity;
import android.app.ActivityManager;
import android.widget.Toast;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Debug;
import android.os.Handler;
import android.os.Looper;
import android.os.Vibrator;
import android.view.KeyEvent;
import android.view.Surface;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;

import de.rccars.flitzer.core.GImage;
import de.rccars.flitzer.core.Game;
import de.rccars.flitzer.core.Perf;
import de.rccars.flitzer.core.Platform;
import de.rccars.flitzer.core.Storage;


/** The only activity: hosts the game view and provides platform services. */
public final class MainActivity extends Activity implements Platform, Storage, SensorEventListener, GlGameView.Failure {
    private Game game;
    /** The canvas view, or null while the OpenGL one runs. */
    /** Shown instead of the game when OpenGL ES 3 is missing or failed. */
    private View problem;
    /** The OpenGL view, or null. */
    private GlGameView glView;
    private SharedPreferences prefs;
    private AndroidAudio audio;
    private SensorManager sensors;
    private Sensor accelerometer;
    private Vibrator vibrator;
    private boolean resumed;
    private boolean audioWanted;
    private boolean tiltWanted;
    private boolean tiltRegistered;
    private float tilt;
    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    /** True while the OpenGL view runs (read by the game thread). */
    private volatile boolean glActive;
    private volatile float refreshHz = 60f;
    private AndroidNet net;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window w = getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= 28) {
            // draw behind a display cutout in landscape (LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES)
            try {
                WindowManager.LayoutParams lp = w.getAttributes();
                WindowManager.LayoutParams.class.getField("layoutInDisplayCutoutMode").setInt(lp, 1);
                w.setAttributes(lp);
            } catch (Exception ignored) {
                // not available: the system letterboxes instead
            }
        }
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        prefs = getSharedPreferences("rcflitzer", Context.MODE_PRIVATE);
        sensors = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        accelerometer = sensors != null ? sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) : null;
        vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);

        net = new AndroidNet(this, new Runnable() {
            @Override
            public void run() {
                hideSystemUi();
            }
        });
        game = new Game(this);
        audio = new AndroidAudio(game.synth);
        if (!glSupported()) {
            showProblem("RC Flitzer braucht einen Grafikchip mit OpenGL ES 3.0. Dieses Gerät bietet das nicht.");
            return;
        }
        glView = new GlGameView(this, game, this);
        glActive = true;
        setContentView(glView);
        glView.requestFocus();
    }

    private boolean glSupported() {
        ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
        return am != null && am.getDeviceConfigurationInfo().reqGlEsVersion >= 0x30000;
    }

    /** Instead of the game: a message why it cannot run here. */
    private void showProblem(String text) {
        android.widget.TextView tv = new android.widget.TextView(this);
        tv.setText(text + "\n\nZurück-Taste beendet die App.");
        tv.setTextSize(18);
        tv.setTextColor(0xFFFFFFFF);
        tv.setBackgroundColor(0xFF1B2333);
        tv.setGravity(android.view.Gravity.CENTER);
        int pad = (int) (32 * getResources().getDisplayMetrics().density);
        tv.setPadding(pad, pad, pad, pad);
        problem = tv;
        setContentView(tv);
    }

    private View currentView() {
        return glView != null ? glView : problem;
    }

    /** Runs r on the thread that owns the game (the GL thread). */
    private void onGame(Runnable r) {
        if (glView != null) glView.queueEvent(r);
    }

    /** Runs r on the UI thread (platform services can be asked for from the GL thread). */
    private void onUi(Runnable r) {
        runOnUiThread(r);
    }

    @Override
    public void glFailed(Throwable t) {
        if (glView == null) return;
        String msg = t.getClass().getSimpleName() + ": " + t.getMessage();
        if (msg.length() > 600) msg = msg.substring(0, 600);
        prefs.edit().putString("gl_error", msg).apply();
        android.util.Log.e("RcFlitzer", "OpenGL failed", t);
        GlGameView old = glView;
        old.pauseGame();
        glView = null;
        glActive = false;
        game.glLost();
        showProblem("Die 3D-Grafik ist auf diesem Gerät ausgefallen:\n" + msg
                + "\n\nBitte die App neu starten. Tritt der Fehler wieder auf, unterstützt der Grafiktreiber das Spiel nicht.");
        hideSystemUi();
    }

    @SuppressWarnings("deprecation")
    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        try {
            refreshHz = getWindowManager().getDefaultDisplay().getRefreshRate();
        } catch (RuntimeException ignored) {
            // keep 60
        }
        hideSystemUi();
        if (glView != null) glView.resumeGame();
        if (audioWanted) audio.start();
        updateTilt();
    }

    @Override
    protected void onPause() {
        resumed = false;
        if (glView != null) {
            onGame(new Runnable() {
                @Override
                public void run() {
                    game.onPause();
                }
            });
            glView.pauseGame();
        }
        audio.stop();
        updateTilt();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (net != null) net.destroy();
        // the game thread is paused by now: the connection and an own game are closed from here
        if (game != null) game.netShutdown();
        super.onDestroy();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        if (requestCode == AndroidNet.PERMISSION_REQUEST) net.permissionsAnswered();
        hideSystemUi();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideSystemUi();
    }

    @SuppressWarnings("deprecation")
    private void hideSystemUi() {
        View v = currentView();
        if (v == null) return;
        v.setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        if (glView == null) {
            super.onBackPressed();
            return;
        }
        onGame(new Runnable() {
            @Override
            public void run() {
                if (!game.back()) runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        finish();
                    }
                });
            }
        });
    }

    // ------------------------------------------------------------------ keyboard / gamepad

    private static int mapKey(int keyCode) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_A:
                return Game.KEY_LEFT;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_D:
                return Game.KEY_RIGHT;
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_W:
            case KeyEvent.KEYCODE_BUTTON_R2:
            case KeyEvent.KEYCODE_BUTTON_A:
                return Game.KEY_UP;
            case KeyEvent.KEYCODE_DPAD_DOWN:
            case KeyEvent.KEYCODE_S:
            case KeyEvent.KEYCODE_BUTTON_L2:
            case KeyEvent.KEYCODE_BUTTON_X:
                return Game.KEY_DOWN;
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_SPACE:
                return Game.KEY_ENTER;
            case KeyEvent.KEYCODE_ESCAPE:
            case KeyEvent.KEYCODE_P:
            case KeyEvent.KEYCODE_BUTTON_START:
                return Game.KEY_PAUSE;
            case KeyEvent.KEYCODE_BUTTON_B:
            case KeyEvent.KEYCODE_BUTTON_Y:
            case KeyEvent.KEYCODE_BUTTON_L1:
            case KeyEvent.KEYCODE_E:
            case KeyEvent.KEYCODE_SHIFT_LEFT:
                return Game.KEY_FIRE;
            case KeyEvent.KEYCODE_BUTTON_R1:
            case KeyEvent.KEYCODE_T:
            case KeyEvent.KEYCODE_CTRL_LEFT:
                return Game.KEY_TURBO;
            default:
                return 0;
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        final int k = mapKey(keyCode);
        if (k != 0) {
            if (event.getRepeatCount() == 0) onGame(new Runnable() {
                @Override
                public void run() {
                    game.key(k, true);
                }
            });
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        final int k = mapKey(keyCode);
        if (k != 0) {
            onGame(new Runnable() {
                @Override
                public void run() {
                    game.key(k, false);
                }
            });
            return true;
        }
        return super.onKeyUp(keyCode, event);
    }

    // ------------------------------------------------------------------ tilt steering

    private void updateTilt() {
        boolean want = resumed && tiltWanted && accelerometer != null;
        if (want && !tiltRegistered) {
            tiltRegistered = sensors.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_GAME);
        } else if (!want && tiltRegistered) {
            sensors.unregisterListener(this);
            tiltRegistered = false;
            tilt = 0;
            game.setTilt(0);
        }
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onSensorChanged(SensorEvent e) {
        float ax = e.values[0], ay = e.values[1];
        int rot = getWindowManager().getDefaultDisplay().getRotation();
        float screenX;
        switch (rot) {
            case Surface.ROTATION_90:
                screenX = -ay;
                break;
            case Surface.ROTATION_180:
                screenX = -ax;
                break;
            case Surface.ROTATION_270:
                screenX = ay;
                break;
            default:
                screenX = ax;
                break;
        }
        // full steering at about 25 degrees of tilt, small dead zone in the middle
        float raw = -screenX / (SensorManager.GRAVITY_EARTH * 0.42f);
        if (Math.abs(raw) < 0.06f) raw = 0;
        tilt += (raw - tilt) * 0.35f;
        game.setTilt(Math.max(-1f, Math.min(1f, tilt)));
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
    }

    // ------------------------------------------------------------------ Platform

    @Override
    public GImage createImage(int w, int h, boolean opaque) {
        return new AndroidImage(w, h, opaque);
    }

    @Override
    public Storage storage() {
        return this;
    }

    @Override
    public void setAudioEnabled(final boolean on) {
        onUi(new Runnable() {
            @Override
            public void run() {
                audioWanted = on;
                if (audio == null) return;
                if (on && resumed) audio.start();
                else if (!on) audio.stop();
            }
        });
    }

    @Override
    public void setTiltEnabled(final boolean on) {
        onUi(new Runnable() {
            @Override
            public void run() {
                tiltWanted = on;
                if (sensors != null) updateTilt();
            }
        });
    }

    @SuppressWarnings("deprecation")
    @Override
    public void vibrate(int millis) {
        try {
            if (vibrator != null && vibrator.hasVibrator()) vibrator.vibrate(millis);
        } catch (RuntimeException ignored) {
            // vibration is optional
        }
    }

    @Override
    public void quit() {
        onUi(new Runnable() {
            @Override
            public void run() {
                finish();
            }
        });
    }

    // ------------------------------------------------------------------ performance test

    @Override
    public void perf(Perf p) {
        p.cpuNs = android.os.Process.getElapsedCpuTime() * 1000000L;
        long th = Debug.threadCpuTimeNanos();
        p.threadNs = th > 0 ? th : -1;
        p.cores = Runtime.getRuntime().availableProcessors();
        p.refreshHz = refreshHz;
        p.gpuNs = glActive && GpuStats.glTimer ? GpuStats.glNs.get() : -1;
        p.gpuFrames = GpuStats.glFrames.get();
        p.gpuTimeSource = GpuStats.glTimer ? "OpenGL-Zeitabfrage" : "";
        p.gpuBusy = GpuStats.busy();
        p.gpuBusySource = GpuStats.busySource();
    }

    @Override
    public void perfTiming(boolean on) {
        GpuStats.timing = on;
    }

    @SuppressWarnings("deprecation")
    @Override
    public String deviceInfo() {
        StringBuilder sb = new StringBuilder();
        String maker = Build.MANUFACTURER == null ? "" : Build.MANUFACTURER;
        String model = Build.MODEL == null ? "" : Build.MODEL;
        if (maker.length() > 0 && !model.toLowerCase().startsWith(maker.toLowerCase())) {
            sb.append(Character.toUpperCase(maker.charAt(0))).append(maker.substring(1)).append(' ');
        }
        sb.append(model).append(" · Android ").append(Build.VERSION.RELEASE);
        if (Build.VERSION.SDK_INT >= 31) {
            try {
                Object soc = Build.class.getField("SOC_MODEL").get(null);
                if (soc != null && soc.toString().length() > 0 && !soc.toString().equals("unknown")) sb.append(" · ").append(soc);
            } catch (Throwable ignored) {
                // not reported
            }
        }
        sb.append(" · ").append(Runtime.getRuntime().availableProcessors()).append(" Kerne");
        String r = GpuStats.renderer;
        if (r != null && r.length() > 0) sb.append(" · ").append(r);
        return sb.toString();
    }

    @Override
    public void share(final String subject, final String text) {
        uiHandler.post(new Runnable() {
            @Override
            public void run() {
                try {
                    Intent send = new Intent(Intent.ACTION_SEND);
                    send.setType("text/plain");
                    send.putExtra(Intent.EXTRA_SUBJECT, subject);
                    send.putExtra(Intent.EXTRA_TEXT, text);
                    startActivity(Intent.createChooser(send, "Ergebnis teilen"));
                } catch (RuntimeException e) {
                    Toast.makeText(MainActivity.this, "Teilen geht hier nicht: " + e.getMessage(), Toast.LENGTH_LONG).show();
                }
            }
        });
    }

    // ------------------------------------------------------------------ multiplayer

    @Override
    public void netLock(boolean on) {
        net.lock(on);
    }

    @Override
    public void askText(String title, String hint, String initial, final TextReply reply) {
        net.askText(title, hint, initial, new TextReply() {
            @Override
            public void text(final String s) {
                onGame(new Runnable() {
                    @Override
                    public void run() {
                        reply.text(s);
                    }
                });
            }
        });
    }

    @Override
    public void wifiDirect(boolean on, final WifiReply reply) {
        net.wifiDirect(on, reply == null ? null : new WifiReply() {
            @Override
            public void group(final String name, final String password, final String error) {
                onGame(new Runnable() {
                    @Override
                    public void run() {
                        reply.group(name, password, error);
                    }
                });
            }
        });
    }

    // ------------------------------------------------------------------ Storage

    @Override
    public int getInt(String key, int def) {
        return prefs.getInt(key, def);
    }

    @Override
    public void putInt(String key, int value) {
        prefs.edit().putInt(key, value).apply();
    }

    @Override
    public String getString(String key, String def) {
        return prefs.getString(key, def);
    }

    @Override
    public void putString(String key, String value) {
        prefs.edit().putString(key, value).apply();
    }
}
