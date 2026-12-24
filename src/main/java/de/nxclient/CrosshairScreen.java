package de.nxclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Fadenkreuz aussuchen oder selbst malen: links die Auswahl, rechts das Raster. */
public class CrosshairScreen extends Screen {
    private static final int W = 316;
    private static final int H = 228;
    private static final int TILE = 24;
    private static final int COLUMNS = 6;
    private static final int CELL = 9;
    private static final int GRID = Crosshair.SIZE * CELL;
    private static final int PANEL = 0xFF1E1C22;
    private static final int FIELD = 0xFF3B3841;

    private final Screen parent;
    /** Beim Malen mit gedrückter Maus: setzen oder löschen, null = gerade nicht. */
    private Boolean painting;

    public CrosshairScreen(Screen parent) {
        super(Component.literal("Nx Fadenkreuz"));
        this.parent = parent;
    }

    private int left() {
        return (this.width - W) / 2;
    }

    private int top() {
        return (this.height - H) / 2;
    }

    private int gridX() {
        return left() + W - GRID - 10;
    }

    private int gridY() {
        return top() + 26;
    }

    private int tileX(int i) {
        return left() + 8 + i % COLUMNS * (TILE + 1);
    }

    private int tileY(int i) {
        return top() + 26 + i / COLUMNS * (TILE + 1);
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
        g.fill(x, y, x + W, y + H, PANEL);
        g.fill(x, y, x + W, y + 1, Ui.ACCENT);
        g.drawString(this.font, Lang.t("Fadenkreuz", "Crosshair"), x + 9, y + 9, Ui.TEXT, true);
        Ui.toggle(g, x + 130, y + 7, Module.CROSSHAIR.enabled);

        int argb = 0xFF000000 | Crosshair.color;
        for (int i = 0; i < Crosshair.count(); i++) {
            int tx = tileX(i);
            int ty = tileY(i);
            boolean on = i == Crosshair.selected;
            boolean hover = Ui.inside(mouseX, mouseY, tx, ty, TILE, TILE);
            g.fill(tx, ty, tx + TILE, ty + TILE, on ? Ui.ACCENT : 0xFF24222A);
            g.fill(tx + 1, ty + 1, tx + TILE - 1, ty + TILE - 1, hover || on ? 0xFF55505C : FIELD);
            Crosshair.draw(g, Crosshair.get(i), tx + TILE / 2.0F, ty + TILE / 2.0F, 1.0F, argb, Crosshair.outline);
        }

        g.drawString(this.font, Lang.t("Hier malen", "Draw here"), gridX(), y + 9, Ui.MUTED, true);
        boolean[] pixels = Crosshair.current();
        g.fill(gridX() - 1, gridY() - 1, gridX() + GRID, gridY() + GRID, 0xFF24222A);
        for (int i = 0; i < pixels.length; i++) {
            int px = gridX() + i % Crosshair.SIZE * CELL;
            int py = gridY() + i / Crosshair.SIZE * CELL;
            boolean middle = i % Crosshair.SIZE == Crosshair.SIZE / 2 || i / Crosshair.SIZE == Crosshair.SIZE / 2;
            boolean hover = Ui.inside(mouseX, mouseY, px, py, CELL, CELL);
            g.fill(px, py, px + CELL - 1, py + CELL - 1, pixels[i] ? argb : hover ? 0xFF6A6472 : middle ? 0xFF48444F : FIELD);
        }

        int by = y + H - 22;
        button(g, Lang.t("Neu", "New"), x + 8, by, 46, mouseX, mouseY);
        button(g, Lang.t("Kopie", "Copy"), x + 58, by, 46, mouseX, mouseY);
        if (Crosshair.currentIsOwn()) {
            button(g, Lang.t("Löschen", "Delete"), x + 108, by, 49, mouseX, mouseY);
        }

        for (int i = 0; i < Crosshair.COLORS.length; i++) {
            int cx = gridX() + i * 13;
            int cy = gridY() + GRID + 5;
            boolean on = Crosshair.COLORS[i] == Crosshair.color;
            g.fill(cx, cy, cx + 12, cy + 12, on ? Ui.TEXT : 0xFF24222A);
            g.fill(cx + 1, cy + 1, cx + 11, cy + 11, 0xFF000000 | Crosshair.COLORS[i]);
        }
        int size = Math.round(Crosshair.SCALES[Crosshair.scale] * 100);
        button(g, Lang.t("Größe ", "Size ") + size + "%", gridX(), by - 20, 74, mouseX, mouseY);
        button(g, Lang.t("Rand ", "Edge ") + onOff(Crosshair.outline), gridX() + 77, by - 20, 58, mouseX, mouseY);
        button(g, Lang.t("Rot bei Gegnern: ", "Red on enemies: ") + onOff(Crosshair.target), gridX(), by, GRID, mouseX, mouseY);
    }

