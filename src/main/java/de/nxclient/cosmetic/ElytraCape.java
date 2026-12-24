package de.nxclient.cosmetic;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import de.nxclient.NxClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.object.equipment.ElytraModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

import java.util.Map;
import java.util.WeakHashMap;

/** Mit Elytra verschwindet das Cape. Darum bekommt die Elytra das Muster vom Cape, richtig herum auf beiden Flügeln. */
public final class ElytraCape {
    private record Pair(Identifier left, Identifier right) {
    }

    private static final Map<DynamicTexture, Pair> READY = new WeakHashMap<>();
    private static int number;

    private final ElytraModel left;
    private final ElytraModel right;

    public ElytraCape(EntityRendererProvider.Context context) {
        this.left = new ElytraModel(context.bakeLayer(ModelLayers.ELYTRA));
        this.right = new ElytraModel(context.bakeLayer(ModelLayers.ELYTRA));
        this.left.root().getChild("right_wing").visible = false;
        this.right.root().getChild("left_wing").visible = false;
    }

    /** Wahr, wenn wir die Elytra selbst zeichnen. Dann lässt Minecraft seine weg. */
    public static boolean active(AvatarRenderState state) {
        return find(state) != null;
    }

    private static Pair find(AvatarRenderState state) {
        Minecraft mc = Minecraft.getInstance();
        if (state.isInvisible || mc.level == null || !state.chestEquipment.has(DataComponents.GLIDER)
                || !(mc.level.getEntity(state.id) instanceof Player player)) {
            return null;
        }
        Identifier cape = Cosmetics.cape(player.getScoreboardName());
        if (cape == null || !(mc.getTextureManager().getTexture(cape) instanceof DynamicTexture texture)
                || texture.getPixels() == null) {
            return null;
        }
        return READY.computeIfAbsent(texture, t -> {
            number++;
            return new Pair(build(t.getPixels(), "left_" + number, false), build(t.getPixels(), "right_" + number, true));
        });
    }

    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state) {
        Pair pair = find(state);
        if (pair == null) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(0.0F, 0.0F, 0.125F);
        collector.submitModel(this.left, state, poseStack, RenderTypes.armorCutoutNoCull(pair.left()), light,
                OverlayTexture.NO_OVERLAY, state.outlineColor, null);
        collector.submitModel(this.right, state, poseStack, RenderTypes.armorCutoutNoCull(pair.right()), light,
                OverlayTexture.NO_OVERLAY, state.outlineColor, null);
        poseStack.popPose();
    }

    /** Elytra-Fläche: 10 x 20 Einheiten, vorne ab 24/2 und hinten ab 36/2. Das Cape ist 10 x 16 ab 1/1. */
    private static Identifier build(NativeImage cape, String name, boolean mirror) {
        int s = Math.max(1, cape.getWidth() / 64);
        NativeImage out = new NativeImage(64 * s, 32 * s, true);
        int edge = 0xFF000000 | cape.getPixel(0, Math.min(cape.getHeight() - 1, 8 * s));
        for (int y = 0; y < 22 * s; y++) {
            for (int x = 22 * s; x < 46 * s; x++) {
                out.setPixel(x, y, edge);
            }
        }
        for (int y = 0; y < 20 * s; y++) {
            int from = Math.clamp(y - 2 * s, 0, 16 * s - 1);
            // Unten werden die Ecken stufenweise schmaler.
            int cut = Math.max(0, y / s - 16);
            for (int x = 0; x < 10 * s; x++) {
                int color = x < cut * s || x >= (10 - cut) * s ? 0
                        : 0xFF000000 | cape.getPixel(s + x, s + from);
                int u = mirror ? 10 * s - 1 - x : x;
                out.setPixel(24 * s + u, 2 * s + y, color);
                out.setPixel(36 * s + u, 2 * s + y, color);
            }
        }
        Identifier id = NxClient.id("elytra/" + name);
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "Nx Elytra " + name, out));
        return id;
    }
}
