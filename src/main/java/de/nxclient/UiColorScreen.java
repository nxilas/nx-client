package de.nxclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Hauptfarbe (Akzent) des Clients wählen – mit einem Klick aus den Vorlagen oder frei über den Farbwähler. */
public class UiColorScreen extends Screen {
    private static final int[] PRESET = {
            0x9A4DFF, 0x6C5CE7, 0x3A86FF, 0x2BB8D8, 0x2AB8A0, 0x3BD17A,
            0x8AD83A, 0xE0C23A, 0xE0783A, 0xE23B3B, 0xFF6AB0, 0xE8E6F0};
    private static final int W = 232;
    private static final int H = 170;

    private final Screen parent;

    public UiColorScreen(Screen parent) {
        super(Component.literal("Nx UI-Farbe"));
        this.parent = parent;
    }

    private int left() {
        return (this.width - W) / 2;
    }

    private int top() {
        return (this.height - H) / 2;
    }

    private int swatchX(int i) {
        return left() + 16 + i % 6 * 34;
    }

    private int swatchY(int i) {
        return top() + 44 + i / 6 * 34;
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
        g.drawString(this.font, Lang.t("UI-Farbe", "UI color"), x + 14, y + 12, Ui.TEXT, true);
        g.drawString(this.font, Lang.t("Hauptfarbe des Clients", "Client main color"), x + 14, y + 26, Ui.MUTED, true);

        for (int i = 0; i < PRESET.length; i++) {
            int sx = swatchX(i), sy = swatchY(i);
            boolean on = (0xFF000000 | PRESET[i]) == Ui.accent();
            boolean hover = Ui.inside(mouseX, mouseY, sx, sy, 26, 26);
            Ui.round(g, sx - 1, sy - 1, 28, 28, 7, on ? 0xFFFFFFFF : hover ? Ui.MUTED : Ui.LINE);
            Ui.round(g, sx, sy, 26, 26, 6, 0xFF000000 | PRESET[i]);
        }

        int by = y + H - 58;
        // Eigene Farbe
        boolean cHover = Ui.inside(mouseX, mouseY, x + 14, by, W - 28, 16);
        Ui.round(g, x + 14, by, W - 28, 16, 5, cHover ? Ui.ACCENT : Ui.LINE);
        Ui.round(g, x + 17, by + 3, 10, 10, 3, Ui.accent());
        g.drawString(this.font, Lang.t("Eigene Farbe wählen…", "Pick your own color…"), x + 32, by + 4, Ui.TEXT, true);

        // Vorschau + Zurücksetzen
        Ui.button(g, Lang.t("Normal", "Default"), x + 14, y + H - 36, 100, 18,
                Ui.inside(mouseX, mouseY, x + 14, y + H - 36, 100, 18));
        Ui.button(g, Lang.t("Fertig", "Done"), x + W - 114, y + H - 36, 100, 18,
                Ui.inside(mouseX, mouseY, x + W - 114, y + H - 36, 100, 18));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        double mx = event.x(), my = event.y();
        int x = left(), y = top();
        for (int i = 0; i < PRESET.length; i++) {
            if (Ui.inside(mx, my, swatchX(i), swatchY(i), 26, 26)) {
                Ui.setAccent(PRESET[i]);
                Config.save();
                Ui.click();
                return true;
            }
        }
        int by = y + H - 58;
        if (Ui.inside(mx, my, x + 14, by, W - 28, 16)) {
            Ui.click();
            Minecraft.getInstance().setScreen(new ColorScreen(this, Lang.t("UI-Farbe", "UI color"),
                    Ui::accent, c -> {
                Ui.setAccent(c);
                Config.save();
            }));
            return true;
        }
        if (Ui.inside(mx, my, x + 14, y + H - 36, 100, 18)) {
            Ui.setAccent(Ui.ACCENT_DEFAULT);
            Config.save();
            Ui.click();
            return true;
        }
        if (Ui.inside(mx, my, x + W - 114, y + H - 36, 100, 18)) {
            onClose();
            return true;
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
