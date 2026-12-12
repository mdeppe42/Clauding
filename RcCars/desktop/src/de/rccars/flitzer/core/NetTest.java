package de.rccars.flitzer.core;

import de.rccars.flitzer.core.net.Discovery;
import de.rccars.flitzer.core.net.NetClient;
import de.rccars.flitzer.core.net.Proto;
import de.rccars.flitzer.core.net.Relay;
import de.rccars.flitzer.desktop.DesktopPlatform;

import java.util.List;

/**
 * Multiplayer without phones: the relay and complete games in one process, driving on autopilot in real time.
 * <ol>
 * <li>Names: only safe characters, limited length; the first start asks for one; old custom tracks move into
 * the library.</li>
 * <li>The relay alone: welcome, rooms, codes, relayed data, a full room, names and oversized profiles cleaned.</li>
 * <li>Local network: one game opens, the other finds it by the search and joins; they race (two players and a
 * computer car), and both phones must see the same cars at the same places, start together, see the
 * items of the other and agree on the finish order.</li>
 * <li>Shared tracks: nothing travels unshared; sharing, the saving permission, broken shares turned away, a
 * race on a guest's track with the free multiplayer tuning.</li>
 * <li>A player drops out in the middle of a race: the other sees the car stop.</li>
 * <li>Server: rooms by code, as with the Docker server.</li>
 * </ol>
 */
public final class NetTest {
    private static boolean ok = true;

    private static void check(boolean cond, String what) {
        System.out.println((cond ? "  ok    " : "  FEHLER ") + what);
        if (!cond) ok = false;
    }

    public static void main(String[] args) throws Exception {
        if (args.length > 0) {
            // a server that runs elsewhere (e.g. the Docker container): rooms and a short race over it
            remoteServer(args[0]);
            System.out.println(ok ? "SERVERTEST BESTANDEN" : "SERVERTEST FEHLGESCHLAGEN");
            System.exit(ok ? 0 : 1);
        }
        names();
        library();
        relayBasics();
        Game a = game("Anna", 0, 0), b = game("Ben", 2, 1);
        lanRace(a, b);
        shareTracks(a, b);
        dropOut(a, b);
        a.net.disconnect();
        b.net.disconnect();
        serverRooms();
        System.out.println(ok ? "NETZTEST BESTANDEN" : "NETZTEST FEHLGESCHLAGEN");
        System.exit(ok ? 0 : 1);
    }

    private static Game game(String name, int car, int color) {
        DesktopPlatform pf = new DesktopPlatform(null);
        Game g = new Game(pf);
        g.resize(1280, 720);
        // the first start asks for the name
        boolean asked = g.screen == Game.NAME;
        pf.textAnswers.add(name);
        g.key(Game.KEY_ENTER, true);
        g.key(Game.KEY_ENTER, true);
        if (!asked || g.screen != Game.MENU || !g.settings.nameSet || !name.equals(g.settings.netName)) {
            check(false, "Name beim ersten Start: " + name);
        }
        g.settings.car = car;
        g.settings.color = color;
        return g;
    }

    // ------------------------------------------------------------------ names and the track library

