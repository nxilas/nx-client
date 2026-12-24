package de.nxclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.EnumMap;
import java.util.Map;

/** Anzeigen mit der Maus verschieben. Rechtsklick setzt eine Anzeige zurück. */
public class HudEditorScreen extends Screen {
    private final Screen parent;
    private final Map<Module, Hud.Box> boxes = new EnumMap<>(Module.class);
    private Module dragged;
    private double grabX;
    private double grabY;

    public HudEditorScreen(Screen parent) {
        super(Component.literal("HUD ordnen"));
        this.parent = parent;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        g.fill(0, 0, this.width, this.height, Minecraft.getInstance().level == null ? Ui.BG_BOTTOM : 0x70000000);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        Ui.centered(g, Lang.t("Ziehen: verschieben   Rechtsklick: zurücksetzen   ESC: fertig",
                "Drag: move   Right click: reset   ESC: done"), this.width / 2, 8, Ui.MUTED);
        this.boxes.clear();
        for (Module m : Module.values()) {
            if (m.category != Module.Category.HUD || !m.enabled) {
                continue;
            }
            Hud.Box b = Hud.render(g, m, true);
            if (b == null) {
                continue;
            }
            this.boxes.put(m, b);
            if (m == this.dragged || Ui.inside(mouseX, mouseY, b.x(), b.y(), b.w(), b.h())) {
                g.fill(b.x(), b.y() - 1, b.x() + b.w(), b.y(), Ui.ACCENT);
                g.fill(b.x(), b.y() + b.h(), b.x() + b.w(), b.y() + b.h() + 1, Ui.ACCENT);
            }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        for (Map.Entry<Module, Hud.Box> entry : this.boxes.entrySet()) {
            Module m = entry.getKey();
            Hud.Box b = entry.getValue();
            if (!Ui.inside(event.x(), event.y(), b.x(), b.y(), b.w(), b.h())) {
                continue;
            }
            if (event.button() == 1) {
                m.x = m.defaultX;
                m.y = m.defaultY;
            } else if (event.button() == 0) {
                this.dragged = m;
                this.grabX = event.x() - b.x();
                this.grabY = event.y() - b.y();
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        Hud.Box b = this.dragged == null ? null : this.boxes.get(this.dragged);
        if (b == null) {
            return false;
        }
        this.dragged.x = Math.clamp((event.x() - this.grabX) / Math.max(1, this.width - b.w()), 0.0, 1.0);
        this.dragged.y = Math.clamp((event.y() - this.grabY) / Math.max(1, this.height - b.h()), 0.0, 1.0);
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        this.dragged = null;
        return super.mouseReleased(event);
    }

    @Override
    public void onClose() {
        Config.save();
        Minecraft.getInstance().setScreen(this.parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
