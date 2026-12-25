package de.nxclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Liste der Blöcke, die hervorgehoben werden: an/aus, eigene Farbe je Block, und beliebige Blöcke dazu suchen. */
public class BlockEspScreen extends Screen {
    private static final int W = 320;
    private static final int H = 236;
    private static final int HEAD = 46;
    private static final int ROW = 22;

    private final Screen parent;
    private EditBox search;
    private String message = "";
    private double scroll;

    public BlockEspScreen(Screen parent) {
        super(Component.literal("Nx Blöcke"));
        this.parent = parent;
    }

    private int left() {
        return (this.width - W) / 2;
    }

    private int top() {
        return (this.height - H) / 2;
    }

    private int listHeight() {
        return H - HEAD - 8;
    }

    private int maxScroll() {
        return Math.max(0, BlockMarks.marks().size() * ROW - listHeight());
    }

    private int colorX() {
        return left() + W - 150;
    }

    private int toggleX() {
        return left() + W - 120;
    }

    private int removeX() {
        return left() + W - 30;
    }

    @Override
    protected void init() {
        this.search = new EditBox(this.font, left() + 12, top() + 26, W - 100, 14, Component.literal("Suche"));
        this.search.setHint(Component.literal(Lang.t("Block suchen, z. B. ancient debris", "search a block, e.g. ancient debris")));
        this.addRenderableWidget(this.search);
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
        g.drawString(this.font, Lang.t("Blöcke finden", "Block finder"), x + 10, y + 9, Ui.TEXT, true);
        String hint = Module.BLOCKS.enabled
                ? (Minecraft.getInstance().hasSingleplayerServer() ? Lang.t("eigene Welt", "your world")
                : Lang.t("nur in eigener Welt", "only in your world"))
                : Lang.t("Modul \"Blöcke finden\" ist aus", "\"Block finder\" is off");
        g.drawString(this.font, hint, x + W - 8 - this.font.width(hint), y + 10, Ui.MUTED, true);

        addHover(g, mouseX, mouseY);

        int ly = y + HEAD;
        List<BlockMarks.Mark> marks = BlockMarks.marks();
        g.enableScissor(x + 4, ly, x + W - 4, ly + listHeight());
        for (int i = 0; i < marks.size(); i++) {
            BlockMarks.Mark m = marks.get(i);
            int ry = ly + i * ROW - (int) this.scroll;
            if (ry + ROW < ly || ry > ly + listHeight()) {
                continue;
            }
            g.fill(x + 6, ry, x + W - 6, ry + ROW - 2, i % 2 == 0 ? 0xFF24222A : 0xFF201E27);
            g.drawString(this.font, this.font.plainSubstrByWidth(m.title(), colorX() - x - 16), x + 12, ry + 7, Ui.TEXT, false);
            // Farbe
            boolean cHover = Ui.inside(mouseX, mouseY, colorX(), ry + 3, 24, 14) && inList(mouseY, ly);
            Ui.round(g, colorX() - 1, ry + 2, 26, 16, 4, cHover ? Ui.ACCENT : Ui.LINE);
            Ui.round(g, colorX(), ry + 3, 24, 14, 3, 0xFF000000 | m.color);
            // An/Aus
            boolean tHover = Ui.inside(mouseX, mouseY, toggleX(), ry + 3, 56, 15) && inList(mouseY, ly);
            Ui.button(g, m.on ? Lang.t("An", "On") : Lang.t("Aus", "Off"), toggleX(), ry + 3, 56, 15, tHover || m.on);
            // Entfernen (nur eigene)
            if (!m.preset()) {
                boolean rHover = Ui.inside(mouseX, mouseY, removeX(), ry + 3, 16, 15) && inList(mouseY, ly);
                Ui.button(g, "x", removeX(), ry + 3, 16, 15, rHover);
            }
        }
        g.disableScissor();
        if (maxScroll() > 0) {
            int bar = listHeight() * listHeight() / (marks.size() * ROW);
            int by = ly + (int) ((listHeight() - bar) * this.scroll / maxScroll());
            g.fill(x + W - 3, by, x + W - 1, by + bar, Ui.ACCENT);
        }
        if (!this.message.isEmpty()) {
            g.drawString(this.font, this.message, x + 12, y + H - 12, Ui.MUTED, false);
        }
        super.render(g, mouseX, mouseY, delta);
    }

    private boolean inList(int my, int ly) {
        return my >= ly && my < ly + listHeight();
    }

    private int addX() {
        return left() + W - 80;
    }

    private void addHover(GuiGraphics g, int mouseX, int mouseY) {
        boolean hover = Ui.inside(mouseX, mouseY, addX(), top() + 25, 68, 16);
        Ui.button(g, Lang.t("Hinzufügen", "Add"), addX(), top() + 25, 68, 16, hover);
    }

    private void doAdd() {
        if (BlockMarks.add(this.search.getValue())) {
            this.message = Lang.t("Dazu! Farbe rechts anklicken.", "Added! Click the color on the right.");
            this.search.setValue("");
            Config.save();
        } else {
            this.message = Lang.t("Diesen Block gibt es nicht.", "No such block.");
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        double mx = event.x(), my = event.y();
        if (Ui.inside(mx, my, addX(), top() + 25, 68, 16)) {
            doAdd();
            Ui.click();
            return true;
        }
        int ly = top() + HEAD;
        if (inList((int) my, ly)) {
            int i = (int) ((my - ly + this.scroll) / ROW);
            List<BlockMarks.Mark> marks = BlockMarks.marks();
            if (i >= 0 && i < marks.size()) {
                BlockMarks.Mark m = marks.get(i);
                int ry = ly + i * ROW - (int) this.scroll;
                if (Ui.inside(mx, my, colorX(), ry + 2, 26, 16)) {
                    int idx = i;
                    Minecraft.getInstance().setScreen(new ColorScreen(this, m.title(),
                            () -> marks.get(idx).color, c -> {
                        BlockMarks.setColor(idx, c);
                        Config.save();
                    }));
                    Ui.click();
                    return true;
                }
                if (Ui.inside(mx, my, toggleX(), ry + 3, 56, 15)) {
                    BlockMarks.setOn(i, !m.on);
                    Config.save();
                    Ui.click();
                    return true;
                }
                if (!m.preset() && Ui.inside(mx, my, removeX(), ry + 3, 16, 15)) {
                    BlockMarks.remove(i);
                    Config.save();
                    Ui.click();
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if ((event.key() == 257 || event.key() == 335) && this.search.isFocused()) {
            doAdd();
            return true;
        }
        return super.keyPressed(event);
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
