package de.nxclient.mixin;

import de.nxclient.Module;
import de.nxclient.NxClient;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Zoom (nur Welt, nicht Hand) und Totem-Animation. */
@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void nxclient$zoom(Camera camera, float partialTick, boolean useFovSetting,
                               CallbackInfoReturnable<Float> cir) {
        if (useFovSetting) {
            cir.setReturnValue(NxClient.applyZoom(cir.getReturnValueF()));
        }
    }

    @Inject(method = "displayItemActivation", at = @At("HEAD"), cancellable = true)
    private void nxclient$totem(ItemStack stack, CallbackInfo ci) {
        if (!Module.P_TOTEM_ITEM.enabled && stack.is(Items.TOTEM_OF_UNDYING)) {
            ci.cancel();
        }
    }
}
