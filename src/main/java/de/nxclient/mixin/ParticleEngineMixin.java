package de.nxclient.mixin;

import de.nxclient.ParticleFilter;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Blendet Partikel aus. Der Partikel wird weiter erzeugt, aber nicht angezeigt:
 * Feuerwerk stürzt sonst ab, weil es mit dem erzeugten Partikel weiterarbeitet.
 */
@Mixin(ParticleEngine.class)
public class ParticleEngineMixin {
    @Inject(method = "createParticle", at = @At("HEAD"))
    private void nxclient$begin(ParticleOptions options, double x, double y, double z,
                                double dx, double dy, double dz, CallbackInfoReturnable<Particle> cir) {
        ParticleFilter.begin(options);
    }

    @Inject(method = "createParticle", at = @At("RETURN"))
    private void nxclient$end(ParticleOptions options, double x, double y, double z,
                              double dx, double dy, double dz, CallbackInfoReturnable<Particle> cir) {
        ParticleFilter.end();
    }

    @Inject(method = "add", at = @At("HEAD"), cancellable = true)
    private void nxclient$hide(Particle particle, CallbackInfo ci) {
        if (ParticleFilter.hideCurrent()) {
            ci.cancel();
        }
    }
}
