package de.rccars.flitzer.core;

import de.rccars.flitzer.core.gl.GlMesh;

/** Prints how big the static 3D world of each track is (vertices, triangles, chunks). */
public final class MeshStats {
    private MeshStats() {
    }

    public static void main(String[] args) {
        for (int i = 0; i < TrackDefs.count(); i++) {
            Track t = new Track(TrackDefs.all()[i]);
            long t0 = System.nanoTime();
            Struct3 s = new Struct3(t);
            long ms = (System.nanoTime() - t0) / 1000000;
            long v = 0, tri = 0, n = 0, maxV = 0;
            for (GlMesh m : s.cells) {
                if (m == null) continue;
                v += m.vertexCount;
                tri += m.indexCount / 3;
                n++;
                maxV = Math.max(maxV, m.vertexCount);
            }
            for (GlMesh m : s.roofs) {
                if (m == null) continue;
                v += m.vertexCount;
                tri += m.indexCount / 3;
            }
            System.out.println(t.def.name + ": " + v / 1000 + "k verts, " + tri / 1000 + "k tris, " + n + " chunks (max " + maxV / 1000
                    + "k), built in " + ms + " ms");
        }
    }
}
