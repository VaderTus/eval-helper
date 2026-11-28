package com.vadertus.evalhelper;

/**
 * 6 套“人民币配色”主题。每套 5 个色 + 1 个强调色，
 * 深色底由强调色调暗得到，其余颜色用于课程块等点缀。
 */
public class Themes {

    public static class Palette {
        public final String name;
        public final int accent;
        public final int[] colors;

        Palette(String name, int accent, int... colors) {
            this.name = name;
            this.accent = accent;
            this.colors = colors;
        }
    }

    public static final Palette[] ALL = {
            new Palette("赤霄承晖", 0xFFD94C5C,
                    0xFFEE4866, 0xFFF091A0, 0xFFF0C2A2, 0xFFDD6B4F, 0xFFB47096),
            new Palette("青珉叠雪", 0xFF417A64,
                    0xFF528D67, 0xFFABD4BA, 0xFFC2EDD9, 0xFF51C1C0, 0xFFCFF2F5),
            new Palette("缃荷涵秋", 0xFFAE6649,
                    0xFFDB945A, 0xFFEFB37A, 0xFFE4C2B0, 0xFFEDCF82, 0xFFCFF2F5),
            new Palette("翠微凝黛", 0xFF376375,
                    0xFF597789, 0xFF6C94B1, 0xFF94C5D1, 0xFFC0D2DD, 0xFFA0D2E3),
            new Palette("紫霭流金", 0xFF78548D,
                    0xFF7C5FA3, 0xFFB785B2, 0xFF8EBFA9, 0xFFDBBFC9, 0xFFC8AE8F),
            new Palette("青萍浮雪", 0xFF417654,
                    0xFF718457, 0xFF8FB794, 0xFFC0D09D, 0xFFE7D69A, 0xFFD5E3D4),
    };

    public static int mix(int a, int b, float t) {
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        int r = (int) (ar * (1 - t) + br * t);
        int g = (int) (ag * (1 - t) + bg * t);
        int bl = (int) (ab * (1 - t) + bb * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    public static int bg(Palette p) { return mix(p.accent, 0xFF0A0A0A, 0.60f); }

    public static int card(Palette p) { return mix(p.accent, 0xFF0A0A0A, 0.48f); }

    public static int line(Palette p) { return mix(p.accent, 0xFFFFFFFF, 0.12f); }

    public static int primary(Palette p) { return mix(p.accent, 0xFFFFFFFF, 0.28f); }

    public static int text() { return 0xFFFBF8F4; }

    public static int sub() { return 0xFFE2DAD2; }

    public static int onPrimary() { return 0xFF070707; }

    /** 课程块用色：按课程名散列取色 */
    public static int blockColor(Palette p, String key) {
        if (key == null) key = "";
        int h = 0;
        for (int i = 0; i < key.length(); i++) h = h * 31 + key.charAt(i);
        int idx = Math.abs(h) % p.colors.length;
        return p.colors[idx];
    }

    public static boolean isDark(int color) {
        int r = (color >> 16) & 0xFF, g = (color >> 8) & 0xFF, b = color & 0xFF;
        return (0.299 * r + 0.587 * g + 0.114 * b) < 150;
    }
}

