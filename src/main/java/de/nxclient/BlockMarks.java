package de.nxclient;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Welche Blöcke hervorgehoben werden und in welcher Farbe. Vorlagen von uns plus eigene, die man dazu sucht. */
public final class BlockMarks {
    public static final class Mark {
        private final String key;
        private final String de;
        private final String en;
        private final List<Block> blocks;
        private final boolean preset;
        public boolean on;
        public int color;

        Mark(String key, String de, String en, int color, boolean preset, List<Block> blocks) {
            this.key = key;
            this.de = de;
            this.en = en;
            this.color = color;
            this.preset = preset;
            this.blocks = blocks;
        }

        public String key() {
            return key;
        }

        public String title() {
            return Lang.t(de, en);
        }

        public boolean preset() {
            return preset;
        }
    }

    private static final List<Mark> MARKS = new ArrayList<>();
    private static Map<Block, Integer> lookup;

    static {
        preset("ancient_debris", "Ancient Debris", "Ancient debris", 0xFF5A3A2E, Blocks.ANCIENT_DEBRIS);
        preset("diamond", "Diamanterz", "Diamond ore", 0xFF34E0E0, Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE);
        preset("emerald", "Smaragderz", "Emerald ore", 0xFF34E06A, Blocks.EMERALD_ORE, Blocks.DEEPSLATE_EMERALD_ORE);
        preset("gold", "Golderz", "Gold ore", 0xFFF2C14E, Blocks.GOLD_ORE, Blocks.DEEPSLATE_GOLD_ORE, Blocks.NETHER_GOLD_ORE);
        preset("iron", "Eisenerz", "Iron ore", 0xFFD8C0A8, Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE);
        preset("redstone", "Redstone-Erz", "Redstone ore", 0xFFE23B3B, Blocks.REDSTONE_ORE, Blocks.DEEPSLATE_REDSTONE_ORE);
        preset("lapis", "Lapis-Erz", "Lapis ore", 0xFF3B5BE2, Blocks.LAPIS_ORE, Blocks.DEEPSLATE_LAPIS_ORE);
        preset("copper", "Kupfererz", "Copper ore", 0xFFE0783A, Blocks.COPPER_ORE, Blocks.DEEPSLATE_COPPER_ORE);
        preset("coal", "Kohleerz", "Coal ore", 0xFF444450, Blocks.COAL_ORE, Blocks.DEEPSLATE_COAL_ORE);
        preset("quartz", "Nether-Quarz", "Nether quartz", 0xFFF0ECE0, Blocks.NETHER_QUARTZ_ORE);
        preset("amethyst", "Amethyst", "Amethyst", 0xFFB46AE0, Blocks.BUDDING_AMETHYST, Blocks.AMETHYST_CLUSTER);
        preset("spawner", "Spawner", "Spawner", 0xFFE0E034, Blocks.SPAWNER, Blocks.TRIAL_SPAWNER);
        preset("chest", "Truhen", "Chests", 0xFFC98B3A, Blocks.CHEST, Blocks.TRAPPED_CHEST, Blocks.ENDER_CHEST);
    }

    private BlockMarks() {
    }

    private static void preset(String key, String de, String en, int color, Block... blocks) {
        MARKS.add(new Mark(key, de, en, color & 0xFFFFFF, true, List.of(blocks)));
    }

    public static List<Mark> marks() {
        return MARKS;
    }

    public static void setOn(int i, boolean on) {
        MARKS.get(i).on = on;
        lookup = null;
    }

    public static void setColor(int i, int rgb) {
        MARKS.get(i).color = rgb & 0xFFFFFF;
        lookup = null;
    }

    public static void remove(int i) {
        if (!MARKS.get(i).preset) {
            MARKS.remove(i);
            lookup = null;
        }
    }

    /** Sucht einen Block zu einem getippten Namen und fügt ihn als eigene Zeile dazu. Gibt false bei unbekanntem Namen. */
    public static boolean add(String text) {
        String name = text.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
        if (name.isEmpty()) {
            return false;
        }
        if (!name.contains(":")) {
            name = "minecraft:" + name;
        }
        Block block;
        try {
            block = BuiltInRegistries.BLOCK.get(Identifier.parse(name)).map(h -> h.value()).orElse(null);
        } catch (Exception e) {
            return false;
        }
        if (block == null || block == Blocks.AIR) {
            return false;
        }
        for (Mark m : MARKS) {
            if (m.blocks.contains(block)) {
                m.on = true;
                lookup = null;
                return true;
            }
        }
        String label = BuiltInRegistries.BLOCK.getKey(block).getPath().replace('_', ' ');
        Mark mark = new Mark(name, label, label, 0xFF4AF0C8 & 0xFFFFFF, false, List.of(block));
        mark.on = true;
        MARKS.add(mark);
        lookup = null;
        return true;
    }

    public static JsonArray toJson() {
        JsonArray arr = new JsonArray();
        for (Mark m : MARKS) {
            JsonObject o = new JsonObject();
            o.addProperty("key", m.key);
            o.addProperty("on", m.on);
            o.addProperty("color", m.color);
            if (!m.preset) {
                o.addProperty("custom", BuiltInRegistries.BLOCK.getKey(m.blocks.get(0)).toString());
            }
            arr.add(o);
        }
        return arr;
    }

    public static void fromJson(JsonArray arr) {
        for (JsonElement e : arr) {
            JsonObject o = e.getAsJsonObject();
            String key = o.has("key") ? o.get("key").getAsString() : "";
            Mark found = null;
            for (Mark m : MARKS) {
                if (m.key.equals(key)) {
                    found = m;
                    break;
                }
            }
            if (found == null && o.has("custom") && add(o.get("custom").getAsString())) {
                found = MARKS.get(MARKS.size() - 1);
            }
            if (found != null) {
                found.on = o.has("on") && o.get("on").getAsBoolean();
                if (o.has("color")) {
                    found.color = o.get("color").getAsInt() & 0xFFFFFF;
                }
            }
        }
        lookup = null;
    }

    /** -1 heißt: nicht hervorheben. Sonst die Farbe als 0xRRGGBB. */
    public static int colorOf(Block block) {
        Map<Block, Integer> map = lookup;
        if (map == null) {
            map = new HashMap<>();
            for (Mark m : MARKS) {
                if (m.on) {
                    for (Block b : m.blocks) {
                        map.put(b, m.color);
                    }
                }
            }
            lookup = map;
        }
        return map.getOrDefault(block, -1);
    }
}
