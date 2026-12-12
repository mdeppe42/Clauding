package de.rccars.flitzer.core;

import de.rccars.flitzer.core.net.Proto;

/**
 * The very first start: the player chooses a name. It is shown to the others in multiplayer games and
 * stored as the author of the own tracks. Only safe characters are accepted (see {@link Proto#nameChar}),
 * at most {@link Proto#MAX_NAME} of them.
 */
final class NameScreen {
    static final int FIELD = 1, OK = 2;
    /** What a name may hold, for the hint under the field and the error. */
    static final String RULE = "Buchstaben, Ziffern, Leerzeichen und - _ . – höchstens " + Proto.MAX_NAME + " Zeichen";

    final Ui ui = new Ui();
    private final Game game;
    private float t;
    /** The name as it will be taken (always valid or empty). */
    String name = "";
    /** Why the last input was not taken, or null. */
    private String error;
    private float shake;

    NameScreen(Game game) {
        this.game = game;
    }

    void open() {
        ui.press(-1);
        String cur = game.settings.netName;
        name = Proto.validName(cur) ? Proto.cleanName(cur) : "";
        error = null;
    }

    void update(float dt) {
        t += dt;
        shake = Math.max(0f, shake - dt);
    }

    void render(Gfx g) {
        ui.beginFrame();
        float vw = game.vw, cx = vw / 2f;
        game.backdrop.draw(g, vw, Backdrop.TRACK, 0f, null);
        Ui.text(g, "WILLKOMMEN BEI RC FLITZER", cx, 92, 44, Gfx.ALIGN_CENTER, 0xFFFFD740);
        float l = cx - 360, r = cx + 360, top = 140, bottom = 600;
        Ui.panel(g, l, top, r, bottom, 0xF2F5F7FA);
        Ui.plainText(g, "Wie heißt du?", cx, top + 64, 34, Gfx.ALIGN_CENTER, 0xFF263238, true);
        Ui.plainText(g, "Den Namen sehen die anderen im Mehrspieler,", cx, top + 104, 19, Gfx.ALIGN_CENTER, 0xFF607D8B, false);
        Ui.plainText(g, "und er steht bei den Strecken, die du baust.", cx, top + 130, 19, Gfx.ALIGN_CENTER, 0xFF607D8B, false);

        // the field: tap to type
        float dx = shake > 0 ? M.sin(shake * 60f) * 10f * shake / 0.4f : 0f;
        float fl = l + 70 + dx, fr = r - 70 + dx, ft = top + 162, fb = ft + 84;
        ui.add(FIELD, fl, ft, fr, fb);
        boolean down = ui.pressed() == FIELD;
        g.setColor(error != null ? 0xFFE53935 : 0xFF5E35B1);
        g.fillRoundRect(fl - 3, ft - 3, fr + 3, fb + 3, 22);
        g.setColor(down ? 0xFFEDE7F6 : 0xFFFFFFFF);
        g.fillRoundRect(fl, ft, fr, fb, 20);
        if (name.length() > 0) {
            float size = 40;
            while (size > 20 && g.textWidth(name, size, true) > fr - fl - 90) size -= 1;
            Ui.plainText(g, name, (fl + fr) / 2, (ft + fb) / 2 + size * 0.36f, size, Gfx.ALIGN_CENTER, 0xFF263238, true);
        } else {
            boolean blink = (int) (t * 1.6f) % 2 == 0;
            Ui.plainText(g, "Antippen und Namen eingeben" + (blink ? "" : " "), (fl + fr) / 2, (ft + fb) / 2 + 9, 26,
                    Gfx.ALIGN_CENTER, 0xFF9E9E9E, true);
        }
        Ui.pencil(g, fr - 42, (ft + fb) / 2, 2f);

        if (error != null) {
            Ui.plainText(g, error, cx, fb + 40, 19, Gfx.ALIGN_CENTER, 0xFFC62828, true);
        } else {
            Ui.plainText(g, "Erlaubt: " + RULE, cx, fb + 40, 17, Gfx.ALIGN_CENTER, 0xFF78909C, false);
        }
        Ui.plainText(g, "Ändern kannst du ihn später im Mehrspieler-Menü.", cx, fb + 68, 16, Gfx.ALIGN_CENTER, 0xFF90A4AE,
                false);

        boolean ok = name.length() > 0;
        float pulse = ok ? 1f + 0.025f * M.sin(t * 4f) : 1f;
        float bw = 300 * pulse;
        Ui.pill(g, ui, OK, cx - bw / 2, bottom - 104, cx + bw / 2, bottom - 36, "Los geht's", ok ? 0xFF43A047 : 0xFFB0BEC5,
                0xFFFFFFFF, 30);
    }

    void click(int id) {
        if (id == FIELD) {
            ask();
        } else if (id == OK) {
            if (name.length() == 0) {
                ask();
                return;
            }
            confirm();
            return;
        }
        game.sfx(Sfx.CLICK, 0.8f);
    }

    private void ask() {
        game.platform.askText("Dein Name", "Höchstens " + Proto.MAX_NAME + " Zeichen", name, new Platform.TextReply() {
            @Override
            public void text(String v) {
                answer(v);
            }
        });
    }

    /** Checks a typed name: taken if valid, else the cleaned proposal and why. */
    void answer(String v) {
        if (v == null) return;
        if (v.trim().length() == 0) {
            error = "Bitte gib einen Namen ein.";
            name = "";
        } else if (Proto.validName(v)) {
            name = Proto.cleanName(v);
            error = null;
            return;
        } else {
            name = Proto.cleanOrEmpty(v);
            error = name.length() > 0 ? "Angepasst – erlaubt sind nur " + RULE + "." : "Nur " + RULE + ".";
        }
        shake = 0.4f;
        game.sfx(Sfx.BUMP, 0.5f);
    }

    private void confirm() {
        Settings st = game.settings;
        st.netName = name;
        st.nameSet = true;
        st.save();
        game.ownTracksNamed(name);
        game.sfx(Sfx.CLICK, 0.8f);
        game.show(Game.MENU);
    }

    void key(int code) {
        if (code == Game.KEY_ENTER) click(name.length() > 0 ? OK : FIELD);
    }
}
