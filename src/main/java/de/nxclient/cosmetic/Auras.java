package de.nxclient.cosmetic;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.nxclient.NxClient;
import net.minecraft.resources.Identifier;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;

/**
 * Auren aus kleinen Pixelfiguren mit echter Dicke, die sich um den Spieler bewegen.
 * Maße in Pixeln am Spieler, Höhen ab den Füßen, Zeit in Ticks.
 */
final class Auras {
    static final Identifier TEXTURE = NxClient.id("textures/auraparts.png");
    static final Identifier CIRCLE = NxClient.id("textures/auracircle.png");
    private static final int SIZE = 64;
    private static final int FULL_LIGHT = 0xF000F0;
    private static final float TURN = (float) (Math.PI * 2);

    // Felder im Bild, je 8 x 8 Pixel.
    private static final int ORB = 0;
    private static final int HEART = 2;
    private static final int FLAME = 3;
    private static final int SNOW = 5;
    private static final int PETAL = 6;
    private static final int DROP = 7;
    private static final int GEM = 8;
    private static final int GOLD_STAR = 9;
    private static final int STAR = 1;
    private static final int BAR = 10;
    private static final int BANDED_ORB = 11;

    private static final float[] BLINK = {0.35F, 0.65F, 0.9F, 1.1F, 1.1F, 0.9F, 0.65F, 0.35F};
    private static boolean[][] filled;

    private final PoseStack.Pose pose;
    private final VertexConsumer out;
    private final int light;

    private Auras(PoseStack.Pose pose, VertexConsumer out, int light) {
        this.pose = pose;
        this.out = out;
        this.light = light;
    }

    static void draw(PoseStack.Pose pose, VertexConsumer out, String id, float t, int light) {
        // Schwarz etwas heller, sonst erkennt man die Formen nicht.
        int rgb = id.endsWith("_black") ? 0x5C5866 : Look.rgb(id);
        int tint = 0xFF000000 | rgb;
        int pale = HatShapes.shade(rgb, 1.35F);
        String shape = Look.shape(id);
        boolean weather = switch (shape) {
            case "rain", "cloud", "snow", "petals" -> true;
            default -> false;
        };
        Auras a = new Auras(pose, out, weather ? light : FULL_LIGHT);
        switch (shape) {
            case "orbit" -> a.planets(t, tint, pale);
            case "helix" -> a.helix(t, tint, pale);
            case "rain" -> {
                a.cloud(t, 0xFFC9CCD0);
                a.rain(t, tint);
            }
            case "cloud" -> a.cloud(t, pale);
            case "sparks" -> a.stars(t, STAR, tint);
            case "crown" -> a.gems(t, tint);
            case "double" -> a.rings(t, tint, pale);
            case "hearts" -> a.hearts(t);
            case "flames" -> a.flames(t);
            case "snow" -> a.falling(t, SNOW, 0.75F);
            case "petals" -> a.falling(t, PETAL, 0.75F);
            case "sparkle" -> a.stars(t, GOLD_STAR, -1);
            default -> {
            }
        }
    }

    // ---------- Die einzelnen Auren ----------

    /** Drei Planeten auf einer schrägen Bahn, jeder zieht kleine Würfel hinter sich her. */
    private void planets(float t, int tint, int pale) {
        float[] size = {1.15F, 0.85F, 0.65F};
        for (int i = 0; i < 3; i++) {
            float a = t * 0.05F + i * TURN / 3;
            standing(i == 0 ? BANDED_ORB : ORB, a, 14, 15 + 6 * sin(a), size[i], t * 0.04F, 0, i == 1 ? pale : tint);
            for (int k = 1; k <= 5; k++) {
                float b = a - 0.25F - k * 0.21F;
                cube(cos(b) * 14, 15 + 6 * sin(b), sin(b) * 14, 1.15F - k * 0.15F, k % 2 == 0 ? pale : tint);
            }
        }
    }

