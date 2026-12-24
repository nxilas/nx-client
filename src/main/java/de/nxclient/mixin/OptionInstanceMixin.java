package de.nxclient.mixin;

import de.nxclient.Module;
import de.nxclient.NxClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Fullbright: liefert nur während der Lichtberechnung einen hohen Helligkeitswert. */
@Mixin(OptionInstance.class)
public class OptionInstanceMixin {
    @Inject(method = "get", at = @At("HEAD"), cancellable = true)
    private void nxclient$fullbright(CallbackInfoReturnable<Object> cir) {
        if (NxClient.lightUpdate && Module.FULLBRIGHT.enabled
                && (Object) this == Minecraft.getInstance().options.gamma()) {
            cir.setReturnValue(15.0);
        }
    }
}
