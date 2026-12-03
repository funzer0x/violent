package dev.violet;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class MenuScreen extends Screen {
    private static final int SIDE = 104, ROW = 24, SUB = 20;
    private static Module.Category selected = Module.Category.COMBAT;
    private float open, scroll, marker = -1;
    private long last = System.nanoTime();
    private Module.Setting sliding;
    private Module dragging;
    private int dragX, dragY;

    public MenuScreen() { super(Component.literal("Violet")); }

    private int pw() { return Math.min(420, width - 16); }
    private int ph() { return Math.min(260, height - 16); }
    private int px() { return (width - pw()) / 2; }
    private int py() { float e = 1 - (1 - open) * (1 - open) * (1 - open); return (height - ph()) / 2 + (int) ((1 - e) * 24); }
    private int listX() { return px() + SIDE + 8; }
    private int listY() { return py() + 30; }
    private int listW() { return pw() - SIDE - 16; }
    private int listH() { return ph() - 38; }

    private int contentHeight() {
        int h = 0;
        for (Module m : Modules.ALL) if (m.category == selected) h += ROW + 4 + (m.expanded ? m.settings.size() * SUB : 0);
        return h;
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float delta) { }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - last) / 1e9f) * Theme.speed();
        last = now;
        open = Math.min(1f, open + dt * 4f);
        float k = Math.min(1f, dt * 14f);

        g.fill(0, 0, width, height, Theme.color(0.8f, 0.08f, 0.55f * open));
        if (minecraft.player != null) VioletClient.drawHud(g);

        int x = px(), y = py(), w = pw(), h = ph();
        Theme.round(g, x - 1, y - 1, w + 2, h + 2, 9, Theme.accent(0.45f * open));
        Theme.round(g, x, y, w, h, 8, Theme.panel(open));
        Theme.pattern(g, x, y, w, h, open);
        g.fill(x + SIDE, y + 8, x + SIDE + 1, y + h - 8, Theme.accent(0.3f * open));
        g.drawString(font, "✦ VIOLET", x + 14, y + 12, Theme.accent(Math.max(open, 0.02f)), true);
        Theme.line(g, x + 12, y + 25, SIDE - 24, open);

        int i = 0;
        float target = selected.ordinal() * 24;
        marker = marker < 0 ? target : marker + (target - marker) * k;
        Theme.round(g, x + 8, y + 34 + (int) marker, SIDE - 16, 20, 5, Theme.accent(0.35f * open));
        for (Module.Category c : Module.Category.values()) {
            g.drawString(font, c.title, x + 16, y + 40 + i++ * 24, Theme.text(c == selected ? open : 0.6f * open), false);
        }

        g.drawString(font, selected.title, listX() + 4, y + 12, Theme.text(open), true);
        scroll = Math.max(0, Math.min(scroll, Math.max(0, contentHeight() - listH())));
        g.enableScissor(listX(), listY(), listX() + listW(), listY() + listH());
        int ry = listY() - (int) scroll;
        for (Module m : Modules.ALL) {
            if (m.category != selected) continue;
            m.anim += ((m.enabled ? 1 : 0) - m.anim) * k;
            boolean hover = inside(mx, my, listX(), ry, listW(), ROW);
            int full = ROW + (m.expanded ? m.settings.size() * SUB : 0);
            Theme.round(g, listX(), ry, listW(), full, 6, Theme.color(0.5f, hover ? 0.28f : 0.2f, 0.9f * open));
            g.drawString(font, m.name, listX() + 9, ry + 8, Theme.text(open), false);
            if (!m.settings.isEmpty()) g.drawString(font, m.expanded ? "▲" : "▼", listX() + listW() - 46, ry + 8, Theme.text(0.5f * open), false);
            if (m != Modules.THEME) pill(g, listX() + listW() - 30, ry + 6, m.anim);
            int sy = ry + ROW;
            if (m.expanded) for (Module.Setting s : m.settings) {
                g.drawString(font, s.name, listX() + 16, sy + 5, Theme.text(0.75f * open), false);
                if (s.toggle) {
                    pill(g, listX() + listW() - 30, sy + 3, s.value);
                } else {
                    int sx = sliderX(), sw = sliderW();
                    float f = (s.value - s.min) / (s.max - s.min);
                    Theme.round(g, sx, sy + 8, sw, 4, 2, 0x55FFFFFF);
                    Theme.round(g, sx, sy + 8, Math.max(4, (int) (sw * f)), 4, 2, Theme.accent(open));
                    Theme.round(g, sx + (int) (sw * f) - 3, sy + 6, 7, 8, 3, Theme.text(open));
                    String v = s.max <= 3 ? String.format("%.2f", s.value) : String.valueOf(Math.round(s.value));
                    g.drawString(font, v, sx + sw + 8, sy + 6, Theme.text(open), false);
                }
                sy += SUB;
            }
            ry += full + 4;
        }
        g.disableScissor();
        g.drawCenteredString(font, "ЛКМ — вкл/выкл · ПКМ — настройки · элементы HUD можно перетаскивать", width / 2, height - 10, Theme.text(0.55f * open));
    }

    private int sliderW() { return Math.max(40, listW() / 3); }
    private int sliderX() { return listX() + listW() - sliderW() - 38; }

    private void pill(GuiGraphics g, int x, int y, float a) {
        Theme.round(g, x, y, 22, 12, 6, 0x66FFFFFF);
        if (a > 0.02f) Theme.round(g, x, y, 22, 12, 6, Theme.accent(a));
        Theme.round(g, x + 2 + (int) (10 * a), y + 2, 8, 8, 4, 0xFFFFFFFF);
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void slide(double mx) {
        float f = (float) Math.max(0, Math.min(1, (mx - sliderX()) / sliderW()));
        sliding.value = sliding.min + f * (sliding.max - sliding.min);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        double mx = event.x(), my = event.y();
        int x = px(), y = py();
        int i = 0;
        for (Module.Category c : Module.Category.values()) {
            if (inside(mx, my, x + 8, y + 34 + i++ * 24, SIDE - 16, 20)) { selected = c; scroll = 0; return true; }
        }
        if (inside(mx, my, listX(), listY(), listW(), listH())) {
            int ry = listY() - (int) scroll;
            for (Module m : Modules.ALL) {
                if (m.category != selected) continue;
                if (inside(mx, my, listX(), ry, listW(), ROW)) {
                    boolean arrow = !m.settings.isEmpty() && inside(mx, my, listX() + listW() - 52, ry, 18, ROW);
                    if (event.button() == 1 || arrow || m == Modules.THEME) m.expanded = !m.expanded && !m.settings.isEmpty();
                    else if (event.button() == 0) m.enabled = !m.enabled;
                    return true;
                }
                int sy = ry + ROW;
                if (m.expanded) for (Module.Setting s : m.settings) {
                    if (inside(mx, my, listX(), sy, listW(), SUB)) {
                        if (s.toggle) s.value = s.on() ? 0 : 1;
                        else if (mx >= sliderX() - 4 && mx <= sliderX() + sliderW() + 4) { sliding = s; slide(mx); }
                        return true;
                    }
                    sy += SUB;
                }
                ry = sy + 4;
            }
            return true;
        }
        if (minecraft.player != null && !inside(mx, my, x, y, pw(), ph())) {
            for (Module m : Modules.ALL) {
                if (m.hud != null && m.enabled && inside(mx, my, m.x, m.y, m.w, m.h)) {
                    dragging = m; dragX = (int) mx - m.x; dragY = (int) my - m.y;
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubled);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (sliding != null) { slide(event.x()); return true; }
        if (dragging != null) {
            dragging.x = Math.max(0, Math.min(width - dragging.w, (int) event.x() - dragX));
            dragging.y = Math.max(0, Math.min(height - dragging.h, (int) event.y() - dragY));
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        sliding = null; dragging = null;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        scroll -= (float) vertical * 18;
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (VioletClient.menuKey.matches(event)) { onClose(); return true; }
        return super.keyPressed(event);
    }

    @Override
    public void removed() { Config.save(); }
}
