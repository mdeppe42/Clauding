package de.rccars.flitzer.core;

/** Settings: sound, music, steering, steering assist, graphics quality and battery saver. */
final class OptionsScreen {
    private static final int BACK = 1, SOUND = 10, MUSIC = 11, STEER = 12, ASSIST = 13, QUALITY = 14, BATTERY = 15, DONE = 20;
    private static final int ROWS = 6;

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
        Ui.menuBackground(g, vw, t);
        Ui.backButton(g, ui, BACK);
        Ui.text(g, "OPTIONEN", cx, 74, 48, Gfx.ALIGN_CENTER, 0xFFFFD740);
        float l = cx - 400, r = cx + 400;
        Ui.panel(g, l, 100, r, 604, 0xE6F5F7FA);
        float y = 118;
        row(g, SOUND, l + 20, y, r - 20, "Geräusche", "Motoren, Treffer, Tiere", st.sound ? "An" : "Aus", st.sound);
        y += 78;
        row(g, MUSIC, l + 20, y, r - 20, "Musik", "Eigene Melodie je Strecke", st.music ? "An" : "Aus", st.music);
        y += 78;
        String[] steerHelp = {"Links/Rechts-Tasten unten", "Daumen-Joystick: stufenlos lenken", "Handy neigen zum Lenken"};
        row(g, STEER, l + 20, y, r - 20, "Lenkung", steerHelp[st.steer], Settings.STEER[st.steer], true);
        y += 78;
        String[] assistHelp = {"Du lenkst und bremst allein", "Sanft zur Ideallinie, bremst vor engen Kurven",
                "Hält das Auto auf Kurs – ideal für Kinder"};
        row(g, ASSIST, l + 20, y, r - 20, "Lenkhilfe", assistHelp[st.assist], Settings.ASSIST[st.assist], st.assist > 0);
        y += 78;
        String[] qHelp = {"Weniger Effekte, schnellere Grafik", "Ausgewogen", "Alle Effekte, schärfste Bilder"};
        row(g, QUALITY, l + 20, y, r - 20, "Grafik", qHelp[st.quality], Settings.QUALITY[st.quality], true);
        y += 78;
        row(g, BATTERY, l + 20, y, r - 20, "Akkusparmodus", "30 Bilder pro Sekunde, weniger Effekte", st.battery ? "An" : "Aus",
                st.battery);
        Ui.pill(g, ui, DONE, cx - 130, 626, cx + 130, 690, "Fertig", 0xFF43A047, 0xFFFFFFFF, 30);
    }

    private void row(Gfx g, int id, float l, float y, float r, String label, String help, String value, boolean on) {
        float b = y + 66;
        ui.add(id, l, y, r, b);
        boolean down = ui.pressed() == id;
        boolean foc = id - SOUND == focus;
        g.setColor(down ? 0x30000000 : (foc ? 0x1E1565C0 : 0x12000000));
        g.fillRoundRect(l, y, r, b, 18);
        Ui.plainText(g, label, l + 24, y + 30, 23, Gfx.ALIGN_LEFT, 0xFF263238, true);
        Ui.plainText(g, help, l + 24, y + 54, 16, Gfx.ALIGN_LEFT, 0xFF607D8B, false);
        float pw = 190, pl = r - 14 - pw;
        int color = on ? 0xFF1565C0 : 0xFF90A4AE;
        g.setColor(down ? M.darker(color, 0.15f) : color);
        g.fillRoundRect(pl, y + 12, r - 14, b - 12, 21);
        g.setColor(0xFFFFFFFF);
        g.text(value, (pl + r - 14) / 2, y + 41, 21, Gfx.ALIGN_CENTER, true);
    }

    void click(int id) {
        Settings st = game.settings;
        switch (id) {
            case BACK:
            case DONE:
                st.save();
                game.show(Game.MENU);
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
            default:
                break;
        }
        if (id >= SOUND && id <= BATTERY) focus = id - SOUND;
        st.save();
        game.sfx(Sfx.CLICK, 0.8f);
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
                click(SOUND + focus);
                break;
            default:
                break;
        }
    }
}
