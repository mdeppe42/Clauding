package de.rccars.flitzer.core;

import de.rccars.flitzer.core.gl.Gl;
import de.rccars.flitzer.core.gl.GlGfx;
import de.rccars.flitzer.core.gl.GlMesh;
import de.rccars.flitzer.core.gl.GlProgram;
import de.rccars.flitzer.core.gl.Mat4;

/**
 * Light and camera of one frame of the 3D world, the shaders that use them and the sun's shadow
 * map. Every lit shader shares the same lighting code: a sky and a ground ambient, the sun (with
 * the shadow map), up to eight point or spot lights and a light haze with distance.
 */
public final class Scene3 {
    public static final int MAXL = 8;

    /** Lighting code for fragment shaders (needs vWorld in highp). */
    static final String LIGHT =
            "uniform vec3 uLight;\n"
                    + "uniform vec3 uSun;\n"
                    + "uniform vec3 uSky, uBounce;\n"
                    + "uniform highp vec3 uEye;\n"
                    + "uniform vec4 uFog;\n"
                    + "uniform vec2 uFogRange;\n"
                    + "uniform highp mat4 uLightVP;\n"
                    + "uniform highp sampler2DShadow uShadow;\n"
                    + "uniform vec3 uShadowP;\n"
                    + "uniform int uNL;\n"
                    + "uniform highp vec4 uLP[8];\n"
                    + "uniform vec4 uLC[8];\n"
                    + "uniform vec4 uLD[8];\n"
                    + "float sunShadow(highp vec3 wp, vec3 n) {\n"
                    + "  if (uShadowP.y < 0.5) return 1.0;\n"
                    + "  highp vec4 lp = uLightVP * vec4(wp + n * 0.9, 1.0);\n"
                    + "  highp vec3 c = lp.xyz * 0.5 + 0.5;\n"
                    + "  if (c.x <= 0.0 || c.x >= 1.0 || c.y <= 0.0 || c.y >= 1.0 || c.z >= 1.0) return 1.0;\n"
                    + "  highp float t = uShadowP.x;\n"
                    + "  float s;\n"
                    + "  if (uShadowP.y > 1.5) {\n"
                    + "    s = texture(uShadow, vec3(c.xy + vec2(-0.7, -0.3) * t, c.z));\n"
                    + "    s += texture(uShadow, vec3(c.xy + vec2(0.3, -0.7) * t, c.z));\n"
                    + "    s += texture(uShadow, vec3(c.xy + vec2(0.7, 0.3) * t, c.z));\n"
                    + "    s += texture(uShadow, vec3(c.xy + vec2(-0.3, 0.7) * t, c.z));\n"
                    + "    s *= 0.25;\n"
                    + "  } else {\n"
                    + "    s = texture(uShadow, c);\n"
                    + "  }\n"
                    + "  return mix(1.0, s, uShadowP.z);\n"
                    + "}\n"
                    + "vec3 pointLights(vec3 alb, vec3 n, highp vec3 wp) {\n"
                    + "  vec3 c = vec3(0.0);\n"
                    + "  for (int i = 0; i < 8; i++) {\n"
                    + "    if (i >= uNL) break;\n"
                    + "    highp vec3 d = uLP[i].xyz - wp;\n"
                    + "    highp float dl = length(d);\n"
                    + "    float att = clamp(1.0 - dl / uLP[i].w, 0.0, 1.0);\n"
                    + "    if (att <= 0.0) continue;\n"
                    + "    att *= att;\n"
                    + "    vec3 L = vec3(d / max(dl, 0.001));\n"
                    + "    float cone = 1.0;\n"
                    + "    if (uLD[i].w > -1.5) cone = smoothstep(uLD[i].w, uLD[i].w + 0.2, dot(-L, uLD[i].xyz));\n"
                    + "    c += alb * uLC[i].rgb * (att * cone * (0.3 + 0.7 * max(dot(n, L), 0.0)));\n"
                    + "  }\n"
                    + "  return c;\n"
                    + "}\n"
                    + "vec3 lit(vec3 alb, vec3 n, highp vec3 wp, float ao, float gloss, float sv, float wrapL) {\n"
                    + "  float nl = dot(n, uLight);\n"
                    + "  float diff = max((nl + wrapL) / (1.0 + wrapL), 0.0) * sv;\n"
                    + "  vec3 amb = mix(uBounce, uSky, 0.5 + 0.5 * n.z) * ao;\n"
                    + "  vec3 c = alb * (amb + uSun * diff) + pointLights(alb, n, wp);\n"
                    + "  if (gloss > 0.0 && nl > 0.0) {\n"
                    + "    vec3 V = vec3(normalize(uEye - wp));\n"
                    + "    vec3 H = normalize(uLight + V);\n"
                    + "    c += uSun * (pow(max(dot(n, H), 0.0), 6.0 + gloss * 90.0) * gloss * sv);\n"
                    + "  }\n"
                    + "  return c;\n"
                    + "}\n"
                    + "vec3 haze(vec3 c, highp vec3 wp) {\n"
                    + "  float f = clamp((length(uEye - wp) - uFogRange.x) * uFogRange.y, 0.0, 1.0) * uFog.a;\n"
                    + "  return mix(c, uFog.rgb, f);\n"
                    + "}\n";

