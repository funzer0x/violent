package dev.violet;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

public final class Config {
    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("violet.json"); }

    public static void save() {
        JsonObject root = new JsonObject();
        for (Module m : Modules.ALL) {
            JsonObject o = new JsonObject();
            o.addProperty("enabled", m.enabled);
            o.addProperty("x", m.x);
            o.addProperty("y", m.y);
            for (Module.Setting s : m.settings) o.addProperty(s.name, s.value);
            root.add(m.id, o);
        }
        try { Files.writeString(file(), new GsonBuilder().setPrettyPrinting().create().toJson(root)); }
        catch (Exception e) { e.printStackTrace(); }
    }

    public static void load() {
        if (!Files.exists(file())) return;
        try {
            JsonObject root = JsonParser.parseString(Files.readString(file())).getAsJsonObject();
            for (Module m : Modules.ALL) {
                if (!root.has(m.id)) continue;
                JsonObject o = root.getAsJsonObject(m.id);
                if (o.has("enabled")) m.enabled = o.get("enabled").getAsBoolean();
                if (o.has("x")) m.x = o.get("x").getAsInt();
                if (o.has("y")) m.y = o.get("y").getAsInt();
                for (Module.Setting s : m.settings)
                    if (o.has(s.name)) s.value = Math.max(s.min, Math.min(s.max, o.get(s.name).getAsFloat()));
            }
            Modules.THEME.enabled = true;
        } catch (Exception e) { e.printStackTrace(); }
    }
}
