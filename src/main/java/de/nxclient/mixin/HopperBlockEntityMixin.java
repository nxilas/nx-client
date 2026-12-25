package de.nxclient.mixin;

import de.nxclient.HopperSpeed;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Macht Trichter schneller (siehe HopperSpeed). */
@Mixin(HopperBlockEntity.class)
public class HopperBlockEntityMixin {
    /** Verhindert, dass sich die zusätzlichen Durchläufe selbst wieder aufrufen. */
    @Unique
    private static boolean nxclient$repeating;

    @Shadow
    private int cooldownTime;

    @ModifyVariable(method = "setCooldown", at = @At("HEAD"), argsOnly = true)
    private int nxclient$pause(int ticks) {
        return HopperSpeed.pause(ticks);
    }

    @Inject(method = "pushItemsTick", at = @At("TAIL"))
    private static void nxclient$repeat(Level level, BlockPos pos, BlockState state, HopperBlockEntity hopper, CallbackInfo ci) {
        if (nxclient$repeating) {
            return;
        }
        nxclient$repeating = true;
        try {
            // Pause 0 heißt: Es gab nichts zu bewegen, dann ist für diesen Tick Schluss.
            for (int i = HopperSpeed.extraRuns(); i > 0 && ((HopperBlockEntityMixin) (Object) hopper).cooldownTime > 0; i--) {
                HopperBlockEntity.pushItemsTick(level, pos, state, hopper);
            }
        } finally {
            nxclient$repeating = false;
        }
    }
}
