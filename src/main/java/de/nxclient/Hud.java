package de.nxclient;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Alle Anzeigen auf dem Bildschirm. */
public final class Hud {
    private static final EquipmentSlot[] ARMOR = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND
    };
    private static final int KEY = 20;

    /** Eine Textzeile mit Farbe und (bei Rüstung) einem Gegenstand davor. */
    private record Line(ItemStack item, String text, int color) {
    }

    public record Box(int x, int y, int w, int h) {
    }

    private Hud() {
    }

    public static void renderInGame(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        if (mc.options.hideGui || mc.screen instanceof HudEditorScreen
                || mc.getDebugOverlay().showDebugScreen()) {
            return;
        }
        for (Module m : Module.values()) {
            if (m.category == Module.Category.HUD && m.enabled) {
                render(g, m, false);
            }
        }
    }

    /** Zeichnet eine Anzeige. Mit preview = true gibt es Beispielwerte, wenn nichts da ist. */
    public static Box render(GuiGraphics g, Module m, boolean preview) {
        if (m == Module.KEYS) {
            Box box = place(g, m, KEY * 3 + 4, KEY * 2 + 32);
            keys(g, box.x(), box.y());
            return box;
        }
        if (m == Module.POTIONS) {
            // Sitzt fest unter den Bildern von Minecraft, darum nicht verschiebbar.
            if (!preview) {
                effectTimes(g);
            }
            return null;
        }
        if (m == Module.TOTEMS) {
            return totems(g, preview);
        }
        if (m == Module.INVENTORY) {
            return inventory(g);
        }
        if (m == Module.MUSIC) {
            return music(g, preview);
        }
        List<Line> lines = lines(m, preview);
        if (lines.isEmpty()) {
            return null;
        }
        Font font = Ui.font();
        int width = 0;
        int height = 4;
        for (Line line : lines) {
            width = Math.max(width, font.width(line.text()) + (line.item() == null ? 0 : 19));
            height += line.item() == null ? 11 : 17;
        }
        Box box = place(g, m, width + 8, height);
        g.fill(box.x(), box.y(), box.x() + box.w(), box.y() + box.h(), Ui.HUD_BG);
        g.fill(box.x(), box.y(), box.x() + 2, box.y() + box.h(), Ui.ACCENT);
        int y = box.y() + 3;
        for (Line line : lines) {
            int x = box.x() + 5;
            if (line.item() == null) {
                g.drawString(font, line.text(), x, y, line.color(), true);
                y += 11;
            } else {
                g.renderItem(line.item(), x, y - 2);
                g.drawString(font, line.text(), x + 19, y + 2, line.color(), true);
                y += 17;
            }
        }
        return box;
    }

    private static boolean totemLogged;

    /** Manche Server nehmen einen anderen Gegenstand, der nur wie ein Totem aussieht oder heißt. */
    private static boolean isTotem(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (stack.is(Items.TOTEM_OF_UNDYING) || stack.has(DataComponents.DEATH_PROTECTION)) {
            return true;
        }
        var model = stack.get(DataComponents.ITEM_MODEL);
        return model != null && model.getPath().contains("totem")
                || stack.getHoverName().getString().toLowerCase(java.util.Locale.ROOT).contains("totem");
    }

    /** Totem-Bild mit Zahl. Beim letzten Totem wird die Zahl rot. */
    private static Box totems(GuiGraphics g, boolean preview) {
        Minecraft mc = Minecraft.getInstance();
        int count = preview ? 3 : 0;
        if (mc.player != null) {
            count = 0;
            Inventory inventory = mc.player.getInventory();
            // Zählt auch die zweite Hand und Server-Gegenstände, die wie ein Totem wirken.
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                ItemStack stack = inventory.getItem(slot);
                if (isTotem(stack)) {
                    count += stack.getCount();
                }
            }
            if (count == 0 && !totemLogged && mc.player.tickCount > 200 && !inventory.isEmpty()) {
                // Hilft bei der Fehlersuche: Was liegt wirklich im Inventar?
                totemLogged = true;
                StringBuilder items = new StringBuilder();
                for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                    ItemStack stack = inventory.getItem(slot);
                    if (!stack.isEmpty()) {
                        items.append(slot).append('=').append(stack.getItem()).append('/')
                                .append(stack.get(DataComponents.ITEM_MODEL)).append(' ');
                    }
                }
                NxClient.LOGGER.info("Totem-Zähler ist 0. Inventar: {}", items);
            }
        }
        Module m = Module.TOTEMS;
        Box box = place(g, m, 24, 35);
        if (m.x == m.defaultX && m.y == m.defaultY) {
            // Startplatz: mittig über der Hotbar, mit Platz für Herzen und Gegenstandsnamen.
            box = new Box(box.x(), Math.max(0, g.guiHeight() - 108), box.w(), box.h());
        }
        int x = box.x();
        int y = box.y();
        g.fill(x, y, x + 24, y + 24, 0xFF24222A);
        g.fill(x + 1, y + 1, x + 23, y + 23, 0xFF4A4650);
        g.renderItem(new ItemStack(Items.TOTEM_OF_UNDYING), x + 4, y + 4);
        Ui.centered(g, String.valueOf(count), x + 12, y + 26, count <= 1 ? 0xFFFF5C5C : Ui.TEXT);
        return box;
    }

    private static void frame(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y + 1, x + 1, y + h - 1, color);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    /** Die drei Reihen vom Inventar, ohne Hotbar. */
    private static Box inventory(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        Box box = place(g, Module.INVENTORY, 9 * 18 + 4, 3 * 18 + 4);
        int x = box.x();
        int y = box.y();
        // Schwarzer Rand außen, weiße Rahmen um jedes Feld, innen durchsichtig schwarz.
        frame(g, x, y, box.w(), box.h(), 0xFF000000);
        for (int i = 0; i < 27; i++) {
            int sx = x + 2 + i % 9 * 18;
            int sy = y + 2 + i / 9 * 18;
            frame(g, sx - 1, sy - 1, 18, 18, 0xFFF2F2F2);
            g.fill(sx, sy, sx + 16, sy + 16, 0xB0000000);
            ItemStack stack = mc.player == null ? ItemStack.EMPTY : mc.player.getInventory().getItem(9 + i);
            if (!stack.isEmpty()) {
                g.renderItem(stack, sx, sy);
                g.renderItemDecorations(Ui.font(), stack, sx, sy);
            }
        }
        return box;
    }

    /** Bild, Lied und Künstler. Ohne Bild hüpfen dort kleine Balken. Ohne Musik steht da nichts. */
    private static Box music(GuiGraphics g, boolean preview) {
        Music.Song song = Music.song();
        if (!preview && Music.inWorld()) {
            return null;
        }
        if (song == null) {
            if (!preview) {
                return null;
            }
            song = new Music.Song(Lang.t("Dein Lied", "Your song"), Lang.t("Künstler", "Artist"), 0);
        }
        Font font = Ui.font();
        String title = Music.fit(font, song.title(), 140);
        String artist = Music.fit(font, song.artist(), 140);
        Box box = place(g, Module.MUSIC, Math.max(font.width(title), font.width(artist)) + 44, 34);
        int x = box.x();
        int y = box.y();
        g.fill(x, y, x + box.w(), y + box.h(), Ui.HUD_BG);
        g.fill(x, y, x + 2, y + box.h(), Ui.ACCENT);
        Identifier cover = Music.cover();
        if (cover != null) {
            g.blit(RenderPipelines.GUI_TEXTURED, cover, x + 5, y + 3, 0, 0, 28, 28, 64, 64, 64, 64);
        } else {
            g.fill(x + 5, y + 3, x + 33, y + 31, 0xFF24222A);
            double time = System.currentTimeMillis() % 1_000_000 / 1000.0;
            for (int i = 0; i < 4; i++) {
                int bar = 4 + (int) Math.round(6 + 6 * Math.sin(time * (5 + i * 1.3) + i * 2));
                g.fill(x + 9 + i * 5, y + 26 - bar, x + 13 + i * 5, y + 26, Ui.ACCENT);
            }
        }
        g.drawString(font, title, x + 38, artist.isEmpty() ? y + 13 : y + 7, Ui.TEXT, true);
        if (!artist.isEmpty()) {
            g.drawString(font, artist, x + 38, y + 19, Ui.MUTED, true);
        }
        return box;
    }

    private static Box place(GuiGraphics g, Module m, int w, int h) {
        int x = (int) Math.round(m.x * Math.max(0, g.guiWidth() - w));
        int y = (int) Math.round(m.y * Math.max(0, g.guiHeight() - h));
        return new Box(x, y, w, h);
    }

    private static List<Line> lines(Module m, boolean preview) {
        Minecraft mc = Minecraft.getInstance();
        List<Line> out = new ArrayList<>();
        switch (m) {
            case FPS -> out.add(text(mc.getFps() + " FPS"));
            case COORDS -> {
                if (mc.player != null) {
                    out.add(text("XYZ " + mc.player.getBlockX() + " / " + mc.player.getBlockY()
                            + " / " + mc.player.getBlockZ() + "  " + direction(mc)));
                } else if (preview) {
                    out.add(text("XYZ 100 / 64 / -200  N"));
                }
            }
            case PING -> {
                int ping = ping(mc);
                if (ping >= 0) {
                    out.add(new Line(null, ping + " ms", ping < 80 ? 0xFF6BE675 : ping < 180 ? 0xFFFFD34D : 0xFFFF5C5C));
                } else if (preview) {
                    out.add(text("25 ms"));
                }
            }
            case ARMOR -> armor(mc, out, preview);
            default -> {
            }
        }
        return out;
    }

    private static Line text(String s) {
        return new Line(null, s, Ui.TEXT);
    }

    private static String direction(Minecraft mc) {
        return switch (mc.player.getDirection()) {
            case NORTH -> "N";
            case EAST -> Lang.t("O", "E");
            case SOUTH -> "S";
            case WEST -> "W";
            default -> "";
        };
    }

    private static int ping(Minecraft mc) {
        if (mc.player == null || mc.getConnection() == null) {
            return -1;
        }
        PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
        return info == null ? -1 : info.getLatency();
    }

    private static void armor(Minecraft mc, List<Line> out, boolean preview) {
        if (mc.player != null) {
            for (EquipmentSlot slot : ARMOR) {
                ItemStack stack = mc.player.getItemBySlot(slot);
                if (stack.isEmpty()) {
                    continue;
                }
                if (stack.isDamageableItem()) {
                    int max = stack.getMaxDamage();
                    int left = max - stack.getDamageValue();
                    float part = max == 0 ? 1 : (float) left / max;
                    int color = part > 0.5F ? 0xFF6BE675 : part > 0.2F ? 0xFFFFD34D : 0xFFFF5C5C;
                    out.add(new Line(stack, String.valueOf(left), color));
                } else if (slot != EquipmentSlot.MAINHAND) {
                    out.add(new Line(stack, "", Ui.TEXT));
                }
            }
        }
        if (out.isEmpty() && preview) {
            out.add(text(Lang.t("Rüstung", "Armor")));
        }
    }

    /** Restzeit direkt unter den Effekt-Bildern oben rechts. Reihenfolge und Abstände wie in Minecraft. */
    private static void effectTimes(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof AbstractContainerScreen<?>) {
            return;
        }
        List<MobEffectInstance> effects = new ArrayList<>(mc.player.getActiveEffects());
        effects.removeIf(effect -> !effect.showIcon());
        effects.sort(Comparator.reverseOrder());
        boolean secondRow = effects.stream().anyMatch(effect -> !effect.getEffect().value().isBeneficial());
        int good = 0;
        int bad = 0;
        for (MobEffectInstance effect : effects) {
            boolean beneficial = effect.getEffect().value().isBeneficial();
            int column = beneficial ? ++good : ++bad;
            // Mit einer zweiten Reihe ist darunter kein Platz, dann steht die Zeit unten im Bild.
            int y = beneficial ? secondRow ? 17 : 27 : 53;
            boolean soon = !effect.isInfiniteDuration() && effect.getDuration() < 200;
            Ui.centered(g, time(effect), g.guiWidth() - 25 * column + 12, y, soon ? 0xFFFF5C5C : Ui.TEXT);
        }
    }

    private static String time(MobEffectInstance effect) {
        if (effect.isInfiniteDuration()) {
            return "∞";
        }
        int seconds = effect.getDuration() / 20;
        return seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
    }

    private static void keys(GuiGraphics g, int x, int y) {
        Minecraft mc = Minecraft.getInstance();
        int step = KEY + 2;
        key(g, "W", mc.options.keyUp, x + step, y, KEY, KEY);
        key(g, "A", mc.options.keyLeft, x, y + step, KEY, KEY);
        key(g, "S", mc.options.keyDown, x + step, y + step, KEY, KEY);
        key(g, "D", mc.options.keyRight, x + step * 2, y + step, KEY, KEY);
        key(g, "LMB", mc.options.keyAttack, x, y + step * 2, 31, 14);
        key(g, "RMB", mc.options.keyUse, x + 33, y + step * 2, 31, 14);
        key(g, "—", mc.options.keyJump, x, y + step * 2 + 16, 64, 12);
    }

    private static void key(GuiGraphics g, String name, KeyMapping key, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, key.isDown() ? Ui.ACCENT : Ui.HUD_BG);
        Ui.centered(g, name, x + w / 2, y + (h - 8) / 2, Ui.TEXT);
    }
}
