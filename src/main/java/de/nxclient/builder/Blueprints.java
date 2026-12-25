package de.nxclient.builder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Die fertigen Baupläne. Vorne ist immer Norden (z = 0), x zeigt nach Osten.
 * Blöcke stehen als Text wie im Befehl /setblock.
 */
public final class Blueprints {
    public static final String AIR = "air";

    /** Ein Bauplan zum Aussuchen. */
    public record Entry(String id, String de, String infoDe, String en, String infoEn, Supplier<Draft> make) {
    }

    /** Leere Plätze (null, Nummer 0) bleiben in Ruhe. Gespeichert werden nur Nummern, das spart viel Speicher. sink = so viele Schichten liegen im Boden. */
    public static final class Draft {
        public final int w;
        public final int h;
        public final int l;
        public final int sink;
        final char[] ids;
        /** Die Blöcke zu den Nummern. */
        final List<String> palette = new ArrayList<>();
        private final Map<String, Character> numbers = new HashMap<>();

        Draft(int w, int h, int l, int sink, boolean clear) {
            this.w = w;
            this.h = h;
            this.l = l;
            this.sink = sink;
            this.ids = new char[w * h * l];
            this.palette.add(null);
            this.numbers.put(null, (char) 0);
            if (clear) {
                fill(0, sink, 0, w - 1, h - 1, l - 1, AIR);
            }
        }

        void set(int x, int y, int z, String block) {
            this.ids[(y * this.l + z) * this.w + x] = id(block);
        }

        String get(int x, int y, int z) {
            return this.palette.get(this.ids[(y * this.l + z) * this.w + x]);
        }

        private char id(String block) {
            return this.numbers.computeIfAbsent(block, b -> {
                this.palette.add(b);
                return (char) (this.palette.size() - 1);
            });
        }

        /** Setzt einen anderen Bauplan hinein. */
        void stamp(Draft other, int x0, int z0) {
            for (int y = 0; y < other.h; y++) {
                for (int z = 0; z < other.l; z++) {
                    for (int x = 0; x < other.w; x++) {
                        String block = other.get(x, y, z);
                        if (block != null && !AIR.equals(block)) {
                            set(x0 + x, y, z0 + z, block);
                        }
                    }
                }
            }
        }

        void fill(int x0, int y0, int z0, int x1, int y1, int z1, String block) {
            char id = id(block);
            for (int y = y0; y <= y1 && x0 <= x1; y++) {
                for (int z = z0; z <= z1; z++) {
                    int row = (y * this.l + z) * this.w;
                    Arrays.fill(this.ids, row + x0, row + x1 + 1, id);
                }
            }
        }

        /** Nur die vier Wände. */
        void walls(int x0, int y0, int z0, int x1, int y1, int z1, String block) {
            fill(x0, y0, z0, x1, y1, z0, block);
            fill(x0, y0, z1, x1, y1, z1, block);
            fill(x0, y0, z0, x0, y1, z1, block);
            fill(x1, y0, z0, x1, y1, z1, block);
        }

        void door(int x, int y, int z, String block) {
            set(x, y, z, block + "_door[facing=south,half=lower]");
            set(x, y + 1, z, block + "_door[facing=south,half=upper]");
        }

        void ball(double cx, double cy, double cz, double rx, double ry, String block) {
            for (int y = 0; y < this.h; y++) {
                for (int z = 0; z < this.l; z++) {
                    for (int x = 0; x < this.w; x++) {
                        double d = sq((x - cx) / rx) + sq((y - cy) / ry) + sq((z - cz) / rx);
                        // Am Rand fehlt ab und zu ein Blatt, dann wirkt die Krone echter.
                        if (d < 1 && (d < 0.72 || noise(x, y, z) % 4 != 0)) {
                            set(x, y, z, block);
                        }
                    }
                }
            }
        }
    }

