package dev.violet;

import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.attribute.EnvironmentAttribute;

/** Только визуальные изменения неба и времени на своём экране. */
public final class World {
    private static final Map<Object, String> NAMES = new IdentityHashMap<>();

    public static Object visual(EnvironmentAttribute<?> attribute, Object original) {
        String name = NAMES.get(attribute);
        if (name == null) {
            name = String.valueOf(BuiltInRegistries.ENVIRONMENT_ATTRIBUTE.getKey(attribute));
            NAMES.put(attribute, name);
        }
        if (original instanceof Integer color) {
            if (name.endsWith("sky_color") && Modules.SKY.enabled) return tint(color, Modules.SKY, 0);
            if (name.endsWith("fog_color") && Modules.FOG.enabled) return tint(color, Modules.FOG, 0.08f);
            if (name.endsWith("cloud_color") && Modules.CLOUDCOLOR.enabled) return tint(color, Modules.CLOUDCOLOR, 0.5f);
        } else if (original instanceof Float) {
            if (Modules.TIME.enabled) {
                float angle = (Modules.TIME.get(0) - 12f) * 15f;
                if (Modules.TIME.is(1)) angle = (System.currentTimeMillis() % 20000L) * 0.018f;
                if (name.endsWith("sun_angle") || name.endsWith("star_angle")) return angle;
                if (name.endsWith("moon_angle")) return angle + 180f;
            }
            if (name.endsWith("star_brightness") && Modules.STARS.enabled) return Modules.STARS.get(0);
        }
        return null;
    }

    /** Настройки: 0 оттенок, 1 насыщенность, 2 яркость, 3 радуга, 4 скорость. */
    private static int tint(int original, Module m, float shift) {
        float hue = m.get(0) / 360f;
        if (m.is(3)) hue = (System.currentTimeMillis() % 100000L) / 10000f * m.get(4);
        int rgb = java.awt.Color.HSBtoRGB(hue + shift, m.get(1), m.get(2)) & 0xFFFFFF;
        return original & 0xFF000000 | rgb;
    }
}
