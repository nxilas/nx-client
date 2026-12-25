package de.nxclient;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Lässt ausgesuchte Pflanzen schneller wachsen, nur in der eigenen Welt. Ruft rund um den Spieler bei den Pflanzen
 * das normale Zufalls-Wachsen mehrmals auf, Schicht für Schicht, damit es die Leistung nicht sprengt.
 */
public final class GrowthSpeed {
    /** Aus, dann 2x, 5x, 25x, 100x, ganz schnell. */
    public static final int[] STEPS = {0, 2, 5, 25, 100, 1000};
    /** So viele Wachs-Schritte pro Pflanze und Tick höchstens. Reicht für "sofort". */
    private static final int CAP = 16;
    private static final int RADIUS = 24;
    private static final int HEIGHT = 49;

    public record Plant(String key, String de, String en, List<Block> blocks) {
        public String title() {
            return Lang.t(de, en);
        }
    }

    public static final List<Plant> PLANTS = List.of(
            plant("wheat", "Weizen", "Wheat", Blocks.WHEAT),
            plant("carrots", "Karotten", "Carrots", Blocks.CARROTS),
            plant("potatoes", "Kartoffeln", "Potatoes", Blocks.POTATOES),
            plant("beetroot", "Rüben", "Beetroot", Blocks.BEETROOTS),
            plant("sugar", "Zuckerrohr", "Sugar cane", Blocks.SUGAR_CANE),
            plant("bamboo", "Bambus", "Bamboo", Blocks.BAMBOO, Blocks.BAMBOO_SAPLING),
            plant("cactus", "Kaktus", "Cactus", Blocks.CACTUS),
            plant("kelp", "Seetang", "Kelp", Blocks.KELP),
            plant("cocoa", "Kakao", "Cocoa", Blocks.COCOA),
            plant("netherwart", "Netherwarze", "Nether wart", Blocks.NETHER_WART),
            plant("berries", "Süßbeeren", "Sweet berries", Blocks.SWEET_BERRY_BUSH),
            plant("melon", "Melone", "Melon", Blocks.MELON_STEM, Blocks.ATTACHED_MELON_STEM),
            plant("pumpkin", "Kürbis", "Pumpkin", Blocks.PUMPKIN_STEM, Blocks.ATTACHED_PUMPKIN_STEM),
            plant("saplings", "Setzlinge", "Saplings", Blocks.OAK_SAPLING, Blocks.SPRUCE_SAPLING, Blocks.BIRCH_SAPLING,
                    Blocks.JUNGLE_SAPLING, Blocks.ACACIA_SAPLING, Blocks.DARK_OAK_SAPLING, Blocks.CHERRY_SAPLING,
                    Blocks.PALE_OAK_SAPLING, Blocks.MANGROVE_PROPAGULE),
            plant("grass", "Gras breitet sich aus", "Grass spreads", Blocks.GRASS_BLOCK),
            plant("mycelium", "Myzel", "Mycelium", Blocks.MYCELIUM),
            plant("mushrooms", "Pilze", "Mushrooms", Blocks.RED_MUSHROOM, Blocks.BROWN_MUSHROOM),
            plant("cavevines", "Höhlenranken", "Cave vines", Blocks.CAVE_VINES),
            plant("vines", "Ranken", "Vines", Blocks.TWISTING_VINES, Blocks.WEEPING_VINES, Blocks.VINE),
            plant("chorus", "Chorus", "Chorus", Blocks.CHORUS_FLOWER),
            plant("dripstone", "Tropfstein", "Dripstone", Blocks.POINTED_DRIPSTONE));

    /** Stufe je Pflanze (Index in STEPS). 0 = aus. */
    private static final int[] levels = new int[PLANTS.size()];
    private static Map<Block, Integer> lookup;
    private static int cursor;

    private GrowthSpeed() {
    }

    private static Plant plant(String key, String de, String en, Block... blocks) {
        return new Plant(key, de, en, List.of(blocks));
    }

    public static int level(int plant) {
        return levels[plant];
    }

    public static void setLevel(int plant, int step) {
        levels[plant] = Math.floorMod(step, STEPS.length);
        lookup = null;
    }

    public static String label(int plant) {
        int step = levels[plant];
        return step == 0 ? Lang.t("Aus", "Off") : STEPS[step] >= 1000 ? Lang.t("Max", "Max") : STEPS[step] + "x";
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(GrowthSpeed::tick);
    }

    private static Map<Block, Integer> lookup() {
        if (lookup == null) {
            Map<Block, Integer> map = new HashMap<>();
            for (int i = 0; i < PLANTS.size(); i++) {
                if (levels[i] > 0) {
                    for (Block block : PLANTS.get(i).blocks()) {
                        map.put(block, STEPS[levels[i]]);
                    }
                }
            }
            lookup = map;
        }
        return lookup;
    }

    private static void tick(net.minecraft.server.MinecraftServer server) {
        if (!Module.GROWTH.enabled || lookup().isEmpty()) {
            return;
        }
        cursor = (cursor + 1) % HEIGHT;
        for (ServerLevel level : server.getAllLevels()) {
            for (ServerPlayer player : level.players()) {
                around(level, player.blockPosition());
            }
        }
    }

    /** Behandelt pro Tick eine waagerechte Schicht rund um den Spieler. */
    private static void around(ServerLevel level, BlockPos center) {
        RandomSource random = level.getRandom();
        int y = center.getY() - 24 + cursor;
        if (y < level.getMinY() || y >= level.getMinY() + level.getHeight()) {
            return;
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        Map<Block, Integer> wanted = lookup();
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                pos.set(center.getX() + x, y, center.getZ() + z);
                Integer factor = wanted.get(level.getBlockState(pos).getBlock());
                if (factor == null) {
                    continue;
                }
                int times = Math.min(factor, CAP);
                for (int i = 0; i < times; i++) {
                    BlockState state = level.getBlockState(pos);
                    if (!wanted.containsKey(state.getBlock()) || !state.isRandomlyTicking()) {
                        break;
                    }
                    state.randomTick(level, pos, random);
                }
            }
        }
    }
}