    private static void names() {
        System.out.println("Namen:");
        check(Proto.validName("Zoë-Marie_2") && Proto.validName("Ünal Öz") && Proto.validName("  Max  Mustermann "),
                "Erlaubt: Buchstaben (auch Umlaute), Ziffern, Leerzeichen, - _ .");
        String[] bad = {"<script>x</script>", "Anna\nBob", "Eve\u202Egnp", "\u0000Null", "Tom\u200B", "名前", "Kim😀",
                "ABCDEFGHIJKLMNOPQ", "", "   ", "---", "Bob;DROP", "a/b\\c", "%s%n", "${jndi:x}"};
        boolean allBad = true;
        for (String b : bad) {
            if (Proto.validName(b)) {
                allBad = false;
                System.out.println("    angenommen: " + b);
            }
        }
        check(allBad, "Abgelehnt: Steuer- und Richtungszeichen, Sonderzeichen, Emoji, fremde Schriften, zu lang, leer");
        check(Proto.validName("Max") && !Proto.validName("\u0000Max") && !Proto.validName("Max\u0007"), "Steuerzeichen am Rand zählen");
        boolean safe = true;
        for (String b : bad) {
            String c = Proto.cleanName(b);
            safe &= c.length() > 0 && c.length() <= Proto.MAX_NAME;
            for (int i = 0; i < c.length(); i++) safe &= Proto.nameChar(c.charAt(i), false);
        }
        check(safe, "Bereinigt bleibt nur Erlaubtes, höchstens " + Proto.MAX_NAME + " Zeichen: „"
                + Proto.cleanName("<script>x</script>") + "“, „" + Proto.cleanName("Eve\u202Egnp") + "“, „"
                + Proto.cleanName("---") + "“");
        StringBuilder huge = new StringBuilder();
        for (int i = 0; i < 100000; i++) huge.append('x');
        check(Proto.cleanName(huge.toString()).length() == Proto.MAX_NAME && Proto.cleanTitle(huge.toString()).length() == Proto.MAX_TITLE,
                "Riesige Eingabe wird gekürzt");
        check(Proto.cleanTitle("Kurs (neu)!").equals("Kurs (neu)!") && Proto.cleanTitle("\n<b>").equals("b"),
                "Streckentitel: ein paar Zeichen mehr, sonst gleich streng");
        check(Proto.cleanCode("ab-c\u0000d123456").equals("ABCD1234"), "Raumcode: nur A–Z, 0–9, höchstens 8");
        // the name screen: what is not allowed is not taken as it is
        DesktopPlatform pf = new DesktopPlatform(null);
        Game g = new Game(pf);
        g.resize(1280, 720);
        pf.textAnswers.add("<b>Mia</b>\u202E");
        g.key(Game.KEY_ENTER, true);
        check(g.screen == Game.NAME && g.name.name.equals("bMiab") && !g.settings.nameSet,
                "Namensbildschirm: unerlaubte Zeichen werden entfernt und angezeigt („" + g.name.name + "“)");
        // tapping the field again, typing a proper name, then on
        pf.textAnswers.add("Mia");
        g.name.click(NameScreen.FIELD);
        g.key(Game.KEY_ENTER, true);
        check(g.screen == Game.MENU && g.settings.nameSet && g.settings.netName.equals("Mia"), "Name übernommen, weiter zum Menü");
    }

    private static void library() {
        System.out.println("Streckenbibliothek:");
        // a save of version 5.1: two of the three editor slots used, the second chosen, with a best lap
        DesktopPlatform pf = new DesktopPlatform(null);
        int nb = TrackDefs.count();
        String l0 = Editor.starter(1).encode(), l2 = Editor.starter(4).encode();
        pf.putString("editor_0", l0);
        pf.putString("editor_2", l2);
        pf.putInt("track", nb + 2);
        pf.putInt("bestlap_" + (nb + 2), 41234);
        pf.putString("net_name", "Ole");
        pf.putInt("name_set", 1);
        pf.putInt("car_layout", 2);
        pf.putInt("track_layout", 2);
        Game g = new Game(pf);
        TrackLib lib = g.settings.lib;
        check(lib.size() == 2 && lib.get(0).layout.equals(l0) && lib.get(1).layout.equals(l2), "Alte Editor-Plätze in der Bibliothek");
        check(lib.get(1).title.equals("Eigene Strecke 3") && lib.get(1).author.equals("Ole") && !lib.get(1).foreign,
                "Titel und Autor: " + lib.get(1).title + " von " + lib.get(1).author);
        check(g.settings.track == nb + 1 && g.settings.bestLap(nb + 1, 0) == 41234, "Gewählte Strecke und Bestzeit wandern mit");
        // many tracks, then one deleted: the records stay with their track
        for (int i = 0; i < 20; i++) lib.add(lib.freeTitle("Kurs"), "Ole", false, Editor.starter(i % 7).encode());
        g.rebuildDefs();
        check(lib.size() == 22 && g.trackCount() == nb + 22 && lib.titleUsed("Kurs 20", null), "Beliebig viele Strecken (22)");
        g.deleteCustom(lib.get(0));
        check(lib.size() == 21 && g.settings.bestLap(nb, 0) == 41234 && g.settings.track == nb,
                "Erste gelöscht: die nächste behält ihre Bestzeit und bleibt gewählt");
        check(lib.add("x", "y", false, "E2;0;1;CNaN,1,200,100;C5,5,200,100;C9,9,200,100") == null
                && Editor.decode("E2;0;1;C1e39,1,200,100;C5,5,200,100;C9,9,200,100") == null, "Kaputte Strecke wird nicht angenommen");
    }

