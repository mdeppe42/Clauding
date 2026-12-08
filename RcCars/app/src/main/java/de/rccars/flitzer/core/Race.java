package de.rccars.flitzer.core;

import java.util.ArrayList;
import java.util.Random;

/** One race: cars, physics, collisions, lap counting, camera and world rendering. */
public final class Race {
    public static final float DT = 1f / 120f;
    public static final int COUNTDOWN = 0;
    public static final int RUNNING = 1;
    public static final int PLAYER_DONE = 2;
    public static final float[] SKILL = {0.85f, 0.92f, 0.99f};
    public static final float[] CORNER = {0.86f, 0.95f, 1.03f};

    public final Track track;
    public final Car[] cars;
    public final Car player;
    public final Car[] order;
    private final AiDriver[] ai;
    public final int laps;
    public final ArrayList<Obstacle> statics = new ArrayList<Obstacle>();
    public final ArrayList<Obstacle> dynamics = new ArrayList<Obstacle>();
    private final ArrayList<Obstacle> near = new ArrayList<Obstacle>();
    public final float[] pickupTimer;

    public int state = COUNTDOWN;
    public float countdown = 3.5f;
    public float time;
    public float stateTime;
    private float acc;
    public float simTime;

    // player input
    public float inSteer, inThrottle, inBrake;
    /** Lets the computer drive the player's car (demo / tests). */
    public boolean autopilot;

    // camera
    public float camX, camY, viewH = 600f;
    private float shake, shakeX, shakeY;

    public final SkidMarks skids;
    public final Particles particles = new Particles();
    private final float[] lastRear;
    private final boolean[] wasSkidding;
    private final int dustColor, dustColor2;

    // events for sound / UI
    private final int[] events = new int[32];
    private final float[] eventVol = new float[32];
    private int eventCount;
    public String banner;
    public float bannerTime;
    public int bannerColor = 0xFFFFFFFF;

    private final Random rnd = new Random(7);
    private final float[] tmp = new float[3];

    public Race(Track track, CarSpec playerSpec, int playerColor, int laps, int difficulty, boolean withPlayer, long seed) {
        this.track = track;
        this.laps = laps;
        Random r = new Random(seed);
        cars = new Car[4];
        ai = new AiDriver[4];
        // AI colors: all colors except the player's, shuffled
        int[] cols = new int[CarSpec.COLORS.length - 1];
        int k = 0;
        for (int i = 0; i < CarSpec.COLORS.length; i++) if (CarSpec.COLORS[i] != playerColor) cols[k++] = CarSpec.COLORS[i];
        shuffle(cols, r);
        int[] names = {0, 1, 2, 3, 4, 5};
        shuffle(names, r);
        float[] bias = {-0.5f, 0.35f, 0.65f, -0.15f};
        int[] specs = {0, 1, 2, 0, 1, 2};
        shuffle(specs, r);
        int d = M.clamp(difficulty, 0, 2);
        Car pl = null;
        for (int i = 0; i < 4; i++) {
            boolean isPlayer = withPlayer && i == 3;
            Car c;
            if (isPlayer) {
                c = new Car(playerSpec, playerColor, "Du", true, i + 1);
                pl = c;
            } else {
                CarSpec spec = CarSpec.ALL[specs[i] % CarSpec.ALL.length];
                c = new Car(spec, cols[i % cols.length], CarSpec.AI_NAMES[names[i]], false, i + 1);
                float var = (i - 1) * 0.012f;
                ai[i] = new AiDriver(SKILL[d] + var, CORNER[d] + var, bias[i]);
            }
            track.gridSlot(i, tmp);
            c.place(tmp[0], tmp[1], tmp[2]);
            c.idx = track.nearestGlobal(c.x, c.y);
            c.sector = Track.SECTORS - 1;
            c.laps = -1;
            c.speedMul = isPlayer ? 1f : ai[i].skill;
            cars[i] = c;
        }
        player = pl;
        order = cars.clone();
        lastRear = new float[cars.length * 4];
        wasSkidding = new boolean[cars.length];

        for (int i = 0; i < track.obstacles.size(); i++) {
            Obstacle o = track.obstacles.get(i);
            if (o.dynamic()) dynamics.add(o.copy());
            else statics.add(o);
        }
        pickupTimer = new float[track.pickupX.length];

        int theme = track.def.theme;
        int skidRoad = theme == TrackDef.THEME_GARDEN ? 0x50503418 : 0x58000000;
        int skidOff;
        switch (theme) {
            case TrackDef.THEME_GARDEN:
                skidOff = 0x60365E1C;
                dustColor = 0xAA8B6B45;
                dustColor2 = 0xAA5E9C38;
                break;
            case TrackDef.THEME_GARAGE:
                skidOff = 0x40000000;
                dustColor = 0x99BDBDB8;
                dustColor2 = 0x99A0A09A;
                break;
            case TrackDef.THEME_KITCHEN:
                skidOff = 0x30000000;
                dustColor = 0xAAFFFFFF;
                dustColor2 = 0xAAE8D9B5;
                break;
            default:
                skidOff = 0x40101040;
                dustColor = 0x99C5CAE9;
                dustColor2 = 0x99E8EAF6;
                break;
        }
        skids = new SkidMarks(skidRoad, skidOff);
        Car focus = player != null ? player : cars[0];
        camX = focus.x;
        camY = focus.y;
    }

