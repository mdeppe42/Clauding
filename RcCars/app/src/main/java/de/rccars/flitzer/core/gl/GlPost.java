package de.rccars.flitzer.core.gl;

import de.rccars.flitzer.core.Fx;

/**
 * The last steps of the world's picture on the GPU (what the canvas path does with its effect
 * shaders): a glow around bright things, a blurred copy for the miniature look, then one pass with
 * shock waves, drops on the lens, saturation, contrast, split toning and a vignette.
 */
final class GlPost {
    private static final String VS = ""
            + "out vec2 vUv;\n"
            + "void main() {\n"
            + "  vec2 p = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2));\n"
            + "  vUv = p;\n"
            + "  gl_Position = vec4(p * 2.0 - 1.0, 0.0, 1.0);\n"
            + "}\n";

    private static final String BRIGHT = ""
            + "precision highp float;\n"
            + "in vec2 vUv; out vec4 o;\n"
            + "uniform sampler2D uTex; uniform vec2 uTexel; uniform float uThreshold, uStrength;\n"
            + "void main() {\n"
            + "  vec3 c = texture(uTex, vUv + uTexel * vec2(-1.0, -1.0)).rgb + texture(uTex, vUv + uTexel * vec2(1.0, -1.0)).rgb\n"
            + "         + texture(uTex, vUv + uTexel * vec2(-1.0, 1.0)).rgb + texture(uTex, vUv + uTexel * vec2(1.0, 1.0)).rgb;\n"
            + "  c *= 0.25;\n"
            + "  float l = max(c.r, max(c.g, c.b));\n"
            + "  o = vec4(c * (smoothstep(uThreshold, 1.0, l) * uStrength), 1.0);\n"
            + "}\n";

    private static final String COPY = ""
            + "precision highp float;\n"
            + "in vec2 vUv; out vec4 o;\n"
            + "uniform sampler2D uTex; uniform vec2 uTexel;\n"
            + "void main() {\n"
            + "  o = vec4((texture(uTex, vUv + uTexel * vec2(-0.5, -0.5)).rgb + texture(uTex, vUv + uTexel * vec2(0.5, 0.5)).rgb) * 0.5, 1.0);\n"
            + "}\n";

    private static final String BLUR = ""
            + "precision highp float;\n"
            + "in vec2 vUv; out vec4 o;\n"
            + "uniform sampler2D uTex; uniform vec2 uDir;\n"
            + "void main() {\n"
            + "  vec3 c = texture(uTex, vUv).rgb * 0.2270270;\n"
            + "  c += (texture(uTex, vUv + uDir * 1.3846154).rgb + texture(uTex, vUv - uDir * 1.3846154).rgb) * 0.3162162;\n"
            + "  c += (texture(uTex, vUv + uDir * 3.2307692).rgb + texture(uTex, vUv - uDir * 3.2307692).rgb) * 0.0702703;\n"
            + "  o = vec4(c, 1.0);\n"
            + "}\n";

