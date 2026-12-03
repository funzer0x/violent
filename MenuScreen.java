package dev.violet;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Меню: разделы слева, карточки модулей в сетке, выдвижная панель настроек и поиск. */
public class MenuScreen extends Screen {
    private static final int SIDE = 108, HEAD = 32, CARD = 34, GAP = 5, SET = 28;
    private static Module.Category selected = Module.Category.COMBAT;
    private final Effects effects = new Effects();
    private float open, scroll, shownScroll, setScroll, marker = -1, drawer, appear;
    private long last = System.nanoTime();
    private String search = "", hint = "";
    private Module focus;
    private Module.Setting sliding;
    private Module dragging;
    private int dragX, dragY;

    public MenuScreen() { super(Component.literal("Violet")); }

    private static int animation() { return Modules.THEME.settings.get(13).index(); }
    private float ease() { return 1 - (1 - open) * (1 - open) * (1 - open); }
    private int pw() { return Math.min(560, width - 12); }
    private int ph() { return Math.min(320, height - 22); }
    private int px() { return (width - pw()) / 2 + (animation() == 2 ? (int) ((ease() - 1) * 60) : 0); }
    private int py() { return (height - ph()) / 2 - 5 + (animation() == 0 ? (int) ((1 - ease()) * 28) : 0); }
    private int drawerW() { return Math.min(180, (pw() - SIDE) / 2); }
    private int listX() { return px() + SIDE + 7; }
    private int listY() { return py() + HEAD; }
    private int listW() { return pw() - SIDE - 14 - Math.round(drawer * (drawerW() + 4)); }
    private int listH() { return ph() - HEAD - 7; }
    private int cols() { return Math.max(1, listW() / 120); }
    private int cardW() { return (listW() - GAP * (cols() - 1)) / cols(); }
    private int drawerX() { return px() + pw() - 7 - Math.round(drawer * drawerW()); }
    private int searchW() { return Math.min(140, (pw() - SIDE) / 2); }
    private int sideRow() { return Math.min(26, (ph() - 36) / Module.Category.values().length); }