    public static final List<Entry> ALL = List.of(
            new Entry("house", "Starterhaus", "Mit Bett, Kiste und Ofen", "Starter house", "With bed, chest and furnace", Blueprints::house),
            new Entry("villa", "Moderne Villa", "Zwei Etagen und Pool", "Modern villa", "Two floors and a pool", Blueprints::villa),
            new Entry("mansion", "Riesen-Villa", "101 x 101, mit Zimmern, Pool und Garten", "Giant villa", "101 x 101, with rooms, pool and garden", Mansion::small),
            new Entry("estate", "Mega-Villa", "201 x 201, zwei Häuser und Irrgarten", "Mega villa", "201 x 201, two houses and a maze", Mansion::large),
            new Entry("palace", "Giga-Villa", "1001 x 1001, dauert mehrere Minuten", "Giga villa", "1001 x 1001, takes several minutes", Mansion::giant),
            new Entry("tower", "Burgturm", "Drei Etagen mit Leiter", "Castle tower", "Three floors with ladder", Blueprints::tower),
            new Entry("arena", "PvP-Arena", "Rund, 31 Blöcke breit", "PvP arena", "Round, 31 blocks wide", Blueprints::arena),
            new Entry("fountain", "Brunnen", "Für deinen Vorplatz", "Fountain", "For your front yard", Blueprints::fountain),
            new Entry("bridge", "Steinbrücke", "21 Blöcke lang", "Stone bridge", "21 blocks long", Blueprints::bridge),
            new Entry("farm", "Farm", "Weizen, Karotten, Kartoffeln", "Farm", "Wheat, carrots, potatoes", Blueprints::farm),
            new Entry("tree", "Großer Kirschbaum", "15 Blöcke hoch", "Big cherry tree", "15 blocks high", Blueprints::tree));

    private Blueprints() {
    }

    private static double sq(double v) {
        return v * v;
    }

    /** Fester "Zufall", damit jeder Bau gleich aussieht. */
    private static int noise(int x, int y, int z) {
        int n = x * 374761393 + y * 668265263 + z * 1274126177;
        n = (n ^ n >>> 13) * 1103515245;
        return (n ^ n >>> 16) & 0x7FFFFFFF;
    }

    private static String stone(int x, int y, int z) {
        int n = noise(x, y, z) % 12;
        return n == 0 ? "cracked_stone_bricks" : n < 3 ? "mossy_stone_bricks" : "stone_bricks";
    }

    private static Draft house() {
        Draft d = new Draft(11, 10, 9, 1, true);
        d.fill(1, 0, 1, 9, 0, 7, "cobblestone");
        d.fill(2, 0, 2, 8, 0, 6, "spruce_planks");
        d.walls(1, 1, 1, 9, 3, 7, "oak_planks");
        d.walls(1, 1, 1, 9, 1, 7, "cobblestone");
        for (int x : new int[]{1, 9}) {
            for (int z : new int[]{1, 7}) {
                d.fill(x, 1, z, x, 3, z, "stripped_spruce_log");
            }
        }
        for (int z = 1; z <= 7; z++) {
            for (int y = 4; y < 3 + Math.min(z, 8 - z); y++) {
                d.set(1, y, z, "oak_planks");
                d.set(9, y, z, "oak_planks");
            }
        }
        for (int i = 0; i < 4; i++) {
            d.fill(0, 3 + i, i, 10, 3 + i, i, "dark_oak_stairs[facing=south]");
            d.fill(0, 3 + i, 8 - i, 10, 3 + i, 8 - i, "dark_oak_stairs[facing=north]");
        }
        d.fill(0, 7, 4, 10, 7, 4, "dark_oak_slab");
        for (int x : new int[]{3, 7}) {
            d.set(x, 2, 1, "glass_pane");
            d.set(x, 2, 7, "glass_pane");
        }
        for (int x : new int[]{1, 9}) {
            d.fill(x, 2, 3, x, 2, 5, "glass_pane");
            d.set(x, 5, 4, "glass_pane");
        }
        d.door(5, 1, 1, "spruce");
        d.set(4, 2, 0, "wall_torch[facing=north]");
        d.set(6, 2, 0, "wall_torch[facing=north]");
        for (int x : new int[]{2, 3, 7, 8}) {
            d.set(x, 1, 0, "flowering_azalea_leaves[persistent=true]");
        }
        d.fill(8, 5, 6, 8, 8, 6, "bricks");
        d.set(8, 9, 6, "campfire[lit=true]");
        d.set(2, 1, 5, "purple_bed[facing=south,part=foot]");
        d.set(2, 1, 6, "purple_bed[facing=south,part=head]");
        d.set(5, 1, 6, "bookshelf");
        d.set(6, 1, 6, "crafting_table");
        d.set(7, 1, 6, "furnace[facing=north]");
        d.set(8, 1, 5, "chest[facing=west]");
        d.fill(4, 1, 3, 6, 1, 4, "purple_carpet");
        d.set(5, 6, 4, "lantern[hanging=true]");
        return d;
    }

