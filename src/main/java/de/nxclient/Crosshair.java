package de.nxclient;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.LivingEntity;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Fertige und selbst gemalte Fadenkreuze, gespeichert in config/nxcrosshair.json. */
public final class Crosshair {
    public static final int SIZE = 15;
    public static final int MAX_OWN = 12;
    public static final int[] COLORS = {
            0xFFFFFF, 0x9A4DFF, 0xFF4B4B, 0xFF9A2E, 0xFFE14D, 0x4BE05A, 0x3FD8F0, 0x4B7DFF, 0xFF6FC4, 0x202020
    };
    public static final float[] SCALES = {0.5F, 0.75F, 1.0F, 1.5F, 2.0F};

    private static final int MID = SIZE / 2;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("nxcrosshair.json");

    /** Jedes Bild ist ein Feld mit SIZE x SIZE Pixeln, Zeile für Zeile. */
    public static final List<boolean[]> PRESETS = new ArrayList<>();
    public static final List<boolean[]> OWN = new ArrayList<>();

    public static int selected = 3;
    public static int color = 0xFFFFFF;
    public static int scale = 2;
    public static boolean outline = true;
    /** Andere Farbe, wenn ein Gegner in Reichweite ist. */
    public static boolean target;

    private interface Shape {
        boolean on(int dx, int dy);
    }

    static {
        add((x, y) -> x == 0 && y == 0);
        add((x, y) -> Math.abs(x) + Math.abs(y) <= 1);
        add((x, y) -> x == 0 && Math.abs(y) <= 2 || y == 0 && Math.abs(x) <= 2);
        add((x, y) -> x == 0 && Math.abs(y) <= 4 || y == 0 && Math.abs(x) <= 4);
        add((x, y) -> x == 0 && Math.abs(y) <= 7 || y == 0 && Math.abs(x) <= 7);
        add((x, y) -> arms(x, y, 2, 4));
        add((x, y) -> arms(x, y, 2, 4) || x == 0 && y == 0);
        add((x, y) -> arms(x, y, 4, 7));
        add((x, y) -> y >= 0 && arms(x, y, 2, 5));
        add((x, y) -> Math.abs(x) == Math.abs(y) && Math.abs(x) <= 3);
        add((x, y) -> Math.abs(x) == Math.abs(y) && Math.abs(x) >= 2 && Math.abs(x) <= 5);
        add((x, y) -> ring(x, y, 3));
        add((x, y) -> ring(x, y, 4) || x == 0 && y == 0);
        add((x, y) -> ring(x, y, 6));
        add((x, y) -> ring(x, y, 5) && x != 0 && y != 0 || arms(x, y, 4, 6));
        add((x, y) -> Math.max(Math.abs(x), Math.abs(y)) == 4);
        add((x, y) -> Math.max(Math.abs(x), Math.abs(y)) == 5 && Math.min(Math.abs(x), Math.abs(y)) >= 3 || x == 0 && y == 0);
        add((x, y) -> Math.abs(x) + Math.abs(y) == 5 || x == 0 && y == 0);
        add((x, y) -> y >= 0 && y <= 4 && Math.abs(x) == y);
        add((x, y) -> y >= 0 && y <= 4 && Math.abs(x) <= y && (Math.abs(x) == y || y == 4));
        draw(4, 4, ".##.##.", "#######", "#######", ".#####.", "..###..", "...#...");
        // Mace: Kopf oben, Griff nach unten.
        draw(4, 2, ".#####.", "#######", "#.###.#", "#######", ".#####.", "...#...", "...#...", "...#...", "...#...", "..###..");
        // End-Kristall
        draw(3, 3, "....#....", "..#...#..", ".#..#..#.", "...###...", "#.##.##.#", "...###...", ".#..#..#.", "..#...#..", "....#....");
        add((x, y) -> Math.abs(x) >= 4 && Math.abs(x) <= 5 && Math.abs(y) <= 4 && (Math.abs(x) == 5 || Math.abs(y) == 4) || x == 0 && y == 0);
    }

    private Crosshair() {
    }

    private static boolean arms(int x, int y, int from, int to) {
        int far = Math.max(Math.abs(x), Math.abs(y));
        return (x == 0 || y == 0) && far >= from && far <= to;
    }

    private static boolean ring(int x, int y, int radius) {
        return Math.round(Math.sqrt(x * x + y * y)) == radius;
    }

    private static void add(Shape shape) {
        boolean[] pixels = new boolean[SIZE * SIZE];
        for (int i = 0; i < pixels.length; i++) {
            pixels[i] = shape.on(i % SIZE - MID, i / SIZE - MID);
        }
        PRESETS.add(pixels);
    }

    private static void draw(int left, int top, String... rows) {
        boolean[] pixels = new boolean[SIZE * SIZE];
        for (int y = 0; y < rows.length; y++) {
            for (int x = 0; x < rows[y].length(); x++) {
                pixels[(top + y) * SIZE + left + x] = rows[y].charAt(x) == '#';
            }
        }
        PRESETS.add(pixels);
    }

