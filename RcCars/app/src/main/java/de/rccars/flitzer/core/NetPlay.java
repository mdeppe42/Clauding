package de.rccars.flitzer.core;

import de.rccars.flitzer.core.net.Discovery;
import de.rccars.flitzer.core.net.NetClient;
import de.rccars.flitzer.core.net.Proto;
import de.rccars.flitzer.core.net.Relay;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * A multiplayer session: the connection to a relay (the host's phone in the local network, or a server),
 * the room with its players and race setup, and during a race the link that moves the other players' cars.
 * <p>
 * Every phone drives its own car (the host also the computer cars) and sends where it is 30 times a
 * second; the others show it a tenth of a second late, smoothly in between. Items are sent when they are
 * used: each phone then makes the missile, bomb or lightning itself, and what hits a car is decided on
 * the phone that drives it. All phones start the countdown at the same moment of the relay's clock.
 */
final class NetPlay implements Race.Link {
    static final int OFF = 0, LAN_HOST = 1, LAN_JOIN = 2, SERVER = 3;
    /** What the race messages between the players are. */
    private static final int R_START = 1, R_STATE = 2, R_ITEM = 3, R_GO = 4;
    /** Remote cars are shown this many milliseconds late, so there is always a newer position to move towards. */
    private static final int DELAY_MS = 110;
    private static final float SEND_INTERVAL = 1f / 30f;
    /** A remote car that has not been heard from this long counts as gone. */
    private static final int GONE_MS = 4000;
    /** The host starts the countdown at the latest this long after the start, even if someone is still loading. */
    private static final int LOAD_WAIT_MS = 30000;

    final Game game;
    int kind = OFF;
    NetClient client;
    private Relay relay;
    private Discovery discovery;
    /** A line for the screen (hints and errors) and how long it stays. */
    String message;
    float messageT;
    boolean messageError;

    /** A room on the server's list. */
    static final class RoomInfo {
        String code, name, host;
        int players, max;
        boolean racing;
    }

    final ArrayList<RoomInfo> rooms = new ArrayList<RoomInfo>();
    boolean roomsKnown;
    private float listT;
    private boolean joinFirstRoom;
    private String pendingJoin;
    private boolean pendingCreate;

    /** A player in the room. */
    static final class Peer {
        int id;
        String name = "";
        int car, color;
        String design = "";
        int status;
    }

    /** Computer cars the host can add, on top of the players: up to eight cars in all. */
    static final int MAX_AI = 4;

    /** What the host has chosen for the next race. */
    static final class Setup {
        int track, variant, weather, laps = 3, ai = 2, difficulty = 1;
        boolean items = true;

        byte[] encode() {
            return new Proto.Out(0).i8(track).i8(variant).i8(weather).i8(laps).i8(ai).i8(difficulty).bool(items).payload();
        }

        void decode(byte[] b) {
            if (b == null || b.length < 7) return;
            try {
                Proto.In in = new Proto.In(0, b);
                track = M.clamp(in.u8(), 0, TrackDefs.count() - 1);
                variant = M.clamp(in.u8(), 0, 3);
                weather = M.clamp(in.u8(), 0, 2);
                laps = M.clamp(in.u8(), 1, 9);
                ai = M.clamp(in.u8(), 0, MAX_AI);
                difficulty = M.clamp(in.u8(), 0, 2);
                items = in.bool();
            } catch (IOException ignored) {
            }
        }
    }

    /** Wi-Fi Direct: the network this phone spans (null while off) and whether it is being set up. */
    String wifiName, wifiPass;
    boolean wifiBusy;

    boolean inRoom;
    String code = "", roomName = "";
    int hostId;
    final ArrayList<Peer> peers = new ArrayList<Peer>();
    final Setup setup = new Setup();

    // the race
    boolean raceActive;
    private long seed;
    private Race.Entry[] roster;
    private int[] owner;
    private long startAt = -1;
    private long startedAt;
    private boolean goSent;
    private Race race;
    private Snap[] snaps;
    private float sendT;
    private final ArrayList<byte[]> itemQueue = new ArrayList<byte[]>();
    /** Items sent and received in races (for the test). */
    int itemsSent, itemsReceived;
    /** The race could not reach the others any more (shown once in the race). */
    private boolean lostShown;

    NetPlay(Game game) {
        this.game = game;
    }

    // ------------------------------------------------------------------ state for the screen

    boolean online() {
        return client != null && client.state() == NetClient.ONLINE;
    }

    boolean connecting() {
        return client != null && client.state() == NetClient.CONNECTING;
    }

    boolean isHost() {
        return client != null && inRoom && hostId == client.myId;
    }

    int myId() {
        return client != null ? client.myId : -1;
    }

    Peer me() {
        for (Peer p : peers) if (p.id == myId()) return p;
        return null;
    }

    /** Games found in the local network (empty unless the search runs). */
    List<Discovery.Found> lanGames() {
        return discovery != null ? discovery.list() : new ArrayList<Discovery.Found>();
    }

    String playerName() {
        Settings st = game.settings;
        if (st.netName == null || st.netName.trim().length() == 0) {
            st.netName = "Spieler " + (10 + new Random().nextInt(90));
            st.save();
        }
        return Proto.cleanName(st.netName);
    }

    void say(String text, boolean error) {
        message = text;
        messageError = error;
        messageT = error ? 6f : 4f;
    }

    /** True while the host can start: nobody is still in a race. */
    boolean canStart() {
        if (!isHost()) return false;
        for (Peer p : peers) if (p.status >= Proto.ST_LOADING) return false;
        return true;
    }

    // ------------------------------------------------------------------ connecting

    /** The LAN search for the first page of the multiplayer screen. */
    void searchLan(boolean on) {
        if (on && discovery == null) discovery = new Discovery();
        else if (!on && discovery != null) {
            discovery.stop();
            discovery = null;
        }
    }

    /** Opens a game in the local network: the relay runs on this phone, the others find it. */
    void hostLan() {
        disconnect();
        Relay r = new Relay(playerName(), null);
        try {
            try {
                r.start(Proto.PORT, true);
            } catch (IOException e) {
                r.start(0, true);
            }
        } catch (IOException e) {
            say("Spiel konnte nicht eröffnet werden: " + e.getMessage(), true);
            return;
        }
        relay = r;
        kind = LAN_HOST;
        game.platform.netLock(true);
        client = open("127.0.0.1", r.port());
    }

    /**
     * Without a router: this phone spans a Wi-Fi Direct network, the others join it in their Wi-Fi settings,
     * and the game is opened in it like in any Wi-Fi.
     */
    void openWifiDirect() {
        if (wifiBusy) return;
        disconnect();
        wifiBusy = true;
        say("Das Netz wird aufgespannt ...", false);
        game.platform.wifiDirect(true, new Platform.WifiReply() {
            @Override
            public void group(String name, String password, String error) {
                wifiBusy = false;
                if (error != null) {
                    say(error, true);
                    return;
                }
                hostLan();
                wifiName = name;
                wifiPass = password;
                if (relay != null) say("Netz „" + name + "“ ist offen. Die anderen verbinden sich damit.", false);
            }
        });
    }

    /** The port of the own relay (LAN host), or the standard port. */
    int lanPort() {
        return relay != null ? relay.port() : Proto.PORT;
    }

    /** Joins the game of a phone in the local network. */
    void joinLan(String host, int port) {
        disconnect();
        kind = LAN_JOIN;
        joinFirstRoom = true;
        game.platform.netLock(true);
        client = open(host, port);
    }

    /** Connects to a server ("name" or "name:port"). */
    void connectServer(String address) {
        disconnect();
        String a = address == null ? "" : address.trim();
        if (a.length() == 0) {
            say("Bitte zuerst die Adresse des Servers eingeben.", true);
            return;
        }
        int port = Proto.PORT;
        int colon = a.lastIndexOf(':');
        if (colon > 0 && a.indexOf(':') == colon) {
            try {
                port = Integer.parseInt(a.substring(colon + 1).trim());
            } catch (NumberFormatException e) {
                say("Die Portnummer stimmt nicht: " + a.substring(colon + 1), true);
                return;
            }
            a = a.substring(0, colon).trim();
        }
        kind = SERVER;
        roomsKnown = false;
        rooms.clear();
        listT = 0;
        client = open(a, port);
    }

    /** Server: opens a room; it shows up in the list of the others. */
    void createRoom() {
        if (!online()) return;
        client.send(new Proto.Out(Proto.CREATE).str(playerName()).bool(true).bytes(profile()));
    }

    /** Server: joins a room by its code. */
    void joinRoom(String roomCode) {
        if (roomCode == null) return;
        String c = roomCode.trim().toUpperCase(java.util.Locale.ROOT);
        if (c.length() == 0) return;
        if (online()) client.send(new Proto.Out(Proto.JOIN).str(c).bytes(profile()));
        else pendingJoin = c;
    }

    /** Leaves the room; on a server the list of rooms comes back, in the LAN the connection ends. */
    void leaveRoom() {
        if (kind == SERVER && online()) {
            client.send(new Proto.Out(Proto.LEAVE));
            inRoom = false;
            peers.clear();
            listT = 0;
        } else {
            disconnect();
        }
    }

    private NetClient open(String host, int port) {
        NetClient c = new NetClient(host, port, playerName());
        c.bulkKind = R_STATE;
        return c;
    }

    /** Ends everything: connection, own relay, search. */
    void disconnect() {
        if (wifiName != null) game.platform.wifiDirect(false, null);
        wifiName = null;
        wifiPass = null;
        if (client != null) client.close();
        client = null;
        if (relay != null) relay.stop();
        relay = null;
        if (kind != OFF) game.platform.netLock(false);
        kind = OFF;
        inRoom = false;
        peers.clear();
        rooms.clear();
        roomsKnown = false;
        joinFirstRoom = false;
        pendingJoin = null;
        pendingCreate = false;
        if (raceActive) markAllGone();
    }

    /** Own car and look for the others. */
    private byte[] profile() {
        Settings st = game.settings;
        return new Proto.Out(0).i8(st.car).i8(st.color).str(game.designs[st.car].encode()).payload();
    }

    /** The car or its look changed: tell the room. */
    void profileChanged() {
        if (online() && inRoom) client.send(new Proto.Out(Proto.PROFILE).bytes(profile()));
    }

    /** Host: the race setup changed. */
    void setupChanged() {
        if (isHost()) client.send(new Proto.Out(Proto.SETUP).bytes(setup.encode()));
    }

    private void status(int st) {
        if (online()) client.send(new Proto.Out(Proto.STATUS).i8(st));
    }

    private void relay(byte[] data, boolean echo) {
        if (online()) client.send(new Proto.Out(Proto.RELAY).i8(echo ? 1 : 0).i32(0).bytes(data));
    }

    /** The phone's addresses in the local network (shown to the others in case the search does not find it). */
    String lanAddresses() {
        List<String> a = Discovery.ownAddresses();
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < a.size() && i < 3; i++) {
            if (b.length() > 0) b.append("  ·  ");
            b.append(a.get(i));
        }
        return b.toString();
    }

    // ------------------------------------------------------------------ every frame

    void update(float dt) {
        if (messageT > 0) messageT -= dt;
        if (discovery != null && game.screen != Game.MULTI) searchLan(false);
        if (client == null) return;
        Proto.In m;
        while (client != null && (m = client.poll()) != null) {
            try {
                handle(m);
            } catch (IOException e) {
                // a broken message: skip it
            }
        }
        if (client == null) return;
        if (client.state() == NetClient.CLOSED) {
            String why = client.error();
            boolean wasRace = raceActive;
            disconnect();
            say(why != null ? why : "Verbindung beendet", true);
            if (wasRace && race != null && !lostShown) {
                lostShown = true;
                race.showBanner("Verbindung verloren", 2.5f, 0xFFFF8A80);
            }
            return;
        }
        if (kind == SERVER && online() && !inRoom) {
            listT -= dt;
            if (listT <= 0) {
                client.send(new Proto.Out(Proto.LIST));
                listT = 2.5f;
            }
        }
        // host: once everybody has loaded the track, the countdown starts for all at the same moment
        if (raceActive && isHost() && !goSent && race != null) {
            boolean all = true;
            for (int i = 0; i < owner.length; i++) {
                if (roster[i].ai) continue;
                Peer p = peer(owner[i]);
                if (p != null && p.status < Proto.ST_LOADED) all = false;
            }
            if (all || client.serverNow() - startedAt > LOAD_WAIT_MS) {
                goSent = true;
                relay(new Proto.Out(0).i8(R_GO).i64(client.serverNow() + 600).payload(), true);
            }
        }
    }

    private Peer peer(int id) {
        for (Peer p : peers) if (p.id == id) return p;
        return null;
    }

    private void handle(Proto.In m) throws IOException {
        switch (m.type) {
            case Proto.WELCOME:
                if (kind == LAN_HOST) {
                    client.send(new Proto.Out(Proto.CREATE).str(playerName()).bool(true).bytes(profile()));
                } else if (kind == LAN_JOIN) {
                    client.send(new Proto.Out(Proto.LIST));
                } else {
                    client.send(new Proto.Out(Proto.LIST));
                    listT = 2.5f;
                    if (pendingJoin != null) {
                        joinRoom(pendingJoin);
                        pendingJoin = null;
                    }
                    if (pendingCreate) {
                        pendingCreate = false;
                        createRoom();
                    }
                }
                break;
            case Proto.ERROR:
                say(m.str(), true);
                break;
            case Proto.ROOMS: {
                rooms.clear();
                int n = m.u16();
                for (int i = 0; i < n; i++) {
                    RoomInfo r = new RoomInfo();
                    r.code = m.str();
                    r.name = m.str();
                    r.players = m.u8();
                    r.max = m.u8();
                    r.racing = m.bool();
                    r.host = m.str();
                    rooms.add(r);
                }
                roomsKnown = true;
                if (joinFirstRoom && !inRoom) {
                    joinFirstRoom = false;
                    if (rooms.isEmpty()) {
                        say("Beim Gastgeber ist kein Spiel offen.", true);
                        disconnect();
                    } else {
                        client.send(new Proto.Out(Proto.JOIN).str(rooms.get(0).code).bytes(profile()));
                    }
                }
                break;
            }
            case Proto.ROOM:
                room(m);
                break;
            case Proto.CLOSED: {
                String why = m.str();
                inRoom = false;
                peers.clear();
                if (raceActive) markAllGone();
                if (kind == SERVER) {
                    say(why, true);
                    listT = 0;
                } else {
                    disconnect();
                    say(why, true);
                }
                break;
            }
            case Proto.RELAYED: {
                int from = m.i32();
                byte[] data = m.bytes();
                relayed(from, data);
                break;
            }
            default:
                break;
        }
    }

    private void room(Proto.In m) throws IOException {
        boolean was = inRoom;
        code = m.str();
        roomName = m.str();
        hostId = m.i32();
        byte[] set = m.bytes();
        int n = m.u8();
        ArrayList<Peer> list = new ArrayList<Peer>();
        for (int i = 0; i < n; i++) {
            Peer p = new Peer();
            p.id = m.i32();
            p.name = m.str();
            byte[] prof = m.bytes();
            p.status = m.u8();
            if (prof.length >= 2) {
                Proto.In pi = new Proto.In(0, prof);
                p.car = M.clamp(pi.u8(), 0, CarSpec.ALL.length - 1);
                p.color = M.clamp(pi.u8(), 0, CarSpec.COLORS.length - 1);
                if (pi.more()) p.design = pi.str();
            }
            list.add(p);
        }
        peers.clear();
        peers.addAll(list);
        inRoom = true;
        if (hostId == myId()) {
            if (!was) setupChanged();
        } else {
            setup.decode(set);
        }
        if (!was) {
            say(hostId == myId() ? "Spiel eröffnet. Warte auf Mitspieler ..." : "Du bist im Raum von " + hostName() + ".", false);
            game.netRoomEntered();
        }
        // players who left during the race: their cars stop
        if (raceActive && race != null) {
            for (int i = 0; i < owner.length; i++) {
                if (race.cars[i].remote && peer(owner[i]) == null) gone(race.cars[i]);
            }
        }
    }

    String hostName() {
        Peer h = peer(hostId);
        return h != null ? h.name : "?";
    }

    // ------------------------------------------------------------------ starting a race

    /** Host: starts the race for everybody in the room, with as many computer cars as chosen. */
    void hostStart() {
        if (!canStart()) return;
        Random r = new Random();
        long sd = r.nextLong();
        int humans = Math.min(peers.size(), Proto.MAX_PLAYERS);
        int ais = M.clamp(setup.ai, 0, MAX_AI);
        int n = humans + ais;
        // computer cars at the front of the grid, the players behind them in random order
        int[] order = new int[humans];
        for (int i = 0; i < humans; i++) order[i] = i;
        for (int i = humans - 1; i > 0; i--) {
            int j = r.nextInt(i + 1);
            int t = order[i];
            order[i] = order[j];
            order[j] = t;
        }
        boolean[] usedColor = new boolean[CarSpec.COLORS.length];
        int[] names = {0, 1, 2, 3, 4, 5};
        for (int i = names.length - 1; i > 0; i--) {
            int j = r.nextInt(i + 1);
            int t = names[i];
            names[i] = names[j];
            names[j] = t;
        }
        Proto.Out o = new Proto.Out(0).i8(R_START).i64(sd);
        o.i8(setup.track).i8(setup.variant).i8(setup.weather).i8(setup.laps).i8(setup.difficulty).bool(setup.items);
        o.i8(n);
        int[] humanColor = new int[humans];
        for (int k = 0; k < humans; k++) {
            Peer p = peers.get(order[k]);
            int c = p.color;
            for (int t = 0; usedColor[c] && t < usedColor.length; t++) c = (c + 1) % usedColor.length;
            usedColor[c] = true;
            humanColor[k] = c;
        }
        for (int a = 0; a < ais; a++) {
            int c = 0;
            while (c < usedColor.length - 1 && usedColor[c]) c++;
            usedColor[c] = true;
            o.i32(myId()).bool(true).str(CarSpec.AI_NAMES[names[a]]).i8(r.nextInt(CarSpec.ALL.length))
                    .i32(CarSpec.COLORS[c]).str("");
        }
        for (int k = 0; k < humans; k++) {
            Peer p = peers.get(order[k]);
            o.i32(p.id).bool(false).str(p.name).i8(p.car).i32(CarSpec.COLORS[humanColor[k]]).str(p.design);
        }
        relay(o.payload(), true);
    }

    private void relayed(int from, byte[] data) throws IOException {
        if (data.length == 0) return;
        Proto.In in = new Proto.In(0, data);
        int what = in.u8();
        switch (what) {
            case R_START:
                if (from == hostId) startRace(in);
                break;
            case R_GO:
                if (from == hostId && raceActive) {
                    startAt = in.i64();
                    status(Proto.ST_RACING);
                }
                break;
            case R_STATE:
                if (raceActive && snaps != null) states(from, in);
                break;
            case R_ITEM:
                if (raceActive && race != null) itemQueue.add(data);
                break;
            default:
                break;
        }
    }

    private void startRace(Proto.In in) throws IOException {
        seed = in.i64();
        Setup s = setup;
        s.track = M.clamp(in.u8(), 0, TrackDefs.count() - 1);
        s.variant = M.clamp(in.u8(), 0, 3);
        s.weather = M.clamp(in.u8(), 0, 2);
        s.laps = M.clamp(in.u8(), 1, 9);
        s.difficulty = M.clamp(in.u8(), 0, 2);
        s.items = in.bool();
        int n = M.clamp(in.u8(), 1, 8);
        roster = new Race.Entry[n];
        owner = new int[n];
        boolean mine = false;
        for (int i = 0; i < n; i++) {
            Race.Entry e = new Race.Entry();
            owner[i] = in.i32();
            e.ai = in.bool();
            e.name = Proto.cleanName(in.str());
            int car = M.clamp(in.u8(), 0, CarSpec.ALL.length - 1);
            // everybody drives the car as it comes from the factory: tuning is for the championship
            e.spec = CarSpec.ALL[car];
            e.color = in.i32();
            String des = in.str();
            e.design = e.ai || des.length() == 0 ? null : Design.decode(des, car);
            e.local = owner[i] == myId();
            if (e.local && !e.ai) mine = true;
            roster[i] = e;
        }
        if (!mine) return;
        raceActive = true;
        startAt = -1;
        goSent = false;
        startedAt = client.serverNow();
        race = null;
        snaps = new Snap[n];
        for (int i = 0; i < n; i++) snaps[i] = new Snap();
        itemQueue.clear();
        lostShown = false;
        status(Proto.ST_LOADING);
        game.startNetRace(s.track, s.variant, s.weather, s.laps, s.difficulty, seed);
    }

    /** The race of the start message (called by the game when it loads the track). */
    Race createRace(Track t) {
        Race.Options o = new Race.Options();
        o.weather = setup.weather;
        o.items = setup.items;
        o.assist = game.settings.assist;
        o.rosterSeed = seed;
        o.roster = roster;
        o.link = this;
        Race r = new Race(t, CarSpec.ALL[0], CarSpec.COLORS[0], setup.laps, setup.difficulty, true, seed, o);
        race = r;
        return r;
    }

    /** The track is loaded: waiting for the others. */
    void raceLoaded(Race r) {
        race = r;
        status(startAt >= 0 ? Proto.ST_RACING : Proto.ST_LOADED);
    }

    /** The player left the race screen (results done or given up): back in the room. */
    void raceLeft() {
        raceActive = false;
        race = null;
        snaps = null;
        itemQueue.clear();
        status(Proto.ST_LOBBY);
    }

    /** This phone's player is in: the host may start the next race once all are. */
    void finishedRace() {
        status(Proto.ST_READY);
    }

    /** For the start of a race: who it waits for. */
    String waitText() {
        if (startAt >= 0) return "Gleich geht's los";
        StringBuilder b = new StringBuilder();
        int n = 0;
        for (Peer p : peers) {
            if (p.id == myId() || p.status >= Proto.ST_LOADED || p.status < Proto.ST_LOADING) continue;
            if (n++ > 0) b.append(", ");
            b.append(p.name);
        }
        return n == 0 ? "Warte auf den Start" : "Warte auf " + b;
    }

    /** Whether the race waits for the other players to load. */
    boolean waiting() {
        return raceActive && startAt < 0;
    }

    // ------------------------------------------------------------------ the race link

    @Override
    public void step(Race r, float dt) {
        if (client == null) {
            // offline now: the race goes on alone
            r.hold = false;
            return;
        }
        long now = client.serverNow();
        if (startAt >= 0) {
            float cd = (startAt + 3500 - now) / 1000f;
            if (r.state == Race.COUNTDOWN) {
                r.hold = false;
                r.countdown = Math.max(cd, 0f) + dt;
            } else {
                // the race clock follows the common clock (it jumps after the app was in the background)
                float want = -cd, diff = want - r.time;
                if (diff > 0.25f) r.time = want;
                else if (diff > -0.25f) r.time += diff * 0.02f;
            }
        }
        if (snaps != null) {
            long show = now - DELAY_MS;
            long local = System.nanoTime() / 1000000L;
            for (int i = 0; i < r.cars.length && i < snaps.length; i++) {
                Car c = r.cars[i];
                if (!c.remote) continue;
                Snap s = snaps[i];
                if (c.netGone) {
                    // the app of that player was in the background a while and is back
                    if (s.arrived > 0 && local - s.arrived < 300 && peer(owner[i]) != null) back(c);
                    else continue;
                }
                if (s.count > 0) s.apply(c, show);
                if (r.state != Race.COUNTDOWN && s.arrived > 0 && local - s.arrived > GONE_MS) gone(c);
            }
        }
        for (int q = 0; q < itemQueue.size(); q++) remoteItem(r, itemQueue.get(q));
        itemQueue.clear();
        sendT += dt;
        if (sendT >= SEND_INTERVAL) {
            sendT = Math.min(sendT - SEND_INTERVAL, SEND_INTERVAL);
            sendState(r, now);
        }
    }

    @Override
    public void itemUsed(Race r, Car c, int kind, Car target) {
        int slot = c.number - 1;
        Proto.Out o = new Proto.Out(0).i8(R_ITEM).i8(slot).i8(kind).i8(target != null ? target.number - 1 : 255);
        o.f32(c.x).f32(c.y).f32(c.z).f32(c.a).f32(c.vx).f32(c.vy).i8(c.level).i16(c.idx).i8(c.br).i16(c.bj);
        relay(o.payload(), false);
        itemsSent++;
    }

    private void remoteItem(Race r, byte[] data) {
        try {
            Proto.In in = new Proto.In(0, data);
            in.u8();
            int slot = in.u8(), kind = in.u8(), tgt = in.u8();
            if (slot >= r.cars.length) return;
            Car c = r.cars[slot];
            if (!c.remote) return;
            Car target = tgt < r.cars.length ? r.cars[tgt] : null;
            // the item starts where the car was when it was used, not where it is shown now
            float x = c.x, y = c.y, z = c.z, a = c.a, vx = c.vx, vy = c.vy;
            int level = c.level, idx = c.idx, br = c.br, bj = c.bj;
            c.x = in.f32();
            c.y = in.f32();
            c.z = in.f32();
            c.a = in.f32();
            c.vx = in.f32();
            c.vy = in.f32();
            c.level = in.u8();
            c.idx = M.clamp(in.u16(), 0, r.track.n - 1);
            c.br = in.i8();
            c.bj = in.u16();
            if (c.br >= r.track.branches.length) c.br = -1;
            if (c.br >= 0) c.bj = M.clamp(c.bj, 0, r.track.branches[c.br].path.n - 1);
            r.items.useRemote(c, kind, target);
            itemsReceived++;
            c.x = x;
            c.y = y;
            c.z = z;
            c.a = a;
            c.vx = vx;
            c.vy = vy;
            c.level = level;
            c.idx = idx;
            c.br = br;
            c.bj = bj;
        } catch (IOException ignored) {
        }
    }

    private void sendState(Race r, long now) {
        int n = 0;
        for (Car c : r.cars) if (!c.remote) n++;
        if (n == 0) return;
        Proto.Out o = new Proto.Out(0).i8(R_STATE).i64(now).i8(n);
        for (Car c : r.cars) {
            if (c.remote) continue;
            o.i8(c.number - 1);
            o.f32(c.x).f32(c.y).f32(c.z).f32(c.a).f32(c.vx).f32(c.vy).f32(c.vz);
            o.f32(c.steer).f32(c.wheelSpin).f32(c.pitch).f32(c.roll).f32(c.progress);
            int fl = (c.air ? 1 : 0) | (c.inBrake > 0 ? 2 : 0) | (c.puddle ? 4 : 0) | (c.turboItem ? 8 : 0)
                    | (c.finished ? 16 : 0);
            o.i8(fl);
            o.i8(tenths(c.turbo)).i8(tenths(c.shield)).i8(tenths(c.phantom)).i8(tenths(c.magnet)).i8(tenths(c.jammed))
                    .i8(tenths(c.shock)).i8(tenths(c.ghost)).i8(tenths(c.respawn));
            o.i8(c.surface).i8(Math.min(255, (int) (c.skid / 2f))).i8((int) (c.dirt * 255f)).i8((int) (c.turboCharge * 255f));
            o.i8(c.level).i16(c.idx).i8(c.br).i16(c.bj).i8(c.laps + 1).i8(c.sector).i32(c.finishMs).i32(c.bestLapMs).i8(c.item);
        }
        relay(o.payload(), false);
    }

    private static int tenths(float s) {
        return M.clamp(Math.round(s * 10f), 0, 255);
    }

    private void states(int from, Proto.In in) throws IOException {
        long t = in.i64();
        int n = in.u8();
        for (int k = 0; k < n; k++) {
            int slot = in.u8();
            float[] f = new float[Snap.NF];
            for (int i = 0; i < Snap.NF; i++) f[i] = in.f32();
            int[] v = new int[Snap.NK];
            v[Snap.FLAGS] = in.u8();
            for (int i = Snap.TURBO; i <= Snap.RESPAWN; i++) v[i] = in.u8();
            v[Snap.SURFACE] = in.u8();
            v[Snap.SKID] = in.u8();
            v[Snap.DIRT] = in.u8();
            v[Snap.CHARGE] = in.u8();
            v[Snap.LEVEL] = in.u8();
            v[Snap.IDX] = in.u16();
            v[Snap.BR] = in.i8();
            v[Snap.BJ] = in.u16();
            v[Snap.LAPS] = in.u8() - 1;
            v[Snap.SECTOR] = in.u8();
            v[Snap.FINISH] = in.i32();
            v[Snap.BEST] = in.i32();
            v[Snap.ITEM] = in.u8();
            // only the owner of a car may move it
            if (slot < owner.length && owner[slot] == from && slot < snaps.length) snaps[slot].add(t, f, v);
        }
    }

    /** A remote car whose player is gone: it stays as a see-through wreck and drops to the end of the order. */
    private void gone(Car c) {
        if (c.netGone) return;
        c.netGone = true;
        c.phantom = 9999f;
        c.vx = c.vy = 0;
        c.turbo = 0;
        if (!c.finished) c.progress = -1e6f - c.number;
        if (race != null) race.showBanner(c.name + " ist raus", 1.8f, 0xFFFFCC80);
    }

    private void back(Car c) {
        c.netGone = false;
        c.phantom = 0;
        if (race != null) race.showBanner(c.name + " ist zurück", 1.5f, 0xFFB9F6CA);
    }

    private void markAllGone() {
        if (race == null) return;
        for (Car c : race.cars) if (c.remote) gone(c);
    }

    /** The last positions of one remote car. */
    static final class Snap {
        static final int N = 24;
        static final int X = 0, Y = 1, Z = 2, A = 3, VX = 4, VY = 5, VZ = 6, STEER = 7, SPIN = 8, PITCH = 9, ROLL = 10,
                PROG = 11, NF = 12;
        static final int FLAGS = 0, TURBO = 1, SHIELD = 2, PHANTOM = 3, MAGNET = 4, JAMMED = 5, SHOCK = 6, GHOST = 7,
                RESPAWN = 8, SURFACE = 9, SKID = 10, DIRT = 11, CHARGE = 12, LEVEL = 13, IDX = 14, BR = 15, BJ = 16,
                LAPS = 17, SECTOR = 18, FINISH = 19, BEST = 20, ITEM = 21, NK = 22;
        final long[] t = new long[N];
        final float[][] f = new float[N][];
        final int[][] k = new int[N][];
        int count, head = -1;
        long arrived;

        void add(long time, float[] fv, int[] kv) {
            arrived = System.nanoTime() / 1000000L;
            if (count > 0 && time <= t[head]) return;
            head = (head + 1) % N;
            t[head] = time;
            f[head] = fv;
            k[head] = kv;
            count = Math.min(count + 1, N);
        }

        void apply(Car c, long show) {
            int newest = head;
            if (show >= t[newest]) {
                // nothing newer yet: a little further along its path, at most a quarter second
                set(c, f[newest], k[newest]);
                float dt = Math.min(show - t[newest], 250) / 1000f;
                c.x += c.vx * dt;
                c.y += c.vy * dt;
                if (c.air) c.z = Math.max(0f, c.z + c.vz * dt - 0.5f * Car.GRAVITY * dt * dt);
                return;
            }
            int i = newest;
            for (int n = 1; n < count; n++) {
                int j = (i - 1 + N) % N;
                if (t[j] <= show) {
                    float u = (show - t[j]) / (float) Math.max(1, t[i] - t[j]);
                    float[] a = f[j], b = f[i];
                    // put back on the road after a fall: jump, do not glide
                    if (M.len(b[X] - a[X], b[Y] - a[Y]) > 260f) {
                        set(c, u < 0.5f ? a : b, k[i]);
                        return;
                    }
                    set(c, b, k[i]);
                    c.x = M.lerp(a[X], b[X], u);
                    c.y = M.lerp(a[Y], b[Y], u);
                    c.z = M.lerp(a[Z], b[Z], u);
                    c.a = M.wrapAngle(a[A] + M.wrapAngle(b[A] - a[A]) * u);
                    c.vx = M.lerp(a[VX], b[VX], u);
                    c.vy = M.lerp(a[VY], b[VY], u);
                    c.vz = M.lerp(a[VZ], b[VZ], u);
                    c.steer = M.lerp(a[STEER], b[STEER], u);
                    c.wheelSpin = M.lerp(a[SPIN], b[SPIN], u);
                    c.pitch = M.lerp(a[PITCH], b[PITCH], u);
                    c.roll = M.lerp(a[ROLL], b[ROLL], u);
                    if (!c.finished) c.progress = M.lerp(a[PROG], b[PROG], u);
                    return;
                }
                i = j;
            }
            set(c, f[i], k[i]);
        }

        private static void set(Car c, float[] v, int[] s) {
            c.x = v[X];
            c.y = v[Y];
            c.z = v[Z];
            c.a = v[A];
            c.vx = v[VX];
            c.vy = v[VY];
            c.vz = v[VZ];
            c.steer = v[STEER];
            c.wheelSpin = v[SPIN];
            c.pitch = v[PITCH];
            c.roll = v[ROLL];
            int fl = s[FLAGS];
            c.air = (fl & 1) != 0;
            c.inBrake = (fl & 2) != 0 ? 1f : 0f;
            c.puddle = (fl & 4) != 0;
            c.turboItem = (fl & 8) != 0;
            c.finished = (fl & 16) != 0;
            c.turbo = s[TURBO] / 10f;
            c.shield = s[SHIELD] / 10f;
            c.phantom = s[PHANTOM] / 10f;
            c.magnet = s[MAGNET] / 10f;
            c.jammed = s[JAMMED] / 10f;
            c.shock = s[SHOCK] / 10f;
            c.ghost = s[GHOST] / 10f;
            c.respawn = s[RESPAWN] / 10f;
            c.surface = s[SURFACE];
            c.skid = s[SKID] * 2f;
            c.dirt = s[DIRT] / 255f;
            c.turboCharge = s[CHARGE] / 255f;
            c.level = s[LEVEL];
            c.idx = s[IDX];
            c.br = s[BR];
            c.bj = s[BJ];
            c.laps = s[LAPS];
            c.sector = s[SECTOR];
            c.finishMs = s[FINISH];
            c.bestLapMs = s[BEST];
            c.item = s[ITEM];
            c.progress = c.finished ? 1e9f - c.finishMs : v[PROG];
        }
    }
}
