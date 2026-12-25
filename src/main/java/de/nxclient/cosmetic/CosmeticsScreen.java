package de.nxclient.cosmetic;

import de.nxclient.Keys;
import de.nxclient.Lang;
import de.nxclient.Ui;
import de.nxclient.NxClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

/** Kosmetik aussuchen: links die Bereiche, in der Mitte große Kacheln, rechts die drehbare Figur. Alles kostenlos. */
public class CosmeticsScreen extends Screen {
    private static final int BAR = 26;
    private static final int SIDE = 78;
    private static final int TILE_H = 78;
    private static final int GAP = 6;
    /** Größe eines Feldes in hats.png und auras.png. */
    private static final int CELL = 96;
    private static final Identifier HATS = NxClient.id("textures/hats.png");
    private static final Identifier AURAS = NxClient.id("textures/auras.png");

    private static int tab;
    private static String search = "";
    /** Gewählte Farbe (Index in Look.COLORS) für die nächste Form. */
    private static int colorIndex;
    private final Screen parent;
    private String message = "";
    private EditBox searchBox;
    private double scroll;
    private double scrollTarget;
    /** Drehung der Figur in Grad, 0 = von vorne. */
    private float turn;
    private float turnTarget;
    private boolean dragging;
    private long lastFrame = System.nanoTime();

    public CosmeticsScreen(Screen parent) {
        super(Component.literal("Nx Kosmetik"));
        this.parent = parent;
        this.turn = this.turnTarget = startTurn();
    }

    // ---------- Maße ----------

    private int w() {
        return Math.min(this.width - 8, 500);
    }

    private int h() {
        return Math.min(this.height - 8, 300);
    }

    private int left() {
        return (this.width - w()) / 2;
    }

    private int top() {
        return (this.height - h()) / 2;
    }

    private int previewW() {
        return Math.clamp(w() / 4, 84, 124);
    }

    private int previewX() {
        return left() + w() - previewW();
    }

    private int listX() {
        return left() + SIDE + GAP;
    }

    private int listY() {
        return top() + BAR + 4;
    }

    private int listW() {
        return previewX() - GAP - listX();
    }

    private int listH() {
        return top() + h() - 4 - listY();
    }

    private int columns() {
        return Math.max(1, (listW() - 4 + GAP) / (92 + GAP));
    }

    private int tileW() {
        return (listW() - 4 - (columns() - 1) * GAP) / columns();
    }

    private int maxScroll() {
        int rows = (items().size() + columns() - 1) / columns();
        return Math.max(0, rows * (TILE_H + GAP) - GAP - listH());
    }

    private int tileX(int i) {
        return listX() + i % columns() * (tileW() + GAP);
    }

    private int tileY(int i) {
        return listY() + i / columns() * (TILE_H + GAP) - (int) this.scroll;
    }

    // ---------- Inhalt ----------

    private static String[] tabs() {
        return new String[]{"Capes", Lang.t("Flügel", "Wings"), Lang.t("Hüte", "Hats"), Lang.t("Auren", "Auras"),
                Lang.t("Tänze", "Dances")};
    }

    private static List<String> all(int tab) {
        return switch (tab) {
            case 0 -> Look.CAPES;
            case 1 -> Look.WINGS;
            case 2 -> Look.HATS;
            case 4 -> Dances.ALL;
            default -> Look.AURAS;
        };
    }

    /** Ohne Suche ist der erste Eintrag immer "nichts". */
    private static List<String> items() {
        List<String> items = new ArrayList<>();
        String wanted = search.trim().toLowerCase(Locale.ROOT);
        if (wanted.isEmpty()) {
            items.add("");
        }
        if (tab == 0 && Cosmetics.hasCustomCape()) {
            items.add(Look.CUSTOM);
        }
        items.addAll(tab == 0 || tab == 4 ? all(tab) : Look.shapesFor(tab));
        if (!wanted.isEmpty()) {
            items.removeIf(id -> !name(id).toLowerCase(Locale.ROOT).contains(wanted));
        }
        return items;
    }

    private static String current() {
        Look look = Cosmetics.own();
        return switch (tab) {
            case 0 -> look.cape();
            case 1 -> look.wings();
            case 2 -> look.hat();
            case 4 -> Dances.preview();
            default -> look.aura();
        };
    }

