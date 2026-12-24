package de.nxclient.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import de.nxclient.cosmetic.ElytraCape;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.WingsLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lässt die normale Elytra weg, wenn der Client sie mit dem Cape-Muster zeichnet. */
@Mixin(WingsLayer.class)
public class WingsLayerMixin {
    @Inject(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/HumanoidRenderState;FF)V",
            at = @At("HEAD"), cancellable = true)
    private void nxclient$elytra(PoseStack poseStack, SubmitNodeCollector collector, int light, HumanoidRenderState state,
                                 float yRot, float xRot, CallbackInfo ci) {
        if (state instanceof AvatarRenderState avatar && ElytraCape.active(avatar)) {
            ci.cancel();
        }
    }
}
