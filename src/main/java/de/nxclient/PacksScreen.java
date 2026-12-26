package de.nxclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Kleine Ressourcenpakete an- und ausschalten (Kein Feuer usw.). Gilt auf jedem Server. */
public class PacksScreen extends Screen {
    private static final int W = 320;
    private static final int ROW = 34;
    private final Screen parent;
    private String message = "";

    public PacksScreen(Screen parent) {
        super(Component.literal("Nx Pakete"));
        this.parent = parent;
    }

    private int left() {
        return (this.width - W) / 2;
    }

    private int h() {
        return 40 + BuiltinPacks.PACKS.size() * ROW + 16;
    }

    private int top() {
        return (this.height - h()) / 2;
    }

    private int toggleX() {
        return left() + W - 58;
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
        Ui.panel(g, x, y, W, h());
        g.drawString(this.font, Lang.t("Pakete", "Packs"), x + 14, y + 12, Ui.TEXT, true);
        if (!this.message.isEmpty()) {
            g.drawString(this.font, this.message, x + W - 8 - this.font.width(this.message), y + 13, Ui.MUTED, true);
        }
        for (int i = 0; i < BuiltinPacks.PACKS.size(); i++) {
            BuiltinPacks.Pack p = BuiltinPacks.PACKS.get(i);
            int ry = y + 34 + i * ROW;
            Ui.card(g, x + 10, ry, W - 20, ROW - 6, 7, Ui.LINE, Ui.ROW);
            g.drawString(this.font, p.title(), x + 20, ry + 5, Ui.TEXT, true);
            g.drawString(this.font, p.info, x + 20, ry + 16, Ui.MUTED, false);
            boolean on = BuiltinPacks.isOn(p.id);
            int tx = toggleX();
            Ui.round(g, tx, ry + 6, 40, 16, 8, on ? Ui.ACCENT : Ui.OFF);
            Ui.round(g, on ? tx + 24 : tx + 2, ry + 8, 12, 12, 6, 0xFFFFFFFF);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        double mx = event.x(), my = event.y();
        int x = left(), y = top();
        for (int i = 0; i < BuiltinPacks.PACKS.size(); i++) {
            int ry = y + 34 + i * ROW;
            if (Ui.inside(mx, my, x + 10, ry, W - 20, ROW - 6)) {
                BuiltinPacks.Pack p = BuiltinPacks.PACKS.get(i);
                this.message = BuiltinPacks.toggle(p) ? Lang.t("Übernommen", "Applied") : Lang.t("Fehler", "Error");
                Ui.click();
                return true;
            }
        }
        return false;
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
