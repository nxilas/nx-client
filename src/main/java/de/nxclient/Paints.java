package de.nxclient;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.repository.PackRepository;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** Eigene Farben für Gegenstände. Färbt die normalen Minecraft-Bilder um und macht daraus ein Ressourcenpaket. */
public final class Paints {
    /** Eine Sache zum Färben. Das erste Bild ist die Vorschau. wood = Holzstiele bleiben Holz. */
    public record Group(String id, String de, String en, boolean wood, List<String> textures) {
        public String title() {
            return Lang.t(de, en);
        }
    }

    private static final String[] TIERS = {"netherite", "diamond", "iron", "golden", "copper", "stone", "wooden"};
    public static final List<Group> GROUPS = List.of(
            group("crystal", "Kristalle", "Crystals", "item/end_crystal", "entity/end_crystal/end_crystal"),
            group("obsidian", "Obsidian", "Obsidian", "block/obsidian"),
            group("anchor", "Seelenanker", "Respawn anchor", "block/respawn_anchor_side4", "block/respawn_anchor_side3",
                    "block/respawn_anchor_side2", "block/respawn_anchor_side1", "block/respawn_anchor_side0",
                    "block/respawn_anchor_top", "block/respawn_anchor_top_off", "block/respawn_anchor_bottom"),
            group("glowstone", "Glowstone", "Glowstone", "block/glowstone", "item/glowstone_dust"),
            group("minecart", "TNT-Lore", "TNT minecart", "item/tnt_minecart"),
            tool("sword", "Schwerter", "Swords"),
            group("mace", "Mace", "Mace", "item/mace"),
            tool("axe", "Äxte", "Axes"),
            tool("spear", "Speere", "Spears"),
            tool("pickaxe", "Spitzhacken", "Pickaxes"),
            tool("shovel", "Schaufeln", "Shovels"),
            armor(),
            group("elytra", "Elytra", "Elytra", "item/elytra", "item/elytra_broken", "entity/equipment/wings/elytra"),
            group("shield", "Schild", "Shield", "entity/shield_base_nopattern", "entity/shield_base"),
            group("bow", "Bogen", "Bow", "item/bow", "item/bow_pulling_0", "item/bow_pulling_1", "item/bow_pulling_2"),
            group("crossbow", "Armbrust", "Crossbow", "item/crossbow_standby", "item/crossbow_pulling_0",
                    "item/crossbow_pulling_1", "item/crossbow_pulling_2", "item/crossbow_arrow", "item/crossbow_firework"),
            group("trident", "Dreizack", "Trident", "item/trident", "entity/trident"),
            group("totem", "Totem", "Totem", "item/totem_of_undying"),
            group("pearl", "Enderperlen", "Ender pearls", "item/ender_pearl"),
            group("gapple", "Goldäpfel", "Golden apples", "item/golden_apple"),
            group("xp", "XP-Flaschen", "XP bottles", "item/experience_bottle"),
            group("wind", "Windkugeln", "Wind charges", "item/wind_charge", "entity/projectiles/wind_charge"),
            group("rocket", "Raketen", "Rockets", "item/firework_rocket"),
            group("web", "Spinnweben", "Cobwebs", "block/cobweb"));

    /** Zwölf Farben, dazu jeweils normal, hell und dunkel. */
    public static final int[] COLORS = {
            0x9A4DFF, 0x5B6CFF, 0x2FA8F0, 0x22D3C5, 0x35C759, 0xA8E02A, 0xFFD23A, 0xFF8A1F, 0xF0353F, 0xFF5CA8, 0xF2F2F5, 0x55555F
    };
    /** Nach den Farben kommen die bewegten Designs. */
    public static final int FIRST_DESIGN = COLORS.length * 3;
    private static final String PACK = "Nx-Farben";
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("nxfarben.json");
    /** Gruppe -> Farbe * 3 + Stufe. Fehlt die Gruppe, sieht sie normal aus. */
    private static final Map<String, Integer> CHOSEN = new HashMap<>();
    private static final Map<String, Identifier> PREVIEWS = new HashMap<>();
    private static final Map<Identifier, int[]> SIZES = new HashMap<>();
    private static boolean changed;

    private Paints() {
    }

    private static Group group(String id, String de, String en, String... textures) {
        return new Group(id, de, en, false, List.of(textures));
    }

    private static Group tool(String id, String de, String en) {
        List<String> textures = new ArrayList<>();
        for (String tier : TIERS) {
            textures.add("item/" + tier + "_" + id);
            if (id.equals("spear")) {
                textures.add("item/" + tier + "_spear_in_hand");
            }
        }
        return new Group(id, de, en, true, List.copyOf(textures));
    }

