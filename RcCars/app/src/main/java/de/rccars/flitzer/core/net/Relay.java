package de.rccars.flitzer.core.net;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Random;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * The meeting point of a multiplayer game: players connect, open rooms (with a four-letter code) or join
 * one, and everything a race sends is passed on to the others in the room. The relay does not simulate
 * anything; each phone drives its own car. It runs inside the host's app for games in the local network
 * (then it also answers the search of the other phones) and on its own as the Internet server
 * ({@link RelayMain}, in Docker).
 */
public final class Relay {
    /** Receives the relay's log lines. */
    public interface Log {
        void line(String s);
    }

    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    /** Frames waiting for a slow client before it is dropped. */
    private static final int MAX_QUEUE = 4000;

    private final String name;
    private final Log log;
    private final long t0 = System.nanoTime();
    private final Object lock = new Object();
    private final HashMap<String, Room> rooms = new HashMap<String, Room>();
    private final ArrayList<Conn> conns = new ArrayList<Conn>();
    private final Random rnd = new Random();
    private int nextId = 1;
    private ServerSocket server;
    private DatagramSocket udp;
    private volatile boolean running;
    private int port;

    public int maxConnections = 400;
    public int maxRooms = 200;
    /** Seconds without any message (clients ping every second) after which a connection is dropped. */
    public int idleSeconds = 45;

    public Relay(String name, Log log) {
        this.name = name;
        this.log = log;
    }

    /** Milliseconds since the relay started: the common clock of all players in it. */
    public long now() {
        return (System.nanoTime() - t0) / 1000000L;
    }

    public int port() {
        return port;
    }

    public boolean running() {
        return running;
    }

    /** Players connected and rooms open. */
    public int players() {
        synchronized (lock) {
            return conns.size();
        }
    }

    public int roomCount() {
        synchronized (lock) {
            return rooms.size();
        }
    }

    /**
     * Opens the TCP port (0 picks a free one) and, if wanted, answers the LAN search on
     * {@link Proto#DISCOVERY_PORT}. Returns the port in use.
     */
    public int start(int wantPort, boolean discovery) throws IOException {
        server = new ServerSocket();
        server.setReuseAddress(true);
        server.bind(new InetSocketAddress(wantPort));
        port = server.getLocalPort();
        running = true;
        Thread acc = new Thread(new Runnable() {
            @Override
            public void run() {
                acceptLoop();
            }
        }, "relay-accept");
        acc.setDaemon(true);
        acc.start();
        if (discovery) {
            try {
                udp = new DatagramSocket(null);
                udp.setReuseAddress(true);
                udp.setBroadcast(true);
                udp.bind(new InetSocketAddress(Proto.DISCOVERY_PORT));
                Thread d = new Thread(new Runnable() {
                    @Override
                    public void run() {
                        answerLoop();
                    }
                }, "relay-discovery");
                d.setDaemon(true);
                d.start();
            } catch (IOException e) {
                log("LAN-Suche nicht verfügbar: " + e.getMessage());
                udp = null;
            }
        }
        log("Relay \"" + name + "\" auf Port " + port + (udp != null ? " (LAN-Suche an)" : ""));
        return port;
    }

    public void stop() {
        running = false;
        try {
            if (server != null) server.close();
        } catch (IOException ignored) {
        }
        if (udp != null) udp.close();
        ArrayList<Conn> all;
        synchronized (lock) {
            all = new ArrayList<Conn>(conns);
        }
        for (Conn c : all) c.close();
    }

    private void log(String s) {
        if (log != null) log.line(s);
    }

    // ------------------------------------------------------------------ LAN search

    private void answerLoop() {
        byte[] buf = new byte[64];
        while (running) {
            try {
                DatagramPacket p = new DatagramPacket(buf, buf.length);
                udp.receive(p);
                if (p.getLength() != Proto.PROBE.length) continue;
                boolean ok = true;
                for (int i = 0; i < Proto.PROBE.length; i++) if (buf[i] != Proto.PROBE[i]) ok = false;
                if (!ok) continue;
                int pl, rm;
                synchronized (lock) {
                    pl = conns.size();
                    rm = rooms.size();
                }
                String a = Proto.ANSWER + "\n" + Proto.VERSION + "\n" + port + "\n" + name + "\n" + pl + "\n" + rm;
                byte[] out = a.getBytes(Proto.UTF8);
                udp.send(new DatagramPacket(out, out.length, p.getAddress(), p.getPort()));
            } catch (IOException e) {
                if (!running) return;
            }
        }
    }

    // ------------------------------------------------------------------ connections

    private void acceptLoop() {
        while (running) {
            Socket s;
            try {
                s = server.accept();
            } catch (IOException e) {
                if (running) log("accept: " + e.getMessage());
                return;
            }
            try {
                s.setTcpNoDelay(true);
                s.setSoTimeout(idleSeconds * 1000);
                s.setKeepAlive(true);
            } catch (SocketException ignored) {
            }
            Conn c;
            synchronized (lock) {
                if (conns.size() >= maxConnections) {
                    try {
                        s.close();
                    } catch (IOException ignored) {
                    }
                    continue;
                }
                c = new Conn(s, nextId++);
                conns.add(c);
            }
            c.startThreads();
        }
    }

