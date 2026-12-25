package de.nxclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** Freier Farbwähler: Regenbogen, Sättigung, Helligkeit und schnelle Farbfelder. Für alles, was eine Farbe braucht. */
public class ColorScreen extends Screen {
    private static final int[] PRESET = {
            0x8E62BD, 0xBD4240, 0x4A7AB5, 0x58B0B8, 0x5B964F, 0xE0B24A, 0xDE8BAB, 0xF0ECE0, 0x35323D, 0xD97B3A};

    private final Screen parent;
    private final String name;
    private final IntConsumer set;
    private float h, s, v;
    private int drag = -1;

    public ColorScreen(Screen parent, String name, IntSupplier get, IntConsumer set) {
        super(Component.literal("Nx Farbe"));
        this.parent = parent;
        this.name = name;
        this.set = set;
        float[] hsv = rgbToHsv(get.getAsInt() & 0xFFFFFF);
        this.h = hsv[0];
        this.s = hsv[1];
        this.v = hsv[2];
    }

    private int pw() {
        return 208;
    }

    private int ph() {
        return 156;
    }

    private int px() {
        return (this.width - pw()) / 2;
    }

    private int py() {
        return (this.height - ph()) / 2;
    }

    private int barX() {
        return px() + 14;
    }

    private int barW() {
        return pw() - 64;
    }

    private int barY(int i) {
        return py() + 40 + i * 24;
    }

    private int color() {
        return hsv(this.h, this.s, this.v);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        if (Minecraft.getInstance().level != null) {
            this.renderBlurredBackground(g);
        }
        Ui.backdrop(g, this.width, this.height);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        int px = px(), py = py();
        Ui.panel(g, px, py, pw(), ph());
        g.drawString(this.font, Lang.t("Farbe", "Color") + ": " + this.name, px + 14, py + 14, Ui.TEXT, true);

        String[] labels = {Lang.t("Farbton", "Hue"), Lang.t("Sättigung", "Saturation"), Lang.t("Helligkeit", "Brightness")};
        for (int i = 0; i < 3; i++) {
            int by = barY(i), bx = barX(), bw = barW();
            g.drawString(this.font, labels[i], bx, by - 10, Ui.MUTED, true);
            int cells = 40;
            for (int j = 0; j < cells; j++) {
                float t = j / (float) (cells - 1);
                int col = switch (i) {
                    case 0 -> hsv(t, 1, 1);
                    case 1 -> hsv(this.h, t, Math.max(this.v, 0.55F));
                    default -> hsv(this.h, this.s, t);
                };
                g.fill(bx + j * bw / cells, by, bx + (j + 1) * bw / cells + 1, by + 11, 0xFF000000 | col);
            }
            float value = i == 0 ? this.h : i == 1 ? this.s : this.v;
            int kx = bx + Math.round(value * bw);
            g.fill(kx - 1, by - 2, kx + 2, by + 13, 0xFFFFFFFF);
            g.fill(kx, by - 1, kx + 1, by + 12, 0xFF000000 | color());
        }

        Ui.round(g, px + pw() - 42, py + 36, 30, 60, 7, 0xFF000000 | color());

        int ry = py + ph() - 40, sw = (pw() - 28) / PRESET.length;
        for (int i = 0; i < PRESET.length; i++) {
            int sx = px + 14 + i * sw;
            boolean hov = Ui.inside(mouseX, mouseY, sx, ry, 13, 13);
            if (hov) {
                Ui.round(g, sx - 1, ry - 1, 15, 15, 4, Ui.ACCENT);
            }
            Ui.round(g, sx, ry, 13, 13, 3, 0xFF000000 | PRESET[i]);
        }

        boolean doneHover = Ui.inside(mouseX, mouseY, px + pw() / 2 - 40, py + ph() - 20, 80, 15);
        Ui.button(g, Lang.t("Fertig", "Done"), px + pw() / 2 - 40, py + ph() - 20, 80, 15, doneHover);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        int px = px(), py = py();
        if (Ui.inside(mx, my, px + pw() / 2 - 40, py + ph() - 20, 80, 15)) {
            onClose();
            return true;
        }
        for (int i = 0; i < 3; i++) {
            if (Ui.inside(mx, my, barX() - 3, barY(i) - 4, barW() + 8, 19)) {
                this.drag = i;
                slide(i, mx);
                return true;
            }
        }
        int ry = py + ph() - 40, sw = (pw() - 28) / PRESET.length;
        for (int i = 0; i < PRESET.length; i++) {
            if (Ui.inside(mx, my, px + 14 + i * sw, ry, 13, 13)) {
                float[] hsv = rgbToHsv(PRESET[i]);
                this.h = hsv[0];
                this.s = hsv[1];
                this.v = hsv[2];
                apply();
                Ui.click();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (this.drag >= 0) {
            slide(this.drag, event.x());
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        this.drag = -1;
        return super.mouseReleased(event);
    }

    private void slide(int i, double mx) {
        float t = (float) Math.clamp((mx - barX()) / barW(), 0.0, 1.0);
        if (i == 0) {
            this.h = t;
        } else if (i == 1) {
            this.s = t;
        } else {
            this.v = t;
        }
        apply();
    }

    private void apply() {
        this.set.accept(color());
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(this.parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    static int hsv(float h, float s, float v) {
        float r, g, b;
        int i = (int) (h * 6) % 6;
        float f = h * 6 - (int) (h * 6);
        float p = v * (1 - s), q = v * (1 - f * s), t = v * (1 - (1 - f) * s);
        switch (i) {
            case 0 -> { r = v; g = t; b = p; }
            case 1 -> { r = q; g = v; b = p; }
            case 2 -> { r = p; g = v; b = t; }
            case 3 -> { r = p; g = q; b = v; }
            case 4 -> { r = t; g = p; b = v; }
            default -> { r = v; g = p; b = q; }
        }
        return ((int) (r * 255) << 16) | ((int) (g * 255) << 8) | (int) (b * 255);
    }

    static float[] rgbToHsv(int rgb) {
        float r = ((rgb >> 16) & 255) / 255F, g = ((rgb >> 8) & 255) / 255F, b = (rgb & 255) / 255F;
        float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b)), d = max - min;
        float h = 0;
        if (d > 0) {
            if (max == r) {
                h = ((g - b) / d) % 6;
            } else if (max == g) {
                h = (b - r) / d + 2;
            } else {
                h = (r - g) / d + 4;
            }
            h /= 6;
            if (h < 0) {
                h += 1;
            }
        }
        return new float[]{h, max <= 0 ? 0 : d / max, max};
    }
}
