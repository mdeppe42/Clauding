package de.rccars.flitzer.core;

/**
 * Procedural ground: computes every pixel of the ground images from the road distance field, the
 * surface zones and layered noise (grass, dirt, gravel, cobbles, felt, paving, water, mud, sand,
 * ice/slime), then paints ground decorations and the start line on top.
 */
public final class GroundPainter {
    private final Track t;
    private final Theme th;
    private final int gw, gh;
    private final float[] road, zv, mainRoad;
    /** 0..1 per main sample: how much of a corner it is (for the kerbs of the race circuit). */
    private final float[] kerb;
    private final byte[] zt;
    private static final float[] P = new float[64];

    public GroundPainter(Track t) {
        this.t = t;
        this.th = Theme.of(t.def.theme);
        gw = t.gw;
        gh = t.gh;
        road = t.roadField;
        mainRoad = t.mainField;
        kerb = new float[t.n];
        for (int i = 0; i < t.n; i++) {
            float m = 0;
            for (int k = -8; k <= 8; k++) m = Math.max(m, Math.abs(t.curv[t.wrap(i + k)]));
            kerb[i] = smooth(1f / 520f, 1f / 330f, m);
        }
        zv = t.zoneVal;
        zt = t.zoneType;
        java.util.ArrayList<TrackDef.Decor> fl = new java.util.ArrayList<TrackDef.Decor>();
        for (int i = 0; i < t.def.decor.size(); i++) {
            TrackDef.Decor d = t.def.decor.get(i);
            if (d.type == TrackDef.DECOR_FIELD || d.type == TrackDef.DECOR_CROPS) fl.add(d);
        }
        fields = fl.toArray(new TrackDef.Decor[0]);
        int nh = 0;
        for (int i = 0; i < t.ramps.length; i++) if (t.ramps[i].type == TrackDef.RAMP_HUMP) nh++;
        humps = new Track.Ramp[nh];
        nh = 0;
        for (int i = 0; i < t.ramps.length; i++) if (t.ramps[i].type == TrackDef.RAMP_HUMP) humps[nh++] = t.ramps[i];
        findReflections();
    }

    private final TrackDef.Decor[] fields;
    private final Track.Ramp[] humps;
    /** Weather of the race; rain makes the roads dark and glossy. */
    public int weather;
    /**
     * Seen straight from above for the 3D world: no light baked into the humps (they are real
     * geometry there) and no mirror images in the water.
     */
    public boolean topDown;

    // things mirrored in the water: x, y, crown height, crown radius, trunk radius, top, color
    private float[] rfX = new float[0], rfY, rfZ, rfR, rfT, rfTop;
    private int[] rfC;
    private int rfN;

    /** Trees and tall things standing close enough to water to be mirrored in it. */
    private void findReflections() {
        int n = 0;
        int cap = 32;
        rfX = new float[cap];
        rfY = new float[cap];
        rfZ = new float[cap];
        rfR = new float[cap];
        rfT = new float[cap];
        rfTop = new float[cap];
        rfC = new int[cap];
        boolean water = false;
        for (int i = 0; i < t.zones.size(); i++) {
            int ty = t.zones.get(i).type;
            if (ty == Track.WATER || ty == Track.DEEP) water = true;
        }
        if (!water) return;
        for (int i = 0; i < t.obstacles.size() && n < cap; i++) {
            Obstacle o = t.obstacles.get(i);
            if (o.dynamic()) continue;
            float z, cr, tr, top;
            int col;
            switch (o.kind) {
                case Obstacle.TREE:
                    z = o.height * 0.76f;
                    cr = o.r * 1.5f;
                    tr = o.r * 0.6f;
                    col = o.color != 0 ? o.color : 0xFF3D7027;
                    break;
                case Obstacle.WILLOW:
                    z = o.height * 0.75f;
                    cr = o.r * 1.9f;
                    tr = o.r * 0.55f;
                    col = 0xFF6E9A3A;
                    break;
                case Obstacle.LIGHTHOUSE:
                case Obstacle.OBELISK:
                case Obstacle.PILLAR:
                    z = o.height * 0.5f;
                    cr = 0;
                    tr = o.r * 0.9f;
                    col = 0xFFE0E0E0;
                    break;
                default:
                    continue;
            }
            top = z + cr * 1.3f + 4;
            if (cr == 0) top = o.height;
            // only if water lies below it on the screen, within reach of the mirror image
            boolean near = false;
            for (float d = 6; d < top * Proj.H / Proj.K + 10 && !near; d += 8) {
                int zt = zoneTypeAt(o.x, o.y + d);
                if (zt == Track.WATER || zt == Track.DEEP) near = true;
            }
            if (!near) continue;
            rfX[n] = o.x;
            rfY[n] = o.y;
            rfZ[n] = z;
            rfR[n] = cr;
            rfT[n] = tr;
            rfTop[n] = top;
            rfC[n] = col;
            n++;
        }
        rfN = n;
    }

    /**
     * The ground at (x, y) for the screen shaders, as a color: red = water (rising over the first few
     * units from the shore), green = how deep, blue = road surface.
     */
    public int fxMask(float x, float y) {
        float z = zoneAt(x, y);
        int ty = zoneType;
        float water = 0, depth = 0;
        if (ty == Track.WATER || ty == Track.DEEP) {
            water = smooth(1f, 8f, z);
            depth = ty == Track.DEEP ? 0.5f + 0.5f * smooth(0, 110f, z) : 0.45f * smooth(0, 50f, z);
        }
        float road = smooth(1.5f, -3f, roadAt(x, y)) * (1f - water);
        return 0xFF000000 | (Math.round(water * 255) << 16) | (Math.round(depth * 255) << 8) | Math.round(road * 255);
    }

    private int zoneTypeAt(float x, float y) {
        zoneAt(x, y);
        return zoneType;
    }

    /** Mirror images of trees and towers in still water, broken up by small waves. */
    private int reflect(int c, float x, float y, float strength) {
        float vy = y * Proj.K;
        for (int i = 0; i < rfN; i++) {
            float rz = (vy - rfY[i] * Proj.K) / Proj.H;
            if (rz <= 0 || rz > rfTop[i]) continue;
            float wob = M.sin(y * 0.6f + x * 0.04f) * 2.4f + M.sin(y * 1.7f) * 1.1f;
            float dx = x - rfX[i] + wob;
            if (rfR[i] > 0) {
                float ex = dx / (rfR[i] * 1.5f), ez = (rz - rfZ[i]) / (rfR[i] * 1.2f);
                float edge = 1f + (Noise.fbm(x * 0.2f + i * 13, rz * 0.2f) - 0.5f) * 0.5f;
                if (ex * ex + ez * ez < edge) {
                    float fade = 1f - 0.35f * rz / rfTop[i];
                    return mix(c, mul(rfC[i], 0.5f), strength * 0.5f * fade);
                }
            }
            if (Math.abs(dx) < rfT[i] && rz < (rfR[i] > 0 ? rfZ[i] : rfTop[i])) {
                return mix(c, rfR[i] > 0 ? 0xFF3A2C20 : mul(rfC[i], 0.8f), strength * 0.4f);
            }
        }
        return c;
    }

