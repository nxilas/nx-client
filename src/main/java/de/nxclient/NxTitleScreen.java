package de.nxclient;

import de.nxclient.cosmetic.CosmeticsScreen;
import de.nxclient.cosmetic.SkinUpload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Eigener Startbildschirm. */
public class NxTitleScreen extends Screen {
    private static final int BW = 180;
    private static final int BH = 20;
    private static final String[] LABELS = {
            Lang.t("Einzelspieler", "Singleplayer"), Lang.t("Mehrspieler", "Multiplayer"),
            Lang.t("Kosmetik", "Cosmetics"), Lang.t("Nx Menü", "Nx menu"),
            Lang.t("Optionen", "Options"), Lang.t("Beenden", "Quit")
    };

    public NxTitleScreen() {
        super(Component.literal("Nx Client"));
    }

    private int buttonX() {
        return (this.width - BW) / 2;
    }

    private int buttonY(int i) {
        return this.height / 2 - 44 + i * (BH + 3);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        g.fillGradient(0, 0, this.width, this.height, Ui.BG_TOP, Ui.BG_BOTTOM);
        g.fill(0, 0, this.width, 2, Ui.ACCENT);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        g.pose().pushMatrix();
        g.pose().translate(this.width / 2.0F, this.height / 2.0F - 88.0F);
        g.pose().scale(4.0F, 4.0F);
        String a = "NX";
        String b = " CLIENT";
        int start = -(this.font.width(a) + this.font.width(b)) / 2;
        g.drawString(this.font, a, start, 0, Ui.ACCENT, true);
        g.drawString(this.font, b, start + this.font.width(a), 0, Ui.TEXT, true);
        g.pose().popMatrix();

        for (int i = 0; i < LABELS.length; i++) {
            Ui.button(g, LABELS[i], buttonX(), buttonY(i), BW, BH,
                    Ui.inside(mouseX, mouseY, buttonX(), buttonY(i), BW, BH));
        }
        String user = Minecraft.getInstance().getUser().getName();
        g.drawString(this.font, Lang.t("Angemeldet als ", "Signed in as ") + user, 6, this.height - 14, Ui.MUTED, false);
        if (!SkinUpload.message.isEmpty()) {
            Ui.centered(g, SkinUpload.message, this.width / 2, 8, Ui.TEXT);
        }
        String version = "Minecraft 1.21.11";
        g.drawString(this.font, version, this.width - this.font.width(version) - 6, this.height - 14, Ui.MUTED, false);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != 0) {
            return false;
        }
        for (int i = 0; i < LABELS.length; i++) {
            if (Ui.inside(event.x(), event.y(), buttonX(), buttonY(i), BW, BH)) {
                Ui.click();
                open(i);
                return true;
            }
        }
        return false;
    }

    private void open(int i) {
        Minecraft mc = Minecraft.getInstance();
        switch (i) {
            case 0 -> mc.setScreen(new SelectWorldScreen(this));
            case 1 -> {
                if (mc.allowsMultiplayer()) {
                    mc.setScreen(new JoinMultiplayerScreen(this));
                }
            }
            case 2 -> mc.setScreen(new CosmeticsScreen(this));
            case 3 -> mc.setScreen(new MenuScreen(this));
            case 4 -> mc.setScreen(new OptionsScreen(this, mc.options));
            default -> mc.stop();
        }
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
