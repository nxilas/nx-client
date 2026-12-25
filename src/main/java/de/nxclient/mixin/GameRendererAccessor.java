package de.nxclient.mixin;

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Öffnet die Stelle, an der Minecraft selbst Bild-Effekte einschaltet, z. B. beim Zuschauen als Creeper. */
@Mixin(GameRenderer.class)
public interface GameRendererAccessor {
    @Invoker("setPostEffect")
    void nxclient$setPostEffect(Identifier id);
}
