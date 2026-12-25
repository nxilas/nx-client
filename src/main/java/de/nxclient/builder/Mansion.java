package de.nxclient.builder;

import de.nxclient.builder.Blueprints.Draft;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Random;

/** Die riesigen Villen mit Garten: 101 x 101 und 201 x 201 Blöcke. */
final class Mansion {
    private static final String WHITE = "white_concrete";
    private static final String BLACK = "black_concrete";
    private static final String QUARTZ = "smooth_quartz";
    private static final String GLASS = "light_gray_stained_glass";
    private static final String GRASS = "grass_block";
    private static final String HEDGE = "oak_leaves[persistent=true]";
    private static final String BUSH = "flowering_azalea_leaves[persistent=true]";
    /** Höhe von Boden zu Boden. */
    private static final int FLOOR = 6;
    /** Ein Zimmer ist 11 breit, dazu eine Wand. */
    private static final int ROOM = 12;
    private static final int DEPTH = 38;

    private final Draft d;
    private final Random random = new Random(7);
    /** Welches Zimmer als nächstes dran ist. */
    private int rooms;

    private Mansion(int size, int height) {
        this.d = new Draft(size, height, size, 1, true);
    }

    static Draft small() {
        Mansion m = new Mansion(101, 24);
        m.grounds(50);
        m.plaza(50, 20, 11);
        m.house(50, 38, 2, 2, 1);
        m.path(47, 77, 53, 80);
        m.pool(32, 81, 68, 95);
        m.garage(5, 8, 2);
        m.helipad(81, 18, 8);
        m.path(63, 17, 72, 19);
        m.trees(60);
        m.flowers();
        return m.d;
    }

    static Draft large() {
        Mansion m = new Mansion(201, 30);
        m.grounds(100);
        m.plaza(100, 25, 14);
        m.house(100, 48, 5, 5, 4, 2);
        // Innenhof mit Pool zwischen den beiden Häusern.
        m.d.fill(52, 0, 87, 148, 0, 121, "light_gray_concrete");
        m.pool(72, 92, 128, 116);
        m.house(100, 122, 3, 3, 2);
        m.gallery(58, 86, 122);
        m.gallery(142, 86, 122);
        m.garage(8, 12, 4);
        m.helipad(170, 24, 11);
        m.path(117, 23, 158, 27);
        m.court(156, 128, 190, 158);
        m.pavilion(28, 142);
        m.path(97, 161, 103, 164);
        m.maze(60, 165, 40, 15);
        m.trees(420);
        m.flowers();
        return m.d;
    }

    private String at(int x, int y, int z) {
        return this.d.cells[(y * this.d.l + z) * this.d.w + x];
    }

    private void path(int x0, int z0, int x1, int z1) {
        this.d.fill(x0, 0, z0, x1, 0, z1, "light_gray_concrete");
    }

    // ---------- Haus ----------

    /** cols = Zimmer links und rechts pro Etage. Oben werden es weniger, dort entstehen Dachterrassen. */
    private void house(int cx, int z0, int... cols) {
        for (int f = 0; f < cols.length; f++) {
            storey(cx, z0, f, cols[f], f == 0 ? cols[0] : cols[f - 1]);
        }
        int top = cols.length * FLOOR;
        int half = ROOM * (cols[cols.length - 1] + 1);
        roof(cx - half, top, z0, cx + half, z0 + DEPTH);
        terrace(cx - half + 3, top, z0 + 3, cx - 12, z0 + DEPTH - 3);
        terrace(cx + 12, top, z0 + 3, cx + half - 3, z0 + DEPTH - 3);
        solar(cx, top, z0 + 5);
        hall(cx, z0);
        for (int f = 1; f < cols.length; f++) {
            stairs(cx, z0 + (f % 2 == 1 ? 33 : 25), f * FLOOR);
        }
        hut(cx, z0 + (cols.length % 2 == 0 ? 33 : 25), top);
        portico(cx, z0);
        entrance(cx, z0);
        entrance(cx, z0 + DEPTH);
    }

    private void roof(int x0, int y, int z0, int x1, int z1) {
        this.d.fill(x0, y, z0, x1, y, z1, QUARTZ);
        this.d.walls(x0, y, z0, x1, y, z1, BLACK);
        this.d.walls(x0, y + 1, z0, x1, y + 1, z1, "glass_pane");
    }