    private static void choose(String id) {
        if (tab == 4) {
            Dances.setPreview(id);
            return;
        }
        Look l = Cosmetics.own();
        Cosmetics.setOwn(switch (tab) {
            case 0 -> new Look(id, l.wings(), l.hat(), l.aura());
            case 1 -> new Look(l.cape(), id, l.hat(), l.aura());
            case 2 -> new Look(l.cape(), l.wings(), id, l.aura());
            default -> new Look(l.cape(), l.wings(), l.hat(), id);
        });
    }

    private static String name(String id) {
        if (id.isEmpty()) {
            return Lang.t("Nichts", "None");
        }
        if (tab == 4) {
            return Dances.name(id);
        }
        if (tab == 0) {
            return Look.CUSTOM.equals(id) ? Lang.t("Eigenes Cape", "Custom cape") : CapeAtlas.name(id);
        }
        String shape = switch (Look.shape(id)) {
            case "butterfly" -> Lang.t("Schmetterling", "Butterfly");
            case "fairy" -> Lang.t("Fee", "Fairy");
            case "dragon" -> Lang.t("Drache", "Dragon");
            case "angel" -> Lang.t("Engel", "Angel");
            case "crystal" -> Lang.t("Kristall", "Crystal");
            case "leaf" -> Lang.t("Blatt", "Leaf");
            case "phoenix" -> Lang.t("Phönix", "Phoenix");
            case "tech" -> "Tech";
            case "crown" -> Lang.t("Krone", "Crown");
            case "tophat" -> Lang.t("Zylinder", "Top hat");
            case "halo" -> Lang.t("Heiligenschein", "Halo");
            case "horns" -> Lang.t("Hörner", "Horns");
            case "catears" -> Lang.t("Katzenohren", "Cat ears");
            case "bunny" -> Lang.t("Hasenohren", "Bunny ears");
            case "party" -> Lang.t("Partyhut", "Party hat");
            case "wizard" -> Lang.t("Zauberhut", "Wizard hat");
            case "cap" -> Lang.t("Kappe", "Cap");
            case "santa" -> Lang.t("Weihnachtsmütze", "Santa hat");
            case "orbit" -> Lang.t("Planeten", "Planets");
            case "helix" -> Lang.t("Spirale", "Helix");
            case "feet" -> Lang.t("Runenkreis", "Rune circle");
            case "rain" -> Lang.t("Regenwolke", "Rain cloud");
            case "cloud" -> Lang.t("Wolke", "Cloud");
            case "sparks" -> Lang.t("Sterne", "Stars");
            case "double" -> Lang.t("Doppelring", "Double ring");
            case "hearts" -> Lang.t("Herzen", "Hearts");
            case "flames" -> Lang.t("Flammen", "Flames");
            case "snow" -> Lang.t("Schnee", "Snow");
            case "petals" -> Lang.t("Blüten", "Petals");
            case "sparkle" -> Lang.t("Funkeln", "Sparkle");
            default -> id;
        };
        if (id.indexOf('_') < 0) {
            return shape;
        }
        String color = switch (id.substring(id.indexOf('_') + 1)) {
            case "violet" -> Lang.t("Lila", "purple");
            case "red" -> Lang.t("Rot", "red");
            case "blue" -> Lang.t("Blau", "blue");
            case "cyan" -> Lang.t("Türkis", "cyan");
            case "green" -> Lang.t("Grün", "green");
            case "gold" -> Lang.t("Gold", "gold");
            case "pink" -> Lang.t("Pink", "pink");
            case "white" -> Lang.t("Weiß", "white");
            case "black" -> Lang.t("Schwarz", "black");
            case "orange" -> Lang.t("Orange", "orange");
            default -> "";
        };
        return shape + " " + color;
    }

    /** Flügel, Hüte und farbige Auren lassen eine Farbe zu. */
    private static boolean colorable(int tab) {
        return tab == 1 || tab == 2 || tab == 3;
    }

