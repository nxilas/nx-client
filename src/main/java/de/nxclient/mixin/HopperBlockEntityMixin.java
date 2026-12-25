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
        int extra = HopperSpeed.extraRuns();
        if (extra <= 0) {
            return;
        }
        nxclient$repeating = true;
        try {
            HopperBlockEntityMixin self = (HopperBlockEntityMixin) (Object) hopper;
            for (int i = 0; i < extra; i++) {
                // Pause zurücksetzen, sonst würde der nächste Durchlauf sofort wieder abbrechen.
                self.cooldownTime = 0;
                HopperBlockEntity.pushItemsTick(level, pos, state, hopper);
            }
        } finally {
            nxclient$repeating = false;
        }
    }
}
