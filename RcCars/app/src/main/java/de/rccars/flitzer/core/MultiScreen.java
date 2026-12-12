package de.rccars.flitzer.core;

import de.rccars.flitzer.core.net.Discovery;
import de.rccars.flitzer.core.net.Proto;

import java.util.List;

/**
 * Multiplayer: how to meet (the same Wi-Fi, a network without a router, a server), the list of rooms on a
 * server, and the room (lobby) with the players and the race the host sets up.
 */
final class MultiScreen {
    static final int BACK = 1, NAME = 2, HOST_LAN = 3, JOIN_IP = 4, WIFI = 5, SERVER_ADDR = 6, CONNECT = 7,
            CANCEL = 8, CREATE = 9, CODE = 10, DISCONNECT = 11, LEAVE = 12, CAR = 13, START = 14, TRACK_PREV = 15,
            TRACK_NEXT = 16, VARIANT = 17, WEATHER = 18, LAPS = 19, AI = 20, DIFF = 21, ITEMS = 22, SHARE_PAGE = 23,
            TUNE_PAGE = 24, TUNING = 25, SAVE_TRACK = 26, DONE = 27, OWN_PREV = 28, OWN_NEXT = 29, OTHER_PREV = 30,
            OTHER_NEXT = 31, FOUND = 40, ROOM = 60, OWN_SHARE = 100, OWN_SAVE = 120, OTHER_SAVE = 140, TUNE_MINUS = 160,
            TUNE_PLUS = 170;
    /** The pages of the room: the lobby, the tracks to share, the own multiplayer tuning. */
    private static final int LOBBY = 0, SHARES = 1, TUNE = 2;
    private static final int ROWS = 5;
    private static final int[] LAPS_CHOICE = {2, 3, 4, 5};
    /** The screen is laid out for at least this width and drawn smaller on narrower screens. */
    private static final float MIN_W = 1240f;

    final Ui ui = new Ui();
    private final Game game;
    private float t;
    /** Lists as they were drawn (a tap means what was on the screen). */
    private List<Discovery.Found> shownFound;
    private final java.util.ArrayList<TrackLib.Entry> shownOwn = new java.util.ArrayList<TrackLib.Entry>();
    private final java.util.ArrayList<NetPlay.Share> shownOther = new java.util.ArrayList<NetPlay.Share>();
    private int page, ownPage, otherPage;
    /** The tuning page was opened from the car menu (it goes back there). */
    private boolean tuneFromMenu;

    MultiScreen(Game game) {
        this.game = game;
    }

    void open() {
        ui.press(-1);
        page = LOBBY;
        tuneFromMenu = false;
    }

    /** Opens the page of the own multiplayer tuning (from the car menu: it returns there). */
    void openTuning(boolean fromMenu) {
        game.show(Game.MULTI);
        page = TUNE;
        tuneFromMenu = fromMenu;
    }

    /** Leaves a page of the room (or the tuning page opened from the menu). */
    private void pageDone() {
        page = LOBBY;
        if (tuneFromMenu) {
            tuneFromMenu = false;
            game.show(Game.MENU);
        }
    }

    private NetPlay net() {
        return game.net;
    }

    void update(float dt) {
        t += dt;
        NetPlay n = net();
        n.searchLan(n.client == null || n.kind == NetPlay.LAN_JOIN && !n.inRoom);
    }

    // ------------------------------------------------------------------ drawing

    void render(Gfx g) {
        game.ensureThumbs(Math.round(400 * MenuScreen.FLIGHT_ZOOM * M.clamp(game.scale, 1f, 2f)));
        ui.beginFrame();
        float vw = game.vw;
        game.backdrop.draw(g, vw, Backdrop.TRACK_DUSK, 0.3f, null);
        float k = Math.min(1f, vw / MIN_W);
        float w = vw / k;
        float oy = (Game.VH - Game.VH * k) / 2f;
        ui.ox = 0;
        ui.oy = oy;
        ui.k = k;
        g.save();
        g.translate(0, oy);
        g.scale(k, k);
        float cx = w / 2f;
        NetPlay n = net();
        Ui.backButton(g, ui, BACK);
        if (!n.inRoom && page == SHARES) page = LOBBY;
        if (page == SHARES) sharePage(g, n, cx);
        else if (page == TUNE) tunePage(g, n, cx);
        else if (n.inRoom) lobby(g, n, cx);
        else if (n.online() && n.kind == NetPlay.SERVER) rooms(g, n, cx);
        else home(g, n, cx);
        if (n.connecting() || n.online() && !n.inRoom && n.kind != NetPlay.SERVER) connecting(g, n, cx, w);
        message(g, n, cx);
        g.restore();
        ui.ox = 0;
        ui.oy = 0;
        ui.k = 1f;
    }

    private void message(Gfx g, NetPlay n, float cx) {
        if (n.message == null || n.messageT <= 0) return;
        float a = M.clamp(n.messageT * 2f, 0f, 1f);
        float tw = g.textWidth(n.message, 20, true) + 50;
        float y = 704;
        g.setColor(M.alpha(n.messageError ? 0xEEB71C1C : 0xEE263238, a));
        g.fillRoundRect(cx - tw / 2, y - 26, cx + tw / 2, y + 10, 18);
        Ui.plainText(g, n.message, cx, y - 1, 20, Gfx.ALIGN_CENTER, M.alpha(0xFFFFFFFF, a), true);
    }

    // ------------------------------------------------------------------ first page: how to meet

    private void home(Gfx g, NetPlay n, float cx) {
        Ui.text(g, "MEHRSPIELER", cx, 64, 44, Gfx.ALIGN_CENTER, 0xFFFFD740);
        g.setColor(0x40000000);
        g.fillRoundRect(cx - 268, 94, cx + 272, 144, 25);
        g.setColor(0xF2F5F7FA);
        g.fillRoundRect(cx - 270, 90, cx + 270, 140, 25);
        Ui.valueRow(g, ui, NAME, cx - 270, 90, cx + 270, 140, "Dein Name", n.playerName(), 0xFF5E35B1);
        float cw = 380, gap = 20, top = 162, bottom = 668;
        float x = cx - (cw * 3 + gap * 2) / 2;
        lanCard(g, n, x, top, x + cw, bottom);
        x += cw + gap;
        wifiCard(g, n, x, top, x + cw, bottom);
        x += cw + gap;
        serverCard(g, n, x, top, x + cw, bottom);
    }

    private void cardFrame(Gfx g, float l, float top, float r, float bottom, int col, String title, String sub) {
        Ui.panel(g, l, top, r, bottom, 0xF2F5F7FA);
        g.linearGradient(0, top, M.mix(col, 0xFFFFFFFF, 0.25f), 0, top + 76, col);
        g.fillRoundRect(l, top, r, top + 76, 22);
        g.fillRect(l, top + 50, r, top + 76);
        Ui.plainText(g, title, (l + r) / 2, top + 38, 26, Gfx.ALIGN_CENTER, 0xFFFFFFFF, true);
        Ui.plainText(g, sub, (l + r) / 2, top + 62, 16, Gfx.ALIGN_CENTER, 0xDDFFFFFF, false);
    }

    private void lines(Gfx g, String[] lines, float x, float y, float size, int col) {
        for (int i = 0; i < lines.length; i++) {
            Ui.plainText(g, lines[i], x, y + i * (size + 6), size, Gfx.ALIGN_CENTER, col, false);
        }
    }