    private static String onOff(boolean on) {
        return on ? Lang.t("an", "on") : Lang.t("aus", "off");
    }

    private static void button(GuiGraphics g, String text, int x, int y, int w, int mouseX, int mouseY) {
        g.fill(x, y, x + w, y + 16, Ui.inside(mouseX, mouseY, x, y, w, 16) ? 0xFF55505C : FIELD);
        g.fill(x, y + 15, x + w, y + 16, 0xFF24222A);
        Ui.centered(g, text, x + w / 2, y + 4, Ui.TEXT);
    }

    /** Malt einen Pixel. Ein fertiges Bild wird dabei zuerst kopiert, damit das Original bleibt. */
    private boolean paint(double mx, double my) {
        if (!Ui.inside(mx, my, gridX(), gridY(), GRID, GRID)) {
            return false;
        }
        int i = (int) (my - gridY()) / CELL * Crosshair.SIZE + (int) (mx - gridX()) / CELL;
        if (this.painting == null) {
            this.painting = !Crosshair.current()[i];
            if (!Crosshair.currentIsOwn() && !Crosshair.create(true)) {
                this.painting = null;
                return true;
            }
            Module.CROSSHAIR.enabled = true;
        }
        Crosshair.current()[i] = this.painting;
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 0) {
            return false;
        }
        double mx = event.x();
        double my = event.y();
        this.painting = null;
        if (paint(mx, my)) {
            return true;
        }
        int x = left();
        int by = top() + H - 22;
        for (int i = 0; i < Crosshair.count(); i++) {
            if (Ui.inside(mx, my, tileX(i), tileY(i), TILE, TILE)) {
                Crosshair.selected = i;
                Module.CROSSHAIR.enabled = true;
                Ui.click();
                return true;
            }
        }
        for (int i = 0; i < Crosshair.COLORS.length; i++) {
            if (Ui.inside(mx, my, gridX() + i * 13, gridY() + GRID + 5, 13, 13)) {
                Crosshair.color = Crosshair.COLORS[i];
                Ui.click();
                return true;
            }
        }
        if (Ui.inside(mx, my, x + 130, top() + 7, 22, 12)) {
            Module.CROSSHAIR.enabled = !Module.CROSSHAIR.enabled;
        } else if (Ui.inside(mx, my, x + 8, by, 46, 16)) {
            Crosshair.create(false);
        } else if (Ui.inside(mx, my, x + 58, by, 46, 16)) {
            Crosshair.create(true);
        } else if (Ui.inside(mx, my, x + 108, by, 49, 16)) {
            Crosshair.deleteCurrent();
        } else if (Ui.inside(mx, my, gridX(), by - 20, 74, 16)) {
            Crosshair.scale = (Crosshair.scale + 1) % Crosshair.SCALES.length;
        } else if (Ui.inside(mx, my, gridX() + 77, by - 20, 58, 16)) {
            Crosshair.outline = !Crosshair.outline;
        } else if (Ui.inside(mx, my, gridX(), by, GRID, 16)) {
            Crosshair.target = !Crosshair.target;
        } else {
            return false;
        }
        Ui.click();
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return this.painting != null && paint(event.x(), event.y());
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        this.painting = null;
        return super.mouseReleased(event);
    }

    @Override
    public void onClose() {
        Crosshair.save();
        Config.save();
        Minecraft.getInstance().setScreen(this.parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
