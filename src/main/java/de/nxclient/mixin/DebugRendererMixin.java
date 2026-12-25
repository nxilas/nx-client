package de.nxclient.mixin;

import de.nxclient.MaceHitboxes;
import de.nxclient.Music;
import de.nxclient.builder.AutoBuilder;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.debug.DebugRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Zeichnet die Hitboxen an derselben Stelle, an der es auch F3 + B macht. */
@Mixin(DebugRenderer.class)
public class DebugRendererMixin {
    @Inject(method = "emitGizmos", at = @At("TAIL"))
    private void nxclient$hitboxes(Frustum frustum, double x, double y, double z, float partialTick, CallbackInfo ci) {
        MaceHitboxes.emit(partialTick);
        Music.emit(partialTick);
        AutoBuilder.emit();
    }
}
