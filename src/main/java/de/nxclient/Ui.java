package de.nxclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/** Farben und kleine Zeichenhilfen. Farben sind 0xAARRGGBB. */
public final class Ui {
    public static final int RED = 0xFFE5263A;
    public static final int RED_DARK = 0xFF7A121E;
    public static final int BG_TOP = 0xFF16090C;
    public static final int BG_BOTTOM = 0xFF050506;
    public static final int PANEL = 0xF2121015;
    public static final int ROW = 0xFF1D191F;
    public static final int ROW_HOVER = 0xFF2B2329;
    public static final int OFF = 0xFF4A4349;
    public static final int TEXT = 0xFFF4F0F1;
    public static final int MUTED = 0xFFABA0A4;
    public static final int HUD_BG = 0x90000000;

    private Ui() {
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

    public static void button(GuiGraphics g, String text, int x, int y, int w, int h, boolean hover) {
        g.fill(x, y, x + w, y + h, hover ? RED_DARK : ROW);
        g.fill(x, y, x + 2, y + h, RED);
        centered(g, text, x + w / 2, y + (h - 8) / 2, TEXT);
    }

    /** Schalter, 22 x 12 Pixel. */
    public static void toggle(GuiGraphics g, int x, int y, boolean on) {
        g.fill(x, y, x + 22, y + 12, on ? RED : OFF);
        int knob = on ? x + 12 : x + 2;
        g.fill(knob, y + 2, knob + 8, y + 10, TEXT);
    }

    public static void click() {
        Minecraft.getInstance().getSoundManager()
                .play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }
}
