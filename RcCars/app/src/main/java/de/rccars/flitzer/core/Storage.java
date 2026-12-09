package de.rccars.flitzer.core;

/** Tiny key/value store for settings and records. */
public interface Storage {
    int getInt(String key, int def);

    void putInt(String key, int value);

    String getString(String key, String def);

    void putString(String key, String value);
}
