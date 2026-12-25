package de.nxclient.cosmetic;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

/** Was ein Spieler trägt. Leerer Text heißt: nichts. */
public record Look(String cape, String wings, String hat, String aura) {
    public static final String CUSTOM = "custom";
    public static final Look NONE = new Look("", "", "", "");

    /** Farben für Flügel, Hüte und Auren. */
    public static final List<String> COLORS = List.of(
            "violet", "red", "blue", "cyan", "green", "gold", "pink", "white", "black", "orange");
    private static final int[] RGB = {
            0x8E62BD, 0xBD4240, 0x4A7AB5, 0x58B0B8, 0x5B964F, 0xE0B24A, 0xDE8BAB, 0xF0ECE0, 0x35323D, 0xD97B3A
    };

    public static final List<String> WING_SHAPES = List.of(
            "butterfly", "fairy", "dragon", "angel", "crystal", "leaf", "phoenix", "tech");
    public static final List<String> HAT_SHAPES = List.of(
            "crown", "tophat", "halo", "horns", "catears", "bunny", "party", "wizard", "cap", "santa");
    public static final List<String> AURA_SHAPES = List.of(
            "orbit", "helix", "feet", "rain", "cloud", "sparks", "crown", "double");
    /** Auren mit festen Partikeln, ohne Farbauswahl. */
    public static final List<String> CLASSIC_AURAS = List.of("hearts", "flames", "snow", "petals", "sparkle");

    public static final List<String> CAPES = CapeAtlas.ids();
    public static final List<String> WINGS = combine(WING_SHAPES, 0, 5);
    public static final List<String> HATS = combine(HAT_SHAPES, 5, 4);
    public static final List<String> AURAS = auras();

    private static List<String> combine(List<String> shapes, int offset, int perShape) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < shapes.size(); i++) {
            for (int j = 0; j < perShape; j++) {
                out.add(shapes.get(i) + "_" + COLORS.get((i * 3 + offset + j) % COLORS.size()));
            }
        }
        return List.copyOf(out);
    }

    private static List<String> auras() {
        List<String> out = new ArrayList<>(CLASSIC_AURAS);
        out.addAll(combine(AURA_SHAPES, 0, 5));
        return List.copyOf(out);
    }

    /** Alle Formen eines Bereichs (1 Flügel, 2 Hüte, sonst Auren). */
    public static List<String> shapesFor(int tab) {
        if (tab == 1) {
            return WING_SHAPES;
        }
        if (tab == 2) {
            return HAT_SHAPES;
        }
        List<String> out = new ArrayList<>(CLASSIC_AURAS);
        out.addAll(AURA_SHAPES);
        return List.copyOf(out);
    }

    /** Alle fertigen Farb-Ausführungen einer Form, z. B. dragon_red, dragon_blue ... */
    public static List<String> variants(int tab, String shape) {
        List<String> full = tab == 1 ? WINGS : tab == 2 ? HATS : AURAS;
        List<String> out = new ArrayList<>();
        for (String id : full) {
            if (shape(id).equals(shape)) {
                out.add(id);
            }
        }
        if (out.isEmpty()) {
            out.add(shape);
        }
        return out;
    }

    public static int colorRgb(int index) {
        return RGB[index];
    }

    /** "dragon_red" -> "dragon" */
    public static String shape(String id) {
        int cut = id.indexOf('_');
        return cut < 0 ? id : id.substring(0, cut);
    }

    /** "dragon_red" -> Farbe als 0xRRGGBB, ohne Farbe weiß. */
    public static int rgb(String id) {
        int index = COLORS.indexOf(id.substring(id.indexOf('_') + 1));
        return index < 0 ? 0xFFFFFF : RGB[index];
    }

    /** Unbekannte Werte werden ignoriert, damit fremde Dateien nichts kaputt machen. */
    public static Look read(JsonObject json) {
        String cape = text(json, "cape");
        return new Look(
                CAPES.contains(cape) || CUSTOM.equals(cape) ? cape : "",
                known(text(json, "wings"), WINGS),
                known(text(json, "hat"), HATS),
                known(text(json, "aura"), AURAS));
    }

    public JsonObject write() {
        JsonObject json = new JsonObject();
        json.addProperty("cape", cape);
        json.addProperty("wings", wings);
        json.addProperty("hat", hat);
        json.addProperty("aura", aura);
        return json;
    }

    private static String known(String value, List<String> allowed) {
        return allowed.contains(value) ? value : "";
    }

    private static String text(JsonObject json, String key) {
        JsonElement value = json.get(key);
        return value != null && value.isJsonPrimitive() ? value.getAsString() : "";
    }
}
