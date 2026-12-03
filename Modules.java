package dev.violet;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.violet.mixin.OptionInstanceAccessor;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import static dev.violet.Module.Category.*;

public final class Modules {
    public static final List<Module> ALL = new ArrayList<>();
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final ArrayDeque<Long> CLICKS = new ArrayDeque<>(), RIGHT = new ArrayDeque<>();
    private static final Map<Object, Object> SAVED = new IdentityHashMap<>();
    private static final List<Runnable> OPTIONS = new ArrayList<>();
    private static final List<Module> COSMETICS = new ArrayList<>(), WARNINGS = new ArrayList<>(), OVERLAYS = new ArrayList<>();
    private static final Map<Module, BooleanSupplier> CONDITIONS = new IdentityHashMap<>();
    private static final Map<Module, Integer> TINTS = new IdentityHashMap<>();
    private static boolean attackWasDown, useWasDown, jumpWasDown, forcedSprint, restoring, wasDead;
    private static long joined, damageTime, totalClicks, jumps, deaths, stopwatch, noticeTime;
    private static float zoom = 1f, lastHealth = -1, lastDamage, maxDamageTaken;
    private static double walked, maxSpeed;
    private static BlockPos deathPos, home;
    private static String notice = "";
    private static long lastFrame = System.nanoTime();
    private static int ticks;

    private static Module add(Module m) { ALL.add(m); return m; }
    private static Module mod(String id, String name, Module.Category c) { return add(new Module(id, name, c)); }
    private static Minecraft mc() { return Minecraft.getInstance(); }

    /** Строка информации на экране. */
    private static Module line(String id, String name, Module.Category c, Supplier<String> source) {
        return mod(id, name, c).hud((g, m) -> text(g, m, () -> new String[]{source.get()}));
    }
    /** Значок предмета и его количество в своём инвентаре. */
    private static Module counter(String id, String name, Module.Category c, Item item) {
        return mod(id, name, c).hud((g, m) -> {
            box(g, m, 44, 22);
            g.renderItem(new ItemStack(item), m.x + 3, m.y + 3);
            g.drawString(mc().font, String.valueOf(count(item)), m.x + 23, m.y + 7, Theme.text(1), true);
        });
    }
    private static Module warn(String id, String name, Module.Category c, String message, BooleanSupplier when) {
        Module m = mod(id, name, c).info(message);
        WARNINGS.add(m); CONDITIONS.put(m, when);
        return m;
    }
    /** Настройка игры: меняется, пока модуль включён, затем возвращается. */
    private static <T> Module option(String id, String name, Module.Category c, Function<Options, OptionInstance<T>> field, Function<Module, T> value) {
        Module m = mod(id, name, c);
        OPTIONS.add(() -> {
            boolean blocked = id.equals("o_particles") && COSMETICS.stream().anyMatch(x -> x.enabled);
            boolean wait = id.equals("o_distance") && mc().screen != null && m.enabled && !restoring;
            if (!wait) override(field.apply(mc().options), m.enabled && !restoring && !blocked, value.apply(m));
        });
        return m;
    }
    private static Module cosmetic(String id, String name, ParticleOptions particle) {
        Module m = mod("p_" + id, name, COSMETIC)
            .list("Форма", 0, "кольцо у ног", "нимб", "спираль", "след", "орбита", "крылья")
            .slider("Радиус", 0.8f, 0.3f, 2).slider("Количество", 2, 1, 6).slider("Скорость", 1, 0.2f, 3)
            .info("Частицы видишь только ты. Лучше смотреть через F5");
        COSMETICS.add(m); PARTICLES.put(m, particle);
        return m;
    }
    private static final Map<Module, ParticleOptions> PARTICLES = new IdentityHashMap<>();
    private static Module tint(String id, String name, int rgb) {
        Module m = mod(id, name, CAMERA).slider("Сила", 0.12f, 0.03f, 0.4f);
        OVERLAYS.add(m); TINTS.put(m, rgb);
        return m;
    }
    private static Module preset(String name, int hue, int pattern, int glow) {
        Module m = mod("preset_" + hue + "_" + pattern, "Тема: " + name, SETTINGS).info("Нажми, чтобы применить оформление");
        m.action = () -> {
            THEME.settings.get(0).value = hue; THEME.settings.get(5).value = 0;
            THEME.settings.get(7).value = pattern; THEME.settings.get(9).value = glow;
        };
        return m;
    }
    private static Module button(String id, String name, Runnable run) {
        Module m = mod(id, name, SETTINGS); m.action = run; return m;
    }