    private List<Module> visible() {
        List<Module> out = new ArrayList<>();
        String q = search.toLowerCase();
        for (Module m : Modules.ALL) if (q.isEmpty() ? m.category == selected : m.name.toLowerCase().contains(q)) out.add(m);
        return out;
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics g, int mx, int my, float delta) { }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - last) / 1e9f) * Theme.speed();
        last = now;
        open = Math.min(1f, open + dt * 4f);
        appear = Math.min(1f, appear + dt * 3.5f);
        float k = Math.min(1f, dt * 14f);
        drawer += ((focus != null ? 1 : 0) - drawer) * k;
        hint = "";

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
        Theme.glass(g, x, y, w, h, 14, open);
        Theme.pattern(g, x + 7, y + 7, w - 14, h - 14, open);
        if (over) {
            g.enableScissor(x + 3, y + 3, x + w - 3, y + h - 3);
            effects.cursor(g, mx, my, dt, true, open);
            g.disableScissor();
        }
        sidebar(g, mx, my, k);
        header(g);
        cards(g, mx, my, k);
        if (drawer > 0.02f && focus != null) settings(g);
        if (zoomed) g.pose().popMatrix();
        g.drawCenteredString(font, hint.isEmpty() ? "ЛКМ — вкл · ПКМ — настройки · печатай для поиска · HUD двигается в чате (T)" : hint,
                width / 2, height - 10, Theme.text(0.75f * open));
    }

    private void sidebar(GuiGraphics g, int mx, int my, float k) {
        int x = px(), y = py(), row = sideRow();
        Theme.round(g, x + 5, y + 5, SIDE - 7, ph() - 10, 11, 0x33000000);
        g.drawString(font, "✦ VIOLET", x + 18, y + 13, Modules.THEME.is(5) ? Theme.rainbow(0, 1) : Theme.accent(Math.max(open, 0.03f)), true);
        float target = selected.ordinal() * row;
        marker = marker < 0 ? target : marker + (target - marker) * k;
        if (search.isEmpty()) {
            Theme.round(g, x + 9, y + 29 + Math.round(marker), SIDE - 15, row - 2, 7, Theme.accent(0.38f * open));
            Theme.round(g, x + 9, y + 33 + Math.round(marker), 2, row - 10, 1, Theme.text(open));
        }
        int i = 0;
        for (Module.Category c : Module.Category.values()) {
            int ry = y + 29 + i++ * row, ty = ry + (row - 10) / 2;
            boolean active = c == selected || inside(mx, my, x + 9, ry, SIDE - 15, row);
            g.drawString(font, c.icon, x + 16, ty, Theme.accent(open), false);
            g.drawString(font, c.title, x + 29, ty, Theme.text(active ? open : 0.6f * open), false);
        }
    }

    private void header(GuiGraphics g) {
        int x = listX(), y = py();
        long on = visible().stream().filter(m -> m.enabled).count();
        String title = search.isEmpty() ? selected.title : "Поиск";
        g.drawString(font, title, x + 3, y + 13, Theme.text(open), true);
        if (pw() > 360) g.drawString(font, on + "/" + visible().size(), x + 10 + font.width(title), y + 13, Theme.accent(open), false);
        int sw = searchW(), sx = px() + pw() - sw - 10;
        Theme.round(g, sx, y + 8, sw, 18, 9, 0x2EFFFFFF);
        boolean blink = System.currentTimeMillis() / 500 % 2 == 0;
        String shown = search.isEmpty() ? "⌕ Поиск..." : "⌕ " + search + (blink ? "_" : "");
        g.drawString(font, font.plainSubstrByWidth(shown, sw - 14), sx + 8, y + 13, Theme.text(search.isEmpty() ? 0.5f * open : open), false);
    }

    private void cards(GuiGraphics g, int mx, int my, float k) {
        List<Module> list = visible();
        int cols = cols(), cw = cardW();
        int total = (list.size() + cols - 1) / cols * (CARD + GAP);
        scroll = Math.max(0, Math.min(scroll, Math.max(0, total - listH())));
        shownScroll += (scroll - shownScroll) * k;
        g.enableScissor(listX(), listY(), listX() + listW(), listY() + listH());
        for (int i = 0; i < list.size(); i++) {
            Module m = list.get(i);
            float in = Math.max(0, Math.min(1, appear * 2.2f - i / cols * 0.14f));
            int cx = listX() + i % cols * (cw + GAP);
            int cy = listY() + i / cols * (CARD + GAP) - Math.round(shownScroll) + Math.round((1 - in) * 12);
            if (cy + CARD < listY() || cy > listY() + listH() || in <= 0) continue;
            boolean over = inside(mx, my, cx, cy, cw, CARD) && inside(mx, my, listX(), listY(), listW(), listH());
            if (over) hint = m.info;
            m.hover += ((over ? 1 : 0) - m.hover) * k;
            m.anim += ((m.enabled ? 1 : 0) - m.anim) * k;
            float a = in * open;
            Theme.round(g, cx, cy, cw, CARD, 9, (int) ((0.08f + 0.09f * m.hover) * a * 255) << 24 | 0xFFFFFF);
            if (m.anim > 0.03f) Theme.round(g, cx, cy, cw, CARD, 9, Theme.accent(0.34f * m.anim * a));
            if (m == focus) g.fill(cx + 9, cy + CARD - 1, cx + cw - 9, cy + CARD, Theme.text(a));
            g.drawString(font, font.plainSubstrByWidth(m.name, cw - 12), cx + 7, cy + 6, Theme.text(a), false);
            String state = m.action != null ? "нажми" : m.enabled ? "включено" : "выключено";
            g.drawString(font, state, cx + 7, cy + 20, m.enabled ? Theme.accent(a) : Theme.text(0.4f * a), false);
            if (!m.settings.isEmpty()) g.drawString(font, "⚙", cx + cw - 14, cy + 20, Theme.text((0.45f + 0.5f * m.hover) * a), false);
        }
        g.disableScissor();
        if (list.isEmpty()) g.drawString(font, "Ничего не найдено", listX() + 6, listY() + 8, Theme.text(0.7f), false);
    }

    private void settings(GuiGraphics g) {
        int x = drawerX(), y = listY(), w = drawerW(), h = listH();
        g.enableScissor(listX(), y, px() + pw() - 5, y + h);
        Theme.round(g, x, y, w, h, 10, Theme.color(0.6f, 0.1f, 0.92f));
        g.drawString(font, font.plainSubstrByWidth(focus.name, w - 28), x + 8, y + 7, Theme.accent(1), false);
        g.drawString(font, "✕", x + w - 15, y + 7, Theme.text(0.8f), false);
        setScroll = Math.max(0, Math.min(setScroll, Math.max(0, focus.settings.size() * SET - (h - 24))));
        g.enableScissor(x, y + 20, x + w, y + h - 3);
        int sy = y + 22 - Math.round(setScroll);
        for (Module.Setting s : focus.settings) {
            if (s.toggle) {
                g.drawString(font, font.plainSubstrByWidth(s.name, w - 40), x + 8, sy + 9, Theme.text(0.85f), false);
                pill(g, x + w - 30, sy + 7, s.value);
            } else if (s.options != null) {
                g.drawString(font, font.plainSubstrByWidth(s.name, w - 14), x + 8, sy + 3, Theme.text(0.85f), false);
                g.drawString(font, "‹ " + s.options[s.index()] + " ›", x + 8, sy + 15, Theme.accent(1), false);
            } else {
                String v = s.max <= 3 ? String.format("%.2f", s.value) : String.valueOf(Math.round(s.value));
                g.drawString(font, font.plainSubstrByWidth(s.name, w - 18 - font.width(v)), x + 8, sy + 3, Theme.text(0.85f), false);
                g.drawString(font, v, x + w - 8 - font.width(v), sy + 3, Theme.accent(1), false);
                float f = (s.value - s.min) / (s.max - s.min);
                int bw = w - 16;
                Theme.round(g, x + 8, sy + 17, bw, 4, 2, 0x44FFFFFF);
                Theme.round(g, x + 8, sy + 17, Math.max(4, (int) (bw * f)), 4, 2, Theme.accent(1));
                Theme.round(g, x + 4 + (int) (bw * f), sy + 15, 8, 8, 4, Theme.text(1));
            }
            sy += SET;
        }
        g.disableScissor();
        g.disableScissor();
    }

    private void pill(GuiGraphics g, int x, int y, float a) {
        Theme.round(g, x, y, 22, 12, 6, 0x66FFFFFF);
        if (a > 0.02f) Theme.round(g, x, y, 22, 12, 6, Theme.accent(a));
        Theme.round(g, x + 2 + (int) (10 * a), y + 2, 8, 8, 4, 0xFFFFFFFF);
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void slide(double mx) {
        float f = (float) Math.max(0, Math.min(1, (mx - drawerX() - 8) / (drawerW() - 16)));
        sliding.value = sliding.min + f * (sliding.max - sliding.min);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        double mx = event.x(), my = event.y();
        effects.click(mx, my);
        int x = px(), y = py(), row = sideRow(), i = 0;
        for (Module.Category c : Module.Category.values()) {
            if (inside(mx, my, x + 9, y + 29 + i++ * row, SIDE - 15, row)) {
                selected = c; search = ""; focus = null; scroll = shownScroll = 0; appear = 0;
                return true;
            }
        }
        if (focus != null && inside(mx, my, drawerX(), listY(), drawerW(), listH())) {
            if (my < listY() + 20) { if (mx > drawerX() + drawerW() - 24) focus = null; return true; }
            int index = (int) ((my - (listY() + 22) + Math.round(setScroll)) / SET);
            if (index >= 0 && index < focus.settings.size()) {
                Module.Setting s = focus.settings.get(index);
                if (s.options != null) s.value = (s.index() + (event.button() == 1 ? s.options.length - 1 : 1)) % s.options.length;
                else if (s.toggle) s.value = s.on() ? 0 : 1;
                else { sliding = s; slide(mx); }
            }
            return true;
        }
        if (inside(mx, my, listX(), listY(), listW(), listH())) {
            List<Module> list = visible();
            int cols = cols(), cw = cardW();
            for (int n = 0; n < list.size(); n++) {
                int cx = listX() + n % cols * (cw + GAP), cy = listY() + n / cols * (CARD + GAP) - Math.round(shownScroll);
                if (!inside(mx, my, cx, cy, cw, CARD)) continue;
                Module m = list.get(n);
                boolean gear = !m.settings.isEmpty() && inside(mx, my, cx + cw - 20, cy + 16, 20, 18);
                if (event.button() == 1 || gear || m == Modules.THEME) {
                    if (!m.settings.isEmpty()) { focus = focus == m ? null : m; setScroll = 0; }
                } else if (event.button() == 0) Modules.toggle(m);
                return true;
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
        if (focus != null && mx >= drawerX()) setScroll -= (float) vertical * 22;
        else scroll -= (float) vertical * 26;
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (search.length() < 24) {
            search += Character.toString(event.codepoint());
            focus = null; scroll = shownScroll = 0;
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (VioletClient.menuKey.matches(event)) { onClose(); return true; }
        if (event.key() == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) { search = search.substring(0, search.length() - 1); return true; }
        return super.keyPressed(event);
    }

    @Override
    public void removed() { Config.save(); }
}
