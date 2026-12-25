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
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Eigener Startbildschirm. */
public class NxTitleScreen extends Screen {
    private static final int BW = 180;
    private static final int BH = 20;
    private static final Identifier LOGO = NxClient.id("textures/gui/logo.png");
    private static final String[] LABELS = {
            Lang.t("Einzelspieler", "Singleplayer"), Lang.t("Mehrspieler", "Multiplayer"),
            Lang.t("Kosmetik", "Cosmetics"), Lang.t("Nx Menü", "Nx menu"),
            Lang.t("Optionen", "Options"), Lang.t("Beenden", "Quit")
    };

    private final float[] heat = new float[LABELS.length];
    private long lastFrame = System.nanoTime();
    private float time;
    private float shiftX;
    private float shiftY;

    public NxTitleScreen() {
        super(Component.literal("Nx Client"));
    }

    private int buttonX() {
        return (this.width - BW) / 2;
    }

    private int buttonY(int i) {
        return this.height / 2 - 38 + i * (BH + 3);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        float seconds = Math.min(0.1F, (now - this.lastFrame) / 1.0e9F);
        this.lastFrame = now;
        this.time += seconds;
        // Die Landschaft wandert leicht mit der Maus.
        float ease = 1 - (float) Math.exp(-seconds * 5);
        this.shiftX += (mouseX * 2.0F / Math.max(1, this.width) - 1 - this.shiftX) * ease;
        this.shiftY += (mouseY * 2.0F / Math.max(1, this.height) - 1 - this.shiftY) * ease;
        for (int i = 0; i < this.heat.length; i++) {
            boolean hover = Ui.inside(mouseX, mouseY, buttonX(), buttonY(i), BW, BH);
            this.heat[i] += ((hover ? 1 : 0) - this.heat[i]) * (1 - (float) Math.exp(-seconds * 16));
        }
        Ui.landscape(g, this.width, this.height, this.shiftX, this.shiftY);
        for (int i = 0; i < 60; i++) {
            float depth = 0.5F + random(i, 3);
            float fall = (random(i, 2) + this.time * 0.035F * depth) % 1;
            float x = random(i, 1) * this.width + (float) Math.sin(this.time * 0.6F + i) * 6 - this.shiftX * 5 * depth;
            float size = 1 + depth;
            Ui.round(g, x, fall * (this.height + 6) - 4, size, size, size / 2, (int) (70 + 90 * depth) << 24 | 0xF0F0FF);
        }
        g.fillGradient(0, this.height - 40, this.width, this.height, 0x00080510, 0xB0080510);
    }

    /** Fester Zufall von 0 bis 1. */
    private static float random(int i, int seed) {
        int n = i * 374761393 + seed * 668265263;
        n = (n ^ n >>> 13) * 1274126177;
        return ((n ^ n >>> 16) & 0xFFFF) / 65535.0F;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        int logoY = buttonY(0) - 58 + Math.round(1.5F * (float) Math.sin(this.time * 1.4F));
        g.blit(RenderPipelines.GUI_TEXTURED, LOGO, (this.width - 92) / 2, logoY, 0, 0, 92, 48, 608, 320, 608, 320, 0xFFFFFFFF);

        for (int i = 0; i < LABELS.length; i++) {
            float x = buttonX() - 3 * this.heat[i];
            float w = BW + 6 * this.heat[i];
            int base = i < 2 ? Ui.ACCENT & 0xFFFFFF | 0xE6000000 : 0xC8140F1F;
            Ui.round(g, x, buttonY(i), w, BH, BH / 2.0F, Ui.mix(base, i < 2 ? Ui.mix(Ui.ACCENT, 0xFFFFFFFF, 0.25F) : Ui.ACCENT, this.heat[i]));
            Ui.centered(g, LABELS[i], this.width / 2, buttonY(i) + (BH - 8) / 2, Ui.TEXT);
        }
        String user = Minecraft.getInstance().getUser().getName();
        g.drawString(this.font, Lang.t("Angemeldet als ", "Signed in as ") + user, 8, this.height - 14, Ui.TEXT, true);
        if (!SkinUpload.message.isEmpty()) {
            int mw = this.font.width(SkinUpload.message) + 16;
            Ui.round(g, (this.width - mw) / 2.0F, 4, mw, 16, 8, 0xC8140F1F);
            Ui.centered(g, SkinUpload.message, this.width / 2, 8, Ui.TEXT);
        }
        String version = "Minecraft 1.21.11";
        g.drawString(this.font, version, this.width - this.font.width(version) - 8, this.height - 14, Ui.TEXT, true);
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