    private static final String FINAL = ""
            + "precision highp float;\n"
            + "in vec2 vUv; out vec4 o;\n"
            + "uniform sampler2D uScene, uBloom, uTilt;\n"
            + "uniform vec2 uRes;\n"
            + "uniform float uTime, uSat, uContrast, uVignette, uLensRain, uBloomOn, uTiltBand, uGrade;\n"
            + "uniform vec3 uShadowTint, uLightTint;\n"
            + "uniform vec4 uShock[4];\n"
            + "float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }\n"
            + "vec2 shockOffset(vec2 p, vec4 s) {\n"
            + "  if (s.w <= 0.0) return vec2(0.0);\n"
            + "  vec2 d = p - s.xy;\n"
            + "  float r = length(d) + 0.001;\n"
            + "  float x = (r - s.z) / (0.18 * s.z + 6.0);\n"
            + "  return d / r * (exp(-x * x) * x * s.w);\n"
            + "}\n"
            + "void main() {\n"
            // pixel coordinates of the canvas (y down)
            + "  vec2 p = vec2(vUv.x, 1.0 - vUv.y) * uRes;\n"
            + "  vec2 q = p - shockOffset(p, uShock[0]) - shockOffset(p, uShock[1]) - shockOffset(p, uShock[2]) - shockOffset(p, uShock[3]);\n"
            + "  float rim = 0.0;\n"
            + "  if (uLensRain > 0.0) {\n"
            + "    float size = uRes.y * 0.17;\n"
            + "    vec2 g = p / size;\n"
            + "    vec2 cell = floor(g);\n"
            + "    vec2 f = g - cell;\n"
            + "    float life = fract(uTime * 0.11 + hash(cell));\n"
            + "    vec2 cen = vec2(0.3 + 0.4 * hash(cell + 1.7), 0.25 + 0.35 * hash(cell + 4.3) + life * 0.2);\n"
            + "    float drop = step(0.62, hash(cell + 2.9));\n"
            + "    float r = 0.08 + 0.1 * hash(cell + 9.1);\n"
            + "    vec2 d = (f - cen) * vec2(1.0, 0.85);\n"
            + "    float dist = length(d);\n"
            + "    float fade = smoothstep(0.0, 0.12, life) * (1.0 - smoothstep(0.75, 1.0, life)) * uLensRain * drop;\n"
            + "    float inside = (1.0 - smoothstep(r * 0.82, r, dist)) * fade;\n"
            + "    q -= d * (inside * size * 0.9);\n"
            + "    rim = smoothstep(r * 0.55, r * 0.95, dist) * inside;\n"
            + "  }\n"
            + "  vec2 uv = vec2(q.x / uRes.x, 1.0 - q.y / uRes.y);\n"
            + "  vec3 col = texture(uScene, uv).rgb;\n"
            + "  if (uTiltBand > 0.0) {\n"
            + "    float y = p.y / uRes.y;\n"
            + "    float m = max(1.0 - smoothstep(0.0, uTiltBand, y), smoothstep(1.0 - uTiltBand, 1.0, y));\n"
            + "    if (m > 0.0) col = mix(col, texture(uTilt, uv).rgb, m);\n"
            + "  }\n"
            + "  if (uBloomOn > 0.0) col = 1.0 - (1.0 - col) * (1.0 - texture(uBloom, uv).rgb);\n"
            + "  if (uGrade > 0.0) {\n"
            + "    col = clamp(col, 0.0, 1.0);\n"
            + "    float l = dot(col, vec3(0.299, 0.587, 0.114));\n"
            + "    col = clamp(mix(vec3(l), col, uSat), 0.0, 1.0);\n"
            + "    col = mix(col, col * col * (3.0 - 2.0 * col), uContrast);\n"
            + "    l = dot(col, vec3(0.299, 0.587, 0.114));\n"
            + "    col *= mix(uShadowTint, uLightTint, smoothstep(0.1, 0.9, l));\n"
            + "    col += vec3(0.18, 0.2, 0.22) * rim;\n"
            + "    vec2 v = (p / uRes - 0.5) * vec2(uRes.x / uRes.y, 1.0);\n"
            + "    col *= 1.0 - uVignette * smoothstep(0.35, 1.05, length(v));\n"
            + "  }\n"
            + "  o = vec4(clamp(col, 0.0, 1.0), 1.0);\n"
            + "}\n";

    private final Gl gl;
    private int gen = -1;
    private GlProgram bright, copy, blur, fin;
    private boolean ok;
    // 0, 1: glow at a quarter of the size; 2, 3: miniature blur at half the size
    private final int[] tex = new int[4], fbo = new int[4], tw = new int[4], th = new int[4];
    private int w, h;
    private final float[] shocks = new float[16];

    GlPost(Gl gl) {
        this.gl = gl;
    }

    /** Builds the programs for the context of this generation: false when they do not compile here. */
    boolean prepare(int generation) {
        if (gen == generation) return ok;
        gen = generation;
        // the objects of an earlier context are gone with it
        w = h = 0;
        java.util.Arrays.fill(tex, 0);
        java.util.Arrays.fill(fbo, 0);
        try {
            bright = GlProgram.build(gl, "post-bright", VS, BRIGHT);
            copy = GlProgram.build(gl, "post-copy", VS, COPY);
            blur = GlProgram.build(gl, "post-blur", VS, BLUR);
            fin = GlProgram.build(gl, "post-final", VS, FINAL);
            ok = true;
        } catch (RuntimeException e) {
            ok = false;
        }
        return ok;
    }

    private void size(int width, int height) {
        if (width == w && height == h) return;
        w = width;
        h = height;
        for (int i = 0; i < 4; i++) {
            int d = i < 2 ? 4 : 2;
            int bw = Math.max(1, width / d), bh = Math.max(1, height / d);
            if (tex[i] == 0) {
                tex[i] = gl.genTexture();
                fbo[i] = gl.genFramebuffer();
            }
            tw[i] = bw;
            th[i] = bh;
            gl.bindTexture(Gl.TEXTURE_2D, tex[i]);
            gl.texImage2D(Gl.TEXTURE_2D, 0, Gl.RGBA8, bw, bh, Gl.RGBA, Gl.UNSIGNED_BYTE, null);
            gl.texParameteri(Gl.TEXTURE_2D, Gl.TEXTURE_MAG_FILTER, Gl.LINEAR);
            gl.texParameteri(Gl.TEXTURE_2D, Gl.TEXTURE_MIN_FILTER, Gl.LINEAR);
            gl.texParameteri(Gl.TEXTURE_2D, Gl.TEXTURE_WRAP_S, Gl.CLAMP_TO_EDGE);
            gl.texParameteri(Gl.TEXTURE_2D, Gl.TEXTURE_WRAP_T, Gl.CLAMP_TO_EDGE);
            gl.bindFramebuffer(Gl.FRAMEBUFFER, fbo[i]);
            gl.framebufferTexture2D(Gl.FRAMEBUFFER, Gl.COLOR_ATTACHMENT0, Gl.TEXTURE_2D, tex[i], 0);
        }
    }