    private static Group armor() {
        List<String> textures = new ArrayList<>();
        for (String tier : List.of("netherite", "diamond", "iron", "golden", "copper")) {
            for (String part : List.of("chestplate", "helmet", "leggings", "boots")) {
                textures.add("item/" + tier + "_" + part);
            }
            String worn = tier.equals("golden") ? "gold" : tier;
            textures.add("entity/equipment/humanoid/" + worn);
            textures.add("entity/equipment/humanoid_leggings/" + worn);
        }
        return new Group("armor", "Rüstung", "Armor", false, List.copyOf(textures));
    }

    // ---------- Auswahl ----------

    public static void load() {
        if (!Files.exists(FILE)) {
            return;
        }
        try {
            JsonObject root = new Gson().fromJson(Files.readString(FILE), JsonObject.class);
            for (Group group : GROUPS) {
                JsonElement value = root == null ? null : root.get(group.id());
                if (value != null && value.getAsInt() >= 0 && value.getAsInt() < FIRST_DESIGN + Designs.COUNT) {
                    CHOSEN.put(group.id(), value.getAsInt());
                }
            }
        } catch (Exception e) {
            NxClient.LOGGER.warn("Farben konnten nicht geladen werden", e);
        }
    }

    /** -1 = normal. */
    public static int get(Group group) {
        return CHOSEN.getOrDefault(group.id(), -1);
    }

    public static void set(Group group, int choice) {
        if (get(group) == choice) {
            return;
        }
        if (choice < 0) {
            CHOSEN.remove(group.id());
        } else {
            CHOSEN.put(group.id(), choice);
        }
        changed = true;
    }

    public static void clear() {
        changed |= !CHOSEN.isEmpty();
        CHOSEN.clear();
    }

    public static boolean changed() {
        return changed;
    }

    /** Farbe von einem Feld in der Auswahl. */
    public static int swatch(int choice) {
        return tint(0.6F, COLORS[choice / 3], choice % 3);
    }

    // ---------- Umfärben ----------