    private final class Conn {
        final Socket socket;
        final int id;
        final LinkedBlockingQueue<byte[]> queue = new LinkedBlockingQueue<byte[]>();
        volatile boolean open = true;
        boolean hello;
        String name = "?";
        byte[] profile = new byte[0];
        int status;
        Room room;

        Conn(Socket s, int id) {
            socket = s;
            this.id = id;
        }

        void startThreads() {
            Thread r = new Thread(new Runnable() {
                @Override
                public void run() {
                    readLoop();
                }
            }, "relay-in-" + id);
            r.setDaemon(true);
            r.start();
            Thread w = new Thread(new Runnable() {
                @Override
                public void run() {
                    writeLoop();
                }
            }, "relay-out-" + id);
            w.setDaemon(true);
            w.start();
        }

        void send(Proto.Out o) {
            send(o.frame());
        }

        void send(byte[] frame) {
            if (!open) return;
            if (queue.size() > MAX_QUEUE) {
                close();
                return;
            }
            queue.offer(frame);
        }

        void close() {
            if (!open) return;
            open = false;
            queue.offer(new byte[0]);
            try {
                socket.close();
            } catch (IOException ignored) {
            }
        }

        private void writeLoop() {
            try {
                OutputStream out = new BufferedOutputStream(socket.getOutputStream(), 16384);
                while (open) {
                    byte[] f = queue.poll(5, TimeUnit.SECONDS);
                    if (f == null) continue;
                    if (f.length == 0) break;
                    out.write(f);
                    // gather what else is waiting into the same packet
                    byte[] more;
                    while ((more = queue.poll()) != null && more.length > 0) out.write(more);
                    out.flush();
                    if (more != null) break;
                }
            } catch (Exception ignored) {
            }
            close();
        }

        private void readLoop() {
            try {
                DataInputStream in = new DataInputStream(new BufferedInputStream(socket.getInputStream(), 16384));
                while (open) {
                    Proto.In m = Proto.read(in);
                    if (m == null) break;
                    handle(this, m);
                }
            } catch (IOException ignored) {
            }
            close();
            gone(this);
        }
    }

    private static final class Room {
        final String code, name;
        final boolean listed;
        Conn host;
        final ArrayList<Conn> members = new ArrayList<Conn>();
        byte[] setup = new byte[0];

        Room(String code, String name, boolean listed) {
            this.code = code;
            this.name = name;
            this.listed = listed;
        }
    }

    // ------------------------------------------------------------------ messages

    private void handle(Conn c, Proto.In m) throws IOException {
        if (!c.hello) {
            if (m.type == Proto.PING) {
                // the health check of the server: an answer without logging in
                c.send(new Proto.Out(Proto.PONG).i64(m.i64()).i64(now()));
                return;
            }
            if (m.type != Proto.HELLO) throw new IOException("no hello");
            int v = m.u16();
            c.name = Proto.cleanName(m.str());
            if (v != Proto.VERSION) {
                c.send(new Proto.Out(Proto.ERROR).str(v < Proto.VERSION
                        ? "Der Server ist neuer: bitte RC Flitzer aktualisieren."
                        : "Der Server ist älter als deine App."));
                c.close();
                return;
            }
            c.hello = true;
            c.send(new Proto.Out(Proto.WELCOME).i16(Proto.VERSION).i32(c.id).i64(now()).str(name));
            log("+ " + c.name + " (#" + c.id + ")");
            return;
        }
        switch (m.type) {
            case Proto.PING:
                c.send(new Proto.Out(Proto.PONG).i64(m.i64()).i64(now()));
                break;
            case Proto.LIST:
                c.send(roomList());
                break;
            case Proto.CREATE:
                create(c, Proto.cleanName(m.str()), m.bool(), limit(m.bytes(), Proto.MAX_PROFILE));
                break;
            case Proto.JOIN:
                join(c, Proto.cleanCode(m.str()), limit(m.bytes(), Proto.MAX_PROFILE));
                break;
            case Proto.LEAVE:
                synchronized (lock) {
                    leave(c);
                }
                break;
            case Proto.PROFILE: {
                byte[] p = limit(m.bytes(), Proto.MAX_PROFILE);
                synchronized (lock) {
                    c.profile = p;
                    if (c.room != null) roomChanged(c.room);
                }
                break;
            }
            case Proto.SETUP: {
                byte[] s = limit(m.bytes(), Proto.MAX_SETUP);
                synchronized (lock) {
                    if (c.room != null && c.room.host == c) {
                        c.room.setup = s;
                        roomChanged(c.room);
                    }
                }
                break;
            }
            case Proto.STATUS: {
                int st = Math.min(m.u8(), Proto.ST_RACING);
                synchronized (lock) {
                    c.status = st;
                    if (c.room != null) roomChanged(c.room);
                }
                break;
            }
            case Proto.RELAY: {
                int flags = m.u8();
                int target = m.i32();
                byte[] data = m.bytes();
                Room r;
                synchronized (lock) {
                    r = c.room;
                    if (r == null) break;
                    byte[] f = new Proto.Out(Proto.RELAYED).i32(c.id).bytes(data).frame();
                    for (int i = 0; i < r.members.size(); i++) {
                        Conn o = r.members.get(i);
                        if (o == c && (flags & 1) == 0) continue;
                        if (target != 0 && o.id != target && o != c) continue;
                        o.send(f);
                    }
                }
                break;
            }
            default:
                break;
        }
    }

