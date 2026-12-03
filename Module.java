package dev.violet;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;

public class Module {
    public enum Category {
        COMBAT("⚔", "Combat"), HEAL("❤", "Heal"), ITEMS("◆", "Items"), PLAYER("☺", "Player"), WORLD("☀", "World"),
        COSMETIC("✦", "Cosmetic"), CAMERA("◎", "Camera"), OPTIMIZATION("⚡", "Optimization"), SERVER("☍", "Server"), SETTINGS("⚙", "Settings");
        public final String icon, title;
        Category(String icon, String title) { this.icon = icon; this.title = title; }
    }

    public static class Setting {
        public final String name;
        public final float min, max;
        public final boolean toggle;
        public float value;
        public String[] options;
        Setting(String name, float value, float min, float max, boolean toggle) {
            this.name = name; this.value = value; this.min = min; this.max = max; this.toggle = toggle;
        }
        public boolean on() { return value > 0.5f; }
        public int index() { return Math.round(value); }
    }

    public interface Hud { void draw(GuiGraphics g, Module m); }

    public final String id, name;
    public final Category category;
    public final List<Setting> settings = new ArrayList<>();
    public boolean enabled;
    public float anim, hover;
    public Hud hud;
    public Runnable action;
    public int x = -1, y = -1, w = 90, h = 18;
    public String info = "";
    String[] cache;
    long cacheTime;

    Module(String id, String name, Category category) { this.id = id; this.name = name; this.category = category; }

    Module slider(String n, float v, float min, float max) { settings.add(new Setting(n, v, min, max, false)); return this; }
    Module check(String n, boolean v) { settings.add(new Setting(n, v ? 1 : 0, 0, 1, true)); return this; }
    Module list(String n, int v, String... options) {
        Setting s = new Setting(n, v, 0, options.length - 1, false);
        s.options = options;
        settings.add(s);
        return this;
    }
    Module info(String text) { info = text; return this; }
    Module hud(Hud hud) { this.hud = hud; return this; }
    Module on() { enabled = true; return this; }
    public float get(int i) { return settings.get(i).value; }
    public boolean is(int i) { return settings.get(i).on(); }
}
