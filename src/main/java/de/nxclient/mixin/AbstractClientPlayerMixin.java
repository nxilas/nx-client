package de.nxclient.mixin;

import de.nxclient.cosmetic.Cosmetics;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tauscht das Cape aus. Die Elytra behält ihr normales Aussehen. */
@Mixin(AbstractClientPlayer.class)
public class AbstractClientPlayerMixin {
    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void nxclient$cape(CallbackInfoReturnable<PlayerSkin> cir) {
        Identifier cape = Cosmetics.cape(((AbstractClientPlayer) (Object) this).getScoreboardName());
        PlayerSkin skin = cir.getReturnValue();
        if (cape == null || skin == null) {
            return;
        }
        ClientAsset.Texture elytra = skin.elytra();
        if (elytra == null) {
            Identifier normal = Identifier.withDefaultNamespace("textures/entity/equipment/wings/elytra.png");
            elytra = new ClientAsset.ResourceTexture(normal, normal);
        }
        cir.setReturnValue(new PlayerSkin(skin.body(), new ClientAsset.ResourceTexture(cape, cape), elytra,
                skin.model(), skin.secure()));
    }

    /** Zeigt das Nx-Cape auch, wenn der Cape-Haken in den Skin-Optionen aus ist. */
    @Inject(method = "isModelPartShown", at = @At("RETURN"), cancellable = true, require = 0)
    private void nxclient$forceCape(PlayerModelPart part, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && part == PlayerModelPart.CAPE
                && Cosmetics.cape(((AbstractClientPlayer) (Object) this).getScoreboardName()) != null) {
            cir.setReturnValue(true);
        }
    }
}
