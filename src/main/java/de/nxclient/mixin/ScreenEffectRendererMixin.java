package de.nxclient.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import de.nxclient.Module;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Low Fire: schiebt die Flammen vor dem Gesicht nach unten, damit man beim Brennen noch etwas sieht. */
@Mixin(ScreenEffectRenderer.class)
public class ScreenEffectRendererMixin {
    @Inject(method = "renderFire", at = @At("HEAD"))
    private static void nxclient$lower(PoseStack poseStack, MultiBufferSource buffers, TextureAtlasSprite sprite, CallbackInfo ci) {
        // Immer sichern, damit das Zurücksetzen auch passt, wenn die Funktion mittendrin umgeschaltet wird.
        poseStack.pushPose();
        if (Module.LOW_FIRE.enabled) {
            poseStack.translate(0.0F, -0.30F, 0.0F);
        }
    }

    @Inject(method = "renderFire", at = @At("RETURN"))
    private static void nxclient$restore(PoseStack poseStack, MultiBufferSource buffers, TextureAtlasSprite sprite, CallbackInfo ci) {
        poseStack.popPose();
    }
}