    static final String MESH_VS =
            "layout(location=0) in vec3 aPos;\n"
                    + "layout(location=1) in vec3 aNrm;\n"
                    + "layout(location=2) in vec4 aCol;\n"
                    + "layout(location=3) in vec4 aMat;\n"
                    + "uniform mat4 uVP, uModel;\n"
                    + "uniform vec4 uWind;\n"
                    + "out highp vec3 vWorld; out vec3 vN; out vec4 vCol; out vec4 vMat;\n"
                    + "void main() {\n"
                    + "  vec4 wp = uModel * vec4(aPos, 1.0);\n"
                    + "  if (aMat.z > 0.0) {\n"
                    + "    float ph = dot(wp.xy, vec2(0.031, 0.027));\n"
                    + "    float s = sin(uWind.z * 1.7 + ph) * 0.65 + sin(uWind.z * 2.9 + ph * 1.7) * 0.35;\n"
                    + "    wp.xy += uWind.xy * (aMat.z * max(aPos.z, 0.0) * (0.6 + 0.4 * s));\n"
                    + "  }\n"
                    + "  vWorld = wp.xyz;\n"
                    + "  vN = mat3(uModel) * aNrm;\n"
                    + "  vCol = aCol; vMat = aMat;\n"
                    + "  gl_Position = uVP * wp;\n"
                    + "}\n";

    static final String MESH_FS =
            "precision highp float;\n"
                    + LIGHT
                    + "uniform float uAlpha;\n"
                    + "in highp vec3 vWorld; in vec3 vN; in vec4 vCol; in vec4 vMat;\n"
                    + "out vec4 o;\n"
                    + "void main() {\n"
                    + "  int kind = int(vMat.x * 255.0 + 0.5);\n"
                    + "  vec3 alb = vCol.rgb;\n"
                    + "  if (kind == 3) { o = vec4(alb * uAlpha, uAlpha); return; }\n"
                    + "  vec3 n = normalize(vN);\n"
                    + "  if (!gl_FrontFacing) n = -n;\n"
                    + "  float sv = sunShadow(vWorld, n);\n"
                    + "  vec3 c = lit(alb, n, vWorld, vCol.a, vMat.y, sv, kind == 2 ? 0.6 : 0.0);\n"
                    + "  if (kind == 5) c = c * 0.55 + alb * 0.7;\n"
                    + "  if (kind == 4) {\n"
                    + "    vec3 V = vec3(normalize(uEye - vWorld));\n"
                    + "    vec3 R = reflect(-V, n);\n"
                    + "    c = mix(c, mix(uBounce * 1.6, uSky * 1.7, clamp(R.z * 0.5 + 0.5, 0.0, 1.0)) * alb, 0.35);\n"
                    + "  }\n"
                    + "  o = vec4(haze(c, vWorld) * uAlpha, uAlpha);\n"
                    + "}\n";

    static final String DEPTH_VS =
            "layout(location=0) in vec3 aPos;\n"
                    + "layout(location=3) in vec4 aMat;\n"
                    + "uniform mat4 uVP, uModel;\n"
                    + "uniform vec4 uWind;\n"
                    + "void main() {\n"
                    + "  vec4 wp = uModel * vec4(aPos, 1.0);\n"
                    + "  if (aMat.z > 0.0) {\n"
                    + "    float ph = dot(wp.xy, vec2(0.031, 0.027));\n"
                    + "    float s = sin(uWind.z * 1.7 + ph) * 0.65 + sin(uWind.z * 2.9 + ph * 1.7) * 0.35;\n"
                    + "    wp.xy += uWind.xy * (aMat.z * max(aPos.z, 0.0) * (0.6 + 0.4 * s));\n"
                    + "  }\n"
                    + "  gl_Position = uVP * wp;\n"
                    + "}\n";

