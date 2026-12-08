package de.rccars.flitzer.desktop;

import de.rccars.flitzer.core.Car;
import de.rccars.flitzer.core.CarSpec;
import de.rccars.flitzer.core.Critter;
import de.rccars.flitzer.core.Obstacle;
import de.rccars.flitzer.core.Race;
import de.rccars.flitzer.core.Scenery;
import de.rccars.flitzer.core.Track;
import de.rccars.flitzer.core.TrackDefs;
import de.rccars.flitzer.core.TrackTiles;
import de.rccars.flitzer.core.WorldRenderer;

import javax.imageio.ImageIO;
import java.io.File;

/**
 * Debug helper: runs one computer race and, when a car stays slow for a few seconds, prints its
 * state and saves a picture of the scene around it.
 * Arguments: outDir track difficulty seed [stuckSeconds]
 */
public final class SimDebug {
    public static void main(String[] args) throws Exception {
        File out = new File(args[0]);
        out.mkdirs();
        int k = Integer.parseInt(args[1]), diff = Integer.parseInt(args[2]), seed = Integer.parseInt(args[3]);
        float limit = args.length > 4 ? Float.parseFloat(args[4]) : 4f;
        Track t = new Track(TrackDefs.get(k));
        Race r = new Race(t, CarSpec.ALL[0], CarSpec.COLORS[0], 3, diff, false, seed * 31 + k);
        float[] slow = new float[r.cars.length];
        int shots = 0;
        DesktopPlatform pf = new DesktopPlatform(new File(out, "dbg.properties"));
        Scenery sc = new Scenery(t);
        TrackTiles tiles = null;
        WorldRenderer wr = null;
        while (!r.allFinished() && r.simTime < 400 && shots < 4) {
            r.step(Race.DT);
            if (r.state == Race.COUNTDOWN) continue;
            for (int i = 0; i < r.cars.length; i++) {
                Car c = r.cars[i];
                if (c.finished) continue;
                slow[i] = c.speed() < 40 ? slow[i] + Race.DT : 0;
                if (slow[i] >= limit && slow[i] < limit + Race.DT * 1.5f) {
                    System.out.printf("t=%.1f %s pos=(%d,%d) a=%.2f v=%.0f z=%.1f lvl=%d br=%d bj=%d idx=%d surf=%d air=%b "
                                    + "resp=%.2f stun=%.2f in(s=%.2f t=%.2f b=%.2f)%n",
                            r.simTime, c.name, Math.round(c.x), Math.round(c.y), c.a, c.speed(), c.z, c.level, c.br, c.bj,
                            c.idx, c.surface, c.air, c.respawn, c.stun, c.inSteer, c.inThrottle, c.inBrake);
                    for (Obstacle o : r.statics) {
                        float d = (float) Math.hypot(o.x - c.x, o.y - c.y) - o.extent();
                        if (d < 60) System.out.printf("   static kind %d at (%d,%d) d=%.0f%n", o.kind, Math.round(o.x),
                                Math.round(o.y), d);
                    }
                    for (Obstacle o : r.dynamics) {
                        float d = (float) Math.hypot(o.x - c.x, o.y - c.y) - o.extent();
                        if (d < 60) System.out.printf("   dynamic kind %d at (%d,%d) d=%.0f%n", o.kind, Math.round(o.x),
                                Math.round(o.y), d);
                    }
                    for (Critter cr : r.critters) {
                        float d = (float) Math.hypot(cr.x - c.x, cr.y - c.y);
                        if (d < 200) System.out.printf("   critter %d at (%d,%d) d=%.0f state=%d%n", cr.type,
                                Math.round(cr.x), Math.round(cr.y), d, cr.state);
                    }
                    System.out.printf("   roadDist %.0f  rampH %.1f%n", t.roadDist(c.x, c.y), t.rampHeight(c.x, c.y));
                    if (tiles == null) {
                        tiles = new TrackTiles(pf, t, sc, 1f);
                        tiles.buildAll(4);
                        wr = new WorldRenderer(r, sc, tiles);
                    }
                    r.camX = c.x;
                    r.camY = c.y;
                    r.viewH = 500;
                    J2DImage img = new J2DImage(900, 600, true);
                    synchronized (TrackTiles.LOCK) {
                        wr.draw(img.graphics(), 900, 600, 0.016f);
                    }
                    img.finishDrawing();
                    ImageIO.write(img.image(), "png", new File(out, "stuck" + shots + ".png"));
                    shots++;
                }
            }
        }
    }
}
