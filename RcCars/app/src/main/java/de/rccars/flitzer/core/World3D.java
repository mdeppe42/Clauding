package de.rccars.flitzer.core;

import de.rccars.flitzer.core.gl.Gl;
import de.rccars.flitzer.core.gl.GlGfx;
import de.rccars.flitzer.core.gl.GlMesh;
import de.rccars.flitzer.core.gl.GlProgram;
import de.rccars.flitzer.core.gl.Mat4;

/**
 * Draws a running race as a real 3D scene with OpenGL: a perspective camera framed like the old
 * oblique view, the ground and the built parts as lit models with the sun's shadows, the cars as
 * GPU models on their suspension. What has no 3D model yet (props, animals, items, particles) is
 * drawn by its old painter onto an upright card standing in the scene, or flat on the ground.
 */
public final class World3D {
    private final WorldRenderer wr;
    private final Race race;
    private final Track track;
    private final Theme th;
    private final Scenery scenery;
    private final Ground3 ground;
    private final Struct3 struct;
    public final Scene3 scene = new Scene3();
    private final float[] lastPitch, lastRoll;
    private float time;
    /** 0 low, 1 medium, 2 high. */
    public int quality = 2;

    public World3D(WorldRenderer wr, Race race, Scenery sc, Ground3 ground, Struct3 struct) {
        this.wr = wr;
        this.race = race;
        this.track = race.track;
        this.th = Theme.of(track.def.theme);
        this.scenery = sc;
        this.ground = ground;
        this.struct = struct;
        lastPitch = new float[race.cars.length];
        lastRoll = new float[race.cars.length];
        for (int i = 0; i < track.obstacles.size(); i++) {
            Obstacle o = track.obstacles.get(i);
            if (o.dynamic()) continue;
            if (o.kind == Obstacle.BILLBOARD && o.hw >= o.hh) boards.add(o);
            switch (o.kind) {
                case Obstacle.LANTERN:
                    glow(o.x, o.y, o.height - 1, 34, 0xFFFFE082, 0.45f, 1);
                    break;
                case Obstacle.FLOODLIGHT:
                    glow(o.x, o.y + 6, o.height - 4, 70, 0xFFFFF8E1, 0.3f, 0);
                    break;
                case Obstacle.LIGHTHOUSE:
                    glow(o.x, o.y, o.height * 0.83f, 34, 0xFFFFF59D, 0.32f, 0);
                    break;
                case Obstacle.BARRICADE: {
                    boolean ax = o.hw >= o.hh;
                    float len = ax ? o.hw : o.hh;
                    glow(o.x + (ax ? len * 0.8f : 0), o.y + (ax ? 0 : len * 0.8f), o.height + 5, 14, 0xFFFFB300, 0.5f, 2);
                    break;
                }
                default:
                    break;
            }
        }
    }

    private final java.util.ArrayList<Obstacle> boards = new java.util.ArrayList<Obstacle>();
    private float[] glows = new float[0];
    private int glowN;

    /** A halo around a lamp: position, radius, color, strength, kind (0 steady, 1 flickering, 2 blinking). */
    private void glow(float x, float y, float z, float r, int col, float a, int kind) {
        if ((glowN + 1) * 7 > glows.length) glows = java.util.Arrays.copyOf(glows, Math.max(28, glows.length * 2));
        int o = glowN * 7;
        glows[o] = x;
        glows[o + 1] = y;
        glows[o + 2] = z;
        glows[o + 3] = r;
        glows[o + 4] = Float.intBitsToFloat(col);
        glows[o + 5] = a;
        glows[o + 6] = kind;
        glowN++;
    }

    // ------------------------------------------------------------------ light of the race

    private void setLight() {
        Scene3 s = scene;
        s.lx = Proj.LX;
        s.ly = Proj.LY;
        s.lz = Proj.LZ;
        int kind = Proj.sunKind();
        int sky, gnd, fog;
        float sunK, amb, fogA;
        switch (kind) {
            case 2: // evening
                sky = 0xFF9AA2D0;
                gnd = 0xFF6A5048;
                fog = 0xFFE8A878;
                sunK = 0.62f;
                amb = 0.5f;
                fogA = 0.22f;
                break;
            case 1: // rain
                sky = 0xFFC0CCD8;
                gnd = 0xFF707A70;
                fog = 0xFFA8B4C0;
                sunK = 0.3f;
                amb = 0.7f;
                fogA = 0.3f;
                break;
            case 3: // night
                sky = 0xFF5A6CA0;
                gnd = 0xFF303848;
                fog = 0xFF1A2238;
                sunK = 0.3f;
                amb = 0.42f;
                fogA = 0.25f;
                break;
            default:
                sky = 0xFFF2F6FF;
                gnd = 0xFFD8D2C0;
                fog = 0xFFDCE8F2;
                sunK = 0.55f;
                amb = 0.53f;
                fogA = 0.12f;
                break;
        }
        Scene3.rgb(Proj.sunColor, sunK, s.sun);
        Scene3.rgb(sky, amb, s.sky);
        Scene3.rgb(gnd, amb * 0.85f, s.bounce);
        Scene3.rgb(fog, 1f, s.fog);
        s.fog[3] = quality == 0 ? 0f : fogA;
        s.shadowStrength = Proj.shadowStrength;
        s.shadowMode = quality == 2 ? 2 : 1;
        s.shadowSize = quality == 2 ? 2048 : 1024;
        float wind = race.weather == Settings.RAIN ? 0.08f : 0.035f;
        s.windX = wind * 0.8f;
        s.windY = wind * 0.6f;
        s.time = time;
    }

