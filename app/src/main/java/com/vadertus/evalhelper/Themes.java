package com.vadertus.evalhelper;

/**
 * 最终配色：1 元（青萍浮雪）与 50 元（青珉叠雪）合并，共 12 色。
 * 课程块用浅色底（同色提亮）+ 深色字（同色压深），保持同一色相。
 */
public class Themes {

    public static final int[] COURSE = {
            0xFF718457, 0xFF8FB794, 0xFFC0D09D, 0xFFE7D69A, 0xFFD5E3D4, 0xFF417654,
            0xFF528D67, 0xFFABD4BA, 0xFFC2EDD9, 0xFF51C1C0, 0xFFCFF2F5, 0xFF417A64
    };

    public static int bg() { return 0xFF0F1A15; }

    public static int card() { return 0xFF18271F; }

    public static int line() { return 0xFF2B4335; }

    public static int text() { return 0xFFEEF5F0; }

    public static int sub() { return 0xFF9DB8A8; }

    public static int primary() { return 0xFF8FE3C4; }

    public static int onPrimary() { return 0xFF0B1510; }

    public static int mix(int a, int b, float t) {
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        int r = (int) (ar * (1 - t) + br * t);
        int g = (int) (ag * (1 - t) + bg * t);
        int bl = (int) (ab * (1 - t) + bb * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    /** 同一门课永远同一个颜色：按课程编号散列 */
    public static int baseOf(String key) {
        if (key == null || key.isEmpty()) key = "?";
        int h = 0;
        for (int i = 0; i < key.length(); i++) h = h * 31 + key.charAt(i);
        return COURSE[Math.abs(h) % COURSE.length];
    }

    /** 块的底色：同色提亮 */
    public static int blockBg(int base) { return mix(base, 0xFFFFFFFF, 0.74f); }

    /** 块的字色：同色压深 */
    public static int blockInk(int base) { return mix(base, 0xFF000000, 0.45f); }
}
