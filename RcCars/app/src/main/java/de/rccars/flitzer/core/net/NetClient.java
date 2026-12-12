package de.rccars.flitzer.core.net;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * The game's connection to a relay. Connecting, reading and writing run on their own threads; the game
 * thread sends with {@link #send} and takes the messages that arrived with {@link #poll}. It also keeps a
 * copy of the relay's clock (from pings), so that all players agree on when the race starts.
 */
public final class NetClient {
    public static final int CONNECTING = 0, ONLINE = 1, CLOSED = 2;

    private final String host;
    private final int port;
    private final String name;
    private volatile int state = CONNECTING;
    private volatile String error;
    private Socket socket;
    private final LinkedBlockingQueue<byte[]> out = new LinkedBlockingQueue<byte[]>();
    private final ConcurrentLinkedQueue<Proto.In> in = new ConcurrentLinkedQueue<Proto.In>();
    private final java.util.concurrent.atomic.AtomicInteger pending = new java.util.concurrent.atomic.AtomicInteger();
    /**
     * Relayed messages whose first byte is this are only snapshots that newer ones replace: while the game does
     * not take its messages (the app in the background), they are dropped once many wait (-1: keep all).
     */
    public volatile int bulkKind = -1;
    private static final int MAX_PENDING = 3000;

    /** Own player id and the relay's name, from its welcome. */
    public volatile int myId;
    public volatile String serverName = "";

    // clock: offset to the relay's milliseconds, from the ping with the shortest round trip lately
    private final long[] rtt = new long[12], off = new long[12];
    private int samples;
    private volatile long offset;
    private volatile int rttMs = -1;
    private volatile boolean synced;
    /** Bytes sent and received, for the network line in the lobby. */
    public volatile long bytesOut, bytesIn;

    public NetClient(String host, int port, String name) {
        this.host = host;
        this.port = port;
        this.name = Proto.cleanName(name);
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                connect();
            }
        }, "net-connect");
        t.setDaemon(true);
        t.start();
    }

    public int state() {
        return state;
    }

    /** Why the connection failed or ended (null while it is fine). */
    public String error() {
        return error;
    }

    public String host() {
        return host;
    }

    public int port() {
        return port;
    }

    /** The relay's clock in milliseconds (an estimate until the first pings came back). */
    public long serverNow() {
        return localMs() + offset;
    }

    public boolean clockSynced() {
        return synced;
    }

    /** Round trip to the relay in milliseconds (-1 before the first ping). */
    public int rtt() {
        return rttMs;
    }

    static long localMs() {
        return System.nanoTime() / 1000000L;
    }

    public void send(Proto.Out o) {
        if (state == CLOSED) return;
        byte[] f = o.frame();
        bytesOut += f.length;
        out.offer(f);
    }

    /** The next message that arrived, or null. */
    public Proto.In poll() {
        Proto.In m = in.poll();
        if (m != null) pending.decrementAndGet();
        return m;
    }

    private void queue(Proto.In m) {
        // RELAYED: i32 sender, i32 length, then the data whose first byte says what it is
        if (m.type == Proto.RELAYED && pending.get() > MAX_PENDING && bulkKind >= 0 && m.peek(8) == bulkKind) return;
        pending.incrementAndGet();
        in.offer(m);
    }

    public void close() {
        close(null);
    }

    private void close(String why) {
        if (state == CLOSED) return;
        if (why != null && error == null) error = why;
        state = CLOSED;
        out.offer(new byte[0]);
        try {
            if (socket != null) socket.close();
        } catch (IOException ignored) {
        }
    }

    private void connect() {
        try {
            Socket s = new Socket();
            socket = s;
            s.connect(new InetSocketAddress(host, port), 5000);
            s.setTcpNoDelay(true);
            s.setKeepAlive(true);
            s.setSoTimeout(30000);
            if (state == CLOSED) {
                s.close();
                return;
            }
            send(new Proto.Out(Proto.HELLO).i16(Proto.VERSION).str(name).str("5"));
            Thread w = new Thread(new Runnable() {
                @Override
                public void run() {
                    writeLoop();
                }
            }, "net-out");
            w.setDaemon(true);
            w.start();
            readLoop(new DataInputStream(new BufferedInputStream(s.getInputStream(), 16384)));
        } catch (java.net.UnknownHostException e) {
            close("Adresse nicht gefunden: " + host);
        } catch (java.net.SocketTimeoutException e) {
            close(state == CONNECTING ? "Keine Antwort von " + host + ":" + port : "Verbindung abgebrochen (keine Antwort mehr)");
        } catch (java.net.ConnectException e) {
            close("Kein Spiel unter " + host + ":" + port + " erreichbar");
        } catch (IOException e) {
            close(state == CONNECTING ? "Verbindung fehlgeschlagen: " + e.getMessage() : "Verbindung getrennt");
        }
    }

    private void readLoop(DataInputStream din) throws IOException {
        while (state != CLOSED) {
            Proto.In m = Proto.read(din);
            if (m == null) {
                close("Der Gastgeber oder Server hat die Verbindung beendet");
                return;
            }
            bytesIn += m.size() + 5;
            switch (m.type) {
                case Proto.WELCOME:
                    m.u16();
                    myId = m.i32();
                    long st = m.i64();
                    serverName = Proto.cleanText(m.str(), 40);
                    offset = st - localMs();
                    state = ONLINE;
                    queue(m);
                    break;
                case Proto.PONG:
                    pong(m.i64(), m.i64());
                    break;
                default:
                    queue(m);
                    break;
            }
        }
    }

    private void pong(long sent, long server) {
        long now = localMs();
        long r = now - sent;
        if (r < 0 || r > 10000) return;
        int i = samples % rtt.length;
        rtt[i] = r;
        off[i] = server + r / 2 - now;
        samples++;
        int n = Math.min(samples, rtt.length), best = 0;
        for (int k = 1; k < n; k++) if (rtt[k] < rtt[best]) best = k;
        offset = off[best];
        rttMs = (int) r;
        if (samples >= 3) synced = true;
    }

    private void writeLoop() {
        long nextPing = 0;
        int burst = 0;
        try {
            OutputStream o = new BufferedOutputStream(socket.getOutputStream(), 16384);
            while (state != CLOSED) {
                long now = localMs();
                if (state == ONLINE && now >= nextPing) {
                    // a few quick pings at first for the clock, then one a second
                    byte[] p = new Proto.Out(Proto.PING).i64(now).frame();
                    o.write(p);
                    o.flush();
                    bytesOut += p.length;
                    nextPing = now + (burst++ < 6 ? 120 : 1000);
                }
                byte[] f = out.poll(state == ONLINE ? Math.max(1, nextPing - localMs()) : 200, TimeUnit.MILLISECONDS);
                if (f == null) continue;
                if (f.length == 0) break;
                o.write(f);
                byte[] more;
                while ((more = out.poll()) != null && more.length > 0) o.write(more);
                o.flush();
                if (more != null) break;
            }
        } catch (Exception e) {
            close("Verbindung getrennt");
        }
    }
}
