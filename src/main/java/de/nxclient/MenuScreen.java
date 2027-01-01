package de.nxclient;

import de.nxclient.cosmetic.CosmeticsScreen;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Das Client-Menü (rechte Umschalttaste): links die Bereiche, rechts alle Funktionen mit Suche zum Scrollen. */
public class MenuScreen extends Screen {
    private static final int SIDE = 88;
    private static final int GAP = 6;
    private static final int LOGO = 24;
    private static final int STEP = 16;
    private static final int BAR = 30;
    private static final int ROW = 26;
    private static final int ROW_GAP = 3;
    private static final int HEAD = 16;
    /** Breite vom Feld mit dem Schalter. */
    private static final int SWITCH = 34;
    private static final int LINE = Ui.LINE;
    private static final Identifier LOGO_IMAGE = NxClient.id("textures/gui/logo.png");
    private static final Map<Module, ItemStack> ICONS = new EnumMap<>(Module.class);

    /** null = alle Bereiche. */
    private static Module.Category tab;
    private static double scroll;
    private static double scrollTarget;

    private final Screen parent;
    private EditBox box;
    private String search = "";
    private boolean dragging;
    private long lastFrame = System.nanoTime();
    /** Weiche Bewegungen: Schalter, Zeile unter der Maus, Markierung links und das Aufgehen vom Fenster. */
    private final Map<Module, Float> switches = new EnumMap<>(Module.class);
    private final Map<Module, Float> glows = new EnumMap<>(Module.class);
    private float mark = -1;
    private float opened;
    private float seconds;

    /** Eine Zeile der Liste: Funktion oder (module = null) Überschrift. y zählt ab dem Anfang der Liste. */
    private record Entry(Module module, Module.Category category, int y) {
    }

    public MenuScreen(Screen parent) {
        super(Component.literal("Nx Client"));
        this.parent = parent;
    }

    // ---------- Maße ----------

    private int w() {
        return Math.min(this.width - 12, 520);
    }

    private int h() {
        return Math.min(this.height - 12, 340);
    }

    private int left() {
        return (this.width - w()) / 2;
    }

    private int top() {
        return (this.height - h()) / 2;
    }

    private int panelX() {
        return left() + SIDE + GAP;
    }

    private int listX() {
        return panelX() + 8;
    }

    private int listY() {
        return top() + BAR;
    }

    private int listW() {
        return left() + w() - 14 - listX();
    }

    private int listH() {
        return top() + h() - 6 - listY();
    }

    private int hudW() {
        return this.font.width(hudLabel()) + 16;
    }

    private int hudX() {
        return left() + w() - 8 - hudW();
    }

    private int maxScroll(List<Entry> entries) {
        if (entries.isEmpty()) {
            return 0;
        }
        return Math.max(0, entries.get(entries.size() - 1).y() + ROW - listH());
    }

    // ---------- Inhalt ----------

    private static String hudLabel() {
        return Lang.t("HUD ordnen", "Edit HUD");
    }

    /** Die Suche geht immer durch alle Bereiche. */
    private List<Entry> entries() {
        String wanted = this.search.trim().toLowerCase(Locale.ROOT);
        List<Entry> out = new ArrayList<>();
        int y = 0;
        for (Module.Category c : Module.Category.values()) {
            if (wanted.isEmpty() && tab != null && tab != c) {
                continue;
            }
            boolean first = true;
            for (Module m : Module.values()) {
                if (m.category != c || !wanted.isEmpty()
                        && !(m.title() + " " + m.info()).toLowerCase(Locale.ROOT).contains(wanted)) {
                    continue;
                }
                if (first) {
                    out.add(new Entry(null, c, y));
                    y += HEAD;
                    first = false;
                }
                out.add(new Entry(m, c, y));
                y += ROW + ROW_GAP;
            }
            y += first ? 0 : 4;
        }
        return out;
    }

    private static String hint(Module.Category c) {
        return c.solo ? Lang.t("Nur in deiner eigenen Welt", "Only in your own world")
                : c == Module.Category.PARTICLES ? Lang.t("An = sichtbar", "On = visible") : "";
    }

    private static ItemStack icon(Module module) {
        return ICONS.computeIfAbsent(module, m -> new ItemStack(item(m)));
    }

