package de.nxclient;

import de.nxclient.cosmetic.CosmeticsScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Das Client-Menü (rechte Umschalttaste). */
public class MenuScreen extends Screen {
    private static final int W = 310;
    private static final int H = 232;
    private static final int SIDE = 78;
    private static final int ROW = 26;

    private static Module.Category tab = Module.Category.HUD;
    private final Screen parent;

    public MenuScreen(Screen parent) {
        super(Component.literal("Nx Client"));
        this.parent = parent;
    }

    private int left() {
        return (this.width - W) / 2;
    }

    private int top() {
        return (this.height - H) / 2;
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
        g.fill(x, y, x + W, y + H, Ui.PANEL);
        g.fill(x, y, x + W, y + 2, Ui.ACCENT);
        g.drawString(this.font, "NX CLIENT", x + 10, y + 10, Ui.ACCENT, true);

        int ty = y + 30;
        for (Module.Category c : Module.Category.values()) {
            boolean hover = Ui.inside(mouseX, mouseY, x + 6, ty, SIDE - 12, 20);
            g.fill(x + 6, ty, x + SIDE - 6, ty + 20, c == tab ? Ui.ACCENT_DARK : hover ? Ui.ROW_HOVER : Ui.ROW);
            g.drawString(this.font, c.title(), x + 14, ty + 6, Ui.TEXT, false);
            ty += 23;
        }
        Ui.button(g, Lang.t("Fadenkreuz", "Crosshair"), x + 6, y + H - 72, SIDE - 8, 20,
                Ui.inside(mouseX, mouseY, x + 6, y + H - 72, SIDE - 8, 20));
        Ui.button(g, Lang.t("Kosmetik", "Cosmetics"), x + 6, y + H - 49, SIDE - 8, 20,
                Ui.inside(mouseX, mouseY, x + 6, y + H - 49, SIDE - 8, 20));
        Ui.button(g, Lang.t("HUD ordnen", "Edit HUD"), x + 6, y + H - 26, SIDE - 8, 20,
                Ui.inside(mouseX, mouseY, x + 6, y + H - 26, SIDE - 8, 20));

        int rx = x + SIDE;
        int rw = W - SIDE - 8;
        String hint = tab.solo ? Lang.t("Nur in deiner eigenen Welt", "Only in your own world")
                : tab == Module.Category.PARTICLES ? Lang.t("Farbig = sichtbar, grau = aus", "Colored = visible, gray = off") : Lang.t("Klicken zum Ein- und Ausschalten", "Click to turn on and off");
        g.drawString(this.font, hint, rx, y + 10, Ui.MUTED, false);
        int ry = y + 30;
        for (Module m : Module.values()) {
            if (m.category != tab) {
                continue;
            }
            boolean hover = Ui.inside(mouseX, mouseY, rx, ry, rw, ROW);
            g.fill(rx, ry, rx + rw, ry + ROW, hover ? Ui.ROW_HOVER : Ui.ROW);
            g.drawString(this.font, m.title(), rx + 7, ry + 4, Ui.TEXT, false);
            g.drawString(this.font, m.info(), rx + 7, ry + 14, Ui.MUTED, false);
            Ui.toggle(g, rx + rw - 29, ry + 7, m.enabled);
            ry += ROW + 2;
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 0) {
            return false;
        }
        double mx = event.x();
        double my = event.y();
        int x = left();
        int y = top();
        int ty = y + 30;
        for (Module.Category c : Module.Category.values()) {
            if (Ui.inside(mx, my, x + 6, ty, SIDE - 12, 20)) {
                tab = c;
                Ui.click();
                return true;
            }
            ty += 23;
        }
        if (Ui.inside(mx, my, x + 6, y + H - 72, SIDE - 8, 20)) {
            Ui.click();
            Minecraft.getInstance().setScreen(new CrosshairScreen(this));
            return true;
        }
        if (Ui.inside(mx, my, x + 6, y + H - 49, SIDE - 8, 20)) {
            Ui.click();
            Minecraft.getInstance().setScreen(new CosmeticsScreen(this));
            return true;
        }
        if (Ui.inside(mx, my, x + 6, y + H - 26, SIDE - 8, 20)) {
            Ui.click();
            Minecraft.getInstance().setScreen(new HudEditorScreen(this));
            return true;
        }
        int ry = y + 30;
        for (Module m : Module.values()) {
            if (m.category != tab) {
                continue;
            }
            if (Ui.inside(mx, my, x + SIDE, ry, W - SIDE - 8, ROW)) {
                m.enabled = !m.enabled;
                Config.save();
                Ui.click();
                return true;
            }
            ry += ROW + 2;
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
