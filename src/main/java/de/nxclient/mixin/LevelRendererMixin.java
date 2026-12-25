package de.nxclient.mixin;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import de.nxclient.WorldLight;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.LevelRenderer;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Die Welt ist fertig gezeichnet, die Hand noch nicht: Genau jetzt kommt das Licht der Nx-Shader dazu. */
@Mixin(LevelRenderer.class)
public class LevelRendererMixin {
    @Inject(method = "renderLevel", at = @At("TAIL"))
    private void nxclient$light(GraphicsResourceAllocator resources, DeltaTracker delta, boolean outline, Camera camera,
                                Matrix4f view, Matrix4f projection, Matrix4f culling, GpuBufferSlice fog,
                                Vector4f fogColor, boolean sky, CallbackInfo ci) {
        WorldLight.render(resources, delta, camera, view, projection);
    }
}
