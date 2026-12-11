package de.rccars.flitzer.core;

import de.rccars.flitzer.core.gl.Gl;
import de.rccars.flitzer.core.gl.GlGfx;
import de.rccars.flitzer.core.gl.GlMesh;
import de.rccars.flitzer.core.gl.GlProgram;
import de.rccars.flitzer.core.gl.Mat4;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Draws {@link CarModel}s with OpenGL: smooth per-pixel normals, clear coat paint with the design
 * from the atlas, glass, rubber, glowing lamps, sky reflections. Wheels turn and spin on their own;
 * the antenna is rebuilt every frame so it bends and its flag waves.
 */
public final class Car3D {
    private Car3D() {
    }

    static final String VS =
            "layout(location=0) in vec3 aPos;\n"
                    + "layout(location=1) in vec3 aNrm;\n"
                    + "layout(location=2) in vec4 aCol;\n"
                    + "layout(location=3) in vec4 aMat;\n"
                    + "uniform mat4 uMvp, uModel, uPart;\n"
                    + "out vec3 vWorld; out vec3 vN; out vec3 vLocal; out vec3 vLN; out vec4 vCol; out vec4 vMat;\n"
                    + "void main() {\n"
                    + "  vec4 lp = uPart * vec4(aPos, 1.0);\n"
                    + "  vLocal = lp.xyz;\n"
                    + "  vLN = mat3(uPart) * aNrm;\n"
                    + "  vec4 wp = uModel * lp;\n"
                    + "  vWorld = wp.xyz;\n"
                    + "  vN = mat3(uModel) * vLN;\n"
                    + "  vCol = aCol; vMat = aMat;\n"
                    + "  gl_Position = uMvp * vec4(aPos, 1.0);\n"
                    + "}\n";

