package de.nxclient;

import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;

/**
 * Zeigt die normale Hitbox anderer Spieler, solange ein Mace in der Hotbar liegt.
 * Wie bei F3 + B: gleiche Größe, nicht durch Wände und nicht bei unsichtbaren Spielern.
 */
public final class MaceHitboxes {
    private MaceHitboxes() {
    }

    private static boolean maceInHotbar(Player player) {
        for (int slot = 0; slot < 9; slot++) {
            if (player.getInventory().getItem(slot).is(Items.MACE)) {
                return true;
            }
        }
        return false;
    }

    public static void emit(float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (!Module.HITBOX.enabled || mc.player == null || mc.level == null || !maceInHotbar(mc.player)) {
            return;
        }
        for (Player other : mc.level.players()) {
            if (other == mc.player || other.isInvisible() || other.isSpectator() || !other.isAlive()) {
                continue;
            }
            AABB box = other.getBoundingBox().move(other.getPosition(partialTick).subtract(other.position()));
            Gizmos.cuboid(box, GizmoStyle.stroke(Ui.ACCENT, 3.0F));
        }
    }
}
