package de.nxclient;

import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Findet einen Block zu dem, was man sagt oder tippt. Erlaubt den Spielnamen (z. B. "Diamanterz"), den englischen
 * Namen (z. B. "diamond_ore" oder "diamond ore") und verzeiht kleine Tippfehler.
 */
public final class BlockNames {
    private static Map<String, Block> display;

    private BlockNames() {
    }

    private static synchronized Map<String, Block> map() {
        if (display == null) {
            Map<String, Block> m = new HashMap<>();
            for (Block block : BuiltInRegistries.BLOCK) {
                if (block == Blocks.AIR || block == Blocks.CAVE_AIR || block == Blocks.VOID_AIR) {
                    continue;
                }
                String name = block.getName().getString().trim();
                if (!name.isEmpty() && name.length() <= 60) {
                    m.putIfAbsent(name.toLowerCase(Locale.ROOT), block);
                }
            }
            display = m;
        }
        return display;
    }

    /** Alle Spielnamen, für die Grammatik der Spracherkennung. */
    public static List<String> phrases() {
        return new ArrayList<>(map().keySet());
    }

    /** Passender Block oder null. */
    public static Block resolve(String text) {
        if (text == null) {
            return null;
        }
        String t = text.trim().toLowerCase(Locale.ROOT);
        if (t.isEmpty()) {
            return null;
        }
        Block block = map().get(t);
        if (block != null) {
            return block;
        }
        block = parse(t.replace(' ', '_'));
        if (block != null) {
            return block;
        }
        block = parse(t);
        if (block != null) {
            return block;
        }
        // Kleine Fehler verzeihen: den ähnlichsten Spielnamen suchen.
        int limit = Math.max(1, t.length() / 4);
        Block best = null;
        int bestDistance = limit + 1;
        for (Map.Entry<String, Block> entry : map().entrySet()) {
            int d = distance(t, entry.getKey(), bestDistance);
            if (d < bestDistance) {
                bestDistance = d;
                best = entry.getValue();
            }
        }
        return best;
    }

    private static Block parse(String id) {
        try {
            Block block = BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, id, false).blockState().getBlock();
            return block == Blocks.AIR ? null : block;
        } catch (Exception notABlock) {
            return null;
        }
    }

    /** Wie viele Buchstaben man ändern müsste. Bricht ab, sobald es über max geht. */
    private static int distance(String a, String b, int max) {
        if (Math.abs(a.length() - b.length()) > max) {
            return max + 1;
        }
        int[] prev = new int[b.length() + 1];
        int[] cur = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            prev[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            cur[0] = i;
            int rowMin = cur[0];
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
                rowMin = Math.min(rowMin, cur[j]);
            }
            if (rowMin > max) {
                return max + 1;
            }
            int[] swap = prev;
            prev = cur;
            cur = swap;
        }
        return prev[b.length()];
    }
}