    /** Zu einer Form die passende fertige Farb-Ausführung: gewählte Farbe, sonst die erste vorhandene. */
    private static String variantFor(int tab, String shape) {
        if (shape.isEmpty()) {
            return "";
        }
        List<String> v = Look.variants(tab, shape);
        String want = shape + "_" + Look.COLORS.get(colorIndex);
        return v.contains(want) ? want : v.get(0);
    }

    /** Capes und Flügel sieht man von hinten, Hüte und Auren von vorne. */
    private static float startTurn() {
        return tab < 2 ? 164 : 24;
    }

    @Override
    protected void init() {
        int boxW = Math.min(120, listW() - 20);
        EditBox box = new EditBox(this.font, listX() + 7, top() + 9, boxW - 14, 12, Component.literal("Suche"));
        box.setBordered(false);
        this.searchBox = box;
        box.setHint(Component.literal(Lang.t("Suchen...", "Search...")));
        box.setValue(search);
        box.setResponder(text -> {
            search = text;
            this.scrollTarget = 0;
        });
        this.addRenderableWidget(box);
    }

    // ---------- Zeichnen ----------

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
        this.scrollTarget = Math.clamp(this.scrollTarget, 0.0, (double) maxScroll());
        this.scroll += (this.scrollTarget - this.scroll) * Math.min(1.0F, seconds * 16);
        this.turn += (this.turnTarget - this.turn) * Math.min(1.0F, seconds * 10);

        int x = left();
        int y = top();
        int right = x + w();
        int bottom = y + h();
        Ui.panel(g, x, y, w(), h());
        g.fill(x, y + BAR, right, y + BAR + 1, LINE);
        g.fill(x + SIDE, y + BAR, x + SIDE + 1, bottom, LINE);
        g.drawString(this.font, "NX", x + 9, y + 9, Ui.ACCENT, true);
        g.drawString(this.font, Lang.t("Kosmetik", "Cosmetics"), x + 24, y + 9, Ui.TEXT, true);
        String free = Lang.t("Alles gratis", "All free");
        g.drawString(this.font, free, right - 8 - this.font.width(free), y + 9, Ui.MUTED, true);

