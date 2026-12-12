package de.rccars.flitzer.core;

import de.rccars.flitzer.core.net.Proto;

import java.util.ArrayList;

/**
 * The custom tracks: as many as the player likes, each with a title, its author and whether it came from
 * someone else (saved from a multiplayer game). Every track keeps its id for good, so its records stay
 * with it when other tracks are deleted. Stored as {@code lib_ids} (the ids in their order) and
 * {@code lib_<id>_layout}, {@code _title}, {@code _author}, {@code _foreign}.
 */
final class TrackLib {
    /** More tracks than anybody builds: a bound for the storage. */
    static final int MAX = 300;
    /** Longest layout text accepted (the editor's longest is well below). */
    static final int MAX_LAYOUT = 4096;

    static final class Entry {
        final int id;
        String title, author, layout;
        /** Made by somebody else (saved from a multiplayer game): it can be driven but not changed. */
        boolean foreign;

        Entry(int id) {
            this.id = id;
        }

        Editor editor() {
            return Editor.decode(layout);
        }
    }

    private final Storage st;
    private final ArrayList<Entry> list = new ArrayList<Entry>();

    TrackLib(Storage st) {
        this.st = st;
        String ids = st.getString("lib_ids", "");
        if (ids.length() == 0) return;
        String[] p = ids.split(",");
        for (int i = 0; i < p.length && list.size() < MAX; i++) {
            int id;
            try {
                id = Integer.parseInt(p[i].trim());
            } catch (NumberFormatException e) {
                continue;
            }
            if (id <= 0 || byId(id) != null) continue;
            Entry e = new Entry(id);
            e.layout = st.getString("lib_" + id + "_layout", "");
            if (Editor.decode(e.layout) == null) continue;
            e.title = Proto.cleanTitle(st.getString("lib_" + id + "_title", ""));
            String a = st.getString("lib_" + id + "_author", "");
            e.author = a.length() == 0 ? "" : Proto.cleanName(a);
            e.foreign = st.getInt("lib_" + id + "_foreign", 0) != 0;
            list.add(e);
        }
    }

    int size() {
        return list.size();
    }

    Entry get(int i) {
        return list.get(i);
    }

    Entry byId(int id) {
        for (int i = 0; i < list.size(); i++) if (list.get(i).id == id) return list.get(i);
        return null;
    }

    int indexOf(Entry e) {
        return list.indexOf(e);
    }

    /** The track with exactly this layout, or null. */
    Entry findLayout(String layout) {
        if (layout == null) return null;
        for (int i = 0; i < list.size(); i++) if (list.get(i).layout.equals(layout)) return list.get(i);
        return null;
    }

    boolean full() {
        return list.size() >= MAX;
    }

    /** Adds a track at the end; null when the library is full or the layout is broken. */
    Entry add(String title, String author, boolean foreign, String layout) {
        if (full() || layout == null || layout.length() > MAX_LAYOUT || Editor.decode(layout) == null) return null;
        int id = Math.max(1, st.getInt("lib_next", 1));
        while (byId(id) != null) id++;
        st.putInt("lib_next", id + 1);
        Entry e = new Entry(id);
        e.title = Proto.cleanTitle(title);
        e.author = author == null || author.trim().length() == 0 ? "" : Proto.cleanName(author);
        e.foreign = foreign;
        e.layout = layout;
        list.add(e);
        save(e);
        saveIds();
        return e;
    }

    /** Writes a track's fields (after a change of its layout or title). */
    void save(Entry e) {
        e.title = Proto.cleanTitle(e.title);
        st.putString("lib_" + e.id + "_layout", e.layout);
        st.putString("lib_" + e.id + "_title", e.title);
        st.putString("lib_" + e.id + "_author", e.author == null ? "" : e.author);
        st.putInt("lib_" + e.id + "_foreign", e.foreign ? 1 : 0);
    }

    void remove(Entry e) {
        if (!list.remove(e)) return;
        st.putString("lib_" + e.id + "_layout", "");
        st.putString("lib_" + e.id + "_title", "");
        st.putString("lib_" + e.id + "_author", "");
        st.putInt("lib_" + e.id + "_foreign", 0);
        saveIds();
    }

    /** Own tracks made before the player had a name get it now. True if any changed. */
    boolean nameOwnTracks(String name) {
        boolean any = false;
        for (int i = 0; i < list.size(); i++) {
            Entry e = list.get(i);
            if (!e.foreign && e.author.length() == 0) {
                e.author = Proto.cleanName(name);
                save(e);
                any = true;
            }
        }
        return any;
    }

    /** A title not used yet: the wish itself, or with a number behind it. */
    String freeTitle(String wish) {
        String base = Proto.cleanTitle(wish);
        if (!titleUsed(base, null)) return base;
        for (int k = 2; k < 1000; k++) {
            String suffix = " " + k;
            String b = base.length() + suffix.length() > Proto.MAX_TITLE ? base.substring(0, Proto.MAX_TITLE - suffix.length()).trim()
                    : base;
            String t = b + suffix;
            if (!titleUsed(t, null)) return t;
        }
        return base;
    }

    boolean titleUsed(String title, Entry except) {
        for (int i = 0; i < list.size(); i++) {
            Entry e = list.get(i);
            if (e != except && e.title.equalsIgnoreCase(title)) return true;
        }
        return false;
    }

    private void saveIds() {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) b.append(',');
            b.append(list.get(i).id);
        }
        st.putString("lib_ids", b.toString());
    }
}