    /** Dachgarten: vorne und hinten Rasen mit Büschen, in der Mitte Sitzplätze. */
    private void terrace(int x0, int y, int z0, int x1, int z1) {
        for (int z : new int[]{z0, z1 - 9}) {
            this.d.fill(x0, y, z, x1, y, z + 9, GRASS);
            this.d.walls(x0, y, z, x1, y, z + 9, "birch_planks");
            for (int x = x0 + 1; x < x1; x += 3) {
                this.d.set(x, y + 1, z + 1, HEDGE);
                this.d.set(x, y + 1, z + 8, BUSH);
            }
            int mid = (x0 + x1) / 2;
            this.d.set(mid, y + 1, z + 4, "cherry_log");
            this.d.set(mid, y + 2, z + 4, "cherry_log");
            this.d.fill(mid - 1, y + 3, z + 3, mid + 1, y + 3, z + 5, "cherry_leaves[persistent=true]");
            this.d.set(mid, y + 4, z + 4, "cherry_leaves[persistent=true]");
            this.d.set(x0, y + 1, z, "lantern");
            this.d.set(x1, y + 1, z + 9, "lantern");
        }
        int m = (z0 + z1) / 2;
        for (int x = x0 + 2; x + 2 <= x1; x += 7) {
            this.d.set(x, y + 1, m + 2, "quartz_stairs[facing=west]");
            this.d.set(x + 1, y + 1, m + 2, "dark_oak_slab[type=top]");
            this.d.set(x + 2, y + 1, m + 2, "quartz_stairs[facing=east]");
            this.d.set(x + 1, y + 2, m + 2, "lantern");
        }
    }

    /** Solaranlage auf dem Dach. */
    private void solar(int cx, int y, int z0) {
        for (int z = z0; z < z0 + 12; z += 4) {
            this.d.fill(cx - 7, y + 1, z, cx + 7, y + 1, z + 1, "daylight_detector");
        }
        this.d.set(cx - 9, y + 1, z0 + 5, "lantern");
        this.d.set(cx + 9, y + 1, z0 + 5, "lantern");
    }

    private void storey(int cx, int z0, int f, int cols, int below) {
        int y = f * FLOOR;
        int half = ROOM * (cols + 1);
        int x0 = cx - half;
        int x1 = cx + half;
        int z1 = z0 + DEPTH;
        if (below > cols) {
            int wide = ROOM * (below + 1);
            roof(cx - wide, y, z0, cx + wide, z1);
            this.d.walls(x0, y + 1, z0, x1, y + 1, z1, Blueprints.AIR);
            terrace(cx - wide + 2, y, z0 + 2, x0 - 2, z1 - 2);
            terrace(x1 + 2, y, z0 + 2, cx + wide - 2, z1 - 2);
        }
        this.d.fill(x0, y, z0, x1, y, z1, "birch_planks");
        this.d.walls(x0, y, z0, x1, y, z1, BLACK);
        for (int x = x0; x <= x1; x++) {
            boolean pillar = (x - x0) % 6 == 0;
            facade(x, y, z0, pillar);
            facade(x, y, z1, pillar);
        }
        for (int z = z0; z <= z1; z++) {
            int t = z - z0;
            boolean pillar = t == 0 || t == 8 || t == 16 || t == 22 || t == 30 || t == DEPTH;
            facade(x0, y, z, pillar);
            facade(x1, y, z, pillar);
        }
        // Flur in der Mitte, Zimmer davor und dahinter.
        for (int side = -1; side <= 1; side += 2) {
            for (int c = 0; c < cols; c++) {
                int wall = cx + side * ROOM * (c + 1);
                int left = side < 0 ? wall - ROOM + 1 : wall + 1;
                this.d.fill(wall, y + 1, z0 + 1, wall, y + 5, z0 + 16, WHITE);
                this.d.fill(wall, y + 1, z0 + 22, wall, y + 5, z1 - 1, WHITE);
                this.d.fill(wall, y + 5, z0 + 17, wall, y + 5, z0 + 21, WHITE);
                this.d.fill(left, y + 1, z0 + 16, left + 10, y + 5, z0 + 16, WHITE);
                this.d.fill(left, y + 1, z0 + 22, left + 10, y + 5, z0 + 22, WHITE);
                this.d.door(left + 5, y + 1, z0 + 16, "dark_oak");
                this.d.door(left + 5, y + 1, z0 + 22, "dark_oak");
                this.d.fill(left, y + 1, z0 + 18, left + 10, y + 1, z0 + 20, "purple_carpet");
                this.d.set(left + 5, y + 5, z0 + 19, "lantern[hanging=true]");
                new Room(left, y + 1, z0 + 15, -1).furnish(this.rooms++);
                new Room(left, y + 1, z0 + 23, 1).furnish(this.rooms++);
            }
            // Am Ende vom Flur geht es in den Garten oder auf die Dachterrasse.
            if (f == 0 || below > cols) {
                int end = cx + side * half;
                String facing = side < 0 ? "west" : "east";
                this.d.set(end, y + 1, z0 + 19, "dark_oak_door[facing=" + facing + ",half=lower]");
                this.d.set(end, y + 2, z0 + 19, "dark_oak_door[facing=" + facing + ",half=upper]");
            }
        }
    }

    private void facade(int x, int y, int z, boolean pillar) {
        this.d.fill(x, y + 1, z, x, y + 4, z, pillar ? WHITE : GLASS);
        this.d.set(x, y + 5, z, WHITE);
    }

