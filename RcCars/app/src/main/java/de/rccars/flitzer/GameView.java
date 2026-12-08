package de.rccars.flitzer;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.view.MotionEvent;
import android.view.View;

import de.rccars.flitzer.core.Game;

/**
 * Hardware accelerated view that runs the game loop: every vsync it updates the game,
 * draws it and schedules the next frame. Touches are forwarded to the game (all on the UI thread).
 */
final class GameView extends View {
    private final Game game;
    private final AndroidGfx gfx = new AndroidGfx();
    private long last;
    private boolean running;

    GameView(Context context, Game game) {
        super(context);
        this.game = game;
        setFocusable(true);
        setFocusableInTouchMode(true);
        setKeepScreenOn(true);
    }

    void resume() {
        running = true;
        last = 0;
        postInvalidateOnAnimation();
    }

    void pause() {
        running = false;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        long now = System.nanoTime();
        float dt = last == 0 ? 1f / 60f : (now - last) / 1e9f;
        last = now;
        if (running) game.update(dt);
        gfx.setCanvas(canvas);
        game.render(gfx, getWidth(), getHeight());
        if (running) postInvalidateOnAnimation();
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        int index = e.getActionIndex();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN:
                game.touchDown(e.getPointerId(index), e.getX(index), e.getY(index));
                break;
            case MotionEvent.ACTION_MOVE:
                for (int i = 0; i < e.getPointerCount(); i++) game.touchMove(e.getPointerId(i), e.getX(i), e.getY(i));
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
                game.touchUp(e.getPointerId(index), e.getX(index), e.getY(index));
                break;
            case MotionEvent.ACTION_CANCEL:
                game.touchCancelAll();
                break;
            default:
                break;
        }
        return true;
    }
}
