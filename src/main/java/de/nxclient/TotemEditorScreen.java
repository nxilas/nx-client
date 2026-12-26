package de.nxclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Arrays;

/** Eigenes Totem malen – wie bei MC Tools. 16 x 16 Raster, Vorlagen in vielen Farben, speichern ersetzt das Totem. */
public class TotemEditorScreen extends Screen {
    private static final int N = 16;
    private static final int CELL = 12;
    private static final int W = 316;
    private static final int H = 272;
    private static final int[] PALETTE = {
            0xFFFFFFFF, 0xFFBFC4D0, 0xFF2A2D36, 0xFF000000, 0xFFE0B24A,
            0xFF8A5A1E, 0xFFE23B3B, 0xFFE0783A, 0xFF3BD17A, 0xFF2BC4D8,
            0xFF3A86FF, 0xFF9A4DFF, 0xFFFF6AB0, 0xFF3AD0A0, 0xFF9A4DFF};
    /** Totem-Form: o Rand, b Körper (färbbar), e Augen, m Gürtel. */
    private static final String[] SHAPE = {
            "....o......o....",
            "...obo....obo...",
            "...obboooobbo...",
            "...obbbbbbbbo...",
            "..obbbbbbbbbbo..",
            "..obbeboobebbo..",
            "..obbbbbbbbbbo..",
            "..oobbbbbbbboo..",
            ".obboobbbbooobo.",
            ".obboobbbbooobo.",
            "..oobbbbbbbboo..",
            "...obbbbbbbbo...",
            "...obbmmmmbbo...",
            "...obbbbbbbbo...",
            "....obbbbbbo....",
            ".....oooooo....."};
    private static final int[] PRESET_BODY = {
            0xE0B24A, 0x3BD17A, 0xE23B3B, 0x3A86FF, 0x9A4DFF, 0x2BC4D8, 0xBFC4D0, 0xE0783A};

    private static final int[] DESIGN = new int[N * N];
    private static boolean filled;

    private final Screen parent;
    private int paint = 0xFFE0B24A;
    private String message = "";

    public TotemEditorScreen(Screen parent) {
        super(Component.literal("Nx Totem malen"));
        this.parent = parent;
        if (!filled) {
            load(0xE0B24A);
            filled = true;
        }
    }

    /** Baut das Totem in einer Körperfarbe. */
    private static void load(int body) {
        int r = (body >> 16) & 255, g = (body >> 8) & 255, b = body & 255;
        int light = 0xFF000000 | (Math.min(255, r + 45) << 16) | (Math.min(255, g + 45) << 8) | Math.min(255, b + 45);
        int dark = 0xFF000000 | ((int) (r * 0.6F) << 16) | ((int) (g * 0.6F) << 8) | (int) (b * 0.6F);
        for (int y = 0; y < N; y++) {
            String row = SHAPE[y];
            for (int x = 0; x < N; x++) {
                char c = x < row.length() ? row.charAt(x) : '.';
                DESIGN[y * N + x] = switch (c) {
                    case 'o' -> 0xFF241A0E;
                    case 'b' -> 0xFF000000 | body;
                    case 'e' -> 0xFF3AD0A0;
                    case 'm' -> dark;
                    default -> 0;
                };
            }
        }
        // ein paar Glanzpixel oben
        for (int y = 2; y < 6; y++) {
            if (DESIGN[y * N + 4] != 0) {
                DESIGN[y * N + 4] = light;
            }
        }
    }

    private int left() {
        return (this.width - W) / 2;
    }

    private int top() {
        return (this.height - H) / 2;
    }

    private int gx() {
        return left() + 16;
    }

    private int gy() {
        return top() + 34;
    }

    private int paX(int i) {
        return left() + 232 + i % 3 * 24;
    }

    private int paY(int i) {
        return top() + 38 + i / 3 * 24;
    }

    private int preX(int i) {
        return left() + 232 + i % 4 * 20;
    }

