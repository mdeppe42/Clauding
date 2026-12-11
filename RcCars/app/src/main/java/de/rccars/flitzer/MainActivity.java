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
import android.os.HandlerThread;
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

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

/** The only activity: hosts the game view and provides platform services. */
public final class MainActivity extends Activity implements Platform, Storage, SensorEventListener, GlGameView.Failure {
    private Game game;
    /** The canvas view, or null while the OpenGL one runs. */
    private GameView view;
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
    private Object frameListener;
    private HandlerThread metricsThread;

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

        game = new Game(this);
        audio = new AndroidAudio(game.synth);
        if (glWanted()) {
            glView = new GlGameView(this, game, this);
            glActive = true;
            setContentView(glView);
            glView.requestFocus();
        } else {
            view = new GameView(this, game);
            setContentView(view);
            view.requestFocus();
        }
    }

    /** OpenGL ES 3 unless the device lacks it or it was turned off (by the player or after it failed here). */
    private boolean glWanted() {
        return prefs.getInt("gl3d", 1) != 0 && glSupported();
    }

    private boolean glSupported() {
        ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
        return am != null && am.getDeviceConfigurationInfo().reqGlEsVersion >= 0x30000;
    }

    @Override
    public int graphics3d() {
        if (!glSupported()) return -1;
        return glView != null ? 1 : 0;
    }

    @Override
    public void setGraphics3d(final boolean on) {
        // always after the current frame: the game may ask for it in the middle of drawing
        uiHandler.post(new Runnable() {
            @Override
            public void run() {
                prefs.edit().putInt("gl3d", on ? 1 : 0).apply();
                if (on == (glView != null) || (on && !glSupported())) return;
                if (on) {
                    view.pause();
                    view = null;
                    glView = new GlGameView(MainActivity.this, game, MainActivity.this);
                    glActive = true;
                    setContentView(glView);
                    glView.requestFocus();
                    hideSystemUi();
                    if (resumed) glView.resumeGame();
                } else {
                    GlGameView old = glView;
                    old.pauseGame();
                    glView = null;
                    glActive = false;
                    game.glLost();
                    view = new GameView(MainActivity.this, game);
                    setContentView(view);
                    view.requestFocus();
                    hideSystemUi();
                    if (resumed) view.resume();
                }
            }
        });
    }

    private View currentView() {
        return glView != null ? glView : view;
    }

    /** Runs r on the thread that owns the game (the GL thread while the OpenGL view runs). */
    private void onGame(Runnable r) {
        if (glView != null) glView.queueEvent(r);
        else r.run();
    }

    /** Runs r on the UI thread (platform services can be asked for from the GL thread). */
    private void onUi(Runnable r) {
        if (glView != null) runOnUiThread(r);
        else r.run();
    }

    @Override
    public void glFailed(Throwable t) {
        if (glView == null) return;
        String msg = t.getClass().getSimpleName() + ": " + t.getMessage();
        if (msg.length() > 600) msg = msg.substring(0, 600);
        prefs.edit().putInt("gl3d", 0).putString("gl_error", msg).apply();
        android.util.Log.e("RcFlitzer", "OpenGL failed", t);
        Toast.makeText(this, "3D-Grafik ausgeschaltet: " + msg, Toast.LENGTH_LONG).show();
        GlGameView old = glView;
        old.pauseGame();
        glView = null;
        glActive = false;
        game.glLost();
        view = new GameView(this, game);
        setContentView(view);
        view.requestFocus();
        hideSystemUi();
        if (resumed) view.resume();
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
        else view.resume();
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
        } else {
            game.onPause();
            view.pause();
        }
        audio.stop();
        updateTilt();
        super.onPause();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideSystemUi();
    }

    @SuppressWarnings("deprecation")
    private void hideSystemUi() {
        currentView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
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
            if (!game.back()) super.onBackPressed();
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
        if (glActive) {
            p.gpuNs = GpuStats.glTimer ? GpuStats.glNs.get() : -1;
            p.gpuFrames = GpuStats.glFrames.get();
            p.gpuTimeSource = GpuStats.glTimer ? "OpenGL-Zeitabfrage" : "";
        } else {
            p.gpuNs = GpuStats.hwuiGpu ? GpuStats.hwuiNs.get() : -1;
            p.gpuFrames = GpuStats.hwuiFrames.get();
            p.gpuTimeSource = GpuStats.hwuiGpu ? "FrameMetrics" : "";
        }
        p.gpuBusy = GpuStats.busy();
        p.gpuBusySource = GpuStats.busySource();
    }

    @Override
    public void perfTiming(final boolean on) {
        GpuStats.timing = on;
        uiHandler.post(new Runnable() {
            @Override
            public void run() {
                frameMetrics(on);
            }
        });
    }

    /**
     * GPU time of the canvas view's frames (Android 12+), through reflection because the build
     * compiles against an older Android.
     */
    private void frameMetrics(boolean on) {
        if (Build.VERSION.SDK_INT < 24) return;
        try {
            Class<?> lc = Class.forName("android.view.Window$OnFrameMetricsAvailableListener");
            if (on && frameListener == null) {
                if (metricsThread == null) {
                    metricsThread = new HandlerThread("frame-metrics");
                    metricsThread.start();
                }
                final boolean gpu = Build.VERSION.SDK_INT >= 31;
                final Method get = Class.forName("android.view.FrameMetrics").getMethod("getMetric", int.class);
                frameListener = Proxy.newProxyInstance(lc.getClassLoader(), new Class<?>[]{lc}, new InvocationHandler() {
                    @Override
                    public Object invoke(Object proxy, Method m, Object[] args) throws Throwable {
                        String n = m.getName();
                        if (n.equals("onFrameMetricsAvailable")) {
                            if (gpu && !glActive && args != null && args.length > 1) {
                                Object v = get.invoke(args[1], 12); // FrameMetrics.GPU_DURATION
                                long ns = v instanceof Long ? (Long) v : -1;
                                if (ns > 0) {
                                    GpuStats.hwuiNs.addAndGet(ns);
                                    GpuStats.hwuiFrames.incrementAndGet();
                                }
                            }
                            return null;
                        }
                        if (n.equals("hashCode")) return System.identityHashCode(proxy);
                        if (n.equals("equals")) return args != null && proxy == args[0];
                        if (n.equals("toString")) return "frame metrics";
                        return null;
                    }
                });
                Window.class.getMethod("addOnFrameMetricsAvailableListener", lc, Handler.class)
                        .invoke(getWindow(), frameListener, new Handler(metricsThread.getLooper()));
                GpuStats.hwuiGpu = gpu;
            } else if (!on && frameListener != null) {
                Window.class.getMethod("removeOnFrameMetricsAvailableListener", lc).invoke(getWindow(), frameListener);
                frameListener = null;
            }
        } catch (Throwable t) {
            frameListener = null;
            GpuStats.hwuiGpu = false;
        }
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
