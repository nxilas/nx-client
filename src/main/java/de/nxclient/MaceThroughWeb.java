package de.nxclient;

import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Mit dem Streitkolben durch Spinnweben schlagen.
 * Läuft komplett auf dem eingebauten Server der eigenen Welt und kann deshalb
 * auf fremden Servern nichts bewirken.
 */
public final class MaceThroughWeb {
    private MaceThroughWeb() {
    }

    public static void register() {
        AttackBlockCallback.EVENT.register((player, level, hand, pos, side) -> hit(player, level, pos));
    }

    private static InteractionResult hit(Player player, Level level, BlockPos pos) {
        if (!Module.MACE.enabled || !(level instanceof ServerLevel server) || server.getServer().isPublished()
                || player.isSpectator() || !player.getMainHandItem().is(Items.MACE)
                || !level.getBlockState(pos).is(Blocks.COBWEB)) {
            return InteractionResult.PASS;
        }
        double reach = player.entityInteractionRange();
        Vec3 start = player.getEyePosition();
        Vec3 look = player.getLookAngle().scale(reach);
        // COLLIDER: Spinnweben halten den Strahl nicht auf, feste Blöcke schon.
        Vec3 end = level.clip(new ClipContext(start, start.add(look),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getLocation();
        EntityHitResult target = ProjectileUtil.getEntityHitResult(player, start, end,
                player.getBoundingBox().expandTowards(look).inflate(1.0),
                e -> e instanceof LivingEntity && e.isPickable() && !e.isSpectator(), reach * reach);
        if (target == null) {
            return InteractionResult.PASS;
        }
        player.attack(target.getEntity());
        return InteractionResult.SUCCESS;
    }
}