    // ===================== COMBAT =====================
    static final Module CROSSHAIR = mod("crosshair", "Свой прицел", COMBAT)
        .slider("Длина", 4, 1, 12).slider("Отступ", 2, 0, 8).slider("Толщина", 1, 1, 3).check("Точка", false)
        .list("Форма", 0, "крест", "буква T", "квадрат", "косой крест").list("Цвет", 0, "тема", "радуга", "белый", "зелёный", "красный")
        .check("Расширять после удара", true).check("Тёмная обводка", true).info("Заменяет стандартный прицел");
    static final Module HANDS = mod("hands", "Положение меча и рук", COMBAT)
        .slider("Вправо / влево", 0, -1, 1).slider("Выше / ниже", 0, -1, 1).slider("Дальше / ближе", 0, -1, 1)
        .slider("Размер", 1, 0.4f, 1.6f).check("Левая рука тоже", true)
        .slider("Наклон X", 0, -180, 180).slider("Поворот Y", 0, -180, 180).slider("Крен Z", 0, -180, 180)
        .list("Анимация", 0, "нет", "вращение", "покачивание", "пульс").slider("Скорость анимации", 1, 0.2f, 3).info("Только то, как руки выглядят у тебя на экране");
    static final Module CPS = mod("cps", "Счётчик CPS", COMBAT).hud((g, m) -> text(g, m, () -> new String[]{"CPS " + CLICKS.size() + " | " + RIGHT.size()}));
    static final Module COOLDOWN = mod("cooldown", "Перезарядка удара", COMBAT).hud((g, m) -> {
        float s = mc().player.getAttackStrengthScale(0f);
        box(g, m, 84, 14);
        g.fill(m.x + 6, m.y + 6, m.x + 6 + (int) (72 * s), m.y + 9, Theme.accent(1));
    });
    static final Module ARMOR = mod("armor", "Прочность брони", COMBAT).on().hud((g, m) -> {
        box(g, m, 80, 22);
        for (int i = 0; i < 4; i++) {
            ItemStack s = mc().player.getItemBySlot(SLOTS[i]);
            g.renderItem(s, m.x + 3 + i * 19, m.y + 3);
            g.renderItemDecorations(mc().font, s, m.x + 3 + i * 19, m.y + 3);
        }
    });
    static final Module TOTEMS = mod("totems", "Счётчик тотемов", COMBAT).hud((g, m) -> text(g, m, () -> new String[]{"Тотемы: " + count(Items.TOTEM_OF_UNDYING)}));
    static final Module WEAPON = mod("weapon", "Предмет в руке", COMBAT).hud((g, m) -> text(g, m, () -> {
        ItemStack s = mc().player.getMainHandItem();
        if (s.isEmpty()) return new String[]{"Рука пуста"};
        String d = s.isDamageableItem() ? "  " + (s.getMaxDamage() - s.getDamageValue()) + "/" + s.getMaxDamage() : "  x" + s.getCount();
        return new String[]{s.getHoverName().getString() + d};
    }));
    static final Module PEARL = mod("pearl", "Перезарядка жемчуга", COMBAT).hud((g, m) -> {
        float left = mc().player.getCooldowns().getCooldownPercent(new ItemStack(Items.ENDER_PEARL), 0f);
        box(g, m, 70, 22);
        g.renderItem(new ItemStack(Items.ENDER_PEARL), m.x + 3, m.y + 3);
        g.drawString(mc().font, String.valueOf(count(Items.ENDER_PEARL)), m.x + 22, m.y + 7, Theme.text(1), true);
        g.fill(m.x + 38, m.y + 10, m.x + 38 + (int) (26 * (1 - left)), m.y + 13, Theme.accent(1));
    });
    static final Module ARROWS = mod("arrows", "Счётчик стрел", COMBAT).hud((g, m) -> text(g, m, () -> new String[]{"Стрелы: " + (count(Items.ARROW) + count(Items.SPECTRAL_ARROW) + count(Items.TIPPED_ARROW))}));
    static final Module DAMAGE = mod("damage", "Последний полученный урон", COMBAT).hud((g, m) -> text(g, m, () -> new String[]{
        System.currentTimeMillis() - damageTime > 8000 ? "Урон: —" : String.format("Урон: -%.1f HP", lastDamage)}));

    static final Module LOWHP = mod("lowhp", "Тревога при низком HP", COMBAT)
        .slider("Порог HP", 8, 2, 16).check("Пульсация краёв", true).check("Подсказка текстом", true).info("Красные края экрана, когда пора лечиться");
    static final Module TOTEMWARN = mod("totemwarn", "Нет тотема в левой руке", COMBAT).info("Напоминает взять тотем, если он есть в инвентаре");
    static final Module ARMORWARN = mod("armorwarn", "Броня скоро сломается", COMBAT).slider("Порог, %", 15, 5, 50);
    static final Module ARMORPOINTS = line("armorpts", "Очки брони", COMBAT, () -> "Броня: " + mc().player.getArmorValue());
    static final Module TOTALCLICKS = line("totalclicks", "Всего ударов за сессию", COMBAT, () -> "Кликов ЛКМ: " + totalClicks);
    static final Module MAXDMG = line("maxdmg", "Самый сильный урон", COMBAT, () -> String.format("Макс. урон: %.1f", maxDamageTaken));
    static final Module DEATHS = line("deaths", "Смерти за сессию", COMBAT, () -> "Смертей: " + deaths);
    static final Module OFFHAND = line("offhand", "Левая рука", COMBAT, () -> "Левая: " + (mc().player.getOffhandItem().isEmpty() ? "пусто" : mc().player.getOffhandItem().getHoverName().getString()));
    static { warn("w_shield", "Щит почти сломан", COMBAT, "Щит скоро сломается", () -> low(mc().player.getOffhandItem(), 0.15f));
             warn("w_weapon", "Оружие почти сломано", COMBAT, "Предмет в руке скоро сломается", () -> low(mc().player.getMainHandItem(), 0.1f));
             warn("w_arrows", "Мало стрел", COMBAT, "Стрел меньше 8", () -> count(Items.ARROW) < 8); }

