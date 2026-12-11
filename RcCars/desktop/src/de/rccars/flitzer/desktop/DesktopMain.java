package de.rccars.flitzer.desktop;

import de.rccars.flitzer.core.Game;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import java.awt.Canvas;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferStrategy;
import java.io.File;

/**
 * Playable desktop window for trying the game without a phone.
 * Arrow keys / WASD steer and drive, Enter confirms, Esc or P pauses; the mouse acts as one finger.
 */
public final class DesktopMain {
    private final Game game;
    private final Canvas canvas = new Canvas();
    private volatile boolean running = true;

    private DesktopMain() {
        DesktopPlatform platform = new DesktopPlatform(new File(System.getProperty("user.home"), ".rcflitzer.properties"));
        game = new Game(platform);
        platform.attachSynth(game.synth);
        platform.setAudioEnabled(game.settings().sound || game.settings().music);
    }

    public static void main(String[] args) {
        final DesktopMain m = new DesktopMain();
        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                m.open();
            }
        });
    }

    private static int mapKey(int code) {
        switch (code) {
            case KeyEvent.VK_LEFT:
            case KeyEvent.VK_A:
                return Game.KEY_LEFT;
            case KeyEvent.VK_RIGHT:
            case KeyEvent.VK_D:
                return Game.KEY_RIGHT;
            case KeyEvent.VK_UP:
            case KeyEvent.VK_W:
                return Game.KEY_UP;
            case KeyEvent.VK_DOWN:
            case KeyEvent.VK_S:
                return Game.KEY_DOWN;
            case KeyEvent.VK_ENTER:
            case KeyEvent.VK_SPACE:
                return Game.KEY_ENTER;
            case KeyEvent.VK_ESCAPE:
            case KeyEvent.VK_P:
                return Game.KEY_PAUSE;
            case KeyEvent.VK_BACK_SPACE:
                return Game.KEY_BACK;
            case KeyEvent.VK_SHIFT:
            case KeyEvent.VK_E:
                return Game.KEY_FIRE;
            case KeyEvent.VK_CONTROL:
            case KeyEvent.VK_T:
                return Game.KEY_TURBO;
            default:
                return 0;
        }
    }

    private void open() {
        final JFrame frame = new JFrame("RC Flitzer");
        canvas.setPreferredSize(new Dimension(1280, 640));
        canvas.setIgnoreRepaint(true);
        canvas.setFocusTraversalKeysEnabled(false);
        frame.add(canvas);
        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                running = false;
                System.exit(0);
            }
        });
        canvas.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                final int k = mapKey(e.getKeyCode());
                if (k != 0) post(k, true);
            }

            @Override
            public void keyReleased(KeyEvent e) {
                final int k = mapKey(e.getKeyCode());
                if (k != 0) post(k, false);
            }
        });
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                synchronized (game) {
                    game.touchDown(0, e.getX(), e.getY());
                }
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                synchronized (game) {
                    game.touchMove(0, e.getX(), e.getY());
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                synchronized (game) {
                    game.touchUp(0, e.getX(), e.getY());
                }
            }
        };
        canvas.addMouseListener(mouse);
        canvas.addMouseMotionListener(mouse);
        frame.setVisible(true);
        canvas.createBufferStrategy(2);
        canvas.requestFocus();
        Thread loop = new Thread(new Runnable() {
            @Override
            public void run() {
                loop();
            }
        }, "game-loop");
        loop.start();
    }

    private void post(int key, boolean down) {
        synchronized (game) {
            game.key(key, down);
        }
    }

    private void loop() {
        BufferStrategy bs = canvas.getBufferStrategy();
        long last = System.nanoTime();
        while (running) {
            long now = System.nanoTime();
            float dt = (now - last) / 1e9f;
            last = now;
            Graphics2D g2 = (Graphics2D) bs.getDrawGraphics();
            try {
                synchronized (game) {
                    game.update(dt);
                    game.render(new J2DGfx(g2, canvas.getWidth(), canvas.getHeight()), canvas.getWidth(), canvas.getHeight());
                }
            } finally {
                g2.dispose();
            }
            bs.show();
            java.awt.Toolkit.getDefaultToolkit().sync();
            long spent = System.nanoTime() - now;
            long sleep = 16_666_667L - spent;
            if (sleep > 0) {
                try {
                    Thread.sleep(sleep / 1_000_000L, (int) (sleep % 1_000_000L));
                } catch (InterruptedException e) {
                    return;
                }
            }
        }
    }
}
