package de.nxclient;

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
            if (root.has("hopperPerSec")) {
                HopperSpeed.setPerSec(root.get("hopperPerSec").getAsInt());
            }
            if (root.has("growth")) {
                com.google.gson.JsonObject growth = root.getAsJsonObject("growth");
                for (int i = 0; i < GrowthSpeed.PLANTS.size(); i++) {
                    String key = GrowthSpeed.PLANTS.get(i).key();
                    if (growth.has(key)) {
                        GrowthSpeed.setLevel(i, growth.get(key).getAsInt());
                    }
                }
            }
            if (root.has("smallItems")) {
                SmallItems.setRaw(root.get("smallItems").getAsFloat());
            }
            if (root.has("uiAccent")) {
                Ui.setAccent(root.get("uiAccent").getAsInt());
            }
            Overlays.loadColors(
                    root.has("chunkColor") ? root.get("chunkColor").getAsInt() : Overlays.chunkColor() & 0xFFFFFF,
                    root.has("hitboxColor") ? root.get("hitboxColor").getAsInt() : Overlays.hitboxColor() & 0xFFFFFF);
            if (root.has("blocks")) {
                BlockMarks.fromJson(root.getAsJsonArray("blocks"));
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
        root.addProperty("hopperPerSec", HopperSpeed.perSec());
        com.google.gson.JsonObject growth = new com.google.gson.JsonObject();
        for (int i = 0; i < GrowthSpeed.PLANTS.size(); i++) {
            growth.addProperty(GrowthSpeed.PLANTS.get(i).key(), GrowthSpeed.level(i));
        }
        root.add("growth", growth);
        root.addProperty("chunkColor", Overlays.chunkColor() & 0xFFFFFF);
        root.addProperty("hitboxColor", Overlays.hitboxColor() & 0xFFFFFF);
        root.add("blocks", BlockMarks.toJson());
        root.addProperty("uiAccent", Ui.accent() & 0xFFFFFF);
        root.addProperty("smallItems", SmallItems.raw());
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