    static final String FS =
            "precision highp float;\n"
                    + Scene3.LIGHT
                    + "uniform sampler2D uPaint;\n"
                    + "uniform vec4 uMap;\n"
                    + "uniform vec3 uHorizon, uZenith, uGround;\n"
                    + "uniform vec4 uEyeC;\n"
                    + "uniform float uWet, uAlpha;\n"
                    + "in highp vec3 vWorld; in vec3 vN; in highp vec3 vLocal; in vec3 vLN; in vec4 vCol; in vec4 vMat;\n"
                    + "out vec4 o;\n"
                    + "vec2 topUV(float row0, float rows) {\n"
                    + "  float s = (vLocal.x * uMap.x + 1.0) * 0.5;\n"
                    + "  float t = clamp((vLocal.y * uMap.y + 1.0) * 0.5 * rows, 0.5, rows - 0.5);\n"
                    + "  return vec2(s, (row0 + t) / 1024.0);\n"
                    + "}\n"
                    + "vec2 sideUV(float row0, float rows) {\n"
                    + "  float s = (vLocal.x * uMap.x + 1.0) * 0.5;\n"
                    + "  float t = clamp(vLocal.z * uMap.z * rows, 0.5, rows - 0.5);\n"
                    + "  return vec2(s, (row0 + t) / 1024.0);\n"
                    + "}\n"
                    + "vec3 paintColor(vec3 nl) {\n"
                    + "  float side = abs(nl.y);\n"
                    + "  vec3 c = side > 0.62 ? texture(uPaint, sideUV(528.0, 160.0)).rgb : texture(uPaint, topUV(0.0, 176.0)).rgb;\n"
                    + "  vec4 cell = texture(uPaint, topUV(352.0, 176.0));\n"
                    + "  c = c * (1.0 - cell.a) + cell.rgb;\n"
                    + "  if (nl.z > 0.72) {\n"
                    + "    vec4 d = texture(uPaint, topUV(176.0, 176.0));\n"
                    + "    c = c * (1.0 - d.a) + d.rgb;\n"
                    + "  } else if (side > 0.72) {\n"
                    + "    vec4 d = texture(uPaint, sideUV(vLocal.y > 0.0 ? 688.0 : 848.0, 160.0));\n"
                    + "    c = c * (1.0 - d.a) + d.rgb;\n"
                    + "  }\n"
                    + "  return c;\n"
                    + "}\n"
                    + "vec3 light(vec3 col, int kind, vec3 n, vec3 V, float ao, float sv) {\n"
                    + "  float diff = max(dot(n, uLight), 0.0) * sv;\n"
                    + "  vec3 amb = mix(uBounce, uSky, 0.5 + 0.5 * n.z) * ao;\n"
                    + "  float kd = kind == 2 ? 0.35 : 0.62;\n"
                    + "  vec3 c = col * (amb + kd * diff * uSun);\n"
                    + "  float nv = max(dot(n, V), 0.0);\n"
                    + "  vec3 H = normalize(uLight + V);\n"
                    + "  float nh = max(dot(n, H), 0.0);\n"
                    + "  float spec, fres, m = 1.0 - nv;\n"
                    + "  if (kind == 0 || kind == 5) {\n"
                    + "    float p = pow(nh, 32.0);\n"
                    + "    spec = p * p * (0.85 + 0.3 * uWet) + p * 0.12;\n"
                    + "    fres = 0.06 + 0.5 * m * m * m + 0.12 * uWet;\n"
                    + "    if (kind == 5) { spec *= 0.5; fres *= 0.6; }\n"
                    + "  } else if (kind == 2) {\n"
                    + "    spec = pow(nh, 64.0) * 1.2;\n"
                    + "    fres = 0.32 + 0.5 * m * m;\n"
                    + "  } else {\n"
                    + "    spec = pow(nh, 8.0) * (0.1 + 0.2 * uWet);\n"
                    + "    fres = 0.03 + 0.09 * uWet;\n"
                    + "  }\n"
                    + "  if (diff <= 0.0) spec *= 0.2;\n"
                    + "  spec *= sv;\n"
                    + "  vec3 R = 2.0 * nv * n - V;\n"
                    + "  vec3 env;\n"
                    + "  if (R.z >= 0.0) {\n"
                    + "    env = mix(uHorizon, uZenith, sqrt(min(1.0, R.z)));\n"
                    + "    float s = dot(R, uLight);\n"
                    + "    if (s > 0.96) env = mix(env, vec3(1.0), min(1.0, (s - 0.96) * 25.0));\n"
                    + "  } else {\n"
                    + "    env = mix(uGround * 1.25, uGround, min(1.0, -R.z * 2.5));\n"
                    + "  }\n"
                    + "  return c * (1.0 - fres) + env * fres + spec * uSun + pointLights(col, n, vWorld);\n"
                    + "}\n"
                    + "void main() {\n"
                    + "  int kind = int(vMat.x * 255.0 + 0.5);\n"
                    + "  vec3 col = vCol.rgb;\n"
                    + "  vec3 res;\n"
                    + "  if (kind == 3) {\n"
                    + "    res = mix(col, vec3(1.0), 0.25);\n"
                    + "  } else {\n"
                    + "    vec3 n = normalize(vN);\n"
                    + "    if (!gl_FrontFacing) n = -n;\n"
                    + "    if (vMat.y > 0.5) col = min(paintColor(normalize(vLN)) * (vMat.z * 2.0), vec3(1.0));\n"
                    + "    float ao = 0.7 + 0.3 * clamp(vLocal.z / 9.0, 0.0, 1.0);\n"
                    + "    vec3 V = uEyeC.w > 0.5 ? normalize(uEyeC.xyz - vWorld) : uEyeC.xyz;\n"
                    + "    res = light(col, kind, n, V, ao, sunShadow(vWorld, n));\n"
                    + "  }\n"
                    + "  o = vec4(haze(min(res, vec3(1.0)), vWorld) * uAlpha, uAlpha);\n"
                    + "}\n";

    private static GlProgram prog;
    private static GlGfx progOwner;
    private static int progGen = -1;
    private static final float[] mvp = new float[16], model = new float[16], part = new float[16], view = new float[16],
            tmp = new float[16], pt = new float[4];

    static GlProgram program(GlGfx g) {
        if (prog == null || progOwner != g || progGen != g.generation) {
            prog = GlProgram.build(g.gl, "car", VS, FS);
            progOwner = g;
            progGen = g.generation;
            antGen = -1;
        }
        return prog;
    }

    // ------------------------------------------------------------------ live antenna buffers

    private static int antGen = -1, antVao, antVbo, antIbo;
    private static ByteBuffer antV, antI;

