package de.nxclient;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import de.nxclient.mixin.GameRendererAccessor;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** Die eigenen Nx-Shader: welcher an ist und wie genau er rechnet. Licht und Wasser macht {@link WorldLight}. */
public final class Shaders {
    public record Look(String id, String de, String en, String infoDe, String infoEn) {
        public String title() {
            return Lang.t(this.de, this.en);
        }

        public String info() {
            return Lang.t(this.infoDe, this.infoEn);
        }

    }

    public static final List<Look> LOOKS = List.of(
            new Look("real", "Realistisch", "Realistic", "Schatten, Wasser, Himmel", "Shadows, water, sky"),
            new Look("gold", "Goldene Stunde", "Golden hour", "Warme Sonnenstrahlen", "Warm sun rays"),
            new Look("fantasy", "Lila Traumwelt", "Violet fantasy", "Zauberhaft in Lila", "Magical and violet"),
            new Look("dream", "Traum", "Dream", "Weich und leuchtend", "Soft and glowing"),
            new Look("cinema", "Kino", "Cinema", "Tief und dramatisch", "Deep and dramatic"),
            new Look("pvp", "PvP", "PvP", "Klar, kostet kaum FPS", "Clear, costs few FPS"),
            new Look("comic", "Comic", "Comic", "Mit schwarzen Umrissen", "With black outlines"),
            new Look("retro", "Retro", "Retro", "Wie ein alter Fernseher", "Like an old TV"),
            new Look("noir", "Schwarz-Weiß", "Black and white", "Alter Film", "Old movie"));
    /** Namen aus Version 2.22, damit eine alte Auswahl erhalten bleibt. */
    private static final Map<String, String> OLD = Map.of("vivid", "pvp", "glow", "real", "sunset", "gold", "violet", "fantasy");

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("nxshader.json");
    /** Kennung vom ausgesuchten Shader, leer = aus. */
    private static String selected = "";
    /** 0 = niedrig, 1 = mittel, 2 = hoch. */
    private static int quality = 1;

    private Shaders() {
    }

    public static void load() {
        if (!Files.exists(FILE)) {
            return;
        }
        try {
            JsonObject root = new Gson().fromJson(Files.readString(FILE), JsonObject.class);
            String saved = root == null || !root.has("shader") ? "" : root.get("shader").getAsString();
            String wanted = OLD.getOrDefault(saved, saved);
            if (root != null && root.has("quality")) {
                quality = Math.clamp(root.get("quality").getAsInt(), 0, 2);
            }
            selected = LOOKS.stream().anyMatch(look -> look.id().equals(wanted)) ? wanted : "";
        } catch (Exception e) {
            NxClient.LOGGER.warn("Shader-Auswahl konnte nicht geladen werden", e);
        }
    }

    public static boolean isOn(Look look) {
        return look.id().equals(selected);
    }

    /** Noch einmal derselbe Shader schaltet ihn wieder aus. */
    public static void toggle(Look look) {
        selected = isOn(look) ? "" : look.id();
        save();
    }

    public static String selected() {
        return selected;
    }

    public static int quality() {
        return quality;
    }

    public static String qualityName() {
        return switch (quality) {
            case 0 -> Lang.t("Niedrig", "Low");
            case 1 -> Lang.t("Mittel", "Medium");
            default -> Lang.t("Hoch", "High");
        };
    }

    public static void nextQuality() {
        quality = (quality + 1) % 3;
        save();
    }

    private static void save() {
        JsonObject root = new JsonObject();
        root.addProperty("shader", selected);
        root.addProperty("quality", quality);
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, root.toString());
        } catch (Exception e) {
            NxClient.LOGGER.warn("Shader-Auswahl konnte nicht gespeichert werden", e);
        }
    }

    /** Sorgt dafür, dass der ausgesuchte Shader an ist. Effekte von Minecraft selbst haben Vorrang. */
    public static void tick(Minecraft mc) {
        if (mc.level == null) {
            return;
        }
        Identifier current = mc.gameRenderer.currentPostEffect();
        boolean ours = current != null && current.getNamespace().equals(NxClient.ID);
        if (current != null && !ours) {
            return;
        }
        Identifier wanted = selected.isEmpty() ? null : NxClient.id(selected);
        if (wanted == null && ours) {
            mc.gameRenderer.clearPostEffect();
        } else if (wanted != null && !wanted.equals(current)) {
            ((GameRendererAccessor) mc.gameRenderer).nxclient$setPostEffect(wanted);
        }
    }
}