    // ===================== HEAL =====================
    static final Module HEALTH = mod("health", "Помощник здоровья", HEAL).hud((g, m) -> {
        var p = mc().player;
        float hp = p.getHealth(), max = p.getMaxHealth(), extra = p.getAbsorptionAmount();
        box(g, m, 118, 30);
        g.drawString(mc().font, String.format("HP %.1f  +%.1f  еда %d", hp, extra, p.getFoodData().getFoodLevel()), m.x + 6, m.y + 5, Theme.text(1), true);
        g.fill(m.x + 6, m.y + 18, m.x + 112, m.y + 23, 0x55000000);
        int color = hp / max > 0.6f ? 0xFF6CFF9A : hp / max > 0.3f ? 0xFFFFD25E : 0xFFFF5470;
        g.fill(m.x + 6, m.y + 18, m.x + 6 + (int) (106 * Math.min(1, hp / max)), m.y + 23, color);
    });
    static final Module HEALS = mod("heals", "Запас лечения", HEAL).hud((g, m) -> {
        box(g, m, 98, 30);
        net.minecraft.world.item.Item[] items = {Items.GOLDEN_APPLE, Items.ENCHANTED_GOLDEN_APPLE, Items.TOTEM_OF_UNDYING, Items.SPLASH_POTION, Items.COOKED_BEEF};
        for (int i = 0; i < items.length; i++) {
            int x = m.x + 3 + i * 19;
            g.renderItem(new ItemStack(items[i]), x, m.y + 2);
            g.drawCenteredString(mc().font, String.valueOf(count(items[i])), x + 8, m.y + 20, Theme.text(1));
        }
    });
    static final Module H_GAPPLE = counter("h_gapple", "Золотые яблоки", HEAL, Items.GOLDEN_APPLE);
    static final Module H_EGAPPLE = counter("h_egapple", "Зачарованные яблоки", HEAL, Items.ENCHANTED_GOLDEN_APPLE);
    static final Module H_SPLASH = counter("h_splash", "Взрывные зелья", HEAL, Items.SPLASH_POTION);
    static final Module H_LINGER = counter("h_linger", "Оседающие зелья", HEAL, Items.LINGERING_POTION);
    static final Module H_POTION = counter("h_potion", "Питьевые зелья", HEAL, Items.POTION);
    static final Module H_MILK = counter("h_milk", "Молоко", HEAL, Items.MILK_BUCKET);
    static final Module H_BEEF = counter("h_beef", "Стейки", HEAL, Items.COOKED_BEEF);
    static final Module H_CARROT = counter("h_carrot", "Золотая морковь", HEAL, Items.GOLDEN_CARROT);
    static final Module H_HONEY = counter("h_honey", "Мёд", HEAL, Items.HONEY_BOTTLE);
    static final Module H_CHORUS = counter("h_chorus", "Хорус", HEAL, Items.CHORUS_FRUIT);
    static final Module H_BREAD = counter("h_bread", "Хлеб", HEAL, Items.BREAD);
    static final Module H_PORK = counter("h_pork", "Свинина", HEAL, Items.COOKED_PORKCHOP);
    static final Module HPPCT = line("hppct", "HP в процентах", HEAL, () -> "HP " + Math.round(mc().player.getHealth() / mc().player.getMaxHealth() * 100) + "%");
    static final Module ABSORB = line("absorb", "Жёлтые сердца", HEAL, () -> String.format("Поглощение %.1f", mc().player.getAbsorptionAmount()));
    static final Module SATUR = line("satur", "Насыщение", HEAL, () -> String.format("Насыщение %.1f", mc().player.getFoodData().getSaturationLevel()));
    static final Module HUNGER = line("hunger", "Голод", HEAL, () -> "Еда " + mc().player.getFoodData().getFoodLevel() + "/20");
    static { warn("w_food", "Тревога: голод", HEAL, "Пора поесть", () -> mc().player.getFoodData().getFoodLevel() <= 8);
             warn("w_apple", "Кончаются яблоки", HEAL, "Золотых яблок меньше 3", () -> count(Items.GOLDEN_APPLE) < 3);
             warn("w_totems", "Не осталось тотемов", HEAL, "Тотемы закончились", () -> count(Items.TOTEM_OF_UNDYING) == 0);
             warn("w_fire", "Ты горишь", HEAL, "Ты горишь!", () -> mc().player.isOnFire()); }

    // ===================== ITEMS =====================
    static final Module I_TOTEM = counter("i_totem", "Тотемы", ITEMS, Items.TOTEM_OF_UNDYING);
    static final Module I_PEARLS = counter("i_pearls", "Жемчуг", ITEMS, Items.ENDER_PEARL);
    static final Module I_OBSIDIAN = counter("i_obsidian", "Обсидиан", ITEMS, Items.OBSIDIAN);
    static final Module I_CRYSTAL = counter("i_crystal", "Кристаллы Края", ITEMS, Items.END_CRYSTAL);
    static final Module I_WEB = counter("i_web", "Паутина", ITEMS, Items.COBWEB);
    static final Module I_XP = counter("i_xp", "Пузырьки опыта", ITEMS, Items.EXPERIENCE_BOTTLE);
    static final Module I_ECHEST = counter("i_echest", "Эндер-сундуки", ITEMS, Items.ENDER_CHEST);
    static final Module I_WATER = counter("i_water", "Вёдра воды", ITEMS, Items.WATER_BUCKET);
    static final Module I_LAVA = counter("i_lava", "Вёдра лавы", ITEMS, Items.LAVA_BUCKET);
    static final Module I_ROCKET = counter("i_rocket", "Фейерверки", ITEMS, Items.FIREWORK_ROCKET);
    static final Module I_WIND = counter("i_wind", "Заряды ветра", ITEMS, Items.WIND_CHARGE);
    static final Module I_TNT = counter("i_tnt", "Динамит", ITEMS, Items.TNT);
    static final Module I_SNOW = counter("i_snow", "Снежки", ITEMS, Items.SNOWBALL);
    static final Module I_ANCHOR = counter("i_anchor", "Якоря возрождения", ITEMS, Items.RESPAWN_ANCHOR);
    static final Module I_GLOW = counter("i_glow", "Светокамень", ITEMS, Items.GLOWSTONE);
    static final Module I_EGG = counter("i_egg", "Яйца", ITEMS, Items.EGG);
    static final Module INVENTORY = mod("inventory", "Инвентарь на экране", ITEMS).hud((g, m) -> {
        box(g, m, 168, 60);
        for (int i = 0; i < 27; i++) {
            ItemStack s = mc().player.getInventory().getItem(9 + i);
            int x = m.x + 4 + i % 9 * 18, y = m.y + 4 + i / 9 * 18;
            g.renderItem(s, x, y);
            g.renderItemDecorations(mc().font, s, x, y);
        }
    });
    static final Module FREE = line("free", "Свободные слоты", ITEMS, () -> {
        int n = 0;
        for (int i = 0; i < 36; i++) if (mc().player.getInventory().getItem(i).isEmpty()) n++;
        return "Свободно слотов: " + n;
    });
    static { warn("w_inv", "Инвентарь заполнен", ITEMS, "Инвентарь полон", () -> mc().player.getInventory().getFreeSlot() < 0); }

