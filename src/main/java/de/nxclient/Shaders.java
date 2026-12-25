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

/** Die eigenen Nx-Shader. Sie verändern nur das fertige Bild, darum kosten sie wenig Leistung. */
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
            new Look("vivid", "Kräftig", "Vivid", "Satt und scharf", "Rich and sharp"),
            new Look("glow", "Leuchten", "Glow", "Helles strahlt weich", "Bright things shine softly"),
            new Look("sunset", "Abendsonne", "Sunset", "Warm und golden", "Warm and golden"),
            new Look("violet", "Lila Nacht", "Violet night", "Dunkel, passend zu Nx", "Dark, matches Nx"),
            new Look("dream", "Traum", "Dream", "Weich und pastellig", "Soft and pastel"),
            new Look("cinema", "Kino", "Cinema", "Farben wie im Film", "Colors like in a movie"),
            new Look("comic", "Comic", "Comic", "Schwarze Umrisse", "Black outlines"),
            new Look("retro", "Retro", "Retro", "Wie ein alter Fernseher", "Like an old TV"),
            new Look("noir", "Schwarz-Weiß", "Black and white", "Alter Film", "Old movie"));

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("nxshader.json");
    /** Kennung vom ausgesuchten Shader, leer = aus. */
    private static String selected = "";

    private Shaders() {
    }

    public static void load() {
        if (!Files.exists(FILE)) {
            return;
        }
        try {
            JsonObject root = new Gson().fromJson(Files.readString(FILE), JsonObject.class);
            String wanted = root == null || !root.has("shader") ? "" : root.get("shader").getAsString();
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
        JsonObject root = new JsonObject();
        root.addProperty("shader", selected);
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
