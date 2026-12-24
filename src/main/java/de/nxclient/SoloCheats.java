package de.nxclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Abilities;

import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

/**
 * Cheats nur für die eigene Einzelspielerwelt.
 * Alle Werte werden auf dem eingebauten Server gesetzt. Auf fremden Servern
 * passiert deshalb nichts, und bei "Im LAN öffnen" wird alles zurückgesetzt.
 */
public final class SoloCheats {
    private static IntegratedServer lastServer;
    private static boolean flyApplied;
    private static boolean godApplied;
    private static int counter;

    private SoloCheats() {
    }

    public static void tick(Minecraft mc) {
        IntegratedServer server = mc.getSingleplayerServer();
        if (server == null || mc.player == null) {
            lastServer = null;
            return;
        }
        if (server != lastServer) {
            lastServer = server;
            // Räumt beim Betreten einer Welt alte, gespeicherte Rechte auf.
            flyApplied = true;
            godApplied = true;
        }
        if (++counter % 10 != 0) {
            return;
        }
        Set<Module> on = EnumSet.noneOf(Module.class);
        if (!server.isPublished()) {
            for (Module m : Module.values()) {
                if (m.category.solo && m.enabled) {
                    on.add(m);
                }
            }
        }
        boolean removeFly = flyApplied && !on.contains(Module.FLY);
        boolean removeGod = godApplied && !on.contains(Module.GOD);
        flyApplied = on.contains(Module.FLY);
        godApplied = on.contains(Module.GOD);
        UUID id = mc.player.getUUID();
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null) {
                abilities(player, on, removeFly, removeGod);
                attributes(player, on);
            }
        });
    }

    private static void abilities(ServerPlayer player, Set<Module> on, boolean removeFly, boolean removeGod) {
        if (player.isCreative() || player.isSpectator()) {
            return;
        }
        Abilities a = player.getAbilities();
        boolean changed = false;
        if (on.contains(Module.FLY) && !a.mayfly) {
            a.mayfly = true;
            changed = true;
        } else if (removeFly && a.mayfly) {
            a.mayfly = false;
            a.flying = false;
            changed = true;
        }
        if (on.contains(Module.GOD) && !a.invulnerable) {
            a.invulnerable = true;
            changed = true;
        } else if (removeGod && a.invulnerable) {
            a.invulnerable = false;
            changed = true;
        }
        if (changed) {
            player.onUpdateAbilities();
        }
    }

    private static void attributes(ServerPlayer player, Set<Module> on) {
        set(player, on, Module.SPEED, "speed", Attributes.MOVEMENT_SPEED, 1.0, Operation.ADD_MULTIPLIED_BASE);
        set(player, on, Module.JUMP, "jump", Attributes.JUMP_STRENGTH, 0.6, Operation.ADD_MULTIPLIED_BASE);
        set(player, on, Module.NOFALL, "nofall", Attributes.FALL_DAMAGE_MULTIPLIER, -1.0, Operation.ADD_MULTIPLIED_TOTAL);
        set(player, on, Module.BREAK, "break", Attributes.BLOCK_BREAK_SPEED, 4.0, Operation.ADD_MULTIPLIED_BASE);
        set(player, on, Module.REACH, "reach", Attributes.ENTITY_INTERACTION_RANGE, 3.0, Operation.ADD_VALUE);
        set(player, on, Module.REACH, "reach_block", Attributes.BLOCK_INTERACTION_RANGE, 3.0, Operation.ADD_VALUE);
    }

    private static void set(ServerPlayer player, Set<Module> on, Module module, String name,
                            Holder<Attribute> attribute, double amount, Operation operation) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        var id = NxClient.id(name);
        if (!on.contains(module)) {
            instance.removeModifier(id);
        } else if (instance.getModifier(id) == null) {
            instance.addTransientModifier(new AttributeModifier(id, amount, operation));
        }
    }
}