    // ===================== PLAYER =====================
    static final Module SPRINT = mod("sprint", "Автоспринт", PLAYER).on();
    static final Module ZOOM = mod("zoom", "Зум (клавиша C)", PLAYER).on().slider("Кратность", 4, 2, 10).check("Плавно", true);
    static final Module KEYS = mod("keys", "WASD, Space и мышь", PLAYER).on().hud((g, m) -> {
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
    static final Module EFFECTS = mod("effects", "Активные эффекты", PLAYER).hud((g, m) -> text(g, m, () -> {
        List<String> lines = new ArrayList<>();
        for (MobEffectInstance e : mc().player.getActiveEffects()) {
            String time = e.isInfiniteDuration() ? "∞" : String.format("%d:%02d", e.getDuration() / 1200, e.getDuration() / 20 % 60);
            lines.add(e.getEffect().value().getDisplayName().getString() + " " + (e.getAmplifier() + 1) + "  " + time);
        }
        if (lines.isEmpty()) lines.add("Нет эффектов");
        return lines.toArray(String[]::new);
    }));

    static final Module SPEED = mod("speed", "Спидометр", PLAYER).hud((g, m) -> text(g, m, () -> {
        var p = mc().player;
        return new String[]{String.format("%.1f блок/с", Math.hypot(p.getX() - p.xo, p.getZ() - p.zo) * 20)};
    }));
    static final Module COMPASS = mod("compass", "Компас сверху", PLAYER).hud((g, m) -> {
        box(g, m, 140, 18);
        String[] names = {"Ю", "ЮЗ", "З", "СЗ", "С", "СВ", "В", "ЮВ"};
        float yaw = mc().player.getYRot();
        for (int i = 0; i < 8; i++) {
            float d = net.minecraft.util.Mth.wrapDegrees(i * 45 - yaw);
            if (Math.abs(d) < 80) g.drawCenteredString(mc().font, names[i], m.x + 70 + (int) (d * 0.75f), m.y + 5, Math.abs(d) < 22 ? Theme.accent(1) : Theme.text(0.7f));
        }
    });

    static final Module XPLVL = line("xplvl", "Уровень опыта", PLAYER, () -> "Уровень " + mc().player.experienceLevel + "  " + (int) (mc().player.experienceProgress * 100) + "%");
    static final Module ANGLES = line("angles", "Углы взгляда", PLAYER, () -> String.format("Yaw %.1f  Pitch %.1f", net.minecraft.util.Mth.wrapDegrees(mc().player.getYRot()), mc().player.getXRot()));
    static final Module AIR = line("air", "Запас воздуха", PLAYER, () -> "Воздух " + Math.max(0, mc().player.getAirSupply() / 20) + " с");
    static final Module FALL = line("fall", "Высота падения", PLAYER, () -> String.format("Падение %.1f", mc().player.fallDistance));
    static final Module WALKED = line("walked", "Пройдено за сессию", PLAYER, () -> String.format("Пройдено %.0f бл.", walked));
    static final Module JUMPS = line("jumps", "Счётчик прыжков", PLAYER, () -> "Прыжков " + jumps);
    static final Module MAXSPEED = line("maxspeed", "Рекорд скорости", PLAYER, () -> String.format("Рекорд %.1f бл/с", maxSpeed));
    static final Module NAME = line("name", "Мой ник", PLAYER, () -> mc().player.getName().getString());
    static final Module STATE = line("state", "Состояние", PLAYER, () -> mc().player.isSprinting() ? "Бег" : mc().player.isShiftKeyDown() ? "Присед" : mc().player.isInWater() ? "В воде" : mc().player.onGround() ? "На земле" : "В воздухе");
    static final Module AUTOJUMP = option("o_autojump", "Автопрыжок (из игры)", PLAYER, o -> o.autoJump(), m -> true);
    static { warn("w_air", "Кончается воздух", PLAYER, "Всплывай!", () -> mc().player.getAirSupply() < 80); }

    // ===================== WORLD =====================
    static final Module SKY = sky("sky", "Цвет и радуга неба", 270);
    static final Module FOG = sky("fog", "Цвет тумана", 290);
    static final Module CLOUDCOLOR = sky("cloudcolor", "Цвет облаков", 320);
    static final Module TIME = mod("time", "Своё время суток", WORLD).slider("Час", 18, 0, 24).check("Быстрая смена дня и ночи", false).info("Меняется только картинка у тебя");
    static final Module STARS = mod("stars", "Яркие звёзды", WORLD).slider("Яркость звёзд", 0.8f, 0, 1);

    static final Module BRIGHT = mod("fullbright", "Fullbright", WORLD).slider("Яркость", 10, 2, 15);
    static final Module NORAIN = mod("norain", "Убрать дождь", WORLD);
    static final Module COORDS = mod("coords", "Координаты", WORLD).hud((g, m) -> text(g, m, () -> {
        var p = mc().player;
        return new String[]{String.format("XYZ %.0f %.0f %.0f  %s", p.getX(), p.getY(), p.getZ(), p.getDirection().getName())};
    }));
    static final Module NETHER = mod("nether", "Координаты для портала", WORLD).hud((g, m) -> text(g, m, () -> {
        var p = mc().player;
        boolean nether = mc().level.dimension() == net.minecraft.world.level.Level.NETHER;
        double k = nether ? 8 : 0.125;
        return new String[]{String.format("%s: %.0f / %.0f", nether ? "Верхний мир" : "Незер", p.getX() * k, p.getZ() * k)};
    }));
    static final Module BIOME = line("biome", "Биом", WORLD, () -> "Биом " + mc().level.getBiome(mc().player.blockPosition()).getRegisteredName().replace("minecraft:", ""));
    static final Module LIGHT = line("light", "Уровень света", WORLD, () -> "Свет " + mc().level.getMaxLocalRawBrightness(mc().player.blockPosition()));
    static final Module CHUNK = line("chunk", "Чанк", WORLD, () -> "Чанк " + (mc().player.getBlockX() >> 4) + " / " + (mc().player.getBlockZ() >> 4));
    static final Module UNDER = line("under", "Блок под ногами", WORLD, () -> mc().level.getBlockState(mc().player.blockPosition().below()).getBlock().getName().getString());
    static final Module LOOK = line("look", "Блок под прицелом", WORLD, () -> mc().hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
        ? mc().level.getBlockState(hit.getBlockPos()).getBlock().getName().getString() : "—");
    static final Module WEATHER = line("weather", "Погода", WORLD, () -> mc().level.isThundering() ? "Гроза" : mc().level.isRaining() ? "Дождь" : "Ясно");
    static final Module SPAWNDIST = line("spawndist", "Расстояние от 0 0", WORLD, () -> String.format("От центра %.0f", Math.hypot(mc().player.getX(), mc().player.getZ())));
    static final Module DEATHPOS = line("deathpos", "Место смерти", WORLD, () -> deathPos == null ? "Смертей не было" : "Смерть: " + deathPos.getX() + " " + deathPos.getY() + " " + deathPos.getZ());
    static final Module HOME = line("home", "Метка (где включил)", WORLD, () -> home == null ? "Метка..." : String.format("Метка: %.0f бл. (%d %d)", Math.sqrt(mc().player.blockPosition().distSqr(home)), home.getX(), home.getZ()));

    // ===================== COSMETIC =====================
    static {
        cosmetic("flame", "Огонь", ParticleTypes.FLAME);
        cosmetic("soul", "Синий огонь", ParticleTypes.SOUL_FIRE_FLAME);
        cosmetic("rod", "Белые искры", ParticleTypes.END_ROD);
        cosmetic("heart", "Сердечки", ParticleTypes.HEART);
        cosmetic("note", "Ноты", ParticleTypes.NOTE);
        cosmetic("enchant", "Руны", ParticleTypes.ENCHANT);
        cosmetic("cherry", "Лепестки вишни", ParticleTypes.CHERRY_LEAVES);
        cosmetic("snow", "Снежинки", ParticleTypes.SNOWFLAKE);
        cosmetic("portal", "Портал", ParticleTypes.PORTAL);
        cosmetic("spark", "Электричество", ParticleTypes.ELECTRIC_SPARK);
        cosmetic("happy", "Зелёные звёзды", ParticleTypes.HAPPY_VILLAGER);
        cosmetic("witch", "Магия ведьмы", ParticleTypes.WITCH);
        cosmetic("totem", "Искры тотема", ParticleTypes.TOTEM_OF_UNDYING);
        cosmetic("crit", "Криты", ParticleTypes.CRIT);
        cosmetic("glow", "Свечение", ParticleTypes.GLOW);
        cosmetic("cloud", "Облачка", ParticleTypes.CLOUD);
        cosmetic("firework", "Салют", ParticleTypes.FIREWORK);
    }

    // ===================== CAMERA =====================
    static final Module C_BOB = option("o_bob", "Без тряски при ходьбе", CAMERA, o -> o.bobView(), m -> false);
    static final Module C_TILT = option("o_tilt", "Без наклона от урона", CAMERA, o -> o.damageTiltStrength(), m -> 0.0);
    static final Module C_FOVFX = option("o_fovfx", "Постоянный угол обзора", CAMERA, o -> o.fovEffectScale(), m -> 0.0);
    static final Module C_FOV = option("o_fov", "Свой угол обзора", CAMERA, o -> o.fov(), m -> Math.round(m.get(0))).slider("FOV", 90, 30, 110);
    static final Module C_SENS = option("o_sens", "Своя чувствительность", CAMERA, o -> o.sensitivity(), m -> (double) m.get(0)).slider("Мышь", 0.5f, 0.05f, 1);
    static final Module C_DISTORT = option("o_distort", "Без искажений экрана", CAMERA, o -> o.screenEffectScale(), m -> 0.0);
    static final Module C_DARK = option("o_dark", "Без пульсации тьмы", CAMERA, o -> o.darknessEffectScale(), m -> 0.0);
    static final Module C_FLASH = option("o_flash", "Без вспышек молний", CAMERA, o -> o.hideLightningFlash(), m -> true);
    static final Module C_SUBS = option("o_subs", "Субтитры звуков", CAMERA, o -> o.showSubtitles(), m -> true);
    static final Module C_CHAT = option("o_chat", "Прозрачность чата", CAMERA, o -> o.chatOpacity(), m -> (double) m.get(0)).slider("Чат", 0.6f, 0.1f, 1);
    static final Module C_CHATBG = option("o_chatbg", "Фон текста чата", CAMERA, o -> o.textBackgroundOpacity(), m -> (double) m.get(0)).slider("Фон", 0.2f, 0, 1);
    static final Module C_SMOOTH = mod("smooth", "Кинокамера", CAMERA);
    static final Module BARS = mod("bars", "Киношные полосы", CAMERA).slider("Высота", 0.08f, 0.03f, 0.2f);
    static final Module VIGNETTE = mod("vignette", "Фиолетовая виньетка", CAMERA).slider("Сила", 0.4f, 0.1f, 0.9f).check("Радуга", false);
    static final Module FRAME = mod("frame", "Радужная рамка экрана", CAMERA).slider("Толщина", 2, 1, 6);
    static {
        tint("t_warm", "Тёплый фильтр", 0xFF9A3C); tint("t_cold", "Холодный фильтр", 0x3C8CFF); tint("t_violet", "Фиолетовый фильтр", 0x9B4DFF);
        tint("t_pink", "Розовый фильтр", 0xFF4DB8); tint("t_green", "Зелёный фильтр", 0x3CFF8A); tint("t_dark", "Затемнение", 0x000000);
    }

    // ===================== OPTIMIZATION =====================
    static final Module O_PARTICLES = option("o_particles", "Минимум частиц", OPTIMIZATION, o -> o.particles(), m -> ParticleStatus.MINIMAL).on();
    static final Module O_CLOUDS = option("o_clouds", "Без облаков", OPTIMIZATION, o -> o.cloudStatus(), m -> CloudStatus.OFF);
    static final Module O_SHADOWS = option("o_shadows", "Без теней существ", OPTIMIZATION, o -> o.entityShadows(), m -> false).on();
    static final Module O_BLEND = option("o_blend", "Без смешивания биомов", OPTIMIZATION, o -> o.biomeBlendRadius(), m -> 0).on();
    static final Module O_ENTITY = option("o_entity", "Дальность существ", OPTIMIZATION, o -> o.entityDistanceScaling(), m -> (double) (Math.round(m.get(0) * 4) / 4f)).slider("Множитель", 0.75f, 0.5f, 2);
    static final Module O_DIST = option("o_distance", "Дальность чанков", OPTIMIZATION, o -> o.renderDistance(), m -> Math.round(m.get(0))).slider("Чанки", 6, 2, 16);
    static final Module O_SIM = option("o_sim", "Дальность симуляции", OPTIMIZATION, o -> o.simulationDistance(), m -> Math.round(m.get(0))).slider("Чанки", 5, 5, 16);
    static final Module O_VSYNC = option("o_vsync", "Выключить VSync", OPTIMIZATION, o -> o.enableVsync(), m -> false);
    static final Module O_LIMIT = option("o_limit", "Лимит FPS", OPTIMIZATION, o -> o.framerateLimit(), m -> Math.round(m.get(0) / 10) * 10).slider("FPS", 120, 30, 260);
    static final Module O_LIGHT = option("o_ao", "Без мягкого освещения", OPTIMIZATION, o -> o.ambientOcclusion(), m -> false);
    static final Module O_BLUR = option("o_blur", "Без размытия в меню", OPTIMIZATION, o -> o.menuBackgroundBlurriness(), m -> 0).on();
    static final Module O_GLINTS = option("o_glints", "Без анимации чар", OPTIMIZATION, o -> o.glintSpeed(), m -> 0.0);
    static final Module O_GLINT = option("o_glint", "Без блеска чар", OPTIMIZATION, o -> o.glintStrength(), m -> 0.0);
    static final Module O_PANORAMA = option("o_pano", "Стоп панорама в меню", OPTIMIZATION, o -> o.panoramaSpeed(), m -> 0.0);
    static final Module FPS = mod("fps", "FPS и память", OPTIMIZATION).on().hud((g, m) -> text(g, m, () -> {
        Runtime r = Runtime.getRuntime();
        return new String[]{"FPS " + mc().getFps() + (m.is(0) ? "  " + (r.totalMemory() - r.freeMemory()) / 1048576 + " MB" : "")};
    })).check("Показывать память", true);

    static final Module MEMORY = line("memory", "Память в процентах", OPTIMIZATION, () -> {
        Runtime r = Runtime.getRuntime();
        return "ОЗУ " + (r.totalMemory() - r.freeMemory()) * 100 / r.maxMemory() + "%";
    });
    static final Module FRAMETIME = line("frametime", "Время кадра", OPTIMIZATION, () -> String.format("Кадр %.1f мс", 1000f / Math.max(1, mc().getFps())));
    static final Module GC = button("gc", "Очистить память", System::gc);
    static { warn("w_fps", "Тревога: низкий FPS", OPTIMIZATION, "FPS ниже 25", () -> mc().getFps() < 25); }

    // ===================== SERVER =====================
    static final Module PING = mod("ping", "Пинг", SERVER).hud((g, m) -> text(g, m, () -> {
        PlayerInfo i = mc().getConnection() == null ? null : mc().getConnection().getPlayerInfo(mc().player.getUUID());
        return new String[]{"Ping " + (i == null ? 0 : i.getLatency()) + " ms"};
    }));
    static final Module ADDRESS = mod("address", "Адрес сервера", SERVER).hud((g, m) -> text(g, m, () ->
        new String[]{mc().getCurrentServer() == null ? "Одиночная игра" : mc().getCurrentServer().ip}));
    static final Module SESSION = mod("session", "Время сессии", SERVER).hud((g, m) -> text(g, m, () -> {
        long s = joined == 0 ? 0 : (System.currentTimeMillis() - joined) / 1000;
        return new String[]{String.format("Сессия %02d:%02d:%02d", s / 3600, s / 60 % 60, s % 60)};
    }));

    static final Module ONLINE = mod("online", "Игроков онлайн", SERVER).hud((g, m) -> text(g, m, () -> new String[]{
        "Онлайн: " + (mc().getConnection() == null ? 0 : mc().getConnection().getOnlinePlayers().size())}));
    static final Module CLOCK = mod("clock", "Часы", SERVER).hud((g, m) -> text(g, m, () -> {
        var t = java.time.LocalTime.now();
        return new String[]{String.format("%02d:%02d:%02d", t.getHour(), t.getMinute(), t.getSecond())};
    }));
    static final Module DATE = line("date", "Дата", SERVER, () -> java.time.LocalDate.now().toString());
    static final Module STOPWATCH = line("stopwatch", "Секундомер", SERVER, () -> {
        long s = stopwatch == 0 ? 0 : (System.currentTimeMillis() - stopwatch) / 1000;
        return String.format("Секундомер %02d:%02d", s / 60, s % 60);
    });
    static final Module DIM = line("dim", "Измерение", SERVER, () -> mc().level.dimension() == Level.NETHER ? "Незер" : mc().level.dimension() == Level.END ? "Край" : "Обычный мир");
    static final Module GAMETIME = line("gametime", "Игровое время мира", SERVER, () -> "Тиков мира " + mc().level.getGameTime());
    static final Module RES = line("res", "Разрешение окна", SERVER, () -> mc().getWindow().getScreenWidth() + "x" + mc().getWindow().getScreenHeight());
    static final Module WORLDDAY = line("worldday", "День мира", SERVER, () -> "День " + (mc().level.getGameTime() / 24000 + 1));
    static final Module PINGQ = line("pingq", "Качество связи", SERVER, () -> ping() < 60 ? "Связь отличная" : ping() < 120 ? "Связь хорошая" : "Связь слабая");
    static { warn("w_ping", "Тревога: высокий пинг", SERVER, "Высокий пинг", () -> ping() > 200);
             warn("w_break", "Напоминание отдохнуть", SERVER, "Ты играешь больше часа — разомнись", () -> joined > 0 && System.currentTimeMillis() - joined > 3600000);
             warn("w_night", "Напоминание: поздно", SERVER, "Уже поздно, пора спать", () -> java.time.LocalTime.now().getHour() < 5); }

    // ===================== SETTINGS =====================
    public static final Module THEME = mod("theme2", "Тема", SETTINGS).on()
        .slider("Оттенок", 270, 0, 360).slider("Плотность стекла", 0.7f, 0.3f, 1f)
        .slider("Скорость анимаций", 1f, 0.5f, 2.5f).check("Узор", true).check("Свечение под мышкой", true)
        .check("Радужная тема", false).slider("Скорость радуги", 0.5f, 0.1f, 3)
        .list("Вид узора", 0, "круги", "ромбы", "точки", "звёзды", "волны").slider("Яркость узора", 0.09f, 0.03f, 0.35f)
        .list("Стиль свечения", 1, "мягкое", "с кольцом", "радужный хвост").slider("Размер свечения", 1, 0.5f, 2).slider("Сила свечения", 0.3f, 0.1f, 0.8f)
        .list("Фон меню", 1, "пусто", "снег", "пузырьки", "радужные огни").list("Открытие меню", 1, "снизу", "увеличение", "сбоку")
        .slider("Фон HUD", 0.6f, 0, 1).list("Рамка HUD", 0, "цвет темы", "радуга", "нет");
    static final Module WATERMARK = mod("watermark", "Логотип Violet", SETTINGS).on().hud((g, m) -> {
        String name = "VIOLET CLIENT";
        box(g, m, mc().font.width(name) + 14, 18);
        int x = m.x + 7;
        for (int i = 0; i < name.length(); i++) {
            String c = name.substring(i, i + 1);
            g.drawString(mc().font, c, x, m.y + 5, Theme.rainbow(i * 0.04f, 1), true);
            x += mc().font.width(c);
        }
    });

    static final Module ARRAYLIST = mod("arraylist", "Список включённых", SETTINGS).hud((g, m) -> {
        int row = 0, width = 100;
        for (Module x : ALL) {
            if (!x.enabled || x.action != null || x.category == SETTINGS || row >= 18) continue;
            g.drawString(mc().font, x.name, m.x + 4, m.y + 2 + row * 10, Theme.rainbow(row * 0.05f, 1), true);
            width = Math.max(width, mc().font.width(x.name) + 8);
            row++;
        }
        m.w = width; m.h = Math.max(12, row * 10 + 4);
    });
    static final Module NOTIFY = mod("notify", "Уведомления о модулях", SETTINGS).on();
    static {
        preset("Аметист", 270, 0, 1); preset("Сакура", 325, 3, 0); preset("Океан", 205, 4, 1); preset("Изумруд", 145, 1, 0);
        preset("Закат", 20, 4, 2); preset("Рубин", 350, 1, 1); preset("Золото", 45, 3, 0); preset("Неон", 180, 2, 2);
        preset("Галактика", 250, 3, 2); preset("Лаванда", 285, 2, 0);
        button("b_hud", "Расставить HUD заново", () -> { for (Module m : ALL) { m.x = -1; m.y = -1; } });
        button("b_off", "Выключить все модули", () -> { for (Module m : ALL) if (m != THEME) m.enabled = false; });
        button("b_watch", "Сбросить секундомер", () -> stopwatch = System.currentTimeMillis());
    }

    private static int ping() {
        if (mc().getConnection() == null || mc().player == null) return 0;
        PlayerInfo i = mc().getConnection().getPlayerInfo(mc().player.getUUID());
        return i == null ? 0 : i.getLatency();
    }
    private static boolean low(ItemStack s, float part) {
        return s.isDamageableItem() && s.getMaxDamage() - s.getDamageValue() < s.getMaxDamage() * part;
    }
    private static int count(Item item) {
        var inv = mc().player.getInventory();
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i).is(item)) n += inv.getItem(i).getCount();
        return n;
    }
    private static Module sky(String id, String name, int hue) {
        return mod(id, name, WORLD).slider("Оттенок", hue, 0, 360).slider("Насыщенность", 0.6f, 0, 1).slider("Яркость", 0.9f, 0.1f, 1)
            .check("Радуга", true).slider("Скорость радуги", 0.5f, 0.1f, 3).info("Меняется только картинка у тебя");
    }
    private static void box(GuiGraphics g, Module m, int w, int h) {
        m.w = w; m.h = h;
        float alpha = THEME.get(14);
        if (alpha > 0.02f) Theme.round(g, m.x, m.y, w, h, 5, Theme.color(0.6f, 0.13f, alpha));
        int frame = THEME.settings.get(15).index();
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

    static void toggle(Module m) {
        if (m.action != null) { m.action.run(); notice = "✔ " + m.name; }
        else {
            m.enabled = !m.enabled;
            notice = (m.enabled ? "+ " : "− ") + m.name;
            if (m == HOME) home = null;
            if (m == STOPWATCH) stopwatch = System.currentTimeMillis();
        }
        noticeTime = System.currentTimeMillis();
    }

    static void frame(boolean zoomHeld) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        float target = ZOOM.enabled && zoomHeld ? ZOOM.get(0) : 1f;
        zoom = ZOOM.is(1) ? zoom + (target - zoom) * Math.min(1f, dt * 12f) : target;

        long ms = System.currentTimeMillis();
        boolean down = mc().options.keyAttack.isDown(), use = mc().options.keyUse.isDown();
        if (down && !attackWasDown) { CLICKS.add(ms); totalClicks++; }
        if (use && !useWasDown) RIGHT.add(ms);
        attackWasDown = down; useWasDown = use;
        while (!CLICKS.isEmpty() && ms - CLICKS.peek() > 1000) CLICKS.poll();
        while (!RIGHT.isEmpty() && ms - RIGHT.peek() > 1000) RIGHT.poll();
    }

