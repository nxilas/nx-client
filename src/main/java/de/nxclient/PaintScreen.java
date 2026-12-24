package de.nxclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Farben für Gegenstände: links die Sachen, rechts die Farbe mit Vorher und Nachher. */
public class PaintScreen extends Screen {
    private static final int W = 316;
    private static final int H = 226;
    private static final int LIST = 124;
    private static final int ROW = 20;
    private static final int HEAD = 24;
    private static final int SWATCH = 14;

    private static int selected;
    private final Screen parent;
    private double scroll;
    private String message = "";

    public PaintScreen(Screen parent) {
        super(Component.literal("Nx Farben"));
        this.parent = parent;
    }

    private int left() {
        return (this.width - W) / 2;
    }

    private int top() {
        return (this.height - H) / 2;
    }

    private static int listHeight() {
        return H - HEAD - 6;
    }

    private static int maxScroll() {
        return Math.max(0, Paints.GROUPS.size() * ROW - listHeight());
    }

    private int colorX() {
        return left() + LIST + 14;
    }

    private int swatchX(int choice) {
        return colorX() + choice / 3 * (SWATCH + 1);
    }

    private int swatchY(int choice) {
        return top() + 124 + choice % 3 * (SWATCH + 1);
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
        g.drawString(this.font, Lang.t("Farben", "Colors"), x + 8, y + 9, Ui.TEXT, true);
        if (!this.message.isEmpty() || Paints.changed()) {
            String text = this.message.isEmpty() ? Lang.t("Noch nicht übernommen", "Not applied yet") : this.message;
            g.drawString(this.font, text, x + W - 8 - this.font.width(text), y + 9, Ui.ACCENT, true);
        }

        int ly = y + HEAD;
        g.enableScissor(x + 4, ly, x + LIST, ly + listHeight());
        for (int i = 0; i < Paints.GROUPS.size(); i++) {
            Paints.Group group = Paints.GROUPS.get(i);
            int ry = ly + i * ROW - (int) this.scroll;
            boolean hover = Ui.inside(mouseX, mouseY, x + 4, Math.max(ry, ly), LIST - 8, ROW - 1) && mouseY < ry + ROW - 1;
            if (i == selected || hover) {
                g.fill(x + 4, ry, x + LIST - 4, ry + ROW - 1, i == selected ? 0xFF3B3841 : 0xFF2A282F);
            }
            if (i == selected) {
                g.fill(x + 4, ry, x + 6, ry + ROW - 1, Ui.ACCENT);
            }
            picture(g, group, Paints.get(group), x + 9, ry + 1, 17);
            g.drawString(this.font, group.title(), x + 31, ry + 6, i == selected ? Ui.TEXT : Ui.MUTED, true);
        }
        g.disableScissor();
        int bar = listHeight() * listHeight() / Math.max(listHeight(), Paints.GROUPS.size() * ROW);
        int by = ly + (int) ((listHeight() - bar) * this.scroll / Math.max(1, maxScroll()));
        g.fill(x + LIST - 2, ly, x + LIST, ly + listHeight(), Ui.ROW);
        g.fill(x + LIST - 2, by, x + LIST, by + bar, Ui.ACCENT);

        Paints.Group group = Paints.GROUPS.get(selected);
        int choice = Paints.get(group);
        int cx = colorX();
        g.drawString(this.font, group.title(), cx, ly + 2, Ui.TEXT, true);
        for (int i = 0; i < 2; i++) {
            int bx = cx + i * 91;
            g.fill(bx, ly + 14, bx + 88, ly + 94, 0xFF3B3841);
            picture(g, group, i == 0 ? -1 : choice, bx + 12, ly + 16, 64);
            g.fill(bx, ly + 82, bx + 88, ly + 94, 0xFF2A282F);
            Ui.centered(g, i == 0 ? Lang.t("Vorher", "Before") : Lang.t("Nachher", "After"), bx + 44, ly + 84, Ui.MUTED);
        }
        for (int i = 0; i < Paints.COLORS.length * 3; i++) {
            int sx = swatchX(i);
            int sy = swatchY(i);
            boolean on = i == choice;
            boolean hover = Ui.inside(mouseX, mouseY, sx, sy, SWATCH, SWATCH);
            g.fill(sx, sy, sx + SWATCH, sy + SWATCH, on ? 0xFFFFFFFF : hover ? 0xFFA8A0B5 : 0xFF141217);
            g.fill(sx + 1, sy + 1, sx + SWATCH - 1, sy + SWATCH - 1, Paints.swatch(i));
        }
        button(g, Lang.t("Normal", "Default"), cx, y + H - 52, 88, mouseX, mouseY);
        button(g, Lang.t("Alles normal", "Reset all"), cx + 91, y + H - 52, 88, mouseX, mouseY);
        button(g, Lang.t("Übernehmen", "Apply"), cx, y + H - 28, 179, mouseX, mouseY);
    }

    private static void button(GuiGraphics g, String text, int x, int y, int w, int mouseX, int mouseY) {
        Ui.button(g, text, x, y, w, 20, Ui.inside(mouseX, mouseY, x, y, w, 20));
    }

    private static void picture(GuiGraphics g, Paints.Group group, int choice, int x, int y, int size) {
        Identifier id = Paints.preview(group, choice);
        if (id == null) {
            return;
        }
        int[] s = Paints.size(id);
        // Der Schild ist ein großes Bild, davon zeigen wir nur die Vorderseite.
        boolean shield = group.id().equals("shield");
        int side = Math.min(s[0], s[1]);
        int unit = Math.max(1, s[0] / 64);
        int sw = shield ? 12 * unit : side;
        int sh = shield ? 22 * unit : side;
        int w = shield ? size * 12 / 22 : size;
        g.blit(RenderPipelines.GUI_TEXTURED, id, x + (size - w) / 2, y, shield ? unit : 0, shield ? unit : 0, w, size,
                sw, sh, s[0], s[1]);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 0) {
            return false;
        }
        double mx = event.x();
        double my = event.y();
        this.message = "";
        int ly = top() + HEAD;
        if (Ui.inside(mx, my, left() + 4, ly, LIST - 4, listHeight())) {
            int i = (int) ((my - ly + (int) this.scroll) / ROW);
            if (i >= 0 && i < Paints.GROUPS.size()) {
                selected = i;
                Ui.click();
            }
            return true;
        }
        Paints.Group group = Paints.GROUPS.get(selected);
        for (int i = 0; i < Paints.COLORS.length * 3; i++) {
            if (Ui.inside(mx, my, swatchX(i), swatchY(i), SWATCH, SWATCH)) {
                Paints.set(group, i);
                Ui.click();
                return true;
            }
        }
        int cx = colorX();
        int y = top() + H;
        if (Ui.inside(mx, my, cx, y - 52, 88, 20)) {
            Paints.set(group, -1);
            Ui.click();
            return true;
        }
        if (Ui.inside(mx, my, cx + 91, y - 52, 88, 20)) {
            Paints.clear();
            Ui.click();
            return true;
        }
        if (Ui.inside(mx, my, cx, y - 28, 179, 20)) {
            Ui.click();
            this.message = Paints.apply() ? Lang.t("Fertig!", "Done!") : Lang.t("Das hat nicht geklappt.", "That did not work.");
            return true;
        }
        return false;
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