    private void lanCard(Gfx g, NetPlay n, float l, float top, float r, float bottom) {
        int col = 0xFF1565C0;
        float ccx = (l + r) / 2;
        cardFrame(g, l, top, r, bottom, col, "Im selben WLAN", "Alle Handys im gleichen Netz");
        Ui.pill(g, ui, HOST_LAN, l + 30, top + 96, r - 30, top + 156, "Spiel eröffnen", 0xFF43A047, 0xFFFFFFFF, 26);
        Ui.plainText(g, "Offene Spiele in der Nähe", ccx, top + 194, 17, Gfx.ALIGN_CENTER, 0xFF455A64, true);
        shownFound = n.lanGames();
        float y = top + 208;
        if (shownFound.isEmpty()) {
            String dots = ((int) (t * 2) % 4 == 0) ? "" : ((int) (t * 2) % 4 == 1 ? "." : ((int) (t * 2) % 4 == 2 ? ".." : "..."));
            g.setColor(0x10000000);
            g.fillRoundRect(l + 24, y, r - 24, y + 120, 16);
            Ui.plainText(g, "Suche" + dots, ccx, y + 50, 20, Gfx.ALIGN_CENTER, 0xFF78909C, true);
            Ui.plainText(g, "Eröffnet jemand ein Spiel, taucht es hier auf.", ccx, y + 82, 15, Gfx.ALIGN_CENTER, 0xFF90A4AE,
                    false);
        }
        for (int i = 0; i < shownFound.size() && i < 3; i++) {
            Discovery.Found f = shownFound.get(i);
            float b = y + 58;
            ui.add(FOUND + i, l + 24, y, r - 24, b - 6);
            boolean down = ui.pressed() == FOUND + i;
            g.setColor(down ? 0xFF0D47A1 : 0xFF1E88E5);
            g.fillRoundRect(l + 24, y, r - 24, b - 6, 16);
            String name = f.name == null || f.name.length() == 0 ? f.host : f.name;
            Ui.plainText(g, "Spiel von " + name, l + 42, y + 24, 19, Gfx.ALIGN_LEFT, 0xFFFFFFFF, true);
            Ui.plainText(g, f.host + "  ·  " + f.players + (f.players == 1 ? " Spieler" : " Spieler"), l + 42, y + 44, 14,
                    Gfx.ALIGN_LEFT, 0xCCFFFFFF, false);
            Ui.plainText(g, "Beitreten", r - 40, y + 33, 17, Gfx.ALIGN_RIGHT, 0xFFFFD740, true);
            y = b;
        }
        Ui.pill(g, ui, JOIN_IP, l + 60, bottom - 128, r - 60, bottom - 80, "Adresse eingeben", 0xFF546E7A, 0xFFFFFFFF, 20);
        lines(g, new String[]{"Taucht das Spiel nicht auf: die Adresse,", "die beim Gastgeber steht, eintippen."}, ccx,
                bottom - 48, 14, 0xFF90A4AE);
    }

    private void wifiCard(Gfx g, NetPlay n, float l, float top, float r, float bottom) {
        int col = 0xFF2E7D32;
        float ccx = (l + r) / 2;
        cardFrame(g, l, top, r, bottom, col, "Ohne Router", "Ein Handy spannt das WLAN auf");
        boolean on = n.wifiName != null;
        String label = n.wifiBusy ? "Wird aufgespannt ..." : "WLAN aufspannen";
        Ui.pill(g, ui, WIFI, l + 30, top + 96, r - 30, top + 156, label, n.wifiBusy ? 0xFF90A4AE : 0xFF43A047, 0xFFFFFFFF, 24);
        if (on) {
            g.setColor(0x1A2E7D32);
            g.fillRoundRect(l + 24, top + 176, r - 24, top + 300, 16);
            Ui.plainText(g, "WLAN-Name", ccx, top + 200, 15, Gfx.ALIGN_CENTER, 0xFF607D8B, true);
            fitText(g, n.wifiName, ccx, top + 230, 24, r - l - 60, 0xFF1B5E20);
            Ui.plainText(g, "Passwort", ccx, top + 258, 15, Gfx.ALIGN_CENTER, 0xFF607D8B, true);
            fitText(g, n.wifiPass, ccx, top + 288, 24, r - l - 60, 0xFF1B5E20);
        } else {
            lines(g, new String[]{"Für unterwegs, ganz ohne Router:",
                    "dieses Handy macht ein eigenes WLAN", "(Wi-Fi Direct) und eröffnet darin", "das Spiel."}, ccx,
                    top + 200, 16, 0xFF455A64);
        }
        lines(g, new String[]{"Die anderen verbinden sich in den", "WLAN-Einstellungen mit diesem Netz",
                "und tippen dann links auf das Spiel."}, ccx, top + 318, 15, 0xFF607D8B);
        g.setColor(0x14000000);
        g.fillRoundRect(l + 24, bottom - 128, r - 24, bottom - 22, 14);
        lines(g, new String[]{"Geht auch mit dem Hotspot eines", "Handys: Hotspot an, die anderen", "verbinden sich, dann wie im WLAN."},
                ccx, bottom - 100, 15, 0xFF546E7A);
    }

    private void serverCard(Gfx g, NetPlay n, float l, float top, float r, float bottom) {
        int col = 0xFFD84315;
        float ccx = (l + r) / 2;
        cardFrame(g, l, top, r, bottom, col, "Über einen Server", "Auch übers Internet");
        String addr = game.settings.netServer == null ? "" : game.settings.netServer.trim();
        ui.add(SERVER_ADDR, l + 24, top + 96, r - 24, top + 156);
        boolean down = ui.pressed() == SERVER_ADDR;
        g.setColor(down ? 0x30000000 : 0x14000000);
        g.fillRoundRect(l + 24, top + 96, r - 24, top + 156, 16);
        Ui.plainText(g, "Adresse", l + 42, top + 118, 14, Gfx.ALIGN_LEFT, 0xFF78909C, true);
        if (addr.length() > 0) fitTextLeft(g, addr, l + 42, top + 144, 21, r - l - 90, 0xFF263238);
        else Ui.plainText(g, "antippen zum Eingeben", l + 42, top + 144, 19, Gfx.ALIGN_LEFT, 0xFF90A4AE, false);
        Ui.pill(g, ui, CONNECT, l + 30, top + 172, r - 30, top + 232, "Verbinden", addr.length() > 0 ? 0xFFEF6C00 : 0xFFB0BEC5,
                0xFFFFFFFF, 26);
        lines(g, new String[]{"Auf dem Server gibt es Räume:", "einer eröffnet einen, die anderen", "treten mit dem Raumcode bei."},
                ccx, top + 274, 16, 0xFF455A64);
        g.setColor(0x14000000);
        g.fillRoundRect(l + 24, bottom - 128, r - 24, bottom - 22, 14);
        lines(g, new String[]{"Den Server gibt es als Docker-", "Container (Ordner „server“),", "Port " + Proto.PORT + "."},
                ccx, bottom - 100, 15, 0xFF546E7A);
    }