    private static void drawDynamic(Gl gl, GlMesh m) {
        if (antGen != progGen) {
            antGen = progGen;
            antVao = gl.genVertexArray();
            antVbo = gl.genBuffer();
            antIbo = gl.genBuffer();
            gl.bindVertexArray(antVao);
            gl.bindBuffer(Gl.ARRAY_BUFFER, antVbo);
            gl.bindBuffer(Gl.ELEMENT_ARRAY_BUFFER, antIbo);
            int st = CarModel.STRIDE * 4;
            gl.enableVertexAttribArray(0);
            gl.vertexAttribPointer(0, 3, Gl.FLOAT, false, st, 0);
            gl.enableVertexAttribArray(1);
            gl.vertexAttribPointer(1, 3, Gl.FLOAT, false, st, 12);
            gl.enableVertexAttribArray(2);
            gl.vertexAttribPointer(2, 4, Gl.UNSIGNED_BYTE, true, st, 24);
            gl.enableVertexAttribArray(3);
            gl.vertexAttribPointer(3, 4, Gl.UNSIGNED_BYTE, true, st, 28);
        } else {
            gl.bindVertexArray(antVao);
        }
        int vb = m.vertexCount * CarModel.STRIDE * 4, ib = m.indexCount * 4;
        if (antV == null || antV.capacity() < vb) antV = ByteBuffer.allocateDirect(Math.max(vb, 8192)).order(ByteOrder.nativeOrder());
        if (antI == null || antI.capacity() < ib) antI = ByteBuffer.allocateDirect(Math.max(ib, 4096)).order(ByteOrder.nativeOrder());
        antV.clear();
        antV.asIntBuffer().put(m.verts, 0, m.vertexCount * CarModel.STRIDE);
        antI.clear();
        antI.asIntBuffer().put(m.idx, 0, m.indexCount);
        gl.bindBuffer(Gl.ARRAY_BUFFER, antVbo);
        gl.bufferData(Gl.ARRAY_BUFFER, vb, antV, Gl.STREAM_DRAW);
        gl.bindBuffer(Gl.ELEMENT_ARRAY_BUFFER, antIbo);
        gl.bufferData(Gl.ELEMENT_ARRAY_BUFFER, ib, antI, Gl.STREAM_DRAW);
        gl.drawElements(Gl.TRIANGLES, m.indexCount, Gl.UNSIGNED_INT, 0);
    }

    // ------------------------------------------------------------------ menu view

    /** Depth range of the oblique view in world units. */
    private static final float DEPTH = 400f;

    /**
     * Draws a car standing at the origin of the current 2D transform (menus, garage, podium) in the
     * game's oblique view, turned by yaw, front wheels by steer, wheels spun by spin.
     */
    static void drawStill(GlGfx g, CarModel m, float yaw, float steer, float spin, float time) {
        Gl gl = g.gl;
        g.flush();
        float[] t = new float[6];
        g.getTransform(t);
        float w = g.width(), h = g.height();
        // world -> clip: oblique view, then the 2D transform, then normalized device coordinates
        float K = Proj.K, H = Proj.H;
        java.util.Arrays.fill(view, 0f);
        view[0] = 2 * t[0] / w;
        view[1] = -2 * t[1] / h;
        view[4] = 2 * t[2] * K / w;
        view[5] = -2 * t[3] * K / h;
        view[6] = -Proj.CY / DEPTH;
        view[8] = -2 * t[2] * H / w;
        view[9] = 2 * t[3] * H / h;
        view[10] = -Proj.CZ / DEPTH;
        view[12] = 2 * t[4] / w - 1;
        view[13] = 1 - 2 * t[5] / h;
        view[15] = 1;
        Mat4.identity(model);
        Mat4.rotate(model, yaw, 0, 0, 1);
        // screen rectangle of the car (for the depth clear and the scissor)
        float r = 0.5f * M.sqrt(m.len * m.len + m.wid * m.wid) + 8;
        float minX = 1e9f, minY = 1e9f, maxX = -1e9f, maxY = -1e9f;
        for (int i = 0; i < 8; i++) {
            float x = (i & 1) == 0 ? -r : r, y = (i & 2) == 0 ? -r : r, z = (i & 4) == 0 ? -2 : CarBaker.HMAX + 6;
            Mat4.apply(view, x, y, z, pt);
            float px = (pt[0] + 1) * 0.5f * w, py = (1 - pt[1]) * 0.5f * h;
            minX = Math.min(minX, px);
            maxX = Math.max(maxX, px);
            minY = Math.min(minY, py);
            maxY = Math.max(maxY, py);
        }
        float[] clip = new float[4];
        g.getClip(clip);
        int sl = (int) Math.max(0, Math.floor(Math.max(minX, clip[0])));
        int st = (int) Math.max(0, Math.floor(Math.max(minY, clip[1])));
        int sr = (int) Math.min(w, Math.ceil(Math.min(maxX, clip[2])));
        int sb = (int) Math.min(h, Math.ceil(Math.min(maxY, clip[3])));
        if (sr <= sl || sb <= st) return;
        gl.enable(Gl.SCISSOR_TEST);
        gl.scissor(sl, (int) h - sb, sr - sl, sb - st);
        gl.depthMask(true);
        gl.clearDepthf(1f);
        gl.clear(Gl.DEPTH_BUFFER_BIT);
        gl.enable(Gl.DEPTH_TEST);
        gl.depthFunc(Gl.LEQUAL);
        float alpha = g.alpha();
        if (alpha >= 0.999f) gl.disable(Gl.BLEND);
        draw(g, m, model, view, 0f, 0f, 1f, Proj.CY, Proj.CZ, 0f, steer, spin, time, 0.15f, alpha, 0f);
        g.resetState();
    }

