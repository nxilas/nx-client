package de.nxclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/** Farben und kleine Zeichenhilfen. Farben sind 0xAARRGGBB. */
public final class Ui {
    public static int ACCENT = 0xFF9A4DFF;
    public static int ACCENT_DARK = 0xFF4C1F8F;
    public static final int BG_TOP = 0xFF120A1F;
    public static final int BG_BOTTOM = 0xFF050308;
    public static final int PANEL = 0xF2110D18;
    public static final int ROW = 0xFF1C1726;
    public static final int ROW_HOVER = 0xFF2A2138;
    public static final int OFF = 0xFF464050;
    public static final int TEXT = 0xFFF3F0F7;
    public static final int MUTED = 0xFFA8A0B5;
    public static final int HUD_BG = 0x90000000;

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

    public static void button(GuiGraphics g, String text, int x, int y, int w, int h, boolean hover) {
        g.fill(x, y, x + w, y + h, hover ? ACCENT_DARK : ROW);
        g.fill(x, y, x + 2, y + h, ACCENT);
        centered(g, text, x + w / 2, y + (h - 8) / 2, TEXT);
    }

    /** Schalter, 22 x 12 Pixel. */
    public static void toggle(GuiGraphics g, int x, int y, boolean on) {
        g.fill(x, y, x + 22, y + 12, on ? ACCENT : OFF);
        int knob = on ? x + 12 : x + 2;
        g.fill(knob, y + 2, knob + 8, y + 10, TEXT);
    }

    public static void click() {
        Minecraft.getInstance().getSoundManager()
                .play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }
}