    /** Zwei Bänder aus Würfeln, die sich nach oben drehen. */
    private void helix(float t, int tint, int pale) {
        for (int k = 0; k < 44; k++) {
            float h = (k / 2 * 1.6F + t * 0.22F) % 35.2F;
            float a = h * 0.21F + k % 2 * TURN / 2 + t * 0.02F;
            float r = 11.5F - h * 0.1F;
            cube(cos(a) * r, h + 0.6F, sin(a) * r, 0.3F + 0.75F * sin(h / 35.2F * TURN / 2), k % 2 == 0 ? tint : pale);
        }
    }

    /**
     * Runder Runenkreis am Boden: zwei Ringe, die sich gegeneinander drehen, ein sanfter Lichtschein am Rand
     * und kleine leuchtende Zeichen, die aufsteigen. Eigenes, fein aufgelöstes Bild mit weichen Kanten.
     */
    static void circle(PoseStack.Pose pose, VertexConsumer out, String id, float t) {
        int rgb = id.endsWith("_black") ? 0x5C5866 : Look.rgb(id);
        int tint = 0xFF000000 | HatShapes.shade(rgb, 1.15F);
        int pale = 0xFF000000 | HatShapes.shade(rgb, 1.4F);
        Auras a = new Auras(pose, out, FULL_LIGHT);
        a.flat(0, 0, t * 0.012F, 0.35F, tint);
        a.flat(512, 0, -t * 0.02F, 0.5F, pale);
        int steps = 48;
        for (int k = 0; k < steps; k++) {
            float b = k * TURN / steps;
            float c = (k + 1) * TURN / steps;
            float high = 5.5F + 1.2F * sin(t * 0.07F + k * TURN * 3 / steps);
            float next = 5.5F + 1.2F * sin(t * 0.07F + (k + 1) * TURN * 3 / steps);
            int glow = tint & 0xFFFFFF | 0x78000000;
            a.soft(cos(b) * 15, 0.3F, sin(b) * 15, 780, 767, glow);
            a.soft(cos(b) * 15, high, sin(b) * 15, 780, 516, glow);
            a.soft(cos(c) * 15, next, sin(c) * 15, 1010, 516, glow);
            a.soft(cos(c) * 15, 0.3F, sin(c) * 15, 1010, 767, glow);
        }
        for (int k = 0; k < 9; k++) {
            float h = (t * 0.13F + k * 5.3F) % 17;
            float b = k * TURN / 9 + sin(t * 0.03F + k) * 0.12F;
            float part = sin(h / 17 * TURN / 2);
            int cell = k % 3;
            float size = (cell == 0 ? 1.5F : 1.9F) * part;
            float x = cos(b) * 13;
            float z = sin(b) * 13;
            float ux = -sin(b) * size;
            float uz = cos(b) * size;
            int color = (cell == 0 ? pale : tint) & 0xFFFFFF | Math.round(255 * part) << 24;
            a.soft(x - ux, h + 1.5F + size, z - uz, cell * 256, 512, color);
            a.soft(x - ux, h + 1.5F - size, z - uz, cell * 256, 768, color);
            a.soft(x + ux, h + 1.5F - size, z + uz, cell * 256 + 256, 768, color);
            a.soft(x + ux, h + 1.5F + size, z + uz, cell * 256 + 256, 512, color);
        }
    }

    /** Liegende, gedrehte Fläche mit einem Feld von 512 x 512 aus dem Kreisbild. */
    private void flat(float tx, float ty, float angle, float h, int color) {
        for (int k = 0; k < 4; k++) {
            float cx = k < 2 ? -1 : 1;
            float cz = k == 0 || k == 3 ? -1 : 1;
            float x = (cx * cos(angle) - cz * sin(angle)) * 16.5F;
            float z = (cx * sin(angle) + cz * cos(angle)) * 16.5F;
            soft(x, h, z, tx + (cx + 1) * 256, ty + (cz + 1) * 256, color);
        }
    }