    static void tick(Minecraft c) {
        if (c.player == null || c.level == null) { joined = 0; return; }
        if (joined == 0) joined = System.currentTimeMillis();
        ticks++;
        var p = c.player;

        boolean sprint = SPRINT.enabled && !c.options.toggleSprint().get() && c.screen == null && c.options.keyUp.isDown();
        if (sprint) { c.options.keySprint.setDown(true); forcedSprint = true; }
        else if (forcedSprint) { c.options.keySprint.setDown(false); forcedSprint = false; }
        if (NORAIN.enabled) { c.level.setRainLevel(0f); c.level.setThunderLevel(0f); }

        float hp = p.getHealth();
        if (lastHealth > 0 && hp < lastHealth - 0.05f) { lastDamage = lastHealth - hp; maxDamageTaken = Math.max(maxDamageTaken, lastDamage); damageTime = System.currentTimeMillis(); }
        lastHealth = hp;
        boolean dead = p.isDeadOrDying();
        if (dead && !wasDead) { deaths++; deathPos = p.blockPosition(); }
        wasDead = dead;
        double step = Math.hypot(p.getX() - p.xo, p.getZ() - p.zo);
        if (step < 5) { walked += step; maxSpeed = Math.max(maxSpeed, step * 20); }
        boolean jump = c.options.keyJump.isDown() && c.screen == null;
        if (jump && !jumpWasDown) jumps++;
        jumpWasDown = jump;
        if (HOME.enabled && home == null) home = p.blockPosition();
        c.options.smoothCamera = C_SMOOTH.enabled || (c.options.smoothCamera && !smoothForced);
        smoothForced = C_SMOOTH.enabled;
        particles(c);
        applyOptions(c);
    }
    private static boolean smoothForced;