    static Draft villa() {
        Draft d = new Draft(15, 9, 12, 1, true);
        // Terrasse mit Pool.
        d.fill(0, 0, 0, 14, 0, 11, "smooth_quartz");
        d.fill(11, 0, 1, 13, 0, 4, "water");
        // Unten.
        d.fill(1, 0, 3, 8, 0, 10, "birch_planks");
        d.walls(0, 1, 2, 9, 3, 11, "white_concrete");
        d.fill(1, 1, 2, 5, 3, 2, "light_gray_stained_glass");
        d.fill(9, 1, 4, 9, 3, 8, "light_gray_stained_glass");
        d.fill(7, 1, 2, 7, 2, 2, AIR);
        d.door(7, 1, 2, "dark_oak");
        // Zwischendecke mit schwarzem Rand.
        d.fill(0, 4, 2, 14, 4, 11, "smooth_quartz");
        d.walls(0, 4, 2, 9, 4, 11, "black_concrete");
        d.walls(3, 4, 6, 14, 4, 11, "black_concrete");
        d.fill(10, 4, 2, 14, 4, 5, AIR);
        for (int z : new int[]{6, 11}) {
            d.fill(14, 1, z, 14, 3, z, "black_concrete");
        }
        // Oben, davor bleibt das Dach als Balkon.
        d.fill(4, 4, 7, 13, 4, 10, "birch_planks");
        d.walls(3, 5, 6, 14, 7, 11, "white_concrete");
        d.fill(8, 5, 6, 13, 7, 6, "light_gray_stained_glass");
        d.fill(14, 5, 7, 14, 7, 10, "light_gray_stained_glass");
        d.fill(5, 5, 6, 5, 6, 6, AIR);
        d.door(5, 5, 6, "dark_oak");
        d.fill(3, 8, 6, 14, 8, 11, "smooth_quartz");
        d.walls(3, 8, 6, 14, 8, 11, "black_concrete");
        d.fill(0, 5, 2, 9, 5, 2, "glass_pane");
        d.fill(0, 5, 2, 0, 5, 11, "glass_pane");
        d.fill(1, 5, 11, 2, 5, 11, "glass_pane");
        d.fill(9, 5, 2, 9, 5, 5, "glass_pane");
        // Treppe an der Rückwand.
        d.fill(3, 4, 10, 5, 4, 10, AIR);
        for (int i = 0; i < 4; i++) {
            d.set(3 + i, 1 + i, 10, "quartz_stairs[facing=east]");
        }
        // Licht.
        for (int x : new int[]{3, 7}) {
            d.set(x, 4, 5, "sea_lantern");
        }
        d.set(12, 4, 8, "sea_lantern");
        d.set(7, 8, 8, "sea_lantern");
        d.set(11, 8, 8, "sea_lantern");
        // Möbel.
        d.fill(3, 1, 5, 6, 1, 7, "purple_carpet");
        d.set(8, 1, 10, "crafting_table");
        d.set(7, 1, 10, "furnace[facing=north]");
        d.set(8, 1, 9, "chest[facing=west]");
        d.set(12, 5, 9, "purple_bed[facing=south,part=foot]");
        d.set(12, 5, 10, "purple_bed[facing=south,part=head]");
        d.set(13, 5, 10, "bookshelf");
        d.set(11, 5, 10, "bookshelf");
        d.set(1, 1, 1, "flowering_azalea_leaves[persistent=true]");
        d.set(9, 1, 1, "flowering_azalea_leaves[persistent=true]");
        return d;
    }