    /** Lamps of the scene: lanterns, flames, explosions and, in the dark, the cars' headlights. */
    private void gatherLights() {
        Scene3 s = scene;
        s.clearLights();
        Items it = race.items;
        for (int i = 0; i < Items.MAXE; i++) {
            if (it.eT[i] <= 0) continue;
            float k = M.clamp(it.eT[i] / 0.45f, 0f, 1f);
            s.addLight(it.eX[i], it.eY[i], it.eZ[i] + 16, 140f, 2.2f * k, 1.3f * k, 0.5f * k, 0, 0, 0, 0);
        }
        for (int i = 0; i < Items.MAXL; i++) {
            if (it.lT[i] <= 0) continue;
            float k = M.clamp(it.lT[i] / 0.5f, 0f, 1f) * (0.75f + 0.25f * M.sin(time * 47 + i * 3));
            s.addLight(it.lX[i], it.lY[i], it.lZ[i] + 30, 150f, 1.2f * k, 1.5f * k, 2f * k, 0, 0, 0, 0);
        }
        int ls = lampState();
        for (int k = 0; k < 3 && ls > 0; k++) {
            if (ls < 4 && k >= ls) continue;
            float[] lp = struct.lampPos;
            if (ls == 4) s.addLight(lp[k * 3], lp[k * 3 + 1], lp[k * 3 + 2], 70f, 0.5f, 1.1f, 0.1f, 0, 0, 0, 0);
            else s.addLight(lp[k * 3], lp[k * 3 + 1], lp[k * 3 + 2], 70f, 1.3f, 0.12f, 0.15f, 0, 0, 0, 0);
        }
        for (int i = 0; i < race.critters.length; i++) {
            Critter c = race.critters[i];
            if (c.type == Critter.GHOST && c.alpha > 0.1f && near(c.x, c.y, 300)) {
                float k = c.alpha * (th.night ? 1f : 0.5f);
                s.addLight(c.x, c.y, c.z + 10, 120f, 0.45f * k, 0.9f * k, 0.85f * k, 0, 0, 0, 0);
            } else if (c.type == Critter.PIT && (c.state == 2 || c.state == 3) && c.val > 0.3f && near(c.x, c.y, 300)) {
                float k = c.val * (0.75f + 0.25f * M.sin(time * 6));
                s.addLight(c.x, c.y, 6f, 80f, 0.35f * k, 1.2f * k, 0.15f * k, 0, 0, 0, 0);
            }
        }
        boolean dark = th.night || wr.evening;
        if (th.night) {
            for (int i = 0; i < race.statics.size(); i++) {
                Obstacle o = race.statics.get(i);
                if (o.kind != Obstacle.LANTERN || !near(o.x, o.y, 500)) continue;
                float f = 0.88f + 0.12f * M.sin(time * 11 + i) * M.sin(time * 6.3f + i * 2);
                s.addLight(o.x, o.y, o.height - 2, 150f, 1.5f * f, 1.1f * f, 0.6f * f, 0, 0, 0, 0);
            }
            for (int i = 0; i < race.dynamics.size(); i++) {
                Obstacle o = race.dynamics.get(i);
                if (o.kind != Obstacle.PUMPKIN || !near(o.x, o.y, 400)) continue;
                s.addLight(o.x, o.y, o.r + 4, 80f, 1.3f, 0.7f, 0.2f, 0, 0, 0, 0);
            }
        }
        if (dark) {
            // the cars' headlights: the camera's car first
            Car f = race.focus();
            for (int pass = 0; pass < 2; pass++) {
                for (int i = 0; i < race.cars.length; i++) {
                    Car c = race.cars[i];
                    if ((pass == 0) != (c == f) || !wr.carVisible(c) || !near(c.x, c.y, 450) || wr.openSky(c) < 0.5f) continue;
                    float ca = M.cos(c.a), sa = M.sin(c.a), half = c.spec.length * 0.5f;
                    float k = th.night ? 1.7f : 1.1f;
                    s.addLight(c.x + ca * (half + 2), c.y + sa * (half + 2), c.z + 9, 190f, k, 0.97f * k, 0.85f * k, ca, sa, -0.16f, 0.82f);
                }
            }
        }
        for (int i = 0; i < race.cars.length; i++) {
            Car c = race.cars[i];
            if (c.turbo <= 0 || !wr.carVisible(c) || !near(c.x, c.y, 400)) continue;
            float ca = M.cos(c.a), sa = M.sin(c.a), half = c.spec.length * 0.5f;
            s.addLight(c.x - ca * (half + 8), c.y - sa * (half + 8), c.z + 8, 60f, 1.2f, 0.7f, 0.3f, 0, 0, 0, 0);
        }
    }

    private float camX, camY;

    private boolean near(float x, float y, float r) {
        return Math.abs(x - camX) < r + 700 && Math.abs(y - camY) < r + 500;
    }

    // ------------------------------------------------------------------ frame

    private final float[] tmp = new float[16], model = new float[16], plane = new float[16], cor = new float[4];