    private static void shuffle(int[] a, Random r) {
        for (int i = a.length - 1; i > 0; i--) {
            int j = r.nextInt(i + 1);
            int t = a[i];
            a[i] = a[j];
            a[j] = t;
        }
    }

    public int timeMs() {
        return Math.round(time * 1000f);
    }

    // ------------------------------------------------------------------ events

    private void event(int id, float vol) {
        if (eventCount < events.length) {
            events[eventCount] = id;
            eventVol[eventCount] = vol;
            eventCount++;
        }
    }

    /** Copies pending events into out/vol and clears them; returns the count. */
    public int pollEvents(int[] out, float[] vol) {
        int n = Math.min(eventCount, out.length);
        System.arraycopy(events, 0, out, 0, n);
        System.arraycopy(eventVol, 0, vol, 0, n);
        eventCount = 0;
        return n;
    }

    private void showBanner(String text, float seconds, int color) {
        banner = text;
        bannerTime = seconds;
        bannerColor = color;
    }

    // ------------------------------------------------------------------ update

    public void update(float frameDt) {
        float dt = Math.min(frameDt, 0.1f);
        acc += dt;
        int steps = 0;
        while (acc >= DT && steps < 12) {
            step(DT);
            acc -= DT;
            steps++;
        }
        if (steps >= 12) acc = 0;
        frameEffects(dt);
        camera(dt);
        particles.update(dt);
        if (bannerTime > 0) bannerTime -= dt;
    }

    public void step(float dt) {
        simTime += dt;
        stateTime += dt;
        if (state == COUNTDOWN) {
            float before = countdown;
            countdown -= dt;
            for (int k = 3; k >= 1; k--) {
                if (before > k && countdown <= k) event(Sfx.COUNT, 1f);
            }
            if (countdown <= 0) {
                state = RUNNING;
                stateTime = 0;
                time = 0;
                event(Sfx.GO, 1f);
                showBanner("LOS!", 1.0f, 0xFF76FF03);
            }
        } else {
            time += dt;
        }

        // drivers
        boolean playerRacing = player != null && !player.finished;
        for (int i = 0; i < cars.length; i++) {
            Car c = cars[i];
            if (state == COUNTDOWN) {
                // engines may rev, but nobody moves before the start
                c.inThrottle = 0;
                c.inBrake = 0;
                c.inSteer = 0;
                c.vx = c.vy = 0;
                continue;
            }
            if (c == player && !c.finished && !autopilot) {
                c.inSteer = inSteer;
                c.inThrottle = inThrottle;
                c.inBrake = inBrake;
                c.speedMul = 1f;
                continue;
            }
            AiDriver d = ai[i];
            if (d == null) {
                d = ai[i] = new AiDriver(0.8f, 0.9f, 0f); // autopilot after the finish
            }
            float mul = d.skill;
            if (c.finished) mul *= 0.65f;
            else if (playerRacing) {
                float diff = c.progress - player.progress;
                mul *= 1f - M.clamp(diff / 1700f, -1f, 1f) * 0.06f;
            }
            c.speedMul = mul;
            d.drive(c, this, dt);
        }

        // physics
        for (int i = 0; i < cars.length; i++) {
            Car c = cars[i];
            int before = c.surface;
            c.surface = track.surfaceAt(c.x, c.y);
            if (c.surface == Track.WATER && before != Track.WATER && c.speed() > 120) {
                event(Sfx.SPLASH, c == player ? 1f : 0.35f);
                for (int k = 0; k < 10; k++) {
                    float a = rnd.nextFloat() * M.TAU;
                    particles.spawn(c.x, c.y, M.cos(a) * 140 + c.vx * 0.3f, M.sin(a) * 140 + c.vy * 0.3f,
                            0.5f, 4f, 6f, 0xCCBBDEFB);
                }
            }
            c.step(dt, track);
        }
        stepDynamics(dt);
        collisions();

        // tracking, laps, pickups
        for (int i = 0; i < cars.length; i++) track(cars[i]);
        pickups(dt);
        rank();
    }

