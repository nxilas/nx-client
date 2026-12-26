package de.nxclient;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.repository.PackRepository;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Ersetzt die Totem-Textur über ein eigenes Ressourcenpaket – wie bei MC Tools. Alles abgesichert, nichts stürzt ab. */
public final class TotemPacks {
    private static final String FOLDER = "NxTotem";
    private static final String ID = "file/" + FOLDER;

    private TotemPacks() {
    }

    private static Path dir() {
        return FabricLoader.getInstance().getGameDir().resolve("resourcepacks").resolve(FOLDER);
    }

    public static boolean has() {
        return Files.exists(dir().resolve("assets/minecraft/textures/item/totem_of_undying.png"));
    }

    /** Speichert das gemalte Totem (16x16 PNG), aktiviert das Paket und lädt die Texturen neu. */
    public static boolean apply(byte[] png) {
        try {
            Path base = dir();
            Files.createDirectories(base.resolve("assets/minecraft/textures/item"));
            // Weiter Bereich, damit das Paket in jeder Version als passend gilt – ohne die genaue Nummer zu kennen.
            Files.writeString(base.resolve("pack.mcmeta"),
                    "{\"pack\":{\"pack_format\":64,\"description\":\"Nx Custom Totem\","
                            + "\"supported_formats\":{\"min_inclusive\":1,\"max_inclusive\":9999}}}");
            Files.write(base.resolve("assets/minecraft/textures/item/totem_of_undying.png"), png);
            return enable();
        } catch (Exception e) {
            NxClient.LOGGER.warn("Totem-Paket konnte nicht gespeichert werden", e);
            return false;
        }
    }

    /** Schaltet das Paket an und lädt neu. Läuft auf dem Spiel-Thread. */
    public static boolean enable() {
        try {
            Minecraft mc = Minecraft.getInstance();
            PackRepository repo = mc.getResourcePackRepository();
            repo.reload();
            if (!repo.getAvailableIds().contains(ID)) {
                return false;
            }
            List<String> selected = new ArrayList<>(repo.getSelectedIds());
            if (!selected.contains(ID)) {
                selected.add(ID);
                repo.setSelected(selected);
            }
            mc.reloadResourcePacks();
            return true;
        } catch (Exception e) {
            NxClient.LOGGER.warn("Totem-Paket konnte nicht aktiviert werden", e);
            return false;
        }
    }

    /** Schaltet das eigene Totem wieder aus (zurück zum normalen). */
    public static boolean disable() {
        try {
            Minecraft mc = Minecraft.getInstance();
            PackRepository repo = mc.getResourcePackRepository();
            List<String> selected = new ArrayList<>(repo.getSelectedIds());
            if (selected.remove(ID)) {
                repo.setSelected(selected);
                mc.reloadResourcePacks();
            }
            return true;
        } catch (Exception e) {
            NxClient.LOGGER.warn("Totem-Paket konnte nicht ausgeschaltet werden", e);
            return false;
        }
    }
}
