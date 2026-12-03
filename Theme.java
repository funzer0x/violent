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
    private static final Identifier RING = Identifier.fromNamespaceAndPath("violet", "ring");
    private static final Identifier[] PATTERNS = new Identifier[5];
    private static final int CS = 48, GS = 128, PW = 440, PH = 280;
    private static boolean ready;
    private static float cachedHue = -1;
    private static int cachedRgb;

    public static float hue() {
        if (!Modules.THEME.is(5)) return Modules.THEME.get(0);
        return (System.currentTimeMillis() % 360000L) / 1000f * 36f * Modules.THEME.get(6) % 360f;
    }
    public static int rainbow(float offset, float alpha) {
        float h = (System.currentTimeMillis() % 100000L) / 4000f * Modules.THEME.get(6) + offset;
        return argb(java.awt.Color.HSBtoRGB(h, 0.6f, 1f) & 0xFFFFFF, alpha);
    }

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
        texture(RING, GS, GS, (x, y) -> {
            float d = (float) Math.hypot(x - GS / 2.0, y - GS / 2.0) / (GS / 2f);
            return Math.max(0, 1 - Math.abs(d - 0.82f) / 0.12f);
        });
    }

    /** Узоры создаются по одному, только когда выбраны. */
    private static Identifier patternTexture(int style) {
        if (PATTERNS[style] == null) {
            PATTERNS[style] = Identifier.fromNamespaceAndPath("violet", "pattern" + style);
            texture(PATTERNS[style], PW, PH, (x, y) -> switch (style) {
                case 0 -> {
                    float a = 0;
                    for (int ox = 0; ox <= 28; ox += 28)
                        for (int oy = 0; oy <= 28; oy += 28)
                            a = Math.max(a, (float) (1 - Math.abs(Math.hypot(x % 28 - ox, y % 28 - oy) - 19) / 0.9));
                    yield a;
                }
                case 1 -> (x + y) % 20 == 0 || Math.floorMod(x - y, 20) == 0 ? 0.9f : 0;
                case 2 -> (float) (1.8 - Math.hypot(x % 14 - 7, y % 14 - 7));
                case 3 -> {
                    int dx = Math.abs(x % 26 - 13), dy = Math.abs(y % 26 - 13);
                    yield (dx == 0 && dy < 6) || (dy == 0 && dx < 6) || (dx == dy && dx < 3) ? 1f : 0;
                }
                default -> (float) (1 - Math.abs((y + Math.sin(x / 14.0) * 6) % 18 - 9) / 0.9);
            });
        }
        return PATTERNS[style];
    }

    public static int color(float sat, float bri, float alpha) {
        int rgb = java.awt.Color.HSBtoRGB(hue() / 360f, sat, bri) & 0xFFFFFF;
        return argb(rgb, alpha);
    }
    private static int argb(int rgb, float alpha) { return Math.max(0, Math.min(255, (int) (alpha * 255))) << 24 | rgb; }
    public static int accent(float alpha) {
        float hue = hue();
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
        if (!Modules.THEME.is(3)) return;
        g.blit(RenderPipelines.GUI_TEXTURED, patternTexture(Modules.THEME.settings.get(7).index()),
               x, y, 0, 0, Math.min(w, PW), Math.min(h, PH), PW, PH, accent(Modules.THEME.get(8) * a));
    }

    public static void glow(GuiGraphics g, int cx, int cy, int w, int h, int color) {
        init();
        g.blit(RenderPipelines.GUI_TEXTURED, GLOW, cx - w / 2, cy - h / 2, 0, 0, w, h, GS, GS, GS, GS, color);
    }

    public static void ring(GuiGraphics g, int cx, int cy, int size, int color) {
        init();
        g.blit(RenderPipelines.GUI_TEXTURED, RING, cx - size / 2, cy - size / 2, 0, 0, size, size, GS, GS, GS, GS, color);
    }
}