    private static int tint(float light, int rgb, int shade) {
        float strength = shade == 1 ? 0.70F + 0.45F * light : shade == 2 ? 0.12F + 0.5F * light : 0.30F + 0.90F * light;
        float white = shade == 1 ? 0.35F : light > 0.85F ? 0.25F : 0;
        int out = 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            float c = Math.min(255, (rgb >> shift & 0xFF) * strength);
            out |= Math.round(c + (255 * Math.min(1, strength) - c) * white) << shift;
        }
        return out;
    }

    private static float light(int argb) {
        return ((argb >> 16 & 0xFF) * 0.3F + (argb >> 8 & 0xFF) * 0.59F + (argb & 0xFF) * 0.11F) / 255;
    }

    private static boolean isWood(int argb) {
        int r = argb >> 16 & 0xFF;
        int g = argb >> 8 & 0xFF;
        int b = argb & 0xFF;
        return r > g && g > b && r < 165 && r - b > r * 0.35F && g - b > (r - b) * 0.3F && g - b < (r - b) * 0.8F;
    }

    private static InputStream open(String path) {
        return Minecraft.class.getResourceAsStream("/assets/minecraft/textures/" + path);
    }

    /** Nur Bilder von Items und Blöcken können sich bewegen, und nur wenn sie es nicht schon selbst tun. */
    private static boolean movable(String texture) throws IOException {
        if (!texture.startsWith("item/") && !texture.startsWith("block/")) {
            return false;
        }
        try (InputStream meta = open(texture + ".png.mcmeta")) {
            return meta == null;
        }
    }

    /** Umgefärbtes Bild oder null, wenn es das Bild nicht gibt. */
    private static NativeImage paint(String texture, boolean wood, int choice, int frames) throws IOException {
        try (InputStream in = open(texture + ".png")) {
            if (in == null) {
                return null;
            }
            NativeImage image = NativeImage.read(in);
            if (choice < 0) {
                return image;
            }
            boolean keep = wood && !texture.contains("golden") && !texture.contains("wooden");
            if (choice >= FIRST_DESIGN) {
                return Designs.paint(image, choice - FIRST_DESIGN, frames, keep ? Paints::isWood : null);
            }
            float min = 1;
            float max = 0;
            for (int pass = 0; pass < 2; pass++) {
                for (int y = 0; y < image.getHeight(); y++) {
                    for (int x = 0; x < image.getWidth(); x++) {
                        int argb = image.getPixel(x, y);
                        if (argb >>> 24 == 0 || keep && isWood(argb)) {
                            continue;
                        }
                        float light = light(argb);
                        if (pass == 0) {
                            min = Math.min(min, light);
                            max = Math.max(max, light);
                        } else {
                            float part = max - min < 0.02F ? 0.6F : (light - min) / (max - min);
                            image.setPixel(x, y, argb & 0xFF000000 | tint(part, COLORS[choice / 3], choice % 3) & 0xFFFFFF);
                        }
                    }
                }
            }
            return image;
        }
    }

    /** Vorschaubild für das Menü, null wenn es fehlt. */
    public static Identifier preview(Group group, int choice) {
        return PREVIEWS.computeIfAbsent(group.id() + "_" + (choice + 1), key -> {
            try {
                boolean moving = choice >= FIRST_DESIGN && movable(group.textures().getFirst());
                NativeImage image = paint(group.textures().getFirst(), group.wood(), choice, moving ? Designs.FRAMES : 1);
                if (image == null) {
                    return null;
                }
                Identifier id = NxClient.id("farbe/" + key);
                SIZES.put(id, new int[]{image.getWidth(), moving ? image.getHeight() / Designs.FRAMES : image.getHeight(), image.getHeight()});
                Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "Nx Farbe " + key, image));
                return id;
            } catch (IOException e) {
                NxClient.LOGGER.warn("Vorschau {} fehlt", key, e);
                return null;
            }
        });
    }

    public static int[] size(Identifier preview) {
        return SIZES.get(preview);
    }

    // ---------- Übernehmen ----------

    /** Schreibt das Paket und lädt die Bilder neu. Gibt false zurück, wenn etwas schiefging. */
    public static boolean apply() {
        Minecraft mc = Minecraft.getInstance();
        Path root = mc.getResourcePackDirectory().resolve(PACK);
        try {
            delete(root);
            if (!CHOSEN.isEmpty()) {
                write(root);
            }
            JsonObject json = new JsonObject();
            CHOSEN.forEach(json::addProperty);
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, json.toString());
        } catch (IOException e) {
            NxClient.LOGGER.warn("Farben konnten nicht gespeichert werden", e);
            return false;
        }
        PackRepository packs = mc.getResourcePackRepository();
        packs.reload();
        String id = "file/" + PACK;
        List<String> selected = new ArrayList<>(packs.getSelectedIds());
        List<String> before = List.copyOf(selected);
        selected.remove(id);
        if (!CHOSEN.isEmpty()) {
            if (!packs.isAvailable(id)) {
                return false;
            }
            // Ganz nach oben, damit die Farben über anderen Paketen liegen.
            selected.add(id);
        }
        packs.setSelected(selected);
        mc.options.updateResourcePacks(packs);
        if (before.contains(id) && !CHOSEN.isEmpty()) {
            // Das Paket war schon an, darum lädt Minecraft nicht von selbst neu.
            mc.reloadResourcePacks();
        }
        changed = false;
        return true;
    }

    private static void write(Path root) throws IOException {
        Files.createDirectories(root);
        int format = 75;
        try (InputStream in = Minecraft.class.getResourceAsStream("/version.json")) {
            if (in != null) {
                format = new Gson().fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), JsonObject.class)
                        .getAsJsonObject("pack_version").get("resource_major").getAsInt();
            }
        }
        Files.writeString(root.resolve("pack.mcmeta"), "{\"pack\":{\"description\":\"Nx Client: deine Farben\",\"min_format\":"
                + format + ",\"max_format\":" + format + "}}");
        for (Group group : GROUPS) {
            int choice = get(group);
            if (choice < 0) {
                continue;
            }
            for (String texture : group.textures()) {
                boolean moving = choice >= FIRST_DESIGN && movable(texture);
                try (NativeImage image = paint(texture, group.wood(), choice, moving ? Designs.FRAMES : 1)) {
                    if (image == null) {
                        continue;
                    }
                    Path file = root.resolve("assets/minecraft/textures/" + texture + ".png");
                    Files.createDirectories(file.getParent());
                    image.writeToFile(file);
                    try (InputStream meta = open(texture + ".png.mcmeta")) {
                        if (meta != null) {
                            Files.write(file.resolveSibling(file.getFileName() + ".mcmeta"), meta.readAllBytes());
                        } else if (moving) {
                            Files.writeString(file.resolveSibling(file.getFileName() + ".mcmeta"), Designs.META);
                        }
                    }
                }
            }
        }
    }

    private static void delete(Path root) throws IOException {
        if (!Files.isDirectory(root)) {
            return;
        }
        List<Path> files;
        try (Stream<Path> walk = Files.walk(root)) {
            files = walk.sorted(Comparator.reverseOrder()).toList();
        }
        for (Path file : files) {
            Files.delete(file);
        }
    }
}
