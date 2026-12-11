package de.rccars.flitzer.core.gl;

import java.util.HashMap;

/** A linked shader program with cached uniform locations. */
public final class GlProgram {
    public static final String VS_HEAD = "#version 300 es\nprecision highp float;\nprecision highp int;\n";
    public static final String FS_HEAD = "#version 300 es\nprecision mediump float;\nprecision highp int;\n";

    public final int id;
    private final Gl gl;
    private final HashMap<String, Integer> locs = new HashMap<String, Integer>();

    private GlProgram(Gl gl, int id) {
        this.gl = gl;
        this.id = id;
    }

    /**
     * Compiles and links a program. The sources get the version and precision header; attributes are
     * bound to their index in attribs. Throws with the compiler log when something fails.
     */
    public static GlProgram build(Gl gl, String name, String vs, String fs, String... attribs) {
        int v = compile(gl, name, Gl.VERTEX_SHADER, VS_HEAD + vs);
        int f = compile(gl, name, Gl.FRAGMENT_SHADER, FS_HEAD + fs);
        int p = gl.createProgram();
        gl.attachShader(p, v);
        gl.attachShader(p, f);
        for (int i = 0; i < attribs.length; i++) gl.bindAttribLocation(p, i, attribs[i]);
        gl.linkProgram(p);
        gl.deleteShader(v);
        gl.deleteShader(f);
        if (gl.getProgrami(p, Gl.LINK_STATUS) == 0) {
            String log = gl.getProgramInfoLog(p);
            gl.deleteProgram(p);
            throw new IllegalStateException("link " + name + ": " + log);
        }
        return new GlProgram(gl, p);
    }

    private static int compile(Gl gl, String name, int type, String src) {
        int s = gl.createShader(type);
        gl.shaderSource(s, src);
        gl.compileShader(s);
        if (gl.getShaderi(s, Gl.COMPILE_STATUS) == 0) {
            String log = gl.getShaderInfoLog(s);
            gl.deleteShader(s);
            throw new IllegalStateException((type == Gl.VERTEX_SHADER ? "vertex " : "fragment ") + name + ": " + log
                    + "\n" + numbered(src));
        }
        return s;
    }

    private static String numbered(String src) {
        StringBuilder b = new StringBuilder();
        String[] lines = src.split("\n");
        for (int i = 0; i < lines.length; i++) b.append(i + 1).append(": ").append(lines[i]).append('\n');
        return b.toString();
    }

    public void use() {
        gl.useProgram(id);
    }

    public int loc(String name) {
        Integer l = locs.get(name);
        if (l == null) {
            l = gl.getUniformLocation(id, name);
            locs.put(name, l);
        }
        return l;
    }

    public void delete() {
        gl.deleteProgram(id);
    }
}
