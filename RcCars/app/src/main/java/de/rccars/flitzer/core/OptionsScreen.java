package de.rccars.flitzer.core;

/** Settings: sound, music, steering, steering assist, graphics quality, 3D world, shaders, miniature look and battery saver. */
final class OptionsScreen {
    private static final int BACK = 1, SOUND = 10, MUSIC = 11, STEER = 12, ASSIST = 13, QUALITY = 14, BATTERY = 15, TILT = 16, SHADERS = 17, GL3D = 18, DONE = 20, BENCH = 21;
    private static final int ROWS = 9;

    final Ui ui = new Ui();
    private final Game game;
    private float t;
    private int focus;

    OptionsScreen(Game game) {
        this.game = game;
    }

    void update(float dt) {
        t += dt;
    }

    void render(Gfx g) {
        ui.beginFrame();
        Settings st = game.settings;
        float vw = game.vw, cx = vw / 2;
        game.backdrop.draw(g, vw, Backdrop.TRACK_DUSK, 0f, null);
        Ui.backButton(g, ui, BACK);
        Ui.text(g, "OPTIONEN", cx, 74, 48, Gfx.ALIGN_CENTER, 0xFFFFD740);
        float l = cx - 400, r = cx + 400;
        Ui.panel(g, l, 100, r, 612, 0xE6F5F7FA);
        float y = 108, step = 56;
        row(g, SOUND, l + 20, y, r - 20, "Geräusche", "Motoren, Treffer, Tiere", st.sound ? "An" : "Aus", st.sound);
        y += step;
        row(g, MUSIC, l + 20, y, r - 20, "Musik", "Eigene Melodie je Strecke", st.music ? "An" : "Aus", st.music);
        y += step;
        String[] steerHelp = {"Links/Rechts-Tasten unten", "Daumen-Joystick: stufenlos lenken", "Handy neigen zum Lenken"};
        row(g, STEER, l + 20, y, r - 20, "Lenkung", steerHelp[st.steer], Settings.STEER[st.steer], true);
        y += step;
        String[] assistHelp = {"Du lenkst und bremst allein", "Sanft zur Ideallinie, bremst vor engen Kurven",
                "Hält das Auto auf Kurs – ideal für Kinder"};
        row(g, ASSIST, l + 20, y, r - 20, "Lenkhilfe", assistHelp[st.assist], Settings.ASSIST[st.assist], st.assist > 0);
        y += step;
        String[] qHelp = {"Weniger Effekte, schnellere Grafik", "Ausgewogen", "Alle Effekte, schärfste Bilder"};
        row(g, QUALITY, l + 20, y, r - 20, "Grafik", qHelp[st.quality], Settings.QUALITY[st.quality], true);
        y += step;
        int g3 = game.platform.graphics3d();
        String g3Help = g3 < 0 ? "Braucht OpenGL ES 3 – hat dieses Gerät nicht"
                : (g3 == 1 ? "Echte 3D-Welt auf dem Grafikchip" : "Vorberechnete Bilder (2,5D), schont schwache Geräte");
        row(g, GL3D, l + 20, y, r - 20, "3D-Grafik", g3Help, g3 == 1 ? "An" : "Aus", g3 == 1);
        y += step;
        String fxHelp = game.effectiveQuality() != 2 ? "Nur mit Grafik „Hoch“"
                : (game.fxLevel >= Gfx.FX_SHADERS ? "Wasserwellen, Glühen, Farbstimmung, Tropfen auf der Linse"
                : "Braucht Android 13 oder neuer");
        row(g, SHADERS, l + 20, y, r - 20, "Shader-Effekte", fxHelp, st.shaders ? "An" : "Aus", st.shaders);
        y += step;
        String tiltHelp = st.quality == 2 && !st.battery ? "Unschärfe oben und unten wie bei einem Modellfoto"
                : "Nur mit Grafik „Hoch“ (ab Android 12, sonst ohne Unschärfe)";
        row(g, TILT, l + 20, y, r - 20, "Miniatur-Look", tiltHelp, st.tiltShift ? "An" : "Aus", st.tiltShift);
        y += step;
        row(g, BATTERY, l + 20, y, r - 20, "Akkusparmodus", "30 Bilder pro Sekunde, weniger Effekte", st.battery ? "An" : "Aus",
                st.battery);
        Ui.pill(g, ui, BENCH, cx - 290, 626, cx - 20, 690, "Leistungstest", 0xFF546E7A, 0xFFFFFFFF, 26);
        Ui.pill(g, ui, DONE, cx + 20, 626, cx + 290, 690, "Fertig", 0xFF43A047, 0xFFFFFFFF, 30);
    }

