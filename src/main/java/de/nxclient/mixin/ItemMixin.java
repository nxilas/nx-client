package de.nxclient.mixin;

import de.nxclient.ShulkerTooltip;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

/** Hängt die Shulker-Vorschau an die Beschreibung des Gegenstands. */
@Mixin(Item.class)
public class ItemMixin {
    @Inject(method = "getTooltipImage", at = @At("HEAD"), cancellable = true)
    private void nxclient$shulker(ItemStack stack, CallbackInfoReturnable<Optional<TooltipComponent>> cir) {
        ShulkerTooltip.Contents contents = ShulkerTooltip.contents(stack);
        if (contents != null) {
            cir.setReturnValue(Optional.of(contents));
        }
    }
}