    private Proto.Out roomList() {
        Proto.Out o = new Proto.Out(Proto.ROOMS);
        synchronized (lock) {
            ArrayList<Room> list = new ArrayList<Room>();
            for (Room r : rooms.values()) if (r.listed) list.add(r);
            int n = Math.min(list.size(), 50);
            o.i16(n);
            for (int i = 0; i < n; i++) {
                Room r = list.get(i);
                boolean racing = false;
                for (Conn m : r.members) if (m.status >= Proto.ST_LOADING) racing = true;
                o.str(r.code).str(r.name).i8(r.members.size()).i8(Proto.MAX_PLAYERS).bool(racing)
                        .str(r.host != null ? r.host.name : "");
            }
        }
        return o;
    }

    /** What a client stores in the relay and the relay passes on to everybody: never more than max bytes. */
    private static byte[] limit(byte[] b, int max) {
        return b.length <= max ? b : new byte[0];
    }

    /** A room code as typed: letters and digits only, upper case, at most eight. */
    private void create(Conn c, String roomName, boolean listed, byte[] profile) {
        synchronized (lock) {
            leave(c);
            if (rooms.size() >= maxRooms) {
                c.send(new Proto.Out(Proto.ERROR).str("Der Server ist voll. Bitte später noch einmal."));
                return;
            }
            String code;
            do {
                StringBuilder b = new StringBuilder();
                for (int i = 0; i < 4; i++) b.append(CODE_CHARS.charAt(rnd.nextInt(CODE_CHARS.length())));
                code = b.toString();
            } while (rooms.containsKey(code));
            Room r = new Room(code, roomName, listed);
            r.host = c;
            rooms.put(code, r);
            c.profile = profile;
            c.status = Proto.ST_LOBBY;
            r.members.add(c);
            c.room = r;
            log("Raum " + code + " \"" + roomName + "\" von " + c.name);
            roomChanged(r);
        }
    }

    private void join(Conn c, String code, byte[] profile) {
        synchronized (lock) {
            Room r = rooms.get(code);
            if (r == null) {
                c.send(new Proto.Out(Proto.ERROR).str("Keinen Raum mit dem Code " + code + " gefunden."));
                return;
            }
            if (r == c.room) return;
            if (r.members.size() >= Proto.MAX_PLAYERS) {
                c.send(new Proto.Out(Proto.ERROR).str("Der Raum ist voll (" + Proto.MAX_PLAYERS + " Spieler)."));
                return;
            }
            leave(c);
            c.profile = profile;
            c.status = Proto.ST_LOBBY;
            r.members.add(c);
            c.room = r;
            roomChanged(r);
        }
    }

    /** Takes c out of its room (lock held). A room whose host leaves is closed. */
    private void leave(Conn c) {
        Room r = c.room;
        if (r == null) return;
        r.members.remove(c);
        c.room = null;
        c.status = Proto.ST_LOBBY;
        if (r.host == c || r.members.isEmpty()) {
            rooms.remove(r.code);
            byte[] f = new Proto.Out(Proto.CLOSED).str(c.name + " hat den Raum geschlossen.").frame();
            for (Conn o : r.members) {
                o.room = null;
                o.status = Proto.ST_LOBBY;
                o.send(f);
            }
            r.members.clear();
            log("Raum " + r.code + " geschlossen");
        } else {
            roomChanged(r);
        }
    }

    private void gone(Conn c) {
        synchronized (lock) {
            leave(c);
            conns.remove(c);
        }
        if (c.hello) log("- " + c.name + " (#" + c.id + ")");
    }

    /** Sends the room's state to all its members (lock held). */
    private void roomChanged(Room r) {
        Proto.Out o = new Proto.Out(Proto.ROOM);
        o.str(r.code).str(r.name).i32(r.host != null ? r.host.id : 0).bytes(r.setup).i8(r.members.size());
        for (Conn m : r.members) o.i32(m.id).str(m.name).bytes(m.profile).i8(m.status);
        byte[] f = o.frame();
        for (Conn m : r.members) m.send(f);
    }
}