    // ------------------------------------------------------------------ dynamic objects

    private void stepDynamics(float dt) {
        for (int i = 0; i < dynamics.size(); i++) {
            Obstacle o = dynamics.get(i);
            float fr = o.kind == Obstacle.BALL ? 0.8f : (o.kind == Obstacle.FRUIT ? 1.5f : 3.2f);
            int s = track.surfaceAt(o.x, o.y);
            if (s == Track.WATER) fr += 3f;
            else if (s == Track.GROUND) fr *= 1.6f;
            float f = M.exp(-fr * dt);
            o.vx *= f;
            o.vy *= f;
            o.x += o.vx * dt;
            o.y += o.vy * dt;
            float sp = M.len(o.vx, o.vy);
            if (o.kind == Obstacle.CONE) o.angle += sp * dt * 0.02f;
            else o.angle += sp * dt / o.r * 0.6f;
            // walls
            float w = Track.WALL + o.r;
            if (o.x < w) {
                o.x = w;
                o.vx = Math.abs(o.vx) * 0.5f;
            }
            if (o.y < w) {
                o.y = w;
                o.vy = Math.abs(o.vy) * 0.5f;
            }
            if (o.x > track.worldW - w) {
                o.x = track.worldW - w;
                o.vx = -Math.abs(o.vx) * 0.5f;
            }
            if (o.y > track.worldH - w) {
                o.y = track.worldH - w;
                o.vy = -Math.abs(o.vy) * 0.5f;
            }
            if (sp < 1f) continue;
            for (int k = 0; k < statics.size(); k++) {
                Obstacle st = statics.get(k);
                if (contact(o.x, o.y, o.r, st)) {
                    o.x += cn[0] * cn[2];
                    o.y += cn[1] * cn[2];
                    float vn = o.vx * cn[0] + o.vy * cn[1];
                    if (vn < 0) {
                        o.vx -= 1.5f * vn * cn[0];
                        o.vy -= 1.5f * vn * cn[1];
                    }
                }
            }
            if (barrierContact(o.x, o.y, o.r)) {
                o.x += cn[0] * cn[2];
                o.y += cn[1] * cn[2];
                float vn = o.vx * cn[0] + o.vy * cn[1];
                if (vn < 0) {
                    o.vx -= 1.5f * vn * cn[0];
                    o.vy -= 1.5f * vn * cn[1];
                }
            }
            for (int k = i + 1; k < dynamics.size(); k++) {
                Obstacle p = dynamics.get(k);
                float dx = o.x - p.x, dy = o.y - p.y;
                float dd = M.len(dx, dy), rr = o.r + p.r;
                if (dd >= rr || dd < 1e-3f) continue;
                float nx = dx / dd, ny = dy / dd, pen = rr - dd;
                float im1 = 1f / o.mass, im2 = 1f / p.mass;
                o.x += nx * pen * im1 / (im1 + im2);
                o.y += ny * pen * im1 / (im1 + im2);
                p.x -= nx * pen * im2 / (im1 + im2);
                p.y -= ny * pen * im2 / (im1 + im2);
                float rv = (o.vx - p.vx) * nx + (o.vy - p.vy) * ny;
                if (rv < 0) {
                    float j = -1.6f * rv / (im1 + im2);
                    o.vx += j * im1 * nx;
                    o.vy += j * im1 * ny;
                    p.vx -= j * im2 * nx;
                    p.vy -= j * im2 * ny;
                }
            }
        }
    }

    // ------------------------------------------------------------------ collisions

    /** contact normal x, y and penetration depth of the last successful contact test */
    private final float[] cn = new float[3];

    private boolean contact(float cx, float cy, float rad, Obstacle o) {
        if (o.box) {
            float qx = M.clamp(cx, o.x - o.hw, o.x + o.hw), qy = M.clamp(cy, o.y - o.hh, o.y + o.hh);
            float dx = cx - qx, dy = cy - qy;
            float d2 = dx * dx + dy * dy;
            if (d2 >= rad * rad) return false;
            if (d2 > 1e-6f) {
                float d = M.sqrt(d2);
                cn[0] = dx / d;
                cn[1] = dy / d;
                cn[2] = rad - d;
            } else {
                // center inside the box: push out along the shallowest axis
                float px = o.hw - Math.abs(cx - o.x), py = o.hh - Math.abs(cy - o.y);
                if (px < py) {
                    cn[0] = cx > o.x ? 1 : -1;
                    cn[1] = 0;
                    cn[2] = px + rad;
                } else {
                    cn[0] = 0;
                    cn[1] = cy > o.y ? 1 : -1;
                    cn[2] = py + rad;
                }
            }
            return true;
        }
        float dx = cx - o.x, dy = cy - o.y;
        float rr = rad + o.r;
        float d2 = dx * dx + dy * dy;
        if (d2 >= rr * rr) return false;
        float d = M.sqrt(d2);
        if (d < 1e-3f) {
            cn[0] = 1;
            cn[1] = 0;
        } else {
            cn[0] = dx / d;
            cn[1] = dy / d;
        }
        cn[2] = rr - d;
        return true;
    }