    private static void fitText(Gfx g, String s, float x, float y, float size, float room, int col) {
        if (s == null) s = "";
        while (size > 12 && g.textWidth(s, size, true) > room) size -= 1;
        Ui.plainText(g, s, x, y, size, Gfx.ALIGN_CENTER, col, true);
    }

    private static void fitTextLeft(Gfx g, String s, float x, float y, float size, float room, int col) {
        while (size > 12 && g.textWidth(s, size, true) > room) size -= 1;
        Ui.plainText(g, s, x, y, size, Gfx.ALIGN_LEFT, col, true);
    }

    private void connecting(Gfx g, NetPlay n, float cx, float w) {
        g.setColor(0xA0000000);
        g.fillRect(-10, -400, w + 10, Game.VH + 400);
        Ui.panel(g, cx - 300, 220, cx + 300, 480, 0xF5263238);
        String what = n.online() ? "Trete dem Spiel bei" : "Verbinde mit " + n.client.host();
        fitText(g, what, cx, 300, 28, 540, 0xFFFFFFFF);
        for (int i = 0; i < 3; i++) {
            float ph = (t * 2.2f - i * 0.25f) % 1f;
            g.setColor(M.alpha(0xFFFFD740, 0.3f + 0.7f * Math.max(0f, 1f - Math.abs(ph - 0.5f) * 3f)));
            g.fillCircle(cx - 40 + i * 40, 352, 11);
        }
        Ui.pill(g, ui, CANCEL, cx - 140, 396, cx + 140, 456, "Abbrechen", 0xFF546E7A, 0xFFFFFFFF, 24);
    }

    // ------------------------------------------------------------------ the rooms on a server

    private void rooms(Gfx g, NetPlay n, float cx) {
        Ui.text(g, "SERVER", cx, 64, 44, Gfx.ALIGN_CENTER, 0xFFFFD740);
        String sn = n.client.serverName;
        String head = (sn != null && sn.length() > 0 ? sn + "  ·  " : "") + n.client.host()
                + (n.client.port() != Proto.PORT ? ":" + n.client.port() : "");
        Ui.plainText(g, head, cx, 100, 18, Gfx.ALIGN_CENTER, 0xFFE3F2FD, true);
        float l = cx - 460, r = cx + 460, top = 124, bottom = 586;
        Ui.panel(g, l, top, r, bottom, 0xF2F5F7FA);
        Ui.plainText(g, "Offene Räume", l + 30, top + 40, 22, Gfx.ALIGN_LEFT, 0xFF263238, true);
        Ui.plainText(g, "Antippen zum Beitreten", r - 30, top + 40, 16, Gfx.ALIGN_RIGHT, 0xFF90A4AE, false);
        float y = top + 62;
        if (!n.roomsKnown) {
            Ui.plainText(g, "Liste wird geladen ...", cx, y + 80, 20, Gfx.ALIGN_CENTER, 0xFF78909C, true);
        } else if (n.rooms.isEmpty()) {
            Ui.plainText(g, "Noch kein Raum offen.", cx, y + 80, 22, Gfx.ALIGN_CENTER, 0xFF607D8B, true);
            Ui.plainText(g, "Eröffne einen und sag den anderen den Code.", cx, y + 112, 17, Gfx.ALIGN_CENTER, 0xFF90A4AE,
                    false);
        }
        for (int i = 0; i < n.rooms.size() && i < 6; i++) {
            NetPlay.RoomInfo ri = n.rooms.get(i);
            float b = y + 62;
            boolean full = ri.players >= ri.max;
            ui.add(ROOM + i, l + 24, y, r - 24, b - 8);
            boolean down = ui.pressed() == ROOM + i;
            g.setColor(down ? 0x30000000 : 0x12000000);
            g.fillRoundRect(l + 24, y, r - 24, b - 8, 16);
            g.setColor(0xFF37474F);
            g.fillRoundRect(l + 40, y + 11, l + 140, y + 43, 10);
            Ui.plainText(g, ri.code, l + 90, y + 35, 22, Gfx.ALIGN_CENTER, 0xFFFFD740, true);
            fitTextLeft(g, ri.name, l + 160, y + 26, 20, 420, 0xFF263238);
            Ui.plainText(g, "Gastgeber: " + ri.host, l + 160, y + 46, 15, Gfx.ALIGN_LEFT, 0xFF78909C, false);
            String st = ri.racing ? "fährt gerade" : (full ? "voll" : "wartet");
            Ui.plainText(g, ri.players + "/" + ri.max + " Spieler", r - 180, y + 35, 18, Gfx.ALIGN_RIGHT, 0xFF455A64, true);
            int sc = ri.racing ? 0xFFEF6C00 : (full ? 0xFFB71C1C : 0xFF2E7D32);
            g.setColor(sc);
            g.fillRoundRect(r - 166, y + 12, r - 40, y + 42, 15);
            Ui.plainText(g, st, r - 103, y + 33, 16, Gfx.ALIGN_CENTER, 0xFFFFFFFF, true);
            y = b;
        }
        float by = 608, bh = 62;
        Ui.pill(g, ui, CREATE, cx - 460, by, cx - 160, by + bh, "Raum eröffnen", 0xFF43A047, 0xFFFFFFFF, 24);
        Ui.pill(g, ui, CODE, cx - 140, by, cx + 140, by + bh, "Code eingeben", 0xFF1E88E5, 0xFFFFFFFF, 24);
        Ui.pill(g, ui, DISCONNECT, cx + 160, by, cx + 460, by + bh, "Trennen", 0xFF546E7A, 0xFFFFFFFF, 24);
    }

    // ------------------------------------------------------------------ the room

    private static String statusText(int st) {
        switch (st) {
            case Proto.ST_READY:
                return "im Ziel";
            case Proto.ST_LOADING:
                return "lädt ...";
            case Proto.ST_LOADED:
                return "bereit";
            case Proto.ST_RACING:
                return "fährt";
            default:
                return "in der Lobby";
        }
    }

    private static int statusColor(int st) {
        switch (st) {
            case Proto.ST_READY:
                return 0xFF6A1B9A;
            case Proto.ST_LOADING:
            case Proto.ST_LOADED:
                return 0xFF1565C0;
            case Proto.ST_RACING:
                return 0xFFEF6C00;
            default:
                return 0xFF2E7D32;
        }
    }