    private static final float[] SUN = new float[3], HOR = new float[3], ZEN = new float[3], GRD = new float[3];

    private static void rgb(int c, float[] out) {
        out[0] = ((c >> 16) & 255) / 255f;
        out[1] = ((c >> 8) & 255) / 255f;
        out[2] = (c & 255) / 255f;
    }

    /**
     * Draws the model with the given car-to-world matrix and world-to-clip matrix. The eye is a
     * direction to the camera (ew = 0) or its position (ew = 1).
     */
    static void draw(GlGfx g, CarModel m, float[] carToWorld, float[] worldToClip, float ex, float ey, float ez, float ey2, float ez2,
                     float ew, float steer, float spin, float time, float bend, float alpha, float wet) {
        draw(g, m, carToWorld, worldToClip, ex, ey, ez, ey2, ez2, ew, steer, spin, time, bend, alpha, wet, null);
    }

    /** As above; in the 3D world the scene adds its shadows, lamps and haze. */
    static void draw(GlGfx g, CarModel m, float[] carToWorld, float[] worldToClip, float ex, float ey, float ez, float ey2, float ez2,
                     float ew, float steer, float spin, float time, float bend, float alpha, float wet, Scene3 scene) {
        Gl gl = g.gl;
        GlProgram p = program(g);
        p.use();
        if (scene != null) {
            scene.applyLight(gl, p);
        } else {
            Scene3.applyNoWorld(gl, p);
            gl.uniform4f(p.loc("uFog"), 0f, 0f, 0f, 0f);
            gl.uniform2f(p.loc("uFogRange"), 0f, 0f);
        }
        gl.uniform3f(p.loc("uLight"), Proj.LX, Proj.LY, Proj.LZ);
        if (scene != null) {
            // the scene's sun is weaker at night and in the rain; the car shader's own scale is the menu's
            gl.uniform3f(p.loc("uSun"), scene.sun[0] / 0.55f, scene.sun[1] / 0.55f, scene.sun[2] / 0.55f);
            gl.uniform3f(p.loc("uSky"), scene.sky[0] * 1.15f, scene.sky[1] * 1.15f, scene.sky[2] * 1.15f);
            gl.uniform3f(p.loc("uBounce"), scene.bounce[0] * 0.95f, scene.bounce[1] * 0.95f, scene.bounce[2] * 0.95f);
        } else {
            rgb(Proj.sunColor, SUN);
            gl.uniform3f(p.loc("uSun"), SUN[0], SUN[1], SUN[2]);
            gl.uniform3f(p.loc("uSky"), 0.6f * 0.97f, 0.6f * 0.99f, 0.6f * 1.05f);
            gl.uniform3f(p.loc("uBounce"), 0.36f * 0.97f, 0.36f * 0.99f, 0.36f * 1.05f);
        }
        int hor, zen, grd;
        switch (Proj.sunKind()) {
            case 2:
                hor = 0xFFFFC48A;
                zen = 0xFF56628F;
                grd = 0xFF4A3A36;
                break;
            case 1:
                hor = 0xFFC3CDD4;
                zen = 0xFF7D8A96;
                grd = 0xFF3E4540;
                break;
            case 3:
                hor = 0xFF4C5C7E;
                zen = 0xFF131B33;
                grd = 0xFF1E2420;
                break;
            default:
                hor = 0xFFEAF2F6;
                zen = 0xFF6E9FD2;
                grd = 0xFF56634A;
                break;
        }
        rgb(hor, HOR);
        rgb(zen, ZEN);
        rgb(grd, GRD);
        gl.uniform3f(p.loc("uHorizon"), HOR[0], HOR[1], HOR[2]);
        gl.uniform3f(p.loc("uZenith"), ZEN[0], ZEN[1], ZEN[2]);
        gl.uniform3f(p.loc("uGround"), GRD[0], GRD[1], GRD[2]);
        if (ew > 0.5f) gl.uniform4f(p.loc("uEyeC"), ex, ey, ez, 1f);
        else gl.uniform4f(p.loc("uEyeC"), 0f, ey2, ez2, 0f);
        gl.uniform1f(p.loc("uWet"), wet);
        gl.uniform1f(p.loc("uAlpha"), alpha);
        gl.uniform4f(p.loc("uMap"), 1f / m.mapU, 1f / m.mapV, 1f / CarBaker.HMAX, 0f);
        gl.activeTexture(Gl.TEXTURE0);
        gl.bindTexture(Gl.TEXTURE_2D, m.texture(gl, g.generation));
        gl.uniform1i(p.loc("uPaint"), 0);
        gl.uniformMatrix4fv(p.loc("uModel"), 1, carToWorld, 0);
        gl.enable(Gl.CULL_FACE);
        gl.cullFace(Gl.BACK);
        gl.frontFace(Gl.CW);
        // body
        Mat4.identity(part);
        drawPart(g, p, m.body, carToWorld, worldToClip);
        // wheels
        for (int i = 0; i < m.wheels.size(); i++) {
            CarModel.Wheel wh = m.wheels.get(i);
            Mat4.identity(part);
            Mat4.translate(part, wh.u, wh.v, wh.w);
            if (wh.steers && steer != 0f) Mat4.rotate(part, steer, 0, 0, 1);
            Mat4.rotate(part, -spin, 0, 1, 0);
            drawPart(g, p, wh.mesh, carToWorld, worldToClip);
        }
        // antenna
        if (m.antenna) {
            GlMesh a = m.antennaMesh(bend, time);
            if (a != null && a.indexCount > 0) {
                Mat4.identity(part);
                setMatrices(p, gl, carToWorld, worldToClip);
                gl.disable(Gl.CULL_FACE);
                drawDynamic(gl, a);
            }
        }
        gl.bindVertexArray(0);
        gl.disable(Gl.CULL_FACE);
    }

