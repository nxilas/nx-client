package de.nxclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.UUID;

/**
 * Fliegen und Speed, nur in der eigenen Einzelspielerwelt.
 * Die Werte werden auf dem eingebauten Server gesetzt. Auf fremden Servern und
 * bei "Im LAN öffnen" passiert hier nichts bzw. alles wird zurückgesetzt.
 */
public final class SoloCheats {
    private static final Identifier SPEED_ID = NxClient.id("speed");

    private static IntegratedServer lastServer;
    private static boolean flyApplied;
    private static int counter;

    private SoloCheats() {
    }

    /** Wahr, wenn man allein in der eigenen Welt spielt. */
    public static boolean allowed(Minecraft mc) {
        IntegratedServer server = mc.getSingleplayerServer();
        return mc.hasSingleplayerServer() && server != null && !server.isPublished();
    }

    public static void tick(Minecraft mc) {
        IntegratedServer server = mc.getSingleplayerServer();
        if (server == null || mc.player == null) {
            lastServer = null;
            return;
        }
        if (server != lastServer) {
            lastServer = server;
            // Räumt beim Betreten einer Welt ein altes, gespeichertes Flugrecht auf.
            flyApplied = true;
        }
        if (++counter % 10 != 0) {
            return;
        }
        boolean allowed = allowed(mc);
        boolean fly = allowed && Module.FLY.enabled;
        boolean speed = allowed && Module.SPEED.enabled;
        boolean removeFly = !fly && flyApplied;
        flyApplied = fly;
        UUID id = mc.player.getUUID();
        server.execute(() -> apply(server.getPlayerList().getPlayer(id), fly, removeFly, speed));
    }

    private static void apply(ServerPlayer player, boolean fly, boolean removeFly, boolean speed) {
        if (player == null) {
            return;
        }
        if (!player.isCreative() && !player.isSpectator()) {
            if (fly && !player.getAbilities().mayfly) {
                player.getAbilities().mayfly = true;
                player.onUpdateAbilities();
            } else if (removeFly && player.getAbilities().mayfly) {
                player.getAbilities().mayfly = false;
                player.getAbilities().flying = false;
                player.onUpdateAbilities();
            }
        }
        AttributeInstance attribute = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (attribute == null) {
            return;
        }
        if (speed) {
            if (attribute.getModifier(SPEED_ID) == null) {
                attribute.addTransientModifier(new AttributeModifier(
                        SPEED_ID, 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            }
        } else {
            attribute.removeModifier(SPEED_ID);
        }
    }
}