    private void lobby(Gfx g, NetPlay n, float cx) {
        boolean host = n.isHost();
        NetPlay.Setup s = n.setup;
        String title = n.kind == NetPlay.SERVER ? "RAUM " + n.code : (host ? "DEIN SPIEL" : "SPIEL VON " + n.hostName().toUpperCase());
        Ui.text(g, title, cx, 64, 40, Gfx.ALIGN_CENTER, 0xFFFFD740);

        // players
        float l = cx - 600, r = cx - 60, top = 92, bottom = 596;
        Ui.panel(g, l, top, r, bottom, 0xF2F5F7FA);
        int humans = n.peers.size();
        Ui.plainText(g, "Spieler " + humans + "/" + Proto.MAX_PLAYERS, l + 26, top + 38, 22, Gfx.ALIGN_LEFT, 0xFF263238, true);
        float y = top + 56;
        for (int i = 0; i < humans && i < Proto.MAX_PLAYERS; i++) {
            NetPlay.Peer p = n.peers.get(i);
            boolean me = p.id == n.myId();
            g.setColor(me ? 0x22FFC107 : 0x10000000);
            g.fillRoundRect(l + 18, y, r - 18, y + 58, 16);
            g.setColor(0xFF263238);
            g.fillCircle(l + 50, y + 29, 17);
            g.setColor(CarSpec.COLORS[M.clamp(p.color, 0, CarSpec.COLORS.length - 1)]);
            g.fillCircle(l + 50, y + 29, 14);
            String nm = p.name + (me ? " (du)" : "");
            fitTextLeft(g, nm, l + 80, y + 27, 21, 250, 0xFF263238);
            String car = CarSpec.ALL[M.clamp(p.car, 0, CarSpec.ALL.length - 1)].name + (s.tuning && p.tuned() ? " · getunt" : "")
                    + (p.id == n.hostId ? "  ·  Gastgeber" : "");
            Ui.plainText(g, car, l + 80, y + 48, 15, Gfx.ALIGN_LEFT, 0xFF78909C, false);
            int sc = statusColor(p.status);
            g.setColor(sc);
            g.fillRoundRect(r - 168, y + 14, r - 30, y + 44, 15);
            Ui.plainText(g, statusText(p.status), r - 99, y + 35, 16, Gfx.ALIGN_CENTER, 0xFFFFFFFF, true);
            y += 64;
        }
        int ais = Math.max(0, Math.min(s.ai, Proto.MAX_PLAYERS - humans));
        if (humans < Proto.MAX_PLAYERS) {
            g.setColor(0x0A000000);
            g.fillRoundRect(l + 18, y, r - 18, y + 46, 16);
            String free = (Proto.MAX_PLAYERS - humans) + " Plätze frei"
                    + (ais > 0 ? " – " + ais + (ais == 1 ? " Computer-Auto fährt mit" : " Computer-Autos fahren mit") : "");
            Ui.plainText(g, free, l + 36, y + 29, 16, Gfx.ALIGN_LEFT, 0xFF78909C, false);
        }
        joinInfo(g, n, l, r, bottom);

        // the race
        float rl = cx - 40, rr = cx + 600;
        Ui.panel(g, rl, top, rr, bottom, 0xF2F5F7FA);
        float tx = rl + 20, ty = top + 20, tw = 300, th = 188;
        NetPlay.Share sh = n.chosenShare();
        boolean shared = s.shareOwner != 0;
        g.setColor(0xFF263238);
        g.fillRoundRect(tx - 4, ty - 4, tx + tw + 4, ty + th + 4, 12);
        if (sh != null) {
            g.save();
            if ((s.variant & Variants.MIRROR) != 0) {
                g.translate(tx * 2 + tw, 0);
                g.scale(-1, 1);
            }
            TrackSketch.draw(g, sh.layout, sh.theme, tx + 4, ty + 4, tx + tw - 4, ty + th - 4);
            g.restore();
        } else if (!shared) {
            GImage img = game.thumb(s.track);
            if (img != null) {
                float iw = img.width(), ih = img.height();
                float sc = Math.min(tw / iw, th / ih);
                float dw = iw * sc, dh = ih * sc, dx = tx + (tw - dw) / 2, dy = ty + (th - dh) / 2;
                boolean mirror = (s.variant & Variants.MIRROR) != 0;
                g.save();
                if (mirror) {
                    g.translate(dx * 2 + dw, 0);
                    g.scale(-1, 1);
                }
                g.image(img, 0, 0, iw, ih, dx, dy, dw, dh);
                g.restore();
            } else {
                Ui.plainText(g, "...", tx + tw / 2, ty + th / 2, 30, Gfx.ALIGN_CENTER, 0xFF90A4AE, true);
            }
        } else {
            Ui.plainText(g, "...", tx + tw / 2, ty + th / 2, 30, Gfx.ALIGN_CENTER, 0xFF90A4AE, true);
        }
        float nx = tx + tw + 30, room = rr - nx - 24;
        if (sh != null) {
            int k = n.trackChoice() - TrackDefs.count();
            Ui.plainText(g, "GETEILTE STRECKE " + (k + 1) + "/" + n.shares.size(), nx, ty + 22, 15, Gfx.ALIGN_LEFT, 0xFF90A4AE,
                    true);
            fitTextLeft(g, sh.title, nx, ty + 58, 28, room, 0xFF263238);
            float w = Ui.ownerTag(g, foreign(n, sh), sh.author, nx, ty + 86, 14, Gfx.ALIGN_LEFT);
            Ui.plainText(g, Editor.THEME_NAMES[M.clamp(sh.theme, 0, Editor.THEME_NAMES.length - 1)], nx + w + 10, ty + 84, 16,
                    Gfx.ALIGN_LEFT, 0xFF607D8B, false);
        } else if (shared) {
            Ui.plainText(g, "GETEILTE STRECKE", nx, ty + 22, 15, Gfx.ALIGN_LEFT, 0xFF90A4AE, true);
            fitTextLeft(g, "Wird übertragen ...", nx, ty + 58, 26, room, 0xFF607D8B);
        } else {
            TrackDef td = game.defs[s.track];
            Ui.plainText(g, "STRECKE " + (s.track + 1) + "/" + TrackDefs.count(), nx, ty + 22, 15, Gfx.ALIGN_LEFT, 0xFF90A4AE, true);
            fitTextLeft(g, td.name, nx, ty + 58, 28, room, 0xFF263238);
            String sub = td.subtitle == null ? "" : td.subtitle;
            while (sub.length() > 3 && g.textWidth(sub, 16, false) > room) sub = sub.substring(0, sub.length() - 4) + "…";
            Ui.plainText(g, sub, nx, ty + 84, 16, Gfx.ALIGN_LEFT, 0xFF607D8B, false);
        }
        if (host) {
            Ui.arrowButton(g, ui, TRACK_PREV, nx + 34, ty + 140, 30, false);
            Ui.arrowButton(g, ui, TRACK_NEXT, nx + 110, ty + 140, 30, true);
            Ui.plainText(g, "Strecke", nx + 156, ty + 136, 16, Gfx.ALIGN_LEFT, 0xFF78909C, true);
            String more = n.shares.isEmpty() ? "wechseln" : "wechseln (+" + n.shares.size() + " geteilt)";
            Ui.plainText(g, more, nx + 156, ty + 156, 16, Gfx.ALIGN_LEFT, 0xFF78909C, true);
        } else if (sh != null && sh.owner != n.myId()) {
            if (n.saved(sh)) {
                Ui.plainText(g, "Gespeichert bei", nx, ty + 132, 16, Gfx.ALIGN_LEFT, 0xFF2E7D32, true);
                Ui.plainText(g, "deinen Strecken.", nx, ty + 154, 16, Gfx.ALIGN_LEFT, 0xFF2E7D32, true);
            } else if (sh.maySave) {
                Ui.pill(g, ui, SAVE_TRACK, nx, ty + 116, Math.min(rr - 24, nx + 250), ty + 166, "Strecke speichern", 0xFF00897B,
                        0xFFFFFFFF, 20);
            } else {
                Ui.plainText(g, sh.author + " gibt sie", nx, ty + 132, 16, Gfx.ALIGN_LEFT, 0xFF78909C, false);
                Ui.plainText(g, "nur zum Fahren frei.", nx, ty + 154, 16, Gfx.ALIGN_LEFT, 0xFF78909C, false);
            }
        } else {
            Ui.plainText(g, "Die Strecke und die Regeln", nx, ty + 132, 16, Gfx.ALIGN_LEFT, 0xFF78909C, false);
            Ui.plainText(g, "wählt der Gastgeber.", nx, ty + 154, 16, Gfx.ALIGN_LEFT, 0xFF78909C, false);
        }
        float c1 = rl + 20, c2 = (rl + rr) / 2 + 6, cwid = (rr - rl) / 2 - 26, ry = top + 226, rh = 48, rs = 58;
        row(g, host, VARIANT, c1, ry, cwid, rh, "Variante", Settings.VARIANTS[s.variant], 0xFF546E7A);
        row(g, host, WEATHER, c2, ry, cwid, rh, "Wetter", Settings.WEATHER[s.weather],
                s.weather == Settings.RAIN ? 0xFF1E88E5 : (s.weather == Settings.EVENING ? 0xFFEF6C00 : 0xFFF9A825));
        row(g, host, LAPS, c1, ry + rs, cwid, rh, "Runden", String.valueOf(s.laps), 0xFF00897B);
        row(g, host, ITEMS, c2, ry + rs, cwid, rh, "Extras", s.items ? "An" : "Aus", s.items ? 0xFF8E24AA : 0xFF90A4AE);
        row(g, host, AI, c1, ry + rs * 2, cwid, rh, "Computer", ais == s.ai ? String.valueOf(s.ai) : ais + " (" + s.ai + ")",
                0xFF5D4037);
        row(g, host, DIFF, c2, ry + rs * 2, cwid, rh, "Stärke", Settings.DIFFICULTY[s.difficulty], 0xFF6A1B9A);
        row(g, host, TUNING, c1, ry + rs * 3, cwid, rh, "Tuning", s.tuning ? "Erlaubt" : "Aus", s.tuning ? 0xFFEF6C00 : 0xFF90A4AE);
        Ui.pill(g, ui, TUNE_PAGE, c2, ry + rs * 3, c2 + cwid, ry + rs * 3 + rh, "Mein Tuning", 0xFFEF6C00, 0xFFFFFFFF, 19);
        Ui.plainText(g, s.tuning ? "Jeder fährt mit seinem Mehrspieler-Tuning, frei eingestellt."
                : "Alle fahren ihr Auto wie ab Werk, mit dem eigenen Design.", (rl + rr) / 2, bottom - 18, 15,
                Gfx.ALIGN_CENTER, 0xFF90A4AE, false);

        // buttons
        float by = 614, bh = 64;
        Ui.pill(g, ui, LEAVE, cx - 600, by, cx - 450, by + bh, "Verlassen", 0xFF546E7A, 0xFFFFFFFF, 21);
        Ui.pill(g, ui, CAR, cx - 440, by, cx - 265, by + bh, "Auto ändern", 0xFF8E24AA, 0xFFFFFFFF, 21);
        Ui.pill(g, ui, SHARE_PAGE, cx - 255, by, cx - 60, by + bh, "Strecken teilen", 0xFF00897B, 0xFFFFFFFF, 21);
        int others = n.shares.size() - n.sharedCount();
        if (others > 0) {
            g.setColor(0xFFFFD740);
            g.fillCircle(cx - 66, by + 4, 15);
            Ui.plainText(g, String.valueOf(others), cx - 66, by + 10, 16, Gfx.ALIGN_CENTER, 0xFF263238, true);
        }
        if (host) {
            boolean ok = n.canStart();
            float pulse = ok ? 1f + 0.02f * M.sin(t * 4f) : 1f;
            float bw = 320 * pulse, bcx = (rl + rr) / 2;
            Ui.pill(g, ui, START, bcx - bw / 2 - 1, by, bcx + bw / 2, by + bh, ok ? "Rennen starten" : "Warte auf alle ...",
                    ok ? 0xFF43A047 : 0xFF90A4AE, 0xFFFFFFFF, 28);
        } else {
            String w = "Warte auf den Start" + (((int) (t * 2) % 2 == 0) ? " ..." : "");
            g.setColor(0xB0000000);
            g.fillRoundRect(rl + 60, by + 6, rr - 60, by + bh - 6, (bh - 12) / 2);
            Ui.plainText(g, w, (rl + rr) / 2, by + 41, 22, Gfx.ALIGN_CENTER, 0xFFFFFFFF, true);
        }
    }

