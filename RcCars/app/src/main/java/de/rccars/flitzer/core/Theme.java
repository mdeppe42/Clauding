package de.rccars.flitzer.core;

/** Colors and surface styles of a track theme. */
public final class Theme {
    public static final int ROAD_DIRT = 0;
    public static final int ROAD_GRAVEL = 1;
    public static final int ROAD_FARM = 2;
    public static final int ROAD_FELT = 3;
    public static final int ROAD_COBBLE = 4;
    public static final int ROAD_PATH = 5;
    public static final int ROAD_ASPHALT = 6;

    public static final int BARRIER_STONES = 0;
    public static final int BARRIER_BARRICADE = 1;
    public static final int BARRIER_HAY = 2;
    public static final int BARRIER_EDGING = 3;
    public static final int BARRIER_CURB = 4;
    public static final int BARRIER_IRON = 5;
    public static final int BARRIER_LOGS = 6;
    public static final int BARRIER_TIRES = 7;
    public static final int BARRIER_TUBE = 8;
    public static final int BARRIER_BRICK = 9;
    public static final int BARRIER_JERSEY = 10;
    public static final int BARRIER_PLANKS = 11;
    public static final int BARRIER_HEDGE = 12;

    public final int theme;
    // ground
    public int g1, g2, g3;
    public boolean grass, stripes;
    // road
    public int roadType;
    public int r1, r2, rEdge;
    public float edgeSoft;
    // water
    public int shallow, deep, shore;
    public int sand1, sand2, mud1, mud2, ice1, ice2;
    public boolean night;
    public int barrier;
    public int border1, border2;
    public int background;
    // effects
    public int skidRoad, skidOff, dust, dust2, sandDust;
    public boolean tracksOffroad, roadDust;