    // ------------------------------------------------------------------ 1: the relay alone

    private static Proto.In await(NetClient c, int type, int ms) throws InterruptedException {
        long end = System.currentTimeMillis() + ms;
        while (System.currentTimeMillis() < end) {
            Proto.In m;
            while ((m = c.poll()) != null) if (m.type == type) return m;
            Thread.sleep(5);
        }
        return null;
    }

    private static void relayBasics() throws Exception {
        System.out.println("Relay:");
        Relay relay = new Relay("Testserver", null);
        int port = relay.start(0, false);
        NetClient c1 = new NetClient("127.0.0.1", port, " Eins\u0007<b>\u202E "), c2 = new NetClient("127.0.0.1", port, "Zwei");
        check(await(c1, Proto.WELCOME, 3000) != null && await(c2, Proto.WELCOME, 3000) != null, "Begrüßung");
        c1.send(new Proto.Out(Proto.CREATE).str("Raum").bool(true).bytes(new byte[]{0, 0}));
        Proto.In room = await(c1, Proto.ROOM, 2000);
        String code = room != null ? room.str() : "";
        check(code.length() == 4, "Raum eröffnet, Code " + code);
        c2.send(new Proto.Out(Proto.LIST));
        Proto.In list = await(c2, Proto.ROOMS, 2000);
        check(list != null && list.u16() == 1 && list.str().equals(code), "Raum steht in der Liste");
        c2.send(new Proto.Out(Proto.JOIN).str(code.toLowerCase()).bytes(new byte[Proto.MAX_PROFILE + 1]));
        Proto.In r2 = await(c2, Proto.ROOM, 2000);
        if (r2 != null) {
            r2.str();
            r2.str();
            r2.i32();
            r2.bytes();
        }
        check(r2 != null && r2.u8() == 2, "Beitritt mit Code (klein geschrieben)");
        String n1 = "";
        int prof2 = -1;
        if (r2 != null) {
            r2.i32();
            n1 = r2.str();
            r2.bytes();
            r2.u8();
            r2.i32();
            r2.str();
            prof2 = r2.bytes().length;
        }
        check(n1.equals("Einsb"), "Relay bereinigt Namen: „" + n1 + "“");
        check(prof2 == 0, "Zu großes Profil wird nicht gespeichert");
        c2.send(new Proto.Out(Proto.RELAY).i8(0).i32(0).bytes(new byte[]{9, 8, 7}));
        Proto.In rel = await(c1, Proto.RELAYED, 2000);
        check(rel != null && rel.i32() == c2.myId && rel.bytes().length == 3, "Daten werden weitergereicht");
        NetClient[] more = new NetClient[3];
        for (int i = 0; i < 3; i++) {
            more[i] = new NetClient("127.0.0.1", port, "Mehr" + i);
            await(more[i], Proto.WELCOME, 3000);
            more[i].send(new Proto.Out(Proto.JOIN).str(code).bytes(new byte[]{0, 0}));
        }
        Proto.In err = await(more[2], Proto.ERROR, 2000);
        check(err != null && err.str().contains("voll"), "Fünfter Spieler: Raum ist voll");
        long t0 = System.currentTimeMillis();
        while (!c1.clockSynced() && System.currentTimeMillis() - t0 < 3000) Thread.sleep(10);
        check(c1.clockSynced() && Math.abs(c1.serverNow() - relay.now()) < 30,
                "Uhr: Abweichung " + Math.abs(c1.serverNow() - relay.now()) + " ms, Ping " + c1.rtt() + " ms");
        c1.send(new Proto.Out(Proto.LEAVE));
        Proto.In closed = await(c2, Proto.CLOSED, 2000);
        check(closed != null, "Gastgeber geht: Raum schließt für alle");
        c1.close();
        c2.close();
        for (NetClient m : more) m.close();
        relay.stop();
    }

    // ------------------------------------------------------------------ the two games in real time

    private interface Until {
        boolean done();
    }

    private static long lastStep;

    /** Runs both games as phones would, until the condition holds or the time is up. */
    private static boolean run(Game a, Game b, float seconds, Until until, Watch watch) throws InterruptedException {
        long end = System.nanoTime() + (long) (seconds * 1e9);
        if (lastStep == 0) lastStep = System.nanoTime();
        while (System.nanoTime() < end) {
            long now = System.nanoTime();
            float dt = Math.min(0.05f, (now - lastStep) / 1e9f);
            lastStep = now;
            for (Game g : new Game[]{a, b}) {
                if (g == null) continue;
                if (g.race != null) g.race.autopilot = true;
                g.update(dt);
            }
            if (watch != null) watch.look(a, b);
            if (until.done()) return true;
            Thread.sleep(8);
        }
        return until.done();
    }

