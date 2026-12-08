package de.rccars.flitzer.core;

/** Draws obstacles (blocks, balls, trees, cones, ...) from above. */
public final class ObstaclePainter {
    private static final String LETTERS = "ABCRXYZK";

    private ObstaclePainter() {
    }

    public static void draw(Gfx g, Obstacle o) {
        // shadow
        g.setColor(0x38000000);
        float so = o.kind == Obstacle.TREE ? 14 : 6;
        if (o.box) g.fillRoundRect(o.x - o.hw + so, o.y - o.hh + so, o.x + o.hw + so, o.y + o.hh + so, 6);
        else g.fillCircle(o.x + so, o.y + so * 1.2f, o.r);

        int c = o.color;
        switch (o.kind) {
            case Obstacle.BLOCK: {
                g.setColor(M.darker(c, 0.25f));
                g.fillRoundRect(o.x - o.hw, o.y - o.hh, o.x + o.hw, o.y + o.hh, 5);
                g.setColor(0xFFF3E5C8);
                float in = Math.min(o.hw, o.hh) * 0.22f;
                g.fillRoundRect(o.x - o.hw + in, o.y - o.hh + in, o.x + o.hw - in, o.y + o.hh - in, 4);
                g.setColor(c);
                String letter = String.valueOf(LETTERS.charAt((int) (o.seed * LETTERS.length()) % LETTERS.length()));
                float size = Math.min(o.hw, o.hh) * 1.3f;
                g.text(letter, o.x, o.y + size * 0.36f, size, Gfx.ALIGN_CENTER, true);
                break;
            }
            case Obstacle.BOOKS: {
                // a small stack: lower books peek out, the top one shows cover, spine and pages
                int[] cols = {0xFF2E7D32, 0xFFF9A825, c};
                for (int i = 0; i < 3; i++) {
                    float dx = (2 - i) * 7f, dy = (2 - i) * 5f;
                    float l = o.x - o.hw + dx - 6, t = o.y - o.hh + dy - 4, r = o.x + o.hw + dx - 6, b = o.y + o.hh + dy - 4;
                    g.setColor(0xFFF3EBD8);
                    g.fillRoundRect(l, t, r, b, 3);
                    g.setColor(cols[i]);
                    g.fillRoundRect(l, t, r - 5, b - 4, 3);
                    g.setColor(M.darker(cols[i], 0.3f));
                    g.fillRect(l, t, l + (r - l) * 0.13f, b - 4);
                }
                float l = o.x - o.hw - 6, t = o.y - o.hh - 4, r = o.x + o.hw - 6, b = o.y + o.hh - 4;
                g.setColor(0xFFFFD54F);
                g.fillRect(l + (r - l) * 0.35f, t + (b - t) * 0.25f, r - (r - l) * 0.15f, t + (b - t) * 0.45f);
                g.setColor(0x88FFFFFF);
                g.fillRect(l + (r - l) * 0.35f, t + (b - t) * 0.58f, r - (r - l) * 0.3f, t + (b - t) * 0.64f);
                break;
            }
            case Obstacle.BALL: {
                g.save();
                g.translate(o.x, o.y);
                g.rotate(o.angle);
                g.setColor(0xFFFFFFFF);
                g.fillCircle(0, 0, o.r);
                g.setColor(c);
                g.fillOval(0, 0, o.r * 0.42f, o.r * 0.98f);
                g.setColor(M.lighter(c, 0.1f));
                g.fillRect(-o.r * 0.98f, -o.r * 0.18f, o.r * 0.98f, o.r * 0.18f);
                g.restore();
                g.setColor(0x55FFFFFF);
                g.fillCircle(o.x - o.r * 0.35f, o.y - o.r * 0.38f, o.r * 0.28f);
                break;
            }
            case Obstacle.TREE: {
                g.setColor(0xFF2E5E22);
                g.fillCircle(o.x, o.y, o.r);
                for (int i = 0; i < 7; i++) {
                    float ang = i * 0.9f + o.seed * 6;
                    float rr = o.r * (0.45f + 0.1f * (i % 3));
                    g.setColor(i % 2 == 0 ? 0xFF3D7A2C : 0xFF4E9136);
                    g.fillCircle(o.x + M.cos(ang) * o.r * 0.42f, o.y + M.sin(ang) * o.r * 0.42f, rr);
                }
                g.setColor(0xFF66AD45);
                g.fillCircle(o.x - o.r * 0.25f, o.y - o.r * 0.25f, o.r * 0.35f);
                g.setColor(0x3388DD55);
                g.fillCircle(o.x - o.r * 0.35f, o.y - o.r * 0.35f, o.r * 0.2f);
                break;
            }
            case Obstacle.POT: {
                g.setColor(0xFF8D4A2A);
                g.fillCircle(o.x, o.y, o.r);
                g.setColor(0xFFC1683C);
                g.fillCircle(o.x, o.y, o.r * 0.86f);
                g.setColor(0xFF4A3426);
                g.fillCircle(o.x, o.y, o.r * 0.7f);
                for (int i = 0; i < 6; i++) {
                    float ang = i * 1.05f + o.seed * 3;
                    g.setColor(c);
                    g.fillCircle(o.x + M.cos(ang) * o.r * 0.38f, o.y + M.sin(ang) * o.r * 0.38f, o.r * 0.22f);
                }
                g.setColor(0xFFFFEB3B);
                g.fillCircle(o.x, o.y, o.r * 0.16f);
                break;
            }
            case Obstacle.CONE: {
                g.save();
                g.translate(o.x, o.y);
                g.rotate(o.angle);
                g.setColor(0xFF222222);
                g.fillRect(-o.r, -o.r, o.r, o.r);
                g.setColor(0xFFFF6D00);
                g.fillCircle(0, 0, o.r * 0.82f);
                g.setColor(0xFFFFFFFF);
                g.fillCircle(0, 0, o.r * 0.55f);
                g.setColor(0xFFFF6D00);
                g.fillCircle(0, 0, o.r * 0.35f);
                g.restore();
                break;
            }
            case Obstacle.TIRES: {
                g.setColor(0xFF1C1C1C);
                g.fillCircle(o.x, o.y, o.r);
                g.setColor(0xFF3A3A3A);
                g.fillCircle(o.x, o.y, o.r * 0.78f);
                g.setColor(0xFF1C1C1C);
                g.fillCircle(o.x, o.y, o.r * 0.52f);
                g.setColor(0xFF555555);
                g.fillCircle(o.x, o.y, o.r * 0.3f);
                g.setColor(0x33FFFFFF);
                g.setStrokeWidth(2);
                g.strokeCircle(o.x, o.y, o.r * 0.9f);
                break;
            }
            case Obstacle.CRATE: {
                g.setColor(0xFF7B5530);
                g.fillRect(o.x - o.hw, o.y - o.hh, o.x + o.hw, o.y + o.hh);
                g.setColor(0xFFB98A50);
                g.fillRect(o.x - o.hw + 4, o.y - o.hh + 4, o.x + o.hw - 4, o.y + o.hh - 4);
                g.setColor(0xFF8B6234);
                g.setStrokeWidth(3);
                for (float yy = o.y - o.hh + 12; yy < o.y + o.hh - 6; yy += 12) g.line(o.x - o.hw + 4, yy, o.x + o.hw - 4, yy);
                g.setStrokeWidth(6);
                g.line(o.x - o.hw + 6, o.y - o.hh + 6, o.x + o.hw - 6, o.y + o.hh - 6);
                break;
            }
            case Obstacle.SHELF: {
                g.setColor(M.darker(c, 0.3f));
                g.fillRoundRect(o.x - o.hw, o.y - o.hh, o.x + o.hw, o.y + o.hh, 4);
                g.setColor(c);
                g.fillRoundRect(o.x - o.hw + 6, o.y - o.hh + 6, o.x + o.hw - 6, o.y + o.hh - 6, 3);
                g.setColor(M.darker(c, 0.15f));
                g.setStrokeWidth(2);
                for (float xx = o.x - o.hw + 30; xx < o.x + o.hw - 10; xx += 30) g.line(xx, o.y - o.hh + 8, xx, o.y + o.hh - 8);
                // a few tools lying on the bench
                g.setColor(0xFF616161);
                g.fillRoundRect(o.x - o.hw * 0.6f, o.y - 6, o.x - o.hw * 0.1f, o.y + 2, 3);
                g.setColor(0xFFD32F2F);
                g.fillRoundRect(o.x - o.hw * 0.75f, o.y - 8, o.x - o.hw * 0.55f, o.y + 4, 3);
                g.setColor(0xFF1565C0);
                g.fillCircle(o.x + o.hw * 0.45f, o.y, Math.min(o.hh * 0.5f, 18));
                break;
            }
            case Obstacle.LEG: {
                g.setColor(M.darker(c, 0.35f));
                g.fillCircle(o.x, o.y, o.r);
                g.setColor(c);
                g.fillCircle(o.x - 1, o.y - 1, o.r * 0.82f);
                g.setColor(M.lighter(c, 0.25f));
                g.fillCircle(o.x - o.r * 0.25f, o.y - o.r * 0.25f, o.r * 0.35f);
                break;
            }
            case Obstacle.FRUIT: {
                g.setColor(M.darker(c, 0.25f));
                g.fillCircle(o.x, o.y, o.r);
                g.setColor(c);
                g.fillCircle(o.x - 1, o.y - 1, o.r * 0.88f);
                g.setColor(0x66FFFFFF);
                g.fillCircle(o.x - o.r * 0.35f, o.y - o.r * 0.35f, o.r * 0.25f);
                g.save();
                g.translate(o.x, o.y);
                g.rotate(o.angle);
                g.setColor(0xFF5D4037);
                g.fillCircle(0, 0, o.r * 0.12f);
                g.setColor(0xFF43A047);
                g.fillOval(o.r * 0.3f, -o.r * 0.1f, o.r * 0.3f, o.r * 0.14f);
                g.restore();
                break;
            }
            case Obstacle.GNOME: {
                g.setColor(0xFF1565C0);
                g.fillCircle(o.x, o.y, o.r);
                g.setColor(0xFFFFFFFF);
                g.fillOval(o.x, o.y + o.r * 0.35f, o.r * 0.6f, o.r * 0.45f);
                g.setColor(0xFFFFCCBC);
                g.fillCircle(o.x, o.y + o.r * 0.05f, o.r * 0.45f);
                g.setColor(0xFFD32F2F);
                g.fillCircle(o.x, o.y - o.r * 0.1f, o.r * 0.4f);
                g.setColor(0xFFEF5350);
                g.fillCircle(o.x - o.r * 0.1f, o.y - o.r * 0.18f, o.r * 0.18f);
                break;
            }
            case Obstacle.CAN: {
                g.setColor(M.darker(c, 0.3f));
                g.fillCircle(o.x, o.y, o.r);
                g.setColor(c);
                g.fillCircle(o.x, o.y, o.r * 0.85f);
                g.setColor(0xFFB0BEC5);
                g.fillCircle(o.x, o.y, o.r * 0.68f);
                g.setColor(0xFF78909C);
                g.fillCircle(o.x + o.r * 0.3f, o.y - o.r * 0.3f, o.r * 0.18f);
                g.setStrokeWidth(2);
                g.setColor(0xFF90A4AE);
                g.strokeCircle(o.x, o.y, o.r * 0.5f);
                break;
            }
            case Obstacle.ROCK: {
                g.setColor(0xFF6D6D6D);
                g.fillOval(o.x, o.y, o.r, o.r * 0.9f);
                g.setColor(0xFF8E8E8E);
                g.fillOval(o.x - o.r * 0.12f, o.y - o.r * 0.12f, o.r * 0.78f, o.r * 0.68f);
                g.setColor(0xFFAAAAAA);
                g.fillOval(o.x - o.r * 0.3f, o.y - o.r * 0.3f, o.r * 0.3f, o.r * 0.22f);
                break;
            }
            default:
                g.setColor(c);
                if (o.box) g.fillRect(o.x - o.hw, o.y - o.hh, o.x + o.hw, o.y + o.hh);
                else g.fillCircle(o.x, o.y, o.r);
                break;
        }
    }
}