    /** Draws the body and the wheels into the shadow map (the depth program is in use with its matrix). */
    static void drawDepth(GlGfx g, GlProgram dp, CarModel m, float[] carToWorld, float steer, float spin) {
        Gl gl = g.gl;
        gl.uniformMatrix4fv(dp.loc("uModel"), 1, carToWorld, 0);
        m.body.bind(gl, g.generation);
        m.body.draw(gl);
        for (int i = 0; i < m.wheels.size(); i++) {
            CarModel.Wheel wh = m.wheels.get(i);
            Mat4.identity(part);
            Mat4.translate(part, wh.u, wh.v, wh.w);
            if (wh.steers && steer != 0f) Mat4.rotate(part, steer, 0, 0, 1);
            Mat4.rotate(part, -spin, 0, 1, 0);
            Mat4.mul(tmp, carToWorld, part);
            gl.uniformMatrix4fv(dp.loc("uModel"), 1, tmp, 0);
            wh.mesh.bind(gl, g.generation);
            wh.mesh.draw(gl);
        }
    }

    private static void setMatrices(GlProgram p, Gl gl, float[] carToWorld, float[] worldToClip) {
        Mat4.mul(tmp, carToWorld, part);
        Mat4.mul(mvp, worldToClip, tmp);
        gl.uniformMatrix4fv(p.loc("uMvp"), 1, mvp, 0);
        gl.uniformMatrix4fv(p.loc("uPart"), 1, part, 0);
    }

    private static void drawPart(GlGfx g, GlProgram p, GlMesh mesh, float[] carToWorld, float[] worldToClip) {
        setMatrices(p, g.gl, carToWorld, worldToClip);
        mesh.bind(g.gl, g.generation);
        mesh.draw(g.gl);
    }
}
