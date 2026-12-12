package de.rccars.flitzer.core.net;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;

/**
 * Looks for games in the local network: asks by UDP broadcast once a second (on every network the
 * phone is in, plus the usual address of a Wi-Fi Direct host) and lists the hosts that answer.
 */
public final class Discovery {
    /** A game that answered. */
    public static final class Found {
        public final String host;
        public final int port;
        public String name;
        public int players, rooms;
        long seen;

        Found(String host, int port) {
            this.host = host;
            this.port = port;
        }
    }

    private final ArrayList<Found> found = new ArrayList<Found>();
    private volatile boolean running = true;
    private DatagramSocket socket;

    public Discovery() {
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                loop();
            }
        }, "lan-search");
        t.setDaemon(true);
        t.start();
    }

    public void stop() {
        running = false;
        if (socket != null) socket.close();
    }

    /** The games heard from in the last seconds. */
    public synchronized List<Found> list() {
        return new ArrayList<Found>(found);
    }

    private void loop() {
        try {
            socket = new DatagramSocket();
            socket.setBroadcast(true);
            socket.setSoTimeout(150);
        } catch (IOException e) {
            return;
        }
        long nextProbe = 0;
        byte[] buf = new byte[512];
        while (running) {
            long now = NetClient.localMs();
            if (now >= nextProbe) {
                probe();
                nextProbe = now + 1000;
                synchronized (this) {
                    for (int i = found.size() - 1; i >= 0; i--) if (now - found.get(i).seen > 3500) found.remove(i);
                }
            }
            try {
                DatagramPacket p = new DatagramPacket(buf, buf.length);
                socket.receive(p);
                answer(p.getAddress(), new String(buf, 0, p.getLength(), Proto.UTF8));
            } catch (SocketTimeoutException e) {
                // next round
            } catch (IOException e) {
                if (!running) return;
            }
        }
    }

    private void probe() {
        ArrayList<InetAddress> targets = new ArrayList<InetAddress>();
        try {
            targets.add(InetAddress.getByName("255.255.255.255"));
            // the group owner of a Wi-Fi Direct network always has this address
            targets.add(InetAddress.getByName("192.168.49.1"));
            targets.add(InetAddress.getByName("127.0.0.1"));
            Enumeration<NetworkInterface> it = NetworkInterface.getNetworkInterfaces();
            while (it != null && it.hasMoreElements()) {
                NetworkInterface ni = it.nextElement();
                if (!ni.isUp() || ni.isLoopback()) continue;
                for (InterfaceAddress a : ni.getInterfaceAddresses()) {
                    if (a.getBroadcast() != null && !targets.contains(a.getBroadcast())) targets.add(a.getBroadcast());
                }
            }
        } catch (IOException ignored) {
        }
        for (InetAddress a : targets) {
            try {
                socket.send(new DatagramPacket(Proto.PROBE, Proto.PROBE.length, a, Proto.DISCOVERY_PORT));
            } catch (IOException ignored) {
                // that network does not allow it; the others may
            }
        }
    }

    private void answer(InetAddress from, String text) {
        String[] p = text.split("\n");
        if (p.length < 6 || !Proto.ANSWER.equals(p[0])) return;
        try {
            if (Integer.parseInt(p[1]) != Proto.VERSION) return;
            int port = Integer.parseInt(p[2]);
            String host = from.getHostAddress();
            // the own phone answers on every address: show it once
            if (from.isLoopbackAddress() || isOwnAddress(from)) host = "127.0.0.1";
            synchronized (this) {
                Found f = null;
                for (Found x : found) if (x.host.equals(host) && x.port == port) f = x;
                if (f == null) {
                    f = new Found(host, port);
                    found.add(f);
                }
                f.name = Proto.cleanName(p[3]);
                f.players = Integer.parseInt(p[4]);
                f.rooms = Integer.parseInt(p[5]);
                f.seen = NetClient.localMs();
            }
        } catch (NumberFormatException ignored) {
        }
    }

    private static boolean isOwnAddress(InetAddress a) {
        try {
            return NetworkInterface.getByInetAddress(a) != null;
        } catch (IOException e) {
            return false;
        }
    }

    /** The phone's IPv4 addresses in its networks (to show to the other players). */
    public static List<String> ownAddresses() {
        ArrayList<String> out = new ArrayList<String>();
        try {
            Enumeration<NetworkInterface> it = NetworkInterface.getNetworkInterfaces();
            while (it != null && it.hasMoreElements()) {
                NetworkInterface ni = it.nextElement();
                if (!ni.isUp() || ni.isLoopback()) continue;
                String n = ni.getName();
                // mobile data is no use for a game in the room
                if (n.startsWith("rmnet") || n.startsWith("ccmni") || n.startsWith("pdp") || n.startsWith("docker")) continue;
                for (InterfaceAddress a : ni.getInterfaceAddresses()) {
                    if (a.getAddress() instanceof Inet4Address) out.add(a.getAddress().getHostAddress());
                }
            }
        } catch (IOException ignored) {
        }
        return out;
    }
}