    private boolean barrierContact(float cx, float cy, float rad) {
        float[] s = track.barrierSegs;
        float rr = rad + Track.BARRIER_R;
        float best = 0;
        boolean hit = false;
        for (int i = 0; i < track.barrierSegCount; i++) {
            float x1 = s[i * 4], y1 = s[i * 4 + 1], x2 = s[i * 4 + 2], y2 = s[i * 4 + 3];
            if (Math.abs(cx - x1) > 60 + rr || Math.abs(cy - y1) > 60 + rr) continue;
            float vx = x2 - x1, vy = y2 - y1;
            float l2 = vx * vx + vy * vy;
            float t = l2 > 0 ? M.clamp(((cx - x1) * vx + (cy - y1) * vy) / l2, 0, 1) : 0;
            float qx = x1 + vx * t, qy = y1 + vy * t;
            float dx = cx - qx, dy = cy - qy;
            float d2 = dx * dx + dy * dy;
            if (d2 < rr * rr) {
                float d = M.sqrt(d2);
                float pen = rr - d;
                if (pen > best) {
                    best = pen;
                    hit = true;
                    if (d > 1e-3f) {
                        cn[0] = dx / d;
                        cn[1] = dy / d;
                    } else {
                        cn[0] = -vy / M.sqrt(l2);
                        cn[1] = vx / M.sqrt(l2);
                    }
                    cn[2] = pen;
                }
            }
        }
        return hit;
    }

    private void collisions() {
        for (int i = 0; i < cars.length; i++) {
            Car c = cars[i];
            float fx = M.cos(c.a), fy = M.sin(c.a);
            float off = c.circleOffset(), rad = c.radius();
            for (int k = -1; k <= 1; k += 2) {
                float cx = c.x + fx * off * k, cy = c.y + fy * off * k;
                // walls of the room
                float w = Track.WALL;
                if (cx - rad < w) hitStatic(c, cx, cy, 1, 0, w - (cx - rad), rad);
                else if (cx + rad > track.worldW - w) hitStatic(c, cx, cy, -1, 0, cx + rad - (track.worldW - w), rad);
                if (cy - rad < w) hitStatic(c, cx, cy, 0, 1, w - (cy - rad), rad);
                else if (cy + rad > track.worldH - w) hitStatic(c, cx, cy, 0, -1, cy + rad - (track.worldH - w), rad);
                // static obstacles
                for (int j = 0; j < statics.size(); j++) {
                    Obstacle o = statics.get(j);
                    if (Math.abs(o.x - cx) > o.extent() + rad + 4 || Math.abs(o.y - cy) > o.extent() + rad + 4) continue;
                    if (contact(cx, cy, rad, o)) hitStatic(c, cx, cy, cn[0], cn[1], cn[2], rad);
                }
                if (barrierContact(cx, cy, rad)) hitStatic(c, cx, cy, cn[0], cn[1], cn[2], rad);
                // pushable objects
                for (int j = 0; j < dynamics.size(); j++) {
                    Obstacle o = dynamics.get(j);
                    if (!contact(cx, cy, rad, o)) continue;
                    float nx = cn[0], ny = cn[1], pen = cn[2];
                    float im1 = 1f / c.spec.mass, im2 = 1f / o.mass;
                    c.x += nx * pen * im1 / (im1 + im2);
                    c.y += ny * pen * im1 / (im1 + im2);
                    o.x -= nx * pen * im2 / (im1 + im2);
                    o.y -= ny * pen * im2 / (im1 + im2);
                    float rv = (c.vx - o.vx) * nx + (c.vy - o.vy) * ny;
                    if (rv < 0) {
                        float e = o.kind == Obstacle.BALL ? 0.7f : 0.3f;
                        float jj = -(1 + e) * rv / (im1 + im2);
                        c.vx += jj * im1 * nx;
                        c.vy += jj * im1 * ny;
                        o.vx -= jj * im2 * nx;
                        o.vy -= jj * im2 * ny;
                        if (-rv > 120 && c.hitCooldown <= 0) {
                            event(Sfx.BUMP, volumeFor(c, -rv / 500f));
                            c.hitCooldown = 0.25f;
                        }
                    }
                }
            }
        }
        // car vs car
        for (int i = 0; i < cars.length; i++) {
            for (int j = i + 1; j < cars.length; j++) carCar(cars[i], cars[j]);
        }
    }

