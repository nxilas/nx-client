package de.nxclient.cosmetic;

import de.nxclient.Keys;
import de.nxclient.Lang;
import de.nxclient.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Auswahl der Tänze im Spiel. Ein Klick und die Figur tanzt. */
public class DanceScreen extends Screen {
    private static final int COLUMNS = 5;
    private static final int TILE = 60;
    private static final int GAP = 3;
    private static final int HEAD = 24;
    private static final int W = COLUMNS * (TILE + GAP) + GAP;

    public DanceScreen() {
        super(Component.literal("Nx Tänze"));
    }

    private int left() {
        return (this.width - W) / 2;
    }

    private static int panelHeight() {
        return HEAD + (Dances.ALL.size() + COLUMNS - 1) / COLUMNS * (TILE + GAP) + 14;
    }

    private int top() {
        return (this.height - panelHeight()) / 2;
    }

    private int tileX(int i) {
        return left() + GAP + i % COLUMNS * (TILE + GAP);
    }

    private int tileY(int i) {
        return top() + HEAD + i / COLUMNS * (TILE + GAP);
    }

    private int keyWidth() {
        return this.font.width(Keys.label(Keys.dance)) + 12;
    }

    private int keyX() {
        return left() + W - GAP - keyWidth();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        g.fill(0, 0, this.width, this.height, 0x70000000);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        int x = left();
        int y = top();
        g.fill(x, y, x + W, y + panelHeight(), 0xFF1E1C22);
        g.fill(x, y, x + W, y + 1, Ui.ACCENT);
        g.drawString(this.font, Lang.t("Tänze", "Dances"), x + 8, y + 9, Ui.TEXT, true);
        String label = Lang.t("Taste ändern:", "Change key:");
        g.drawString(this.font, label, keyX() - 5 - this.font.width(label), y + 9, Ui.MUTED, true);
        Keys.draw(g, Keys.label(Keys.dance), keyX(), y + 6, keyWidth(),
                Ui.inside(mouseX, mouseY, keyX(), y + 6, keyWidth(), 14), Keys.isWaiting(Keys.dance));
        for (int i = 0; i < Dances.ALL.size(); i++) {
            int tx = tileX(i);
            int ty = tileY(i);
            boolean hover = Ui.inside(mouseX, mouseY, tx, ty, TILE, TILE);
            g.fill(tx, ty, tx + TILE, ty + TILE, hover ? Ui.ACCENT : 0xFF24222A);
            g.fill(tx + 1, ty + 1, tx + TILE - 1, ty + TILE - 1, hover ? 0xFF47434D : 0xFF3B3841);
            Dances.figure(g, Dances.ALL.get(i), tx + TILE / 2, ty + 9, 1.1F);
            g.fill(tx + 1, ty + TILE - 12, tx + TILE - 1, ty + TILE - 1, 0xFF2A282F);
            Ui.centered(g, this.font.plainSubstrByWidth(Dances.name(Dances.ALL.get(i)), TILE - 4), tx + TILE / 2,
                    ty + TILE - 10, hover ? Ui.TEXT : 0xFFC9C5CC);
        }
        Ui.centered(g, Lang.t("Loslaufen oder Taste drücken: stoppen", "Walk or press the key to stop"),
                this.width / 2, y + panelHeight() - 11, Ui.MUTED);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (Keys.pressed(event)) {
            return true;
        }
        if (event.button() != 0) {
            return false;
        }
        if (Ui.inside(event.x(), event.y(), keyX(), top() + 6, keyWidth(), 14)) {
            Keys.choose(Keys.dance);
            Ui.click();
            return true;
        }
        for (int i = 0; i < Dances.ALL.size(); i++) {
            if (Ui.inside(event.x(), event.y(), tileX(i), tileY(i), TILE, TILE)) {
                Ui.click();
                Minecraft mc = Minecraft.getInstance();
                mc.setScreen(null);
                Dances.start(mc, Dances.ALL.get(i));
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (Keys.pressed(event)) {
            return true;
        }
        if (Keys.dance.matches(event)) {
            this.onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void removed() {
        Keys.cancel();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