    private static Item item(Module m) {
        return switch (m) {
            case FPS -> Items.CLOCK;
            case COORDS -> Items.COMPASS;
            case PING -> Items.REPEATER;
            case KEYS -> Items.TRIPWIRE_HOOK;
            case ARMOR -> Items.DIAMOND_CHESTPLATE;
            case POTIONS -> Items.POTION;
            case TOTEMS, P_TOTEM_ITEM -> Items.TOTEM_OF_UNDYING;
            case MUSIC -> Items.MUSIC_DISC_CAT;
            case INVENTORY -> Items.CHEST;
            case ZOOM -> Items.SPYGLASS;
            case FULLBRIGHT -> Items.LANTERN;
            case TITLE -> Items.PAINTING;
            case NO_SHAKE -> Items.END_CRYSTAL;
            case LOW_FIRE -> Items.FIRE_CHARGE;
            case HITBOX -> Items.MACE;
            case CROSSHAIR -> Items.TARGET;
            case DANCE -> Items.JUKEBOX;
            case SHULKER -> Items.PURPLE_SHULKER_BOX;
            case P_TOTEM -> Items.GLOWSTONE_DUST;
            case P_ROCKET -> Items.FIREWORK_ROCKET;
            case P_EXPLOSION -> Items.TNT;
            case P_HIT -> Items.DIAMOND_SWORD;
            case P_POTION -> Items.DRAGON_BREATH;
            case FLY -> Items.ELYTRA;
            case SPEED -> Items.SUGAR;
            case JUMP -> Items.RABBIT_FOOT;
            case NOFALL -> Items.FEATHER;
            case GOD -> Items.ENCHANTED_GOLDEN_APPLE;
            case REACH -> Items.DIAMOND_SPEAR;
            case MACE -> Items.COBWEB;
            case BREAK -> Items.DIAMOND_PICKAXE;
            case HOPPER -> Items.HOPPER;
            case GROWTH -> Items.WHEAT;
            case CHUNKS -> Items.GLASS;
            case HITBOXES -> Items.ARMOR_STAND;
            case HEARTS -> Items.APPLE;
            case SMALL_ITEMS -> Items.STICK;
            case BLOCKS -> Items.ANCIENT_DEBRIS;
        };
    }

    /** Module mit eigener Taste. */
    private static KeyMapping key(Module m) {
        return m == Module.ZOOM ? Keys.zoom : m == Module.DANCE ? Keys.dance : null;
    }

    /** Text im Feld neben dem Schalter oder null. */
    private static String extra(Module m) {
        return key(m) != null ? Keys.label(key(m)) : m == Module.CROSSHAIR ? Lang.t("Ändern", "Edit")
                : m == Module.MUSIC ? Music.placeName() : m == Module.HOPPER ? HopperSpeed.label()
                : m == Module.GROWTH ? Lang.t("Liste", "List")
                : m == Module.CHUNKS || m == Module.HITBOXES ? Lang.t("Farbe", "Color")
                : m == Module.SMALL_ITEMS ? Lang.t("Größe", "Size")
                : m == Module.BLOCKS ? Lang.t("Liste", "List") : null;
    }

    @Override
    protected void init() {
        this.box = new EditBox(this.font, listX() + 7, top() + 11, hudX() - 20 - listX(), 12, Component.literal("Suche"));
        // Das runde Feld dahinter wird selbst gezeichnet.
        this.box.setBordered(false);
        this.box.setHint(Component.literal(Lang.t("Suchen...", "Search...")));
        this.box.setValue(this.search);
        this.box.setResponder(text -> {
            this.search = text;
            scrollTarget = 0;
        });
        this.addRenderableWidget(this.box);
    }