    private interface Watch {
        void look(Game a, Game b);
    }

    private static void lanRace(final Game a, final Game b) throws Exception {
        System.out.println("WLAN-Spiel:");
        a.show(Game.MULTI);
        b.show(Game.MULTI);
        a.net.hostLan();
        check(run(a, b, 5, () -> a.net.inRoom, null), "Spiel eröffnet (Port " + a.net.lanPort() + ")");
        // the second phone looks for games
        boolean found = run(a, b, 6, () -> !b.net.lanGames().isEmpty(), null);
        List<Discovery.Found> games = b.net.lanGames();
        check(found, "Suche findet das Spiel" + (found ? ": " + games.get(0).name + " auf " + games.get(0).host : ""));
        if (found) b.net.joinLan(games.get(0).host, games.get(0).port);
        else b.net.joinLan("127.0.0.1", a.net.lanPort());
        check(run(a, b, 5, () -> b.net.inRoom && a.net.peers.size() == 2, null), "Zweiter Spieler ist im Raum");
        check(b.screen == Game.MULTI && !b.net.isHost() && a.net.isHost(), "Lobby: Anna ist Gastgeberin");
        a.net.setup.track = 1;
        a.net.setup.laps = 1;
        a.net.setup.ai = 1;
        a.net.setup.weather = Settings.SUN;
        a.net.setupChanged();
        check(run(a, b, 3, () -> b.net.setup.track == 1 && b.net.setup.laps == 1, null), "Einstellungen kommen beim Gast an");
        // the guest picks another car in the menu
        b.settings.car = 3;
        b.net.profileChanged();
        check(run(a, b, 3, () -> peerCar(a, b.net.myId()) == 3, null), "Autowechsel des Gasts kommt beim Gastgeber an");
        check(a.net.canStart(), "Start möglich");
        a.net.hostStart();
        check(run(a, b, 30, () -> a.screen == Game.RACE && b.screen == Game.RACE, null), "Beide laden die Strecke");
        Race ra = a.race, rb = b.race;
        check(ra != null && rb != null && ra.cars.length == 3 && rb.cars.length == 3, "Drei Autos: zwei Spieler, ein Computer");
        if (ra == null || rb == null) return;
        int remA = 0, remB = 0;
        for (int i = 0; i < 3; i++) {
            if (ra.cars[i].remote) remA++;
            if (rb.cars[i].remote) remB++;
            check(ra.cars[i].remote != rb.cars[i].remote, "Startplatz " + (i + 1) + ": "
                    + ra.cars[i].name + "/" + rb.cars[i].name + " fährt auf genau einem Handy");
        }
        check(remA == 1 && remB == 2, "Anna fährt sich und den Computer, Ben nur sich");
        check(ra.player.spec == CarSpec.ALL[0] && rb.player.spec == CarSpec.ALL[3]
                && ra.cars[rb.player.number - 1].spec == CarSpec.ALL[3], "Autos wie gewählt, auch beim anderen");
        final long[] go = new long[2];
        final double[] diffSum = new double[1];
        final int[] diffN = new int[1];
        final float[] diffMax = new float[1];
        Watch w = (ga, gb) -> {
            Race x = ga.race, y = gb.race;
            if (x == null || y == null) return;
            if (go[0] == 0 && x.state != Race.COUNTDOWN) go[0] = System.nanoTime();
            if (go[1] == 0 && y.state != Race.COUNTDOWN) go[1] = System.nanoTime();
            if (x.state != Race.RUNNING || y.state == Race.COUNTDOWN) return;
            for (int i = 0; i < x.cars.length; i++) {
                Car p = x.cars[i], q = y.cars[i];
                if (p.finished || q.finished || p.respawn > 0 || q.respawn > 0 || p.air || q.air) continue;
                Car loc = p.remote ? q : p;
                // the copy runs a little behind: subtract the delay along the way
                float lag = 0.11f + 0.03f;
                float d = M.len(p.x - q.x, p.y - q.y) - loc.speed() * lag;
                d = Math.max(0, d);
                diffSum[0] += d;
                diffN[0]++;
                diffMax[0] = Math.max(diffMax[0], d);
            }
        };
        boolean finished = run(a, b, 150, () -> a.race != null && b.race != null && a.race.allFinished() && b.race.allFinished(), w);
        float startGap = Math.abs(go[0] - go[1]) / 1e6f;
        check(go[0] != 0 && go[1] != 0 && startGap < 60, "Gemeinsamer Start (Abstand " + Math.round(startGap) + " ms)");
        double avg = diffN[0] > 0 ? diffSum[0] / diffN[0] : 999;
        check(diffN[0] > 1000 && avg < 40, String.format("Fremde Autos am richtigen Ort: im Mittel %.1f, höchstens %.0f Einheiten"
                + " daneben (%d Proben)", avg, diffMax[0], diffN[0]));
        check(finished, "Alle im Ziel");
        StringBuilder oa = new StringBuilder(), ob = new StringBuilder();
        for (int i = 0; i < 3; i++) {
            oa.append(ra.order[i].number).append(' ');
            ob.append(rb.order[i].number).append(' ');
        }
        check(oa.toString().equals(ob.toString()), "Gleiche Reihenfolge auf beiden Handys: " + oa + "/ " + ob);
        for (int i = 0; i < 3; i++) {
            check(ra.cars[i].finishMs == rb.cars[i].finishMs, "Zielzeit " + ra.cars[i].name + ": " + M.time(ra.cars[i].finishMs)
                    + " / " + M.time(rb.cars[i].finishMs));
        }
        System.out.println("  Extras: Anna schickte " + a.net.itemsSent + ", bekam " + a.net.itemsReceived + "; Ben schickte "
                + b.net.itemsSent + ", bekam " + b.net.itemsReceived);
        check(a.net.itemsSent + b.net.itemsSent > 0, "Extras wurden benutzt");
        check(a.net.itemsReceived == b.net.itemsSent && b.net.itemsReceived == a.net.itemsSent, "Jedes Extra kam beim anderen an");
        // results, then both back in the room
        check(run(a, b, 6, () -> a.raceScreen.results && b.raceScreen.results, null), "Ergebnisliste");
        check(peerStatus(a, b.net.myId()) == Proto.ST_READY, "Ben steht bei Anna als „im Ziel“");
        b.raceScreen.click(10);
        a.raceScreen.click(10);
        check(run(a, b, 3, () -> a.screen == Game.MULTI && b.screen == Game.MULTI && a.net.canStart(), null),
                "Zurück in der Lobby, neues Rennen möglich");
    }