    private void hitStatic(Car c, float cx, float cy, float nx, float ny, float pen, float rad) {
        c.x += nx * pen;
        c.y += ny * pen;
        float vn = c.vx * nx + c.vy * ny;
        if (vn >= 0) return;
        float e = 0.35f;
        float jx = -(1 + e) * vn * nx, jy = -(1 + e) * vn * ny;
        c.vx += jx;
        c.vy += jy;
        // friction along the wall
        float tvx = c.vx - (c.vx * nx + c.vy * ny) * nx, tvy = c.vy - (c.vx * nx + c.vy * ny) * ny;
        c.vx -= tvx * 0.08f;
        c.vy -= tvy * 0.08f;
        float rx = cx - c.x, ry = cy - c.y;
        c.spin += (rx * jy - ry * jx) * 0.0006f;
        float impact = -vn;
        if (impact > 130 && c.hitCooldown <= 0) {
            c.hitCooldown = 0.2f;
            c.hits++;
            event(Sfx.HIT, volumeFor(c, impact / 450f));
            float px = cx - nx * rad, py = cy - ny * rad;
            for (int k = 0; k < 8; k++) {
                float a = rnd.nextFloat() * M.TAU;
                float sp = 60 + rnd.nextFloat() * 180;
                particles.spawn(px, py, M.cos(a) * sp + nx * 80, M.sin(a) * sp + ny * 80, 0.35f, 2.2f, -3f,
                        k % 2 == 0 ? 0xFFFFD54F : 0xFFFF8F00);
            }
            if (c == player) shake = Math.max(shake, Math.min(14f, impact / 30f));
        }
    }

    private void carCar(Car a, Car b) {
        float fax = M.cos(a.a), fay = M.sin(a.a), fbx = M.cos(b.a), fby = M.sin(b.a);
        float oa = a.circleOffset(), ob = b.circleOffset();
        if (Math.abs(a.x - b.x) > 80 || Math.abs(a.y - b.y) > 80) return;
        for (int i = -1; i <= 1; i += 2) {
            float ax = a.x + fax * oa * i, ay = a.y + fay * oa * i;
            for (int j = -1; j <= 1; j += 2) {
                float bx = b.x + fbx * ob * j, by = b.y + fby * ob * j;
                float dx = ax - bx, dy = ay - by;
                float rr = a.radius() + b.radius();
                float d2 = dx * dx + dy * dy;
                if (d2 >= rr * rr || d2 < 1e-4f) continue;
                float d = M.sqrt(d2);
                float nx = dx / d, ny = dy / d, pen = rr - d;
                float ima = 1f / a.spec.mass, imb = 1f / b.spec.mass;
                a.x += nx * pen * ima / (ima + imb);
                a.y += ny * pen * ima / (ima + imb);
                b.x -= nx * pen * imb / (ima + imb);
                b.y -= ny * pen * imb / (ima + imb);
                float rv = (a.vx - b.vx) * nx + (a.vy - b.vy) * ny;
                if (rv < 0) {
                    float jj = -1.3f * rv / (ima + imb);
                    a.vx += jj * ima * nx;
                    a.vy += jj * ima * ny;
                    b.vx -= jj * imb * nx;
                    b.vy -= jj * imb * ny;
                    float rax = ax - a.x, ray = ay - a.y, rbx = bx - b.x, rby = by - b.y;
                    a.spin += (rax * ny - ray * nx) * jj * ima * 0.0005f;
                    b.spin -= (rbx * ny - rby * nx) * jj * imb * 0.0005f;
                    if (-rv > 110 && a.hitCooldown <= 0 && b.hitCooldown <= 0) {
                        a.hitCooldown = b.hitCooldown = 0.25f;
                        float vol = Math.max(volumeFor(a, -rv / 450f), volumeFor(b, -rv / 450f));
                        event(Sfx.BUMP, vol);
                        if (a == player || b == player) shake = Math.max(shake, Math.min(8f, -rv / 50f));
                    }
                }
            }
        }
    }

