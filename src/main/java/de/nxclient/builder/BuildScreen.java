package de.nxclient.builder;

import de.nxclient.Keys;
import de.nxclient.Lang;
import de.nxclient.Music;
import de.nxclient.NxClient;
import de.nxclient.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Baupläne aussuchen: oben die fertigen, darunter eigene Dateien. */
public class BuildScreen extends Screen {
    private static final int W = 236;
    private static final int HEAD = 28;
    private static final int TITLE = 18;
    private static final int ROW = 26;
    private static final int STEP = 29;
    private static final int FOOT = 60;

    private static double scroll;
    private static double scrollTarget;
    private final Screen parent;
    private List<Path> files = PlanFiles.list();
    private boolean loading;
    private long lastFrame = System.nanoTime();

    public BuildScreen(Screen parent) {
        super(Component.literal("Nx Auto-Builder"));
        this.parent = parent;
    }

    private int left() {
        return (this.width - W) / 2;
    }

    private int listY() {
        return 8 + HEAD;
    }

    private int listH() {
        return this.height - 16 - HEAD - FOOT;
    }

    private static int own() {
        return Blueprints.ALL.size();
    }

    private int count() {
        return own() + this.files.size();
    }

    private static int rowY(int i) {
        return TITLE + i * STEP + (i >= own() ? TITLE + 4 : 0);
    }

    private int maxScroll() {
        // Ohne eigene Dateien steht an der Stelle ein Hinweis.
        return Math.max(0, rowY(Math.max(count() - 1, own())) + ROW - listH());
    }

    private static ItemStack icon(int i) {
        Item item = i >= own() ? Items.FILLED_MAP : switch (Blueprints.ALL.get(i).id()) {
            case "house" -> Items.OAK_DOOR;
            case "villa" -> Items.QUARTZ_BLOCK;
            case "mansion" -> Items.DIAMOND_BLOCK;
            case "estate" -> Items.NETHER_STAR;
            case "palace" -> Items.BEACON;
            case "tower" -> Items.STONE_BRICKS;
            case "arena" -> Items.NETHERITE_SWORD;
            case "fountain" -> Items.WATER_BUCKET;
            case "bridge" -> Items.STONE_BRICK_WALL;
            case "farm" -> Items.WHEAT;
            default -> Items.CHERRY_SAPLING;
        };
        return new ItemStack(item);
    }

    private static String title(Blueprints.Entry e) {
        return Lang.t(e.de(), e.en());
    }

    /** Die vier Knöpfe unten: 0 Tempo, 1 Platz räumen, 2 Rückgängig oder Stopp, 3 Ordner. */
    private static String button(int i) {
        return switch (i) {
            case 0 -> Lang.t("Tempo: ", "Speed: ") + AutoBuilder.speedName();
            case 1 -> Lang.t("Platz räumen: ", "Clear space: ") + (AutoBuilder.clear ? Lang.t("An", "On") : Lang.t("Aus", "Off"));
            case 2 -> AutoBuilder.running() ? Lang.t("Stopp", "Stop") + " (" + AutoBuilder.percent() + " %)"
                    : Lang.t("Rückgängig", "Undo") + " (" + AutoBuilder.undoCount() + ")";
            default -> Lang.t("Ordner öffnen", "Open folder");
        };
    }

    private int buttonX(int i) {
        return left() + 8 + i % 2 * 111;
    }

    private int buttonY(int i) {
        return this.height - 8 - FOOT + 18 + i / 2 * 19;
    }