    private static int peerCar(Game g, int id) {
        for (NetPlay.Peer p : g.net.peers) if (p.id == id) return p.car;
        return -1;
    }

    private static int peerStatus(Game g, int id) {
        for (NetPlay.Peer p : g.net.peers) if (p.id == id) return p.status;
        return -1;
    }

    // ------------------------------------------------------------------ shared tracks and tuning

    private static NetPlay.Share shareOf(Game g, int owner) {
        for (NetPlay.Share sh : g.net.shares) if (sh.owner == owner) return sh;
        return null;
    }

    private static void shareTracks(final Game a, final Game b) throws Exception {
        System.out.println("Strecken teilen:");
        final int bid = b.net.myId();
        // Ben has two tracks of his own, Anna one
        TrackLib.Entry bk = b.settings.lib.add("Bens Kurs", "Ben", false, Editor.starter(3).encode());
        b.customChanged(bk, true);
        Editor other = Editor.starter(5);
        other.circles.get(3)[1] = 950;
        TrackLib.Entry bk2 = b.settings.lib.add("Geheim", "Ben", false, other.encode());
        b.customChanged(bk2, true);
        TrackLib.Entry ak = a.settings.lib.add("Annas Runde", "Anna", false, Editor.starter(0).encode());
        a.customChanged(ak, true);
        run(a, b, 1.5f, () -> false, null);
        check(a.net.shares.isEmpty() && b.net.shares.isEmpty() && a.net.trackChoices() == TrackDefs.count(),
                "Ohne Freigabe wird keine Strecke geschickt, der Gastgeber blättert nur durch die festen");
        // Ben shares one, first for driving only
        check(b.net.setShared(bk, true, false), "Ben gibt „Bens Kurs“ frei (nur fahren)");
        check(run(a, b, 3, () -> shareOf(a, bid) != null, null), "Freigabe kommt bei Anna an");
        NetPlay.Share sh = shareOf(a, bid);
        check(sh != null && sh.title.equals("Bens Kurs") && sh.author.equals("Ben") && !sh.maySave && a.net.shares.size() == 1,
                "Nur die freigegebene Strecke, mit Titel und Autor, Speichern nicht erlaubt");
        int libA = a.settings.lib.size();
        check(!a.net.saveShare(sh) && a.settings.lib.size() == libA, "Speichern ohne Erlaubnis geht nicht");
        b.net.setShared(bk, true, true);
        check(run(a, b, 3, () -> shareOf(a, bid) != null && shareOf(a, bid).maySave, null), "Ben erlaubt das Speichern");
        sh = shareOf(a, bid);
        check(a.net.saveShare(sh) && a.settings.lib.size() == libA + 1, "Anna speichert die Strecke");
        TrackLib.Entry saved = a.settings.lib.get(a.settings.lib.size() - 1);
        check(saved.foreign && saved.author.equals("Ben") && saved.title.equals("Bens Kurs"),
                "Bei Anna als fremde Strecke von Ben gespeichert (" + saved.title + ")");
        check(!a.net.saveShare(sh) && a.settings.lib.size() == libA + 1, "Kein zweites Mal");
        // broken and hostile shares from Ben's phone: what does not pass the checks is turned away
        int before = a.net.sharesRejected;
        StringBuilder longLayout = new StringBuilder("E2;0;1");
        while (longLayout.length() < 5000) longLayout.append(";C500,500,200,100");
        Proto.Out bad = new Proto.Out(0).i8(5).i8(40);
        bad.i32(1).str("Kaputt").str("Ben").bool(true).str("E2;0;1;CNaN,1,200,100;C5,5,200,100;C9,9,200,100");
        bad.i32(2).str("Zu lang").str("Ben").bool(true).str(longLayout.toString());
        bad.i32(3).str("Kreuzt\n<i>sich</i>\u202E und ist viel zu lang für einen Titel").str("\u0000").bool(true)
                .str("E2;0;1;C500,500,200,100;C1900,1200,200,100;C1900,500,200,100;C500,1200,200,100");
        bad.i32(4).str("<b>Gut\u0007</b>").str("Mallory\u202E").bool(false).str(Editor.starter(2).encode());
        bad.i32(4).str("Doppelt").str("Ben").bool(false).str(Editor.starter(2).encode());
        b.net.client.send(new Proto.Out(Proto.RELAY).i8(0).i32(0).bytes(bad.payload()));
        check(run(a, b, 3, () -> a.net.sharesRejected > before, null), "Kaputte Freigaben werden abgewiesen ("
                + (a.net.sharesRejected - before) + " von 5)");
        NetPlay.Share good = shareOf(a, bid);
        check(a.net.sharesRejected - before == 4 && a.net.shares.size() == 1 && good != null && good.id == 4
                && good.title.equals("bGutb") && good.author.equals("Mallory"),
                "Übrig bleibt nur die gültige, Titel und Autor bereinigt: „" + (good != null ? good.title + "“ von „" + good.author : "")
                        + "“");
        // Ben sends his real list again; the host chooses his track and allows tuning
        b.net.libChanged();
        check(run(a, b, 3, () -> shareOf(a, bid) != null && shareOf(a, bid).id == bk.id, null), "Bens Liste wieder da");
        check(b.net.setShared(bk2, true, false) && run(a, b, 3, () -> a.net.shares.size() == 2, null), "Zweite Freigabe von Ben");
        check(a.net.setShared(ak, true, false) && run(a, b, 3, () -> shareOf(b, a.net.myId()) != null, null),
                "Auch die Gastgeberin gibt eine frei");
        check(a.net.trackChoices() == TrackDefs.count() + 3, "Gastgeberin blättert durch 8 feste und 3 geteilte");
        int k = TrackDefs.count();
        while (a.net.chosenShare() == null || a.net.chosenShare().owner != bid || a.net.chosenShare().id != bk.id) {
            a.net.chooseTrack(k++);
        }
        a.net.setup.tuning = true;
        a.net.setup.laps = 1;
        a.net.setup.ai = 0;
        a.net.setupChanged();
        b.settings.setMpUpgrade(b.settings.car, Settings.UP_MOTOR, 3);
        b.settings.setMpUpgrade(b.settings.car, Settings.UP_TIRES, 2);
        b.net.profileChanged();
        check(run(a, b, 3, () -> b.net.setup.shareOwner == bid && b.net.setup.tuning && peerTuned(a, bid), null),
                "Ben sieht seine Strecke als gewählt, Anna sein Tuning");
        b.net.setShared(bk2, false, false);
        check(run(a, b, 3, () -> a.net.shares.size() == 2 && a.net.chosenShare() != null, null),
                "Ben nimmt eine andere Freigabe zurück, die gewählte bleibt");
        a.net.hostStart();
        check(run(a, b, 30, () -> a.screen == Game.RACE && b.screen == Game.RACE, null), "Beide laden Bens Strecke");
        if (a.screen != Game.RACE || b.screen != Game.RACE) return;
        check(a.defs[a.curTrack].name.equals("Bens Kurs") && b.defs[b.curTrack].name.equals("Bens Kurs")
                && a.settings.lib.get(a.curTrack - TrackDefs.count()) == saved && b.settings.lib.get(b.curTrack - TrackDefs.count()) == bk,
                "Beide fahren „Bens Kurs“ (Anna ihre gespeicherte Kopie, Ben seine)");
        Race ra = a.race, rb = b.race;
        Car benAtA = ra.cars[rb.player.number - 1];
        check(rb.player.spec.motor == 3 && rb.player.spec.tires == 2 && benAtA.spec.motor == 3 && ra.player.spec == CarSpec.ALL[0],
                "Tuning erlaubt: Ben fährt mit Motor 3 und Reifen 2, Anna ohne");
        boolean fin = run(a, b, 150, () -> a.race.allFinished() && b.race.allFinished(), null);
        check(fin && ra.cars[0].finishMs == rb.cars[0].finishMs && ra.cars[1].finishMs == rb.cars[1].finishMs,
                "Rennen auf der geteilten Strecke: gleiches Ergebnis auf beiden Seiten");
        check(run(a, b, 6, () -> a.raceScreen.results && b.raceScreen.results, null), "Ergebnisliste");
        b.raceScreen.click(10);
        a.raceScreen.click(10);
        check(run(a, b, 3, () -> a.screen == Game.MULTI && b.screen == Game.MULTI && a.net.canStart(), null), "Zurück in der Lobby");
        // the shared track is taken back: the host's choice falls back to a built-in one
        b.net.setShared(bk, false, false);
        check(run(a, b, 3, () -> a.net.setup.shareOwner == 0 && b.net.setup.shareOwner == 0 && a.net.shares.size() == 1, null),
                "Freigabe zurückgenommen: der Gastgeber fährt wieder eine feste Strecke");
        a.net.setup.tuning = false;
        a.net.setup.track = 1;
        a.net.setupChanged();
    }