    /** Eingangshalle über zwei Etagen mit großer Treppe und Galerie. */
    private void hall(int cx, int z0) {
        for (int z = z0 + 1; z < z0 + DEPTH; z++) {
            for (int x = cx - 11; x <= cx + 11; x++) {
                this.d.set(x, 0, z, (x - cx + z - z0) % 4 == 0 || (x - cx - z + z0) % 4 == 0 ? "gray_concrete" : QUARTZ);
            }
        }
        this.d.fill(cx - 8, FLOOR, z0 + 1, cx + 8, FLOOR, z0 + 19, Blueprints.AIR);
        for (int side = -1; side <= 1; side += 2) {
            this.d.fill(cx + side * 9, FLOOR + 1, z0 + 1, cx + side * 9, FLOOR + 1, z0 + 20, "glass_pane");
        }
        this.d.fill(cx - 8, FLOOR + 1, z0 + 20, cx - 4, FLOOR + 1, z0 + 20, "glass_pane");
        this.d.fill(cx + 4, FLOOR + 1, z0 + 20, cx + 8, FLOOR + 1, z0 + 20, "glass_pane");
        for (int i = 0; i < FLOOR; i++) {
            int z = z0 + 14 + i;
            if (i > 0) {
                this.d.fill(cx - 3, 1, z, cx + 3, i, z, QUARTZ);
            }
            this.d.fill(cx - 3, 1 + i, z, cx + 3, 1 + i, z, "quartz_stairs[facing=south]");
            this.d.fill(cx - 1, 1, z0 + 2, cx + 1, 1, z0 + 13, "purple_carpet");
        }
        // Kronleuchter.
        int top = FLOOR * 2 - 1;
        this.d.fill(cx, top - 1, z0 + 8, cx, top, z0 + 8, "iron_chain");
        this.d.set(cx, top - 2, z0 + 8, "sea_lantern");
        for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            this.d.set(cx + o[0], top - 2, z0 + 8 + o[1], "end_rod[facing=" + (o[0] > 0 ? "east" : o[0] < 0 ? "west" : o[1] > 0 ? "south" : "north") + "]");
        }
        for (int x : new int[]{cx - 6, cx + 6}) {
            for (int z : new int[]{z0 + 25, z0 + 32}) {
                this.d.set(x, 5, z, "lantern[hanging=true]");
            }
            this.d.set(x, 1, z0 + 2, QUARTZ);
            this.d.set(x, 2, z0 + 2, BUSH);
            this.d.set(x, 4, z0 + 1, "purple_wall_banner[facing=south]");
        }
        for (int x : new int[]{cx - 10, cx + 10}) {
            this.d.set(x, 5, z0 + 6, "lantern[hanging=true]");
            this.d.set(x, 5, z0 + 13, "lantern[hanging=true]");
        }
        // Sofaecke hinter der Treppe.
        this.d.fill(cx - 4, 1, z0 + 27, cx + 4, 1, z0 + 32, "purple_carpet");
        this.d.fill(cx - 3, 1, z0 + 27, cx + 3, 1, z0 + 27, "quartz_stairs[facing=north]");
        this.d.fill(cx - 3, 1, z0 + 32, cx + 3, 1, z0 + 32, "quartz_stairs[facing=south]");
        this.d.fill(cx - 1, 1, z0 + 29, cx + 1, 1, z0 + 30, "dark_oak_slab[type=top]");
    }

    /** Treppe in der Halle zur nächsten Etage. y = Boden der Etage, drei Blöcke breit ab z. */
    private void stairs(int cx, int z, int y) {
        int up = y + FLOOR;
        this.d.fill(cx - 4, up, z, cx - 1, up, z + 2, Blueprints.AIR);
        for (int i = 0; i < FLOOR; i++) {
            if (i > 0) {
                this.d.fill(cx - 6 + i, y + 1, z, cx - 6 + i, y + i, z + 2, QUARTZ);
            }
            this.d.fill(cx - 6 + i, y + 1 + i, z, cx - 6 + i, y + 1 + i, z + 2, "quartz_stairs[facing=east]");
        }
        this.d.fill(cx - 5, up + 1, z - 1, cx - 1, up + 1, z - 1, "glass_pane");
        this.d.fill(cx - 5, up + 1, z + 3, cx - 1, up + 1, z + 3, "glass_pane");
        this.d.fill(cx - 5, up + 1, z, cx - 5, up + 1, z + 2, "glass_pane");
        this.d.set(cx + 5, y + 5, z + 1, "lantern[hanging=true]");
        this.d.set(cx, y + 5, z - 5, "lantern[hanging=true]");
        this.d.set(cx - 8, y + 5, z + 1, "lantern[hanging=true]");
    }

    /** Kleines Glashaus über dem Ausgang aufs Dach. */
    private void hut(int cx, int z, int y) {
        this.d.walls(cx - 6, y + 1, z - 1, cx + 2, y + 3, z + 3, GLASS);
        this.d.fill(cx - 6, y + 4, z - 1, cx + 2, y + 4, z + 3, BLACK);
        this.d.set(cx + 2, y + 1, z + 1, "dark_oak_door[facing=east,half=lower]");
        this.d.set(cx + 2, y + 2, z + 1, "dark_oak_door[facing=east,half=upper]");
        this.d.set(cx, y + 3, z + 1, "lantern[hanging=true]");
    }

    private void portico(int cx, int z0) {
        this.d.fill(cx - 11, 0, z0 - 5, cx + 11, 0, z0 - 1, QUARTZ);
        this.d.fill(cx - 11, FLOOR * 2, z0 - 5, cx + 11, FLOOR * 2, z0 - 1, QUARTZ);
        this.d.fill(cx - 11, FLOOR * 2, z0 - 5, cx + 11, FLOOR * 2, z0 - 5, BLACK);
        for (int x : new int[]{cx - 10, cx - 4, cx + 4, cx + 10}) {
            this.d.fill(x, 1, z0 - 4, x, FLOOR * 2 - 1, z0 - 4, "quartz_pillar");
            this.d.set(x, 1, z0 - 4, "chiseled_quartz_block");
            this.d.set(x, FLOOR * 2 - 1, z0 - 4, "chiseled_quartz_block");
        }
        this.d.set(cx - 7, FLOOR * 2, z0 - 3, "sea_lantern");
        this.d.set(cx, FLOOR * 2, z0 - 3, "sea_lantern");
        this.d.set(cx + 7, FLOOR * 2, z0 - 3, "sea_lantern");
    }

    private void entrance(int cx, int z) {
        this.d.fill(cx - 2, 1, z, cx + 2, 4, z, BLACK);
        this.d.door(cx - 1, 1, z, "dark_oak");
        this.d.door(cx + 1, 1, z, "dark_oak");
        this.d.fill(cx - 1, 3, z, cx + 1, 3, z, GLASS);
    }

    // ---------- Zimmer ----------

    /** Ein Zimmer, 11 breit und 15 tief. Die Tiefe zählt ab der Tür, dir zeigt weg von ihr. */
    private final class Room {
        private final int x;
        private final int y;
        private final int z;
        private final int dir;
        private final String away;
        private final String door;

        Room(int x, int y, int z, int dir) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.dir = dir;
            this.away = dir > 0 ? "south" : "north";
            this.door = dir > 0 ? "north" : "south";
        }

        void put(int a, int h, int b, String block) {
            Mansion.this.d.set(this.x + a, this.y + h, this.z + b * this.dir, block);
        }

        void fill(int a0, int h0, int b0, int a1, int h1, int b1, String block) {
            for (int h = h0; h <= h1; h++) {
                for (int b = b0; b <= b1; b++) {
                    for (int a = a0; a <= a1; a++) {
                        put(a, h, b, block);
                    }
                }
            }
        }

        void furnish(int number) {
            put(5, 4, 4, "lantern[hanging=true]");
            put(5, 4, 11, "lantern[hanging=true]");
            switch (number % 10) {
                case 0 -> living();
                case 1 -> kitchen();
                case 2, 6 -> bedroom();
                case 3 -> dining();
                case 4 -> library();
                case 5 -> bath();
                case 7 -> storage();
                case 8 -> play();
                default -> greenhouse();
            }
        }

        private void living() {
            fill(2, 0, 4, 8, 0, 11, "purple_carpet");
            fill(3, 0, 5, 7, 0, 5, "quartz_stairs[facing=" + this.door + "]");
            put(2, 0, 7, "quartz_stairs[facing=west]");
            put(2, 0, 8, "quartz_stairs[facing=west]");
            put(8, 0, 7, "quartz_stairs[facing=east]");
            put(8, 0, 8, "quartz_stairs[facing=east]");
            fill(4, 0, 7, 6, 0, 8, "dark_oak_slab[type=top]");
            fill(3, 0, 13, 7, 0, 13, "dark_oak_planks");
            fill(3, 1, 13, 7, 2, 13, BLACK);
            plant(0, 13);
            plant(10, 13);
        }

        private void plant(int a, int b) {
            put(a, 0, b, QUARTZ);
            put(a, 1, b, BUSH);
        }

        private void kitchen() {
            fill(0, 0, 2, 0, 0, 12, QUARTZ);
            fill(0, 2, 2, 0, 3, 12, "dark_oak_planks");
            put(0, 0, 4, "furnace[facing=east]");
            put(0, 0, 5, "smoker[facing=east]");
            put(0, 0, 6, "blast_furnace[facing=east]");
            put(0, 0, 8, "water_cauldron[level=3]");
            put(0, 0, 10, "crafting_table");
            put(0, 0, 11, "barrel[facing=east]");
            fill(10, 0, 9, 10, 2, 12, "iron_block");
            fill(4, 0, 5, 6, 0, 10, QUARTZ);
            fill(4, 1, 5, 6, 1, 5, "dark_oak_pressure_plate");
            put(5, 1, 8, "cake");
            for (int b = 5; b <= 9; b += 2) {
                put(7, 0, b, "dark_oak_stairs[facing=east]");
            }
        }

        private void bedroom() {
            fill(2, 0, 7, 8, 0, 11, "purple_carpet");
            for (int a = 5; a <= 6; a++) {
                put(a, 0, 12, "purple_bed[facing=" + this.away + ",part=foot]");
                put(a, 0, 13, "purple_bed[facing=" + this.away + ",part=head]");
            }
            put(4, 0, 13, "dark_oak_planks");
            put(7, 0, 13, "dark_oak_planks");
            put(4, 1, 13, "lantern");
            put(7, 1, 13, "lantern");
            fill(0, 0, 4, 0, 2, 9, "barrel[facing=east]");
            fill(10, 0, 5, 10, 0, 8, "dark_oak_slab[type=top]");
            put(9, 0, 6, "dark_oak_stairs[facing=west]");
            put(10, 1, 8, "lantern");
        }

        private void dining() {
            fill(4, 0, 3, 6, 0, 11, "dark_oak_slab[type=top]");
            for (int b = 3; b <= 11; b += 2) {
                put(3, 0, b, "dark_oak_stairs[facing=west]");
                put(7, 0, b, "dark_oak_stairs[facing=east]");
            }
            put(5, 1, 7, "cake");
            put(5, 1, 4, "lantern");
            put(5, 1, 10, "lantern");
            plant(0, 13);
            plant(10, 13);
            plant(0, 1);
            plant(10, 1);
        }

        private void library() {
            fill(0, 0, 1, 0, 3, 13, "bookshelf");
            fill(10, 0, 1, 10, 3, 13, "bookshelf");
            fill(3, 0, 8, 7, 1, 12, "bookshelf");
            fill(4, 0, 8, 6, 1, 11, Blueprints.AIR);
            put(5, 0, 10, "enchanting_table");
            put(2, 0, 4, "lectern[facing=east]");
            put(8, 0, 4, "anvil[facing=north]");
        }

        private void bath() {
            fill(3, 0, 8, 7, 0, 12, QUARTZ);
            fill(4, 0, 9, 6, 0, 11, "water");
            fill(0, 0, 3, 0, 0, 6, QUARTZ);
            put(0, 0, 4, "water_cauldron[level=3]");
            put(0, 0, 5, "water_cauldron[level=3]");
            fill(0, 1, 3, 0, 2, 6, "light_blue_stained_glass");
            fill(3, 0, 6, 7, 0, 7, "white_carpet");
            plant(10, 13);
            plant(0, 13);
        }

        private void storage() {
            for (int b = 1; b <= 13; b++) {
                fill(0, 0, b, 0, 2, b, "barrel[facing=east]");
                fill(10, 0, b, 10, 2, b, "barrel[facing=west]");
            }
            for (int b = 5; b <= 9; b += 2) {
                put(4, 0, b, "chest[facing=west]");
                put(6, 0, b, "chest[facing=east]");
            }
            put(4, 0, 12, "crafting_table");
            put(5, 0, 12, "ender_chest[facing=" + this.door + "]");
            put(6, 0, 12, "smithing_table");
        }

        private void play() {
            fill(3, 0, 5, 7, 0, 10, "dark_oak_planks");
            fill(4, 0, 6, 6, 0, 9, "green_wool");
            put(0, 0, 13, "jukebox");
            put(1, 0, 13, "note_block");
            put(2, 0, 13, "note_block");
            fill(8, 1, 13, 9, 2, 13, "target");
            fill(8, 0, 13, 9, 0, 13, "dark_oak_planks");
            fill(0, 0, 3, 0, 0, 8, "dark_oak_stairs[facing=west]");
        }

        private void greenhouse() {
            for (int a : new int[]{1, 8}) {
                fill(a, 0, 2, a + 1, 0, 12, "moss_block");
                for (int b = 2; b <= 12; b++) {
                    put(a, 1, b, b % 3 == 0 ? BUSH : "allium");
                    put(a + 1, 1, b, b % 3 == 1 ? BUSH : "fern");
                }
            }
            fill(4, 0, 12, 6, 0, 12, "quartz_stairs[facing=" + this.away + "]");
            put(5, 0, 7, QUARTZ);
            put(5, 1, 7, HEDGE);
            put(5, 2, 7, BUSH);
        }
    }

    /** Glasgang zwischen den beiden Häusern. */
    private void gallery(int cx, int z0, int z1) {
        this.d.fill(cx - 3, 0, z0 + 1, cx + 3, 0, z1 - 1, QUARTZ);
        this.d.fill(cx - 3, 1, z0 + 1, cx - 3, 4, z1 - 1, GLASS);
        this.d.fill(cx + 3, 1, z0 + 1, cx + 3, 4, z1 - 1, GLASS);
        this.d.fill(cx - 3, 5, z0 + 1, cx + 3, 5, z1 - 1, BLACK);
        this.d.fill(cx - 2, 5, z0 + 1, cx + 2, 5, z1 - 1, GLASS);
        for (int z = z0 + 6; z < z1; z += 6) {
            for (int x : new int[]{cx - 3, cx + 3}) {
                this.d.fill(x, 1, z, x, 4, z, WHITE);
            }
            this.d.fill(cx - 2, 5, z, cx + 2, 5, z, BLACK);
            this.d.set(cx, 4, z, "lantern[hanging=true]");
        }
        this.d.fill(cx - 1, 1, z0 + 1, cx + 1, 1, z1 - 1, "purple_carpet");
        for (int z : new int[]{z0, z1}) {
            this.d.door(cx, 1, z, "dark_oak");
            // Im Zimmer dahinter muss der Weg frei sein.
            int inside = z == z0 ? -1 : 1;
            this.d.fill(cx, 1, z + inside, cx, 2, z + inside, Blueprints.AIR);
        }
        // Mitten im Gang geht es links und rechts in den Hof.
        for (int side = -1; side <= 1; side += 2) {
            String facing = side < 0 ? "west" : "east";
            this.d.set(cx + side * 3, 1, (z0 + z1) / 2 + 1, "dark_oak_door[facing=" + facing + ",half=lower]");
            this.d.set(cx + side * 3, 2, (z0 + z1) / 2 + 1, "dark_oak_door[facing=" + facing + ",half=upper]");
        }
    }

    // ---------- Garten ----------

    private void grounds(int cx) {
        int end = this.d.w - 1;
        this.d.fill(0, 0, 0, end, 0, end, GRASS);
        this.d.walls(0, 0, 0, end, 0, end, QUARTZ);
        this.d.walls(0, 1, 0, end, 2, end, WHITE);
        this.d.walls(0, 3, 0, end, 3, end, "polished_blackstone_slab");
        for (int i = 0; i <= end; i += 10) {
            for (int[] p : new int[][]{{i, 0}, {i, end}, {0, i}, {end, i}}) {
                this.d.fill(p[0], 1, p[1], p[0], 3, p[1], BLACK);
                this.d.set(p[0], 4, p[1], "lantern");
            }
        }
        // Einfahrt.
        this.d.fill(cx - 4, 1, 0, cx + 4, 4, 0, Blueprints.AIR);
        for (int x : new int[]{cx - 5, cx + 5}) {
            this.d.fill(x, 1, 0, x, 5, 0, BLACK);
            this.d.set(x, 6, 0, "sea_lantern");
        }
    }

    /** Auffahrt und runder Platz mit Brunnen vor dem Haus. */
    private void plaza(int cx, int cz, int r) {
        int house = this.d.w > 150 ? 42 : 32;
        this.d.fill(cx - 4, 0, 0, cx + 4, 0, house, "gray_concrete");
        for (int z = 2; z < cz - r - 1; z += 2) {
            this.d.set(cx - 5, 1, z, HEDGE);
            this.d.set(cx + 5, 1, z, HEDGE);
            this.d.set(cx - 5, 1, z + 1, BUSH);
            this.d.set(cx + 5, 1, z + 1, BUSH);
        }
        for (int z = cz - r - 1; z <= cz + r + 1; z++) {
            for (int x = cx - r - 1; x <= cx + r + 1; x++) {
                double dist = Math.hypot(x - cx, z - cz);
                if (dist <= r + 0.5) {
                    this.d.set(x, 0, z, dist > r - 0.5 ? QUARTZ : "gray_concrete");
                }
                if (dist <= 5.5) {
                    this.d.set(x, 0, z, QUARTZ);
                    this.d.set(x, 1, z, dist > 4.5 ? "chiseled_quartz_block" : "water");
                }
                if (dist <= 2.5) {
                    this.d.set(x, 4, z, dist > 1.5 ? QUARTZ : "water");
                    this.d.set(x, 3, z, dist > 1.5 ? "smooth_quartz_slab[type=top]" : QUARTZ);
                }
            }
        }
        this.d.fill(cx, 1, cz, cx, 5, cz, "quartz_pillar");
        this.d.set(cx, 6, cz, "sea_lantern");
        for (int[] o : new int[][]{{1, 1}, {1, -1}, {-1, 1}, {-1, -1}}) {
            lamp(cx + o[0] * (int) (r * 0.62), cz + o[1] * (int) (r * 0.62));
        }
    }

    private void lamp(int x, int z) {
        this.d.fill(x, 1, z, x, 3, z, "polished_blackstone_wall");
        this.d.set(x, 4, z, "lantern");
    }

    private void pool(int x0, int z0, int x1, int z1) {
        this.d.fill(x0, 0, z0, x1, 0, z1, QUARTZ);
        this.d.fill(x0 + 4, 0, z0 + 4, x1 - 4, 0, z1 - 4, "water");
        for (int x = x0 + 5; x <= x1 - 6; x += 6) {
            // Liegen und Sonnenschirme.
            this.d.set(x, 1, z1 - 1, "quartz_stairs[facing=south]");
            this.d.set(x, 1, z1 - 2, "smooth_quartz_slab");
            this.d.fill(x + 2, 1, z1 - 1, x + 2, 2, z1 - 1, "dark_oak_fence");
            this.d.fill(x + 1, 3, z1 - 2, x + 3, 3, z1, "purple_wool");
        }
        for (int x : new int[]{x0 + 1, x1 - 1}) {
            lamp(x, z0 + 1);
            lamp(x, z1 - 1);
        }
    }

    /** Garage mit Autos, die Tore zeigen zur Auffahrt nach Osten. */
    private void garage(int x0, int z0, int cars) {
        int x1 = x0 + 16;
        int z1 = z0 + cars * 8;
        this.d.fill(x0, 0, z0, x1, 0, z1, "gray_concrete");
        this.d.fill(x0, 1, z0, x1, 5, z1, Blueprints.AIR);
        this.d.walls(x0, 1, z0, x1, 5, z1, WHITE);
        this.d.fill(x0, 6, z0, x1, 6, z1, QUARTZ);
        this.d.walls(x0, 6, z0, x1, 6, z1, BLACK);
        String[] paint = {"purple_concrete", "red_concrete", "yellow_concrete", "blue_concrete"};
        for (int i = 0; i < cars; i++) {
            int z = z0 + i * 8 + 2;
            this.d.fill(x1, 1, z - 1, x1, 4, z + 5, Blueprints.AIR);
            this.d.set(x0 + 8, 6, z + 2, "sea_lantern");
            car(x0 + 4, z + 1, paint[i % paint.length]);
        }
        // Weg bis zur Auffahrt.
        int mid = (z0 + z1) / 2;
        this.d.fill(x1 + 1, 0, z0 + 1, x1 + 9, 0, z1 - 1, "gray_concrete");
        this.d.fill(x1 + 10, 0, mid - 3, this.d.w / 2 - (this.d.w > 150 ? 15 : 12), 0, mid + 3, "gray_concrete");
    }

    private void car(int x, int z, String paint) {
        this.d.fill(x, 1, z, x + 7, 1, z + 2, paint);
        for (int wx : new int[]{x + 1, x + 6}) {
            this.d.set(wx, 1, z, "coal_block");
            this.d.set(wx, 1, z + 2, "coal_block");
        }
        this.d.fill(x + 1, 2, z, x + 5, 2, z + 2, "black_stained_glass");
        this.d.fill(x + 2, 3, z, x + 4, 3, z + 2, BLACK);
        this.d.set(x + 7, 1, z, "sea_lantern");
        this.d.set(x + 7, 1, z + 2, "sea_lantern");
        this.d.set(x, 1, z, "redstone_block");
        this.d.set(x, 1, z + 2, "redstone_block");
    }

    private void helipad(int cx, int cz, int r) {
        for (int z = cz - r; z <= cz + r; z++) {
            for (int x = cx - r; x <= cx + r; x++) {
                double dist = Math.hypot(x - cx, z - cz);
                if (dist <= r + 0.4) {
                    this.d.set(x, 0, z, dist > r - 0.6 ? "yellow_concrete" : "gray_concrete");
                }
            }
        }
        this.d.fill(cx - 3, 0, cz - 4, cx - 2, 0, cz + 4, WHITE);
        this.d.fill(cx + 2, 0, cz - 4, cx + 3, 0, cz + 4, WHITE);
        this.d.fill(cx - 1, 0, cz, cx + 1, 0, cz, WHITE);
        for (int[] o : new int[][]{{r - 1, 0}, {1 - r, 0}, {0, r - 1}, {0, 1 - r}}) {
            this.d.set(cx + o[0], 0, cz + o[1], "sea_lantern");
        }
    }

    /** Kampfplatz mit Zaun. */
    private void court(int x0, int z0, int x1, int z1) {
        this.d.fill(x0, 0, z0, x1, 0, z1, "deepslate_tiles");
        this.d.walls(x0 + 2, 0, z0 + 2, x1 - 2, 0, z1 - 2, "purple_concrete");
        this.d.fill(x0 + 2, 0, (z0 + z1) / 2, x1 - 2, 0, (z0 + z1) / 2, "purple_concrete");
        this.d.walls(x0, 1, z0, x1, 3, z1, "iron_bars");
        this.d.fill(x0, 1, (z0 + z1) / 2 - 1, x0, 3, (z0 + z1) / 2 + 1, Blueprints.AIR);
        for (int x : new int[]{x0, x1}) {
            for (int z : new int[]{z0, z1}) {
                this.d.fill(x, 1, z, x, 5, z, BLACK);
                this.d.set(x, 6, z, "sea_lantern");
            }
        }
    }

    private void pavilion(int cx, int cz) {
        for (int z = cz - 7; z <= cz + 7; z++) {
            for (int x = cx - 7; x <= cx + 7; x++) {
                double dist = Math.hypot(x - cx, z - cz);
                if (dist <= 7.4) {
                    this.d.set(x, 0, z, QUARTZ);
                    int y = 5 + (int) ((7.4 - dist) / 2);
                    this.d.set(x, y, z, "purple_concrete");
                    if (dist < 1) {
                        this.d.set(x, y + 1, z, "sea_lantern");
                    }
                }
            }
        }
        for (int i = 0; i < 8; i++) {
            int x = cx + (int) Math.round(6 * Math.cos(Math.PI * i / 4));
            int z = cz + (int) Math.round(6 * Math.sin(Math.PI * i / 4));
            this.d.fill(x, 1, z, x, 4, z, "quartz_pillar");
        }
        this.d.fill(cx - 1, 1, cz - 1, cx + 1, 1, cz + 1, "dark_oak_slab[type=top]");
        this.d.set(cx, 2, cz, "lantern");
    }

    /** Irrgarten aus Hecken. Jeder Gang ist erreichbar, in der Mitte steht eine Belohnung. */
    private void maze(int x0, int z0, int cols, int rows) {
        int w = cols * 2 + 1;
        int l = rows * 2 + 1;
        this.d.fill(x0, 0, z0, x0 + w - 1, 0, z0 + l - 1, "gravel");
        this.d.fill(x0, 1, z0, x0 + w - 1, 3, z0 + l - 1, HEDGE);
        boolean[][] seen = new boolean[cols][rows];
        Deque<int[]> way = new ArrayDeque<>();
        way.push(new int[]{cols / 2, 0});
        seen[cols / 2][0] = true;
        this.d.fill(x0 + cols / 2 * 2 + 1, 1, z0, x0 + cols / 2 * 2 + 1, 3, z0 + 1, Blueprints.AIR);
        int[][] steps = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!way.isEmpty()) {
            int[] c = way.peek();
            int from = this.random.nextInt(4);
            boolean moved = false;
            for (int i = 0; i < 4 && !moved; i++) {
                int[] s = steps[(from + i) % 4];
                int a = c[0] + s[0];
                int b = c[1] + s[1];
                if (a < 0 || b < 0 || a >= cols || b >= rows || seen[a][b]) {
                    continue;
                }
                seen[a][b] = true;
                this.d.fill(x0 + a * 2 + 1, 1, z0 + b * 2 + 1, x0 + a * 2 + 1, 3, z0 + b * 2 + 1, Blueprints.AIR);
                int mx = x0 + c[0] + a + 1;
                int mz = z0 + c[1] + b + 1;
                this.d.fill(mx, 1, mz, mx, 3, mz, Blueprints.AIR);
                way.push(new int[]{a, b});
                moved = true;
            }
            if (!moved) {
                way.pop();
            }
        }
        int mx = x0 + cols / 2 * 2;
        int mz = z0 + rows / 2 * 2;
        this.d.fill(mx - 1, 1, mz - 1, mx + 3, 3, mz + 3, Blueprints.AIR);
        this.d.set(mx + 1, 1, mz + 1, "diamond_block");
        this.d.set(mx + 1, 2, mz + 1, "lantern");
    }

    private boolean free(int cx, int cz, int r) {
        if (cx - r < 2 || cz - r < 2 || cx + r > this.d.w - 3 || cz + r > this.d.l - 3) {
            return false;
        }
        for (int z = cz - r; z <= cz + r; z++) {
            for (int x = cx - r; x <= cx + r; x++) {
                if (!GRASS.equals(at(x, 0, z)) || !Blueprints.AIR.equals(at(x, 1, z)) || !Blueprints.AIR.equals(at(x, 5, z))) {
                    return false;
                }
            }
        }
        return true;
    }

    private void trees(int tries) {
        for (int i = 0; i < tries; i++) {
            int x = this.random.nextInt(this.d.w);
            int z = this.random.nextInt(this.d.l);
            if (!free(x, z, 4)) {
                continue;
            }
            boolean cherry = this.random.nextInt(3) == 0;
            int high = 5 + this.random.nextInt(3);
            String leaves = cherry ? "cherry_leaves[persistent=true]" : HEDGE;
            crown(x, high, z, 3.4, 2.6, leaves);
            this.d.fill(x, 1, z, x, high, z, cherry ? "cherry_log" : "oak_log");
        }
    }

    private void crown(int cx, int cy, int cz, double r, double rh, String leaves) {
        for (int y = cy - 3; y <= cy + 3; y++) {
            for (int z = cz - 4; z <= cz + 4; z++) {
                for (int x = cx - 4; x <= cx + 4; x++) {
                    double dist = Math.pow((x - cx) / r, 2) + Math.pow((y - cy) / rh, 2) + Math.pow((z - cz) / r, 2);
                    if (dist < 1 && (dist < 0.7 || this.random.nextInt(4) > 0)) {
                        this.d.set(x, y, z, leaves);
                    }
                }
            }
        }
    }

    private void flowers() {
        String[] kinds = {"allium", "azure_bluet", "poppy", "oxeye_daisy", "short_grass", "short_grass", "short_grass"};
        for (int z = 1; z < this.d.l - 1; z++) {
            for (int x = 1; x < this.d.w - 1; x++) {
                if (GRASS.equals(at(x, 0, z)) && Blueprints.AIR.equals(at(x, 1, z)) && this.random.nextInt(9) == 0) {
                    this.d.set(x, 1, z, kinds[this.random.nextInt(kinds.length)]);
                }
            }
        }
    }
}
