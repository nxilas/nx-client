package de.nxclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Stellt die Größe des Items in der Hand ein (30 % bis 100 %). */
public class SmallItemsScreen extends Screen {
    private static final int W = 240;
    private static final int H = 120;
    private static final int[] PRESET = {40, 55, 70, 85, 100};

    private final Screen parent;
    private boolean drag;

    public SmallItemsScreen(Screen parent) {
        super(Component.literal("Nx Kleine Items"));
        this.parent = parent;
    }

    private int left() {
        return (this.width - W) / 2;
    }

    private int top() {
        return (this.height - H) / 2;
    }

    private int barX() {
        return left() + 20;
    }

    private int barW() {
        return W - 40;
    }

    private int barY() {
        return top() + 52;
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
        int x = left(), y = top();
        Ui.panel(g, x, y, W, H);
        g.drawString(this.font, Lang.t("Kleine Items", "Small items"), x + 16, y + 14, Ui.TEXT, true);
        String pct = Math.round(SmallItems.raw() * 100) + "%";
        g.drawString(this.font, pct, x + W - 16 - this.font.width(pct), y + 14, Ui.ACCENT, true);

        int bx = barX(), bw = barW(), by = barY();
        Ui.round(g, bx, by, bw, 6, 3, Ui.LINE);
        float t = (SmallItems.raw() - 0.3F) / 0.7F;
        int kx = bx + Math.round(t * bw);
        Ui.round(g, bx, by, kx - bx, 6, 3, Ui.ACCENT);
        Ui.round(g, kx - 4, by - 3, 8, 12, 4, 0xFFFFFFFF);

        for (int i = 0; i < PRESET.length; i++) {
            int px = left() + 16 + i * ((W - 32) / PRESET.length);
            boolean on = Math.round(SmallItems.raw() * 100) == PRESET[i];
            boolean hover = Ui.inside(mouseX, mouseY, px, top() + H - 30, 36, 16);
            Ui.button(g, PRESET[i] + "%", px, top() + H - 30, 36, 16, hover || on);
        }
    }

    private void setFromMouse(double mx) {
        float t = (float) Math.clamp((mx - barX()) / barW(), 0.0, 1.0);
        SmallItems.set(0.3F + t * 0.7F);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        if (Ui.inside(mx, my, barX() - 4, barY() - 5, barW() + 8, 16)) {
            this.drag = true;
            setFromMouse(mx);
            return true;
        }
        for (int i = 0; i < PRESET.length; i++) {
            int px = left() + 16 + i * ((W - 32) / PRESET.length);
            if (Ui.inside(mx, my, px, top() + H - 30, 36, 16)) {
                SmallItems.set(PRESET[i] / 100F);
                Ui.click();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (this.drag) {
            setFromMouse(event.x());
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        this.drag = false;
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
