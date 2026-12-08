package de.rccars.flitzer.core;

/** Services the host platform (Android or desktop) offers to the game. */
public interface Platform {
    /** Creates an offscreen image. Opaque images may use a cheaper pixel format. */
    GImage createImage(int w, int h, boolean opaque);

    Storage storage();

    /** Turns the engine/effects audio output on or off. */
    void setAudioEnabled(boolean on);

    /** Enables or disables the tilt sensor used for steering. */
    void setTiltEnabled(boolean on);

    void vibrate(int millis);

    /** Leave the game (close the activity / window). */
    void quit();
}
