package de.nxclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Liste aller Pflanzen mit einem Feld, wie viel schneller sie wachsen sollen. */
public class GrowthScreen extends Screen {
    private static final int W = 300;
    private static final int H = 236;
    private static final int HEAD = 26;
    private static final int ROW = 20;

    private final Screen parent;
    private double scroll;

    public GrowthScreen(Screen parent) {
        super(Component.literal("Nx Wachstum"));
        this.parent = parent;
    }

    private int left() {
        return (this.width - W) / 2;
    }

    private int top() {
        return (this.height - H) / 2;
    }

    private static int listHeight() {
        return H - HEAD - 8;
    }

    private static int maxScroll() {
        return Math.max(0, GrowthSpeed.PLANTS.size() * ROW - listHeight());
    }

    private int fieldX() {
        return left() + W - 66;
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
        g.drawString(this.font, Lang.t("Wachstum", "Growth"), x + 10, y + 9, Ui.TEXT, true);
        String hint = Module.GROWTH.enabled ? Lang.t("rund um dich, eigene Welt", "around you, your world")
                : Lang.t("Modul \"Wachstum\" ist aus", "\"Growth\" module is off");
        g.drawString(this.font, hint, x + W - 8 - this.font.width(hint), y + 10, Ui.MUTED, true);

        int ly = y + HEAD;
        g.enableScissor(x + 4, ly, x + W - 4, ly + listHeight());
        for (int i = 0; i < GrowthSpeed.PLANTS.size(); i++) {
            int ry = ly + i * ROW - (int) this.scroll;
            boolean hover = Ui.inside(mouseX, mouseY, fieldX(), ry, 58, ROW - 2) && mouseY >= ly && mouseY < ly + listHeight();
            g.fill(x + 6, ry, x + W - 6, ry + ROW - 2, i % 2 == 0 ? 0xFF24222A : 0xFF201E27);
            g.drawString(this.font, GrowthSpeed.PLANTS.get(i).title(), x + 12, ry + 6, Ui.TEXT, false);
            boolean on = GrowthSpeed.level(i) > 0;
            Ui.button(g, GrowthSpeed.label(i), fieldX(), ry, 58, ROW - 2, hover || on);
        }
        g.disableScissor();
        if (maxScroll() > 0) {
            int bar = listHeight() * listHeight() / (GrowthSpeed.PLANTS.size() * ROW);
            int by = ly + (int) ((listHeight() - bar) * this.scroll / maxScroll());
            g.fill(x + W - 3, by, x + W - 1, by + bar, Ui.ACCENT);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 0) {
            return false;
        }
        int ly = top() + HEAD;
        if (Ui.inside(event.x(), event.y(), fieldX(), ly, 58, listHeight())) {
            int i = (int) ((event.y() - ly + (int) this.scroll) / ROW);
            if (i >= 0 && i < GrowthSpeed.PLANTS.size()) {
                GrowthSpeed.setLevel(i, GrowthSpeed.level(i) + 1);
                Config.save();
                Ui.click();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double dx, double dy) {
        this.scroll = Math.clamp(this.scroll - dy * 30, 0.0, (double) maxScroll());
        return true;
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
