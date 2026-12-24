package de.nxclient;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

/** Sprache und Farbe, die im Nx Launcher ausgesucht wurden (config/nxlauncher.json). */
public final class Lang {
    private static boolean english;

    private Lang() {
    }

    public static void load() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("nxlauncher.json");
        if (!Files.exists(file)) {
            return;
        }
        try {
            JsonObject root = new Gson().fromJson(Files.readString(file), JsonObject.class);
            if (root.has("language")) {
                english = "en".equals(root.get("language").getAsString());
            }
            if (root.has("accent")) {
                String hex = root.get("accent").getAsString().replace("#", "");
                Ui.setAccent(Integer.parseInt(hex, 16));
            }
        } catch (Exception e) {
            NxClient.LOGGER.warn("nxlauncher.json konnte nicht gelesen werden", e);
        }
    }

    public static String t(String de, String en) {
        return english ? en : de;
    }
}
