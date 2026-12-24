package de.nxclient;

import com.mojang.blaze3d.platform.InputConstants;
import de.nxclient.cosmetic.Cosmetics;
import de.nxclient.cosmetic.CosmeticsLayer;
import de.nxclient.cosmetic.SkinUpload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class NxClient implements ClientModInitializer {
    public static final String ID = "nxclient";
    public static final Logger LOGGER = LoggerFactory.getLogger("Nx Client");

    /** Ist nur wahr, während das Spiel die Helligkeit berechnet (siehe Mixins). */
    public static boolean lightUpdate;

    private static KeyMapping menuKey;
    private static KeyMapping zoomKey;
    private static float zoom = 1.0F;
    private static long lastFrame = System.nanoTime();

    @Override
    public void onInitializeClient() {
        Lang.load();
        Config.load();
        Crosshair.load();
        Cosmetics.load();

        KeyMapping.Category category = KeyMapping.Category.register(id("main"));
        menuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.nxclient.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));
        zoomKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.nxclient.zoom", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, category));

        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, id("hud"),
                (graphics, tracker) -> Hud.renderInGame(graphics));
        HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, original -> (graphics, tracker) -> {
            if (!Crosshair.renderInGame(graphics)) {
                original.render(graphics, tracker);
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(NxClient::tick);
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof AvatarRenderer<?> avatar) {
                helper.register(new CosmeticsLayer(avatar));
            }
        });
        MaceThroughWeb.register();
        LOGGER.info("Nx Client geladen");
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ID, path);
    }

    private static void tick(Minecraft mc) {
        while (menuKey.consumeClick()) {
            if (mc.screen == null) {
                mc.setScreen(new MenuScreen(null));
            }
        }
        if (Module.TITLE.enabled && mc.screen != null && mc.screen.getClass() == TitleScreen.class) {
            mc.setScreen(new NxTitleScreen());
        }
        Cosmetics.tick(mc);
        SkinUpload.tick(mc);
        QuickJoin.tick(mc);
        SoloCheats.tick(mc);
    }

    /** Wird pro Bild aufgerufen und verkleinert das Sichtfeld weich, solange die Taste gehalten wird. */
    public static float applyZoom(float fov) {
        long now = System.nanoTime();
        float seconds = Math.min((now - lastFrame) / 1.0e9F, 0.1F);
        lastFrame = now;
        boolean active = Module.ZOOM.enabled && zoomKey != null && zoomKey.isDown()
                && Minecraft.getInstance().screen == null;
        float target = active ? 0.25F : 1.0F;
        zoom += (target - zoom) * Math.min(1.0F, seconds * 14.0F);
        if (Math.abs(target - zoom) < 0.002F) {
            zoom = target;
        }
        return fov * zoom;
    }
}