    public static int count() {
        return PRESETS.size() + OWN.size();
    }

    public static boolean[] get(int index) {
        return index < PRESETS.size() ? PRESETS.get(index) : OWN.get(index - PRESETS.size());
    }

    public static boolean[] current() {
        selected = Math.clamp(selected, 0, count() - 1);
        return get(selected);
    }

    public static boolean currentIsOwn() {
        return selected >= PRESETS.size();
    }

    /** Legt ein eigenes an, als Kopie vom gewählten oder leer. Gibt false zurück, wenn kein Platz mehr ist. */
    public static boolean create(boolean copy) {
        if (OWN.size() >= MAX_OWN) {
            return false;
        }
        OWN.add(copy ? current().clone() : new boolean[SIZE * SIZE]);
        selected = count() - 1;
        return true;
    }

    public static void deleteCurrent() {
        if (currentIsOwn()) {
            OWN.remove(selected - PRESETS.size());
            selected = Math.clamp(selected - 1, 0, count() - 1);
        }
    }

    /** Zeichnet das Fadenkreuz im Spiel. Gibt false zurück, wenn das normale erscheinen soll. */
    public static boolean renderInGame(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (!Module.CROSSHAIR.enabled || mc.player == null || mc.player.isSpectator()) {
            return false;
        }
        if (!mc.options.getCameraType().isFirstPerson()) {
            return true;
        }
        boolean enemy = target && mc.crosshairPickEntity instanceof LivingEntity living && !living.isInvisible();
        float cx = g.guiWidth() / 2.0F;
        float cy = g.guiHeight() / 2.0F;
        draw(g, current(), cx, cy, SCALES[scale], enemy ? 0xFFFF3B3B : 0xFF000000 | color, outline);
        // Kleiner Balken, solange der Schlag noch nicht voll aufgeladen ist.
        float charge = mc.player.getAttackStrengthScale(0.0F);
        if (charge < 1.0F) {
            int x = Math.round(cx) - 8;
            int y = Math.round(cy) + 11;
            g.fill(x, y, x + 16, y + 2, 0x80000000);
            g.fill(x, y, x + (int) (16 * charge), y + 2, 0xFF000000 | color);
        }
        return true;
    }

    /** Zeichnet ein Bild mit der Mitte bei cx/cy. */
    public static void draw(GuiGraphics g, boolean[] pixels, float cx, float cy, float size, int argb, boolean border) {
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().scale(size, size);
        g.pose().translate(-SIZE / 2.0F, -SIZE / 2.0F);
        for (int pass = border ? 0 : 1; pass < 2; pass++) {
            for (int i = 0; i < pixels.length; i++) {
                if (pixels[i]) {
                    int x = i % SIZE;
                    int y = i / SIZE;
                    if (pass == 0) {
                        g.fill(x - 1, y - 1, x + 2, y + 2, 0xFF101010);
                    } else {
                        g.fill(x, y, x + 1, y + 1, argb);
                    }
                }
            }
        }
        g.pose().popMatrix();
    }

    // ---------- Speichern ----------

    public static void load() {
        if (!Files.exists(FILE)) {
            return;
        }
        try {
            JsonObject root = GSON.fromJson(Files.readString(FILE), JsonObject.class);
            OWN.clear();
            for (JsonElement element : root.getAsJsonArray("own")) {
                String text = element.getAsString();
                if (text.length() == SIZE * SIZE && OWN.size() < MAX_OWN) {
                    boolean[] pixels = new boolean[SIZE * SIZE];
                    for (int i = 0; i < pixels.length; i++) {
                        pixels[i] = text.charAt(i) == '#';
                    }
                    OWN.add(pixels);
                }
            }
            selected = Math.clamp(root.get("selected").getAsInt(), 0, count() - 1);
            color = root.get("color").getAsInt() & 0xFFFFFF;
            scale = Math.clamp(root.get("scale").getAsInt(), 0, SCALES.length - 1);
            outline = root.get("outline").getAsBoolean();
            target = root.get("target").getAsBoolean();
        } catch (Exception e) {
            NxClient.LOGGER.warn("Fadenkreuze konnten nicht geladen werden", e);
        }
    }

    public static void save() {
        JsonObject root = new JsonObject();
        root.addProperty("selected", selected);
        root.addProperty("color", color);
        root.addProperty("scale", scale);
        root.addProperty("outline", outline);
        root.addProperty("target", target);
        JsonArray own = new JsonArray();
        for (boolean[] pixels : OWN) {
            StringBuilder text = new StringBuilder();
            for (boolean on : pixels) {
                text.append(on ? '#' : '.');
            }
            own.add(text.toString());
        }
        root.add("own", own);
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(root));
        } catch (Exception e) {
            NxClient.LOGGER.warn("Fadenkreuze konnten nicht gespeichert werden", e);
        }
    }
}
