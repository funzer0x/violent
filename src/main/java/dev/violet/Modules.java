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
import net.minecraft.world.item.Items;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.function.Supplier;

import static dev.violet.Module.Category.*;

public final class Modules {
    public static final List<Module> ALL = new ArrayList<>();
    private static final ArrayDeque<Long> CLICKS = new ArrayDeque<>();
    private static boolean attackWasDown;
    private static long joined;
    private static float zoom = 1f;
    private static long lastFrame = System.nanoTime();

    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final ArrayDeque<Long> RIGHT = new ArrayDeque<>();
    private static boolean useWasDown, forcedSprint;
    private static Double oldGamma, oldEntities;
    private static ParticleStatus oldParticles;
    private static CloudStatus oldClouds;
    private static Boolean oldShadows;
    private static Integer oldBlend, oldDistance;

    private static Module add(Module m) { ALL.add(m); return m; }
    private static Module mod(String id, String name, Module.Category c) { return add(new Module(id, name, c)); }
    private static Minecraft mc() { return Minecraft.getInstance(); }

    // Combat
    static final Module CROSSHAIR = mod("crosshair", "Свой прицел", COMBAT)
        .slider("Длина", 4, 1, 12).slider("Отступ", 2, 0, 8).slider("Толщина", 1, 1, 3).check("Точка", false);
    static final Module HANDS = mod("hands", "Положение меча и рук", COMBAT)
        .slider("Вправо / влево", 0, -1, 1).slider("Выше / ниже", 0, -1, 1).slider("Дальше / ближе", 0, -1, 1)
        .slider("Размер", 1, 0.4f, 1.6f).check("Левая рука тоже", true);
    static final Module CPS = mod("cps", "Счётчик CPS", COMBAT).hud(6, 28, (g, m) -> text(g, m, () -> new String[]{"CPS " + CLICKS.size() + " | " + RIGHT.size()}));
    static final Module COOLDOWN = mod("cooldown", "Перезарядка удара", COMBAT).hud(6, 50, (g, m) -> {
        float s = mc().player.getAttackStrengthScale(0f);
        box(g, m, 84, 14);
        g.fill(m.x + 6, m.y + 6, m.x + 6 + (int) (72 * s), m.y + 9, Theme.accent(1));
    });
    static final Module ARMOR = mod("armor", "Прочность брони", COMBAT).on().hud(6, 68, (g, m) -> {
        box(g, m, 80, 22);
        for (int i = 0; i < 4; i++) {
            ItemStack s = mc().player.getItemBySlot(SLOTS[i]);
            g.renderItem(s, m.x + 3 + i * 19, m.y + 3);
            g.renderItemDecorations(mc().font, s, m.x + 3 + i * 19, m.y + 3);
        }
    });
    static final Module TOTEMS = mod("totems", "Счётчик тотемов", COMBAT).hud(92, 70, (g, m) -> text(g, m, () -> new String[]{"Тотемы: " + count(Items.TOTEM_OF_UNDYING)}));
    static final Module GAPPLES = mod("gapples", "Счётчик золотых яблок", COMBAT).hud(92, 92, (g, m) -> text(g, m, () -> new String[]{"Яблоки: " + (count(Items.GOLDEN_APPLE) + count(Items.ENCHANTED_GOLDEN_APPLE))}));

    // Player
    static final Module SPRINT = mod("sprint", "Автоспринт", PLAYER).on();
    static final Module ZOOM = mod("zoom", "Зум (клавиша C)", PLAYER).on().slider("Кратность", 4, 2, 10).check("Плавно", true);
    static final Module KEYS = mod("keys", "WASD, Space и мышь", PLAYER).on().hud(6, 96, (g, m) -> {
        m.w = 62; m.h = 80;
        var o = mc().options;
        key(g, m.x + 21, m.y, 20, 19, "W", o.keyUp.isDown());
        key(g, m.x, m.y + 20, 20, 19, "A", o.keyLeft.isDown());
        key(g, m.x + 21, m.y + 20, 20, 19, "S", o.keyDown.isDown());
        key(g, m.x + 42, m.y + 20, 20, 19, "D", o.keyRight.isDown());
        key(g, m.x, m.y + 40, 30, 19, "ЛКМ", o.keyAttack.isDown());
        key(g, m.x + 32, m.y + 40, 30, 19, "ПКМ", o.keyUse.isDown());
        key(g, m.x, m.y + 60, 62, 19, "SPACE", o.keyJump.isDown());
    });
    static final Module EFFECTS = mod("effects", "Активные эффекты", PLAYER).hud(6, 182, (g, m) -> text(g, m, () -> {
        List<String> lines = new ArrayList<>();
        for (MobEffectInstance e : mc().player.getActiveEffects()) {
            String time = e.isInfiniteDuration() ? "∞" : String.format("%d:%02d", e.getDuration() / 1200, e.getDuration() / 20 % 60);
            lines.add(e.getEffect().value().getDisplayName().getString() + " " + (e.getAmplifier() + 1) + "  " + time);
        }
        if (lines.isEmpty()) lines.add("Нет эффектов");
        return lines.toArray(String[]::new);
    }));

