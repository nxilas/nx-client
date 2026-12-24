package de.nxclient.cosmetic;

import de.nxclient.NxClient;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Hüte aus Quadern, die auch schräg stehen dürfen, gelesen aus hats.txt.
 * Eine Zeile ist "Farbe Stoff Breite Höhe Tiefe" und danach acht Ecken mit je x y z.
 * Farbe ist "#rrggbb" oder "c*1.15" für die gewählte Farbe, heller oder dunkler.
 */
public final class HatShapes {
    /** Ecke i liegt rechts bei Bit 1, unten bei Bit 2 und hinten bei Bit 4. */
    public record Box(int fixed, float factor, int cloth, float w, float h, float d, float[] corners) {
        public int color(int rgb) {
            return this.fixed != 0 ? this.fixed : shade(rgb, this.factor);
        }
    }

    /** Reihenfolge der Stoffe in cloth.png, je 16 Pixel breit. */
    private static final List<String> CLOTHS = List.of("felt", "metal", "fur", "knit");
    private static final Map<String, List<Box>> SHAPES = read();

    private HatShapes() {
    }

    public static List<Box> of(String shape) {
        return SHAPES.getOrDefault(shape, List.of());
    }

    private static Map<String, List<Box>> read() {
        Map<String, List<Box>> out = new HashMap<>();
        try (InputStream in = HatShapes.class.getResourceAsStream("/assets/nxclient/hats.txt")) {
            List<Box> current = new ArrayList<>();
            for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\\R")) {
                String[] p = line.trim().split(" ");
                if (p.length == 1) {
                    current = new ArrayList<>();
                    out.put(p[0], current);
                    continue;
                }
                float[] v = new float[27];
                for (int i = 0; i < v.length; i++) {
                    v[i] = Float.parseFloat(p[i + 2]);
                }
                float[] corners = new float[24];
                System.arraycopy(v, 3, corners, 0, 24);
                int fixed = p[0].startsWith("#") ? 0xFF000000 | Integer.parseInt(p[0].substring(1), 16) : 0;
                float factor = p[0].startsWith("c*") ? Float.parseFloat(p[0].substring(2)) : 1.0F;
                current.add(new Box(fixed, factor, Math.max(0, CLOTHS.indexOf(p[1])), v[0], v[1], v[2], corners));
            }
        } catch (IOException | RuntimeException e) {
            NxClient.LOGGER.warn("Hutliste fehlt", e);
        }
        return out;
    }

    /** Unter 1 dunkler, über 1 heller. */
    public static int shade(int rgb, float f) {
        int out = 0xFF;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int c = rgb >> shift & 255;
            float v = f <= 1 ? c * f : c + (255 - c) * (f - 1) * 1.6F;
            out = out << 8 | Math.clamp((int) v, 0, 255);
        }
        return out;
    }
}