    private Theme(int theme) {
        this.theme = theme;
        shallow = 0xFF5E8F86;
        deep = 0xFF1F4E5F;
        shore = 0xFF5D5137;
        sand1 = 0xFFDCC594;
        sand2 = 0xFFC9AE78;
        mud1 = 0xFF4A3524;
        mud2 = 0xFF6B4D33;
        ice1 = 0xFFB3E5FC;
        ice2 = 0xFFE1F5FE;
        skidRoad = 0x46000000;
        skidOff = 0x50402A14;
        dust = 0xAA9C8461;
        dust2 = 0xAAB49C74;
        sandDust = 0xAAE2CFA2;
        edgeSoft = 9f;
        background = 0xFF233018;
        switch (theme) {
            case TrackDef.THEME_POND:
                g1 = 0xFF3E6B22;
                g2 = 0xFF5C8A2E;
                g3 = 0xFF86A83C;
                grass = true;
                roadType = ROAD_DIRT;
                r1 = 0xFF9C8058;
                r2 = 0xFFB8996A;
                rEdge = 0xFF6E5A3A;
                barrier = BARRIER_LOGS;
                border1 = 0xFF2E4F1A;
                border2 = 0xFF3C6522;
                tracksOffroad = true;
                roadDust = true;
                skidRoad = 0x405A4024;
                break;
            case TrackDef.THEME_SITE:
                g1 = 0xFF8C7656;
                g2 = 0xFFA58C66;
                g3 = 0xFFBBA27A;
                roadType = ROAD_GRAVEL;
                r1 = 0xFF8E8A82;
                r2 = 0xFFA9A59B;
                rEdge = 0xFF6B6358;
                edgeSoft = 6f;
                barrier = BARRIER_BARRICADE;
                border1 = 0xFF9E9E9E;
                border2 = 0xFFE0E0E0;
                shallow = 0xFF6F7A6A;
                deep = 0xFF3D4A44;
                dust = 0xAAB9A27E;
                dust2 = 0xAAC9B48F;
                tracksOffroad = true;
                roadDust = true;
                background = 0xFF5D4E3A;
                break;
            case TrackDef.THEME_FARM:
                g1 = 0xFF4F7A26;
                g2 = 0xFF6E9634;
                g3 = 0xFF9CB24A;
                grass = true;
                roadType = ROAD_FARM;
                r1 = 0xFF8A6844;
                r2 = 0xFFA7825A;
                rEdge = 0xFF5E4A2E;
                edgeSoft = 11f;
                barrier = BARRIER_HAY;
                border1 = 0xFF7A5A36;
                border2 = 0xFFA07A4C;
                shallow = 0xFF6A8A70;
                tracksOffroad = true;
                roadDust = true;
                skidRoad = 0x40503418;
                break;
            case TrackDef.THEME_YARD:
                g1 = 0xFF4C8A2A;
                g2 = 0xFF65A136;
                g3 = 0xFF8BBE4A;
                grass = true;
                stripes = true;
                roadType = ROAD_PATH;
                r1 = 0xFFB9B2A4;
                r2 = 0xFFD3CCBC;
                rEdge = 0xFF8C8576;
                edgeSoft = 2.5f;
                barrier = BARRIER_BRICK;
                border1 = 0xFF8D6E4F;
                border2 = 0xFFB08B62;
                shallow = 0xFF7FC8E0;
                deep = 0xFF3A8FB7;
                dust = 0xAAD8D0BE;
                dust2 = 0xAAE6DFCF;
                break;
            case TrackDef.THEME_GOLF:
                g1 = 0xFF3F7A2C;
                g2 = 0xFF55913A;
                g3 = 0xFF73A84A;
                grass = true;
                roadType = ROAD_FELT;
                r1 = 0xFF2E9E46;
                r2 = 0xFF38B052;
                rEdge = 0xFFEDEDE6;
                edgeSoft = 1.5f;
                barrier = BARRIER_CURB;
                border1 = 0xFF2F5E22;
                border2 = 0xFF3F7A2C;
                shallow = 0xFF4FB3D9;
                deep = 0xFF1E6FA8;
                skidRoad = 0x30000000;
                dust = 0xAA9CCC65;
                dust2 = 0xAAC5E1A5;
                background = 0xFF2A4A1E;
                break;
            case TrackDef.THEME_CIRCUIT:
                g1 = 0xFF3F7D2A;
                g2 = 0xFF4F9234;
                g3 = 0xFF6CA844;
                grass = true;
                stripes = true;
                roadType = ROAD_ASPHALT;
                r1 = 0xFF55585C;
                r2 = 0xFF63666B;
                rEdge = 0xFFF2F2F2;
                edgeSoft = 1.5f;
                barrier = BARRIER_TIRES;
                border1 = 0xFF8E9399;
                border2 = 0xFFC9CDD2;
                shallow = 0xFF5FA8C8;
                deep = 0xFF2A6F96;
                sand1 = 0xFFCDBB96;
                sand2 = 0xFFB8A47C;
                skidRoad = 0x52000000;
                dust = 0xAA9E9A8E;
                dust2 = 0xAABDB8AC;
                background = 0xFF2C4A1E;
                break;
            case TrackDef.THEME_ARENA:
                g1 = 0xFF7A5A3C;
                g2 = 0xFF8E6A47;
                g3 = 0xFFA27C55;
                roadType = ROAD_DIRT;
                r1 = 0xFF6E4E33;
                r2 = 0xFF86603F;
                rEdge = 0xFF4E3826;
                edgeSoft = 7f;
                barrier = BARRIER_TIRES;
                border1 = 0xFF3A3F46;
                border2 = 0xFF5A616B;
                shallow = 0xFF6B6A55;
                deep = 0xFF3B3A2E;
                mud1 = 0xFF3E2C1D;
                mud2 = 0xFF5A4029;
                dust = 0xAA8A6A4A;
                dust2 = 0xAAA6845E;
                tracksOffroad = true;
                roadDust = true;
                skidRoad = 0x483A2414;
                background = 0xFF2A2420;
                break;
            default: // haunted
                g1 = 0xFF2A3326;
                g2 = 0xFF3B4532;
                g3 = 0xFF55573E;
                grass = true;
                roadType = ROAD_COBBLE;
                r1 = 0xFF5E5F66;
                r2 = 0xFF7A7B82;
                rEdge = 0xFF2E2A26;
                edgeSoft = 3f;
                night = true;
                barrier = BARRIER_STONES;
                border1 = 0xFF4E4A48;
                border2 = 0xFF6E6A66;
                shallow = 0xFF3E4F55;
                deep = 0xFF162229;
                ice1 = 0xFF7CFF5A;
                ice2 = 0xFFB8FF8F;
                skidRoad = 0x40000000;
                skidOff = 0x50201810;
                dust = 0xAA6E6A5E;
                dust2 = 0xAA8A8474;
                tracksOffroad = true;
                background = 0xFF10140F;
                break;
        }
    }

    private static final Theme[] ALL = new Theme[TrackDef.THEMES];

    public static synchronized Theme of(int theme) {
        int t = M.clamp(theme, 0, TrackDef.THEMES - 1);
        if (ALL[t] == null) ALL[t] = new Theme(t);
        return ALL[t];
    }
}