    /** Whether a shared track is somebody else's (for the tag): not shared by this phone, or saved from another. */
    private boolean foreign(NetPlay n, NetPlay.Share sh) {
        if (sh.owner != n.myId()) return true;
        TrackLib.Entry e = game.settings.lib.byId(sh.id);
        return e != null && e.foreign;
    }

    // ------------------------------------------------------------------ sharing tracks

    private void sharePage(Gfx g, NetPlay n, float cx) {
        Ui.text(g, "STRECKEN TEILEN", cx, 64, 40, Gfx.ALIGN_CENTER, 0xFFFFD740);
        TrackLib lib = game.settings.lib;
        // own tracks: share them, and say whether the others may keep them
        float l = cx - 600, r = cx + 90, top = 92, bottom = 560;
        Ui.panel(g, l, top, r, bottom, 0xF2F5F7FA);
        Ui.plainText(g, "Deine Strecken", l + 24, top + 36, 22, Gfx.ALIGN_LEFT, 0xFF263238, true);
        Ui.plainText(g, n.sharedCount() + " von höchstens " + NetPlay.MAX_SHARES + " freigegeben", r - 24, top + 36, 16,
                Gfx.ALIGN_RIGHT, 0xFF78909C, false);
        int pages = Math.max(1, (lib.size() + ROWS - 1) / ROWS);
        ownPage = M.clamp(ownPage, 0, pages - 1);
        shownOwn.clear();
        float y = top + 54;
        if (lib.size() == 0) {
            Ui.plainText(g, "Du hast noch keine eigenen Strecken.", (l + r) / 2, y + 140, 20, Gfx.ALIGN_CENTER, 0xFF607D8B, true);
            Ui.plainText(g, "Bauen kannst du sie im Streckeneditor.", (l + r) / 2, y + 170, 17, Gfx.ALIGN_CENTER, 0xFF90A4AE,
                    false);
        }
        for (int i = 0; i < ROWS; i++) {
            int k = ownPage * ROWS + i;
            if (k >= lib.size()) break;
            TrackLib.Entry e = lib.get(k);
            shownOwn.add(e);
            boolean on = n.sharing(e), drivable = n.drivable(e.layout);
            g.setColor(on ? 0x1A00897B : 0x10000000);
            g.fillRoundRect(l + 16, y, r - 16, y + 60, 14);
            sketch(g, e.layout, e.editor(), l + 24, y + 5, l + 104, y + 55);
            float tx = l + 116;
            fitTextLeft(g, e.title, tx, y + 26, 19, 210, 0xFF263238);
            Ui.ownerTag(g, e.foreign, e.author, tx, y + 50, 12, Gfx.ALIGN_LEFT);
            float bw = 150, b2r = r - 24, b2l = b2r - bw, b1r = b2l - 10, b1l = b1r - bw;
            if (!drivable) {
                Ui.plainText(g, "noch nicht fahrbar", b2r, y + 36, 16, Gfx.ALIGN_RIGHT, 0xFFB0BEC5, true);
            } else {
                Ui.pill(g, ui, OWN_SHARE + i, b1l, y + 10, b1r, y + 50, on ? "Freigegeben" : "Freigeben",
                        on ? 0xFF43A047 : 0xFF90A4AE, 0xFFFFFFFF, 17);
                if (on) {
                    boolean may = n.sharedMaySave(e);
                    Ui.pill(g, ui, OWN_SAVE + i, b2l, y + 10, b2r, y + 50, may ? "Speichern erlaubt" : "Nur fahren",
                            may ? 0xFF00897B : 0xFF546E7A, 0xFFFFFFFF, 16);
                } else {
                    g.setColor(0x0C000000);
                    g.fillRoundRect(b2l, y + 10, b2r, y + 50, 20);
                }
            }
            y += 66;
        }
        pager(g, OWN_PREV, OWN_NEXT, ownPage, pages, (l + r) / 2, bottom - 26);

        // what the others share
        float ol = cx + 110, or = cx + 600;
        Ui.panel(g, ol, top, or, bottom, 0xF2F5F7FA);
        Ui.plainText(g, "Von den anderen", ol + 24, top + 36, 22, Gfx.ALIGN_LEFT, 0xFF263238, true);
        java.util.ArrayList<NetPlay.Share> others = new java.util.ArrayList<NetPlay.Share>();
        for (NetPlay.Share sh : n.shares) if (sh.owner != n.myId()) others.add(sh);
        int opages = Math.max(1, (others.size() + ROWS - 1) / ROWS);
        otherPage = M.clamp(otherPage, 0, opages - 1);
        shownOther.clear();
        y = top + 54;
        if (others.isEmpty()) {
            Ui.plainText(g, "Noch hat niemand", (ol + or) / 2, y + 140, 20, Gfx.ALIGN_CENTER, 0xFF607D8B, true);
            Ui.plainText(g, "eine Strecke freigegeben.", (ol + or) / 2, y + 168, 20, Gfx.ALIGN_CENTER, 0xFF607D8B, true);
        }
        for (int i = 0; i < ROWS; i++) {
            int k = otherPage * ROWS + i;
            if (k >= others.size()) break;
            NetPlay.Share sh = others.get(k);
            shownOther.add(sh);
            g.setColor(0x10000000);
            g.fillRoundRect(ol + 16, y, or - 16, y + 60, 14);
            sketch(g, sh.layout, null, ol + 24, y + 5, ol + 104, y + 55);
            float tx = ol + 116;
            fitTextLeft(g, sh.title, tx, y + 26, 19, 200, 0xFF263238);
            Ui.ownerTag(g, true, sh.author, tx, y + 50, 12, Gfx.ALIGN_LEFT);
            float br = or - 24, bl = br - 130;
            if (n.saved(sh)) {
                Ui.plainText(g, "gespeichert", br - 6, y + 36, 16, Gfx.ALIGN_RIGHT, 0xFF2E7D32, true);
            } else if (sh.maySave) {
                Ui.pill(g, ui, OTHER_SAVE + i, bl, y + 10, br, y + 50, "Speichern", 0xFF00897B, 0xFFFFFFFF, 17);
            } else {
                Ui.plainText(g, "nur fahren", br - 6, y + 36, 16, Gfx.ALIGN_RIGHT, 0xFF90A4AE, true);
            }
            y += 66;
        }
        pager(g, OTHER_PREV, OTHER_NEXT, otherPage, opages, (ol + or) / 2, bottom - 26);

        Ui.plainText(g, "Nur freigegebene Strecken werden geschickt. Der Gastgeber kann sie dann auswählen.", cx, 590, 17,
                Gfx.ALIGN_CENTER, 0xFFE3F2FD, false);
        Ui.pill(g, ui, DONE, cx - 130, 606, cx + 130, 664, "Fertig", 0xFF43A047, 0xFFFFFFFF, 26);
    }