    public void draw(Gfx g, GlGfx gg, float sw, float sh, float dt) {
        time += dt;
        wr.time = time;
        Gl gl = gg.gl;
        gg.flush();
        // camera: framed like the oblique view, kept inside the world
        float viewH = race.viewH;
        float aspect = gg.width() / (float) Math.max(1, gg.height());
        float hh = viewH / 2, hw = hh * aspect;
        float cx = race.camX + race.shakeX, cvy = race.camY * Proj.K + race.shakeY;
        if (track.worldW + 40 > 2 * hw) cx = M.clamp(cx, hw - 20, track.worldW + 20 - hw);
        float vTop = -70, vBot = track.worldH * Proj.K + 20;
        if (vBot - vTop > 2 * hh) cvy = M.clamp(cvy, vTop + hh, vBot - hh);
        camX = cx;
        camY = cvy / Proj.K;
        setLight();
        scene.camera(camX, camY, viewH, aspect);
        gatherLights();
        scene.programs(gg);
        scene.fitShadow(140f);

        // shadow casters
        if (scene.beginShadow(gg)) {
            GlProgram dp = scene.depthProgram();
            struct.draw(gg, dp, scene.lightVP);
            for (int i = 0; i < struct.roofs.length; i++) Scene3.draw(gg, dp, struct.roofs[i], null);
            for (int i = 0; i < race.cars.length; i++) {
                Car c = race.cars[i];
                if (!wr.carVisible(c) || !near(c.x, c.y, 300)) continue;
                carMatrix(i, model);
                Car3D.drawDepth(gg, dp, CarModel.forCar(c), model, c.steer * 0.5f, c.wheelSpin);
            }
            dp.use();
            drawDynamics(gg, dp, scene.lightVP);
            drawCritters(gg, dp, Crit3.SHADOW);
            drawItems(gg, dp);
            gl.bindVertexArray(0);
            scene.endShadow(gg);
        }

        // the picture
        gl.bindFramebuffer(Gl.FRAMEBUFFER, gg.currentFbo());
        gl.viewport(0, 0, gg.width(), gg.height());
        gl.disable(Gl.SCISSOR_TEST);
        gl.depthMask(true);
        gl.colorMask(true, true, true, true);
        int bg = th.background;
        gl.clearColor(((bg >> 16) & 255) / 255f, ((bg >> 8) & 255) / 255f, (bg & 255) / 255f, 1f);
        gl.clearDepthf(1f);
        gl.clear(Gl.COLOR_BUFFER_BIT | Gl.DEPTH_BUFFER_BIT);
        gl.enable(Gl.DEPTH_TEST);
        gl.depthFunc(Gl.LEQUAL);
        gl.disable(Gl.BLEND);
        float wet = race.weather == Settings.RAIN ? 1f : 0f;
        ground.draw(gg, scene, wet);
        GlProgram mp = scene.beginMeshes(gg);
        struct.draw(gg, mp, scene.vp);
        Scene3.draw(gg, mp, struct.lamps[lampState()], null);
        drawDynamics(gg, mp, scene.vp);
        drawCritters(gg, mp, Crit3.SOLID);
        drawItems(gg, mp);
        gl.bindVertexArray(0);
        for (int i = 0; i < race.cars.length; i++) drawCar(gg, i, wet);
        drawLapGhost(gg, wet);
        if (ghosts) {
            // see-through ghosts over everything solid
            GlProgram gp = scene.beginMeshes(gg);
            gl.enable(Gl.BLEND);
            gl.blendFunc(Gl.ONE, Gl.ONE_MINUS_SRC_ALPHA);
            drawCritters(gg, gp, Crit3.GHOSTS);
            gl.disable(Gl.BLEND);
            gl.bindVertexArray(0);
        }
        gl.disable(Gl.CULL_FACE);
        gl.enable(Gl.BLEND);
        gl.blendFunc(Gl.ONE, Gl.ONE_MINUS_SRC_ALPHA);
        gl.depthMask(false);

        // the old painters: flat things on the ground, then upright cards in depth order
        float pxu = gg.height() / viewH;
        gg.resetState();
        float ml, mr, mt, mb;
        {
            float x0 = 1e9f, y0 = 1e9f, x1 = -1e9f, y1 = -1e9f;
            for (int k = 0; k < 4; k++) {
                scene.unproject((k & 1) == 0 ? -1.1f : 1.1f, (k & 2) == 0 ? -1.1f : 1.1f, 0f, cor);
                x0 = Math.min(x0, cor[0]);
                x1 = Math.max(x1, cor[0]);
                y0 = Math.min(y0, cor[1]);
                y1 = Math.max(y1, cor[1]);
            }
            ml = x0;
            mr = x1;
            mt = (y0 - 120) * Proj.K;
            mb = (y1 + 40) * Proj.K;
        }
        g.save();
        resetTransform(g);
        groundPlane(gg, 0.15f, pxu);
        groundLayer(g, ml, mt, mr, mb);
        cards(g, gg, ml, mt, mr, mb, pxu);
        labels(g, gg, ml, mr, pxu);
        gg.setPlane(null, false, 1f);
        // tunnel roofs last, see-through while the camera's car is inside
        roofs(gg, dt);
        // over everything (no depth): particles, effects, ambient life
        gg.resetState();
        groundPlane(gg, 0f, pxu);
        gg.setPlane(plane, false, pxu);
        race.particles.draw(g, ml, mt, mr, mb);
        wr.effects(g, ml, mt, mr, mb);
        if (quality > 0) {
            wr.ambient.over(g, ml, mt, mr, mb, time, race.cars);
            wr.ambient.quality = quality;
            wr.ambient.life(g, ml, mt, mr, mb, time, race.cars);
        }
        playerMarker(g);
        gg.setPlane(null, false, 1f);
        g.restore();
        gg.resetState();
        lampGlow(g, sw, sh);
        halos(g, sw, sh);
        atmosphere(g, sw, sh);
        missileMarks(g, gg, sw, sh);
        nameTags(g, sw, sh);
    }

