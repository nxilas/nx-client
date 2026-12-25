package de.nxclient.mixin;

import de.nxclient.ShulkerTooltip;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

/** Lässt die Textliste („und 5 weitere …“) weg, wenn die Shulker-Vorschau schon alles zeigt. */
@Mixin(ItemStack.class)
public class ItemStackMixin {
    @Inject(method = "addToTooltip", at = @At("HEAD"), cancellable = true)
    private void nxclient$hideList(DataComponentType<?> type, Item.TooltipContext context, TooltipDisplay display,
                                   Consumer<Component> lines, TooltipFlag flag, CallbackInfo ci) {
        if (type == DataComponents.CONTAINER && ShulkerTooltip.contents((ItemStack) (Object) this) != null) {
            ci.cancel();
        }
    }
}