    static final String DEPTH_FS = "void main() {\n}\n";

    // ------------------------------------------------------------------ frame state

    public final float[] view = new float[16], proj = new float[16], vp = new float[16], lightVP = new float[16];
    public float eyeX, eyeY, eyeZ;
    /** Toward the sun, its color (times its strength), the ambient from the sky and from the ground. */
    public float lx, ly, lz;
    public final float[] sun = new float[3], sky = new float[3], bounce = new float[3], fog = new float[4];
    public float fogStart, fogScale, shadowStrength = 1f;
    public float windX, windY, time;
    /** 0: no shadows, 1: one sample, 2: four samples. */
    public int shadowMode = 2;
    public int shadowSize = 2048;

    // lights: position + reach, color * strength, direction + cone (w = -2: all round)
    public int nl;
    public final float[] lp = new float[MAXL * 4], lc = new float[MAXL * 4], ld = new float[MAXL * 4];

    public void clearLights() {
        nl = 0;
    }

    /** Adds a light at (x, y, z) reaching r units; a spot when (dx, dy, dz) is set, cone = cos of its half angle. */
    public void addLight(float x, float y, float z, float r, float cr, float cg, float cb, float dx, float dy, float dz, float cone) {
        if (nl >= MAXL) return;
        int o = nl * 4;
        lp[o] = x;
        lp[o + 1] = y;
        lp[o + 2] = z;
        lp[o + 3] = r;
        lc[o] = cr;
        lc[o + 1] = cg;
        lc[o + 2] = cb;
        float l = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (l > 1e-4f) {
            ld[o] = dx / l;
            ld[o + 1] = dy / l;
            ld[o + 2] = dz / l;
            ld[o + 3] = cone;
        } else {
            ld[o] = ld[o + 1] = ld[o + 2] = 0;
            ld[o + 3] = -2f;
        }
        nl++;
    }

    // ------------------------------------------------------------------ programs

    private GlProgram meshProg, depthProg;
    private int progGen = -1;
    private GlGfx owner;

    /** Makes sure the shared programs exist in the current context. */
    public void programs(GlGfx g) {
        if (owner != g || progGen != g.generation) {
            owner = g;
            progGen = g.generation;
            meshProg = GlProgram.build(g.gl, "mesh3", MESH_VS, MESH_FS);
            depthProg = GlProgram.build(g.gl, "depth3", DEPTH_VS, DEPTH_FS);
            shadowGen = -1;
        }
    }

    /** Frees the programs and the shadow map (drawing again makes them anew). */
    public void release(GlGfx g) {
        Gl gl = g.gl;
        if (owner == g && progGen == g.generation) {
            if (meshProg != null) meshProg.delete();
            if (depthProg != null) depthProg.delete();
        }
        if (shadowGen == g.generation) {
            if (shadowTex != 0) gl.deleteTexture(shadowTex);
            if (shadowFbo != 0) gl.deleteFramebuffer(shadowFbo);
        }
        meshProg = depthProg = null;
        owner = null;
        progGen = -1;
        shadowGen = -1;
        shadowTex = shadowFbo = 0;
    }

    public GlProgram meshProgram() {
        return meshProg;
    }

    public GlProgram depthProgram() {
        return depthProg;
    }

    /** Sets the shared lighting uniforms of a program that includes {@link #LIGHT} (it must be in use). */
    public void applyLight(Gl gl, GlProgram p) {
        gl.uniform3f(p.loc("uLight"), lx, ly, lz);
        gl.uniform3f(p.loc("uSun"), sun[0], sun[1], sun[2]);
        gl.uniform3f(p.loc("uSky"), sky[0], sky[1], sky[2]);
        gl.uniform3f(p.loc("uBounce"), bounce[0], bounce[1], bounce[2]);
        gl.uniform3f(p.loc("uEye"), eyeX, eyeY, eyeZ);
        gl.uniform4f(p.loc("uFog"), fog[0], fog[1], fog[2], fog[3]);
        gl.uniform2f(p.loc("uFogRange"), fogStart, fogScale);
        gl.uniformMatrix4fv(p.loc("uLightVP"), 1, lightVP, 0);
        boolean sh = shadowMode > 0 && shadowTex != 0;
        gl.uniform3f(p.loc("uShadowP"), 1f / shadowSize, sh ? shadowMode : 0, shadowStrength);
        gl.activeTexture(Gl.TEXTURE0 + 5);
        gl.bindTexture(Gl.TEXTURE_2D, sh ? shadowTex : 0);
        gl.activeTexture(Gl.TEXTURE0);
        gl.uniform1i(p.loc("uShadow"), 5);
        gl.uniform1i(p.loc("uNL"), nl);
        if (nl > 0) {
            gl.uniform4fv(p.loc("uLP"), nl, lp, 0);
            gl.uniform4fv(p.loc("uLC"), nl, lc, 0);
            gl.uniform4fv(p.loc("uLD"), nl, ld, 0);
        }
    }