    private void pass(int target, int vw, int vh, GlProgram p, int src) {
        gl.bindFramebuffer(Gl.FRAMEBUFFER, target);
        gl.viewport(0, 0, vw, vh);
        p.use();
        gl.activeTexture(Gl.TEXTURE0);
        gl.bindTexture(Gl.TEXTURE_2D, src);
        gl.uniform1i(p.loc("uTex"), 0);
    }

    private void blurInto(int a, int b, float spread) {
        // a -> b horizontally, b -> a vertically
        pass(fbo[b], tw[b], th[b], blur, tex[a]);
        gl.uniform2f(blur.loc("uDir"), spread / tw[a], 0f);
        gl.drawArrays(Gl.TRIANGLES, 0, 3);
        pass(fbo[a], tw[a], th[a], blur, tex[b]);
        gl.uniform2f(blur.loc("uDir"), 0f, spread / th[a]);
        gl.drawArrays(Gl.TRIANGLES, 0, 3);
    }

    /**
     * Draws the finished picture of the scene texture into the target framebuffer. sx, sy, tx, ty map
     * the coordinates of the effect values (shock waves) to pixels.
     */
    void run(int sceneTex, int target, int width, int height, Fx fx, boolean grade, float sx, float sy, float tx,
             float ty) {
        size(width, height);
        gl.disable(Gl.BLEND);
        gl.disable(Gl.DEPTH_TEST);
        gl.disable(Gl.CULL_FACE);
        gl.disable(Gl.SCISSOR_TEST);
        gl.disable(Gl.STENCIL_TEST);
        gl.bindVertexArray(0);
        boolean glow = grade && fx.bloom > 0.01f;
        if (glow) {
            pass(fbo[0], tw[0], th[0], bright, sceneTex);
            gl.uniform2f(bright.loc("uTexel"), 1f / width, 1f / height);
            gl.uniform1f(bright.loc("uThreshold"), fx.bloomThreshold);
            gl.uniform1f(bright.loc("uStrength"), fx.bloom);
            gl.drawArrays(Gl.TRIANGLES, 0, 3);
            blurInto(0, 1, 1.25f);
            blurInto(0, 1, 2.2f);
        }
        boolean tilt = fx.tiltBand > 0.01f;
        if (tilt) {
            pass(fbo[2], tw[2], th[2], copy, sceneTex);
            gl.uniform2f(copy.loc("uTexel"), 1f / width, 1f / height);
            gl.drawArrays(Gl.TRIANGLES, 0, 3);
            float spread = Math.max(1f, fx.tiltRadius * height * 0.5f / 3f);
            blurInto(2, 3, spread);
        }
        gl.bindFramebuffer(Gl.FRAMEBUFFER, target);
        gl.viewport(0, 0, width, height);
        fin.use();
        gl.activeTexture(Gl.TEXTURE0);
        gl.bindTexture(Gl.TEXTURE_2D, sceneTex);
        gl.uniform1i(fin.loc("uScene"), 0);
        gl.activeTexture(Gl.TEXTURE0 + 1);
        gl.bindTexture(Gl.TEXTURE_2D, tex[0]);
        gl.uniform1i(fin.loc("uBloom"), 1);
        gl.activeTexture(Gl.TEXTURE0 + 2);
        gl.bindTexture(Gl.TEXTURE_2D, tex[2]);
        gl.uniform1i(fin.loc("uTilt"), 2);
        gl.activeTexture(Gl.TEXTURE0);
        gl.uniform2f(fin.loc("uRes"), width, height);
        gl.uniform1f(fin.loc("uTime"), fx.time);
        gl.uniform1f(fin.loc("uSat"), fx.saturation);
        gl.uniform1f(fin.loc("uContrast"), fx.contrast);
        gl.uniform1f(fin.loc("uVignette"), fx.vignette);
        gl.uniform1f(fin.loc("uLensRain"), grade ? fx.lensRain : 0f);
        gl.uniform1f(fin.loc("uBloomOn"), glow ? 1f : 0f);
        gl.uniform1f(fin.loc("uTiltBand"), tilt ? Math.min(fx.tiltBand, 0.5f) : 0f);
        gl.uniform1f(fin.loc("uGrade"), grade ? 1f : 0f);
        gl.uniform3f(fin.loc("uShadowTint"), fx.shadowTint[0], fx.shadowTint[1], fx.shadowTint[2]);
        gl.uniform3f(fin.loc("uLightTint"), fx.lightTint[0], fx.lightTint[1], fx.lightTint[2]);
        for (int i = 0; i < 4; i++) {
            int o = i * 4;
            boolean on = grade && i < fx.shocks;
            shocks[o] = on ? fx.shock[o] * sx + tx : 0f;
            shocks[o + 1] = on ? fx.shock[o + 1] * sy + ty : 0f;
            shocks[o + 2] = on ? fx.shock[o + 2] * sx : 0f;
            shocks[o + 3] = on ? fx.shock[o + 3] * sx : 0f;
        }
        gl.uniform4fv(fin.loc("uShock"), 4, shocks, 0);
        gl.drawArrays(Gl.TRIANGLES, 0, 3);
    }
}