    private static boolean peerTuned(Game g, int id) {
        for (NetPlay.Peer p : g.net.peers) if (p.id == id) return p.tune[Settings.UP_MOTOR] == 3 && p.tune[Settings.UP_TIRES] == 2;
        return false;
    }

    // ------------------------------------------------------------------ 3: a player drops out

    private static void dropOut(final Game a, final Game b) throws Exception {
        System.out.println("Abbruch:");
        a.net.setup.ai = 0;
        a.net.setup.laps = 3;
        a.net.setupChanged();
        run(a, b, 1, () -> false, null);
        a.net.hostStart();
        check(run(a, b, 30, () -> a.screen == Game.RACE && b.screen == Game.RACE && a.race.state == Race.RUNNING, null),
                "Zweites Rennen läuft");
        run(a, b, 4, () -> false, null);
        final Car bens = a.race.cars[b.race.player.number - 1];
        check(!bens.netGone && bens.speed() > 50, "Bens Auto fährt bei Anna");
        b.net.disconnect();
        long t0 = System.nanoTime();
        boolean gone = run(a, null, 8, () -> bens.netGone, null);
        check(gone, "Ben verlässt das Spiel: sein Auto ist nach " + Math.round((System.nanoTime() - t0) / 1e6) + " ms raus");
        check(a.net.peers.size() == 1, "Anna ist allein im Raum");
        int place = 0;
        for (int i = 0; i < a.race.order.length; i++) if (a.race.order[i] == bens) place = i + 1;
        check(place == a.race.order.length, "Ausgeschiedenes Auto ganz hinten");
        a.raceScreen.click(4);
        check(a.screen == Game.MENU && !a.net.inRoom && a.net.client == null, "Anna verlässt das Spiel");
    }