    private static Draft tower() {
        int c = 5;
        Draft d = new Draft(11, 19, 11, 1, true);
        for (int z = 0; z < 11; z++) {
            for (int x = 0; x < 11; x++) {
                double r = Math.hypot(x - c, z - c);
                if (r <= 4.5) {
                    boolean wall = r > 3.5;
                    d.set(x, 0, z, wall ? stone(x, 0, z) : "polished_andesite");
                    for (int y = 1; y <= 14; y++) {
                        if (wall) {
                            d.set(x, y, z, stone(x, y, z));
                        } else if (y == 5 || y == 10) {
                            d.set(x, y, z, "spruce_planks");
                        }
                    }
                }
                if (r <= 5.5) {
                    boolean edge = r > 4.5;
                    if (edge) {
                        d.set(x, 14, z, "stone_brick_slab[type=top]");
                        d.set(x, 16, z, stone(x, 16, z));
                        if ((x + z) % 2 == 0) {
                            d.set(x, 17, z, "stone_brick_slab");
                        }
                    }
                    d.set(x, 15, z, stone(x, 15, z));
                }
            }
        }
        for (int y : new int[]{2, 7, 12}) {
            d.fill(1, y, c, 1, y + 1, c, "iron_bars");
            d.fill(9, y, c, 9, y + 1, c, "iron_bars");
            if (y > 2) {
                d.fill(c, y, 1, c, y + 1, 1, "iron_bars");
            }
        }
        d.door(c, 1, 1, "spruce");
        d.fill(c, 1, 8, c, 15, 8, "ladder[facing=north]");
        for (int y : new int[]{4, 9, 14}) {
            d.set(c, y, c, "lantern[hanging=true]");
        }
        d.set(3, 1, 7, "chest[facing=north]");
        d.set(7, 1, 7, "crafting_table");
        d.set(c, 16, c, "stone_brick_wall");
        d.set(c, 17, c, "stone_brick_wall");
        d.set(c, 18, c, "lantern");
        return d;
    }

