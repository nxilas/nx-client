package de.nxclient;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.Locale;

/**
 * Block-Entferner für die eigene Welt: tippt man einen Blocknamen in den Chat, verschwinden alle diese Blöcke im
 * Chunk, in dem man steht. Alles läuft über den eingebauten Server, darum passiert auf fremden Servern nichts.
 * Ein einzelner Punkt löscht den Block, den man gerade anschaut.
 */
public final class ChunkClear {
    /** Setzt den Block auf Luft, ohne dass Kisten ihren Inhalt fallen lassen oder Nachbarblöcke nachrücken. */
    private static final int FLAGS = 2 | 816;

    private ChunkClear() {
    }

    public static void register() {
        ClientSendMessageEvents.ALLOW_CHAT.register(ChunkClear::onChat);
    }

    /** false bricht das Senden ab: Dann war es ein Befehl zum Löschen und keine normale Nachricht. */
    private static boolean onChat(String message) {
        Minecraft mc = Minecraft.getInstance();
        if (!Module.CLEAR.enabled) {
            return true;
        }
        IntegratedServer server = mc.getSingleplayerServer();
        // Nur in der eigenen Welt und nicht, wenn sie im LAN offen ist.
        if (server == null || server.isPublished() || mc.player == null || mc.level == null) {
            return true;
        }
        String text = message.trim();
        boolean look = text.equals(".") || text.equals("#");
        if (text.startsWith("#") || text.startsWith(".")) {
            text = text.substring(1).trim();
        }
        Block block;
        if (look || text.isEmpty()) {
            if (!(mc.hitResult instanceof BlockHitResult hit)) {
                note(mc, Lang.t("Schau einen Block an und tippe einen Punkt.", "Look at a block and type a dot."));
                return false;
            }
            block = mc.level.getBlockState(hit.getBlockPos()).getBlock();
            if (block == Blocks.AIR) {
                note(mc, Lang.t("Da ist kein Block.", "There is no block there."));
                return false;
            }
        } else {
            String name = text.toLowerCase(Locale.ROOT).replace(' ', '_');
            try {
                block = BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, name, false).blockState().getBlock();
            } catch (CommandSyntaxException notABlock) {
                // Kein Blockname: als ganz normale Nachricht weiterschicken.
                return true;
            }
            if (block == Blocks.AIR) {
                return true;
            }
        }
        clear(mc, server, block);
        return false;
    }

    /** Entfernt diesen Block im eigenen Chunk. Für die Sprachsteuerung. */
    public static void clear(Block block) {
        Minecraft mc = Minecraft.getInstance();
        IntegratedServer server = mc.getSingleplayerServer();
        if (block == null || block == Blocks.AIR || server == null || server.isPublished()
                || mc.player == null || mc.level == null) {
            return;
        }
        clear(mc, server, block);
    }

    private static void clear(Minecraft mc, IntegratedServer server, Block block) {
        ResourceKey<Level> world = mc.level.dimension();
        BlockPos center = mc.player.blockPosition();
        String shown = block.getName().getString();
        server.execute(() -> {
            ServerLevel level = server.getLevel(world);
            if (level == null) {
                return;
            }
            ChunkPos chunk = new ChunkPos(center);
            BlockState air = Blocks.AIR.defaultBlockState();
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            int top = level.getMinY() + level.getHeight();
            int removed = 0;
            for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x++) {
                for (int z = chunk.getMinBlockZ(); z <= chunk.getMaxBlockZ(); z++) {
                    for (int y = level.getMinY(); y < top; y++) {
                        pos.set(x, y, z);
                        if (level.getBlockState(pos).is(block)) {
                            level.setBlock(pos, air, FLAGS);
                            removed++;
                        }
                    }
                }
            }
            int done = removed;
            mc.execute(() -> note(mc, done == 0
                    ? Lang.t("Kein ", "No ") + shown + Lang.t(" in diesem Chunk.", " in this chunk.")
                    : done + "x " + shown + Lang.t(" entfernt.", " removed.")));
        });
    }

    private static void note(Minecraft mc, String text) {
        if (mc.player != null) {
            mc.player.displayClientMessage(Component.literal("[Nx] " + text), false);
        }
    }
}
