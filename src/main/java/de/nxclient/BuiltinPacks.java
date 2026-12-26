package de.nxclient;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.repository.PackRepository;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Fertige kleine Ressourcenpakete zum An- und Ausschalten. Alles abgesichert, nichts stürzt ab. */
public final class BuiltinPacks {
    public interface Build {
        Map<String, byte[]> files() throws Exception;
    }

    public static final class Pack {
        public final String id;
        public final String de;
        public final String en;
        public final String info;
        final Build build;

        Pack(String id, String de, String en, String info, Build build) {
            this.id = id;
            this.de = de;
            this.en = en;
            this.info = info;
            this.build = build;
        }

        public String title() {
            return Lang.t(de, en);
        }
    }

    public static final List<Pack> PACKS = List.of(
            new Pack("nofire", "Kein Feuer", "No fire", Lang.t("Feuer blendet dich nicht mehr", "fire no longer blinds you"),
                    () -> fire(0)),
            new Pack("lowfire", "Kürzeres Feuer", "Low fire", Lang.t("Flammen sind kleiner", "flames are smaller"),
                    () -> fire(5)),
            new Pack("nopumpkin", "Kein Kürbis-Sicht", "No pumpkin overlay",
                    Lang.t("Kürbis auf dem Kopf blockiert die Sicht nicht", "pumpkin on the head does not block the view"),
                    BuiltinPacks::pumpkin));

    private BuiltinPacks() {
    }

    private static Path dir(String id) {
        return FabricLoader.getInstance().getGameDir().resolve("resourcepacks").resolve("NxPack_" + id);
    }

    private static String packId(String id) {
        return "file/NxPack_" + id;
    }

    public static boolean isOn(String id) {
        try {
            return Minecraft.getInstance().getResourcePackRepository().getSelectedIds().contains(packId(id));
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean toggle(Pack pack) {
        return isOn(pack.id) ? disable(pack.id) : enable(pack);
    }

    private static boolean enable(Pack pack) {
        try {
            Path base = dir(pack.id);
            Files.createDirectories(base);
            Files.writeString(base.resolve("pack.mcmeta"),
                    "{\"pack\":{\"pack_format\":64,\"description\":\"Nx " + pack.en + "\","
                            + "\"supported_formats\":{\"min_inclusive\":1,\"max_inclusive\":9999}}}");
            for (Map.Entry<String, byte[]> f : pack.build.files().entrySet()) {
                Path p = base.resolve(f.getKey());
                Files.createDirectories(p.getParent());
                Files.write(p, f.getValue());
            }
            Minecraft mc = Minecraft.getInstance();
            PackRepository repo = mc.getResourcePackRepository();
            repo.reload();
            if (!repo.getAvailableIds().contains(packId(pack.id))) {
                return false;
            }
            List<String> selected = new ArrayList<>(repo.getSelectedIds());
            if (!selected.contains(packId(pack.id))) {
                selected.add(packId(pack.id));
                repo.setSelected(selected);
            }
            mc.reloadResourcePacks();
            return true;
        } catch (Exception e) {
            NxClient.LOGGER.warn("Paket konnte nicht angeschaltet werden", e);
            return false;
        }
    }

    private static boolean disable(String id) {
        try {
            Minecraft mc = Minecraft.getInstance();
            PackRepository repo = mc.getResourcePackRepository();
            List<String> selected = new ArrayList<>(repo.getSelectedIds());
            if (selected.remove(packId(id))) {
                repo.setSelected(selected);
                mc.reloadResourcePacks();
            }
            return true;
        } catch (Exception e) {
            NxClient.LOGGER.warn("Paket konnte nicht ausgeschaltet werden", e);
            return false;
        }
    }

    private static byte[] png(BufferedImage img) throws Exception {
        java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
        ImageIO.write(img, "png", baos);
        return baos.toByteArray();
    }

    /** Feuer-Textur (16 breit, 512 hoch = 32 Bilder). height = sichtbare Pixel unten, 0 = ganz aus. */
    private static Map<String, byte[]> fire(int height) throws Exception {
        Map<String, byte[]> out = new LinkedHashMap<>();
        for (String name : new String[]{"fire_0.png", "fire_1.png"}) {
            BufferedImage img = new BufferedImage(16, 512, BufferedImage.TYPE_INT_ARGB);
            for (int frame = 0; frame < 32; frame++) {
                for (int y = 0; y < height; y++) {
                    for (int x = 2; x < 14; x++) {
                        double edge = Math.abs(x - 8) / 6.0;
                        if (edge > 1 - y / (double) Math.max(1, height)) {
                            continue;
                        }
                        int top = frame * 16 + 15 - y;
                        int col = y < 2 ? 0xDDE0781E : y < 4 ? 0xCCF2A81E : 0x99F4D04A;
                        img.setRGB(x, top, col);
                    }
                }
            }
            out.put("assets/minecraft/textures/block/" + name, png(img));
        }
        return out;
    }

    private static Map<String, byte[]> pumpkin() throws Exception {
        Map<String, byte[]> out = new LinkedHashMap<>();
        BufferedImage img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        out.put("assets/minecraft/textures/misc/pumpkinblur.png", png(img));
        return out;
    }
}