    private void sketch(Gfx g, String layout, Editor ed, float l, float t, float r, float b) {
        if (ed == null) ed = Editor.decode(layout);
        g.setColor(0xFF263238);
        g.fillRoundRect(l - 2, t - 2, r + 2, b + 2, 8);
        if (ed != null) TrackSketch.draw(g, layout, ed.theme, l, t, r, b);
    }

    private void pager(Gfx g, int prev, int next, int pageNo, int pages, float x, float y) {
        if (pages <= 1) return;
        Ui.arrowButton(g, ui, prev, x - 80, y, 20, false);
        Ui.arrowButton(g, ui, next, x + 80, y, 20, true);
        Ui.plainText(g, (pageNo + 1) + " / " + pages, x, y + 6, 17, Gfx.ALIGN_CENTER, 0xFF607D8B, true);
    }

    // ------------------------------------------------------------------ the own multiplayer tuning

    private static final String[] TUNE_TEXT = {"mehr Grip, lenkt etwas schärfer", "höhere Spitze", "zieht besser an",
            "stärkerer Turbo"};

    private void tunePage(Gfx g, NetPlay n, float cx) {
        Settings st = game.settings;
        Ui.text(g, "MEIN TUNING", cx, 64, 40, Gfx.ALIGN_CENTER, 0xFFFFD740);
        float l = cx - 430, r = cx + 430, top = 92, bottom = 596;
        Ui.panel(g, l, top, r, bottom, 0xF2F5F7FA);
        CarSpec base = CarSpec.ALL[st.car];
        Ui.plainText(g, base.name, l + 30, top + 42, 26, Gfx.ALIGN_LEFT, 0xFF263238, true);
        Ui.plainText(g, "Frei einstellbar, unabhängig von der Werkstatt", r - 30, top + 40, 16, Gfx.ALIGN_RIGHT, 0xFF78909C,
                false);
        float y = top + 66;
        for (int k = 0; k < Settings.UP_KINDS; k++) {
            int lv = st.mpUpgrade(st.car, k);
            g.setColor(0x10000000);
            g.fillRoundRect(l + 20, y, r - 20, y + 66, 16);
            Ui.plainText(g, Settings.UP_NAMES[k], l + 42, y + 30, 22, Gfx.ALIGN_LEFT, 0xFF263238, true);
            Ui.plainText(g, TUNE_TEXT[k], l + 42, y + 53, 15, Gfx.ALIGN_LEFT, 0xFF78909C, false);
            float px = cx - 10;
            for (int i = 0; i < Settings.UP_MAX; i++) {
                g.setColor(i < lv ? 0xFFEF6C00 : 0x22000000);
                g.fillRoundRect(px + i * 58, y + 22, px + i * 58 + 48, y + 44, 11);
            }
            Ui.plainText(g, "Stufe " + lv, px + Settings.UP_MAX * 58 + 8, y + 40, 17, Gfx.ALIGN_LEFT, 0xFF455A64, true);
            Ui.pill(g, ui, TUNE_MINUS + k, r - 150, y + 12, r - 96, y + 54, "–", lv > 0 ? 0xFF546E7A : 0xFFCFD8DC, 0xFFFFFFFF,
                    28);
            Ui.pill(g, ui, TUNE_PLUS + k, r - 84, y + 12, r - 30, y + 54, "+", lv < Settings.UP_MAX ? 0xFFEF6C00 : 0xFFCFD8DC,
                    0xFFFFFFFF, 28);
            y += 76;
        }
        CarSpec cs = base.tuned(st.mpUpgrade(st.car, 0), st.mpUpgrade(st.car, 1), st.mpUpgrade(st.car, 2),
                st.mpUpgrade(st.car, 3));
        float sy = y + 18;
        bar(g, "Tempo", base.statSpeed(), cs.statSpeed(), l + 40, sy);
        bar(g, "Beschl.", base.statAccel(), cs.statAccel(), cx + 10, sy);
        bar(g, "Grip", base.statGrip(), cs.statGrip(), l + 40, sy + 32);
        boolean on = n.inRoom && n.setup.tuning;
        String note = !n.inRoom ? "Es gilt, wenn der Gastgeber Tuning erlaubt."
                : on ? "Der Gastgeber erlaubt Tuning: es gilt ab dem nächsten Rennen."
                : "Der Gastgeber hat Tuning aus: es gilt erst, wenn er es erlaubt.";
        Ui.plainText(g, note, cx, sy + 68, 16, Gfx.ALIGN_CENTER, on ? 0xFF2E7D32 : 0xFF78909C, true);
        Ui.plainText(g, "Gilt für das Auto, das du fährst. Ein anderes wählst du mit „Auto ändern“.", cx, bottom - 18, 15,
                Gfx.ALIGN_CENTER, 0xFF90A4AE, false);
        Ui.pill(g, ui, DONE, cx - 130, 608, cx + 130, 666, "Fertig", 0xFF43A047, 0xFFFFFFFF, 26);
    }