    /** The writing on the billboards, on their front faces. */
    private void labels(Gfx g, GlGfx gg, float l, float r, float pxu) {
        for (int i = 0; i < boards.size(); i++) {
            Obstacle o = boards.get(i);
            if (o.x + o.hw < l - 40 || o.x - o.hw > r + 40 || !near(o.x, o.y, o.hw + 60)) continue;
            String txt = Obj3.adText(o);
            float f = o.y + 1.95f, h = o.height, z0 = h * 0.3f, w = o.hw;
            cardPlane(gg, f, pxu);
            float top = f * Proj.K - h * Proj.H, bot = f * Proj.K - z0 * Proj.H;
            float size = Math.min((bot - top) * 0.72f, w * 2 / Math.max(3, txt.length()) * 1.5f);
            g.setColor(0xFFFFFFFF);
            g.text(txt, o.x, (top + bot) / 2 + size * 0.36f, size, Gfx.ALIGN_CENTER, true);
        }
    }

    /** Halos around lanterns, floodlights and warning lamps (screen space, over the picture). */
    private void halos(Gfx g, float sw, float sh) {
        float k = sh / race.viewH;
        for (int i = 0; i < glowN; i++) {
            int o = i * 7;
            float x = glows[o], y = glows[o + 1];
            if (!near(x, y, glows[o + 3])) continue;
            int kind = (int) glows[o + 6];
            float a = glows[o + 5];
            if (kind == 1) a *= 0.85f + 0.15f * M.sin(time * 13 + i) * M.sin(time * 7.1f + i);
            else if (kind == 2) a *= M.sin(time * 5f + i * 1.3f) > 0 ? 1f : 0.15f;
            if (th.night || wr.evening) a = Math.min(1f, a * 1.5f);
            if (!scene.project(x, y, glows[o + 2], pr)) continue;
            float px = (pr[0] + 1) * 0.5f * sw, py = (1 - pr[1]) * 0.5f * sh, rr = glows[o + 3] * k;
            int col = Float.floatToRawIntBits(glows[o + 4]);
            g.radialGradient(px, py, rr, M.alpha(col, a), M.alpha(col, 0f));
            g.fillCircle(px, py, rr);
        }
        if (th.night) {
            for (int i = 0; i < race.dynamics.size(); i++) {
                Obstacle o = race.dynamics.get(i);
                if (o.kind != Obstacle.PUMPKIN || !near(o.x, o.y, 60)) continue;
                if (!scene.project(o.x, o.y + o.r, o.r * 0.7f, pr)) continue;
                float px = (pr[0] + 1) * 0.5f * sw, py = (1 - pr[1]) * 0.5f * sh, rr = o.r * 1.8f * k;
                float a = 0.3f * (0.75f + 0.25f * M.sin(time * 9 + i) * M.sin(time * 5.3f));
                g.radialGradient(px, py, rr, M.alpha(0xFFFFD54F, a), 0x00FFD54F);
                g.fillCircle(px, py, rr);
            }
        }
        g.setColor(0xFF000000);
    }

    /** Start lights: 0 off, 1..3 red lamps lit, 4 green. */
    private int lampState() {
        if (race.state == Race.COUNTDOWN) return race.countdown > 3.2f ? 0 : M.clamp(3 - (int) Math.ceil(race.countdown) + 1, 0, 3);
        return race.state == Race.RUNNING && race.stateTime < 3f ? 4 : 0;
    }

    /** A soft halo around each lit start lamp (screen space, over the picture). */
    private void lampGlow(Gfx g, float sw, float sh) {
        int ls = lampState();
        if (ls == 0) return;
        float r = 26f * sh / race.viewH;
        for (int k = 0; k < 3; k++) {
            if (ls < 4 && k >= ls) continue;
            float[] lp = struct.lampPos;
            if (!scene.project(lp[k * 3], lp[k * 3 + 1], lp[k * 3 + 2], pr)) continue;
            float px = (pr[0] + 1) * 0.5f * sw, py = (1 - pr[1]) * 0.5f * sh;
            int col = ls == 4 ? 0xFF76FF03 : 0xFFFF1744;
            g.setBlend(Gfx.BLEND_LIGHT);
            g.radialGradient(px, py, r, M.alpha(col, 0.7f), M.alpha(col, 0f));
            g.fillCircle(px, py, r);
            g.setBlend(Gfx.BLEND_NORMAL);
        }
    }

    /** Clears the 2D transform down to the frame's base (the painters then draw in world view units). */
    private void resetTransform(Gfx g) {
        float[] t6 = new float[6];
        GlGfx gg = g.gl();
        gg.getTransform(t6);
        // invert the current affine transform
        float a = t6[0], b = t6[1], c = t6[2], d = t6[3], e = t6[4], f = t6[5];
        float det = a * d - b * c;
        if (Math.abs(det) < 1e-9f) return;
        float ia = d / det, ib = -b / det, ic = -c / det, id = a / det;
        float ie = -(ia * e + ic * f), iff = -(ib * e + id * f);
        g.transform(ia, ib, ic, id, ie, iff);
    }

    /** The plane mapping the oblique view onto the ground (z = lift): (x, vy) -> (x, vy / K, lift). */
    private void groundPlane(GlGfx gg, float lift, float pxu) {
        java.util.Arrays.fill(tmp, 0f);
        tmp[0] = 1;
        tmp[5] = 1f / Proj.K;
        tmp[14] = lift;
        tmp[15] = 1;
        Mat4.mul(plane, scene.vp, tmp);
        gg.setPlane(plane, true, pxu);
    }

    /** An upright card through ground line y = f: (x, vy) -> (x, f, (f K - vy) / H). */
    private void cardPlane(GlGfx gg, float f, float pxu) {
        java.util.Arrays.fill(tmp, 0f);
        tmp[0] = 1;
        tmp[6] = -1f / Proj.H;
        tmp[13] = f;
        tmp[14] = f * Proj.K / Proj.H;
        tmp[15] = 1;
        Mat4.mul(plane, scene.vp, tmp);
        gg.setPlane(plane, true, pxu);
    }

    // ------------------------------------------------------------------ cars