    private void soft(float x, float h, float z, float tu, float tv, int color) {
        CosmeticsLayer.vertex(this.pose, this.out, x / 16, (24 - h) / 16, z / 16, tu / 1024, tv / 1024, this.light, color,
                0, -1, 0);
    }

    private void cloud(float t, int color) {
        float y = 42 + sin(t * 0.06F) * 0.8F;
        int shade = HatShapes.shade(color & 0xFFFFFF, 0.86F);
        box(-8, y, -3.5F, 8, y + 3, 3.5F, shade);
        box(-6, y + 0.6F, -5, 5, y + 4.4F, 4.5F, color);
        box(-4.6F, y + 3, -3, 1.4F, y + 7, 3, color);
        box(0.6F, y + 3, -2.4F, 6, y + 5.6F, 2.4F, color);
        box(6, y + 0.8F, -2.4F, 9.4F, y + 3.6F, 2.2F, color);
        box(-9.2F, y + 1, -2, -6, y + 3.4F, 2.6F, color);
    }

    private void rain(float t, int tint) {
        for (int k = 0; k < 12; k++) {
            float h = 41 - (t * 0.9F + k * 9.7F) % 41;
            float a = k * TURN / 12;
            float r = 6 + k % 3 * 1.4F;
            standing(DROP, a, r, h, 0.6F, 0, 0, tint);
        }
    }

    /** Sterne, die an wechselnden Stellen kurz aufblitzen. */
    private void stars(float t, int cell, int tint) {
        for (int k = 0; k < 10; k++) {
            float phase = t / 30 + k * 0.37F;
            int round = (int) Math.floor(phase);
            float size = BLINK[(int) ((phase - round) * 8)];
            if (size > 0) {
                float a = k * TURN / 10 + round * 1.9F;
                standing(cell, a, 9.5F + (k + round) % 4, 4 + (k * 11 + round * 7) % 32, size, 0, 0, tint);
            }
        }
    }

    /** Edelsteine kreisen über dem Kopf und drehen sich dabei. */
    private void gems(float t, int tint) {
        for (int k = 0; k < 5; k++) {
            float a = t * 0.04F + k * TURN / 5;
            standing(GEM, a, 8.5F, 40 + sin(t * 0.1F + k * 1.26F) * 0.8F, 0.72F, t * 0.08F, 0, tint);
        }
    }

    /** Zwei Ringe aus Balken, die gegeneinander laufen. */
    private void rings(float t, int tint, int pale) {
        for (int k = 0; k < 10; k++) {
            float a = k * TURN / 10;
            standing(BAR, a + t * 0.035F, 12.5F, 8, 0.85F, 0, 0, k % 2 == 0 ? tint : pale);
            standing(BAR, a - t * 0.035F, 12.5F, 23, 0.85F, 0, 0, k % 2 == 0 ? pale : tint);
        }
    }

    private void hearts(float t) {
        for (int k = 0; k < 8; k++) {
            float h = (t * 0.2F + k * 14.25F) % 38;
            float a = k * TURN / 8 + sin(t * 0.05F + k) * 0.25F;
            // Unten klein, in der Mitte groß, oben wieder klein.
            standing(HEART, a, 11, h + 1, 0.3F + 0.55F * sin(h / 38 * TURN / 2),
                    sin(t * 0.06F + k * 2) * 0.7F, 0, -1);
        }
    }

    private void flames(float t) {
        for (int k = 0; k < 8; k++) {
            float h = (t * 0.3F + k * 6.1F) % 20;
            cube(cos(k * 2.4F) * 10, 4 + h, sin(k * 2.4F) * 10, 0.55F * (1 - h / 20), k % 2 == 0 ? 0xFFE28C3A : 0xFFF6D678);
        }
        for (int k = 0; k < 11; k++) {
            int frame = (int) (t / 4 + k) % 2;
            float size = k % 3 == 0 ? 1.15F : 0.8F;
            standing(FLAME + frame, k * TURN / 11, 11.5F, 4 * size, size, 0, 0, -1);
        }
    }

