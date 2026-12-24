package de.nxclient.mixin;

import de.nxclient.NxClient;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Merkt sich, wann das Spiel gerade die Helligkeit berechnet. */
@Mixin(LightTexture.class)
public class LightTextureMixin {
    @Inject(method = "updateLightTexture", at = @At("HEAD"))
    private void nxclient$start(float partialTick, CallbackInfo ci) {
        NxClient.lightUpdate = true;
    }

    @Inject(method = "updateLightTexture", at = @At("RETURN"))
    private void nxclient$end(float partialTick, CallbackInfo ci) {
        NxClient.lightUpdate = false;
    }
}
