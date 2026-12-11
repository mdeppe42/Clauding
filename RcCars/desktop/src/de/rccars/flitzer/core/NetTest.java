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
 * <li>The relay alone: welcome, rooms, codes, relayed data, a full room.</li>
 * <li>Local network: one game opens, the other finds it by the search and joins; they race (two players and a
 * computer car), and both phones must see the same cars at the same places, start together, see the
 * items of the other and agree on the finish order.</li>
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
        relayBasics();
        Game a = game("Anna", 0, 0), b = game("Ben", 2, 1);
        lanRace(a, b);
        dropOut(a, b);
        a.net.disconnect();
        b.net.disconnect();
        serverRooms();
        System.out.println(ok ? "NETZTEST BESTANDEN" : "NETZTEST FEHLGESCHLAGEN");
        System.exit(ok ? 0 : 1);
    }

    private static Game game(String name, int car, int color) {
        Game g = new Game(new DesktopPlatform(null));
        g.resize(1280, 720);
        g.settings.netName = name;
        g.settings.car = car;
        g.settings.color = color;
        return g;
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
        NetClient c1 = new NetClient("127.0.0.1", port, "Eins"), c2 = new NetClient("127.0.0.1", port, "Zwei");
        check(await(c1, Proto.WELCOME, 3000) != null && await(c2, Proto.WELCOME, 3000) != null, "Begrüßung");
        c1.send(new Proto.Out(Proto.CREATE).str("Raum").bool(true).bytes(new byte[]{0, 0}));
        Proto.In room = await(c1, Proto.ROOM, 2000);
        String code = room != null ? room.str() : "";
        check(code.length() == 4, "Raum eröffnet, Code " + code);
        c2.send(new Proto.Out(Proto.LIST));
        Proto.In list = await(c2, Proto.ROOMS, 2000);
        check(list != null && list.u16() == 1 && list.str().equals(code), "Raum steht in der Liste");
        c2.send(new Proto.Out(Proto.JOIN).str(code.toLowerCase()).bytes(new byte[]{1, 1}));
        Proto.In r2 = await(c2, Proto.ROOM, 2000);
        if (r2 != null) {
            r2.str();
            r2.str();
            r2.i32();
            r2.bytes();
        }
        check(r2 != null && r2.u8() == 2, "Beitritt mit Code (klein geschrieben)");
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
        a.net.setup.ai = NetPlay.MAX_AI; // computer cars on top of the players, not only to fill free places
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
        int nc = 2 + NetPlay.MAX_AI;
        check(ra != null && rb != null && ra.cars.length == nc && rb.cars.length == nc,
                nc + " Autos: zwei Spieler, " + NetPlay.MAX_AI + " Computer");
        if (ra == null || rb == null || ra.cars.length != nc || rb.cars.length != nc) return;
        int remA = 0, remB = 0;
        for (int i = 0; i < nc; i++) {
            if (ra.cars[i].remote) remA++;
            if (rb.cars[i].remote) remB++;
            check(ra.cars[i].remote != rb.cars[i].remote, "Startplatz " + (i + 1) + ": "
                    + ra.cars[i].name + "/" + rb.cars[i].name + " fährt auf genau einem Handy");
        }
        check(remA == 1 && remB == nc - 1, "Anna fährt sich und die Computer, Ben nur sich");
        boolean colors = true;
        for (int i = 0; i < nc; i++) for (int j = i + 1; j < nc; j++) colors &= ra.cars[i].color != ra.cars[j].color;
        check(colors, "Jedes Auto hat eine eigene Farbe");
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
        for (int i = 0; i < nc; i++) {
            oa.append(ra.order[i].number).append(' ');
            ob.append(rb.order[i].number).append(' ');
        }
        check(oa.toString().equals(ob.toString()), "Gleiche Reihenfolge auf beiden Handys: " + oa + "/ " + ob);
        for (int i = 0; i < nc; i++) {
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