    private void carMatrix(int i, float[] m) {
        Car c = race.cars[i];
        float extraP, extraR;
        if (!c.air) {
            float ca = M.cos(c.a), sa = M.sin(c.a);
            float L = c.spec.length * 0.36f, W = c.spec.width * 0.4f;
            float gf = wr.groundAt(c, c.x + ca * L, c.y + sa * L), gb = wr.groundAt(c, c.x - ca * L, c.y - sa * L);
            float gl = wr.groundAt(c, c.x + sa * W, c.y - ca * W), gr = wr.groundAt(c, c.x - sa * W, c.y + ca * W);
            extraP = (float) Math.atan2(gf - gb, 2 * L);
            extraR = (float) Math.atan2(gl - gr, 2 * W);
            lastPitch[i] = extraP;
            lastRoll[i] = extraR;
        } else {
            extraP = lastPitch[i];
            extraR = lastRoll[i];
        }
        Mat4.identity(m);
        Mat4.translate(m, c.x, c.y, c.z);
        Mat4.rotate(m, c.a, 0, 0, 1);
        Mat4.rotate(m, -(c.pitch + extraP), 0, 1, 0);
        Mat4.rotate(m, -(c.roll + extraR), 1, 0, 0);
    }

    // ------------------------------------------------------------------ pushable objects

    private GlMesh[] dynMesh;
    private float[] dynDir;

    /** The pushable objects in sight with the program in use (built on first use). */
    private void drawDynamics(GlGfx gg, GlProgram p, float[] cullVP) {
        int n = race.dynamics.size();
        if (dynMesh == null || dynMesh.length != n) {
            dynMesh = new GlMesh[n];
            dynDir = new float[n];
        }
        for (int i = 0; i < n; i++) {
            Obstacle o = race.dynamics.get(i);
            if (!Obj3.has(o) || !near(o.x, o.y, 120)) continue;
            if (dynMesh[i] == null) {
                Mesh3 mb = new Mesh3();
                Obj3.build(mb, o, 0, 0);
                dynMesh[i] = mb.build();
                if (dynMesh[i] == null) continue;
            }
            float sp = M.len(o.vx, o.vy);
            if (sp > 3f) dynDir[i] = (float) Math.atan2(o.vy, o.vx);
            Mat4.identity(model);
            Mat4.translate(model, o.x, o.y, 0);
            switch (o.kind) {
                case Obstacle.CONE: {
                    float t = M.clamp(o.tilt, 0f, 1f);
                    Mat4.rotate(model, o.angle, 0, 0, 1);
                    if (t > 0.01f) {
                        Mat4.translate(model, 0, 0, o.r * 0.7f * t);
                        Mat4.rotate(model, M.PI * 0.5f * t, 0, 1, 0);
                    }
                    break;
                }
                case Obstacle.BALL:
                case Obstacle.GOLFBALL:
                    Mat4.translate(model, 0, 0, o.r);
                    Mat4.rotate(model, dynDir[i], 0, 0, 1);
                    Mat4.rotate(model, o.angle, 0, 1, 0);
                    Mat4.translate(model, 0, 0, -o.r);
                    break;
                default:
                    Mat4.rotate(model, o.angle * 0.15f, 0, 0, 1);
                    break;
            }
            Scene3.draw(gg, p, dynMesh[i], model);
        }
    }

    private final Crit3 crit3 = new Crit3();
    private boolean ghosts;

    private void drawCritters(GlGfx gg, GlProgram p, int pass) {
        if (pass == Crit3.SOLID) ghosts = false;
        for (int i = 0; i < race.critters.length; i++) {
            Critter c = race.critters[i];
            if (!Crit3.has(c)) continue;
            float cx = c.type == Critter.CAT || c.type == Critter.MOLE || c.type == Critter.HAND || c.type == Critter.WINDMILL ? c.hx : c.x;
            float cy = c.type == Critter.CAT || c.type == Critter.MOLE || c.type == Critter.HAND || c.type == Critter.WINDMILL ? c.hy : c.y;
            if (!near(cx, cy, CritterPainter.extent(c) + 60)) continue;
            if (c.type == Critter.GHOST) {
                if (pass == Crit3.SOLID && c.alpha > 0.02f) ghosts = true;
                if (pass != Crit3.GHOSTS) continue;
            }
            crit3.draw(gg, p, c, time, pass);
        }
    }

    /** Power-up chips over the road, missiles and bombs. */
    private void drawItems(GlGfx gg, GlProgram p) {
        Items it = race.items;
        for (int i = 0; i < it.boxX.length; i++) {
            float pop = wr.boxPop(i);
            if (pop <= 0 || !near(it.boxX[i], it.boxY[i], 40)) continue;
            crit3.chip(gg, p, it.boxX[i], it.boxY[i], it.boxKind[i], i, time, pop);
        }
        for (int i = 0; i < Items.MAXP; i++) {
            if (it.pType[i] == Items.NONE || !near(it.pX[i], it.pY[i], 40)) continue;
            if (it.pType[i] == Items.MISSILE) crit3.missile(gg, p, it.pX[i], it.pY[i], it.pZ[i], it.pA[i], time);
            else crit3.bomb(gg, p, it.pX[i], it.pY[i], it.pZ[i], it.pLife[i], time);
        }
    }

