package de.rccars.flitzer.core;

/** Obstacles that have a real 3D model (the rest are still drawn with their old painters). */
final class Obj3 {
    private Obj3() {
    }

    static boolean has(Obstacle o) {
        return false;
    }
}
