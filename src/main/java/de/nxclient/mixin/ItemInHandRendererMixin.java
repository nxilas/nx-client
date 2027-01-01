package de.nxclient.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import de.nxclient.Module;
import de.nxclient.SmallItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Zeichnet das Item in der eigenen Hand kleiner, wenn das Modul an ist. */
@Mixin(ItemInHandRenderer.class)
public class ItemInHandRendererMixin {
    @Inject(method = "renderItem", at = @At("HEAD"))
    private void nxclient$small(LivingEntity entity, ItemStack stack, ItemDisplayContext context, boolean leftHand,
                                PoseStack pose, MultiBufferSource buffer, int seed, CallbackInfo ci) {
        if (Module.SMALL_ITEMS.enabled && entity == Minecraft.getInstance().player && context.firstPerson()) {
            float s = SmallItems.raw();
            pose.scale(s, s, s);
        }
    }
}