    private static Draft arena() {
        int c = 15;
        Draft d = new Draft(31, 7, 31, 1, true);
        for (int z = 0; z < 31; z++) {
            for (int x = 0; x < 31; x++) {
                double r = Math.hypot(x - c, z - c);
                if (r > 15.4) {
                    continue;
                }
                boolean wall = r > 14.4;
                d.set(x, 0, z, wall ? "polished_blackstone_bricks" : r < 2.5 || r > 8.5 && r < 9.5 ? "purple_concrete"
                        : noise(x, 0, z) % 9 == 0 ? "cracked_deepslate_tiles" : "deepslate_tiles");
                if (!wall) {
                    continue;
                }
                boolean gate = Math.abs(x - c) <= 1;
                for (int y = 1; y <= 6; y++) {
                    if (gate && y <= 3) {
                        continue;
                    }
                    d.set(x, y, z, y <= 2 || y == 6 || gate ? "polished_blackstone_bricks"
                            : (x + z) % 6 == 0 ? "crying_obsidian" : "purple_stained_glass");
                }
            }
        }
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                int x = c + sx * 6;
                int z = c + sz * 6;
                d.fill(x, 1, z, x, 3, z, "polished_blackstone_bricks");
                d.set(x, 4, z, "lantern");
                d.set(c + sx * 9, 0, c + sz * 3, "sea_lantern");
                d.set(c + sx * 3, 0, c + sz * 9, "sea_lantern");
            }
        }
        d.set(c, 0, c, "sea_lantern");
        return d;
    }

    static Draft fountain() {
        int c = 4;
        Draft d = new Draft(9, 7, 9, 1, true);
        for (int z = 0; z < 9; z++) {
            for (int x = 0; x < 9; x++) {
                double r = Math.hypot(x - c, z - c);
                if (r <= 4.5) {
                    d.set(x, 0, z, "smooth_quartz");
                    d.set(x, 1, z, r > 3.5 ? "chiseled_quartz_block" : "water");
                }
                if (r <= 1.5) {
                    d.set(x, 4, z, x == c && z == c ? "water" : "smooth_quartz");
                }
            }
        }
        d.fill(c, 1, c, c, 3, c, "quartz_pillar");
        // Das Wasser oben braucht einen Boden, die Schale ringsum hält es fest.
        d.set(c, 0, c, "sea_lantern");
        for (int x : new int[]{1, 7}) {
            for (int z : new int[]{1, 7}) {
                d.set(x, 2, z, "lantern");
            }
        }
        return d;
    }

    private static Draft bridge() {
        Draft d = new Draft(5, 7, 21, 0, false);
        for (int z = 0; z < 21; z++) {
            // Höhe in halben Blöcken, darum steigt die Brücke ganz sanft.
            int half = 1 + (int) Math.round(6 * Math.sin(Math.PI * z / 20));
            int y = (half + 1) / 2 - 1;
            boolean slab = half % 2 == 1;
            d.fill(1, y, z, 3, y, z, slab ? "dark_oak_slab" : "dark_oak_planks");
            if (y > 0) {
                d.fill(1, y - 1, z, 3, y - 1, z, "stone_brick_slab[type=top]");
            }
            for (int x : new int[]{0, 4}) {
                if (y > 0) {
                    d.set(x, y - 1, z, stone(x, y - 1, z));
                }
                d.set(x, y, z, stone(x, y, z));
                d.set(x, y + 1, z, "stone_brick_wall");
                d.fill(x, y + 2, z, x, Math.min(6, y + 3), z, AIR);
                if (z % 5 == 0) {
                    d.set(x, y + 2, z, "lantern");
                }
            }
            d.fill(1, y + 1, z, 3, Math.min(6, y + 3), z, AIR);
        }
        return d;
    }

    static Draft farm() {
        Draft d = new Draft(11, 4, 11, 1, true);
        d.fill(1, 0, 1, 9, 0, 9, "farmland[moisture=7]");
        d.walls(0, 0, 0, 10, 0, 10, "spruce_planks");
        d.walls(0, 1, 0, 10, 1, 10, "spruce_fence");
        d.set(5, 1, 0, "spruce_fence_gate[facing=south]");
        // Der Steg steht im Wasser: Man kann darauf laufen und die Felder bleiben nass.
        d.fill(5, 0, 1, 5, 0, 9, "spruce_slab[type=bottom,waterlogged=true]");
        String[] crops = {"wheat[age=7]", "wheat[age=7]", "carrots[age=7]", "carrots[age=7]", null,
                "potatoes[age=7]", "potatoes[age=7]", "beetroots[age=3]", "beetroots[age=3]"};
        for (int i = 0; i < 9; i++) {
            if (crops[i] != null) {
                d.fill(1 + i, 1, 1, 1 + i, 1, 9, crops[i]);
            }
        }
        for (int x : new int[]{0, 10}) {
            for (int z : new int[]{0, 5, 10}) {
                d.set(x, 1, z, "spruce_log");
                d.set(x, 2, z, "lantern");
            }
        }
        d.set(5, 0, 9, "spruce_planks");
        d.set(5, 1, 9, "composter");
        return d;
    }

    static Draft tree() {
        Draft d = new Draft(15, 16, 15, 0, false);
        String leaves = "cherry_leaves[persistent=true]";
        d.ball(7, 11.5, 7, 5.6, 3.6, leaves);
        d.ball(3.5, 9, 6, 3.4, 2.3, leaves);
        d.ball(11, 9.5, 8.5, 3.5, 2.5, leaves);
        d.ball(8, 9, 11, 3.3, 2.2, leaves);
        d.ball(6.5, 8.8, 3.3, 3.2, 2.2, leaves);
        d.fill(7, 0, 7, 7, 12, 7, "cherry_log");
        d.fill(8, 0, 7, 8, 6, 7, "cherry_log");
        d.fill(7, 0, 8, 7, 5, 8, "cherry_log");
        d.set(6, 0, 7, "cherry_wood");
        d.set(7, 0, 6, "cherry_wood");
        d.set(8, 0, 8, "cherry_wood");
        d.set(9, 0, 7, "cherry_wood");
        int[][] tips = {{3, 9, 6}, {11, 9, 8}, {8, 9, 11}, {6, 9, 3}};
        for (int[] t : tips) {
            for (int i = 0; i <= 8; i++) {
                d.set((int) Math.round(7 + (t[0] - 7) * i / 8.0), (int) Math.round(5 + (t[1] - 5) * i / 8.0),
                        (int) Math.round(7 + (t[2] - 7) * i / 8.0), "cherry_wood");
            }
        }
        return d;
    }
}