    // World
    static final Module COORDS = mod("coords", "Координаты", WORLD).hud(100, 6, (g, m) -> text(g, m, () -> {
        var p = mc().player;
        return new String[]{String.format("XYZ %.0f %.0f %.0f  %s", p.getX(), p.getY(), p.getZ(), p.getDirection().getName())};
    }));
    static final Module NETHER = mod("nether", "Координаты для портала", WORLD).hud(100, 28, (g, m) -> text(g, m, () -> {
        var p = mc().player;
        boolean nether = mc().level.dimension() == net.minecraft.world.level.Level.NETHER;
        double k = nether ? 8 : 0.125;
        return new String[]{String.format("%s: %.0f / %.0f", nether ? "Верхний мир" : "Незер", p.getX() * k, p.getZ() * k)};
    }));
    static final Module BRIGHT = mod("fullbright", "Fullbright", WORLD).slider("Яркость", 10, 2, 15);
    static final Module NORAIN = mod("norain", "Убрать дождь", WORLD);

    // Optimization
    static final Module BOOST = mod("boost", "Буст FPS", OPTIMIZATION).on()
        .check("Минимум частиц", true).check("Без облаков", true).check("Без теней существ", true)
        .check("Без смешивания биомов", true).check("Ближе прорисовка существ", true)
        .check("Менять дальность чанков", false).slider("Дальность чанков", 6, 2, 16);
    static final Module FPS = mod("fps", "FPS и память", OPTIMIZATION).on().hud(6, 6, (g, m) -> text(g, m, () -> {
        Runtime r = Runtime.getRuntime();
        return new String[]{"FPS " + mc().getFps() + (m.is(0) ? "  " + (r.totalMemory() - r.freeMemory()) / 1048576 + " MB" : "")};
    })).check("Показывать память", true);

    // Server
    static final Module PING = mod("ping", "Пинг", SERVER).hud(100, 50, (g, m) -> text(g, m, () -> {
        PlayerInfo i = mc().getConnection() == null ? null : mc().getConnection().getPlayerInfo(mc().player.getUUID());
        return new String[]{"Ping " + (i == null ? 0 : i.getLatency()) + " ms"};
    }));
    static final Module ADDRESS = mod("address", "Адрес сервера", SERVER).hud(180, 50, (g, m) -> text(g, m, () ->
        new String[]{mc().getCurrentServer() == null ? "Одиночная игра" : mc().getCurrentServer().ip}));
    static final Module SESSION = mod("session", "Время сессии", SERVER).hud(180, 70, (g, m) -> text(g, m, () -> {
        long s = joined == 0 ? 0 : (System.currentTimeMillis() - joined) / 1000;
        return new String[]{String.format("Сессия %02d:%02d:%02d", s / 3600, s / 60 % 60, s % 60)};
    }));

    // Settings
    public static final Module THEME = mod("theme2", "Тема", SETTINGS).on()
        .slider("Оттенок", 270, 0, 360).slider("Плотность стекла", 0.7f, 0.3f, 1f)
        .slider("Скорость анимаций", 1f, 0.5f, 2.5f).check("Узор", true).check("Свечение под мышкой", true);