    private int keyW() {
        return this.font.width(Keys.label(Keys.build)) + 12;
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
        long now = System.nanoTime();
        float seconds = Math.min(0.1F, (now - this.lastFrame) / 1.0e9F);
        this.lastFrame = now;
        int max = maxScroll();
        scrollTarget = Math.clamp(scrollTarget, 0.0, (double) max);
        scroll = Math.clamp(scroll + (scrollTarget - scroll) * Math.min(1, seconds * 16), 0.0, (double) max);

        int x = left();
        Ui.panel(g, x, 8, W, this.height - 16);
        g.drawString(this.font, "Auto-Builder", x + 10, 18, Ui.TEXT, true);
        int kx = x + W - 8 - keyW();
        Keys.draw(g, Keys.label(Keys.build), kx, 15, keyW(), Ui.inside(mouseX, mouseY, kx, 15, keyW(), 14), Keys.isWaiting(Keys.build));

        int ly = listY();
        boolean inList = Ui.inside(mouseX, mouseY, x, ly, W, listH());
        int from = ly - (int) scroll;
        g.enableScissor(x + 6, ly, x + W - 6, ly + listH());
        g.drawString(this.font, Lang.t("Fertige Baupläne", "Ready-made plans"), x + 10, from + 4, Ui.ACCENT, true);
        g.drawString(this.font, Lang.t("Deine Dateien", "Your files"), x + 10, from + rowY(own()) - TITLE + 4, Ui.ACCENT, true);
        if (this.files.isEmpty()) {
            g.drawString(this.font, Lang.t("Zieh .litematic, .schem oder", "Drag .litematic, .schem or"), x + 10, from + rowY(own()) + 2, Ui.MUTED, false);
            g.drawString(this.font, Lang.t(".nbt hier ins Fenster.", ".nbt files into this window."), x + 10, from + rowY(own()) + 13, Ui.MUTED, false);
        }
        for (int i = 0; i < count(); i++) {
            int y = from + rowY(i);
            if (y + ROW < ly || y > ly + listH()) {
                continue;
            }
            boolean hover = inList && Ui.inside(mouseX, mouseY, x + 8, y, W - 20, ROW);
            Ui.card(g, x + 8, y, W - 20, ROW, 7, hover ? Ui.ACCENT : Ui.LINE, hover ? Ui.ROW_HOVER : Ui.ROW);
            g.renderItem(icon(i), x + 15, y + 5);
            String name = i < own() ? title(Blueprints.ALL.get(i)) : PlanFiles.title(this.files.get(i - own()));
            String info = i < own() ? Lang.t(Blueprints.ALL.get(i).infoDe(), Blueprints.ALL.get(i).infoEn())
                    : this.files.get(i - own()).getFileName().toString();
            g.drawString(this.font, Music.fit(this.font, name, W - 60), x + 37, y + 4, Ui.TEXT, false);
            g.drawString(this.font, Music.fit(this.font, info, W - 60), x + 37, y + 14, Ui.MUTED, false);
        }
        g.disableScissor();
        if (max > 0) {
            int bar = Math.max(16, listH() * listH() / (listH() + max));
            Ui.scrollbar(g, x + W - 8, ly, 3, listH(), (float) ((listH() - bar) * scroll / max), bar, false);
        }
        String note = AutoBuilder.note();
        if (note.isEmpty()) {
            note = AutoBuilder.allowed() ? Lang.t("Such dir einen Bauplan aus.", "Pick a plan.")
                    : Lang.t("Geht nur in deiner eigenen Welt.", "Only works in your own world.");
        }
        g.drawString(this.font, Music.fit(this.font, note, W - 20), x + 10, buttonY(0) - 13, Ui.TEXT, false);
        for (int i = 0; i < 4; i++) {
            Ui.button(g, button(i), buttonX(i), buttonY(i), 109, 16, Ui.inside(mouseX, mouseY, buttonX(i), buttonY(i), 109, 16));
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (Keys.pressed(event)) {
            return true;
        }
        if (event.button() != 0) {
            return false;
        }
        double mx = event.x();
        double my = event.y();
        if (Ui.inside(mx, my, left() + W - 8 - keyW(), 15, keyW(), 14)) {
            Keys.choose(Keys.build);
            Ui.click();
            return true;
        }
        for (int i = 0; i < 4; i++) {
            if (Ui.inside(mx, my, buttonX(i), buttonY(i), 109, 16)) {
                Ui.click();
                press(i);
                return true;
            }
        }
        if (!Ui.inside(mx, my, left(), listY(), W, listH())) {
            return false;
        }
        for (int i = 0; i < count(); i++) {
            if (Ui.inside(mx, my, left() + 8, listY() - (int) scroll + rowY(i), W - 20, ROW)) {
                Ui.click();
                choose(i);
                return true;
            }
        }
        return false;
    }

    private static void press(int i) {
        switch (i) {
            case 0 -> AutoBuilder.nextSpeed();
            case 1 -> AutoBuilder.toggleClear();
            case 2 -> {
                if (AutoBuilder.running()) {
                    AutoBuilder.stop();
                } else {
                    AutoBuilder.undo();
                }
            }
            default -> Util.getPlatform().openPath(PlanFiles.FOLDER);
        }
    }

    /** Lädt im Hintergrund, damit das Spiel bei riesigen Bauplänen nicht hängt. */
    private void choose(int i) {
        if (this.loading || !AutoBuilder.ready()) {
            return;
        }
        this.loading = true;
        AutoBuilder.say(Lang.t("Bauplan wird geladen...", "Loading plan..."));
        Path file = i < own() ? null : this.files.get(i - own());
        CompletableFuture.supplyAsync(() -> file == null ? Plan.of(Blueprints.ALL.get(i), title(Blueprints.ALL.get(i))) : PlanFiles.load(file))
                .whenCompleteAsync((plan, error) -> {
                    this.loading = false;
                    if (error != null) {
                        NxClient.LOGGER.warn("Bauplan konnte nicht geladen werden", error);
                        AutoBuilder.say(Lang.t("Dafür reicht der Arbeitsspeicher nicht. Stell im Launcher mehr ein.",
                                "Not enough memory. Give the game more in the launcher."));
                    } else if (Minecraft.getInstance().screen == this && AutoBuilder.select(plan)) {
                        Minecraft.getInstance().setScreen(null);
                    }
                }, Minecraft.getInstance());
    }

    /** Dateien aus dem Explorer ins Fenster ziehen. */
    @Override
    public void onFilesDrop(List<Path> dropped) {
        int added = PlanFiles.add(dropped);
        this.files = PlanFiles.list();
        if (added > 0) {
            scrollTarget = maxScroll();
        }
        AutoBuilder.say(added > 0 ? Lang.t("Bauplan hinzugefügt", "Plan added")
                : Lang.t("Nur .litematic, .schem und .nbt gehen.", "Only .litematic, .schem and .nbt work."));
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return Keys.pressed(event) || super.keyPressed(event);
    }

    @Override
    public void removed() {
        Keys.cancel();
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
