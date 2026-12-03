package dev.violet;

import net.minecraft.client.gui.GuiGraphics;

/** Адаптивное свечение под мышкой, волны от клика и частицы в фоне меню. */
final class Effects {
    private final float[] tx = new float[7], ty = new float[7];
    private boolean started;
    private float speed, hoverX, hoverY;
    private long clickTime;

    void click(double x, double y) { hoverX = (float) x; hoverY = (float) y; clickTime = System.currentTimeMillis(); }

    void background(GuiGraphics g, int width, int height, float alpha) {
        int kind = Modules.THEME.settings.get(12).index();
        if (kind == 0) return;
        double t = System.currentTimeMillis() / 1000.0 * Theme.speed();
        for (int i = 0; i < 36; i++) {
            double seed = i * 97.13;
            double fall = (t * (12 + i % 5 * 5) + seed * 7) % (height + 20);
            int x = (int) ((seed * 13 + Math.sin(t + i) * 14) % width);
            int y = (int) (kind == 2 ? height + 10 - fall : fall - 10);
            int size = kind == 3 ? 10 + i % 4 * 5 : 5 + i % 3 * 2;
            Theme.glow(g, x, y, size, size, kind == 3 ? Theme.rainbow(i / 36f, 0.7f * alpha) : Theme.accent(0.8f * alpha));
        }
    }

    void cursor(GuiGraphics g, int mx, int my, float dt, boolean overPanel, float alpha) {
        int style = Modules.THEME.settings.get(9).index();
        if (!Modules.THEME.is(4)) return;
        if (!started) { started = true; java.util.Arrays.fill(tx, mx); java.util.Arrays.fill(ty, my); }
        float vx = mx - tx[0], vy = my - ty[0];
        speed += ((float) Math.hypot(vx, vy) - speed) * Math.min(1, dt * 8);
        float px = mx, py = my;
        for (int i = 0; i < tx.length; i++) {
            float k = Math.min(1, dt * (22 - i * 2.4f));
            tx[i] += (px - tx[i]) * k; ty[i] += (py - ty[i]) * k;
            px = tx[i]; py = ty[i];
        }
        float scale = Modules.THEME.get(10), power = Modules.THEME.get(11) * alpha;
        float pulse = 1 + 0.07f * (float) Math.sin(System.currentTimeMillis() / 320.0);
        int base = (int) ((overPanel ? 105 : 150) * scale * pulse);
        int stretchX = (int) Math.min(80, Math.abs(vx) * 2.2f), stretchY = (int) Math.min(80, Math.abs(vy) * 2.2f);
        if (style == 2) {
            for (int i = tx.length - 1; i >= 0; i--) {
                int s = (int) ((70 - i * 7) * scale);
                Theme.glow(g, (int) tx[i], (int) ty[i], s, s, Theme.rainbow(i * 0.09f, power * 0.7f));
            }
        } else {
            Theme.glow(g, (int) tx[1], (int) ty[1], base + stretchX, base + stretchY, Theme.accent(power));
            Theme.glow(g, mx, my, (int) (36 * scale + speed), (int) (36 * scale + speed), Theme.text(power * 0.5f));
            if (style == 1) Theme.ring(g, (int) tx[2], (int) ty[2], (int) (26 * scale + speed * 1.5f), Theme.accent(power));
        }
        float age = (System.currentTimeMillis() - clickTime) / 450f;
        if (age < 1) Theme.ring(g, (int) hoverX, (int) hoverY, (int) (10 + age * 110), Theme.accent((1 - age) * alpha));
    }
}