    // ------------------------------------------------------------------ a server elsewhere

    private static void remoteServer(String address) throws Exception {
        System.out.println("Server " + address + ":");
        final Game c = game("Clara", 1, 2), d = game("Dirk", 2, 3);
        c.show(Game.MULTI);
        d.show(Game.MULTI);
        c.net.connectServer(address);
        d.net.connectServer(address);
        check(run(c, d, 8, () -> c.net.online() && d.net.online() && d.net.roomsKnown, null),
                "Beide sind verbunden" + (c.net.client != null ? " mit „" + c.net.client.serverName + "“" : ""));
        c.net.createRoom();
        check(run(c, d, 6, () -> c.net.inRoom && findRoom(d, c.net.code), null), "Raum " + c.net.code + " steht in Dirks Liste");
        d.net.joinRoom(c.net.code);
        check(run(c, d, 6, () -> d.net.inRoom && c.net.peers.size() == 2, null), "Dirk ist mit dem Code beigetreten");
        c.net.setup.laps = 1;
        c.net.setup.ai = 0;
        c.net.setupChanged();
        run(c, d, 1, () -> false, null);
        c.net.hostStart();
        check(run(c, d, 30, () -> c.screen == Game.RACE && d.screen == Game.RACE, null), "Rennen über den Server geladen");
        final long[] go = new long[2];
        boolean fin = run(c, d, 120, () -> c.race.allFinished() && d.race.allFinished(), (x, y) -> {
            if (go[0] == 0 && x.race != null && x.race.state != Race.COUNTDOWN) go[0] = System.nanoTime();
            if (go[1] == 0 && y.race != null && y.race.state != Race.COUNTDOWN) go[1] = System.nanoTime();
        });
        check(go[0] != 0 && Math.abs(go[0] - go[1]) < 60_000_000L, "Gemeinsamer Start (Abstand "
                + Math.abs(go[0] - go[1]) / 1000000 + " ms)");
        check(fin, "Beide im Ziel");
        check(fin && c.race.order[0].number == d.race.order[0].number && c.race.cars[0].finishMs == d.race.cars[0].finishMs
                && c.race.cars[1].finishMs == d.race.cars[1].finishMs, "Gleiches Ergebnis auf beiden Seiten");
        c.net.disconnect();
        d.net.disconnect();
    }

