package de.rccars.flitzer.core;

/** The static track pre-rendered into a grid of image tiles, so a frame only blits a few images. */
public final class TrackTiles {
    public static final int TILE = 512;
    private static final int PAD = 2;

    private final GImage[] tiles;
    private final int cols, rows, px;

    /**
     * @param quality pixels per world unit; capped so the whole track stays within a pixel budget
     */
    public TrackTiles(Platform p, Track t, float quality) {
        float budget = 16_000_000f;
        float q = Math.min(quality, M.sqrt(budget / (t.worldW * t.worldH)));
        q = M.clamp(q, 0.5f, 2f);
        cols = (int) Math.ceil(t.worldW / TILE);
        rows = (int) Math.ceil(t.worldH / TILE);
        px = Math.round(TILE * q);
        float qq = px / (float) TILE;
        tiles = new GImage[cols * rows];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                GImage img = p.createImage(px + 2 * PAD, px + 2 * PAD, true);
                Gfx g = img.graphics();
                g.setColor(0xFF202020);
                g.fillRect(0, 0, px + 2 * PAD, px + 2 * PAD);
                g.save();
                g.translate(PAD, PAD);
                g.scale(qq, qq);
                float x0 = c * TILE, y0 = r * TILE;
                g.translate(-x0, -y0);
                float m = PAD / qq + 1;
                g.clipRect(x0 - m, y0 - m, x0 + TILE + m, y0 + TILE + m);
                TrackPainter.paint(g, t, x0 - m, y0 - m, x0 + TILE + m, y0 + TILE + m, true);
                g.restore();
                img.finishDrawing();
                tiles[r * cols + c] = img;
            }
        }
    }

    public void draw(Gfx g, float l, float t, float r, float b) {
        int c0 = Math.max(0, (int) Math.floor(l / TILE)), c1 = Math.min(cols - 1, (int) Math.floor(r / TILE));
        int r0 = Math.max(0, (int) Math.floor(t / TILE)), r1 = Math.min(rows - 1, (int) Math.floor(b / TILE));
        for (int rr = r0; rr <= r1; rr++) {
            for (int cc = c0; cc <= c1; cc++) {
                g.image(tiles[rr * cols + cc], PAD, PAD, px, px, cc * TILE, rr * TILE, TILE, TILE);
            }
        }
    }

    public void dispose() {
        for (int i = 0; i < tiles.length; i++) {
            if (tiles[i] != null) tiles[i].dispose();
            tiles[i] = null;
        }
    }
}