    /** Switches lighting uniforms off for a program used outside the world (menus). */
    public static void applyNoWorld(Gl gl, GlProgram p) {
        gl.uniform3f(p.loc("uShadowP"), 0f, 0f, 0f);
        gl.uniform1i(p.loc("uNL"), 0);
        gl.uniform1i(p.loc("uShadow"), 5);
    }

    /** Starts drawing lit meshes: program in use, matrices and light set. */
    public GlProgram beginMeshes(GlGfx g) {
        Gl gl = g.gl;
        meshProg.use();
        gl.uniformMatrix4fv(meshProg.loc("uVP"), 1, vp, 0);
        gl.uniform4f(meshProg.loc("uWind"), windX, windY, time, 0f);
        gl.uniform1f(meshProg.loc("uAlpha"), 1f);
        applyLight(gl, meshProg);
        gl.enable(Gl.CULL_FACE);
        gl.cullFace(Gl.BACK);
        gl.frontFace(Gl.CW);
        return meshProg;
    }

    private static final float[] IDENT = new float[16];

    static {
        Mat4.identity(IDENT);
    }

    /** Draws a mesh with the program in use (uModel = m, or identity when null). */
    public static void draw(GlGfx g, GlProgram p, GlMesh mesh, float[] m) {
        if (mesh == null) return;
        g.gl.uniformMatrix4fv(p.loc("uModel"), 1, m == null ? IDENT : m, 0);
        mesh.bind(g.gl, g.generation);
        mesh.draw(g.gl);
    }

    // ------------------------------------------------------------------ shadow map

    private int shadowGen = -1, shadowFbo, shadowTex, shadowAlloc;

    public int shadowTexture() {
        return shadowTex;
    }

    /** Binds the shadow map for drawing casters into it (with the depth program in use); false if off. */
    public boolean beginShadow(GlGfx g) {
        Gl gl = g.gl;
        if (shadowMode == 0) return false;
        if (shadowGen != g.generation || shadowAlloc != shadowSize) {
            if (shadowGen == g.generation) {
                // a new size: the old map goes first
                if (shadowTex != 0) gl.deleteTexture(shadowTex);
                if (shadowFbo != 0) gl.deleteFramebuffer(shadowFbo);
            }
            shadowGen = g.generation;
            shadowAlloc = shadowSize;
            shadowTex = gl.genTexture();
            gl.bindTexture(Gl.TEXTURE_2D, shadowTex);
            gl.texImage2D(Gl.TEXTURE_2D, 0, Gl.DEPTH_COMPONENT24, shadowSize, shadowSize, Gl.DEPTH_COMPONENT, Gl.UNSIGNED_INT, null);
            gl.texParameteri(Gl.TEXTURE_2D, Gl.TEXTURE_MIN_FILTER, Gl.LINEAR);
            gl.texParameteri(Gl.TEXTURE_2D, Gl.TEXTURE_MAG_FILTER, Gl.LINEAR);
            gl.texParameteri(Gl.TEXTURE_2D, Gl.TEXTURE_WRAP_S, Gl.CLAMP_TO_EDGE);
            gl.texParameteri(Gl.TEXTURE_2D, Gl.TEXTURE_WRAP_T, Gl.CLAMP_TO_EDGE);
            gl.texParameteri(Gl.TEXTURE_2D, Gl.TEXTURE_COMPARE_MODE, Gl.COMPARE_REF_TO_TEXTURE);
            gl.texParameteri(Gl.TEXTURE_2D, Gl.TEXTURE_COMPARE_FUNC, Gl.LEQUAL);
            shadowFbo = gl.genFramebuffer();
            gl.bindFramebuffer(Gl.FRAMEBUFFER, shadowFbo);
            gl.framebufferTexture2D(Gl.FRAMEBUFFER, Gl.DEPTH_ATTACHMENT, Gl.TEXTURE_2D, shadowTex, 0);
            gl.drawBuffers(1, new int[]{0});
            if (gl.checkFramebufferStatus(Gl.FRAMEBUFFER) != Gl.FRAMEBUFFER_COMPLETE) {
                // no shadow map here (or no memory for it): no shadows rather than wrong ones
                gl.bindFramebuffer(Gl.FRAMEBUFFER, g.currentFbo());
                gl.deleteFramebuffer(shadowFbo);
                gl.deleteTexture(shadowTex);
                shadowFbo = shadowTex = 0;
                return false;
            }
        }
        if (shadowFbo == 0) return false;
        gl.bindFramebuffer(Gl.FRAMEBUFFER, shadowFbo);
        gl.viewport(0, 0, shadowSize, shadowSize);
        gl.disable(Gl.SCISSOR_TEST);
        gl.disable(Gl.BLEND);
        gl.colorMask(false, false, false, false);
        gl.depthMask(true);
        gl.enable(Gl.DEPTH_TEST);
        gl.depthFunc(Gl.LEQUAL);
        gl.clearDepthf(1f);
        gl.clear(Gl.DEPTH_BUFFER_BIT);
        gl.disable(Gl.CULL_FACE);
        gl.enable(Gl.POLYGON_OFFSET_FILL);
        gl.polygonOffset(1.6f, 3f);
        depthProg.use();
        gl.uniformMatrix4fv(depthProg.loc("uVP"), 1, lightVP, 0);
        gl.uniform4f(depthProg.loc("uWind"), windX, windY, time, 0f);
        return true;
    }