    private static boolean findRoom(Game g, String code) {
        for (NetPlay.RoomInfo r : g.net.rooms) if (r.code.equals(code)) return true;
        return false;
    }

    // ------------------------------------------------------------------ 4: server with rooms

    private static void serverRooms() throws Exception {
        System.out.println("Server:");
        Relay server = new Relay("Rennserver", null);
        int port = server.start(0, false);
        final Game c = game("Clara", 1, 2), d = game("Dirk", 2, 3);
        c.show(Game.MULTI);
        d.show(Game.MULTI);
        c.net.connectServer("127.0.0.1:" + port);
        d.net.connectServer("localhost:" + port);
        check(run(c, d, 5, () -> c.net.online() && d.net.online() && d.net.roomsKnown, null), "Beide sind verbunden");
        c.net.createRoom();
        check(run(c, d, 5, () -> c.net.inRoom && d.net.rooms.size() == 1, null), "Raum " + c.net.code + " steht in Dirks Liste");
        d.net.joinRoom(c.net.code.toLowerCase());
        check(run(c, d, 5, () -> d.net.inRoom && c.net.peers.size() == 2, null), "Dirk ist mit dem Code beigetreten");
        d.net.leaveRoom();
        check(run(c, d, 5, () -> !d.net.inRoom && c.net.peers.size() == 1 && d.net.online(), null),
                "Dirk geht zurück in die Liste, Clara bleibt im Raum");
        d.net.joinRoom("ZZZZ");
        check(run(c, d, 3, () -> d.net.message != null && d.net.messageError, null), "Falscher Code: " + d.net.message);
        c.net.disconnect();
        d.net.disconnect();
        server.stop();
        Game e = game("Emil", 0, 0);
        e.net.connectServer("127.0.0.1:" + port);
        check(run(e, null, 7, () -> e.net.client == null && e.net.message != null, null), "Server aus: " + e.net.message);
    }
}
