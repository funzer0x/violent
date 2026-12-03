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
            drawHud(g);
            if (Modules.CROSSHAIR.enabled && c.options.getCameraType().isFirstPerson()) crosshair(g);
        });
    }

    static void drawHud(GuiGraphics g) {
        for (Module m : Modules.ALL) if (m.hud != null && m.enabled) m.hud.draw(g, m);
    }

    private static void crosshair(GuiGraphics g) {
        int x = g.guiWidth() / 2, y = g.guiHeight() / 2;
        int len = (int) Modules.CROSSHAIR.get(0), gap = (int) Modules.CROSSHAIR.get(1), c = Theme.accent(1);
        g.fill(x - gap - len, y, x - gap, y + 1, c);
        g.fill(x + gap + 1, y, x + gap + len + 1, y + 1, c);
        g.fill(x, y - gap - len, x + 1, y - gap, c);
        g.fill(x, y + gap + 1, x + 1, y + gap + len + 1, c);
    }
}
