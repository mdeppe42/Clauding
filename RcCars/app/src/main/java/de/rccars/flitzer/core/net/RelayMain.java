package de.rccars.flitzer.core.net;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * The relay as a stand-alone server (the Docker image runs this). Settings come from the environment:
 * {@code PORT} (default 47800), {@code SERVER_NAME}, {@code MAX_ROOMS}, {@code MAX_CONNECTIONS}, and
 * {@code LAN_DISCOVERY=1} to answer the search of phones in the same network as well.
 * <p>
 * {@code --check} asks a running server for an answer instead (exit code 0 if it gives one): the health
 * check of the container.
 */
public final class RelayMain {
    private RelayMain() {
    }

    public static void main(String[] args) throws Exception {
        boolean check = false;
        int argPort = -1;
        for (String a : args) {
            if ("--check".equals(a)) check = true;
            else argPort = Integer.parseInt(a);
        }
        int port = intEnv("PORT", argPort > 0 ? argPort : Proto.PORT);
        if (check) System.exit(check(port) ? 0 : 1);
        String name = env("SERVER_NAME", "RC Flitzer Server");
        final SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        Relay r = new Relay(name, new Relay.Log() {
            @Override
            public void line(String s) {
                synchronized (fmt) {
                    System.out.println(fmt.format(new Date()) + "  " + s);
                }
            }
        });
        r.maxRooms = intEnv("MAX_ROOMS", r.maxRooms);
        r.maxConnections = intEnv("MAX_CONNECTIONS", r.maxConnections);
        r.start(port, "1".equals(env("LAN_DISCOVERY", "0")));
        final Relay relay = r;
        Runtime.getRuntime().addShutdownHook(new Thread(new Runnable() {
            @Override
            public void run() {
                relay.stop();
            }
        }));
        // a line now and then so the log shows the server is alive
        while (true) {
            Thread.sleep(600000);
            System.out.println(fmt.format(new Date()) + "  " + relay.players() + " Spieler, " + relay.roomCount() + " Räume");
        }
    }

    /** One ping to the server on this machine. */
    private static boolean check(int port) {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress("127.0.0.1", port), 3000);
            s.setSoTimeout(3000);
            OutputStream o = s.getOutputStream();
            o.write(new Proto.Out(Proto.PING).i64(1).frame());
            o.flush();
            Proto.In m = Proto.read(new DataInputStream(new BufferedInputStream(s.getInputStream())));
            return m != null && m.type == Proto.PONG;
        } catch (Exception e) {
            System.err.println("Server antwortet nicht: " + e.getMessage());
            return false;
        }
    }

    private static String env(String k, String def) {
        String v = System.getenv(k);
        return v == null || v.trim().length() == 0 ? def : v.trim();
    }

    private static int intEnv(String k, int def) {
        try {
            return Integer.parseInt(env(k, String.valueOf(def)));
        } catch (NumberFormatException e) {
            return def;
        }
    }
}
