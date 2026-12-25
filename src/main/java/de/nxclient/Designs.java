package de.nxclient;

import com.mojang.blaze3d.platform.NativeImage;

import java.util.function.IntPredicate;

/** Fertige Designs für Gegenstände. Jedes Design ist eine Rechnung pro Pixel, die sich nahtlos wiederholt. */
public final class Designs {
    private static final String[][] NAMES = {
            {"Galaxie", "Galaxy"}, {"Lava", "Lava"}, {"Eis", "Ice"}, {"Regenbogen", "Rainbow"}, {"Neon", "Neon"},
            {"Gold", "Gold"}, {"Kirschblüte", "Cherry blossom"}, {"Gift", "Poison"}, {"Blitz", "Lightning"}, {"Nx", "Nx"}
    };
    public static final int COUNT = NAMES.length;
    /** So viele Bilder hat eine Bewegung, jedes bleibt zwei Zwanzigstelsekunden stehen. */
    public static final int FRAMES = 24;
    public static final String META = "{\"animation\":{\"frametime\":2,\"interpolate\":true}}";

    private Designs() {
    }

    public static String name(int design) {
        return Lang.t(NAMES[design][0], NAMES[design][1]);
    }

    /** Malt das Bild um. Bei mehreren Bildern liegen sie untereinander, so wie Minecraft es braucht. */
    static NativeImage paint(NativeImage source, int design, int frames, IntPredicate keep) {
        int w = source.getWidth();
        int h = source.getHeight();
        float min = 1;
        float max = 0;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int argb = source.getPixel(x, y);
                if (argb >>> 24 != 0 && (keep == null || !keep.test(argb))) {
                    min = Math.min(min, light(argb));
                    max = Math.max(max, light(argb));
                }
            }
        }
        NativeImage out = new NativeImage(w, h * frames, false);
        for (int f = 0; f < frames; f++) {
            float phase = f / (float) frames;
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int argb = source.getPixel(x, y);
                    if (argb >>> 24 != 0 && (keep == null || !keep.test(argb))) {
                        float part = max - min < 0.02F ? 0.6F : (light(argb) - min) / (max - min);
                        boolean edge = edge(source, x, y, w, h);
                        argb = argb & 0xFF000000 | color(design, part, x, y, phase, edge) & 0xFFFFFF;
                    }
                    out.setPixel(x, y + f * h, argb);
                }
            }
        }
        source.close();
        return out;
    }

    private static float light(int argb) {
        return ((argb >> 16 & 0xFF) * 0.3F + (argb >> 8 & 0xFF) * 0.59F + (argb & 0xFF) * 0.11F) / 255;
    }

    /** Pixel am Rand der Form, also neben einem durchsichtigen Pixel. */
    private static boolean edge(NativeImage image, int x, int y, int w, int h) {
        return x > 0 && image.getPixel(x - 1, y) >>> 24 == 0 || x < w - 1 && image.getPixel(x + 1, y) >>> 24 == 0
                || y > 0 && image.getPixel(x, y - 1) >>> 24 == 0 || y < h - 1 && image.getPixel(x, y + 1) >>> 24 == 0;
    }

    private static int color(int design, float part, int x, int y, float phase, boolean edge) {
        float turn = phase * (float) (Math.PI * 2);
        float shine = shine(x, y, phase);
        return switch (design) {
            case 0 -> {
                float cloud = noise(x * 0.22F + 1.2F * cos(turn), y * 0.22F + 1.2F * sin(turn), 11);
                float veil = noise(x * 0.3F - sin(turn), y * 0.3F + cos(turn), 23);
                int c = mix(0x0D0828, 0x4A1FA8, clamp(cloud * 1.5F - 0.2F));
                c = mix(c, 0x1E6BD6, clamp(veil * 2 - 1.05F));
                c = mix(c, 0xE05CFF, clamp(cloud * veil * 3.4F - 1.15F));
                c = scale(c, 0.45F + 1.45F * part);
                float star = hash(x, y, 31);
                if (star > 0.90F) {
                    float glow = 0.5F + 0.5F * sin(turn + star * 700);
                    c = mix(c, 0xFFFFFF, 0.25F + 0.75F * glow);
                }
                yield c;
            }
            case 1 -> {
                float n = noise(x * 0.33F + 0.8F * cos(turn), y * 0.33F + 0.8F * sin(turn), 7);
                float crack = clamp(1 - Math.abs(n - 0.5F) * 9);
                float heat = 0.75F + 0.25F * sin(turn + n * 9);
                int rock = scale(0x3A2622, 0.45F + 0.85F * part);
                yield crack <= 0 ? rock : mix(rock, mix(0xD9330A, 0xFFE27A, clamp(crack * 1.5F - 0.5F)), clamp(crack * 1.8F) * heat);
            }
            case 2 -> {
                int c = mix(0x3E8FD0, 0xE9FBFF, clamp(part * 0.95F + 0.1F * noise(x * 0.5F, y * 0.5F, 3)));
                yield mix(c, 0xFFFFFF, shine * 0.85F);
            }
            case 3 -> scale(hue((x + y) / 26.0F - phase), 0.5F + 0.62F * part);
            case 4 -> {
                int glow = mix(0x19F0FF, 0xFF2BD6, 0.5F + 0.5F * sin((x + y) * 0.32F - turn));
                yield edge || part > 0.86F ? mix(glow, 0xFFFFFF, edge ? 0.12F : 0.3F) : mix(0x120C22, glow, 0.08F + 0.22F * part);
            }
            case 5 -> {
                int c = part < 0.5F ? mix(0x6B3D05, 0xE8A21C, part * 2) : mix(0xE8A21C, 0xFFF0A0, part * 2 - 1);
                yield mix(c, 0xFFFFFF, shine * 0.9F);
            }
            case 6 -> {
                int c = mix(0xB4497E, 0xFFDCEA, clamp(part * 0.9F + 0.12F));
                // Blütenblätter treiben schräg nach unten.
                int px = Math.floorMod(x + Math.round(phase * 8), 8);
                int py = Math.floorMod(y - Math.round(phase * 16), 16);
                boolean petal = px + py * 8 == 10 || px + py * 8 == 11 || px + py * 8 == 18 || px + py * 8 == 69 || px + py * 8 == 77 || px + py * 8 == 78;
                yield petal ? 0xFFFFFF : c;
            }
            case 7 -> {
                int c = mix(0x0B2A12, 0x4FE03A, clamp(part * 0.9F + 0.25F * noise(x * 0.4F, y * 0.4F + sin(turn), 5) - 0.05F));
                int column = Math.floorDiv(x, 3);
                float up = Math.floorMod(Math.round(y + phase * 16 + hash(column, 0, 9) * 16), 16);
                yield up < 2 && Math.floorMod(x, 3) != 2 && hash(column, 1, 9) > 0.35F ? mix(c, 0xE6FF7A, up < 1 ? 0.9F : 0.55F) : c;
            }
            case 9 -> {
                // Lila Glas mit wandernden Wellen.
                float wave = 0.5F + 0.5F * sin((x - y) * 0.45F + turn + 2 * noise(x * 0.3F, y * 0.3F, 41));
                int c = mix(0x1C0B3D, 0xB57BFF, clamp(part * 0.85F + 0.3F * wave - 0.08F));
                yield mix(c, 0xFFFFFF, shine * 0.8F);
            }
            default -> {
                int c = mix(0x0A1038, 0x2F55D8, clamp(part * 0.95F));
                int strike = (int) (phase * 4);
                float path = 7.5F + 6 * (noise(y * 0.35F, strike * 5.7F, 13) - 0.5F) * 2 + 3 * (noise(y * 0.9F, strike * 3.1F, 17) - 0.5F);
                float away = Math.abs(Math.floorMod(x, 16) - path);
                float flash = 1 - (phase * 4 - strike);
                yield mix(c, 0xE8F8FF, clamp(1.45F - away * 0.75F) * (0.35F + 0.65F * flash));
            }
        };
    }

    /** Heller Streifen, der einmal pro Runde schräg über das Item läuft. */
    private static float shine(int x, int y, float phase) {
        float at = Math.floorMod(Math.round((x + y) * 10 - phase * 480), 480) / 10.0F;
        return clamp(1 - Math.abs(at - 4) / 2.6F);
    }

    // ---------- Rechnen ----------

    private static float sin(float a) {
        return (float) Math.sin(a);
    }

    private static float cos(float a) {
        return (float) Math.cos(a);
    }

    private static float clamp(float v) {
        return Math.clamp(v, 0.0F, 1.0F);
    }

    private static float hash(int x, int y, int seed) {
        int n = x * 374761393 + y * 668265263 + seed * 1442695040;
        n = (n ^ n >>> 13) * 1274126177;
        return ((n ^ n >>> 16) & 0xFFFF) / 65535.0F;
    }

    private static float noise(float x, float y, int seed) {
        int ix = (int) Math.floor(x);
        int iy = (int) Math.floor(y);
        float fx = x - ix;
        float fy = y - iy;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        float top = hash(ix, iy, seed) * (1 - fx) + hash(ix + 1, iy, seed) * fx;
        float low = hash(ix, iy + 1, seed) * (1 - fx) + hash(ix + 1, iy + 1, seed) * fx;
        return top * (1 - fy) + low * fy;
    }

    private static int mix(int a, int b, float part) {
        int out = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            float from = a >> shift & 255;
            out |= Math.round(from + ((b >> shift & 255) - from) * part) << shift;
        }
        return out;
    }

    private static int scale(int rgb, float strength) {
        int out = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            out |= Math.min(255, Math.round((rgb >> shift & 255) * strength)) << shift;
        }
        return out;
    }

    private static int hue(float h) {
        return mix(0xFFFFFF, 0xFF0000 & channel(h, 0) << 16 | 0xFF00 & channel(h, -1 / 3.0F) << 8 | channel(h, -2 / 3.0F) & 255, 0.82F);
    }

    private static int channel(float h, float offset) {
        float p = Math.abs((h + offset - (float) Math.floor(h + offset)) * 6 - 3) - 1;
        return Math.round(clamp(p) * 255);
    }
}
