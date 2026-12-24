package de.nxclient.mixin;

import de.nxclient.cosmetic.Cosmetics;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Mit Flügeln bleibt das Cape am Rücken, sonst schwingt es durch die Flügel. */
@Mixin(AvatarRenderer.class)
public class AvatarRendererMixin {
    @Inject(method = "extractCapeState", at = @At("TAIL"))
    private void nxclient$cape(Avatar avatar, AvatarRenderState state, float partialTick, CallbackInfo ci) {
        if (avatar instanceof Player player && !Cosmetics.of(player.getScoreboardName()).wings().isEmpty()) {
            state.capeFlap = 0;
            state.capeLean = 0;
            state.capeLean2 = 0;
        }
    }
}