    public void endShadow(GlGfx g) {
        Gl gl = g.gl;
        gl.disable(Gl.POLYGON_OFFSET_FILL);
        gl.colorMask(true, true, true, true);
        gl.bindFramebuffer(Gl.FRAMEBUFFER, g.currentFbo());
        gl.viewport(0, 0, g.width(), g.height());
    }

    // ------------------------------------------------------------------ camera

    public static final float FOV = 25f * M.PI / 180f;

    /**
     * Sets the camera: looking at ground point (tx, ty) from the direction of the old oblique view,
     * so far away that viewH units (of the oblique view) fill the screen height there.
     */
    public void camera(float tx, float ty, float viewH, float aspect) {
        float tanH = (float) Math.tan(FOV / 2);
        float dist = viewH / 2 / tanH;
        float cy = Proj.CY, cz = Proj.CZ, k = Proj.K, h = Proj.H;
        eyeX = tx;
        eyeY = ty + cy * dist;
        eyeZ = cz * dist;
        // rows: right (1, 0, 0), up (0, -K, H), back (0, CY, CZ)
        java.util.Arrays.fill(view, 0f);
        view[0] = 1;
        view[5] = -k;
        view[9] = h;
        view[6] = cy;
        view[10] = cz;
        view[12] = -eyeX;
        view[13] = -(-k * eyeY + h * eyeZ);
        view[14] = -(cy * eyeY + cz * eyeZ);
        view[15] = 1;
        Mat4.perspective(proj, FOV, aspect, dist * 0.35f, dist * 2.4f);
        Mat4.mul(vp, proj, view);
        fogStart = dist * 0.95f;
        fogScale = 1f / (dist * 0.8f);
    }

    private final float[] pt = new float[4], inv = new float[16];

    /** Where the screen point (sx, sy in -1..1, y up) looks at height z: out[0], out[1]. */
    public void unproject(float sx, float sy, float z, float[] out) {
        Mat4.invert(inv, vp);
        Mat4.apply4(inv, sx, sy, -1f, 1f, pt);
        float ax = pt[0] / pt[3], ay = pt[1] / pt[3], az = pt[2] / pt[3];
        Mat4.apply4(inv, sx, sy, 1f, 1f, pt);
        float bx = pt[0] / pt[3], by = pt[1] / pt[3], bz = pt[2] / pt[3];
        float t = Math.abs(bz - az) < 1e-6f ? 0 : (z - az) / (bz - az);
        out[0] = ax + (bx - ax) * t;
        out[1] = ay + (by - ay) * t;
    }

    /** Screen position of world point (x, y, z): out[0], out[1] in -1..1 (y up), out[2] = w; false if behind. */
    public boolean project(float x, float y, float z, float[] out) {
        Mat4.apply4(vp, x, y, z, 1f, pt);
        if (pt[3] <= 1e-4f) return false;
        out[0] = pt[0] / pt[3];
        out[1] = pt[1] / pt[3];
        out[2] = pt[3];
        return true;
    }

