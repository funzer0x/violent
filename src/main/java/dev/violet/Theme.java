package dev.violet;

import net.minecraft.client.gui.GuiGraphics;

public final class Theme {
    public static float hue() { return Modules.THEME.get(0) / 360f; }
    public static float speed() { return Modules.THEME.get(2); }

    public static int color(float sat, float bri, float alpha) {
        int rgb = java.awt.Color.HSBtoRGB(hue(), sat, bri) & 0xFFFFFF;
        int a = Math.max(0, Math.min(255, (int) (alpha * 255)));
        return a << 24 | rgb;
    }
    public static int accent(float alpha) { return color(0.62f, 1f, alpha); }
    public static int panel(float alpha) { return color(0.55f, 0.11f, alpha * Modules.THEME.get(1)); }
    public static int text(float alpha) { return color(0.06f, 1f, Math.max(alpha, 0.02f)); }

    /** Прямоугольник со скруглёнными углами. */
    public static void round(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        g.fill(x, y + r, x + w, y + h - r, color);
        for (int i = 0; i < r; i++) {
            double d = r - i - 0.5;
            int cut = (int) Math.round(r - Math.sqrt(r * r - d * d));
            g.fill(x + cut, y + i, x + w - cut, y + i + 1, color);
            g.fill(x + cut, y + h - i - 1, x + w - cut, y + h - i, color);
        }
    }

    /** Плывущий узор из ромбов. */
    public static void pattern(GuiGraphics g, int x, int y, int w, int h, float alpha) {
        if (!Modules.THEME.is(3)) return;
        double t = System.currentTimeMillis() / 1000.0 * speed();
        for (int py = 10, row = 0; py < h - 6; py += 18, row++) {
            for (int px = 10 + (row % 2) * 9; px < w - 6; px += 18) {
                float wave = (float) (0.5 + 0.5 * Math.sin(t * 1.6 + (px + py) * 0.035));
                int c = accent(alpha * (0.04f + 0.13f * wave));
                int cx = x + px, cy = y + py;
                for (int i = -3; i <= 3; i++) {
                    int half = 3 - Math.abs(i);
                    g.fill(cx - half, cy + i, cx - half + 1, cy + i + 1, c);
                    if (half > 0) g.fill(cx + half, cy + i, cx + half + 1, cy + i + 1, c);
                }
            }
        }
    }

    /** Переливающаяся полоска акцента. */
    public static void line(GuiGraphics g, int x, int y, int w, float alpha) {
        double t = System.currentTimeMillis() / 600.0 * speed();
        for (int i = 0; i < w; i += 2) {
            float b = (float) (0.75 + 0.25 * Math.sin(t - i * 0.06));
            g.fill(x + i, y, x + Math.min(i + 2, w), y + 1, color(0.65f, b, alpha));
        }
    }
}