    private void drawCar(GlGfx gg, int i, float wet) {
        Car c = race.cars[i];
        if (!wr.carVisible(c) || !near(c.x, c.y, 200)) return;
        carMatrix(i, model);
        float ga = c.phantom > 0 ? 0.42f + 0.1f * M.sin(time * 5f) + 0.5f * M.clamp(1f - c.phantom / 0.5f, 0f, 1f) : 1f;
        Gl gl = gg.gl;
        if (ga < 1f) {
            gl.enable(Gl.BLEND);
            gl.blendFunc(Gl.ONE, Gl.ONE_MINUS_SRC_ALPHA);
        }
        Car3D.dirt = c.dirt;
        Car3D.draw(gg, CarModel.forCar(c), model, scene.vp, scene.eyeX, scene.eyeY, scene.eyeZ, 0, 0, 1f, c.steer * 0.5f, c.wheelSpin,
                time + c.number * 0.37f, c.speed() / 600f, ga, wet, scene);
        Car3D.dirt = 0f;
        if (ga < 1f) gl.disable(Gl.BLEND);
    }

    private final float[] ghostModel = new float[16];

    /** Time trial: the best lap as a pale see-through car that fades when the player is right on it. */
    private void drawLapGhost(GlGfx gg, float wet) {
        if (!race.ghostVisible || race.player == null) return;
        Ghost.Sample s = race.ghostNow;
        Car p = race.player;
        if (!near(s.x, s.y, 200)) return;
        float d = M.len(s.x - p.x, s.y - p.y);
        float a = 0.42f * M.clamp((d - 20f) / 60f, 0.25f, 1f);
        Mat4.identity(ghostModel);
        Mat4.translate(ghostModel, s.x, s.y, s.z);
        Mat4.rotate(ghostModel, s.a, 0, 0, 1);
        Gl gl = gg.gl;
        gl.enable(Gl.BLEND);
        gl.blendFunc(Gl.ONE, Gl.ONE_MINUS_SRC_ALPHA);
        gl.depthMask(false);
        CarModel m = CarModel.get(p.spec.style, p.spec.length, p.spec.width, 0xFFB3E5FC, null, 0);
        Car3D.draw(gg, m, ghostModel, scene.vp, scene.eyeX, scene.eyeY, scene.eyeZ, 0, 0, 1f, 0f, time * 20f, time, 0f, a, wet, scene);
        gl.depthMask(true);
        gl.disable(Gl.BLEND);
    }

    // ------------------------------------------------------------------ the old painters

    private void groundLayer(Gfx g, float l, float t, float r, float b) {
        g.save();
        g.scale(1, Proj.K);
        race.skids.draw(g, l, t / Proj.K, r, b / Proj.K + 40, 3.4f);
        g.restore();
        race.wakes.draw(g, l, t, r, b);
        if (quality > 0) wr.ambient.under(g, l, t, r, b, time);
        wr.decals(g, l, t, r, b);
        if (wr.rain) wr.puddles(g, l, t, r, b);
        float ml = l - 120, mr = r + 120, mt = t - 160, mb = b + 160;
        for (int i = 0; i < race.critters.length; i++) {
            Critter c = race.critters[i];
            float vy = c.y * Proj.K;
            if (c.x < ml || c.x > mr || vy < mt || vy > mb) continue;
            if (c.type == Critter.DUCK) CritterPainter.ripple(g, c, time);
            // modelled critters cast real shadows; the see-through ghost keeps its soft one
            if (!Crit3.has(c) || c.type == Critter.GHOST) CritterPainter.shadow(g, c);
        }
        for (int i = 0; i < race.dynamics.size(); i++) {
            Obstacle o = race.dynamics.get(i);
            float vy = o.y * Proj.K;
            if (o.x < ml || o.x > mr || vy < mt || vy > mb || Obj3.has(o)) continue;
            PropPainter.shadow(g, o);
        }
        Items it = race.items;
        for (int i = 0; i < it.boxX.length; i++) {
            float pop = wr.boxPop(i);
            if (pop <= 0) continue;
            float px = it.boxX[i], py = it.boxY[i];
            if (px < ml || px > mr || py * Proj.K < mt || py * Proj.K > mb) continue;
            ItemPainter.symbolGlow(g, px, py, it.boxKind[i], pop, time);
        }
        wr.underglow(g);
    }

    private static final int C_STAT = 1, C_CRIT = 2, C_DYN = 3, C_PICK = 4, C_PROJ = 5;
    private long[] items = new long[256];
    private int count;
    private final int[] qbuf = new int[1024];

    private void add(int type, int idx, float front) {
        if (count == items.length) items = java.util.Arrays.copyOf(items, count * 2);
        long k = Float.floatToIntBits(front + 100000f);
        items[count++] = (k << 32) | ((long) type << 24) | (idx & 0xFFFFFF);
    }