    private static void particles(Minecraft c) {
        var p = c.player;
        for (Module m : COSMETICS) {
            if (!m.enabled) continue;
            int shape = m.settings.get(0).index(), amount = Math.round(m.get(2));
            float radius = m.get(1);
            for (int i = 0; i < amount; i++) {
                double a = ticks * 0.35 * m.get(3) + i * Math.PI * 2 / amount;
                double x = p.getX() + Math.cos(a) * radius, z = p.getZ() + Math.sin(a) * radius, y = p.getY() + 0.1;
                if (shape == 1) y = p.getY() + p.getBbHeight() + 0.35;
                if (shape == 2) y = p.getY() + (ticks % 40) / 20.0;
                if (shape == 3) { x = p.xo; z = p.zo; y = p.getY() + 0.2 + i * 0.2; }
                if (shape == 4) y = p.getY() + 1 + Math.sin(a * 2) * 0.6;
                if (shape == 5) {
                    double yaw = Math.toRadians(p.getYRot()), side = (i % 2 == 0 ? 1 : -1) * (0.3 + (i / 2) * 0.3 * radius);
                    x = p.getX() + Math.cos(yaw) * side + Math.sin(yaw) * 0.35;
                    z = p.getZ() + Math.sin(yaw) * side - Math.cos(yaw) * 0.35;
                    y = p.getY() + 1.1 + (i / 2) * 0.2 + Math.sin(ticks * 0.2) * 0.1;
                }
                c.level.addParticle(PARTICLES.get(m), x, y, z, 0, 0, 0);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> void override(OptionInstance<T> option, boolean active, T value) {
        if (active) {
            SAVED.putIfAbsent(option, option.get());
            if (!option.get().equals(value)) option.set(value);
        } else if (SAVED.containsKey(option)) option.set((T) SAVED.remove(option));
    }

    private static void applyOptions(Minecraft c) {
        var gamma = c.options.gamma();
        if (BRIGHT.enabled && !restoring) {
            SAVED.putIfAbsent(gamma, gamma.get());
            ((OptionInstanceAccessor) (Object) gamma).violet$setValue((double) BRIGHT.get(0));
        } else if (SAVED.containsKey(gamma)) ((OptionInstanceAccessor) (Object) gamma).violet$setValue(SAVED.remove(gamma));
        for (Runnable r : OPTIONS) r.run();
    }

    /** Фильтры, предупреждения и уведомления поверх экрана. */
    static void warnings(GuiGraphics g) {
        var p = mc().player;
        int w = g.guiWidth(), h = g.guiHeight(), row = h / 2 + 22;
        for (Module m : OVERLAYS) if (m.enabled) g.fill(0, 0, w, h, (int) (m.get(0) * 255) << 24 | TINTS.get(m));
        if (VIGNETTE.enabled) {
            int edge = VIGNETTE.is(1) ? Theme.rainbow(0, VIGNETTE.get(0)) : Theme.accent(VIGNETTE.get(0));
            g.fillGradient(0, 0, w, h / 4, edge, edge & 0xFFFFFF);
            g.fillGradient(0, h - h / 4, w, h, edge & 0xFFFFFF, edge);
        }
        if (BARS.enabled) { int b = (int) (h * BARS.get(0)); g.fill(0, 0, w, b, 0xFF000000); g.fill(0, h - b, w, h, 0xFF000000); }
        if (FRAME.enabled) {
            int t = Math.round(FRAME.get(0));
            g.fill(0, 0, w, t, Theme.rainbow(0, 0.9f)); g.fill(w - t, 0, w, h, Theme.rainbow(0.25f, 0.9f));
            g.fill(0, h - t, w, h, Theme.rainbow(0.5f, 0.9f)); g.fill(0, 0, t, h, Theme.rainbow(0.75f, 0.9f));
        }
        if (LOWHP.enabled && p.isAlive() && p.getHealth() <= LOWHP.get(0)) {
            float pulse = LOWHP.is(1) ? (float) (0.65 + 0.35 * Math.sin(System.currentTimeMillis() / 160.0)) : 0.8f;
            int red = (int) (pulse * 150) << 24 | 0xFF2850;
            g.fillGradient(0, 0, w, h / 5, red, 0x00FF2850);
            g.fillGradient(0, h - h / 5, w, h, 0x00FF2850, red);
            if (LOWHP.is(2)) { g.drawCenteredString(mc().font, "МАЛО ЗДОРОВЬЯ — ЛЕЧИСЬ", w / 2, row, 0xFFFF6680); row += 12; }
        }
        if (TOTEMWARN.enabled && !p.getOffhandItem().is(Items.TOTEM_OF_UNDYING) && count(Items.TOTEM_OF_UNDYING) > 0) {
            g.drawCenteredString(mc().font, "Возьми тотем в левую руку", w / 2, row, 0xFFFFD25E); row += 12;
        }
        if (ARMORWARN.enabled) for (EquipmentSlot slot : SLOTS) {
            if (low(p.getItemBySlot(slot), ARMORWARN.get(0) / 100f)) {
                g.drawCenteredString(mc().font, "Броня скоро сломается", w / 2, row, 0xFFFF9A5E); row += 12; break;
            }
        }
        for (Module m : WARNINGS) if (m.enabled && CONDITIONS.get(m).getAsBoolean()) {
            g.drawCenteredString(mc().font, m.info, w / 2, row, 0xFFFFD25E); row += 12;
        }
        if (NOTIFY.enabled && System.currentTimeMillis() - noticeTime < 1800) {
            int nw = mc().font.width(notice) + 16;
            Theme.round(g, w - nw - 6, h - 46, nw, 18, 6, Theme.color(0.6f, 0.15f, 0.85f));
            g.drawString(mc().font, notice, w - nw + 2, h - 41, Theme.text(1), true);
        }
    }

    /** Новым элементам HUD подбирается свободное место. */
    static void place(Module m, int width, int height) {
        for (int x = 4; x < width - 80; x += 124)
            for (int y = 4; y < height - 40; y += 6) {
                boolean free = true;
                for (Module o : ALL)
                    if (o != m && o.hud != null && o.enabled && o.x >= 0 && x < o.x + o.w + 4 && x + 120 > o.x && y < o.y + o.h + 3 && y + 24 > o.y) { free = false; break; }
                if (free) { m.x = x; m.y = y; return; }
            }
        m.x = 4; m.y = 4;
    }

    static void restore(Minecraft c) {
        restoring = true;
        applyOptions(c);
        c.options.save();
        restoring = false;
    }
}
