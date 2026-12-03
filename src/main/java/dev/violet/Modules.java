package dev.violet;

import dev.violet.mixin.OptionInstanceAccessor;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import static dev.violet.Module.Category.*;

public final class Modules {
    public static final List<Module> ALL = new ArrayList<>();
    private static final ArrayDeque<Long> CLICKS = new ArrayDeque<>();
    private static boolean attackWasDown;
    private static long joined;
    private static float zoom = 1f;
    private static long lastFrame = System.nanoTime();

    private static Double oldGamma;
    private static ParticleStatus oldParticles;
    private static CloudStatus oldClouds;
    private static Boolean oldShadows;

    private static Module add(Module m) { ALL.add(m); return m; }
    private static Module mod(String id, String name, Module.Category c) { return add(new Module(id, name, c)); }
    private static Minecraft mc() { return Minecraft.getInstance(); }

    // Combat
    static final Module CPS = mod("cps", "Счётчик CPS", COMBAT).on().hud(6, 26, (g, m) -> label(g, m, "CPS " + CLICKS.size()));
    static final Module COOLDOWN = mod("cooldown", "Перезарядка удара", COMBAT).hud(6, 46, (g, m) -> {
        float s = mc().player.getAttackStrengthScale(0f);
        box(g, m, 84, 18);
        g.fill(m.x + 6, m.y + 8, m.x + 78, m.y + 11, 0x55FFFFFF);
        g.fill(m.x + 6, m.y + 8, m.x + 6 + (int) (72 * s), m.y + 11, Theme.accent(1));
    });
    static final Module ARMOR = mod("armor", "Прочность брони", COMBAT).on().hud(6, 68, (g, m) -> {
        box(g, m, 80, 22);
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (int i = 0; i < 4; i++) {
            ItemStack s = mc().player.getItemBySlot(slots[i]);
            g.renderItem(s, m.x + 3 + i * 19, m.y + 3);
            g.renderItemDecorations(mc().font, s, m.x + 3 + i * 19, m.y + 3);
        }
    });
    static final Module CROSSHAIR = mod("crosshair", "Свой прицел", COMBAT).slider("Размер", 4, 2, 12).slider("Отступ", 2, 0, 8);

    // Player
    static final Module SPRINT = mod("sprint", "Автоспринт", PLAYER).on();
    static final Module ZOOM = mod("zoom", "Зум (клавиша C)", PLAYER).on().slider("Кратность", 4, 2, 10).check("Плавно", true);
    static final Module KEYS = mod("keys", "Нажатые клавиши", PLAYER).on().hud(6, 96, (g, m) -> {
        m.w = 62; m.h = 62;
        var o = mc().options;
        key(g, m.x + 21, m.y, 20, "W", o.keyUp.isDown());
        key(g, m.x, m.y + 21, 20, "A", o.keyLeft.isDown());
        key(g, m.x + 21, m.y + 21, 20, "S", o.keyDown.isDown());
        key(g, m.x + 42, m.y + 21, 20, "D", o.keyRight.isDown());
        key(g, m.x, m.y + 42, 62, "SPACE", o.keyJump.isDown());
    });
    static final Module EFFECTS = mod("effects", "Активные эффекты", PLAYER).on().hud(6, 166, (g, m) -> {
        List<String> lines = new ArrayList<>();
        for (MobEffectInstance e : mc().player.getActiveEffects()) {
            String time = e.isInfiniteDuration() ? "∞" : String.format("%d:%02d", e.getDuration() / 1200, e.getDuration() / 20 % 60);
            lines.add(e.getEffect().value().getDisplayName().getString() + " " + (e.getAmplifier() + 1) + "  " + time);
        }
        if (lines.isEmpty()) lines.add("Нет эффектов");
        label(g, m, lines.toArray(String[]::new));
    });

    // World
    static final Module COORDS = mod("coords", "Координаты", WORLD).on().hud(100, 6, (g, m) -> {
        var p = mc().player;
        label(g, m, String.format("XYZ %.1f %.1f %.1f  %s", p.getX(), p.getY(), p.getZ(), p.getDirection().getName()));
    });
    static final Module BRIGHT = mod("fullbright", "Fullbright", WORLD).slider("Яркость", 10, 2, 15);
    static final Module NORAIN = mod("norain", "Убрать дождь", WORLD);

    // Optimization
    static final Module FPS = mod("fps", "FPS и память", OPTIMIZATION).on().hud(6, 6, (g, m) -> {
        Runtime r = Runtime.getRuntime();
        String mem = m.is(0) ? "  " + (r.totalMemory() - r.freeMemory()) / 1048576 + " MB" : "";
        label(g, m, "FPS " + mc().getFps() + mem);
    }).check("Показывать память", true);
    static final Module PARTICLES = mod("particles", "Минимум частиц", OPTIMIZATION);
    static final Module CLOUDS = mod("clouds", "Без облаков", OPTIMIZATION);
    static final Module SHADOWS = mod("shadows", "Без теней существ", OPTIMIZATION);