        Ui.card(g, listX(), top() + 5, this.searchBox.getWidth() + 14, 16, 6, this.searchBox.isFocused() ? Ui.ACCENT : LINE, 0xFF0C0912);
        sidebar(g, mouseX, mouseY);
        tiles(g, mouseX, mouseY);
        preview(g, mouseX, mouseY);
        super.render(g, mouseX, mouseY, delta);
        if (!this.message.isEmpty()) {
            int mw = this.font.width(this.message) + 12;
            Ui.round(g, this.width / 2 - mw / 2, bottom - 22, mw, 16, 7, Ui.ACCENT_DARK);
            Ui.centered(g, this.message, this.width / 2, bottom - 18, Ui.TEXT);
        }
    }

    private static final int LINE = Ui.LINE;

    private void sidebar(GuiGraphics g, int mouseX, int mouseY) {
        String[] tabs = tabs();
        for (int i = 0; i < tabs.length; i++) {
            int ty = top() + BAR + 6 + i * 22;
            boolean hover = Ui.inside(mouseX, mouseY, left(), ty, SIDE, 20);
            if (i == tab || hover) {
                Ui.round(g, left() + 4, ty, SIDE - 8, 20, 6, i == tab ? Ui.ACCENT_DARK : Ui.ROW_HOVER);
            }
            g.drawString(this.font, tabs[i], left() + 11, ty + 6, i == tab ? Ui.TEXT : Ui.MUTED, true);
            String count = String.valueOf((i == 0 || i == 4 ? all(i) : Look.shapesFor(i)).size());
            g.drawString(this.font, count, left() + SIDE - 7 - this.font.width(count), ty + 6,
                    i == tab ? Ui.TEXT : Ui.OFF, true);
        }
        for (int i = 0; i < 3; i++) {
            Ui.button(g, sideButton(i), left() + 5, sideY(i), SIDE - 9, 16,
                    Ui.inside(mouseX, mouseY, left() + 5, sideY(i), SIDE - 9, 16));
        }
    }

    private int sideY(int i) {
        return top() + h() - 60 + i * 19;
    }

    private static String sideButton(int i) {
        return switch (i) {
            case 0 -> Lang.t("Zufall", "Random");
            case 1 -> Lang.t("Alles aus", "Clear all");
            default -> Lang.t("Freigeben", "Share");
        };
    }

    private void tiles(GuiGraphics g, int mouseX, int mouseY) {
        List<String> items = items();
        String current = current();
        int x0 = listX();
        int y0 = listY();
        int tw = tileW();
        if (items.isEmpty()) {
            Ui.centered(g, Lang.t("Nichts gefunden", "Nothing found"), x0 + listW() / 2, y0 + 30, Ui.MUTED);
        }
        boolean inList = Ui.inside(mouseX, mouseY, x0, y0, listW(), listH());
        g.enableScissor(x0, y0, x0 + listW(), y0 + listH());
        for (int i = 0; i < items.size(); i++) {
            int tx = tileX(i);
            int ty = tileY(i);
            if (ty + TILE_H < y0 || ty > y0 + listH()) {
                continue;
            }
            String id = items.get(i);
            boolean on = colorable(tab) && !id.isEmpty()
                    ? Look.shape(current).equals(id) && !current.isEmpty()
                    : id.equals(current);
            boolean hover = inList && Ui.inside(mouseX, mouseY, tx, ty, tw, TILE_H);
            Ui.card(g, tx, ty, tw, TILE_H, 8, on ? Ui.ACCENT : hover ? Ui.MUTED : Ui.LINE, hover ? Ui.ROW_HOVER : Ui.ROW);
            picture(g, tab, colorable(tab) && !id.isEmpty() ? variantFor(tab, id) : id, tx + tw / 2, ty + 34, 1);
            String label = this.font.plainSubstrByWidth(name(id), tw - 6);
            Ui.centered(g, label, tx + tw / 2, ty + TILE_H - 11, on || hover ? Ui.TEXT : 0xFFC9C5CC);
            if (on) {
                String mark = Lang.t("AN", "ON");
                int mw = this.font.width(mark) + 6;
                Ui.round(g, tx + tw - mw - 4, ty + 4, mw, 11, 5, Ui.ACCENT);
                g.drawString(this.font, mark, tx + tw - mw - 1, ty + 6, Ui.TEXT, true);
            }
        }
        g.disableScissor();
        int max = maxScroll();
        if (max > 0) {
            int bar = Math.max(16, listH() * listH() / (listH() + max));
            int by = y0 + (int) ((listH() - bar) * this.scroll / max);
            Ui.scrollbar(g, x0 + listW() - 2, y0, 3, listH(), by - y0, bar, false);
        }
    }

    /** Bild einer Sache, mittig um cx/cy. big = 1 in der Kachel, 2 in der Vorschau ohne Welt. */
    private static void picture(GuiGraphics g, int kind, String id, int cx, int cy, int big) {
        if (id.isEmpty()) {
            if (big == 1) {
                Ui.centered(g, "x", cx, cy - 4, Ui.MUTED);
            }
        } else if (kind == 4) {
            Dances.figure(g, id, cx, cy - 26, 1.5F);
        } else if (kind == 0) {
            int w = 34 * big;
            int h = 54 * big;
            if (Look.CUSTOM.equals(id)) {
                Identifier texture = Cosmetics.ownCustomCape();
                if (texture != null) {
                    g.blit(RenderPipelines.GUI_TEXTURED, texture, cx - w / 2, cy - h / 2, 1.0F, 1.0F, w, h, 10, 16, 64, 32);
                }
                return;
            }
            int index = Look.CAPES.indexOf(id);
            g.blit(RenderPipelines.GUI_TEXTURED, CapeAtlas.TEXTURE, cx - w / 2, cy - h / 2,
                    index % CapeAtlas.COLUMNS * CapeAtlas.CELL_W, index / CapeAtlas.COLUMNS * CapeAtlas.CELL_H, w, h,
                    CapeAtlas.CELL_W, CapeAtlas.CELL_H, CapeAtlas.COLUMNS * CapeAtlas.CELL_W, CapeAtlas.rows() * CapeAtlas.CELL_H);
        } else if (kind == 1) {
            int index = Look.WINGS.indexOf(id);
            int cell = WingAtlas.CELL;
            int size = 42 * big;
            int u = index % WingAtlas.COLUMNS * cell;
            int v = index / WingAtlas.COLUMNS * cell;
            int tw = WingAtlas.COLUMNS * cell;
            int th = WingAtlas.ROWS * cell;
            g.blit(RenderPipelines.GUI_TEXTURED, WingAtlas.TEXTURE, cx + 1, cy - size / 2, u, v, size, size, cell, cell, tw, th);
            // Linker Flügel: dasselbe Bild gespiegelt.
            g.blit(RenderPipelines.GUI_TEXTURED, WingAtlas.TEXTURE, cx - 1 - size, cy - size / 2, u + cell, v, size, size,
                    -cell, cell, tw, th);
        } else {
            // Hüte und Auren: Felder mit 96 x 96 Pixeln.
            boolean hat = kind == 2;
            int index = (hat ? Look.HATS : Look.AURAS).indexOf(id);
            int size = 62;
            cy -= hat ? 5 : 1;
            if (!hat) {
                body(g, cx, cy - size / 2 + size * 20 / 56, size / 56.0F);
            }
            g.blit(RenderPipelines.GUI_TEXTURED, hat ? HATS : AURAS, cx - size / 2, cy - size / 2,
                    index % 8 * CELL, index / 8 * CELL, size, size, CELL, CELL, 8 * CELL, (hat ? 10 : 6) * CELL);
        }
    }

    /** Graue Figur von vorne, top ist die Oberkante vom Kopf, p die Größe von einem Pixel am Spieler. */
    private static void body(GuiGraphics g, int cx, int top, float p) {
        part(g, cx, top, p, -4, 0, 4, 8, 0xFF8A858C);
        part(g, cx, top, p, -4, 8, 4, 20, 0xFF6E6972);
        part(g, cx, top, p, -8, 8, -4, 20, 0xFF5A555E);
        part(g, cx, top, p, 4, 8, 8, 20, 0xFF5A555E);
        part(g, cx, top, p, -4, 20, 0, 32, 0xFF4C4851);
        part(g, cx, top, p, 0, 20, 4, 32, 0xFF56525B);
    }

    // ---------- Vorschau ----------

    private void preview(GuiGraphics g, int mouseX, int mouseY) {
        int x0 = previewX();
        int x1 = left() + w();
        int y0 = top() + BAR + 1;
        int y1 = top() + h() - 20;
        Ui.round(g, x0, y0 + 4, x1 - x0 - 5, top() + h() - y0 - 9, 8, Ui.ROW);
        int cx = (x0 + x1) / 2;
        int cy = (y0 + y1) / 2 + 6;
        int size = Math.min((y1 - y0) / 3, previewW() * 2 / 5);
        // Kleine Standfläche unter den Füßen.
        int floor = cy + (int) (size * 0.92F);
        g.fill(cx - size / 2, floor, cx + size / 2, floor + 2, 0xFF232128);

        g.enableScissor(x0, y0, x1, y1);
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            figure(g, x0, y0, x1, y1, size);
        } else {
            doll(g, cx, cy, size);
        }
        g.disableScissor();

        colors(g, mouseX, mouseY);

        int ay = top() + h() - 17;
        Ui.button(g, "<", x0 + 5, ay, 18, 13, Ui.inside(mouseX, mouseY, x0 + 5, ay, 18, 13));
        Ui.button(g, ">", x1 - 23, ay, 18, 13, Ui.inside(mouseX, mouseY, x1 - 23, ay, 18, 13));
        Ui.centered(g, Lang.t("Drehen", "Turn"), cx, ay + 3, Ui.MUTED);
    }

    private void figure(GuiGraphics g, int x0, int y0, int x1, int y1, int size) {
        Minecraft mc = Minecraft.getInstance();
        EntityRenderState state = mc.getEntityRenderDispatcher().extractEntity(mc.player, 1.0F);
        state.lightCoords = 0xF000F0;
        state.nameTag = null;
        state.shadowPieces.clear();
        state.outlineColor = 0;
        // Flüssige Bewegung, auch wenn das Spiel pausiert ist.
        state.ageInTicks = System.currentTimeMillis() % 1_000_000 / 50.0F;
        if (state instanceof LivingEntityRenderState living) {
            living.bodyRot = 180.0F + this.turn;
            living.yRot = 0;
            living.xRot = 0;
        }
        Quaternionf tilt = new Quaternionf().rotateX(0.12F);
        Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI).mul(tilt);
        g.submitEntityRenderState(state, size, new Vector3f(0, 0.95F, 0), rotation, tilt, x0, y0 + 12, x1, y1);
    }

    /** Ohne Welt gibt es keine echte Figur, dann zeigt eine einfache Puppe, was man trägt. */
    private void doll(GuiGraphics g, int cx, int cy, int size) {
        if (!Dances.preview().isEmpty()) {
            Dances.figure(g, Dances.preview(), cx, cy - (int) (14.5F * size / 16), size / 16.0F);
            return;
        }
        Look look = Cosmetics.own();
        boolean back = Math.cos(Math.toRadians(this.turn)) < 0;
        float p = size / 16.0F;
        if (!back) {
            scaled(g, 1, look.wings(), cx, cy - (int) (3 * p), p * 22 / 42);
        }
        int top = cy - (int) (14.5F * p);
        body(g, cx, top, p);
        if (!back) {
            part(g, cx, top, p, -3, 4, -1, 5, 0xFFFFFFFF);
            part(g, cx, top, p, 1, 4, 3, 5, 0xFFFFFFFF);
        } else {
            scaled(g, 0, look.cape(), cx, top + (int) (16 * p), p * 10 / 34);
            scaled(g, 1, look.wings(), cx, cy - (int) (3 * p), p * 22 / 42);
        }
        if (!look.hat().isEmpty()) {
            // Reihen 5 bis 9 zeigen die Hüte gerade von vorne, ein Feld ist 24 Pixel am Spieler breit.
            int index = Look.HATS.indexOf(look.hat());
            int s = Math.round(24 * p);
            g.blit(RenderPipelines.GUI_TEXTURED, HATS, cx - s / 2, top - Math.round(18 * p), index % 8 * CELL,
                    (index / 8 + 5) * CELL, s, s, CELL, CELL, 8 * CELL, 10 * CELL);
        }
        if (!look.aura().isEmpty()) {
            int index = Look.AURAS.indexOf(look.aura());
            int s = Math.round(56 * p);
            g.blit(RenderPipelines.GUI_TEXTURED, AURAS, cx - s / 2, top - Math.round(20 * p), index % 8 * CELL,
                    index / 8 * CELL, s, s, CELL, CELL, 8 * CELL, 6 * CELL);
        }
    }

    private static void part(GuiGraphics g, int cx, int top, float p, int x0, int y0, int x1, int y1, int color) {
        g.fill(cx + Math.round(x0 * p), top + Math.round(y0 * p), cx + Math.round(x1 * p), top + Math.round(y1 * p), color);
    }

    private static void scaled(GuiGraphics g, int kind, String id, int cx, int cy, float scale) {
        if (id.isEmpty()) {
            return;
        }
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().scale(scale, scale);
        picture(g, kind, id, 0, 0, 1);
        g.pose().popMatrix();
    }

    /** Welche Form gerade farbig getragen wird, sonst leer. */
    private static String coloredShape() {
        if (!colorable(tab)) {
            return "";
        }
        String worn = current();
        return worn.indexOf('_') < 0 ? "" : Look.shape(worn);
    }

    private int colorRowY() {
        return top() + h() - 33;
    }

    /** Linke Kante des n-ten Farbfeldes, mittig unter der Figur. */
    private int colorX(int count, int i) {
        int span = count * 14 - 2;
        int startX = (previewX() + left() + w()) / 2 - span / 2;
        return startX + i * 14;
    }

    /** Kleine Farbfelder unter der Figur, nur wenn eine farbige Form getragen wird. */
    private void colors(GuiGraphics g, int mouseX, int mouseY) {
        String shape = coloredShape();
        if (shape.isEmpty()) {
            return;
        }
        List<String> variants = Look.variants(tab, shape);
        String worn = current();
        int y = colorRowY();
        for (int i = 0; i < variants.size(); i++) {
            int idx = Look.COLORS.indexOf(variants.get(i).substring(variants.get(i).indexOf('_') + 1));
            int rgb = 0xFF000000 | Look.colorRgb(idx);
            int cx = colorX(variants.size(), i);
            boolean sel = variants.get(i).equals(worn);
            boolean hover = Ui.inside(mouseX, mouseY, cx, y, 12, 12);
            Ui.round(g, cx - 1, y - 1, 14, 14, 4, sel ? Ui.ACCENT : hover ? Ui.MUTED : Ui.LINE);
            Ui.round(g, cx, y, 12, 12, 3, rgb);
        }
    }

    // ---------- Eingaben ----------

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        this.clearFocus();
        if (event.button() != 0) {
            return false;
        }
        double mx = event.x();
        double my = event.y();
        this.message = "";
        if (Ui.inside(mx, my, listX(), top() + 5, this.searchBox.getWidth() + 14, 16)) {
            this.setFocused(this.searchBox);
            return true;
        }
        for (int i = 0; i < tabs().length; i++) {
            if (Ui.inside(mx, my, left(), top() + BAR + 6 + i * 22, SIDE, 20)) {
                tab = i;
                this.scroll = this.scrollTarget = 0;
                this.turnTarget = startTurn();
                Ui.click();
                return true;
            }
        }
        for (int i = 0; i < 3; i++) {
            if (Ui.inside(mx, my, left() + 5, sideY(i), SIDE - 9, 16)) {
                Ui.click();
                sideAction(i);
                return true;
            }
        }
        String shape = coloredShape();
        if (!shape.isEmpty()) {
            List<String> variants = Look.variants(tab, shape);
            int cy = colorRowY();
            for (int i = 0; i < variants.size(); i++) {
                if (Ui.inside(mx, my, colorX(variants.size(), i), cy, 12, 12)) {
                    colorIndex = Look.COLORS.indexOf(variants.get(i).substring(variants.get(i).indexOf('_') + 1));
                    choose(variants.get(i));
                    Ui.click();
                    return true;
                }
            }
        }
        int ay = top() + h() - 17;
        if (Ui.inside(mx, my, previewX() + 5, ay, 18, 13) || Ui.inside(mx, my, left() + w() - 23, ay, 18, 13)) {
            this.turnTarget += mx < previewX() + previewW() / 2.0 ? -45 : 45;
            Ui.click();
            return true;
        }
        if (Ui.inside(mx, my, previewX(), top() + BAR, previewW(), h() - BAR)) {
            this.dragging = true;
            return true;
        }
        if (Ui.inside(mx, my, listX(), listY(), listW(), listH())) {
            List<String> items = items();
            for (int i = 0; i < items.size(); i++) {
                if (Ui.inside(mx, my, tileX(i), tileY(i), tileW(), TILE_H)) {
                    // Noch einmal auf dieselbe Kachel klicken zieht die Sache wieder aus.
                    String picked = items.get(i);
                    String target;
                    if (colorable(tab) && !picked.isEmpty()) {
                        target = Look.shape(current()).equals(picked) && !current().isEmpty() ? "" : variantFor(tab, picked);
                    } else {
                        target = picked.equals(current()) ? "" : picked;
                    }
                    choose(target);
                    if (tab == 4) {
                        this.message = Lang.t("Im Spiel tanzen: Taste ", "Dance in the game: key ") + Keys.name(Keys.dance);
                    }
                    Ui.click();
                    return true;
                }
            }
        }
        return false;
    }

    private void sideAction(int i) {
        if (i == 0) {
            Cosmetics.setOwn(new Look(any(Look.CAPES), any(Look.WINGS), any(Look.HATS), any(Look.AURAS)));
        } else if (i == 1) {
            Cosmetics.setOwn(Look.NONE);
        } else {
            this.message = Cosmetics.share()
                    ? Lang.t("Bereit! Im Nx Launcher unter Capes hochladen.", "Ready! Upload it in the Nx Launcher under Capes.")
                    : Lang.t("Das hat nicht geklappt.", "That did not work.");
        }
    }

    private static String any(List<String> list) {
        return list.get(ThreadLocalRandom.current().nextInt(list.size()));
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (this.dragging) {
            this.turnTarget += (float) dx * 1.6F;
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
        this.scrollTarget = Math.clamp(this.scrollTarget - dy * 42, 0.0, (double) maxScroll());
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
