package dev.violet;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public class VioletClient implements ClientModInitializer {
    public static KeyMapping menuKey, zoomKey;

    @Override
    public void onInitializeClient() {
        var category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("violet", "main"));
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.violet.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));
        zoomKey = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.violet.zoom", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C, category));
        Config.load();

        ClientTickEvents.END_CLIENT_TICK.register(c -> {
            while (menuKey.consumeClick()) if (c.screen == null) c.setScreen(new MenuScreen());
            Modules.tick(c);
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(c -> { Modules.restore(c); Config.save(); });

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("violet", "hud"), (g, delta) -> {
            Minecraft c = Minecraft.getInstance();
            Modules.frame(zoomKey.isDown());
            if (c.player == null || c.options.hideGui || c.screen instanceof MenuScreen) return;
            if (c.screen instanceof ChatScreen) editor.update(g);
            else editor.release();
            Modules.warnings(g);
            drawHud(g);
        });
        // Свой прицел полностью заменяет ванильный
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, original -> (g, delta) -> {
            Minecraft c = Minecraft.getInstance();
            if (Modules.CROSSHAIR.enabled && c.options.getCameraType().isFirstPerson()) crosshair(g);
            else original.render(g, delta);
        });
    }

    private static final HudEditor editor = new HudEditor();

    static void drawHud(GuiGraphics g) {
        for (Module m : Modules.ALL) {
            if (m.hud == null || !m.enabled) continue;
            if (m.x < 0) Modules.place(m, g.guiWidth(), g.guiHeight());
            m.hud.draw(g, m);
        }
    }

    private static void crosshair(GuiGraphics g) {
        Module m = Modules.CROSSHAIR;
        int x = g.guiWidth() / 2, y = g.guiHeight() / 2;
        int len = Math.round(m.get(0)), gap = Math.round(m.get(1)), t = Math.round(m.get(2));
        var player = Minecraft.getInstance().player;
        if (m.is(6) && player != null) gap += Math.round((1 - player.getAttackStrengthScale(0f)) * 5);
        int color = switch (m.settings.get(5).index()) {
            case 1 -> Theme.rainbow(0, 1);
            case 2 -> 0xFFFFFFFF;
            case 3 -> 0xFF5CFF8A;
            case 4 -> 0xFFFF5470;
            default -> Theme.accent(1);
        };
        if (m.is(7)) shape(g, m, x, y, len, gap, t, 0xAA000000, 1);
        shape(g, m, x, y, len, gap, t, color, 0);
    }

    private static void rect(GuiGraphics g, int x1, int y1, int x2, int y2, int color, int grow) {
        g.fill(x1 - grow, y1 - grow, x2 + grow, y2 + grow, color);
    }

    private static void shape(GuiGraphics g, Module m, int x, int y, int len, int gap, int t, int c, int e) {
        int a = -(t / 2), b = a + t, form = m.settings.get(4).index();
        if (form == 2) {
            int r = gap + len;
            rect(g, x - r, y - r, x + r + 1, y - r + t, c, e);
            rect(g, x - r, y + r + 1 - t, x + r + 1, y + r + 1, c, e);
            rect(g, x - r, y - r, x - r + t, y + r + 1, c, e);
            rect(g, x + r + 1 - t, y - r, x + r + 1, y + r + 1, c, e);
        } else if (form == 3) {
            for (int i = gap + 1; i <= gap + len; i++)
                for (int sx = -1; sx <= 1; sx += 2)
                    for (int sy = -1; sy <= 1; sy += 2) rect(g, x + sx * i, y + sy * i, x + sx * i + t, y + sy * i + t, c, e);
        } else {
            rect(g, x - gap - len, y + a, x - gap, y + b, c, e);
            rect(g, x + gap + 1, y + a, x + gap + len + 1, y + b, c, e);
            if (form == 0) rect(g, x + a, y - gap - len, x + b, y - gap, c, e);
            rect(g, x + a, y + gap + 1, x + b, y + gap + len + 1, c, e);
        }
        if (m.is(3)) rect(g, x + a, y + a, x + b, y + b, c, e);
    }
}