    /** Color of the sky mirrored in water and on wet roads. */
    private int skyColor() {
        if (th.night) return 0xFF243048;
        switch (weather) {
            case Settings.RAIN:
                return 0xFF8A96A2;
            case Settings.EVENING:
                return 0xFFF0A070;
            default:
                return 0xFFCFE6F5;
        }
    }

    /** Visual height of the earth humps: the driving profile, softened at the sides. */
    private float humpHeight(Track.Ramp r, float x, float y) {
        float dx = x - r.x, dy = y - r.y;
        float u = dx * r.ux + dy * r.uy;
        if (u <= 0 || u >= r.len) return 0;
        float v = Math.abs(-dx * r.uy + dy * r.ux);
        float side = smooth(r.halfW + 18f, r.halfW - 6f, v);
        if (side <= 0) return 0;
        float f = u / r.len;
        return r.height * (0.5f - 0.5f * M.cos(f * M.TAU)) * side;
    }

    /** Brightness factor of the humps' slopes at a ground pixel (1 = flat). */
    private float humpLight(float x, float y) {
        float light = 1f;
        for (int i = 0; i < humps.length; i++) {
            Track.Ramp r = humps[i];
            float ext = r.len + r.halfW + 30;
            if (Math.abs(x - r.x) > ext || Math.abs(y - r.y) > ext) continue;
            // the mound is drawn where its surface appears in the oblique view
            float h = humpHeight(r, x, y);
            float yy = y + h * Proj.H / Proj.K;
            h = humpHeight(r, x, yy);
            if (h <= 0.05f) continue;
            float e = 2f;
            float gx = (humpHeight(r, x + e, yy) - humpHeight(r, x - e, yy)) / (2 * e);
            float gy = (humpHeight(r, x, yy + e) - humpHeight(r, x, yy - e)) / (2 * e);
            float nx = -gx * 2.0f, ny = -gy * 2.0f, nz = 1f;
            float inv = 1f / M.sqrt(nx * nx + ny * ny + nz * nz);
            float s = Proj.shade(nx * inv, ny * inv, nz * inv) / Proj.shade(0, 0, 1);
            float hh = h / r.height;
            light *= 1f + (s - 1f) * 1.1f + hh * hh * 0.14f;
        }
        return light;
    }

    /** Ploughed fields and crop rows, shaded per pixel. */
    private int field(int base, float x, float y, float n1, float n2, float gr) {
        for (int i = 0; i < fields.length; i++) {
            TrackDef.Decor d = fields[i];
            float dx = x - d.x, dy = y - d.y;
            if (Math.abs(dx) > d.w + 12 + d.h || Math.abs(dy) > d.h + 12 + d.w) continue;
            float c = M.cos(-d.angle), sn = M.sin(-d.angle);
            float lx = dx * c - dy * sn, ly = dx * sn + dy * c;
            float edge = Math.min(d.w - Math.abs(lx), d.h - Math.abs(ly)) + (n2 - 0.5f) * 10f;
            float a = smooth(-3f, 5f, edge);
            if (a <= 0) continue;
            float ph = (ly + d.h) / 14f;
            float fr = ph - (float) Math.floor(ph);
            float ridge = M.cos(fr * M.TAU);
            int soil = mix(0xFF5E4029, 0xFF7E5C3A, smooth(0.3f, 0.75f, n2));
            soil = mul(soil, 0.86f + 0.2f * ridge * (d.angle == 0 ? 1f : 0.8f) + (gr - 0.5f) * 0.16f);
            if (d.type == TrackDef.DECOR_CROPS) {
                // plants sit on the ridges
                float row = (float) Math.floor(ph);
                float cy = -d.h + row * 14f;
                float j = Math.round(lx / 9f);
                float hs = Noise.hash(Math.round(j) * 7 + i * 31, Math.round(row) * 13);
                float cx = j * 9f + (hs - 0.5f) * 3f;
                float rad = 3.6f + hs * 1.6f;
                float pdx = lx - cx, pdy = ly - cy;
                float pd = M.sqrt(pdx * pdx + pdy * pdy);
                float sdx = pdx - 2.2f, sdy = pdy - 2.4f;
                if (M.sqrt(sdx * sdx + sdy * sdy) < rad) soil = mul(soil, 0.68f);
                if (pd < rad) {
                    int leaf = mix(0xFF5E9A2E, 0xFFA8C43A, hs);
                    float lit = 1.15f - 0.35f * smooth(-rad, rad, pdx + pdy);
                    soil = mul(leaf, lit * (0.92f + gr * 0.16f));
                }
            }
            base = mix(base, soil, a);
        }
        return base;
    }

    // ------------------------------------------------------------------ helpers

    private static float smooth(float e0, float e1, float x) {
        float t = (x - e0) / (e1 - e0);
        if (t <= 0) return 0;
        if (t >= 1) return 1;
        return t * t * (3 - 2 * t);
    }