    private static void bar(Gfx g, String label, float before, float after, float x, float y) {
        before = M.clamp(before, 0.08f, 1f);
        after = M.clamp(after, 0.08f, 1.1f);
        Ui.plainText(g, label, x, y + 6, 17, Gfx.ALIGN_LEFT, 0xFF455A64, true);
        float l = x + 80, r = x + 330;
        g.setColor(0x22000000);
        g.fillRoundRect(l, y - 7, r, y + 7, 7);
        if (after > before) {
            g.setColor(0xFFEF6C00);
            g.fillRoundRect(l, y - 7, Math.min(r + 12, l + (r - l) * after), y + 7, 7);
        }
        g.setColor(M.mix(0xFFFFA000, 0xFF43A047, before));
        g.fillRoundRect(l, y - 7, l + (r - l) * before, y + 7, 7);
    }

    /** How the others get in: the room code, or this phone's address in the Wi-Fi. */
    private void joinInfo(Gfx g, NetPlay n, float l, float r, float bottom) {
        float top = bottom - 128, ccx = (l + r) / 2;
        g.setColor(0x14000000);
        g.fillRoundRect(l + 18, top, r - 18, bottom - 18, 16);
        if (n.kind == NetPlay.SERVER) {
            Ui.plainText(g, "Raumcode für die anderen", ccx, top + 28, 16, Gfx.ALIGN_CENTER, 0xFF607D8B, true);
            Ui.plainText(g, n.code, ccx, top + 82, 50, Gfx.ALIGN_CENTER, 0xFF263238, true);
        } else if (n.kind == NetPlay.LAN_HOST) {
            if (n.wifiName != null) {
                Ui.plainText(g, "WLAN „" + n.wifiName + "“", ccx, top + 30, 18, Gfx.ALIGN_CENTER, 0xFF1B5E20, true);
                Ui.plainText(g, "Passwort: " + n.wifiPass, ccx, top + 58, 18, Gfx.ALIGN_CENTER, 0xFF1B5E20, true);
            } else {
                Ui.plainText(g, "Die anderen finden dein Spiel", ccx, top + 30, 16, Gfx.ALIGN_CENTER, 0xFF607D8B, true);
                Ui.plainText(g, "unter „Im selben WLAN“.", ccx, top + 52, 16, Gfx.ALIGN_CENTER, 0xFF607D8B, true);
            }
            String a = n.lanAddresses();
            String port = n.lanPort() != Proto.PORT ? ":" + n.lanPort() : "";
            fitText(g, a.length() > 0 ? "Adresse: " + a.replace("  ·  ", port + "  ·  ") + port : "Keine WLAN-Adresse gefunden", ccx,
                    top + 92, 18, r - l - 60, 0xFF37474F);
        } else {
            Ui.plainText(g, "Verbunden mit " + n.client.host(), ccx, top + 44, 18, Gfx.ALIGN_CENTER, 0xFF607D8B, true);
            int rtt = n.client.rtt();
            Ui.plainText(g, rtt >= 0 ? "Antwortzeit " + rtt + " ms" : "", ccx, top + 74, 16, Gfx.ALIGN_CENTER, 0xFF90A4AE,
                    false);
        }
    }

    /** A setting: label left, value right; only the host can tap it. */
    private void row(Gfx g, boolean edit, int id, float l, float t, float w, float h, String label, String value, int col) {
        boolean down = false;
        if (edit) {
            ui.add(id, l, t, l + w, t + h);
            down = ui.pressed() == id;
        }
        g.setColor(down ? 0x30000000 : (edit ? 0x18000000 : 0x10000000));
        g.fillRoundRect(l, t, l + w, t + h, h / 2f);
        float size = h * 0.4f;
        g.setColor(edit ? 0xFF263238 : 0xFF455A64);
        g.text(label, l + 24, t + h / 2f + size * 0.36f, size, Gfx.ALIGN_LEFT, true);
        float pw = Math.max(136, g.textWidth(value, size, true) + 36);
        g.setColor(edit ? (down ? M.darker(col, 0.15f) : col) : M.alpha(col, 0.55f));
        g.fillRoundRect(l + w - 10 - pw, t + 7, l + w - 10, t + h - 7, (h - 14) / 2f);
        g.setColor(0xFFFFFFFF);
        g.text(value, l + w - 10 - pw / 2, t + h / 2f + size * 0.36f, size, Gfx.ALIGN_CENTER, true);
    }

    // ------------------------------------------------------------------ input

