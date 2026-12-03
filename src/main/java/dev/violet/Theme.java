package dev.violet;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** Вся сложная графика один раз рисуется в текстуры, а в кадре это несколько быстрых вызовов. */
public final class Theme {
    private static final Identifier CIRCLE = Identifier.fromNamespaceAndPath("violet", "circle");
    private static final Identifier GLOW = Identifier.fromNamespaceAndPath("violet", "glow");
    private static final Identifier PATTERN = Identifier.fromNamespaceAndPath("violet", "pattern");
    private static final int CS = 48, GS = 128, PW = 440, PH = 280;
    private static boolean ready;
    private static float cachedHue = -1;
    private static int cachedRgb;

    private interface Pixel { float alpha(int x, int y); }

    private static void texture(Identifier id, int w, int h, Pixel p) {
        NativeImage img = new NativeImage(w, h, true);
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                img.setPixel(x, y, (int) (Math.max(0, Math.min(1, p.alpha(x, y))) * 255) << 24 | 0xFFFFFF);
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, img));
    }

    private static void init() {
        if (ready) return;
        ready = true;
        texture(CIRCLE, CS, CS, (x, y) -> (float) (CS / 2.0 - Math.hypot(x + 0.5 - CS / 2.0, y + 0.5 - CS / 2.0)));
        texture(GLOW, GS, GS, (x, y) -> {
            float d = (float) Math.hypot(x - GS / 2.0, y - GS / 2.0) / (GS / 2f);
            float f = Math.max(0, 1 - d);
            return f * f;
        });
        // Узор: переплетённые круги
        texture(PATTERN, PW, PH, (x, y) -> {
            float a = 0;
            for (int ox = 0; ox <= 28; ox += 28)
                for (int oy = 0; oy <= 28; oy += 28) {
                    double d = Math.hypot(x % 28 - ox, y % 28 - oy);
                    a = Math.max(a, (float) (1 - Math.abs(d - 19) / 0.9));
                }
            return a;
        });
    }

    public static int color(float sat, float bri, float alpha) {
        int rgb = java.awt.Color.HSBtoRGB(Modules.THEME.get(0) / 360f, sat, bri) & 0xFFFFFF;
        return argb(rgb, alpha);
    }
    private static int argb(int rgb, float alpha) { return Math.max(0, Math.min(255, (int) (alpha * 255))) << 24 | rgb; }
    public static int accent(float alpha) {
        float hue = Modules.THEME.get(0);
        if (hue != cachedHue) { cachedHue = hue; cachedRgb = java.awt.Color.HSBtoRGB(hue / 360f, 0.58f, 1f) & 0xFFFFFF; }
        return argb(cachedRgb, alpha);
    }
    public static int text(float alpha) { return argb(0xF6F1FF, Math.max(alpha, 0.03f)); }
    public static float speed() { return Modules.THEME.get(2); }

    private static void corner(GuiGraphics g, int x, int y, int r, int u, int v, int color) {
        g.blit(RenderPipelines.GUI_TEXTURED, CIRCLE, x, y, u, v, r, r, CS / 2, CS / 2, CS, CS, color);
    }

    public static void round(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        init();
        r = Math.min(r, Math.min(w, h) / 2);
        if (r <= 0) { g.fill(x, y, x + w, y + h, color); return; }
        corner(g, x, y, r, 0, 0, color);
        corner(g, x + w - r, y, r, CS / 2, 0, color);
        corner(g, x, y + h - r, r, 0, CS / 2, color);
        corner(g, x + w - r, y + h - r, r, CS / 2, CS / 2, color);
        g.fill(x + r, y, x + w - r, y + r, color);
        g.fill(x, y + r, x + w, y + h - r, color);
        g.fill(x + r, y + h - r, x + w - r, y + h, color);
    }

    /** «Жидкое стекло»: полупрозрачная заливка, блик сверху и тонкая светлая кромка. */
    public static void glass(GuiGraphics g, int x, int y, int w, int h, int r, float a) {
        round(g, x, y, w, h, r, color(0.6f, 0.13f, a * Modules.THEME.get(1)));
        g.fillGradient(x + 3, y + 1, x + w - 3, y + Math.min(h / 2, 40), argb(0xFFFFFF, 0.11f * a), argb(0xFFFFFF, 0));
        g.fill(x + r, y, x + w - r, y + 1, argb(0xFFFFFF, 0.38f * a));
        g.fill(x + r, y + h - 1, x + w - r, y + h, accent(0.45f * a));
    }

    public static void pattern(GuiGraphics g, int x, int y, int w, int h, float a) {
        init();
        if (Modules.THEME.is(3))
            g.blit(RenderPipelines.GUI_TEXTURED, PATTERN, x, y, 0, 0, Math.min(w, PW), Math.min(h, PH), PW, PH, accent(0.09f * a));
    }

    public static void glow(GuiGraphics g, int cx, int cy, int size, float a) {
        init();
        if (Modules.THEME.is(4))
            g.blit(RenderPipelines.GUI_TEXTURED, GLOW, cx - size / 2, cy - size / 2, 0, 0, size, size, GS, GS, GS, GS, accent(a));
    }
}
