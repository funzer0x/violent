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
import com.mojang.math.Axis;
import net.minecraft.client.OptionInstance;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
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
    private static final java.util.Map<Object, Object> SAVED = new java.util.IdentityHashMap<>();
    private static float lastHealth = -1, lastDamage;
    private static long damageTime;
    private static int ticks;

    private static Module add(Module m) { ALL.add(m); return m; }
    private static Module mod(String id, String name, Module.Category c) { return add(new Module(id, name, c)); }
    private static Minecraft mc() { return Minecraft.getInstance(); }

    // Combat
    static final Module CROSSHAIR = mod("crosshair", "Свой прицел", COMBAT)
        .slider("Длина", 4, 1, 12).slider("Отступ", 2, 0, 8).slider("Толщина", 1, 1, 3).check("Точка", false)
        .list("Форма", 0, "крест", "буква T", "квадрат", "косой крест").list("Цвет", 0, "тема", "радуга", "белый", "зелёный", "красный")
        .check("Расширять после удара", true).check("Тёмная обводка", true).info("Заменяет стандартный прицел");
    static final Module HANDS = mod("hands", "Положение меча и рук", COMBAT)
        .slider("Вправо / влево", 0, -1, 1).slider("Выше / ниже", 0, -1, 1).slider("Дальше / ближе", 0, -1, 1)
        .slider("Размер", 1, 0.4f, 1.6f).check("Левая рука тоже", true)
        .slider("Наклон X", 0, -180, 180).slider("Поворот Y", 0, -180, 180).slider("Крен Z", 0, -180, 180)
        .list("Анимация", 0, "нет", "вращение", "покачивание", "пульс").slider("Скорость анимации", 1, 0.2f, 3).info("Только то, как руки выглядят у тебя на экране");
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

    // Помощники PvP и лечения: только показывают информацию, действуешь ты сам
    static final Module HEALTH = mod("health", "Помощник здоровья", COMBAT).on().hud(100, 190, (g, m) -> {
        var p = mc().player;
        float hp = p.getHealth(), max = p.getMaxHealth(), extra = p.getAbsorptionAmount();
        box(g, m, 118, 30);
        g.drawString(mc().font, String.format("HP %.1f  +%.1f  еда %d", hp, extra, p.getFoodData().getFoodLevel()), m.x + 6, m.y + 5, Theme.text(1), true);
        g.fill(m.x + 6, m.y + 18, m.x + 112, m.y + 23, 0x55000000);
        int color = hp / max > 0.6f ? 0xFF6CFF9A : hp / max > 0.3f ? 0xFFFFD25E : 0xFFFF5470;
        g.fill(m.x + 6, m.y + 18, m.x + 6 + (int) (106 * Math.min(1, hp / max)), m.y + 23, color);
    });
    static final Module HEALS = mod("heals", "Запас лечения", COMBAT).on().hud(220, 190, (g, m) -> {
        box(g, m, 98, 30);
        net.minecraft.world.item.Item[] items = {Items.GOLDEN_APPLE, Items.ENCHANTED_GOLDEN_APPLE, Items.TOTEM_OF_UNDYING, Items.SPLASH_POTION, Items.COOKED_BEEF};
        for (int i = 0; i < items.length; i++) {
            int x = m.x + 3 + i * 19;
            g.renderItem(new ItemStack(items[i]), x, m.y + 2);
            g.drawCenteredString(mc().font, String.valueOf(count(items[i])), x + 8, m.y + 20, Theme.text(1));
        }
    });
    static final Module LOWHP = mod("lowhp", "Тревога при низком HP", COMBAT).on()
        .slider("Порог HP", 8, 2, 16).check("Пульсация краёв", true).check("Подсказка текстом", true).info("Красные края экрана, когда пора лечиться");
    static final Module TOTEMWARN = mod("totemwarn", "Нет тотема в левой руке", COMBAT).info("Напоминает взять тотем, если он есть в инвентаре");
    static final Module ARMORWARN = mod("armorwarn", "Броня скоро сломается", COMBAT).on().slider("Порог, %", 15, 5, 50);
    static final Module WEAPON = mod("weapon", "Предмет в руке", COMBAT).hud(6, 210, (g, m) -> text(g, m, () -> {
        ItemStack s = mc().player.getMainHandItem();
        if (s.isEmpty()) return new String[]{"Рука пуста"};
        String d = s.isDamageableItem() ? "  " + (s.getMaxDamage() - s.getDamageValue()) + "/" + s.getMaxDamage() : "  x" + s.getCount();
        return new String[]{s.getHoverName().getString() + d};
    }));
    static final Module PEARL = mod("pearl", "Перезарядка жемчуга", COMBAT).hud(180, 92, (g, m) -> {
        float left = mc().player.getCooldowns().getCooldownPercent(new ItemStack(Items.ENDER_PEARL), 0f);
        box(g, m, 70, 22);
        g.renderItem(new ItemStack(Items.ENDER_PEARL), m.x + 3, m.y + 3);
        g.drawString(mc().font, String.valueOf(count(Items.ENDER_PEARL)), m.x + 22, m.y + 7, Theme.text(1), true);
        g.fill(m.x + 38, m.y + 10, m.x + 38 + (int) (26 * (1 - left)), m.y + 13, Theme.accent(1));
    });
    static final Module ARROWS = mod("arrows", "Счётчик стрел", COMBAT).hud(180, 116, (g, m) -> text(g, m, () -> new String[]{"Стрелы: " + (count(Items.ARROW) + count(Items.SPECTRAL_ARROW) + count(Items.TIPPED_ARROW))}));
    static final Module DAMAGE = mod("damage", "Последний полученный урон", COMBAT).hud(180, 138, (g, m) -> text(g, m, () -> new String[]{
        System.currentTimeMillis() - damageTime > 8000 ? "Урон: —" : String.format("Урон: -%.1f HP", lastDamage)}));

    // Игрок
    static final Module AURA = mod("aura", "Аура из частиц", PLAYER)
        .list("Вид", 0, "радуга", "цвет темы", "огонь", "энд", "сердца").list("Форма", 0, "кольцо у ног", "нимб", "спираль", "след")
        .slider("Радиус", 0.8f, 0.3f, 2).slider("Количество", 2, 1, 6).info("Видно только тебе, лучше всего с видом от третьего лица (F5)");
    static final Module CAMERA = mod("camera", "Камера", PLAYER)
        .check("Без тряски при ходьбе", true).check("Без наклона от урона", false).check("Постоянный угол обзора", false);
    static final Module INVENTORY = mod("inventory", "Инвентарь на экране", PLAYER).hud(250, 6, (g, m) -> {
        box(g, m, 168, 60);
        for (int i = 0; i < 27; i++) {
            ItemStack s = mc().player.getInventory().getItem(9 + i);
            int x = m.x + 4 + i % 9 * 18, y = m.y + 4 + i / 9 * 18;
            g.renderItem(s, x, y);
            g.renderItemDecorations(mc().font, s, x, y);
        }
    });
    static final Module SPEED = mod("speed", "Спидометр", PLAYER).hud(250, 70, (g, m) -> text(g, m, () -> {
        var p = mc().player;
        return new String[]{String.format("%.1f блок/с", Math.hypot(p.getX() - p.xo, p.getZ() - p.zo) * 20)};
    }));
    static final Module COMPASS = mod("compass", "Компас сверху", PLAYER).hud(150, 24, (g, m) -> {
        box(g, m, 140, 18);
        String[] names = {"Ю", "ЮЗ", "З", "СЗ", "С", "СВ", "В", "ЮВ"};
        float yaw = mc().player.getYRot();
        for (int i = 0; i < 8; i++) {
            float d = net.minecraft.util.Mth.wrapDegrees(i * 45 - yaw);
            if (Math.abs(d) < 80) g.drawCenteredString(mc().font, names[i], m.x + 70 + (int) (d * 0.75f), m.y + 5, Math.abs(d) < 22 ? Theme.accent(1) : Theme.text(0.7f));
        }
    });

    // Мир
    static final Module SKY = sky("sky", "Цвет и радуга неба", 270);
    static final Module FOG = sky("fog", "Цвет тумана", 290);
    static final Module CLOUDCOLOR = sky("cloudcolor", "Цвет облаков", 320);
    static final Module TIME = mod("time", "Своё время суток", WORLD).slider("Час", 18, 0, 24).check("Быстрая смена дня и ночи", false).info("Меняется только картинка у тебя");
    static final Module STARS = mod("stars", "Яркие звёзды", WORLD).slider("Яркость звёзд", 0.8f, 0, 1);

    // Сервер
    static final Module ONLINE = mod("online", "Игроков онлайн", SERVER).hud(180, 160, (g, m) -> text(g, m, () -> new String[]{
        "Онлайн: " + (mc().getConnection() == null ? 0 : mc().getConnection().getOnlinePlayers().size())}));
    static final Module CLOCK = mod("clock", "Часы", SERVER).hud(100, 92, (g, m) -> text(g, m, () -> {
        var t = java.time.LocalTime.now();
        return new String[]{String.format("%02d:%02d:%02d", t.getHour(), t.getMinute(), t.getSecond())};
    }));
    static final Module WATERMARK = mod("watermark", "Логотип Violet", SETTINGS).on().hud(6, 240, (g, m) -> {
        String name = "VIOLET CLIENT";
        box(g, m, mc().font.width(name) + 14, 18);
        int x = m.x + 7;
        for (int i = 0; i < name.length(); i++) {
            String c = name.substring(i, i + 1);
            g.drawString(mc().font, c, x, m.y + 5, Theme.rainbow(i * 0.04f, 1), true);
            x += mc().font.width(c);
        }
    });

    // Settings
    public static final Module THEME = mod("theme2", "Тема", SETTINGS).on()
        .slider("Оттенок", 270, 0, 360).slider("Плотность стекла", 0.7f, 0.3f, 1f)
        .slider("Скорость анимаций", 1f, 0.5f, 2.5f).check("Узор", true).check("Свечение под мышкой", true)
        .check("Радужная тема", false).slider("Скорость радуги", 0.5f, 0.1f, 3)
        .list("Вид узора", 0, "круги", "ромбы", "точки", "звёзды", "волны").slider("Яркость узора", 0.09f, 0.03f, 0.35f)
        .list("Стиль свечения", 1, "мягкое", "с кольцом", "радужный хвост").slider("Размер свечения", 1, 0.5f, 2).slider("Сила свечения", 0.3f, 0.1f, 0.8f)
        .list("Фон меню", 1, "пусто", "снег", "пузырьки", "радужные огни").list("Открытие меню", 1, "снизу", "увеличение", "сбоку")
        .slider("Фон HUD", 0.6f, 0, 1).list("Рамка HUD", 0, "цвет темы", "радуга", "нет");

    private static Module themeModule() { return THEME; }
    private static float hudAlpha() { return THEME.get(14); }
    private static Module sky(String id, String name, int hue) {
        return mod(id, name, WORLD).slider("Оттенок", hue, 0, 360).slider("Насыщенность", 0.6f, 0, 1).slider("Яркость", 0.9f, 0.1f, 1)
            .check("Радуга", true).slider("Скорость радуги", 0.5f, 0.1f, 3).info("Меняется только картинка у тебя");
    }
    private static int count(net.minecraft.world.item.Item item) {
        var inv = mc().player.getInventory();
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(item)) n += inv.getItem(i).getCount();
        return n;
    }
    private static void box(GuiGraphics g, Module m, int w, int h) {
        m.w = w; m.h = h;
        float alpha = hudAlpha();
        if (alpha > 0.02f) Theme.round(g, m.x, m.y, w, h, 5, Theme.color(0.6f, 0.13f, alpha));
        int frame = themeModule().settings.get(15).index();
        if (frame != 2) g.fill(m.x + 5, m.y, m.x + w - 5, m.y + 1, frame == 1 ? Theme.rainbow(m.y / 300f, 0.9f) : Theme.accent(0.85f));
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
        double t = System.currentTimeMillis() / 1000.0 * HANDS.get(9);
        int anim = HANDS.settings.get(8).index();
        float spin = anim == 1 ? (float) (t * 180 % 360) : 0;
        if (anim == 2) pose.translate(0, (float) Math.sin(t * 3) * 0.05f, 0);
        if (anim == 3) size *= 1 + (float) Math.sin(t * 4) * 0.08f;
        pose.mulPose(Axis.XP.rotationDegrees(HANDS.get(5)));
        pose.mulPose(Axis.YP.rotationDegrees(HANDS.get(6) * side + spin));
        pose.mulPose(Axis.ZP.rotationDegrees(HANDS.get(7) * side));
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
        ticks++;
        float hp = c.player.getHealth();
        if (lastHealth > 0 && hp < lastHealth - 0.05f) { lastDamage = lastHealth - hp; damageTime = System.currentTimeMillis(); }
        lastHealth = hp;
        if (AURA.enabled) aura(c);
        if (NORAIN.enabled) { c.level.setRainLevel(0f); c.level.setThunderLevel(0f); }
        applyOptions(c);
    }

    private static void aura(Minecraft c) {
        var p = c.player;
        int kind = AURA.settings.get(0).index(), shape = AURA.settings.get(1).index();
        int amount = Math.round(AURA.get(3));
        float radius = AURA.get(2);
        for (int i = 0; i < amount; i++) {
            double a = ticks * 0.35 + i * Math.PI * 2 / amount;
            double x = p.getX() + Math.cos(a) * radius, z = p.getZ() + Math.sin(a) * radius, y = p.getY() + 0.1;
            if (shape == 1) y = p.getY() + p.getBbHeight() + 0.35;
            if (shape == 2) y = p.getY() + (ticks % 40) / 20.0;
            if (shape == 3) { x = p.xo; z = p.zo; y = p.getY() + 0.2 + i * 0.2; }
            ParticleOptions particle = switch (kind) {
                case 0 -> new DustParticleOptions(Theme.rainbow(i / (float) amount, 1) & 0xFFFFFF, 0.8f);
                case 1 -> new DustParticleOptions(Theme.accent(1) & 0xFFFFFF, 0.8f);
                case 2 -> ParticleTypes.FLAME;
                case 3 -> ParticleTypes.END_ROD;
                default -> ParticleTypes.HEART;
            };
            if (kind != 4 || ticks % 8 == 0) c.level.addParticle(particle, x, y, z, 0, 0, 0);
        }
    }

    /** Временно меняет настройку игры и возвращает прежнее значение после выключения. */
    @SuppressWarnings("unchecked")
    private static <T> void override(OptionInstance<T> option, boolean active, T value) {
        if (active) {
            SAVED.putIfAbsent(option, option.get());
            if (!option.get().equals(value)) option.set(value);
        } else if (SAVED.containsKey(option)) option.set((T) SAVED.remove(option));
    }

    private static void applyOptions(Minecraft c) {
        var o = c.options;
        if (BRIGHT.enabled) {
            SAVED.putIfAbsent(o.gamma(), o.gamma().get());
            ((OptionInstanceAccessor) (Object) o.gamma()).violet$setValue((double) BRIGHT.get(0));
        } else if (SAVED.containsKey(o.gamma())) {
            ((OptionInstanceAccessor) (Object) o.gamma()).violet$setValue(SAVED.remove(o.gamma()));
        }
        boolean boost = BOOST.enabled;
        override(o.particles(), boost && BOOST.is(0) && !AURA.enabled, ParticleStatus.MINIMAL);
        override(o.cloudStatus(), boost && BOOST.is(1) && !CLOUDCOLOR.enabled, CloudStatus.OFF);
        override(o.entityShadows(), boost && BOOST.is(2), false);
        override(o.biomeBlendRadius(), boost && BOOST.is(3), 0);
        override(o.entityDistanceScaling(), boost && BOOST.is(4), 0.5);
        if (c.screen == null || !boost) override(o.renderDistance(), boost && BOOST.is(5), Math.round(BOOST.get(6)));
        override(o.bobView(), CAMERA.enabled && CAMERA.is(0), false);
        override(o.damageTiltStrength(), CAMERA.enabled && CAMERA.is(1), 0.0);
        override(o.fovEffectScale(), CAMERA.enabled && CAMERA.is(2), 0.0);
    }

    /** Предупреждения поверх экрана. */
    static void warnings(GuiGraphics g) {
        var p = mc().player;
        int w = g.guiWidth(), h = g.guiHeight(), line = h / 2 + 22;
        if (LOWHP.enabled && p.isAlive() && p.getHealth() <= LOWHP.get(0)) {
            float pulse = LOWHP.is(1) ? (float) (0.65 + 0.35 * Math.sin(System.currentTimeMillis() / 160.0)) : 0.8f;
            int red = (int) (pulse * 150) << 24 | 0xFF2850;
            g.fillGradient(0, 0, w, h / 5, red, 0x00FF2850);
            g.fillGradient(0, h - h / 5, w, h, 0x00FF2850, red);
            if (LOWHP.is(2)) { g.drawCenteredString(mc().font, "МАЛО ЗДОРОВЬЯ — ЛЕЧИСЬ", w / 2, line, 0xFFFF6680); line += 12; }
        }
        if (TOTEMWARN.enabled && !p.getOffhandItem().is(Items.TOTEM_OF_UNDYING) && count(Items.TOTEM_OF_UNDYING) > 0) {
            g.drawCenteredString(mc().font, "Возьми тотем в левую руку", w / 2, line, 0xFFFFD25E); line += 12;
        }
        if (ARMORWARN.enabled) for (EquipmentSlot slot : SLOTS) {
            ItemStack s = p.getItemBySlot(slot);
            if (s.isDamageableItem() && (s.getMaxDamage() - s.getDamageValue()) * 100f / s.getMaxDamage() < ARMORWARN.get(0)) {
                g.drawCenteredString(mc().font, "Ломается: " + s.getHoverName().getString(), w / 2, line, 0xFFFF9A5E);
                break;
            }
        }
    }

    static void restore(Minecraft c) {
        boolean b = BRIGHT.enabled, f = BOOST.enabled, k = CAMERA.enabled;
        BRIGHT.enabled = BOOST.enabled = CAMERA.enabled = false;
        applyOptions(c);
        c.options.save();
        BRIGHT.enabled = b; BOOST.enabled = f; CAMERA.enabled = k;
    }
}
