package de.nxclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/** Shader aussuchen. Das Fenster ist schmal und der Rest bleibt frei, damit man den Shader sofort sieht. */
public class ShaderScreen extends Screen {
    private static final int W = 206;
    private static final int HEAD = 28;
    private static final int TITLE = 18;
    private static final int ROW = 26;
    private static final int STEP = 29;
    private static final int[] LOAD = {0xFF6BE675, 0xFFFFD34D, 0xFFFF7A6B};

    private static double scroll;
    private static double scrollTarget;
    private final Screen parent;
    private long lastFrame = System.nanoTime();

    public ShaderScreen(Screen parent) {
        super(Component.literal("Nx Shader"));
        this.parent = parent;
    }

    private int left() {
        return this.width - W - 8;
    }

    private int listY() {
        return 8 + HEAD;
    }

    private int listH() {
        return this.height - 16 - HEAD - foot();
    }

    /** Unten steht eine Meldung, wenn es eine gibt. */
    private int foot() {
        return note().isEmpty() ? 6 : 34;
    }

    private static String note() {
        if (!ShaderPacks.message().isEmpty()) {
            return ShaderPacks.message();
        }
        if (Minecraft.getInstance().level == null) {
            return Lang.t("Geh in eine Welt, dann siehst du den Shader sofort.", "Join a world to see the shader right away.");
        }
        return ShaderPacks.irisLoaded() ? "" : Lang.t("Packs laden beim ersten Mal auch Iris und Sodium von Modrinth.",
                "Packs also download Iris and Sodium from Modrinth the first time.");
    }

    /** Oberkante einer Zeile in der Liste. Zuerst die Nx-Shader, dann eine Überschrift, dann die Packs. */
    private static int rowY(int i) {
        return TITLE + i * STEP + (i >= Shaders.LOOKS.size() ? TITLE + 4 : 0);
    }

    private static int count() {
        return Shaders.LOOKS.size() + ShaderPacks.PACKS.size();
    }

