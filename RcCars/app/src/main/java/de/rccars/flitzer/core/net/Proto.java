package de.rccars.flitzer.core.net;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;

/**
 * The wire format between the game and the relay: frames of {@code int length, byte type, payload} over TCP.
 * The relay understands only the room messages; everything a race needs travels as opaque
 * {@link #RELAY} payloads between the players of a room.
 */
public final class Proto {
    private Proto() {
    }

    /** Bump when the messages change: the relay turns away clients of another version. */
    public static final int VERSION = 1;
    /** TCP port of the relay (LAN host and server). */
    public static final int PORT = 47800;
    /** UDP port on which a LAN host answers the search of the other phones. */
    public static final int DISCOVERY_PORT = 47801;
    public static final int MAX_FRAME = 256 * 1024;
    public static final int MAX_PLAYERS = 4;
    public static final int MAX_NAME = 16;

    // client -> relay
    public static final int HELLO = 1, PING = 4, LIST = 10, CREATE = 12, JOIN = 13, LEAVE = 15, PROFILE = 16, SETUP = 17,
            STATUS = 18, RELAY = 20;
    // relay -> client
    public static final int WELCOME = 2, ERROR = 3, PONG = 5, ROOMS = 11, ROOM = 14, CLOSED = 19, RELAYED = 21;

    /** Where a player is: in the room, ready, loading the race, loaded and waiting for the start, racing. */
    public static final int ST_LOBBY = 0, ST_READY = 1, ST_LOADING = 2, ST_LOADED = 3, ST_RACING = 4;

    static final Charset UTF8 = Charset.forName("UTF-8");
    static final byte[] PROBE = "RCFLITZER?".getBytes(UTF8);
    static final String ANSWER = "RCFLITZER!";

    /** Builds one frame. */
    public static final class Out {
        private final ByteArrayOutputStream buf = new ByteArrayOutputStream(64);
        public final DataOutputStream d = new DataOutputStream(buf);
        final int type;

        public Out(int type) {
            this.type = type;
        }

        public Out i8(int v) {
            try {
                d.writeByte(v);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            return this;
        }

        public Out i16(int v) {
            try {
                d.writeShort(v);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            return this;
        }

        public Out i32(int v) {
            try {
                d.writeInt(v);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            return this;
        }

        public Out i64(long v) {
            try {
                d.writeLong(v);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            return this;
        }

        public Out f32(float v) {
            try {
                d.writeFloat(v);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            return this;
        }

        public Out bool(boolean v) {
            return i8(v ? 1 : 0);
        }

        public Out str(String s) {
            byte[] b = (s == null ? "" : s).getBytes(UTF8);
            return bytes(b);
        }

        public Out bytes(byte[] b) {
            try {
                d.writeInt(b == null ? 0 : b.length);
                if (b != null) d.write(b);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            return this;
        }

        public byte[] payload() {
            return buf.toByteArray();
        }

        /** The whole frame as it goes on the wire. */
        byte[] frame() {
            byte[] p = buf.toByteArray();
            byte[] f = new byte[p.length + 5];
            int n = p.length + 1;
            f[0] = (byte) (n >>> 24);
            f[1] = (byte) (n >>> 16);
            f[2] = (byte) (n >>> 8);
            f[3] = (byte) n;
            f[4] = (byte) type;
            System.arraycopy(p, 0, f, 5, p.length);
            return f;
        }
    }

    /** Reads the payload of one frame. Reading past its end throws; callers treat that as a broken message. */
    public static final class In {
        public final int type;
        private final byte[] data;
        private int pos;

        public In(int type, byte[] data) {
            this.type = type;
            this.data = data;
        }

        /** The byte at an offset of the payload without reading it (-1 past the end). */
        public int peek(int offset) {
            return offset >= 0 && offset < data.length ? data[offset] & 255 : -1;
        }

        /** Length of the payload in bytes. */
        public int size() {
            return data.length;
        }

        private void need(int n) throws IOException {
            if (pos + n > data.length) throw new IOException("short message");
        }

        public int u8() throws IOException {
            need(1);
            return data[pos++] & 0xFF;
        }

        public int i8() throws IOException {
            need(1);
            return data[pos++];
        }

        public int i16() throws IOException {
            need(2);
            int v = (short) (((data[pos] & 0xFF) << 8) | (data[pos + 1] & 0xFF));
            pos += 2;
            return v;
        }

        public int u16() throws IOException {
            return i16() & 0xFFFF;
        }

        public int i32() throws IOException {
            need(4);
            int v = ((data[pos] & 0xFF) << 24) | ((data[pos + 1] & 0xFF) << 16) | ((data[pos + 2] & 0xFF) << 8) | (data[pos + 3] & 0xFF);
            pos += 4;
            return v;
        }

        public long i64() throws IOException {
            long hi = i32() & 0xFFFFFFFFL, lo = i32() & 0xFFFFFFFFL;
            return (hi << 32) | lo;
        }

        public float f32() throws IOException {
            return Float.intBitsToFloat(i32());
        }

        public boolean bool() throws IOException {
            return u8() != 0;
        }

        public byte[] bytes() throws IOException {
            int n = i32();
            if (n < 0 || n > data.length - pos) throw new IOException("bad length");
            byte[] b = new byte[n];
            System.arraycopy(data, pos, b, 0, n);
            pos += n;
            return b;
        }

        public String str() throws IOException {
            return new String(bytes(), UTF8);
        }

        public boolean more() {
            return pos < data.length;
        }
    }

    /** Reads one frame from the stream (blocking); null at the end of the stream. */
    static In read(DataInputStream in) throws IOException {
        int n;
        try {
            n = in.readInt();
        } catch (java.io.EOFException e) {
            return null;
        }
        if (n < 1 || n > MAX_FRAME) throw new IOException("bad frame length " + n);
        int type = in.readUnsignedByte();
        byte[] p = new byte[n - 1];
        in.readFully(p);
        return new In(type, p);
    }

    /** A player name as the relay keeps it: trimmed, at most {@link #MAX_NAME} characters, never empty. */
    public static String cleanName(String s) {
        if (s == null) s = "";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length() && b.length() < MAX_NAME; i++) {
            char c = s.charAt(i);
            if (c >= ' ' && c != 0x7F) b.append(c);
        }
        String t = b.toString().trim();
        return t.length() == 0 ? "Spieler" : t;
    }
}
