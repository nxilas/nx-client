package de.nxclient;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;

import java.util.HashMap;
import java.util.Map;

/** Farben und kleine Zeichenhilfen. Farben sind 0xAARRGGBB. */
public final class Ui {
    public static int ACCENT = 0xFF9A4DFF;
    public static int ACCENT_DARK = 0xFF4C1F8F;
    public static final int ACCENT_DEFAULT = 0xFF9A4DFF;

    public static int accent() {
        return ACCENT;
    }

    public static final int BG_TOP = 0xFF120A1F;
    public static final int BG_BOTTOM = 0xFF050308;
    public static final int PANEL = 0xF2110D18;
    public static final int ROW = 0xFF1C1726;
    public static final int ROW_HOVER = 0xFF2A2138;
    public static final int OFF = 0xFF464050;
    public static final int TEXT = 0xFFF3F0F7;
    public static final int MUTED = 0xFFA8A0B5;
    public static final int HUD_BG = 0x90000000;
    /** Rand um Fenster, Zeilen und Kacheln. */
    public static final int LINE = 0xFF332B42;
    /** Ein weißer Kreis pro Radius in echten Bildpunkten. */
    private static final Map<Integer, Identifier> CIRCLES = new HashMap<>();

    private Ui() {
    }

    /** Setzt die Farbe aus dem Nx Launcher, der dunkle Ton ist halb so hell. */
    public static void setAccent(int rgb) {
        ACCENT = 0xFF000000 | rgb;
        ACCENT_DARK = 0xFF000000 | rgb >> 1 & 0x7F7F7F;
    }

    public static Font font() {
        return Minecraft.getInstance().font;
    }

    public static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    public static void centered(GuiGraphics g, String text, int cx, int y, int color) {
        g.drawString(font(), text, cx - font().width(text) / 2, y, color, true);
    }

