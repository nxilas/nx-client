package de.nxclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Regler für die Trichter-Geschwindigkeit: 1 bis 1000 Gegenstände pro Sekunde. */
public class HopperScreen extends Screen {
    private static final int W = 300;
    private static final int H = 150;
    private static final int[] PRESETS = {1, 10, 50, 100, 250, 1000};

    private final Screen parent;
    private boolean dragging;

    public HopperScreen(Screen parent) {
        super(Component.literal("Nx Trichter"));
        this.parent = parent;
    }

    private int left() {
        return (this.width - W) / 2;
    }

    private int top() {
        return (this.height - H) / 2;
    }

    private int trackX() {
        return left() + 24;
    }

    private int trackW() {
        return W - 48;
    }

    private int trackY() {
        return top() + 78;
    }

    /** Stelle 0..1 aus dem Wert; die Skala steigt an, damit kleine Zahlen Platz haben. */
    private static double part(int value) {
        return Math.log(value) / Math.log(HopperSpeed.MAX);
    }

    private int knobX() {
        return trackX() + (int) Math.round(part(HopperSpeed.perSec()) * trackW());
    }

    private void setFromMouse(double mouseX) {
        double p = Math.max(0, Math.min(1, (mouseX - trackX()) / trackW()));
        int value = (int) Math.round(Math.pow(HopperSpeed.MAX, p));
        HopperSpeed.setPerSec(value);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        if (Minecraft.getInstance().level == null) {
            g.fillGradient(0, 0, this.width, this.height, Ui.BG_TOP, Ui.BG_BOTTOM);
        } else {
            g.fill(0, 0, this.width, this.height, 0x90000000);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        int x = left();
        int y = top();
        g.fill(x, y, x + W, y + H, 0xFF1E1C22);
        g.fill(x, y, x + W, y + 1, Ui.ACCENT);
        g.drawString(this.font, Lang.t("Schnelle Trichter", "Fast hoppers"), x + 10, y + 10, Ui.TEXT, true);

        Ui.centered(g, HopperSpeed.perSec() + Lang.t(" Gegenstände/Sekunde", " items/second"), x + W / 2, y + 36, Ui.ACCENT);

        int tx = trackX();
        int ty = trackY();
        g.fill(tx, ty, tx + trackW(), ty + 4, Ui.OFF);
        g.fill(tx, ty, knobX() - tx, ty + 4, Ui.ACCENT);
        int kx = knobX();
        g.fill(kx - 4, ty - 6, kx + 4, ty + 10, Ui.TEXT);

        for (int i = 0; i < PRESETS.length; i++) {
            int bw = 42;
            int bx = x + 10 + i * (bw + 3);
            boolean hover = Ui.inside(mouseX, mouseY, bx, y + H - 32, bw, 22);
            Ui.button(g, String.valueOf(PRESETS[i]), bx, y + H - 32, bw, 22, hover);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 0) {
            return false;
        }
        int x = left();
        int y = top();
        for (int i = 0; i < PRESETS.length; i++) {
            int bw = 42;
            int bx = x + 10 + i * (bw + 3);
            if (Ui.inside(event.x(), event.y(), bx, y + H - 32, bw, 22)) {
                HopperSpeed.setPerSec(PRESETS[i]);
                Config.save();
                Ui.click();
                return true;
            }
        }
        if (event.y() >= trackY() - 10 && event.y() <= trackY() + 14 && event.x() >= trackX() - 8 && event.x() <= trackX() + trackW() + 8) {
            dragging = true;
            setFromMouse(event.x());
            Ui.click();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging) {
            setFromMouse(event.x());
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (dragging) {
            dragging = false;
            Config.save();
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(this.parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