    private void row(Gfx g, int id, float l, float y, float r, String label, String help, String value, boolean on) {
        float b = y + 51;
        ui.add(id, l, y, r, b);
        boolean down = ui.pressed() == id;
        boolean foc = id == ORDER[focus];
        g.setColor(down ? 0x30000000 : (foc ? 0x1E1565C0 : 0x12000000));
        g.fillRoundRect(l, y, r, b, 18);
        Ui.plainText(g, label, l + 24, y + 23, 22, Gfx.ALIGN_LEFT, 0xFF263238, true);
        Ui.plainText(g, help, l + 24, y + 43, 16, Gfx.ALIGN_LEFT, 0xFF607D8B, false);
        float pw = 190, pl = r - 14 - pw;
        int color = on ? 0xFF1565C0 : 0xFF90A4AE;
        g.setColor(down ? M.darker(color, 0.15f) : color);
        g.fillRoundRect(pl, y + 7, r - 14, b - 7, 18);
        g.setColor(0xFFFFFFFF);
        g.text(value, (pl + r - 14) / 2, y + 33, 21, Gfx.ALIGN_CENTER, true);
    }

    void click(int id) {
        Settings st = game.settings;
        switch (id) {
            case BACK:
            case DONE:
                st.save();
                game.show(Game.MENU);
                break;
            case BENCH:
                st.save();
                game.bench.open();
                break;
            case SOUND:
                game.setSound(!st.sound);
                break;
            case MUSIC:
                game.setMusic(!st.music);
                break;
            case STEER:
                st.steer = (st.steer + 1) % Settings.STEER.length;
                break;
            case ASSIST:
                st.assist = (st.assist + 1) % Settings.ASSIST.length;
                break;
            case QUALITY:
                st.quality = (st.quality + 1) % Settings.QUALITY.length;
                game.applyQuality();
                break;
            case BATTERY:
                st.battery = !st.battery;
                game.applyQuality();
                break;
            case TILT:
                st.tiltShift = !st.tiltShift;
                break;
            case SHADERS:
                st.shaders = !st.shaders;
                break;
            case GL3D: {
                int g3 = game.platform.graphics3d();
                if (g3 >= 0) game.platform.setGraphics3d(g3 == 0);
                break;
            }
            default:
                break;
        }
        if (id >= SOUND && id <= GL3D) focus = focusOf(id);
        st.save();
        game.sfx(Sfx.CLICK, 0.8f);
    }

    /** Row ids from top to bottom. */
    private static final int[] ORDER = {SOUND, MUSIC, STEER, ASSIST, QUALITY, GL3D, SHADERS, TILT, BATTERY};

    private static int focusOf(int id) {
        for (int i = 0; i < ORDER.length; i++) if (ORDER[i] == id) return i;
        return 0;
    }

    void key(int code) {
        switch (code) {
            case Game.KEY_UP:
                focus = (focus + ROWS - 1) % ROWS;
                break;
            case Game.KEY_DOWN:
                focus = (focus + 1) % ROWS;
                break;
            case Game.KEY_ENTER:
            case Game.KEY_RIGHT:
                click(ORDER[focus]);
                break;
            default:
                break;
        }
    }
}