    private float volumeFor(Car c, float v) {
        v = M.clamp(v, 0.15f, 1f);
        if (c == player || player == null) return v;
        float d = M.len(c.x - camX, c.y - camY);
        return v * M.clamp(1f - d / 900f, 0f, 1f) * 0.7f;
    }

    // ------------------------------------------------------------------ laps & ranking

    private void track(Car c) {
        int prev = c.idx;
        int idx = track.nearestLocal(c.x, c.y, prev, 10);
        float d2 = track.distSq(idx, c.x, c.y);
        float far = track.hw * 2.6f;
        if (d2 > far * far) {
            int g = track.nearestGlobal(c.x, c.y);
            if (track.distSq(g, c.x, c.y) < d2 * 0.3f) idx = g;
        }
        c.idx = idx;
        int n = track.n;
        int sPrev = track.sectorOf(prev), sNew = track.sectorOf(idx);
        if (sPrev == Track.SECTORS - 1 && sNew == 0) {
            // crossed the line forward
            if (c.sector == Track.SECTORS - 1) {
                c.laps++;
                c.sector = 0;
                lapCompleted(c);
            }
        } else if (sPrev == 0 && sNew == Track.SECTORS - 1) {
            // crossed the line backwards
            if (c.sector == 0) {
                c.laps--;
                c.sector = Track.SECTORS - 1;
            }
        } else if (sNew == c.sector + 1) {
            c.sector = sNew;
        } else if (sNew == c.sector - 1 && sNew >= 0) {
            c.sector = sNew;
        }
        // ranking value: laps * length + distance into the lap, capped at the next sector boundary
        float s = idx * track.spacing;
        float cap = c.sector >= Track.SECTORS - 1 ? track.length : track.sectorStart(c.sector + 1) * track.spacing + track.spacing;
        if (c.sector == Track.SECTORS - 1 && sNew == 0) s = track.length; // just past the line without a valid lap
        c.progress = c.laps * track.length + Math.min(s, cap);
        if (c.finished) c.progress = 1e9f - c.finishMs;

        // wrong way detection
        float dot = M.cos(c.a) * track.tx[idx] + M.sin(c.a) * track.ty[idx];
        float vdot = c.vx * track.tx[idx] + c.vy * track.ty[idx];
        if (state != COUNTDOWN && dot < -0.4f && vdot < -40f) c.wrongWay += DT;
        else c.wrongWay = Math.max(0, c.wrongWay - DT * 3);
        if (n <= 0) c.wrongWay = 0;
    }

    private void lapCompleted(Car c) {
        if (c.laps <= 0 || c.finished) return; // first crossing right after the start
        int now = timeMs();
        int lap = now - c.lapStartMs;
        c.lapStartMs = now;
        c.lastLapMs = lap;
        boolean best = c.bestLapMs < 0 || lap < c.bestLapMs;
        if (best) c.bestLapMs = lap;
        if (c.laps >= laps) {
            c.finished = true;
            c.finishMs = now;
            if (c == player) {
                state = PLAYER_DONE;
                stateTime = 0;
                rank();
                event(Sfx.FINISH, 1f);
                showBanner("ZIEL!  Platz " + c.place, 3f, c.place == 1 ? 0xFFFFD740 : 0xFFFFFFFF);
            }
            return;
        }
        if (c == player) {
            event(Sfx.LAP, 1f);
            if (c.laps == laps - 1) showBanner("Letzte Runde!", 1.8f, 0xFFFFD740);
            else showBanner("Runde " + (c.laps + 1) + "/" + laps, 1.6f, 0xFFFFFFFF);
        }
    }

    private void rank() {
        // insertion sort (4 cars): finished first by finish time, then by progress
        for (int i = 1; i < order.length; i++) {
            Car c = order[i];
            int j = i - 1;
            while (j >= 0 && ahead(c, order[j])) {
                order[j + 1] = order[j];
                j--;
            }
            order[j + 1] = c;
        }
        for (int i = 0; i < order.length; i++) order[i].place = i + 1;
    }

    private static boolean ahead(Car a, Car b) {
        if (a.finished != b.finished) return a.finished;
        if (a.finished) return a.finishMs < b.finishMs;
        return a.progress > b.progress;
    }

    public boolean allFinished() {
        for (int i = 0; i < cars.length; i++) if (!cars[i].finished) return false;
        return true;
    }

    // ------------------------------------------------------------------ pickups