    private void falling(float t, int cell, float size) {
        for (int k = 0; k < 11; k++) {
            float h = 39 - (t * 0.16F + k * 11.3F) % 39;
            float a = k * TURN / 11 + sin(h * 0.16F + k) * 0.3F;
            standing(cell, a, 8.5F + k % 4 * 1.4F, h, k % 3 == 0 ? size : size * 0.72F, sin(h * 0.2F + k) * 0.9F,
                    t * 0.03F + k, -1);
        }
    }

    // ---------- Formen ----------

    /** Figur, die vom Spieler weg schaut. spin dreht um die Hochachse, roll in der Bildebene. */
    private void standing(int cell, float angle, float radius, float height, float px, float spin, float roll, int tint) {
        if (px < 0.05F) {
            return;
        }
        float s = angle + spin;
        float ux = -sin(s);
        float uz = cos(s);
        float c = cos(roll);
        float d = sin(roll);
        float[] u = {ux * c, -d, uz * c};
        float[] v = {-ux * d, -c, -uz * d};
        float x = cos(angle) * radius;
        float z = sin(angle) * radius;
        // Runde Figuren: mehrere Scheiben ineinander, die kleineren sind dicker.
        int layers = switch (cell) {
            case ORB, BANDED_ORB, GEM, HEART -> 3;
            case DROP, FLAME, FLAME + 1 -> 2;
            default -> 1;
        };
        int first = cell == ORB || cell == BANDED_ORB ? 4 : cell == HEART ? 2 : 1;
        sprite(cell % 8 * 8, cell / 8 * 8, 8, x, height, z, u, v, px, first, tint);
        if (layers > 1) {
            sprite(cell % 8 * 8, 16 + cell / 8 * 8, 8, x, height, z, u, v, px, first + 2, tint);
        }
        if (layers > 2) {
            int column = cell == ORB ? 32 : cell == HEART ? 40 : cell == GEM ? 48 : 56;
            sprite(column, 32, 8, x, height, z, u, v, px, first + (first == 4 ? 3 : 4), tint);
        }
    }

