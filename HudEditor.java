package dev.violet;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import org.lwjgl.glfw.GLFW;

/** Перетаскивание элементов HUD мышью, пока открыт чат. */
public class HudEditor {
    private Module dragging;
    private boolean wasDown;
    private int dx, dy;

    void update(GuiGraphics g) {
        Minecraft c = Minecraft.getInstance();
        var win = c.getWindow();
        int mx = (int) (c.mouseHandler.xpos() * win.getGuiScaledWidth() / win.getScreenWidth());
        int my = (int) (c.mouseHandler.ypos() * win.getGuiScaledHeight() / win.getScreenHeight());
        boolean down = GLFW.glfwGetMouseButton(GLFW.glfwGetCurrentContext(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        for (Module m : Modules.ALL) {
            if (m.hud == null || !m.enabled) continue;
            boolean over = mx >= m.x && mx < m.x + m.w && my >= m.y && my < m.y + m.h;
            if (down && !wasDown && over && dragging == null) { dragging = m; dx = mx - m.x; dy = my - m.y; }
            if (over || m == dragging) Theme.round(g, m.x - 2, m.y - 2, m.w + 4, m.h + 4, 6, Theme.accent(0.45f));
        }
        if (down && dragging != null) {
            dragging.x = Math.max(0, Math.min(g.guiWidth() - dragging.w, mx - dx));
            dragging.y = Math.max(0, Math.min(g.guiHeight() - dragging.h, my - dy));
        } else release();
        wasDown = down;
        g.drawCenteredString(c.font, "Перетаскивай элементы HUD мышью", g.guiWidth() / 2, 4, Theme.text(0.8f));
    }

    void release() {
        if (dragging != null) { dragging = null; Config.save(); }
        wasDown = false;
    }
}