    void click(int id) {
        final NetPlay n = net();
        final Settings st = game.settings;
        NetPlay.Setup s = n.setup;
        boolean setup = false;
        if (n.connecting() && id != CANCEL && id != BACK) return;
        if (id >= FOUND && id < FOUND + 3) {
            if (shownFound != null && id - FOUND < shownFound.size()) {
                Discovery.Found f = shownFound.get(id - FOUND);
                n.joinLan(f.host, f.port);
            }
        } else if (id >= ROOM && id < ROOM + 6) {
            if (id - ROOM < n.rooms.size()) n.joinRoom(n.rooms.get(id - ROOM).code);
        } else if (id >= OWN_SHARE && id < OWN_SHARE + ROWS) {
            if (id - OWN_SHARE >= shownOwn.size()) return;
            TrackLib.Entry e = shownOwn.get(id - OWN_SHARE);
            // a track is first shared for driving only; keeping it must be allowed on its own
            if (!n.setShared(e, !n.sharing(e), n.sharing(e) ? n.sharedMaySave(e) : false)) {
                game.sfx(Sfx.BUMP, 0.5f);
                return;
            }
        } else if (id >= OWN_SAVE && id < OWN_SAVE + ROWS) {
            if (id - OWN_SAVE >= shownOwn.size()) return;
            TrackLib.Entry e = shownOwn.get(id - OWN_SAVE);
            if (n.sharing(e)) n.setShared(e, true, !n.sharedMaySave(e));
        } else if (id >= OTHER_SAVE && id < OTHER_SAVE + ROWS) {
            if (id - OTHER_SAVE >= shownOther.size()) return;
            if (!n.saveShare(shownOther.get(id - OTHER_SAVE))) {
                game.sfx(Sfx.BUMP, 0.5f);
                return;
            }
        } else if (id >= TUNE_MINUS && id < TUNE_MINUS + Settings.UP_KINDS || id >= TUNE_PLUS && id < TUNE_PLUS + Settings.UP_KINDS) {
            boolean plus = id >= TUNE_PLUS;
            int k = id - (plus ? TUNE_PLUS : TUNE_MINUS);
            int lv = st.mpUpgrade(st.car, k), to = M.clamp(lv + (plus ? 1 : -1), 0, Settings.UP_MAX);
            if (to == lv) {
                game.sfx(Sfx.BUMP, 0.4f);
                return;
            }
            st.setMpUpgrade(st.car, k, to);
            n.profileChanged();
        } else {
            switch (id) {
                case BACK:
                    back();
                    return;
                case NAME:
                    game.platform.askText("Dein Name", "Höchstens " + Proto.MAX_NAME + " Zeichen", n.playerName(),
                            new Platform.TextReply() {
                                @Override
                                public void text(String v) {
                                    if (v == null || v.trim().length() == 0) return;
                                    if (!Proto.validName(v)) {
                                        n.say("Nicht übernommen – erlaubt sind nur " + NameScreen.RULE + ".", true);
                                        return;
                                    }
                                    st.netName = Proto.cleanName(v);
                                    st.nameSet = true;
                                    st.save();
                                    game.ownTracksNamed(st.netName);
                                    n.profileChanged();
                                }
                            });
                    break;
                case HOST_LAN:
                    n.hostLan();
                    break;
                case JOIN_IP:
                    game.platform.askText("Spiel im WLAN", "Adresse des Gastgebers, z. B. 192.168.1.23", "",
                            new Platform.TextReply() {
                                @Override
                                public void text(String v) {
                                    if (v == null || v.trim().length() == 0) return;
                                    String a = v.trim();
                                    int port = Proto.PORT;
                                    int c = a.lastIndexOf(':');
                                    if (c > 0 && a.indexOf(':') == c) {
                                        try {
                                            port = Integer.parseInt(a.substring(c + 1).trim());
                                        } catch (NumberFormatException e) {
                                            n.say("Die Portnummer stimmt nicht.", true);
                                            return;
                                        }
                                        a = a.substring(0, c).trim();
                                    }
                                    n.joinLan(a, port);
                                }
                            });
                    break;
                case WIFI:
                    if (n.wifiName == null) n.openWifiDirect();
                    break;
                case SERVER_ADDR:
                    askServer(n, st, false);
                    break;
                case CONNECT:
                    if (st.netServer == null || st.netServer.trim().length() == 0) askServer(n, st, true);
                    else n.connectServer(st.netServer);
                    break;
                case CANCEL:
                case DISCONNECT:
                    n.disconnect();
                    break;
                case CREATE:
                    n.createRoom();
                    break;
                case CODE:
                    game.platform.askText("Raum beitreten", "Der Code aus vier Buchstaben", "", new Platform.TextReply() {
                        @Override
                        public void text(String v) {
                            if (v != null && v.trim().length() > 0) n.joinRoom(v);
                        }
                    });
                    break;
                case LEAVE:
                    n.leaveRoom();
                    break;
                case CAR:
                    st.mode = Settings.MODE_MULTI;
                    game.menu.step = MenuScreen.STEP_CAR;
                    game.show(Game.MENU);
                    break;
                case START:
                    if (n.canStart()) n.hostStart();
                    else {
                        n.say("Es fahren noch nicht alle in der Lobby.", false);
                        game.sfx(Sfx.BUMP, 0.5f);
                        return;
                    }
                    break;
                case TRACK_PREV:
                    if (n.isHost()) n.chooseTrack(n.trackChoice() - 1);
                    break;
                case TRACK_NEXT:
                    if (n.isHost()) n.chooseTrack(n.trackChoice() + 1);
                    break;
                case TUNING:
                    s.tuning = !s.tuning;
                    setup = true;
                    break;
                case SAVE_TRACK:
                    if (!n.saveShare(n.chosenShare())) {
                        game.sfx(Sfx.BUMP, 0.5f);
                        return;
                    }
                    break;
                case SHARE_PAGE:
                    page = SHARES;
                    break;
                case TUNE_PAGE:
                    page = TUNE;
                    break;
                case DONE:
                    pageDone();
                    break;
                case OWN_PREV:
                    ownPage--;
                    break;
                case OWN_NEXT:
                    ownPage++;
                    break;
                case OTHER_PREV:
                    otherPage--;
                    break;
                case OTHER_NEXT:
                    otherPage++;
                    break;
                case VARIANT:
                    s.variant = (s.variant + 1) % Settings.VARIANTS.length;
                    setup = true;
                    break;
                case WEATHER:
                    s.weather = (s.weather + 1) % Settings.WEATHER.length;
                    setup = true;
                    break;
                case LAPS: {
                    int k = 0;
                    while (k < LAPS_CHOICE.length && LAPS_CHOICE[k] != s.laps) k++;
                    s.laps = LAPS_CHOICE[(k + 1) % LAPS_CHOICE.length];
                    setup = true;
                    break;
                }
                case ITEMS:
                    s.items = !s.items;
                    setup = true;
                    break;
                case AI:
                    s.ai = (s.ai + 1) % 4;
                    setup = true;
                    break;
                case DIFF:
                    s.difficulty = (s.difficulty + 1) % 3;
                    setup = true;
                    break;
                default:
                    return;
            }
        }
        if (setup && n.isHost()) n.setupChanged();
        game.sfx(Sfx.CLICK, 0.8f);
    }

    private void askServer(final NetPlay n, final Settings st, final boolean connect) {
        String cur = st.netServer == null ? "" : st.netServer;
        game.platform.askText("Server", "Name oder Adresse, z. B. rennen.example.de:47800", cur, new Platform.TextReply() {
            @Override
            public void text(String v) {
                if (v == null) return;
                st.netServer = v.trim();
                st.save();
                if (connect && st.netServer.length() > 0) n.connectServer(st.netServer);
            }
        });
    }

    void key(int code) {
        NetPlay n = net();
        if (code == Game.KEY_BACK || code == Game.KEY_PAUSE) back();
        else if (code == Game.KEY_ENTER && page != LOBBY) click(DONE);
        else if (code == Game.KEY_ENTER && n.inRoom && n.isHost()) click(START);
    }

    void back() {
        NetPlay n = net();
        game.sfx(Sfx.CLICK, 0.8f);
        if (page != LOBBY) {
            pageDone();
        } else if (n.connecting() || (n.online() && !n.inRoom && n.kind != NetPlay.SERVER)) {
            n.disconnect();
        } else if (n.inRoom) {
            n.leaveRoom();
        } else if (n.online()) {
            n.disconnect();
        } else {
            n.searchLan(false);
            game.show(Game.MENU);
        }
    }
}
