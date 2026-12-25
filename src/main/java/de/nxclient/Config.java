package de.nxclient;

import de.nxclient.builder.AutoBuilder;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

/** Speichert die Einstellungen in config/nxclient.json. */
public final class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("nxclient.json");

    private Config() {
    }

    public static void load() {
        if (!Files.exists(FILE)) {
            return;
        }
        try {
            JsonObject root = GSON.fromJson(Files.readString(FILE), JsonObject.class);
            if (root == null) {
                return;
            }
            for (Module m : Module.values()) {
                if (!root.has(m.name())) {
                    continue;
                }
                JsonObject o = root.getAsJsonObject(m.name());
                m.enabled = o.get("enabled").getAsBoolean();
                m.x = Math.clamp(o.get("x").getAsDouble(), 0.0, 1.0);
                m.y = Math.clamp(o.get("y").getAsDouble(), 0.0, 1.0);
            }
            if (root.has("musicPlace")) {
                Music.place = Math.floorMod(root.get("musicPlace").getAsInt(), 3);
            }
            if (root.has("hopperSpeed")) {
                HopperSpeed.setStep(root.get("hopperSpeed").getAsInt());
            }
            if (root.has("buildSpeed")) {
                AutoBuilder.speed = Math.floorMod(root.get("buildSpeed").getAsInt(), 4);
            }
            if (root.has("buildClear")) {
                AutoBuilder.clear = root.get("buildClear").getAsBoolean();
            }
            int version = root.has("version") ? root.get("version").getAsInt() : 1;
            if (version < 3 && Module.ARMOR.x == 0.99 && Module.ARMOR.y == 0.95) {
                // Unten rechts steht jetzt die Musik.
                Module.ARMOR.y = Module.ARMOR.defaultY;
            }
            if (version < 2) {
                // Der Totem-Zähler war in 2.10 leicht zu übersehen, darum einmal wieder an seinen Platz und an.
                Module.TOTEMS.enabled = true;
                Module.TOTEMS.x = Module.TOTEMS.defaultX;
                Module.TOTEMS.y = Module.TOTEMS.defaultY;
            }
        } catch (Exception e) {
            NxClient.LOGGER.warn("Einstellungen konnten nicht geladen werden", e);
        }
    }

    public static void save() {
        JsonObject root = new JsonObject();
        root.addProperty("version", 3);
        root.addProperty("musicPlace", Music.place);
        root.addProperty("hopperSpeed", HopperSpeed.step());
        root.addProperty("buildSpeed", AutoBuilder.speed);
        root.addProperty("buildClear", AutoBuilder.clear);
        for (Module m : Module.values()) {
            JsonObject o = new JsonObject();
            o.addProperty("enabled", m.enabled);
            o.addProperty("x", m.x);
            o.addProperty("y", m.y);
            root.add(m.name(), o);
        }
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(root));
        } catch (Exception e) {
            NxClient.LOGGER.warn("Einstellungen konnten nicht gespeichert werden", e);
        }
    }
}