    /** Bild mit Dicke. u zeigt nach rechts, v nach unten im Bild, Höhe nach oben positiv. */
    private void sprite(int tx, int ty, int n, float x, float h, float z, float[] u, float[] v, float px, int thick,
                        int tint) {
        boolean[][] on = filled();
        float[] w = {u[1] * v[2] - u[2] * v[1], u[2] * v[0] - u[0] * v[2], u[0] * v[1] - u[1] * v[0]};
        float half = n / 2.0F;
        for (int f = -1; f <= 1; f += 2) {
            corner(x, h, z, u, v, w, -half, -half, f * thick / 2.0F, px, tx, ty, tint, w, f);
            corner(x, h, z, u, v, w, -half, half, f * thick / 2.0F, px, tx, ty + n, tint, w, f);
            corner(x, h, z, u, v, w, half, half, f * thick / 2.0F, px, tx + n, ty + n, tint, w, f);
            corner(x, h, z, u, v, w, half, -half, f * thick / 2.0F, px, tx + n, ty, tint, w, f);
        }
        int dark = HatShapes.shade(tint & 0xFFFFFF, 0.78F);
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                if (!on[tx + i][ty + j]) {
                    continue;
                }
                float a = i - half;
                float b = j - half;
                float tu = tx + i + 0.5F;
                float tv = ty + j + 0.5F;
                if (i == 0 || !on[tx + i - 1][ty + j]) {
                    side(x, h, z, u, v, w, a, b, a, b + 1, px, thick, tu, tv, dark, u, -1);
                }
                if (i == n - 1 || !on[tx + i + 1][ty + j]) {
                    side(x, h, z, u, v, w, a + 1, b, a + 1, b + 1, px, thick, tu, tv, dark, u, 1);
                }
                if (j == 0 || !on[tx + i][ty + j - 1]) {
                    side(x, h, z, u, v, w, a, b, a + 1, b, px, thick, tu, tv, dark, v, -1);
                }
                if (j == n - 1 || !on[tx + i][ty + j + 1]) {
                    side(x, h, z, u, v, w, a, b + 1, a + 1, b + 1, px, thick, tu, tv, dark, v, 1);
                }
            }
        }
    }

    private void side(float x, float h, float z, float[] u, float[] v, float[] w, float a0, float b0, float a1, float b1,
                      float px, int thick, float tu, float tv, int color, float[] normal, int sign) {
        float half = thick / 2.0F;
        corner(x, h, z, u, v, w, a0, b0, -half, px, tu, tv, color, normal, sign);
        corner(x, h, z, u, v, w, a0, b0, half, px, tu, tv, color, normal, sign);
        corner(x, h, z, u, v, w, a1, b1, half, px, tu, tv, color, normal, sign);
        corner(x, h, z, u, v, w, a1, b1, -half, px, tu, tv, color, normal, sign);
    }

    private void corner(float x, float h, float z, float[] u, float[] v, float[] w, float a, float b, float c, float px,
                        float tu, float tv, int color, float[] normal, int sign) {
        point(x + (u[0] * a + v[0] * b + w[0] * c) * px, h + (u[1] * a + v[1] * b + w[1] * c) * px,
                z + (u[2] * a + v[2] * b + w[2] * c) * px, tu, tv, color, normal[0] * sign, normal[1] * sign, normal[2] * sign);
    }

    private void cube(float x, float h, float z, float r, int color) {
        if (r > 0.08F) {
            box(x - r, h - r, z - r, x + r, h + r, z + r, color);
        }
    }

    private void box(float x0, float y0, float z0, float x1, float y1, float z1, int color) {
        face(color, 0, 0, -1, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0);
        face(color, 0, 0, 1, x0, y0, z1, x0, y1, z1, x1, y1, z1, x1, y0, z1);
        face(color, -1, 0, 0, x0, y0, z0, x0, y1, z0, x0, y1, z1, x0, y0, z1);
        face(color, 1, 0, 0, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1);
        face(color, 0, -1, 0, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
        face(color, 0, 1, 0, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1);
    }

    /** Einfarbige Fläche, benutzt das weiße Feld im Bild. */
    private void face(int color, float nx, float ny, float nz, float... p) {
        for (int i = 0; i < 12; i += 3) {
            point(p[i], p[i + 1], p[i + 2], 60, 12, color, nx, ny, nz);
        }
    }

    /** Im Modell zeigt y nach unten und die Füße sind bei 24 Pixeln. */
    private void point(float x, float h, float z, float tu, float tv, int color, float nx, float ny, float nz) {
        CosmeticsLayer.vertex(this.pose, this.out, x / 16, (24 - h) / 16, z / 16, tu / SIZE, tv / SIZE, this.light, color,
                nx, -ny, nz);
    }

    private static boolean[][] filled() {
        if (filled == null) {
            boolean[][] on = new boolean[SIZE][SIZE];
            try (InputStream in = Auras.class.getResourceAsStream("/assets/nxclient/textures/auraparts.png")) {
                BufferedImage image = ImageIO.read(in);
                for (int x = 0; x < SIZE; x++) {
                    for (int y = 0; y < SIZE; y++) {
                        on[x][y] = image.getRGB(x, y) >>> 24 > 127;
                    }
                }
            } catch (IOException | RuntimeException e) {
                NxClient.LOGGER.warn("Aurenbild fehlt", e);
            }
            filled = on;
        }
        return filled;
    }

    private static float sin(float a) {
        return (float) Math.sin(a);
    }

    private static float cos(float a) {
        return (float) Math.cos(a);
    }
}
