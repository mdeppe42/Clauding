package de.rccars.flitzer.core;

import de.rccars.flitzer.core.net.Discovery;
import de.rccars.flitzer.core.net.Proto;

import java.util.List;

/**
 * Multiplayer: how to meet (the same Wi-Fi, a network without a router, a server), the list of rooms on a
 * server, and the room (lobby) with the players and the race the host sets up.
 */
final class MultiScreen {
    private static final int BACK = 1, NAME = 2, HOST_LAN = 3, JOIN_IP = 4, WIFI = 5, SERVER_ADDR = 6, CONNECT = 7,
            CANCEL = 8, CREATE = 9, CODE = 10, DISCONNECT = 11, LEAVE = 12, CAR = 13, START = 14, TRACK_PREV = 15,
            TRACK_NEXT = 16, VARIANT = 17, WEATHER = 18, LAPS = 19, AI = 20, DIFF = 21, ITEMS = 22, FOUND = 40,
            ROOM = 60;
    private static final int[] LAPS_CHOICE = {2, 3, 4, 5};
    /** The screen is laid out for at least this width and drawn smaller on narrower screens. */
    private static final float MIN_W = 1240f;

    final Ui ui = new Ui();
    private final Game game;
    private float t;
    /** Lists as they were drawn (a tap means what was on the screen). */
    private List<Discovery.Found> shownFound;

    MultiScreen(Game game) {
        this.game = game;
    }

    void open() {
        ui.press(-1);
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
        if (n.inRoom) lobby(g, n, cx);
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
        for (int i = 0; i < humans; i++) {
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
            String car = CarSpec.ALL[M.clamp(p.car, 0, CarSpec.ALL.length - 1)].name + (p.id == n.hostId ? "  ·  Gastgeber" : "");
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
        GImage img = game.thumb(s.track);
        g.setColor(0xFF263238);
        g.fillRoundRect(tx - 4, ty - 4, tx + tw + 4, ty + th + 4, 12);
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
        TrackDef td = game.defs[s.track];
        float nx = tx + tw + 30;
        Ui.plainText(g, "STRECKE " + (s.track + 1) + "/" + TrackDefs.count(), nx, ty + 22, 15, Gfx.ALIGN_LEFT, 0xFF90A4AE, true);
        fitTextLeft(g, td.name, nx, ty + 58, 28, rr - nx - 24, 0xFF263238);
        String sub = td.subtitle == null ? "" : td.subtitle;
        while (sub.length() > 3 && g.textWidth(sub, 16, false) > rr - nx - 24) sub = sub.substring(0, sub.length() - 4) + "…";
        Ui.plainText(g, sub, nx, ty + 84, 16, Gfx.ALIGN_LEFT, 0xFF607D8B, false);
        if (host) {
            Ui.arrowButton(g, ui, TRACK_PREV, nx + 34, ty + 140, 30, false);
            Ui.arrowButton(g, ui, TRACK_NEXT, nx + 110, ty + 140, 30, true);
            Ui.plainText(g, "Strecke", nx + 156, ty + 136, 16, Gfx.ALIGN_LEFT, 0xFF78909C, true);
            Ui.plainText(g, "wechseln", nx + 156, ty + 156, 16, Gfx.ALIGN_LEFT, 0xFF78909C, true);
        } else {
            Ui.plainText(g, "Die Strecke und die Regeln", nx, ty + 132, 16, Gfx.ALIGN_LEFT, 0xFF78909C, false);
            Ui.plainText(g, "wählt der Gastgeber.", nx, ty + 154, 16, Gfx.ALIGN_LEFT, 0xFF78909C, false);
        }
        float c1 = rl + 20, c2 = (rl + rr) / 2 + 6, cwid = (rr - rl) / 2 - 26, ry = top + 232, rh = 50, rs = 62;
        row(g, host, VARIANT, c1, ry, cwid, rh, "Variante", Settings.VARIANTS[s.variant], 0xFF546E7A);
        row(g, host, WEATHER, c2, ry, cwid, rh, "Wetter", Settings.WEATHER[s.weather],
                s.weather == Settings.RAIN ? 0xFF1E88E5 : (s.weather == Settings.EVENING ? 0xFFEF6C00 : 0xFFF9A825));
        row(g, host, LAPS, c1, ry + rs, cwid, rh, "Runden", String.valueOf(s.laps), 0xFF00897B);
        row(g, host, ITEMS, c2, ry + rs, cwid, rh, "Extras", s.items ? "An" : "Aus", s.items ? 0xFF8E24AA : 0xFF90A4AE);
        row(g, host, AI, c1, ry + rs * 2, cwid, rh, "Computer", ais == s.ai ? String.valueOf(s.ai) : ais + " (" + s.ai + ")",
                0xFF5D4037);
        row(g, host, DIFF, c2, ry + rs * 2, cwid, rh, "Stärke", Settings.DIFFICULTY[s.difficulty], 0xFF6A1B9A);
        Ui.plainText(g, "Alle fahren ihr Auto ohne Tuning, mit dem eigenen Design.", (rl + rr) / 2, bottom - 26, 16,
                Gfx.ALIGN_CENTER, 0xFF90A4AE, false);

        // buttons
        float by = 614, bh = 64;
        Ui.pill(g, ui, LEAVE, cx - 600, by, cx - 345, by + bh, "Verlassen", 0xFF546E7A, 0xFFFFFFFF, 24);
        Ui.pill(g, ui, CAR, cx - 325, by, cx - 60, by + bh, "Auto ändern", 0xFF8E24AA, 0xFFFFFFFF, 24);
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
        } else {
            switch (id) {
                case BACK:
                    back();
                    return;
                case NAME:
                    game.platform.askText("Dein Name", "So sehen dich die anderen", n.playerName(), new Platform.TextReply() {
                        @Override
                        public void text(String v) {
                            if (v == null || v.trim().length() == 0) return;
                            st.netName = Proto.cleanName(v);
                            st.save();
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
                    s.track = (s.track + TrackDefs.count() - 1) % TrackDefs.count();
                    setup = true;
                    break;
                case TRACK_NEXT:
                    s.track = (s.track + 1) % TrackDefs.count();
                    setup = true;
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
        if (setup) n.setupChanged();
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
        else if (code == Game.KEY_ENTER && n.inRoom && n.isHost()) click(START);
    }

    void back() {
        NetPlay n = net();
        game.sfx(Sfx.CLICK, 0.8f);
        if (n.connecting() || (n.online() && !n.inRoom && n.kind != NetPlay.SERVER)) {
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