    private int preY(int i) {
        return top() + 38 + ((PALETTE.length + 2) / 3) * 24 + 6 + i / 4 * 20;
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
        g.drawString(this.font, Lang.t("Totem malen", "Draw a totem"), x + 14, y + 12, Ui.TEXT, true);
        if (!this.message.isEmpty()) {
            g.drawString(this.font, this.message, x + W - 8 - this.font.width(this.message), y + 13, Ui.ACCENT, true);
        }

        int gx = gx(), gy = gy();
        Ui.round(g, gx - 2, gy - 2, N * CELL + 4, N * CELL + 4, 5, Ui.LINE);
        for (int r = 0; r < N; r++) {
            for (int c = 0; c < N; c++) {
                int col = DESIGN[r * N + c];
                int cx = gx + c * CELL, cy = gy + r * CELL;
                if ((col >>> 24) == 0) {
                    g.fill(cx, cy, cx + CELL, cy + CELL, (c + r) % 2 == 0 ? 0xFF1A1620 : 0xFF221C2A);
                } else {
                    g.fill(cx, cy, cx + CELL, cy + CELL, col);
                }
            }
        }

        g.drawString(this.font, Lang.t("Farben", "Colors"), left() + 232, y + 28, Ui.MUTED, false);
        for (int i = 0; i < PALETTE.length; i++) {
            int sx = paX(i), sy = paY(i);
            boolean on = PALETTE[i] == paint;
            boolean hover = Ui.inside(mouseX, mouseY, sx, sy, 20, 20);
            Ui.round(g, sx - 1, sy - 1, 22, 22, 5, on ? 0xFFFFFFFF : hover ? Ui.MUTED : Ui.LINE);
            Ui.round(g, sx, sy, 20, 20, 4, PALETTE[i]);
        }

        g.drawString(this.font, Lang.t("Vorlagen", "Presets"), left() + 232,
                top() + 38 + ((PALETTE.length + 2) / 3) * 24 - 6, Ui.MUTED, false);
        for (int i = 0; i < PRESET_BODY.length; i++) {
            int sx = preX(i), sy = preY(i);
            boolean hover = Ui.inside(mouseX, mouseY, sx, sy, 16, 16);
            Ui.round(g, sx - 1, sy - 1, 18, 18, 4, hover ? Ui.ACCENT : Ui.LINE);
            Ui.round(g, sx, sy, 16, 16, 3, 0xFF000000 | PRESET_BODY[i]);
        }

        boolean eHover = Ui.inside(mouseX, mouseY, left() + 232, top() + H - 70, 44, 15);
        Ui.round(g, left() + 232, top() + H - 70, 44, 15, 5, paint == 0 ? Ui.ACCENT : eHover ? Ui.MUTED : Ui.LINE);
        g.drawString(this.font, Lang.t("Radierer", "Eraser"), left() + 236, top() + H - 66, Ui.TEXT, false);

        Ui.button(g, Lang.t("Normal", "Default"), left() + 16, top() + H - 52, 140, 16,
                Ui.inside(mouseX, mouseY, left() + 16, top() + H - 52, 140, 16));
        Ui.button(g, Lang.t("Totem aus", "Totem off"), left() + 160, top() + H - 52, 140, 16,
                Ui.inside(mouseX, mouseY, left() + 160, top() + H - 52, 140, 16));
        Ui.button(g, Lang.t("Speichern & Nutzen", "Save & use"), left() + 16, top() + H - 28, W - 32, 18,
                Ui.inside(mouseX, mouseY, left() + 16, top() + H - 28, W - 32, 18));
    }

    private boolean paintAt(double mx, double my) {
        int c = (int) ((mx - gx()) / CELL);
        int r = (int) ((my - gy()) / CELL);
        if (c < 0 || c >= N || r < 0 || r >= N) {
            return false;
        }
        DESIGN[r * N + c] = paint;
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
        for (int i = 0; i < PRESET_BODY.length; i++) {
            if (Ui.inside(mx, my, preX(i), preY(i), 16, 16)) {
                load(PRESET_BODY[i]);
                Ui.click();
                return true;
            }
        }
        if (Ui.inside(mx, my, left() + 232, top() + H - 70, 44, 15)) {
            paint = 0;
            Ui.click();
            return true;
        }
        if (Ui.inside(mx, my, left() + 16, top() + H - 52, 140, 16)) {
            load(0xE0B24A);
            Ui.click();
            return true;
        }
        if (Ui.inside(mx, my, left() + 160, top() + H - 52, 140, 16)) {
            this.message = TotemPacks.disable() ? Lang.t("Aus", "Off") : Lang.t("Hat nicht geklappt", "Did not work");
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
        try {
            BufferedImage out = new BufferedImage(N, N, BufferedImage.TYPE_INT_ARGB);
            for (int r = 0; r < N; r++) {
                for (int c = 0; c < N; c++) {
                    out.setRGB(c, r, DESIGN[r * N + c]);
                }
            }
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ImageIO.write(out, "png", baos);
            this.message = TotemPacks.apply(baos.toByteArray())
                    ? Lang.t("Gespeichert!", "Saved!") : Lang.t("Hat nicht geklappt", "Did not work");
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
