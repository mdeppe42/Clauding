package de.rccars.flitzer;

import android.app.Activity;
import android.app.ActivityManager;
import android.widget.Toast;
import android.content.Context;
import android.content.SharedPreferences;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Vibrator;
import android.view.KeyEvent;
import android.view.Surface;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;

import de.rccars.flitzer.core.GImage;
import de.rccars.flitzer.core.Game;
import de.rccars.flitzer.core.Platform;
import de.rccars.flitzer.core.Storage;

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
        onUi(new Runnable() {
            @Override
            public void run() {
                prefs.edit().putInt("gl3d", on ? 1 : 0).apply();
                if (on == (glView != null) || (on && !glSupported())) return;
                if (on) {
                    view.pause();
                    view = null;
                    glView = new GlGameView(MainActivity.this, game, MainActivity.this);
                    setContentView(glView);
                    glView.requestFocus();
                    hideSystemUi();
                    if (resumed) glView.resumeGame();
                } else {
                    GlGameView old = glView;
                    old.pauseGame();
                    glView = null;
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
        game.glLost();
        view = new GameView(this, game);
        setContentView(view);
        view.requestFocus();
        hideSystemUi();
        if (resumed) view.resume();
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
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
