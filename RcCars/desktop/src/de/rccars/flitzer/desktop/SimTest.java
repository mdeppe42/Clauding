package de.rccars.flitzer.desktop;

import de.rccars.flitzer.core.Car;
import de.rccars.flitzer.core.CarSpec;
import de.rccars.flitzer.core.M;
import de.rccars.flitzer.core.Race;
import de.rccars.flitzer.core.Track;
import de.rccars.flitzer.core.TrackDef;
import de.rccars.flitzer.core.TrackDefs;

/**
 * Headless race simulation: four computer cars race on every track and difficulty.
 * Fails if a car does not finish in time, gets stuck, or lap counting misbehaves.
 */
public final class SimTest {
    public static void main(String[] args) {
        boolean ok = true;
        int laps = 3;
        TrackDef[] defs = TrackDefs.all();
        for (int k = 0; k < defs.length; k++) {
            Track t = new Track(defs[k]);
            for (int diff = 0; diff < 3; diff++) {
                for (int seed = 1; seed <= 2; seed++) {
                    Race r = new Race(t, CarSpec.ALL[0], CarSpec.COLORS[0], laps, diff, false, seed * 31 + k);
                    float limit = 400f;
                    float[] slow = new float[r.cars.length];
                    float maxSlow = 0;
                    int hits = 0;
                    while (!r.allFinished() && r.simTime < limit) {
                        r.step(Race.DT);
                        if (r.state != Race.COUNTDOWN) {
                            for (int i = 0; i < r.cars.length; i++) {
                                Car c = r.cars[i];
                                if (c.finished || c.respawn > 0) continue;
                                if (c.speed() < 40) slow[i] += Race.DT;
                                else slow[i] = 0;
                                maxSlow = Math.max(maxSlow, slow[i]);
                            }
                        }
                    }
                    StringBuilder sb = new StringBuilder();
                    sb.append(String.format("%-13s diff=%d seed=%d ", defs[k].name, diff, seed));
                    int bestLap = Integer.MAX_VALUE;
                    for (int i = 0; i < r.cars.length; i++) {
                        Car c = r.cars[i];
                        hits += c.hits;
                        if (!c.finished) {
                            sb.append(" ").append(c.name).append(":DNF(lap ").append(c.laps).append(" idx ").append(c.idx)
                                    .append(" at ").append(Math.round(c.x)).append(",").append(Math.round(c.y)).append(")");
                            ok = false;
                        } else {
                            sb.append(" ").append(c.spec.name.charAt(0)).append(M.time(c.finishMs));
                            bestLap = Math.min(bestLap, c.bestLapMs);
                        }
                    }
                    sb.append("  bestLap ").append(bestLap == Integer.MAX_VALUE ? "-" : M.time(bestLap));
                    sb.append("  items ").append(java.util.Arrays.toString(r.items.used));
                    sb.append("  hits ").append(hits).append("  maxStuck ").append(String.format("%.1fs", maxSlow));
                    System.out.println(sb);
                    if (maxSlow > 6f) {
                        System.out.println("   FAIL: a car was stuck for " + maxSlow + " s");
                        ok = false;
                    }
                }
            }
        }
        System.out.println(ok ? "SIMULATION PASSED" : "SIMULATION FAILED");
        if (!ok) System.exit(1);
    }
}