    private final float[] fx = new float[2];

    /**
     * Fits the sun's view to what the camera sees (with room for tall things outside the picture
     * that cast into it), snapped to whole texels so the shadows do not swim.
     */
    public void fitShadow(float maxH) {
        // the visible ground: the four screen corners on the ground (and a little beyond)
        float x0 = 1e9f, y0 = 1e9f, x1 = -1e9f, y1 = -1e9f;
        for (int i = 0; i < 4; i++) {
            unproject((i & 1) == 0 ? -1.08f : 1.08f, (i & 2) == 0 ? -1.08f : 1.08f, 0f, fx);
            x0 = Math.min(x0, fx[0]);
            x1 = Math.max(x1, fx[0]);
            y0 = Math.min(y0, fx[1]);
            y1 = Math.max(y1, fx[1]);
        }
        // light basis: z toward the sun
        float zx = lx, zy = ly, zz = lz;
        float xx = zz, xy = 0, xz = -zx; // (0, 1, 0) x z ... a vector across the sun's direction in the x-z plane
        float l = (float) Math.sqrt(xx * xx + xy * xy + xz * xz);
        if (l < 1e-4f) {
            xx = 1;
            xz = 0;
            l = 1;
        }
        xx /= l;
        xy /= l;
        xz /= l;
        float yx = zy * xz - zz * xy, yy = zz * xx - zx * xz, yz = zx * xy - zy * xx;
        float ax0 = 1e9f, ay0 = 1e9f, az0 = 1e9f, ax1 = -1e9f, ay1 = -1e9f, az1 = -1e9f;
        for (int i = 0; i < 8; i++) {
            float px = (i & 1) == 0 ? x0 : x1, py = (i & 2) == 0 ? y0 : y1, pz = (i & 4) == 0 ? 0 : maxH;
            float u = px * xx + py * xy + pz * xz, v = px * yx + py * yy + pz * yz, w = px * zx + py * zy + pz * zz;
            ax0 = Math.min(ax0, u);
            ax1 = Math.max(ax1, u);
            ay0 = Math.min(ay0, v);
            ay1 = Math.max(ay1, v);
            az0 = Math.min(az0, w);
            az1 = Math.max(az1, w);
            // the same corner shifted toward the sun by the height of the tallest things
            float sx = px + zx / Math.max(0.2f, zz) * maxH, sy = py + zy / Math.max(0.2f, zz) * maxH;
            u = sx * xx + sy * xy + maxH * xz;
            v = sx * yx + sy * yy + maxH * yz;
            ax0 = Math.min(ax0, u);
            ax1 = Math.max(ax1, u);
            ay0 = Math.min(ay0, v);
            ay1 = Math.max(ay1, v);
        }
        // a square of a stepped size, its corner on the texel grid
        float side = Math.max(ax1 - ax0, ay1 - ay0) + 40f;
        side = (float) Math.ceil(side / 128f) * 128f;
        float texel = side / shadowSize;
        float cu = (ax0 + ax1) / 2, cv = (ay0 + ay1) / 2;
        float u0 = (float) Math.floor((cu - side / 2) / texel) * texel, v0 = (float) Math.floor((cv - side / 2) / texel) * texel;
        float zn = az1 + 400f, zf = az0 - 60f; // nearest to the sun first
        // world -> light clip: rows (x basis, y basis, z basis) then the box to -1..1
        java.util.Arrays.fill(lightVP, 0f);
        float sxk = 2f / side, syk = 2f / side, szk = -2f / (zn - zf);
        lightVP[0] = xx * sxk;
        lightVP[4] = xy * sxk;
        lightVP[8] = xz * sxk;
        lightVP[12] = -(2 * u0 + side) / side;
        lightVP[1] = yx * syk;
        lightVP[5] = yy * syk;
        lightVP[9] = yz * syk;
        lightVP[13] = -(2 * v0 + side) / side;
        lightVP[2] = zx * szk;
        lightVP[6] = zy * szk;
        lightVP[10] = zz * szk;
        lightVP[14] = (zn + zf) / (zn - zf);
        lightVP[15] = 1;
    }

    // ------------------------------------------------------------------ colors

    public static void rgb(int c, float k, float[] out) {
        out[0] = ((c >> 16) & 255) / 255f * k;
        out[1] = ((c >> 8) & 255) / 255f * k;
        out[2] = (c & 255) / 255f * k;
    }
}