    /** Weicher Kreis mit genau diesem Radius. Daraus entstehen alle runden Ecken. */
    private static Identifier circle(int radius) {
        return CIRCLES.computeIfAbsent(radius, r -> {
            NativeImage image = new NativeImage(r * 2, r * 2, false);
            for (int y = 0; y < r * 2; y++) {
                for (int x = 0; x < r * 2; x++) {
                    double distance = Math.hypot(x + 0.5 - r, y + 0.5 - r);
                    int alpha = (int) (255 * Math.clamp(r - distance + 0.5, 0.0, 1.0));
                    image.setPixel(x, y, alpha << 24 | 0xFFFFFF);
                }
            }
            Identifier id = NxClient.id("kreis/" + r);
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "Nx Kreis " + r, image));
            return id;
        });
    }

    /** Fläche mit runden Ecken, gerechnet in echten Bildpunkten, damit die Ecken glatt sind. */
    public static void round(GuiGraphics g, float x, float y, float w, float h, float radius, int color) {
        if ((color >>> 24) == 0 || w <= 0 || h <= 0) {
            return;
        }
        float scale = Minecraft.getInstance().getWindow().getGuiScale();
        int x0 = Math.round(x * scale);
        int y0 = Math.round(y * scale);
        int x1 = Math.round((x + w) * scale);
        int y1 = Math.round((y + h) * scale);
        int r = Math.min(Math.round(radius * scale), Math.min(x1 - x0, y1 - y0) / 2);
        g.pose().pushMatrix();
        g.pose().scale(1 / scale, 1 / scale);
        if (r < 1) {
            g.fill(x0, y0, x1, y1, color);
        } else {
            Identifier corner = circle(r);
            int s = r * 2;
            g.blit(RenderPipelines.GUI_TEXTURED, corner, x0, y0, 0, 0, r, r, r, r, s, s, color);
            g.blit(RenderPipelines.GUI_TEXTURED, corner, x1 - r, y0, r, 0, r, r, r, r, s, s, color);
            g.blit(RenderPipelines.GUI_TEXTURED, corner, x0, y1 - r, 0, r, r, r, r, r, s, s, color);
            g.blit(RenderPipelines.GUI_TEXTURED, corner, x1 - r, y1 - r, r, r, r, r, r, r, s, s, color);
            if (x1 - x0 > s) {
                g.fill(x0 + r, y0, x1 - r, y0 + r, color);
                g.fill(x0 + r, y1 - r, x1 - r, y1, color);
            }
            if (y1 - y0 > s) {
                g.fill(x0, y0 + r, x1, y1 - r, color);
            }
        }
        g.pose().popMatrix();
    }

    /** Runde Fläche mit dünnem Rand. */
    public static void card(GuiGraphics g, float x, float y, float w, float h, float radius, int border, int fill) {
        float line = Math.max(1, Math.round(Minecraft.getInstance().getWindow().getGuiScale() / 2.0F))
                / (float) Minecraft.getInstance().getWindow().getGuiScale();
        round(g, x, y, w, h, radius, border);
        round(g, x + line, y + line, w - line * 2, h - line * 2, radius - line, fill);
    }

    /** Fenster mit weichem Schatten. */
    public static void panel(GuiGraphics g, float x, float y, float w, float h) {
        for (int i = 5; i > 0; i--) {
            round(g, x - i, y - i + 2, w + i * 2, h + i * 2, 10 + i, 0x14000000);
        }
        card(g, x, y, w, h, 10, LINE, 0xFF14101D);
    }

    public static void button(GuiGraphics g, String text, int x, int y, int w, int h, boolean hover) {
        card(g, x, y, w, h, 6, hover ? ACCENT : LINE, hover ? ACCENT_DARK : ROW);
        centered(g, text, x + w / 2, y + (h - 8) / 2, TEXT);
    }

    /** Schalter, 22 x 12 Pixel. */
    public static void toggle(GuiGraphics g, int x, int y, boolean on) {
        toggle(g, x, y, on ? 1.0F : 0.0F);
    }

    /** Schalter mitten in der Bewegung: 0 = aus, 1 = an. */
    public static void toggle(GuiGraphics g, int x, int y, float part) {
        round(g, x, y, 22, 12, 6, mix(OFF, ACCENT, part));
        round(g, x + 2 + 10 * part, y + 2, 8, 8, 4, TEXT);
    }

    /** Dünner runder Balken zum Scrollen. */
    public static void scrollbar(GuiGraphics g, float x, float y, float w, float h, float from, float size, boolean active) {
        round(g, x, y, w, h, w / 2, ROW);
        round(g, x, y + from, w, size, w / 2, active ? TEXT : ACCENT);
    }

    public static int mix(int a, int b, float part) {
        int out = 0;
        for (int shift = 24; shift >= 0; shift -= 8) {
            int from = a >>> shift & 255;
            int to = b >>> shift & 255;
            out |= Math.round(from + (to - from) * part) << shift;
        }
        return out;
    }

    /** Hintergrund für alle Fenster: im Spiel unscharf und dunkel, sonst die Winterlandschaft. */
    public static void backdrop(GuiGraphics g, int width, int height) {
        if (Minecraft.getInstance().level == null) {
            landscape(g, width, height, 0, 0);
            g.fill(0, 0, width, height, 0xA0080510);
        } else {
            g.fill(0, 0, width, height, 0x78080510);
        }
    }

    /** Die Landschaft vom Launcher. shiftX/shiftY von -1 bis 1 schieben sie leicht. */
    public static void landscape(GuiGraphics g, int width, int height, float shiftX, float shiftY) {
        float scale = Math.max(width / 1600.0F, height / 900.0F) * 1.04F;
        int w = Math.round(1600 * scale);
        int h = Math.round(900 * scale);
        g.pose().pushMatrix();
        g.pose().translate((width - w) / 2.0F - shiftX * w * 0.012F, (height - h) / 2.0F - shiftY * h * 0.012F);
        g.blit(RenderPipelines.GUI_TEXTURED, TITLE, 0, 0, 0, 0, w, h, 1600, 900, 1600, 900);
        g.pose().popMatrix();
        // Andere Farbe im Launcher ausgesucht? Dann wird das lila Bild passend getönt.
        int away = Math.abs((ACCENT >> 16 & 255) - 0x94) + Math.abs((ACCENT >> 8 & 255) - 0x48) + Math.abs((ACCENT & 255) - 0xFA);
        if (away > 90) {
            g.fill(0, 0, width, height, ACCENT & 0xFFFFFF | 0x50000000);
        }
    }

    private static final Identifier TITLE = NxClient.id("textures/gui/title.png");

    public static void click() {
        Minecraft.getInstance().getSoundManager()
                .play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }
}
