package de.nxclient.cosmetic;

import de.nxclient.ColorScreen;
import de.nxclient.Lang;
import de.nxclient.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;

/** Eigenes Cape malen: ein Raster von 10 x 16, Farben wählen, speichern und sofort tragen. */
public class CapeEditorScreen extends Screen {
    private static final int COLS = 10;
    private static final int ROWS = 16;
    private static final int CELL = 14;
    private static final int W = 300;
    private static final int H = 276;
    private static final int[] PALETTE = {
            0xFFFFFFFF, 0xFFBFC4D0, 0xFF7A8290, 0xFF2A2D36, 0xFF000000,
            0xFFE23B3B, 0xFFE0783A, 0xFFE0C23A, 0xFF5BB04A, 0xFF2BC4D8,
            0xFF3A86FF, 0xFF8E4DFF, 0xFFFF6AB0, 0xFF8A5A3A, 0xFF9A4DFF};

    /** Bleibt erhalten, solange das Spiel läuft. 0 = durchsichtig. */
    private static final int[] DESIGN = new int[COLS * ROWS];
    private static boolean filled;

    private final Screen parent;
    private int paint = 0xFF9A4DFF;
    private String message = "";

    public CapeEditorScreen(Screen parent) {
        super(Component.literal("Nx Cape malen"));
        this.parent = parent;
        if (!filled) {
            java.util.Arrays.fill(DESIGN, 0xFF2A2140);
            filled = true;
        }
    }

    private int left() {
        return (this.width - W) / 2;
    }

    private int top() {
        return (this.height - H) / 2;
    }

    private int gridX() {
        return left() + 16;
    }

    private int gridY() {
        return top() + 36;
    }

    private int paX(int i) {
        return left() + 172 + i % 3 * 24;
    }

    private int paY(int i) {
        return top() + 40 + i / 3 * 24;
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
        g.drawString(this.font, Lang.t("Cape malen", "Draw a cape"), x + 14, y + 12, Ui.TEXT, true);
        if (!this.message.isEmpty()) {
            g.drawString(this.font, this.message, x + W - 8 - this.font.width(this.message), y + 13, Ui.ACCENT, true);
        }

        // Raster
        int gx = gridX(), gy = gridY();
        Ui.round(g, gx - 2, gy - 2, COLS * CELL + 4, ROWS * CELL + 4, 5, Ui.LINE);
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                int col = DESIGN[r * COLS + c];
                int cx = gx + c * CELL, cy = gy + r * CELL;
                if ((col >>> 24) == 0) {
                    g.fill(cx, cy, cx + CELL, cy + CELL, (c + r) % 2 == 0 ? 0xFF1A1620 : 0xFF221C2A);
                } else {
                    g.fill(cx, cy, cx + CELL, cy + CELL, col);
                }
                g.fill(cx, cy, cx + CELL, cy + 1, 0x22000000);
                g.fill(cx, cy, cx + 1, cy + CELL, 0x22000000);
            }
        }

        // Palette
        for (int i = 0; i < PALETTE.length; i++) {
            int sx = paX(i), sy = paY(i);
            boolean on = PALETTE[i] == paint;
            boolean hover = Ui.inside(mouseX, mouseY, sx, sy, 20, 20);
            Ui.round(g, sx - 1, sy - 1, 22, 22, 5, on ? 0xFFFFFFFF : hover ? Ui.MUTED : Ui.LINE);
            Ui.round(g, sx, sy, 20, 20, 4, PALETTE[i]);
        }
        // Radierer + eigene Farbe + aktuelle Farbe
        int by = top() + 40 + ((PALETTE.length + 2) / 3) * 24 + 4;
        boolean eHover = Ui.inside(mouseX, mouseY, left() + 172, by, 44, 16);
        Ui.round(g, left() + 172, by, 44, 16, 5, paint == 0 ? Ui.ACCENT : eHover ? Ui.MUTED : Ui.LINE);
        g.drawString(this.font, Lang.t("Radierer", "Eraser"), left() + 176, by + 4, Ui.TEXT, false);
        boolean cHover = Ui.inside(mouseX, mouseY, left() + 220, by, 60, 16);
        Ui.round(g, left() + 220, by, 60, 16, 5, cHover ? Ui.ACCENT : Ui.LINE);
        Ui.round(g, left() + 223, by + 3, 10, 10, 3, paint == 0 ? 0xFF000000 : paint);
        g.drawString(this.font, Lang.t("Farbe", "Color"), left() + 237, by + 4, Ui.TEXT, false);

        Ui.button(g, Lang.t("Leeren", "Clear"), left() + 172, top() + H - 52, 108, 16,
                Ui.inside(mouseX, mouseY, left() + 172, top() + H - 52, 108, 16));
        Ui.button(g, Lang.t("Speichern & Tragen", "Save & wear"), left() + 16, top() + H - 28, W - 32, 18,
                Ui.inside(mouseX, mouseY, left() + 16, top() + H - 28, W - 32, 18));
    }

    private boolean paintAt(double mx, double my) {
        int c = (int) ((mx - gridX()) / CELL);
        int r = (int) ((my - gridY()) / CELL);
        if (c < 0 || c >= COLS || r < 0 || r >= ROWS) {
            return false;
        }
        DESIGN[r * COLS + c] = paint;
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        if (paintAt(mx, my)) {
            return true;
        }
        for (int i = 0; i < PALETTE.length; i++) {
            if (Ui.inside(mx, my, paX(i), paY(i), 20, 20)) {
                paint = PALETTE[i];
                Ui.click();
                return true;
            }
        }
        int by = top() + 40 + ((PALETTE.length + 2) / 3) * 24 + 4;
        if (Ui.inside(mx, my, left() + 172, by, 44, 16)) {
            paint = 0;
            Ui.click();
            return true;
        }
        if (Ui.inside(mx, my, left() + 220, by, 60, 16)) {
            Ui.click();
            Minecraft.getInstance().setScreen(new ColorScreen(this, Lang.t("Cape-Farbe", "Cape color"),
                    () -> paint == 0 ? 0xFFFFFF : paint, c -> paint = 0xFF000000 | c));
            return true;
        }
        if (Ui.inside(mx, my, left() + 172, top() + H - 52, 108, 16)) {
            java.util.Arrays.fill(DESIGN, paint);
            Ui.click();
            return true;
        }
        if (Ui.inside(mx, my, left() + 16, top() + H - 28, W - 32, 18)) {
            save();
            Ui.click();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (paintAt(event.x(), event.y())) {
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    private void save() {
        BufferedImage out = new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB);
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                int col = DESIGN[r * COLS + c];
                out.setRGB(1 + c, 1 + r, col);       // Außenseite (sichtbar)
                out.setRGB(12 + c, 1 + r, col);      // Innenseite
            }
        }
        for (int c = 0; c < COLS; c++) {
            out.setRGB(1 + c, 0, DESIGN[c]);                 // oben
            out.setRGB(11 + c, 0, DESIGN[(ROWS - 1) * COLS + c]); // unten
        }
        for (int r = 0; r < ROWS; r++) {
            out.setRGB(0, 1 + r, DESIGN[r * COLS]);          // linke Kante
            out.setRGB(11, 1 + r, DESIGN[r * COLS + COLS - 1]); // rechte Kante
        }
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ImageIO.write(out, "png", baos);
            boolean ok = Cosmetics.applyCustomCape(baos.toByteArray());
            this.message = ok ? Lang.t("Getragen!", "Worn!") : Lang.t("Hat nicht geklappt", "Did not work");
        } catch (Exception e) {
            this.message = Lang.t("Hat nicht geklappt", "Did not work");
        }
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
