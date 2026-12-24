package de.nxclient.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Eigener Name in der Titelleiste des Spielfensters. */
@Mixin(Minecraft.class)
public class MinecraftMixin {
    @Inject(method = "createTitle", at = @At("HEAD"), cancellable = true)
    private void nxclient$title(CallbackInfoReturnable<String> cir) {
        cir.setReturnValue("Nx Client | Minecraft 1.21.11");
    }
}