    /** Everything without a 3D model, on upright cards sorted from the back to the front. */
    private void cards(Gfx g, GlGfx gg, float l, float t, float r, float b, float pxu) {
        count = 0;
        float ml = l - 120, mr = r + 120, mt = t - 220, mb = b + 160;
        int n = scenery.query(ml, mt, mr, mb, qbuf);
        for (int k = 0; k < n; k++) {
            int i = qbuf[k];
            int kind = scenery.kind[i];
            if (kind != Scenery.OBST) continue;
            if (kind == Scenery.OBST && Obj3.has((Obstacle) scenery.ref[i])) continue;
            add(C_STAT, i, scenery.bt[i] / Proj.K);
        }
        for (int i = 0; i < race.critters.length; i++) {
            Critter c = race.critters[i];
            float vy = c.y * Proj.K;
            float e = CritterPainter.extent(c);
            if (c.x + e < ml || c.x - e > mr || vy < mt || vy - CritterPainter.top(c) * Proj.H > mb + 200 || Crit3.has(c)) continue;
            add(C_CRIT, i, wr.critterKey(c) / Proj.CY);
        }
        for (int i = 0; i < race.dynamics.size(); i++) {
            Obstacle o = race.dynamics.get(i);
            float vy = o.y * Proj.K;
            if (o.x < ml || o.x > mr || vy < mt || vy > mb || Obj3.has(o)) continue;
            add(C_DYN, i, o.y + o.r);
        }
        Items it = race.items;
        for (int i = 0; i < it.boxX.length; i++) {
            if (wr.boxPop(i) <= 0) continue;
            float px = it.boxX[i], py = it.boxY[i];
            if (px < ml || px > mr || py * Proj.K < mt || py * Proj.K > mb) continue;
            add(C_PICK, i, py + 1.8f);
        }
        for (int i = 0; i < Items.MAXP; i++) {
            if (it.pType[i] == Items.NONE) continue;
            float px = it.pX[i], py = it.pY[i];
            if (px < ml || px > mr || py * Proj.K < mt || py * Proj.K > mb) continue;
            add(C_PROJ, i, py + 8);
        }
        java.util.Arrays.sort(items, 0, count);
        PropPainter.setPushers(race.cars);
        for (int k = 0; k < count; k++) {
            long item = items[k];
            int type = (int) ((item >>> 24) & 0xFF), idx = (int) (item & 0xFFFFFF);
            float front = Float.intBitsToFloat((int) (item >>> 32)) - 100000f;
            cardPlane(gg, front, pxu);
            switch (type) {
                case C_STAT:
                    scenery.draw(g, idx, time);
                    break;
                case C_CRIT:
                    CritterPainter.draw(g, race.critters[idx], time);
                    break;
                case C_DYN:
                    PropPainter.draw(g, race.dynamics.get(idx), time);
                    break;
                case C_PICK:
                    ItemPainter.symbolFace(g, it.boxX[idx], it.boxY[idx], it.boxKind[idx], idx, time, wr.boxPop(idx));
                    break;
                case C_PROJ:
                    if (it.pType[idx] == Items.MISSILE) ItemPainter.missileFx(g, it.pX[idx], it.pY[idx], it.pZ[idx], it.pA[idx], time);
                    else ItemPainter.bombFx(g, it.pX[idx], it.pY[idx], it.pZ[idx], it.pLife[idx], time);
                    break;
                default:
                    break;
            }
        }
    }

    private void roofs(GlGfx gg, float dt) {
        Gl gl = gg.gl;
        Car f = race.focus();
        GlProgram mp = null;
        for (int k = 0; k < struct.roofs.length; k++) {
            int[] tr = track.tunnelRanges.get(k);
            boolean inside = false;
            if (f.br < 0) {
                int rel = track.wrap(f.idx - tr[0]);
                inside = rel <= tr[1] + 1 || track.wrap(tr[0] - f.idx) <= 1;
            }
            wr.roofAlpha[k] = M.approach(wr.roofAlpha[k], inside ? 0.28f : 1f, dt * 3f);
            if (struct.roofs[k] == null || Struct3.outside(scene.vp, struct.roofBounds, k, cor)) continue;
            if (mp == null) {
                mp = scene.beginMeshes(gg);
                gl.enable(Gl.DEPTH_TEST);
                gl.depthFunc(Gl.LEQUAL);
            }
            float a = wr.roofAlpha[k];
            if (a >= 0.999f) {
                gl.disable(Gl.BLEND);
                gl.depthMask(true);
            } else {
                gl.enable(Gl.BLEND);
                gl.blendFunc(Gl.ONE, Gl.ONE_MINUS_SRC_ALPHA);
                gl.depthMask(false);
            }
            gl.uniform1f(mp.loc("uAlpha"), a);
            Scene3.draw(gg, mp, struct.roofs[k], null);
        }
        if (mp != null) {
            gl.uniform1f(mp.loc("uAlpha"), 1f);
            gl.bindVertexArray(0);
            gl.disable(Gl.CULL_FACE);
        }
    }

    private void playerMarker(Gfx g) {
        Car c = race.player;
        if (c == null || race.cars.length <= 1 || !wr.carVisible(c)) return;
        if (!(race.state == Race.COUNTDOWN || race.stateTime < 4f && race.state == Race.RUNNING)) return;
        float mx = c.x, my = Proj.vy(c.y, c.z + 42);
        float bob = M.sin(time * 4) * 2;
        float[] p = TRI;
        p[0] = mx - 6;
        p[1] = my - 8 + bob;
        p[2] = mx + 6;
        p[3] = my - 8 + bob;
        p[4] = mx;
        p[5] = my + bob;
        g.setColor(0xCCFFFFFF);
        g.fillPoly(p, 3);
    }

    private static final float[] TRI = new float[6];

    // ------------------------------------------------------------------ screen overlays

    private void atmosphere(Gfx g, float sw, float sh) {
        if (wr.evening) {
            g.linearGradient(0, 0, 0x30FF8A3D, 0, sh, 0x40221440);
            g.fillRect(0, 0, sw, sh);
        }
        if (wr.rain) {
            g.setColor(0x222A3848);
            g.fillRect(0, 0, sw, sh);
            wr.rainStreaks(g, sw, sh);
        }
        if (race.items.flash > 0) {
            g.setColor(M.alpha(0xFFE3F2FD, 0.45f * race.items.flash));
            g.fillRect(0, 0, sw, sh);
        }
        // the scene shader has its own vignette
        if (quality > 0 && !wr.shaders) {
            float rad = Math.max(sw, sh) * 0.75f;
            g.radialGradient(sw / 2, sh / 2, rad, 0x00000000, th.night || wr.evening ? 0x70000000 : 0x38000000);
            g.fillRect(0, 0, sw, sh);
        }
        g.setColor(0xFF000000);
    }

    private final float[] pr = new float[3], arc = new float[18];