    private void pickups(float dt) {
        for (int i = 0; i < pickupTimer.length; i++) {
            if (pickupTimer[i] > 0) {
                pickupTimer[i] -= dt;
                continue;
            }
            float px = track.pickupX[i], py = track.pickupY[i];
            for (int k = 0; k < cars.length; k++) {
                Car c = cars[k];
                if (Math.abs(c.x - px) > 44 || Math.abs(c.y - py) > 44) continue;
                if (M.len(c.x - px, c.y - py) > 38) continue;
                c.turbo = 1.7f;
                pickupTimer[i] = 6f;
                event(Sfx.PICKUP, volumeFor(c, 1f));
                for (int p = 0; p < 12; p++) {
                    float a = p / 12f * M.TAU;
                    particles.spawn(px, py, M.cos(a) * 160, M.sin(a) * 160, 0.45f, 3.5f, -4f, 0xFFFFEB3B);
                }
                if (c == player) showBanner("TURBO!", 1.0f, 0xFFFFEB3B);
                break;
            }
        }
    }

    // ------------------------------------------------------------------ effects & camera

    private void frameEffects(float dt) {
        for (int i = 0; i < cars.length; i++) {
            Car c = cars[i];
            float fx = M.cos(c.a), fy = M.sin(c.a);
            float rx = -fy, ry = fx;
            float bx = c.x - fx * c.spec.length * 0.3f, by = c.y - fy * c.spec.length * 0.3f;
            float w = c.spec.width * 0.42f;
            float lx = bx - rx * w, ly = by - ry * w, rrx = bx + rx * w, rry = by + ry * w;
            float sp = c.speed();
            boolean skidding = (c.skid > 95f && sp > 90f)
                    || (c.inBrake > 0 && c.forwardSpeed() > 220f)
                    || (c.surface == Track.OIL && sp > 110f);
            if (c.surface == Track.WATER) skidding = false;
            if (skidding && wasSkidding[i]) {
                int kind = (c.surface == Track.ROAD || c.surface == Track.OIL) ? 0 : 1;
                skids.add(lastRear[i * 4], lastRear[i * 4 + 1], lx, ly, kind);
                skids.add(lastRear[i * 4 + 2], lastRear[i * 4 + 3], rrx, rry, kind);
            }
            wasSkidding[i] = skidding;
            lastRear[i * 4] = lx;
            lastRear[i * 4 + 1] = ly;
            lastRear[i * 4 + 2] = rrx;
            lastRear[i * 4 + 3] = rry;

            // particles
            if (c.surface == Track.GROUND && sp > 120f && rnd.nextFloat() < dt * sp * 0.05f) {
                particles.spawn(bx + (rnd.nextFloat() - 0.5f) * 14, by + (rnd.nextFloat() - 0.5f) * 14,
                        -c.vx * 0.15f + (rnd.nextFloat() - 0.5f) * 60, -c.vy * 0.15f + (rnd.nextFloat() - 0.5f) * 60,
                        0.6f, 4f, 14f, rnd.nextBoolean() ? dustColor : dustColor2);
            }
            if (c.surface == Track.WATER && sp > 60f && rnd.nextFloat() < dt * sp * 0.06f) {
                particles.spawn(bx, by, (rnd.nextFloat() - 0.5f) * 120, (rnd.nextFloat() - 0.5f) * 120,
                        0.5f, 3.5f, 5f, 0xBBE3F2FD);
            }
            if (skidding && c.surface == Track.ROAD && rnd.nextFloat() < dt * 18f) {
                particles.spawn(rnd.nextBoolean() ? lx : rrx, rnd.nextBoolean() ? ly : rry,
                        (rnd.nextFloat() - 0.5f) * 40, (rnd.nextFloat() - 0.5f) * 40, 0.7f, 5f, 16f, 0x66DDDDDD);
            }
            if (c.turbo > 0 && rnd.nextFloat() < dt * 40f) {
                float ex = c.x - fx * c.spec.length * 0.55f, ey = c.y - fy * c.spec.length * 0.55f;
                particles.spawn(ex, ey, -fx * 120 + (rnd.nextFloat() - 0.5f) * 50, -fy * 120 + (rnd.nextFloat() - 0.5f) * 50,
                        0.3f, 4f, -6f, rnd.nextBoolean() ? 0xFFFF9100 : 0xFFFFEA00);
            }
        }
    }

    private void camera(float dt) {
        Car f = player != null ? player : order[0];
        float lead = 0.33f;
        float tx = f.x + M.clamp(f.vx * lead, -260, 260), ty = f.y + M.clamp(f.vy * lead, -200, 200);
        float k = 1f - M.exp(-4.5f * dt);
        camX += (tx - camX) * k;
        camY += (ty - camY) * k;
        float vh = 600f + f.speed() * 0.17f;
        viewH += (vh - viewH) * (1f - M.exp(-1.5f * dt));
        shake *= M.exp(-7f * dt);
        shakeX = (rnd.nextFloat() - 0.5f) * shake;
        shakeY = (rnd.nextFloat() - 0.5f) * shake;
    }

