package de.nxclient;

import net.fabricmc.fabric.api.client.rendering.v1.TooltipComponentCallback;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ShulkerBoxBlock;

import java.util.List;

/** Zeigt den Inhalt einer Shulker-Box als Felder, wenn man im Inventar darauf zeigt. */
public final class ShulkerTooltip {
    private static final int COLUMNS = 9;
    private static final int SLOT = 18;
    private static final int BORDER = 2;
    /** Farbe der ungefärbten Shulker-Box. */
    private static final int PLAIN = 0xFF976797;

    /** Inhalt in der Reihenfolge der Felder, leere Felder eingeschlossen. */
    public record Contents(List<ItemStack> items, int color) implements TooltipComponent {
    }

    private ShulkerTooltip() {
    }

    public static void register() {
        TooltipComponentCallback.EVENT.register(data -> data instanceof Contents contents ? new View(contents) : null);
    }

    /** Der Inhalt für die Vorschau oder null, wenn es nichts zu zeigen gibt. */
    public static Contents contents(ItemStack stack) {
        if (!Module.SHULKER.enabled || !(Block.byItem(stack.getItem()) instanceof ShulkerBoxBlock box)) {
            return null;
        }
        ItemContainerContents container = stack.get(DataComponents.CONTAINER);
        // Versteckt ein Server den Inhalt, bleibt er auch hier versteckt.
        if (container == null || !stack.getOrDefault(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay.DEFAULT)
                .shows(DataComponents.CONTAINER)) {
            return null;
        }
        List<ItemStack> items = container.stream().limit(27).toList();
        if (items.stream().allMatch(ItemStack::isEmpty)) {
            return null;
        }
        DyeColor dye = box.getColor();
        return new Contents(items, dye == null ? PLAIN : 0xFF000000 | dye.getTextureDiffuseColor());
    }

    private record View(Contents contents) implements ClientTooltipComponent {
        @Override
        public int getWidth(Font font) {
            return COLUMNS * SLOT + BORDER * 2;
        }

        @Override
        public int getHeight(Font font) {
            return 3 * SLOT + BORDER * 2 + 3;
        }

        @Override
        public void renderImage(Font font, int x, int y, int width, int height, GuiGraphics g) {
            // Rahmen in der Farbe der Box, darin dunkle Felder.
            g.fill(x, y, x + COLUMNS * SLOT + BORDER * 2, y + 3 * SLOT + BORDER * 2, contents.color());
            g.fill(x + 1, y + 1, x + COLUMNS * SLOT + BORDER * 2 - 1, y + 3 * SLOT + BORDER * 2 - 1, 0xFF16141C);
            for (int i = 0; i < 27; i++) {
                int sx = x + BORDER + 1 + i % COLUMNS * SLOT;
                int sy = y + BORDER + 1 + i / COLUMNS * SLOT;
                g.fill(sx, sy, sx + 16, sy + 16, 0xFF2C2933);
                ItemStack stack = i < contents.items().size() ? contents.items().get(i) : ItemStack.EMPTY;
                if (!stack.isEmpty()) {
                    g.renderItem(stack, sx, sy);
                    g.renderItemDecorations(font, stack, sx, sy);
                }
            }
        }
    }
}