    /** Shock waves of the explosions for the scene shader, at their place in the 3D picture of size sw x sh. */
    void shocks(Fx fx, float sw, float sh) {
        float s = sh / race.viewH;
        Items it = race.items;
        for (int i = 0; i < Items.MAXE && fx.shocks < 4; i++) {
            if (it.eT[i] <= 0 || !scene.project(it.eX[i], it.eY[i], it.eZ[i], pr)) continue;
            float age = 1f - it.eT[i] / 0.45f;
            float k = 1f - age;
            fx.addShock((pr[0] + 1) * 0.5f * sw, (1 - pr[1]) * 0.5f * sh, (12f + age * 150f) * s, 7f * s * k * k);
        }
    }

    /** Crosshairs on the cars that missiles are after (and on the target of the player's own missile). */
    private void missileMarks(Gfx g, GlGfx gg, float sw, float sh) {
        Items it = race.items;
        for (int i = 0; i < Items.MAXP; i++) {
            Car tg = it.missileTarget(i);
            if (tg == null || !wr.carVisible(tg) || tg.finished) continue;
            float in = M.clamp(it.pAge[i] / 0.25f, 0f, 1f);
            crosshair(g, tg, sw, sh, it.missileLocked(i) ? 1f : 0.5f, in, true);
        }
        Car p = race.player;
        if (p != null && p.item == Items.MISSILE && !p.finished && race.state == Race.RUNNING) {
            Car tg = it.aimFor(p);
            if (tg != null && wr.carVisible(tg)) crosshair(g, tg, sw, sh, 0f, 1f, false);
        }
    }

    /** Multiplayer: the names of the other players above their cars. */
    private void nameTags(Gfx g, float sw, float sh) {
        float s = sh / race.viewH;
        for (int i = 0; i < race.cars.length; i++) {
            Car c = race.cars[i];
            if (c.tag == null || !wr.carVisible(c) || !scene.project(c.x, c.y, c.z + 34, pr)) continue;
            float px = (pr[0] + 1) * 0.5f * sw, py = (1 - pr[1]) * 0.5f * sh;
            if (px < -100 || px > sw + 100 || py < -60 || py > sh + 60) continue;
            float size = M.clamp(15f * s, 11f, 26f);
            float w = g.textWidth(c.tag, size, true) + size * 1.1f, h = size * 1.45f;
            float a = c.netGone ? 0.45f : 1f;
            g.setColor(M.alpha(0xCC1B2333, a));
            g.fillRoundRect(px - w / 2, py - h, px + w / 2, py, h / 2);
            g.setColor(M.alpha(c.color, a));
            g.fillRoundRect(px - w / 2, py - h * 0.18f, px + w / 2, py, h * 0.09f);
            g.setColor(M.alpha(0xFFFFFFFF, a));
            g.text(c.tag, px, py - h * 0.32f, size, Gfx.ALIGN_CENTER, true);
        }
    }

    private void crosshair(Gfx g, Car c, float sw, float sh, float lock, float in, boolean live) {
        if (!scene.project(c.x, c.y, c.z + 10, pr)) return;
        float px = (pr[0] + 1) * 0.5f * sw, py = (1 - pr[1]) * 0.5f * sh;
        // size: the car's length on screen at its distance
        float s = sh / race.viewH * (scene.project(c.x, c.y, c.z, pr) ? 1f : 1f);
        float base = c.spec.length * 0.62f * s;
        if (px < -base * 2 || px > sw + base * 2 || py < -base * 2 || py > sh + base * 2) return;
        float r = base * (1f + 1.4f * (1f - in)) * (1f + (live ? 0.14f * (1f - lock) * M.sin(time * 12f) : 0.06f * M.sin(time * 4f)));
        r *= 1f - 0.18f * lock;
        int col = live ? 0xFFFF3B30 : 0xFFFFF3E0;
        float a = live ? in : 0.75f;
        float spin = time * (live ? 2.6f + 3f * lock : 1.2f);
        float w = Math.max(1.5f, (live ? 3.2f : 2.2f) * s);
        for (int pass = 0; pass < 2; pass++) {
            g.setStrokeWidth(pass == 0 ? w + 2.4f * s : w);
            g.setColor(pass == 0 ? M.alpha(0x99000000, a) : M.alpha(col, a));
            for (int q = 0; q < 4; q++) {
                float a0 = spin + q * M.PI / 2 + 0.22f;
                for (int k = 0; k < 9; k++) {
                    float t = a0 + k * (M.PI / 2 - 0.44f) / 8f;
                    arc[k * 2] = px + M.cos(t) * r;
                    arc[k * 2 + 1] = py + M.sin(t) * r;
                }
                g.strokePoly(arc, 9, false);
            }
            float t1 = r * 1.28f, t2 = r * 0.62f;
            g.line(px - t1, py, px - t2, py);
            g.line(px + t2, py, px + t1, py);
            g.line(px, py - t1, px, py - t2);
            g.line(px, py + t2, px, py + t1);
        }
        g.setColor(M.alpha(col, a * (live ? 0.9f : 0.6f)));
        g.fillCircle(px, py, Math.max(2f, 3f * s));
        if (live && lock > 0.9f) {
            g.setColor(M.alpha(col, 0.22f + 0.12f * M.sin(time * 20f)));
            g.fillCircle(px, py, r * 0.55f);
        }
        g.setStrokeWidth(1f);
    }

    /**
     * Frees what this race made on the GPU: programs, shadow map, animal and object models. The ground
     * and the static models belong to the track and are freed with it.
     */
    public void release(GlGfx g) {
        scene.release(g);
        crit3.release(g);
        if (dynMesh != null) for (GlMesh m : dynMesh) if (m != null) m.release(g.gl, g.generation);
    }
}