    public ArrayList<Obstacle> obstaclesNear(float x, float y, float range) {
        near.clear();
        for (int i = 0; i < statics.size(); i++) {
            Obstacle o = statics.get(i);
            if (Math.abs(o.x - x) < range + o.extent() && Math.abs(o.y - y) < range + o.extent()) near.add(o);
        }
        for (int i = 0; i < dynamics.size(); i++) {
            Obstacle o = dynamics.get(i);
            if (Math.abs(o.x - x) < range && Math.abs(o.y - y) < range) near.add(o);
        }
        return near;
    }

    // ------------------------------------------------------------------ rendering

    private static final float[] BOLT = {3, -15, -9, 3, -1, 3, -4, 15, 9, -4, 1, -4};

    /** Visible world rectangle of the last render: l, t, r, b. */
    public final float[] view = new float[4];

    public void render(Gfx g, float vw, float vh, TrackTiles tiles, float time) {
        float z = vh / viewH;
        float halfW = vw / z / 2f, halfH = vh / z / 2f;
        float cx = track.worldW > halfW * 2 ? M.clamp(camX, halfW, track.worldW - halfW) : track.worldW / 2f;
        float cy = track.worldH > halfH * 2 ? M.clamp(camY, halfH, track.worldH - halfH) : track.worldH / 2f;
        cx += shakeX;
        cy += shakeY;
        float l = cx - halfW, t = cy - halfH, r = cx + halfW, b = cy + halfH;
        view[0] = l;
        view[1] = t;
        view[2] = r;
        view[3] = b;
        g.save();
        g.scale(z, z);
        g.translate(-l, -t);
        g.setColor(0xFF15171C);
        g.fillRect(l, t, r, b);
        tiles.draw(g, l, t, r, b);
        skids.draw(g, l, t, r, b, 3.2f);

        // pickups
        for (int i = 0; i < pickupTimer.length; i++) {
            if (pickupTimer[i] > 0) continue;
            float px = track.pickupX[i], py = track.pickupY[i];
            if (px < l - 40 || px > r + 40 || py < t - 40 || py > b + 40) continue;
            float pulse = 1f + 0.12f * M.sin(time * 6f + i);
            g.setColor(0x55FFEB3B);
            g.fillCircle(px, py, 30 * pulse);
            g.setColor(0xFFE65100);
            g.fillCircle(px, py, 21);
            g.setColor(0xFFFFB300);
            g.fillCircle(px, py, 18);
            g.save();
            g.translate(px, py);
            g.rotate(M.sin(time * 2f + i) * 0.3f);
            g.scale(pulse, pulse);
            g.setColor(0xFFFFFFFF);
            g.fillPoly(BOLT, 6);
            g.restore();
        }
        for (int i = 0; i < dynamics.size(); i++) {
            Obstacle o = dynamics.get(i);
            if (o.x < l - 60 || o.x > r + 60 || o.y < t - 60 || o.y > b + 60) continue;
            ObstaclePainter.draw(g, o);
        }
        for (int i = 0; i < cars.length; i++) {
            Car c = cars[i];
            if (c.x < l - 60 || c.x > r + 60 || c.y < t - 60 || c.y > b + 60) continue;
            CarPainter.drawShadow(g, c.spec, c.x, c.y, c.a);
        }
        for (int i = 0; i < cars.length; i++) {
            Car c = cars[i];
            if (c.x < l - 60 || c.x > r + 60 || c.y < t - 60 || c.y > b + 60) continue;
            float sway = M.clamp(-c.forwardSpeed() / 500f, -1f, 1f) + c.steer * 0.3f;
            CarPainter.draw(g, c.spec, c.color, c.x, c.y, c.a, c.steer, c.inBrake > 0 && c.forwardSpeed() > 5,
                    c.turbo > 0, sway, time + i);
            if (c == player && state == COUNTDOWN) {
                // marker above the player's car before the start
                float bob = M.sin(time * 6f) * 4f;
                g.setColor(0xFFFFFFFF);
                float my = c.y - 42 + bob;
                TRI[0] = c.x - 10;
                TRI[1] = my - 12;
                TRI[2] = c.x + 10;
                TRI[3] = my - 12;
                TRI[4] = c.x;
                TRI[5] = my;
                g.fillPoly(TRI, 3);
            }
        }
        particles.draw(g, l, t, r, b);
        g.restore();
    }

    private static final float[] TRI = new float[6];
}