    private static int count(net.minecraft.world.item.Item item) {
        var inv = mc().player.getInventory();
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(item)) n += inv.getItem(i).getCount();
        return n;
    }
    private static void box(GuiGraphics g, Module m, int w, int h) {
        m.w = w; m.h = h;
        Theme.round(g, m.x, m.y, w, h, 5, Theme.color(0.6f, 0.13f, 0.6f));
        g.fill(m.x + 5, m.y, m.x + w - 5, m.y + 1, Theme.accent(0.85f));
    }
    /** Текст пересчитывается 5 раз в секунду, а не каждый кадр. */
    private static void text(GuiGraphics g, Module m, Supplier<String[]> source) {
        long now = System.currentTimeMillis();
        if (m.cache == null || now - m.cacheTime > 200) { m.cache = source.get(); m.cacheTime = now; }
        int w = 0;
        for (String s : m.cache) w = Math.max(w, mc().font.width(s));
        box(g, m, w + 12, m.cache.length * 11 + 6);
        for (int i = 0; i < m.cache.length; i++) g.drawString(mc().font, m.cache[i], m.x + 6, m.y + 5 + i * 11, Theme.text(1), true);
    }
    private static void key(GuiGraphics g, int x, int y, int w, int h, String s, boolean down) {
        Theme.round(g, x, y, w, h, 5, down ? Theme.accent(0.9f) : Theme.color(0.6f, 0.13f, 0.55f));
        g.drawCenteredString(mc().font, s, x + w / 2, y + 6, Theme.text(1));
    }

    public static float zoomFactor() { return zoom; }

    public static void moveHand(PoseStack pose, boolean main) {
        if (!HANDS.enabled || (!main && !HANDS.is(4))) return;
        boolean right = (mc().options.mainHand().get() == net.minecraft.world.entity.HumanoidArm.RIGHT) == main;
        float side = right ? 1 : -1, size = HANDS.get(3);
        pose.translate(HANDS.get(0) * side * 0.5f, HANDS.get(1) * 0.5f, HANDS.get(2) * 0.5f);
        pose.translate(0.56f * side, -0.52f, -0.72f);
        pose.scale(size, size, size);
        pose.translate(-0.56f * side, 0.52f, 0.72f);
    }

    static void frame(boolean zoomHeld) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        float target = ZOOM.enabled && zoomHeld ? ZOOM.get(0) : 1f;
        zoom = ZOOM.is(1) ? zoom + (target - zoom) * Math.min(1f, dt * 12f) : target;

        long ms = System.currentTimeMillis();
        boolean down = mc().options.keyAttack.isDown(), use = mc().options.keyUse.isDown();
        if (down && !attackWasDown) CLICKS.add(ms);
        if (use && !useWasDown) RIGHT.add(ms);
        attackWasDown = down; useWasDown = use;
        while (!CLICKS.isEmpty() && ms - CLICKS.peek() > 1000) CLICKS.poll();
        while (!RIGHT.isEmpty() && ms - RIGHT.peek() > 1000) RIGHT.poll();
    }

    static void tick(Minecraft c) {
        if (c.player == null || c.level == null) { joined = 0; return; }
        if (joined == 0) joined = System.currentTimeMillis();

        boolean sprint = SPRINT.enabled && !c.options.toggleSprint().get() && c.screen == null && c.options.keyUp.isDown();
        if (sprint) { c.options.keySprint.setDown(true); forcedSprint = true; }
        else if (forcedSprint) { c.options.keySprint.setDown(false); forcedSprint = false; }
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
        if (BOOST.enabled && BOOST.is(0)) {
            if (oldParticles == null) oldParticles = o.particles().get();
            o.particles().set(ParticleStatus.MINIMAL);
        } else if (oldParticles != null) { o.particles().set(oldParticles); oldParticles = null; }
        if (BOOST.enabled && BOOST.is(1)) {
            if (oldClouds == null) oldClouds = o.cloudStatus().get();
            o.cloudStatus().set(CloudStatus.OFF);
        } else if (oldClouds != null) { o.cloudStatus().set(oldClouds); oldClouds = null; }
        if (BOOST.enabled && BOOST.is(2)) {
            if (oldShadows == null) oldShadows = o.entityShadows().get();
            o.entityShadows().set(false);
        } else if (oldShadows != null) { o.entityShadows().set(oldShadows); oldShadows = null; }
        if (BOOST.enabled && BOOST.is(3)) {
            if (oldBlend == null) oldBlend = o.biomeBlendRadius().get();
            o.biomeBlendRadius().set(0);
        } else if (oldBlend != null) { o.biomeBlendRadius().set(oldBlend); oldBlend = null; }
        if (BOOST.enabled && BOOST.is(4)) {
            if (oldEntities == null) oldEntities = o.entityDistanceScaling().get();
            o.entityDistanceScaling().set(0.5);
        } else if (oldEntities != null) { o.entityDistanceScaling().set(oldEntities); oldEntities = null; }
        // пока ползунок тянут в меню, чанки не перестраиваются
        if (BOOST.enabled && BOOST.is(5)) {
            if (oldDistance == null) oldDistance = o.renderDistance().get();
            if (c.screen == null) o.renderDistance().set(Math.round(BOOST.get(6)));
        } else if (oldDistance != null) { o.renderDistance().set(oldDistance); oldDistance = null; }
    }

    static void restore(Minecraft c) {
        boolean b = BRIGHT.enabled, f = BOOST.enabled;
        BRIGHT.enabled = BOOST.enabled = false;
        applyOptions(c);
        c.options.save();
        BRIGHT.enabled = b; BOOST.enabled = f;
    }
}
