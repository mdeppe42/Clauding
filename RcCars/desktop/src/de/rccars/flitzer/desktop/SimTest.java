package de.rccars.flitzer.desktop;

import de.rccars.flitzer.core.Car;
import de.rccars.flitzer.core.CarSpec;
import de.rccars.flitzer.core.CarSprites;
import de.rccars.flitzer.core.Challenges;
import de.rccars.flitzer.core.Design;
import de.rccars.flitzer.core.Game;
import de.rccars.flitzer.core.M;
import de.rccars.flitzer.core.Race;
import de.rccars.flitzer.core.Settings;
import de.rccars.flitzer.core.SpecialDesigns;
import de.rccars.flitzer.core.Storage;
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
        ok &= designPaintingKeepsPattern();
        ok &= carLights();
        ok &= prizesAndSpecialDesigns();
        ok &= cupKeepsCar();
        ok &= cupsAndOldSaves();
        if (!ok) System.exit(1);
    }

    /**
     * The four championships pick the right tracks, and a save of version 4.4 (six tracks) moves its
     * wins and custom track records to the new places.
     */
    private static boolean cupsAndOldSaves() {
        boolean ok = java.util.Arrays.equals(Settings.cupList(Settings.CUP_EASY, 1), new int[]{0, 1, 2, 3})
                && java.util.Arrays.equals(Settings.cupList(Settings.CUP_HARD, 1), new int[]{4, 5, 6, 7})
                && Settings.cupList(Settings.CUP_ALL, 1).length == TrackDefs.count();
        for (long seed = 0; seed < 40; seed++) {
            int[] a = Settings.cupList(Settings.CUP_RANDOM, seed);
            ok &= a.length == 4;
            for (int i = 0; i < a.length; i++) {
                ok &= a[i] >= 0 && a[i] < TrackDefs.count();
                if (i > 0) ok &= a[i] > a[i - 1];
            }
        }
        DesktopPlatform old = new DesktopPlatform(null);
        Storage s = old.storage();
        s.putInt("track", 5);
        s.putInt("wins_4", 2);
        s.putInt("wins_5", 1);
        s.putInt("bestlap_5", 40000);
        s.putInt("bestlap_6", 31234);
        s.putString("ghost_6", "x");
        s.putInt("cup_race", 2);
        Settings st = new Settings(s);
        ok &= st.track == 6 && st.wins(5) == 2 && st.wins(6) == 1 && st.wins(4) == 0 && st.bestLap(5, 0) < 0
                && st.bestLap(6, 0) < 0 && st.bestLap(8, 0) == 31234 && "x".equals(st.ghost(8, 0))
                && st.cupType == Settings.CUP_ALL && st.cupTracks.length == TrackDefs.count() && st.cupRace == 2
                && st.cupTrack() == 2;
        // loading again changes nothing more
        Settings again = new Settings(s);
        ok &= again.wins(5) == 2 && again.bestLap(8, 0) == 31234 && again.track == 6;
        System.out.println("four championships, old saves moved: " + (ok ? "ok" : "FAILED"));
        return ok;
    }

    /** A championship keeps the car, color and design it started with until it ends. */
    private static boolean cupKeepsCar() {
        Game g = new Game(new DesktopPlatform(null));
        Settings st = g.settings();
        int cupRace = st.cupRace;
        st.car = 1;
        st.color = 2;
        g.newCup();
        String design = g.raceDesign(Settings.MODE_CUP).encode();
        st.car = 2;
        st.color = 5;
        boolean ok = g.cupLocked() && g.raceCar(Settings.MODE_CUP) == 1 && g.raceColor(Settings.MODE_CUP) == 2
                && g.raceDesign(Settings.MODE_CUP).encode().equals(design) && g.raceCar(Settings.MODE_RACE) == 2
                && g.raceColor(Settings.MODE_RACE) == 5;
        // once it is over, the car chosen in the menu counts again
        st.cupRace = -1;
        ok &= !g.cupLocked() && g.raceCar(Settings.MODE_CUP) == 2 && g.raceColor(Settings.MODE_CUP) == 5;
        st.cupRace = cupRace;
        System.out.println("championship keeps its car: " + (ok ? "ok" : "FAILED"));
        return ok;
    }

    /**
     * Money only comes from the championship (places 1 to 3 per race, the final standing), challenges
     * pay nothing but unlock one special design each; every design survives saving.
     */
    private static boolean prizesAndSpecialDesigns() {
        boolean ok = Game.racePrize(1, 1) == 60 && Game.racePrize(3, 1) == 25 && Game.racePrize(4, 1) == 0
                && Game.racePrize(1, 0) < Game.racePrize(1, 1) && Game.racePrize(1, 2) > Game.racePrize(1, 1)
                && Game.finalPrize(1, 1) == 250 && Game.finalPrize(4, 1) == 40 && Game.finalPrize(5, 1) == 0;
        Settings st = new Settings(new DesktopPlatform(null));
        st.coins = 0;
        Challenges.Result r = new Challenges.Result();
        r.cupWon = true;
        r.finished = true;
        java.util.ArrayList<Integer> got = Challenges.check(st, r);
        ok &= st.coins == 0 && got.contains(Challenges.CHAMPION)
                && SpecialDesigns.unlocked(st, Challenges.CHAMPION) && !SpecialDesigns.unlocked(st, Challenges.WIN);
        java.util.HashSet<String> seen = new java.util.HashSet<String>();
        for (int id = 0; id < Challenges.COUNT; id++) {
            for (int car = 0; car < CarSpec.ALL.length; car++) {
                Design d = SpecialDesigns.make(id, car);
                String code = d.encode();
                ok &= code.equals(Design.decode(code, car).encode());
                if (car == 0) ok &= seen.add(code);
            }
        }
        System.out.println("prize money and special designs: " + (ok ? "ok" : "FAILED") + " (" + seen.size()
                + " designs)");
        return ok;
    }

    /**
     * The light list keeps the strongest lights and turns them into the frame of a picture; normal
     * pictures are baked only when asked for and add a quarter of the body's pixels at most.
     */
    private static boolean carLights() {
        de.rccars.flitzer.core.CarLights l = new de.rccars.flitzer.core.CarLights();
        for (int i = 0; i < 6; i++) l.offer(10 + i * 40, 0, 10, 80, 1, 1, 1, 1);
        l.offer(5000, 0, 0, 80, 1, 1, 1, 1);
        boolean ok = l.n == de.rccars.flitzer.core.CarLights.MAX;
        float far = 0;
        for (int i = 0; i < l.n; i++) far = Math.max(far, l.pos[i * 4]);
        ok &= far < 150f;
        de.rccars.flitzer.core.CarLights f = l.frame(1f, 1f + M.PI / 2, 8f, new de.rccars.flitzer.core.CarLights());
        // the car turned a quarter left of the picture: a light ahead of the picture is on its right
        ok &= f.n == l.n && Math.abs(f.pos[0] - l.pos[1]) < 1e-3f && Math.abs(f.pos[1] + l.pos[0]) < 1e-3f;
        DesktopPlatform p = new DesktopPlatform(null);
        CarSpec cs = CarSpec.ALL[1];
        CarSprites plain = CarSprites.get(p, cs.style, cs.length, cs.width, CarSpec.COLORS[0], null, 3, 8, 2f, 1, false, true,
                false);
        CarSprites lit = CarSprites.get(p, cs.style, cs.length, cs.width, CarSpec.COLORS[0], null, 3, 8, 2f, 1, false, true,
                true);
        plain.bakeAll();
        lit.bakeAll();
        long a = plain.pixels(), b = lit.pixels();
        ok &= !plain.lightable() && lit.lightable() && b > a && b < a * 1.35f;
        System.out.println("car lights and normal pictures: " + (ok ? "ok" : "FAILED") + " (" + a + " / " + b + " pixels)");
        return ok;
    }

    /** Painting a few cells must keep the chosen pattern everywhere else, and survive saving. */
    private static boolean designPaintingKeepsPattern() {
        Design d = Design.defaults(0);
        d.pattern = Design.P_STRIPES;
        d.touch();
        int base = 0xFF102030;
        float hl = 26, hw = 14;
        // a point on a stripe and one in a plain area, both on the top
        int stripe = d.paint(base, -10f, 0.2f * hw, 12, hl, hw, 6, 0);
        int plain = d.paint(base, -10f, 0.6f * hw, 12, hl, hw, 6, 0);
        d.paint[0] = 5;
        d.touch();
        Design e = Design.decode(d.encode(), 0);
        boolean ok = e.pattern == Design.P_STRIPES
                && e.paint(base, -10f, 0.2f * hw, 12, hl, hw, 6, 0) == stripe && stripe != base
                && e.paint(base, -10f, 0.6f * hw, 12, hl, hw, 6, 0) == plain
                && e.paint(base, -hl + 0.5f, -hw + 0.5f, 12, hl, hw, 6, 0) == Design.PALETTE[4];
        System.out.println("design painting over a pattern: " + (ok ? "ok" : "FAILED"));
        return ok;
    }
}