    // ---------- Zeichnen ----------

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        if (Minecraft.getInstance().level != null) {
            this.renderBlurredBackground(g);
        }
        Ui.backdrop(g, this.width, this.height);
    }

    /** Bewegt einen Wert ein Stück zum Ziel. */
    private float ease(float value, float goal, float speed) {
        float next = value + (goal - value) * (1 - (float) Math.exp(-this.seconds * speed));
        return Math.abs(goal - next) < 0.004F ? goal : next;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        this.seconds = Math.min(0.1F, (now - this.lastFrame) / 1.0e9F);
        this.opened = ease(this.opened, 1, 11);
        this.lastFrame = now;
        List<Entry> entries = entries();
        int max = maxScroll(entries);
        scrollTarget = Math.clamp(scrollTarget, 0.0, (double) max);
        scroll = Math.clamp(scroll + (scrollTarget - scroll) * Math.min(1.0F, this.seconds * 16), 0.0, (double) max);

        g.pose().pushMatrix();
        g.pose().translate(0, (1 - this.opened) * 14);
        sidebar(g, mouseX, mouseY);

        int px = panelX();
        Ui.panel(g, px, top(), left() + w() - px, h());
        Ui.card(g, listX(), top() + 7, hudX() - 6 - listX(), 16, 6, this.box.isFocused() ? Ui.ACCENT : LINE, 0xFF0C0912);
        boolean hudHover = Ui.inside(mouseX, mouseY, hudX(), top() + 7, hudW(), 16);
        Ui.round(g, hudX(), top() + 7, hudW(), 16, 6, hudHover ? Ui.mix(Ui.ACCENT, 0xFFFFFFFF, 0.18F) : Ui.ACCENT);
        Ui.centered(g, hudLabel(), hudX() + hudW() / 2, top() + 11, Ui.TEXT);

        int lx = listX();
        int ly = listY();
        if (entries.isEmpty()) {
            Ui.centered(g, Lang.t("Nichts gefunden", "Nothing found"), lx + listW() / 2, ly + 30, Ui.MUTED);
        }
        boolean inList = Ui.inside(mouseX, mouseY, lx, ly, listW(), listH());
        g.enableScissor(lx, ly, lx + listW(), ly + listH());
        for (Entry e : entries) {
            int y = ly + e.y() - (int) scroll;
            if (y + ROW < ly || y > ly + listH()) {
                continue;
            }
            if (e.module() == null) {
                g.drawString(this.font, e.category().title(), lx + 1, y + 4, Ui.ACCENT, true);
                String hint = hint(e.category());
                g.drawString(this.font, hint, lx + listW() - this.font.width(hint) - 1, y + 4, Ui.MUTED, false);
            } else {
                row(g, e.module(), lx, y, inList ? mouseX : -1, mouseY);
            }
        }
        g.disableScissor();
        if (max > 0) {
            int bx = lx + listW() + 4;
            int bar = barHeight(max);
            int by = ly + (int) ((listH() - bar) * scroll / max);
            Ui.scrollbar(g, bx, ly, 4, listH(), by - ly, bar, this.dragging);
        }
        super.render(g, mouseX, mouseY, delta);
        g.pose().popMatrix();
    }

    private int barHeight(int max) {
        return Math.max(16, listH() * listH() / (listH() + max));
    }

    private void row(GuiGraphics g, Module m, int x, int y, int mouseX, int mouseY) {
        int w = listW();
        boolean hover = Ui.inside(mouseX, mouseY, x, y, w, ROW);
        float glow = ease(this.glows.getOrDefault(m, 0.0F), hover ? 1 : 0, 18);
        float on = ease(this.switches.getOrDefault(m, m.enabled ? 1.0F : 0.0F), m.enabled ? 1 : 0, 16);
        this.glows.put(m, glow);
        this.switches.put(m, on);
        Ui.card(g, x, y, w, ROW, 7, Ui.mix(Ui.mix(LINE, Ui.ACCENT, on * 0.35F), Ui.ACCENT, glow),
                Ui.mix(Ui.mix(Ui.ROW, Ui.ACCENT, on * 0.07F), Ui.ROW_HOVER, glow));
        g.renderItem(icon(m), x + 7, y + 5);
        int sx = x + w - SWITCH;
        Ui.toggle(g, sx + 6, y + 7, on);
        int end = sx - 4;
        String label = extra(m);
        if (label != null) {
            int bx = extraX(m);
            int bw = this.font.width(label) + 12;
            Keys.draw(g, label, bx, y + 6, bw, Ui.inside(mouseX, mouseY, bx, y + 6, bw, 14), Keys.isWaiting(key(m)));
            end = bx - 4;
        }
        int tx = x + 29;
        g.drawString(this.font, m.title(), tx, y + 4, Ui.TEXT, false);
        g.drawString(this.font, Music.fit(this.font, m.info(), end - tx), tx, y + 14, Ui.MUTED, false);
    }

    /** Linke Kante vom Feld neben dem Schalter. */
    private int extraX(Module m) {
        return listX() + listW() - SWITCH - 5 - (this.font.width(extra(m)) + 12);
    }

    /** Knopfhöhe links, schrumpft bei kleinem Fenster, damit immer alle Einträge passen. */
    private int step() {
        return Math.clamp((h() - 44) / sideCount(), 11, STEP);
    }

    /** Oberkante der Einträge links: 0 = Alle, 1 bis 6 = Bereiche, danach mit Abstand die fünf Fenster. */
    private int sideY(int i) {
        return top() + LOGO + 5 + i * step() + (i > Module.Category.values().length ? 8 : 0);
    }

    private static String sideName(int i) {
        int count = Module.Category.values().length;
        return i == 0 ? Lang.t("Alle", "All") : i <= count ? Module.Category.values()[i - 1].title()
                : i == count + 1 ? Lang.t("Farben", "Colors") : i == count + 2 ? Lang.t("Fadenkreuz", "Crosshair")
                : i == count + 3 ? "Shader" : i == count + 4 ? Lang.t("Kosmetik", "Cosmetics") : i == count + 5 ? Lang.t("UI-Farbe", "UI color") : i == count + 6 ? Lang.t("Totem", "Totem") : Lang.t("Pakete", "Packs");
    }

    private static int sideCount() {
        return Module.Category.values().length + 8;
    }

    private void sidebar(GuiGraphics g, int mouseX, int mouseY) {
        int x = left();
        int categories = Module.Category.values().length;
        g.blit(RenderPipelines.GUI_TEXTURED, LOGO_IMAGE, x + 6, top() - 1, 0, 0, 42, 22, 608, 320, 608, 320, Ui.mix(Ui.ACCENT, 0xFFFFFFFF, 0.25F));
        g.drawString(this.font, "Client", x + 50, top() + 7, Ui.TEXT, true);
        Ui.panel(g, x, top() + LOGO, SIDE, sideY(sideCount() - 1) + step() + 3 - top() - LOGO);
        g.fill(x + 10, sideY(categories + 1) - 5, x + SIDE - 10, sideY(categories + 1) - 4, LINE);
        // Die Markierung gleitet zum ausgesuchten Bereich.
        int goal = sideY(tab == null ? 0 : tab.ordinal() + 1);
        this.mark = this.mark < 0 ? goal : ease(this.mark, goal, 18);
        if (this.search.isBlank()) {
            Ui.round(g, x + 4, this.mark, SIDE - 8, step() - 2, 6, Ui.ACCENT_DARK);
        }
        for (int i = 0; i < sideCount(); i++) {
            int y = sideY(i);
            boolean hover = Ui.inside(mouseX, mouseY, x + 4, y, SIDE - 8, step() - 2);
            if (i > categories) {
                Ui.button(g, sideName(i), x + 4, y, SIDE - 8, step() - 2, hover);
                continue;
            }
            Module.Category c = i == 0 ? null : Module.Category.values()[i - 1];
            boolean on = this.search.isBlank() && c == tab;
            if (hover && !on) {
                Ui.round(g, x + 4, y, SIDE - 8, step() - 2, 6, Ui.ROW_HOVER);
            }
            g.drawString(this.font, sideName(i), x + 9, y + 3, on || hover ? Ui.TEXT : Ui.MUTED, false);
            // Rechts steht, wie viele Funktionen gerade an sind.
            int count = 0;
            for (Module m : Module.values()) {
                count += m.enabled && (c == null || m.category == c) ? 1 : 0;
            }
            String text = String.valueOf(count);
            g.drawString(this.font, text, x + SIDE - 8 - this.font.width(text), y + 3,
                    on ? Ui.TEXT : count > 0 ? Ui.ACCENT : Ui.OFF, false);
        }
    }

    // ---------- Eingaben ----------

    @Override
    public boolean keyPressed(KeyEvent event) {
        return Keys.pressed(event) || super.keyPressed(event);
    }

    @Override
    public void removed() {
        Keys.cancel();
    }

    private static void open(Screen screen) {
        Ui.click();
        Minecraft.getInstance().setScreen(screen);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (Keys.pressed(event) || super.mouseClicked(event, doubleClick)) {
            return true;
        }
        this.clearFocus();
        if (event.button() != 0) {
            return false;
        }
        double mx = event.x();
        double my = event.y();
        if (Ui.inside(mx, my, listX(), top() + 7, hudX() - 6 - listX(), 16)) {
            this.setFocused(this.box);
            return true;
        }
        int categories = Module.Category.values().length;
        for (int i = 0; i < sideCount(); i++) {
            if (!Ui.inside(mx, my, left() + 4, sideY(i), SIDE - 8, step() - 2)) {
                continue;
            }
            if (i > categories) {
                open(i == categories + 1 ? new PaintScreen(this)
                        : i == categories + 2 ? new CrosshairScreen(this)
                        : i == categories + 3 ? new ShaderScreen(this)
                        : i == categories + 4 ? new CosmeticsScreen(this)
                        : i == categories + 5 ? new UiColorScreen(this)
                        : i == categories + 6 ? new TotemEditorScreen(this) : new PacksScreen(this));
                return true;
            }
            tab = i == 0 ? null : Module.Category.values()[i - 1];
            this.box.setValue("");
            scroll = scrollTarget = 0;
            Ui.click();
            return true;
        }
        if (Ui.inside(mx, my, hudX(), top() + 7, hudW(), 16)) {
            open(new HudEditorScreen(this));
            return true;
        }
        if (Ui.inside(mx, my, listX() + listW() + 2, listY(), 10, listH())) {
            this.dragging = true;
            dragTo(my);
            return true;
        }
        if (!Ui.inside(mx, my, listX(), listY(), listW(), listH())) {
            return false;
        }
        for (Entry e : entries()) {
            if (e.module() != null && Ui.inside(mx, my, listX(), listY() + e.y() - (int) scroll, listW(), ROW)) {
                clicked(e.module(), mx);
                return true;
            }
        }
        return false;
    }

    private void clicked(Module m, double mx) {
        boolean onSwitch = mx >= listX() + listW() - SWITCH;
        if (m == Module.CROSSHAIR && !onSwitch) {
            // Die ganze Zeile öffnet das Fadenkreuz-Menü, nur der Schalter schaltet.
            open(new CrosshairScreen(this));
            return;
        }
        boolean onExtra = !onSwitch && extra(m) != null && mx >= extraX(m);
        if (onExtra && m == Module.MUSIC) {
            Music.place = (Music.place + 1) % 3;
            Config.save();
        } else if (onExtra && m == Module.HOPPER) {
            Ui.click();
            Minecraft.getInstance().setScreen(new HopperScreen(this));
        } else if (onExtra && m == Module.GROWTH) {
            Ui.click();
            Minecraft.getInstance().setScreen(new GrowthScreen(this));
        } else if (onExtra && m == Module.CHUNKS) {
            Ui.click();
            Minecraft.getInstance().setScreen(new ColorScreen(this, Lang.t("Chunk-Grenzen", "Chunk borders"),
                    Overlays::chunkColor, Overlays::setChunkColor));
        } else if (onExtra && m == Module.HITBOXES) {
            Ui.click();
            Minecraft.getInstance().setScreen(new ColorScreen(this, Lang.t("Hitboxen", "Hitboxes"),
                    Overlays::hitboxColor, Overlays::setHitboxColor));
        } else if (onExtra && m == Module.SMALL_ITEMS) {
            Ui.click();
            Minecraft.getInstance().setScreen(new SmallItemsScreen(this));
        } else if (onExtra && m == Module.BLOCKS) {
            Ui.click();
            Minecraft.getInstance().setScreen(new BlockEspScreen(this));
        } else if (onExtra) {
            Keys.choose(key(m));
        } else {
            m.enabled = !m.enabled;
            Config.save();
        }
        Ui.click();
    }

    /** Schiebt die Liste so, dass die Mitte vom Balken an der Maus ist. */
    private void dragTo(double my) {
        int max = maxScroll(entries());
        int bar = barHeight(max);
        if (max > 0) {
            scroll = scrollTarget = Math.clamp((my - listY() - bar / 2.0) / (listH() - bar), 0.0, 1.0) * max;
        }
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (this.dragging) {
            dragTo(event.y());
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        this.dragging = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double dx, double dy) {
        scrollTarget = Math.clamp(scrollTarget - dy * (ROW + ROW_GAP) * 1.5, 0.0, (double) maxScroll(entries()));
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