    private static int mix(int a, int b, float f) {
        if (f <= 0) return a;
        if (f >= 1) return b;
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        int r = (int) (ar + (br - ar) * f), g = (int) (ag + (bg - ag) * f), bl = (int) (ab + (bb - ab) * f);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    private static int mul(int c, float f) {
        int r = (int) (((c >> 16) & 255) * f), g = (int) (((c >> 8) & 255) * f), b = (int) ((c & 255) * f);
        if (r > 255) r = 255;
        if (g > 255) g = 255;
        if (b > 255) b = 255;
        if (r < 0) r = 0;
        if (g < 0) g = 0;
        if (b < 0) b = 0;
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private float roadAt(float x, float y) {
        return fieldAt(road, x, y);
    }

    private float fieldAt(float[] road, float x, float y) {
        float fx = x / Track.GRID, fy = y / Track.GRID;
        int c = (int) fx, r = (int) fy;
        if (fx < 0 || fy < 0 || c >= gw - 1 || r >= gh - 1) return Track.FIELD;
        float ax = fx - c, ay = fy - r;
        int o = r * gw + c;
        float a = road[o] + (road[o + 1] - road[o]) * ax;
        float b = road[o + gw] + (road[o + gw + 1] - road[o + gw]) * ax;
        return a + (b - a) * ay;
    }

    private int zoneType;

    private float zoneAt(float x, float y) {
        float fx = x / Track.GRID, fy = y / Track.GRID;
        int c = (int) fx, r = (int) fy;
        zoneType = 0;
        if (fx < 0 || fy < 0 || c >= gw - 1 || r >= gh - 1) return -100;
        int o = r * gw + c;
        float v00 = zv[o], v10 = zv[o + 1], v01 = zv[o + gw], v11 = zv[o + gw + 1];
        float best = v00;
        int bo = o;
        if (v10 > best) {
            best = v10;
            bo = o + 1;
        }
        if (v01 > best) {
            best = v01;
            bo = o + gw;
        }
        if (v11 > best) {
            best = v11;
            bo = o + gw + 1;
        }
        if (best < -30f) return -100;
        int ty = zt[bo];
        zoneType = ty;
        // corners inside a different zone count as outside this one, so neighbouring zones meet smoothly
        if (zt[o] != ty && v00 > 0) v00 = -v00;
        if (zt[o + 1] != ty && v10 > 0) v10 = -v10;
        if (zt[o + gw] != ty && v01 > 0) v01 = -v01;
        if (zt[o + gw + 1] != ty && v11 > 0) v11 = -v11;
        float ax = fx - c, ay = fy - r;
        float a = v00 + (v10 - v00) * ax, b = v01 + (v11 - v01) * ax;
        return a + (b - a) * ay;
    }

    // ------------------------------------------------------------------ pixel shader

    /** Color of the ground at world point (x, y); px, py are pixel coordinates for grain. */
    public int shade(float x, float y, int px, int py) {
        float n1 = Noise.fbm(x * 0.16f, y * 0.16f);
        float n2 = Noise.fbm(x * 0.9f + 37, y * 0.9f + 11);
        float gr = Noise.grain(px, py);
        int base = ground(x, y, n1, n2, gr);
        float d = roadAt(x, y);
        if (d < th.edgeSoft + 14) {
            float jitter = (Noise.fbm(x * 0.5f + 91, y * 0.5f + 53) - 0.5f) * th.edgeSoft * 1.6f;
            float dd = d + jitter;
            if (th.roadType == Theme.ROAD_DIRT || th.roadType == Theme.ROAD_FARM) {
                // trampled verge next to dirt roads
                float worn = smooth(16, 0, dd) * 0.22f;
                base = mix(base, mul(th.rEdge, 1.15f), worn);
            }
            float a = th.edgeSoft <= 2f ? (dd < 0 ? 1 : 0) : smooth(th.edgeSoft, -th.edgeSoft, dd);
            if (a > 0) {
                float hw = t.widthNear(x, y);
                float dm = mainRoad != null ? fieldAt(mainRoad, x, y) : d;
                if (dm > d + 1f && dm > 0) {
                    // a hidden shortcut: no road, only a trodden path through the ground with two ruts
                    base = trail(base, x, y, d, dd, hw, n1, n2, gr);
                } else {
                    int rc = roadColor(x, y, d, n1, n2, gr, hw);
                    if (weather == Settings.RAIN) rc = wet(rc, x, y, d, hw);
                    base = mix(base, rc, a);
                }
            }
        }
        if (weather == Settings.RAIN && d >= th.edgeSoft) base = mul(base, 0.9f);
        if (fields.length > 0) base = field(base, x, y, n1, n2, gr);
        if (humps.length > 0 && !topDown) {
            float hl = humpLight(x, y);
            if (hl != 1f) base = mul(base, hl);
        }
        float z = zoneAt(x, y);
        if (z > -30f && zoneType != 0) {
            if (zoneType == Track.WATER || zoneType == Track.DEEP || zoneType == Track.MUD)
                z += (Noise.fbm(x * 0.35f + 13, y * 0.35f + 77) - 0.5f) * 14f;
            base = zone(base, zoneType, z, x, y, n1, n2, gr);
        }
        return base;
    }

    /** Rain: the road is darker and mirrors the grey sky in glossy patches, most in the wheel tracks. */
    private int wet(int c, float x, float y, float d, float hw) {
        c = mul(c, 0.72f);
        float patch = Noise.fbm(x * 0.05f + 300, y * 0.05f + 120);
        float tracks = (float) Math.exp(-sq((d + hw * 0.45f) / 9f)) + (float) Math.exp(-sq((d + hw * 0.85f) / 7f)) * 0.6f;
        float gloss = M.clamp(smooth(0.42f, 0.7f, patch) * 0.6f + tracks * 0.25f, 0f, 0.7f);
        // streaks of the mirrored sky along the view direction
        float streak = 0.75f + 0.25f * M.sin(x * 0.45f + Noise.fbm(x * 0.1f, y * 0.02f) * 8f);
        return mix(c, skyColor(), gloss * 0.42f * streak);
    }

    private int ground(float x, float y, float n1, float n2, float gr) {
        int c;
        if (th.grass) {
            c = mix(th.g1, th.g2, smooth(0.25f, 0.75f, n1));
            float tuft = smooth(0.55f, 0.8f, n2);
            c = mix(c, th.g3, tuft * 0.55f);
            // dark clover / shadowy patches
            float dark = smooth(0.42f, 0.2f, Noise.fbm(x * 0.33f + 200, y * 0.33f + 77));
            c = mix(c, mul(th.g1, 0.82f), dark * 0.5f);
            // blades: strong per pixel grain with a vertical streak bias
            float blade = (gr - 0.5f) * 0.22f + (Noise.grain(Math.round(x * 1.7f), Math.round(y * 0.6f)) - 0.5f) * 0.16f;
            c = mul(c, 1f + blade);
            if (th.stripes) {
                int band = (int) Math.floor((x * 0.8f + y * 0.35f) / 70f);
                c = mul(c, (band & 1) == 0 ? 1.05f : 0.95f);
            }
            if (th.night) {
                // fallen leaves on the haunted grass
                if (gr > 0.992f) c = mix(c, 0xFF6D4C2E, 0.7f);
            } else if (gr < 0.0025f) {
                c = mix(c, 0xFFFFF59D, 0.8f); // tiny flowers
            }
        } else {
            // bare earth / construction ground
            c = mix(th.g1, th.g2, smooth(0.2f, 0.8f, n1));
            c = mix(c, th.g3, smooth(0.55f, 0.85f, n2) * 0.6f);
            float tracks = Noise.fbm(x * 0.06f + 13, y * 0.6f + 5);
            c = mul(c, 0.94f + 0.12f * tracks);
            c = mul(c, 1f + (gr - 0.5f) * 0.16f);
            if (gr > 0.985f) c = mix(c, 0xFFE0D6C2, 0.7f);
            else if (gr < 0.012f) c = mix(c, 0xFF4A3F33, 0.6f);
        }
        return c;
    }

    /** Worn path of a hidden shortcut: trampled ground, two wheel ruts, ragged edges. */
    private int trail(int base, float x, float y, float d, float dd, float hw, float n1, float n2, float gr) {
        float a = smooth(4f, -hw * 0.5f, dd + (n1 - 0.5f) * 18f);
        if (a <= 0) return base;
        int worn = th.grass ? mix(mix(th.g1, th.rEdge, 0.35f), 0xFF6B5A43, 0.35f) : mul(th.g1, 0.86f);
        worn = mul(worn, 0.92f + gr * 0.16f + (n2 - 0.5f) * 0.12f);
        float rut = (float) Math.exp(-sq((d + hw * 0.42f) / 6f));
        worn = mul(worn, 1f - rut * 0.16f);
        // tufts survive in the middle
        if (th.grass) {
            float mid = smooth(-hw * 0.2f, -hw * 0.75f, d) * smooth(0.45f, 0.75f, n2);
            worn = mix(worn, th.g2, mid * 0.6f);
        }
        return mix(base, worn, a * 0.78f);
    }

    private int roadColor(float x, float y, float d, float n1, float n2, float gr, float hw) {
        int c;
        switch (th.roadType) {
            case Theme.ROAD_ASPHALT: {
                c = mix(th.r1, th.r2, 0.2f + 0.6f * n2);
                c = mul(c, 0.9f + gr * 0.2f);
                if (gr > 0.965f) c = mix(c, 0xFFA5A7AA, 0.45f);
                else if (gr < 0.03f) c = mix(c, 0xFF2B2C30, 0.5f);
                // rubbered racing line, darker in the wheel tracks
                float rut = (float) Math.exp(-sq((d + hw * 0.45f) / 10f));
                c = mul(c, 1f - rut * 0.1f);
                int i = t.sampleNear(x, y);
                float k = i >= 0 ? kerb[i] : 0f;
                float kw = 15f;
                if (k > 0.05f && d > -kw) {
                    // red and white kerb in the corners
                    float arc = i * t.spacing + t.main.along(i, x, y);
                    boolean red = ((int) Math.floor(arc / 16f) & 1) == 0;
                    int kc = red ? 0xFFD32F2F : 0xFFF5F5F5;
                    float u = (d + kw) / kw;
                    kc = mul(kc, 0.9f + 0.1f * (1f - Math.abs(u - 0.5f) * 2f) + gr * 0.05f);
                    c = mix(c, kc, k * smooth(0f, 0.12f, u));
                } else if (d > -9f && d < -4f) {
                    // white edge line
                    c = mix(c, th.rEdge, 0.9f * smooth(-9f, -8f, d) * smooth(-4f, -5f, d));
                }
                return c;
            }
            case Theme.ROAD_GRAVEL: {
                float n3 = Noise.fbm(x * 2.2f + 5, y * 2.2f + 9);
                c = mix(th.r1, th.r2, n3);
                c = mul(c, 0.86f + gr * 0.28f);
                if (gr > 0.93f) c = mix(c, 0xFFDAD6CE, 0.6f);
                else if (gr < 0.07f) c = mix(c, 0xFF55504A, 0.6f);
                float rut = (float) Math.exp(-sq((d + hw * 0.4f) / 6f));
                c = mul(c, 1f - rut * 0.12f);
                if (d > -5) c = mix(c, th.rEdge, smooth(-5, 0, d) * 0.6f);
                return c;
            }
            case Theme.ROAD_FARM: {
                c = mix(th.r1, th.r2, smooth(0.2f, 0.8f, n2));
                c = mul(c, 0.9f + gr * 0.2f);
                float center = hw + d;
                float strip = smooth(14, 6, center + (n1 - 0.5f) * 8);
                if (strip > 0) {
                    int grass = mix(th.g2, th.g3, n2);
                    grass = mul(grass, 0.9f + gr * 0.25f);
                    c = mix(c, grass, strip);
                }
                float rut = (float) Math.exp(-sq((d + hw * 0.55f) / 7f));
                c = mul(c, 1f - rut * 0.18f);
                if (gr > 0.97f) c = mix(c, 0xFFC9B79A, 0.6f);
                return c;
            }
            case Theme.ROAD_FELT: {
                c = mix(th.r1, th.r2, 0.35f + 0.3f * n2);
                c = mul(c, 0.96f + gr * 0.08f);
                // fine felt fibres
                c = mul(c, 0.97f + 0.06f * Noise.grain(Math.round(x * 3), Math.round(y * 3)));
                float curb = 9f;
                if (d > -curb) {
                    // white concrete border with a rounded top
                    float u = (d + curb) / curb;
                    int cc = th.rEdge;
                    float bevel = u < 0.25f ? 0.82f + u * 0.7f : (u > 0.75f ? 1.0f - (u - 0.75f) * 1.2f : 1.0f);
                    c = mul(cc, bevel * (0.95f + gr * 0.1f));
                } else if (d > -curb - 5) {
                    c = mul(c, 0.8f + 0.2f * smooth(-curb, -curb - 5, d));
                }
                return c;
            }
            case Theme.ROAD_COBBLE: {
                float row = (float) Math.floor(y / 10f);
                float off = ((int) row & 1) * 5.5f;
                float col = (float) Math.floor((x + off) / 11f);
                float u = (x + off) / 11f - col, v = y / 10f - row;
                float e = Math.min(Math.min(u, 1 - u) * 11f, Math.min(v, 1 - v) * 10f);
                float hsh = Noise.hash((int) col, (int) row);
                c = mix(th.r1, th.r2, hsh * 0.8f + n2 * 0.3f);
                c = mul(c, 0.9f + (0.5f - u) * 0.18f + (0.5f - v) * 0.22f + gr * 0.08f);
                if (e < 1.6f) {
                    int gap = th.night ? 0xFF2E3A26 : 0xFF3A3632;
                    c = mix(gap, c, smooth(0.3f, 1.6f, e));
                }
                if (d > -4) c = mix(c, th.rEdge, smooth(-4, 0, d) * 0.7f);
                return c;
            }
            case Theme.ROAD_PATH: {
                float S = 30f;
                float cx = (float) Math.floor(x / S), cy = (float) Math.floor(y / S);
                float u = x / S - cx, v = y / S - cy;
                float e = Math.min(Math.min(u, 1 - u), Math.min(v, 1 - v)) * S;
                float hsh = Noise.hash((int) cx + 100, (int) cy + 50);
                c = mix(th.r1, th.r2, hsh);
                c = mul(c, 0.92f + gr * 0.12f + (n2 - 0.5f) * 0.1f);
                if (e < 1.8f) c = mix(mix(0xFF6E6A5E, th.g1, 0.5f), c, smooth(0.4f, 1.8f, e));
                else if (e < 3.5f) c = mul(c, 0.93f + 0.07f * smooth(1.8f, 3.5f, e));
                if (d > -3) c = mix(c, th.rEdge, smooth(-3, 0, d) * 0.8f);
                return c;
            }
            default: { // dirt
                c = mix(th.r1, th.r2, smooth(0.2f, 0.85f, n2));
                c = mul(c, 0.88f + gr * 0.22f + (n1 - 0.5f) * 0.12f);
                float rut = (float) Math.exp(-sq((d + hw * 0.42f) / 7f));
                c = mul(c, 1f - rut * 0.15f);
                // drier crown in the middle
                float crown = smooth(-hw * 0.2f, -hw * 0.8f, d);
                c = mix(c, mul(th.r2, 1.06f), crown * 0.25f);
                if (gr > 0.975f) c = mix(c, 0xFFCDBA98, 0.7f);
                else if (gr < 0.02f) c = mix(c, 0xFF5A4630, 0.6f);
                if (d > -6) c = mix(c, th.rEdge, smooth(-6, 0, d) * 0.45f);
                return c;
            }
        }
    }

    private static float sq(float v) {
        return v * v;
    }

    private int zone(int base, int type, float z, float x, float y, float n1, float n2, float gr) {
        switch (type) {
            case Track.WATER: {
                // shallow water: the bed stays visible, darkened and tinted
                if (z < 0) return mul(base, 1f - 0.3f * smooth(-14f, 0, z)); // wet margin
                float depth = smooth(0, 50f, z);
                int bed = mul(base, 0.72f - 0.16f * depth);
                int c = mix(bed, th.shallow, 0.2f + 0.35f * depth);
                c = mul(c, 0.95f + 0.1f * n1);
                float wave = topDown ? 0f : Noise.fbm(x * 0.9f + 3, y * 0.9f + 17);
                c = mix(c, th.night ? 0xFF7E98A0 : 0xFFE4F2F6, smooth(0.6f, 0.78f, wave) * 0.22f);
                c = mix(c, mul(th.shallow, 1.25f), smooth(0.55f, 0.75f, n2) * 0.12f);
                // caustics: a bright web of focused light on the bed
                float cn = Math.abs(Noise.fbm(x * 0.28f + 51, y * 0.34f + 7) - 0.5f) + Math.abs(Noise.fbm(x * 0.41f + 3, y * 0.37f + 90) - 0.5f) * 0.7f;
                float web = smooth(0.08f, 0.0f, cn) * (1f - 0.6f * depth);
                if (!th.night) c = mix(c, 0xFFF4FFF0, web * 0.35f);
                // foam along the shore
                float fn = Noise.fbm(x * 0.9f + 11, y * 0.9f + 33);
                float foam = smooth(7f, 1f, z) * smooth(0.48f, 0.62f, fn);
                c = mix(c, 0xFFF6FAFA, foam * 0.55f);
                if (!topDown) c = mix(c, skyColor(), 0.1f + 0.12f * depth);
                if (rfN > 0 && !topDown) c = reflect(c, x, y, 0.5f + 0.5f * depth);
                return c;
            }
            case Track.DEEP: {
                if (z < 0) {
                    float s = smooth(-14f, 0, z);
                    int shore = mix(th.shore, mul(th.shore, 0.75f), n2);
                    return mix(base, shore, s * 0.9f);
                }
                float depth = smooth(0, 110f, z);
                int c = mix(th.shallow, th.deep, depth);
                c = mul(c, 0.94f + 0.12f * n1);
                if (!topDown) {
                    float ripple = Noise.fbm(x * 0.45f + 71, y * 1.4f + 3);
                    c = mix(c, th.night ? 0xFF5E7A80 : 0xFFCFE9F2, smooth(0.6f, 0.72f, ripple) * 0.3f);
                    c = mix(c, skyColor(), 0.08f + 0.14f * depth);
                }
                if (rfN > 0 && !topDown) c = reflect(c, x, y, 1f);
                if (z < 3f) c = mix(c, mul(th.shore, 0.6f), 0.6f * smooth(3f, 0, z) + 0.2f);
                else if (z < 12f) {
                    // foam along the shore
                    float fn = Noise.fbm(x * 0.8f + 11, y * 0.8f + 33);
                    c = mix(c, 0xFFF6FAFA, 0.08f + smooth(12f, 4f, z) * smooth(0.45f, 0.6f, fn) * 0.6f);
                }
                return c;
            }
            case Track.MUD: {
                float a = smooth(-4f, 10f, z);
                if (a <= 0) return base;
                int c = mix(th.mud1, th.mud2, smooth(0.3f, 0.7f, n2));
                c = mul(c, 0.9f + gr * 0.2f);
                float wet = Noise.fbm(x * 0.8f + 5, y * 0.8f + 41);
                if (wet > 0.6f) c = mix(c, 0xFF8C7A6A, smooth(0.6f, 0.7f, wet) * 0.5f);
                float tracks = (float) Math.exp(-sq(((x * 0.7f + y * 0.7f) % 26f) - 13f) / 6f);
                c = mul(c, 1f - tracks * 0.1f * smooth(8f, 30f, z));
                return mix(base, c, a);
            }
            case Track.SAND: {
                float a = smooth(-5f, 8f, z);
                if (a <= 0) return base;
                int c = mix(th.sand1, th.sand2, n2);
                float rip = M.sin(x * 0.35f + y * 0.18f + n1 * 9f);
                c = mul(c, 0.96f + rip * 0.04f + (gr - 0.5f) * 0.1f);
                return mix(base, c, a);
            }
            case Track.ICE: {
                float a = smooth(-3f, 6f, z);
                if (a <= 0) return base;
                int c = mix(th.ice1, th.ice2, smooth(0.3f, 0.8f, n2));
                if (th.night) {
                    // glowing slime with bubbles
                    c = mul(c, 0.75f + 0.25f * n1);
                    if (gr > 0.985f) c = mix(c, 0xFFE6FFD0, 0.8f);
                } else {
                    float crack = Math.abs(Noise.fbm(x * 0.9f + 9, y * 0.9f + 2) - 0.5f);
                    if (crack < 0.012f) c = mix(c, 0xFFFFFFFF, 0.6f);
                    c = mul(c, 0.97f + gr * 0.06f);
                }
                return mix(base, c, a);
            }
            case Track.GRAVEL: {
                // deep loose gravel: coarse grey-brown stones in a raised bed
                float a = smooth(-4f, 7f, z);
                if (a <= 0) return base;
                float sx = x * 0.42f, sy = y * 0.42f;
                int cx = (int) Math.floor(sx), cy = (int) Math.floor(sy);
                float h = Noise.hash(cx + 911, cy + 377);
                float u = sx - cx - 0.5f, v = sy - cy - 0.5f;
                float stone = 1f - smooth(0.18f, 0.32f, u * u + v * v);
                int c = mix(0xFF8F8A80, 0xFFB5AEA2, h);
                if (h > 0.82f) c = mix(c, 0xFF7A6A58, 0.6f);
                c = mul(c, 0.72f + 0.34f * stone + (0.25f - u * 0.5f - v * 0.6f) * 0.2f * stone);
                c = mul(c, 0.94f + 0.12f * n2);
                // tracks dug in by the wheels
                float dig = smooth(0.55f, 0.75f, Noise.fbm(x * 0.03f + 4, y * 0.12f + 9));
                c = mul(c, 1f - dig * 0.14f);
                return mix(base, c, a);
            }
            case Track.OIL: {
                float a = smooth(-2f, 8f, z);
                int c = mix(0xFF1A1A22, 0xFF2E2A3A, n2);
                float sheen = Noise.fbm(x * 0.4f, y * 0.4f);
                c = mix(c, sheen > 0.5f ? 0xFF6A4C93 : 0xFF2E7D7A, Math.abs(sheen - 0.5f) * 0.6f);
                return mix(base, c, a * 0.9f);
            }
            default:
                return base;
        }
    }

    // ------------------------------------------------------------------ decals (view space, ground transform applied)

    /** Ground decorations, start line and grid. g is in ground coordinates (y not yet scaled). */
    public void decals(Gfx g, float l, float top, float r, float b) {
        for (int i = 0; i < t.def.decor.size(); i++) {
            TrackDef.Decor d = t.def.decor.get(i);
            float ext = Math.max(d.w, d.h) + 20;
            if (d.x + ext < l || d.x - ext > r || d.y + ext < top || d.y - ext > b) continue;
            decor(g, d);
        }
        tireMarks(g, l, top, r, b);
        startLine(g);
    }

    // ------------------------------------------------------------------ tyre marks

    /** Tyre mark strokes: point count, then x, y pairs; with bounding boxes for culling. */
    private float[][] marks;
    private float[] markBox;

    private void buildMarks() {
        java.util.Random r = new java.util.Random(t.def.name.hashCode());
        java.util.ArrayList<float[]> out = new java.util.ArrayList<float[]>();
        int n = t.n;
        int strokes = Math.round(t.length / 38f);
        for (int k = 0; k < strokes; k++) {
            int i0 = r.nextInt(n);
            float hw = t.hwAt(i0);
            // more marks in the corners, where cars slide
            float c = Math.abs(t.curv[i0]) * 90f;
            if (r.nextFloat() > 0.35f + c) continue;
            if (t.zMain[i0] > 0.5f || t.tunnelAt(i0) >= 0) continue;
            int len = 6 + r.nextInt(18);
            float lat0 = (r.nextFloat() * 2 - 1) * hw * 0.62f, lat1 = (r.nextFloat() * 2 - 1) * hw * 0.62f;
            // drift outwards in the curve
            float bow = -M.sign(t.curv[i0]) * Math.min(hw * 0.5f, c * hw * 1.6f) * r.nextFloat();
            float track = 17f + r.nextFloat() * 5f;
            for (int wheel = -1; wheel <= 1; wheel += 2) {
                float[] pts = new float[len * 2];
                for (int q = 0; q < len; q++) {
                    int i = t.wrap(i0 + q);
                    float u = q / (float) (len - 1);
                    float lat = lat0 + (lat1 - lat0) * u * u * (3 - 2 * u) + bow * M.sin(u * M.PI) + wheel * track * 0.5f;
                    lat = M.clamp(lat, -hw + 6, hw - 6);
                    pts[q * 2] = t.offX(i, lat);
                    pts[q * 2 + 1] = t.offY(i, lat);
                }
                out.add(pts);
            }
        }
        marks = out.toArray(new float[0][]);
        markBox = new float[marks.length * 4];
        for (int m = 0; m < marks.length; m++) {
            float x0 = 1e9f, y0 = 1e9f, x1 = -1e9f, y1 = -1e9f;
            float[] p = marks[m];
            for (int q = 0; q < p.length; q += 2) {
                x0 = Math.min(x0, p[q]);
                x1 = Math.max(x1, p[q]);
                y0 = Math.min(y0, p[q + 1]);
                y1 = Math.max(y1, p[q + 1]);
            }
            markBox[m * 4] = x0;
            markBox[m * 4 + 1] = y0;
            markBox[m * 4 + 2] = x1;
            markBox[m * 4 + 3] = y1;
        }
    }

    private void tireMarks(Gfx g, float l, float top, float r, float b) {
        if (marks == null) buildMarks();
        int a = (th.skidRoad >>> 24) & 255;
        int col = (th.skidRoad & 0xFFFFFF) | ((a * 3 / 5) << 24);
        g.setColor(col);
        for (int m = 0; m < marks.length; m++) {
            if (markBox[m * 4 + 2] < l || markBox[m * 4] > r || markBox[m * 4 + 3] < top || markBox[m * 4 + 1] > b) continue;
            g.setStrokeWidth(2.6f + (m % 3) * 0.9f);
            g.strokePoly(marks[m], marks[m].length / 2, false);
        }
    }

    private void startLine(Gfx g) {
        int i = 0;
        float tx = t.tx[i], ty = t.ty[i], nx = -ty, ny = tx;
        float w = t.hwAt(0), cell = 9f;
        int cells = Math.round(2 * w / cell);
        float cw = 2 * w / cells;
        for (int row = 0; row < 2; row++) {
            for (int c = 0; c < cells; c++) {
                g.setColor(((c + row) & 1) == 0 ? 0xF0FFFFFF : 0xF0202020);
                float a0 = -w + c * cw, a1 = a0 + cw;
                float s0 = (row - 1) * cell, s1 = s0 + cell;
                P[0] = t.px[i] + nx * a0 + tx * s0;
                P[1] = t.py[i] + ny * a0 + ty * s0;
                P[2] = t.px[i] + nx * a1 + tx * s0;
                P[3] = t.py[i] + ny * a1 + ty * s0;
                P[4] = t.px[i] + nx * a1 + tx * s1;
                P[5] = t.py[i] + ny * a1 + ty * s1;
                P[6] = t.px[i] + nx * a0 + tx * s1;
                P[7] = t.py[i] + ny * a0 + ty * s1;
                g.fillPoly(P, 4);
            }
        }
        // grid boxes
        float[] slot = new float[3];
        g.setStrokeWidth(2f);
        g.setColor(0xB0FFFFFF);
        for (int s = 0; s < 4; s++) {
            t.gridSlot(s, slot);
            float ca = M.cos(slot[2]), sa = M.sin(slot[2]);
            float fx = slot[0] + ca * 30, fy = slot[1] + sa * 30;
            g.line(fx - sa * 16, fy + ca * 16, fx + sa * 16, fy - ca * 16);
            g.line(fx - sa * 16, fy + ca * 16, fx - sa * 16 - ca * 12, fy + ca * 16 - sa * 12);
            g.line(fx + sa * 16, fy - ca * 16, fx + sa * 16 - ca * 12, fy - ca * 16 - sa * 12);
        }
    }

    private void decor(Gfx g, TrackDef.Decor d) {
        g.save();
        g.translate(d.x, d.y);
        if (d.angle != 0) g.rotate(d.angle);
        float w = d.w, h = d.h;
        int seed = Math.round(d.x * 7 + d.y * 13);
        switch (d.type) {
            case TrackDef.DECOR_FLOWERBED: {
                g.radialGradient(0, 0, Math.max(w, h), 0xFF5D4632, 0xFF4A3726);
                g.save();
                g.scale(1, h / w);
                g.fillCircle(0, 0, w);
                g.restore();
                int[] cols = {0xFFE91E63, 0xFFFFEB3B, 0xFFFF7043, 0xFFBA68C8, 0xFFFFFFFF, 0xFF42A5F5};
                int count = (int) (w * h / 60);
                for (int i = 0; i < count; i++) {
                    float a = Noise.hash(seed + i, 1) * M.TAU, rr = M.sqrt(Noise.hash(seed, i + 3)) * 0.9f;
                    float fx = M.cos(a) * w * rr, fy = M.sin(a) * h * rr;
                    g.setColor(0xFF3F7A2A);
                    g.fillCircle(fx, fy, 3.2f);
                    g.setColor(cols[(seed + i) % cols.length]);
                    g.fillCircle(fx + 0.5f, fy - 0.8f, 2.1f);
                }
                break;
            }
            case TrackDef.DECOR_LILY: {
                int count = Math.max(3, (int) (w * h / 300));
                for (int i = 0; i < count; i++) {
                    float a = Noise.hash(seed + i, 5) * M.TAU, rr = M.sqrt(Noise.hash(seed, i + 9));
                    float fx = M.cos(a) * w * rr, fy = M.sin(a) * h * rr;
                    float s = 6 + Noise.hash(i, seed) * 6;
                    g.setColor(0xFF3E7D2A);
                    g.fillCircle(fx, fy, s);
                    g.setColor(0xFF5E9C3A);
                    g.fillCircle(fx - s * 0.2f, fy - s * 0.2f, s * 0.7f);
                    g.setColor(0xFF2E5E20);
                    g.setStrokeWidth(1.2f);
                    g.line(fx, fy, fx + M.cos(a * 3) * s, fy + M.sin(a * 3) * s);
                    if (i % 3 == 0) {
                        g.setColor(0xFFF8BBD0);
                        g.fillCircle(fx + 2, fy - 1, 2.8f);
                        g.setColor(0xFFFFF59D);
                        g.fillCircle(fx + 2, fy - 1, 1.1f);
                    }
                }
                break;
            }
            case TrackDef.DECOR_PATCH: {
                g.radialGradient(0, 0, Math.max(w, h), d.color != 0 ? d.color : 0x553E2E1E, 0x003E2E1E);
                g.save();
                g.scale(1, h / w);
                g.fillCircle(0, 0, w);
                g.restore();
                break;
            }
            case TrackDef.DECOR_PLANKS: {
                int n = Math.max(2, (int) (h / 9));
                for (int i = 0; i < n; i++) {
                    float y0 = -h + i * 2 * h / n;
                    int c = M.mix(0xFFA07A4C, 0xFF8A6A40, Noise.hash(seed, i));
                    g.setColor(0x55000000);
                    g.fillRect(-w + 1.5f, y0 + 1.5f, w + 1.5f, y0 + 2 * h / n + 0.5f);
                    g.setColor(c);
                    g.fillRect(-w, y0, w, y0 + 2 * h / n - 1.2f);
                    g.setColor(0x33000000);
                    g.fillCircle(-w + 4, y0 + h / n, 1);
                    g.fillCircle(w - 4, y0 + h / n, 1);
                }
                break;
            }
            case TrackDef.DECOR_HOLE: {
                g.setColor(0xFF7CC66C);
                g.fillCircle(0, 0, w + 6);
                g.setColor(0xFFEDEDE6);
                g.fillCircle(0, 0, w + 1.5f);
                g.radialGradient(-2, -2, w, 0xFF050505, 0xFF2A2A2A);
                g.fillCircle(0, 0, w);
                break;
            }
            case TrackDef.DECOR_PATIO: {
                g.setColor(0xFF8E8678);
                g.fillRect(-w - 2, -h - 2, w + 2, h + 2);
                float S = 24;
                for (float yy = -h; yy < h - 1; yy += S) {
                    for (float xx = -w; xx < w - 1; xx += S) {
                        int c = M.mix(0xFFC9BFAE, 0xFFB3A994, Noise.hash(Math.round(xx) + seed, Math.round(yy)));
                        g.setColor(c);
                        g.fillRect(xx + 1, yy + 1, Math.min(w, xx + S) - 1, Math.min(h, yy + S) - 1);
                    }
                }
                break;
            }
            case TrackDef.DECOR_FIELD:
            case TrackDef.DECOR_CROPS:
                break; // shaded per pixel in field()
            case TrackDef.DECOR_LEAVES: {
                int count = (int) (w * h / 40);
                int[] cols = {0xFF8D5524, 0xFFB5651D, 0xFF6D4C2E, 0xFFA1887F, 0xFFC0A060};
                for (int i = 0; i < count; i++) {
                    float a = Noise.hash(seed + i, 7) * M.TAU, rr = M.sqrt(Noise.hash(seed, i + 2));
                    float fx = M.cos(a) * w * rr, fy = M.sin(a) * h * rr;
                    g.setColor(M.withAlpha(cols[i % cols.length], 200));
                    g.fillOval(fx, fy, 3.2f, 1.8f);
                }
                break;
            }
            case TrackDef.DECOR_GRAVEMOUND: {
                g.radialGradient(-w * 0.3f, -h * 0.3f, Math.max(w, h) * 1.2f, 0xFF4E4234, 0xFF2E261E);
                g.fillRoundRect(-w, -h, w, h, Math.min(w, h) * 0.8f);
                g.setColor(0x3352703A);
                g.fillOval(w * 0.2f, h * 0.2f, w * 0.4f, h * 0.3f);
                break;
            }
            case TrackDef.DECOR_STONES: {
                int count = Math.max(4, (int) (w * h / 120));
                for (int i = 0; i < count; i++) {
                    float a = Noise.hash(seed + i, 3) * M.TAU, rr = M.sqrt(Noise.hash(seed, i + 4));
                    float fx = M.cos(a) * w * rr, fy = M.sin(a) * h * rr;
                    float s = 2.5f + Noise.hash(i, seed + 1) * 3.5f;
                    g.setColor(0x44000000);
                    g.fillOval(fx + 1.2f, fy + 1.2f, s, s * 0.8f);
                    g.setColor(M.mix(0xFF9E9A90, 0xFF77736A, Noise.hash(i + 5, seed)));
                    g.fillOval(fx, fy, s, s * 0.8f);
                }
                break;
            }
            case TrackDef.DECOR_SANDBOX: {
                g.setColor(0xFF9C6B3C);
                g.fillRect(-w - 8, -h - 8, w + 8, h + 8);
                g.setColor(0xFFB98A55);
                g.fillRect(-w - 8, -h - 8, w + 8, -h - 4);
                g.setColor(0xFFE5D2A2);
                g.fillRect(-w, -h, w, h);
                // toys: bucket and spade
                g.setColor(0xFFE53935);
                g.fillCircle(w * 0.5f, -h * 0.4f, 7);
                g.setColor(0xFF1E88E5);
                g.setStrokeWidth(3f);
                g.line(-w * 0.4f, h * 0.3f, -w * 0.1f, h * 0.5f);
                break;
            }
            case TrackDef.DECOR_TARMAC: {
                g.setColor(0xFF4A4A4C);
                g.fillRoundRect(-w, -h, w, h, 6);
                g.setColor(0x33FFFFFF);
                g.setStrokeWidth(2f);
                g.line(-w * 0.6f, -h * 0.2f, w * 0.4f, h * 0.1f);
                break;
            }
            case TrackDef.DECOR_MUDTRACKS: {
                g.setColor(0x553E2C1E);
                g.setStrokeWidth(5f);
                for (int k = -1; k <= 1; k += 2) g.line(-w, k * h * 0.4f, w, k * h * 0.4f + h * 0.2f);
                break;
            }
            case TrackDef.DECOR_GOLFLANE: {
                int felt = d.color != 0 ? d.color : 0xFF2E9E46;
                g.setColor(0x55000000);
                g.fillRoundRect(-w - 1, -h + 2, w + 3, h + 4, 6);
                g.setColor(0xFFEDEDE6);
                g.fillRoundRect(-w - 6, -h - 6, w + 6, h + 6, 8);
                g.setColor(felt);
                g.fillRoundRect(-w, -h, w, h, 4);
                g.setColor(0xFFFFFFFF);
                g.fillCircle(-w + 12, 0, 3);
                g.setColor(0xFF111111);
                g.fillCircle(w - 14, 0, 5);
                break;
            }
            case TrackDef.DECOR_HOSE: {
                g.setColor(0x44000000);
                g.setStrokeWidth(5f);
                float px0 = -w, py0 = 0;
                for (int k = 1; k <= 16; k++) {
                    float f = k / 16f;
                    float xx = -w + 2 * w * f, yy = M.sin(f * 7 + seed) * h;
                    g.line(px0 + 1.5f, py0 + 1.5f, xx + 1.5f, yy + 1.5f);
                    px0 = xx;
                    py0 = yy;
                }
                g.setColor(0xFF2E7D32);
                g.setStrokeWidth(3.5f);
                px0 = -w;
                py0 = 0;
                for (int k = 1; k <= 16; k++) {
                    float f = k / 16f;
                    float xx = -w + 2 * w * f, yy = M.sin(f * 7 + seed) * h;
                    g.line(px0, py0, xx, yy);
                    px0 = xx;
                    py0 = yy;
                }
                break;
            }
            case TrackDef.DECOR_GRAVEL: {
                g.setColor(0xFFA9A59B);
                g.save();
                g.scale(1, h / w);
                g.fillCircle(0, 0, w);
                g.restore();
                int count = (int) (w * h / 25);
                for (int i = 0; i < count; i++) {
                    float a = Noise.hash(seed + i, 11) * M.TAU, rr = M.sqrt(Noise.hash(seed, i + 12));
                    g.setColor(M.mix(0xFFCFCAC0, 0xFF6F6B64, Noise.hash(i, seed + 2)));
                    g.fillCircle(M.cos(a) * w * rr, M.sin(a) * h * rr, 1.3f);
                }
                break;
            }
            case TrackDef.DECOR_FOUNTAIN: {
                g.setColor(0x55000000);
                g.fillCircle(3, 3, w + 6);
                g.setColor(0xFFBDB7AA);
                g.fillCircle(0, 0, w + 6);
                g.radialGradient(-w * 0.3f, -w * 0.3f, w, 0xFF8FD8F5, 0xFF2B8CC4);
                g.fillCircle(0, 0, w);
                g.setColor(0xFFBDB7AA);
                g.fillCircle(0, 0, w * 0.2f);
                g.setColor(0x88FFFFFF);
                g.setStrokeWidth(1.4f);
                g.strokeCircle(0, 0, w * 0.45f);
                g.strokeCircle(0, 0, w * 0.7f);
                break;
            }
            case TrackDef.DECOR_JETTY: {
                g.setColor(0x55000000);
                g.fillRect(-w + 3, -h + 4, w + 3, h + 4);
                int n = Math.max(2, (int) (w / 7));
                for (int i = 0; i < n; i++) {
                    float x0 = -w + i * 2 * w / n;
                    g.setColor(M.mix(0xFFA98457, 0xFF8C6A42, Noise.hash(seed, i)));
                    g.fillRect(x0, -h, x0 + 2 * w / n - 1.2f, h);
                }
                g.setColor(0xFF5D4632);
                g.fillCircle(-w + 2, -h, 2.5f);
                g.fillCircle(w - 2, -h, 2.5f);
                g.fillCircle(-w + 2, h, 2.5f);
                g.fillCircle(w - 2, h, 2.5f);
                break;
            }
            default:
                break;
        }
        g.restore();
    }
}
