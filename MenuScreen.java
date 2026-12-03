package dev.violet;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class MenuScreen extends Screen {
    private static final int SIDE = 104, ROW = 24, SUB = 20;
    private static Module.Category selected = Module.Category.COMBAT;
    private float open, scroll, shownScroll, marker = -1;
    private final Effects effects = new Effects();
    private String hint = "";
    private long last = System.nanoTime();
    private Module.Setting sliding;
    private Module dragging;
    private int dragX, dragY;

    public MenuScreen() { super(Component.literal("Violet")); }

    private int pw() { return Math.min(420, width - 16); }
    private int ph() { return Math.min(260, height - 16); }
    private int px() { return (width - pw()) / 2 + (animation() == 2 ? (int) ((ease() - 1) * 60) : 0); }
    private int py() { return (height - ph()) / 2 + (animation() == 0 ? (int) ((1 - ease()) * 28) : 0); }
    private float ease() { return 1 - (1 - open) * (1 - open) * (1 - open); }
    private static int animation() { return Modules.THEME.settings.get(13).index(); }
    private int listX() { return px() + SIDE + 8; }
    private int listY() { return py() + 30; }
    private int listW() { return pw() - SIDE - 16; }
    private int listH() { return ph() - 38; }

    private int contentHeight() {
        int h = 0;
        for (Module m : Modules.ALL) if (m.category == selected) h += ROW + 4 + extra(m);
        return h;
    }

    private static int extra(Module m) { return Math.round(m.open * m.settings.size() * SUB); }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float delta) { }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - last) / 1e9f) * Theme.speed();
        hint = "";
        last = now;
        open = Math.min(1f, open + dt * 4f);
        float k = Math.min(1f, dt * 14f);

        g.fill(0, 0, width, height, Theme.color(0.8f, 0.08f, 0.35f * open));
        if (minecraft.player != null) VioletClient.drawHud(g);
        effects.background(g, width, height, open);
        int x = px(), y = py(), w = pw(), h = ph();
        boolean over = inside(mx, my, x, y, w, h);
        boolean zoomed = animation() == 1 && open < 1;
        if (zoomed) {
            float sc = 0.85f + 0.15f * ease();
            g.pose().pushMatrix();
            g.pose().translate(width / 2f, height / 2f);
            g.pose().scale(sc, sc);
            g.pose().translate(-width / 2f, -height / 2f);
        }
        if (!over) effects.cursor(g, mx, my, dt, false, open);
        Theme.glass(g, x, y, w, h, 12, open);
        Theme.pattern(g, x + 6, y + 6, w - 12, h - 12, open);
        if (over) {
            g.enableScissor(x + 3, y + 3, x + w - 3, y + h - 3);
            effects.cursor(g, mx, my, dt, true, open);
            g.disableScissor();
        }
        g.fill(x + SIDE, y + 10, x + SIDE + 1, y + h - 10, Theme.accent(0.3f * open));
        g.drawString(font, "✦ VIOLET", x + 14, y + 13, Modules.THEME.is(5) ? Theme.rainbow(0, Math.max(open, 0.03f)) : Theme.accent(Math.max(open, 0.03f)), true);

        int i = 0;
        float target = selected.ordinal() * 24;
        marker = marker < 0 ? target : marker + (target - marker) * k;
        Theme.round(g, x + 8, y + 34 + (int) marker, SIDE - 16, 20, 5, Theme.accent(0.35f * open));
        for (Module.Category c : Module.Category.values()) {
            g.drawString(font, c.title, x + 16, y + 40 + i++ * 24, Theme.text(c == selected ? open : 0.6f * open), false);
        }

        g.drawString(font, selected.title, listX() + 4, y + 12, Theme.text(open), true);
        scroll = Math.max(0, Math.min(scroll, Math.max(0, contentHeight() - listH())));
        shownScroll += (scroll - shownScroll) * k;
        g.enableScissor(listX(), listY(), listX() + listW(), listY() + listH());
        int ry = listY() - Math.round(shownScroll);
        for (Module m : Modules.ALL) {
            if (m.category != selected) continue;
            m.anim += ((m.enabled ? 1 : 0) - m.anim) * k;
            m.open += ((m.expanded ? 1 : 0) - m.open) * k;
            if (Math.abs(m.open - (m.expanded ? 1 : 0)) < 0.02f) m.open = m.expanded ? 1 : 0;
            m.hover += ((inside(mx, my, listX(), ry, listW(), ROW) ? 1 : 0) - m.hover) * k;
            int full = ROW + extra(m);
            if (inside(mx, my, listX(), ry, listW(), ROW) && my >= listY() && my < listY() + listH()) hint = m.info;
            if (ry + full >= listY() && ry <= listY() + listH()) {
                Theme.round(g, listX(), ry, listW(), full, 8, ((int) ((0.07f + 0.08f * m.hover) * open * 255) << 24) | 0xFFFFFF);
                if (m.anim > 0.03f) Theme.round(g, listX() + 3, ry + 6, 2, ROW - 12, 1, Theme.accent(m.anim * open));
                g.drawString(font, m.name, listX() + 11, ry + 8, Theme.text(open), false);
                if (!m.settings.isEmpty()) g.drawString(font, m.expanded ? "▲" : "▼", listX() + listW() - 46, ry + 8, Theme.text(0.5f * open), false);
                if (m != Modules.THEME) pill(g, listX() + listW() - 30, ry + 6, m.anim);
                if (m.open > 0) {
                    g.enableScissor(listX(), ry + ROW, listX() + listW(), ry + full);
                    int sy = ry + ROW;
                    for (Module.Setting s : m.settings) {
                        g.drawString(font, s.name, listX() + 16, sy + 6, Theme.text(0.8f * open), false);
                        if (s.options != null) {
                            String v = "‹ " + s.options[s.index()] + " ›";
                            g.drawString(font, v, listX() + listW() - 10 - font.width(v), sy + 6, Theme.accent(open), false);
                        } else if (s.toggle) {
                            pill(g, listX() + listW() - 30, sy + 3, s.value);
                        } else {
                            int sx = sliderX(), sw = sliderW();
                            float f = (s.value - s.min) / (s.max - s.min);
                            Theme.round(g, sx, sy + 8, sw, 4, 2, 0x44FFFFFF);
                            Theme.round(g, sx, sy + 8, Math.max(4, (int) (sw * f)), 4, 2, Theme.accent(open));
                            Theme.round(g, sx + (int) (sw * f) - 4, sy + 6, 8, 8, 4, Theme.text(open));
                            String v = s.max <= 3 ? String.format("%.2f", s.value) : String.valueOf(Math.round(s.value));
                            g.drawString(font, v, sx + sw + 8, sy + 6, Theme.text(open), false);
                        }
                        sy += SUB;
                    }
                    g.disableScissor();
                }
            }
            ry += full + 4;
        }
        g.disableScissor();
        if (zoomed) g.pose().popMatrix();
        g.drawCenteredString(font, hint.isEmpty() ? "ЛКМ — вкл · ПКМ — настройки · HUD двигается в чате (T)" : hint, width / 2, height - 10, Theme.text(0.75f * open));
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
        effects.click(mx, my);
        int x = px(), y = py();
        int i = 0;
        for (Module.Category c : Module.Category.values()) {
            if (inside(mx, my, x + 8, y + 34 + i++ * 24, SIDE - 16, 20)) { selected = c; scroll = shownScroll = 0; return true; }
        }
        if (inside(mx, my, listX(), listY(), listW(), listH())) {
            int ry = listY() - Math.round(shownScroll);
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
                        if (s.options != null) s.value = (s.index() + (event.button() == 1 ? s.options.length - 1 : 1)) % s.options.length;
                        else if (s.toggle) s.value = s.on() ? 0 : 1;
                        else if (mx >= sliderX() - 4 && mx <= sliderX() + sliderW() + 4) { sliding = s; slide(mx); }
                        return true;
                    }
                    sy += SUB;
                }
                ry += ROW + extra(m) + 4;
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
