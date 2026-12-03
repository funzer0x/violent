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
        for (Module m : Modules.ALL) if (m.hud != null && m.enabled) m.hud.draw(g, m);
    }

    private static void crosshair(GuiGraphics g) {
        int x = g.guiWidth() / 2, y = g.guiHeight() / 2;
        Module m = Modules.CROSSHAIR;
        int len = Math.round(m.get(0)), gap = Math.round(m.get(1)), t = Math.round(m.get(2)), c = Theme.accent(1);
        int a = -(t / 2), b = a + t;
        g.fill(x - gap - len, y + a, x - gap, y + b, c);
        g.fill(x + gap + 1, y + a, x + gap + len + 1, y + b, c);
        g.fill(x + a, y - gap - len, x + b, y - gap, c);
        g.fill(x + a, y + gap + 1, x + b, y + gap + len + 1, c);
        if (m.is(3)) g.fill(x + a, y + a, x + b, y + b, c);
    }
}