    // Server
    static final Module PING = mod("ping", "Пинг", SERVER).on().hud(100, 26, (g, m) -> {
        PlayerInfo i = mc().getConnection() == null ? null : mc().getConnection().getPlayerInfo(mc().player.getUUID());
        label(g, m, "Ping " + (i == null ? 0 : i.getLatency()) + " ms");
    });
    static final Module ADDRESS = mod("address", "Адрес сервера", SERVER).hud(100, 46, (g, m) ->
        label(g, m, mc().getCurrentServer() == null ? "Одиночная игра" : mc().getCurrentServer().ip));
    static final Module SESSION = mod("session", "Время сессии", SERVER).hud(100, 66, (g, m) -> {
        long s = joined == 0 ? 0 : (System.currentTimeMillis() - joined) / 1000;
        label(g, m, String.format("Сессия %02d:%02d:%02d", s / 3600, s / 60 % 60, s % 60));
    });

    // Settings
    public static final Module THEME = mod("theme", "Тема", SETTINGS).on()
        .slider("Оттенок", 270, 0, 360).slider("Непрозрачность", 0.92f, 0.3f, 1f)
        .slider("Скорость анимаций", 1f, 0.3f, 2.5f).check("Узор", true);

    private static void box(GuiGraphics g, Module m, int w, int h) {
        m.w = w; m.h = h;
        Theme.round(g, m.x, m.y, w, h, 4, Theme.panel(0.85f));
        Theme.line(g, m.x + 4, m.y, w - 8, 1f);
    }
    private static void label(GuiGraphics g, Module m, String... lines) {
        int w = 0;
        for (String s : lines) w = Math.max(w, mc().font.width(s));
        box(g, m, w + 12, lines.length * 11 + 6);
        for (int i = 0; i < lines.length; i++) g.drawString(mc().font, lines[i], m.x + 6, m.y + 5 + i * 11, Theme.text(1), true);
    }
    private static void key(GuiGraphics g, int x, int y, int w, String s, boolean down) {
        Theme.round(g, x, y, w, 20, 4, down ? Theme.accent(0.95f) : Theme.panel(0.8f));
        g.drawCenteredString(mc().font, s, x + w / 2, y + 6, Theme.text(1));
    }

    public static float zoomFactor() { return zoom; }

    /** Вызывается каждый кадр из HUD. */
    static void frame(boolean zoomHeld) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        float target = ZOOM.enabled && zoomHeld ? ZOOM.get(0) : 1f;
        zoom = ZOOM.is(1) ? zoom + (target - zoom) * Math.min(1f, dt * 12f) : target;

        boolean down = mc().options.keyAttack.isDown();
        long ms = System.currentTimeMillis();
        if (down && !attackWasDown) CLICKS.add(ms);
        attackWasDown = down;
        while (!CLICKS.isEmpty() && ms - CLICKS.peek() > 1000) CLICKS.poll();
    }

    static void tick(Minecraft c) {
        if (c.player == null || c.level == null) { joined = 0; return; }
        if (joined == 0) joined = System.currentTimeMillis();

        var p = c.player;
        if (SPRINT.enabled && !c.options.toggleSprint().get() && c.options.keyUp.isDown() && !p.isShiftKeyDown()
                && !p.isUsingItem() && !p.horizontalCollision && p.getFoodData().getFoodLevel() > 6) {
            p.setSprinting(true);
        }
        if (NORAIN.enabled) { c.level.setRainLevel(0f); c.level.setThunderLevel(0f); }
        applyOptions(c);
    }

    private static void applyOptions(Minecraft c) {
        var o = c.options;
        if (BRIGHT.enabled) {
            if (oldGamma == null) oldGamma = o.gamma().get();
            ((OptionInstanceAccessor) (Object) o.gamma()).violet$setValue((double) BRIGHT.get(0));
        } else if (oldGamma != null) {
            ((OptionInstanceAccessor) (Object) o.gamma()).violet$setValue(oldGamma);
            oldGamma = null;
        }
        if (PARTICLES.enabled) {
            if (oldParticles == null) oldParticles = o.particles().get();
            o.particles().set(ParticleStatus.MINIMAL);
        } else if (oldParticles != null) { o.particles().set(oldParticles); oldParticles = null; }
        if (CLOUDS.enabled) {
            if (oldClouds == null) oldClouds = o.cloudStatus().get();
            o.cloudStatus().set(CloudStatus.OFF);
        } else if (oldClouds != null) { o.cloudStatus().set(oldClouds); oldClouds = null; }
        if (SHADOWS.enabled) {
            if (oldShadows == null) oldShadows = o.entityShadows().get();
            o.entityShadows().set(false);
        } else if (oldShadows != null) { o.entityShadows().set(oldShadows); oldShadows = null; }
    }

    /** Возвращает настройки игры перед выходом. */
    static void restore(Minecraft c) {
        boolean b = BRIGHT.enabled, p = PARTICLES.enabled, cl = CLOUDS.enabled, s = SHADOWS.enabled;
        BRIGHT.enabled = PARTICLES.enabled = CLOUDS.enabled = SHADOWS.enabled = false;
        applyOptions(c);
        c.options.save();
        BRIGHT.enabled = b; PARTICLES.enabled = p; CLOUDS.enabled = cl; SHADOWS.enabled = s;
    }
}