    private int maxScroll() {
        return Math.max(0, rowY(count() - 1) + ROW - listH());
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        if (Minecraft.getInstance().level == null) {
            Ui.landscape(g, this.width, this.height, 0, 0);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        float seconds = Math.min(0.1F, (now - this.lastFrame) / 1.0e9F);
        this.lastFrame = now;
        scrollTarget = Math.clamp(scrollTarget, 0.0, (double) maxScroll());
        scroll = Math.clamp(scroll + (scrollTarget - scroll) * Math.min(1, seconds * 16), 0.0, (double) maxScroll());

        int x = left();
        Ui.panel(g, x, 8, W, this.height - 16);
        g.drawString(this.font, "Shader", x + 10, 18, Ui.TEXT, true);
        String label = Lang.t("Qualität: ", "Quality: ") + Shaders.qualityName();
        int qw = this.font.width(label) + 14;
        Ui.button(g, label, x + W - 8 - qw, 14, qw, 16, Ui.inside(mouseX, mouseY, x + W - 8 - qw, 14, qw, 16));

        int ly = listY();
        boolean inList = Ui.inside(mouseX, mouseY, x, ly, W, listH());
        g.enableScissor(x + 6, ly, x + W - 6, ly + listH());
        int from = ly - (int) scroll;
        g.drawString(this.font, Lang.t("Nx-Shader", "Nx shaders"), x + 10, from + 4, Ui.ACCENT, true);
        int second = from + rowY(Shaders.LOOKS.size()) - TITLE;
        g.drawString(this.font, Lang.t("Große Packs", "Big packs"), x + 10, second + 4, Ui.ACCENT, true);
        for (int i = 0; i < count(); i++) {
            int y = from + rowY(i);
            if (y + ROW < ly || y > ly + listH()) {
                continue;
            }
            boolean hover = inList && Ui.inside(mouseX, mouseY, x + 8, y, W - 20, ROW);
            if (i < Shaders.LOOKS.size()) {
                Shaders.Look look = Shaders.LOOKS.get(i);
                row(g, x + 8, y, look.title(), look.info(), Shaders.isOn(look), hover);
                Ui.toggle(g, x + W - 40, y + 7, Shaders.isOn(look));
            } else {
                ShaderPacks.Pack pack = ShaderPacks.PACKS.get(i - Shaders.LOOKS.size());
                boolean on = ShaderPacks.isOn(pack);
                row(g, x + 8, y, pack.title(), pack.info(), on, hover);
                // Farbiger Punkt: wie viel Leistung das Pack kostet.
                Ui.round(g, x + 10 + this.font.width(Music.fit(this.font, pack.info(), 130)) + 9, y + 16, 5, 5, 2.5F, LOAD[pack.load()]);
                if (ShaderPacks.installed(pack)) {
                    Ui.toggle(g, x + W - 40, y + 7, on);
                } else {
                    String text = Lang.t("Holen", "Get");
                    int w = this.font.width(text) + 10;
                    Ui.round(g, x + W - 18 - w, y + 6, w, 14, 6, ShaderPacks.busy() ? Ui.OFF : hover ? Ui.ACCENT : Ui.ACCENT_DARK);
                    g.drawString(this.font, text, x + W - 13 - w, y + 9, Ui.TEXT, true);
                }
            }
        }
        g.disableScissor();
        int max = maxScroll();
        if (max > 0) {
            int bar = Math.max(16, listH() * listH() / (listH() + max));
            Ui.scrollbar(g, x + W - 8, ly, 3, listH(), (float) ((listH() - bar) * scroll / max), bar, false);
        }
        if (!note().isEmpty()) {
            List<FormattedCharSequence> lines = this.font.split(Component.literal(note()), W - 20);
            for (int i = 0; i < Math.min(2, lines.size()); i++) {
                g.drawString(this.font, lines.get(i), x + 10, this.height - 8 - foot() + 8 + i * 11, Ui.TEXT, false);
            }
        }
        if (inList && mouseY > second + TITLE && mouseX > x) {
            legend(g, x);
        }
    }

    /** Kleine Erklärung zu den Punkten, links neben dem Fenster. */
    private void legend(GuiGraphics g, int x) {
        String[] names = {Lang.t("leicht", "light"), Lang.t("mittel", "medium"), Lang.t("schwer", "heavy")};
        Ui.panel(g, x - 78, this.height - 62, 70, 54);
        g.drawString(this.font, Lang.t("Für den PC:", "For your PC:"), x - 72, this.height - 56, Ui.MUTED, false);
        for (int i = 0; i < 3; i++) {
            Ui.round(g, x - 72, this.height - 43 + i * 11, 5, 5, 2.5F, LOAD[i]);
            g.drawString(this.font, names[i], x - 63, this.height - 44 + i * 11, Ui.TEXT, false);
        }
    }

    private void row(GuiGraphics g, int x, int y, String title, String info, boolean on, boolean hover) {
        Ui.card(g, x, y, W - 20, ROW, 7, on || hover ? Ui.ACCENT : Ui.LINE, on ? Ui.mix(Ui.ROW, Ui.ACCENT, 0.18F) : hover ? Ui.ROW_HOVER : Ui.ROW);
        g.drawString(this.font, Music.fit(this.font, title, 142), x + 8, y + 4, Ui.TEXT, false);
        g.drawString(this.font, Music.fit(this.font, info, 130), x + 8, y + 14, Ui.MUTED, false);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int qw = this.font.width(Lang.t("Qualität: ", "Quality: ") + Shaders.qualityName()) + 14;
        if (event.button() == 0 && Ui.inside(event.x(), event.y(), left() + W - 8 - qw, 14, qw, 16)) {
            Shaders.nextQuality();
            Ui.click();
            return true;
        }
        if (event.button() != 0 || !Ui.inside(event.x(), event.y(), left(), listY(), W, listH())) {
            return false;
        }
        for (int i = 0; i < count(); i++) {
            if (!Ui.inside(event.x(), event.y(), left() + 8, listY() - (int) scroll + rowY(i), W - 20, ROW)) {
                continue;
            }
            Ui.click();
            if (i < Shaders.LOOKS.size()) {
                Shaders.toggle(Shaders.LOOKS.get(i));
            } else {
                ShaderPacks.click(ShaderPacks.PACKS.get(i - Shaders.LOOKS.size()));
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double dx, double dy) {
        scrollTarget = Math.clamp(scrollTarget - dy * STEP * 1.5, 0.0, (double) maxScroll());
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
