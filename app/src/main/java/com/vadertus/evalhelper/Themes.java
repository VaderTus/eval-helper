package com.vadertus.evalhelper;

/**
 * 最终配色：1 元（青萍浮雪）+ 50 元（青珉叠雪）合并，共 12 色。
 * 课程块 = 同色 20% 透明底 + 同色提亮字（不是白底黑字）。
 */
public class Themes {

    public static final int[] COURSE = {
            0xFF718457, 0xFF8FB794, 0xFFC0D09D, 0xFFE7D69A, 0xFFD5E3D4, 0xFF417654,
            0xFF528D67, 0xFFABD4BA, 0xFFC2EDD9, 0xFF51C1C0, 0xFFCFF2F5, 0xFF417A64
    };

    public static int bg() { return 0xFFEFF5EC; }

    public static int card() { return 0xFFFFFFFF; }

    public static int line() { return 0xFFDCE7DA; }

    public static int text() { return 0xFF1B2A21; }

    public static int sub() { return 0xFF6E8578; }

    public static int primary() { return 0xFF2E6B4C; }

    public static int onPrimary() { return 0xFFFFFFFF; }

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

    /** 块的底色：同色，20% 透明 */
    public static int blockBg(int base) {
        return mix(0xFFFFFFFF, base, 0.62f);
    }

    /** 块的字色：同色提亮，保证深底上看得清 */
    public static int blockInk(int base) {
        return mix(base, 0xFF000000, 0.58f);
    }

    /** 详情弹窗底色：深底 + 一点课程色 */
    public static int dialogBg(int base) {
        return mix(0xFFFFFFFF, base, 0.18f);
    }
}


