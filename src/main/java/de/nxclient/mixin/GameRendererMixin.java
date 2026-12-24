package de.nxclient.mixin;

import de.nxclient.NxClient;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Zoom: verkleinert das Sichtfeld der Welt (nicht das der Hand). */
@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void nxclient$zoom(Camera camera, float partialTick, boolean useFovSetting,
                               CallbackInfoReturnable<Float> cir) {
        if (useFovSetting) {
            cir.setReturnValue(NxClient.applyZoom(cir.getReturnValueF()));
        }
    }
}
