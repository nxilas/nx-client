package de.nxclient.builder;

import de.nxclient.Lang;
import de.nxclient.NxClient;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/** Eigene Baupläne aus dem Ordner nx-bauplaene: .litematic, .schem und .nbt. */
public final class PlanFiles {
    public static final Path FOLDER = FabricLoader.getInstance().getGameDir().resolve("nx-bauplaene");
    private static final long MAX_BYTES = 512L << 20;

    private PlanFiles() {
    }

    private static String ending(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.substring(name.lastIndexOf('.') + 1);
    }

    private static boolean fits(Path file) {
        return List.of("litematic", "schem", "nbt").contains(ending(file));
    }

    public static String title(Path file) {
        String name = file.getFileName().toString();
        return name.substring(0, name.lastIndexOf('.'));
    }

    public static List<Path> list() {
        try {
            Files.createDirectories(FOLDER);
            try (Stream<Path> files = Files.list(FOLDER)) {
                return files.filter(f -> Files.isRegularFile(f) && fits(f)).sorted().toList();
            }
        } catch (Exception e) {
            NxClient.LOGGER.warn("Baupläne konnten nicht gelesen werden", e);
            return List.of();
        }
    }

    /** Kopiert hineingezogene Dateien in den Ordner. Gibt zurück, wie viele es waren. */
    public static int add(List<Path> files) {
        int count = 0;
        for (Path file : files) {
            if (!Files.isRegularFile(file) || !fits(file)) {
                continue;
            }
            try {
                Files.createDirectories(FOLDER);
                Path target = FOLDER.resolve(file.getFileName().toString());
                if (!Files.exists(target) || !Files.isSameFile(file, target)) {
                    Files.copy(file, target, StandardCopyOption.REPLACE_EXISTING);
                }
                count++;
            } catch (Exception e) {
                NxClient.LOGGER.warn("Bauplan konnte nicht kopiert werden", e);
            }
        }
        return count;
    }

    /** Lädt eine Datei. Bei einem Fehler steht der Grund in der Meldung und es kommt null zurück. */
    public static Plan load(Path file) {
        try {
            CompoundTag root = NbtIo.readCompressed(file, NbtAccounter.create(MAX_BYTES));
            Plan plan = switch (ending(file)) {
                case "litematic" -> litematic(root, title(file));
                case "schem" -> schem(root, title(file));
                default -> structure(root, title(file));
            };
            plan.finish();
            if (plan.blocks == 0) {
                AutoBuilder.say(Lang.t("In diesem Bauplan sind keine Blöcke.", "This plan has no blocks."));
                return null;
            }
            return plan;
        } catch (Plan.TooBig e) {
            AutoBuilder.say(Lang.t("Dieser Bauplan ist zu groß.", "This plan is too big."));
        } catch (Exception e) {
            NxClient.LOGGER.warn("Bauplan konnte nicht geladen werden: {}", file, e);
            AutoBuilder.say(Lang.t("Diese Datei kann ich nicht lesen.", "I can't read this file."));
        }
        return null;
    }

    private static BlockState[] palette(Plan plan, ListTag list) {
        BlockState[] out = new BlockState[list.size()];
        for (int i = 0; i < out.length; i++) {
            CompoundTag tag = list.getCompoundOrEmpty(i);
            String name = renamed(tag.getStringOr("Name", "minecraft:air"));
            tag.putString("Name", name);
            BlockState state = NbtUtils.readBlockState(BuiltInRegistries.BLOCK, tag);
            if (state.isAir() && !name.endsWith("air")) {
                plan.unknown++;
            }
            out[i] = state.is(Blocks.STRUCTURE_VOID) ? null : state;
        }
        return out;
    }

    /** Blöcke, die in neueren Versionen anders heißen. */
    private static String renamed(String name) {
        return switch (name) {
            case "minecraft:grass" -> "minecraft:short_grass";
            case "minecraft:chain" -> "minecraft:iron_chain";
            default -> name;
        };
    }

    private static Plan litematic(CompoundTag root, String title) {
        CompoundTag regions = root.getCompoundOrEmpty("Regions");
        int[] min = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE};
        int[] max = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (String key : regions.keySet()) {
            int[] box = box(regions.getCompoundOrEmpty(key));
            for (int i = 0; i < 3; i++) {
                min[i] = Math.min(min[i], box[i]);
                max[i] = Math.max(max[i], box[i] + box[i + 3]);
            }
        }
        if (regions.keySet().isEmpty()) {
            throw new IllegalArgumentException("Keine Bereiche");
        }
        Plan plan = new Plan(title, max[0] - min[0], max[1] - min[1], max[2] - min[2], 0, false);
        for (String key : regions.keySet()) {
            CompoundTag region = regions.getCompoundOrEmpty(key);
            int[] box = box(region);
            BlockState[] palette = palette(plan, region.getListOrEmpty("BlockStatePalette"));
            int[] ids = Packed.longs(region.getLongArray("BlockStates").orElseThrow(), palette.length, box[3] * box[4] * box[5]);
            for (int i = 0; i < ids.length; i++) {
                int x = box[0] - min[0] + i % box[3];
                int y = box[1] - min[1] + i / box[3] / box[5];
                int z = box[2] - min[2] + i / box[3] % box[5];
                BlockState state = palette[ids[i]];
                int at = plan.index(x, y, z);
                // Bereiche dürfen sich überlappen: Luft löscht dann keinen Block.
                if (state != null && (plan.cells[at] == null || !state.isAir())) {
                    plan.cells[at] = state;
                }
            }
        }
        return plan;
    }

    /** Kleinste Ecke und Größe eines Bereichs. Bei Litematica kann die Größe negativ sein. */
    private static int[] box(CompoundTag region) {
        CompoundTag at = region.getCompoundOrEmpty("Position");
        CompoundTag size = region.getCompoundOrEmpty("Size");
        int[] out = new int[6];
        String[] axes = {"x", "y", "z"};
        for (int i = 0; i < 3; i++) {
            int s = size.getIntOr(axes[i], 0);
            out[i] = at.getIntOr(axes[i], 0) + (s < 0 ? s + 1 : 0);
            out[i + 3] = Math.abs(s);
        }
        return out;
    }

    private static Plan schem(CompoundTag root, String title) {
        // Version 3 steckt alles noch einmal in "Schematic" und "Blocks".
        CompoundTag main = root.getCompound("Schematic").orElse(root);
        CompoundTag blocks = main.getCompound("Blocks").orElse(main);
        Plan plan = new Plan(title, main.getShortOr("Width", (short) 0) & 0xFFFF, main.getShortOr("Height", (short) 0) & 0xFFFF,
                main.getShortOr("Length", (short) 0) & 0xFFFF, 0, false);
        CompoundTag names = blocks.getCompoundOrEmpty("Palette");
        int top = 0;
        for (String name : names.keySet()) {
            top = Math.max(top, names.getIntOr(name, 0));
        }
        if (top > Plan.MAX_CELLS) {
            throw new IllegalArgumentException("Palette kaputt");
        }
        BlockState[] palette = new BlockState[top + 1];
        for (String name : names.keySet()) {
            int bracket = name.indexOf('[');
            String id = bracket < 0 ? name : name.substring(0, bracket);
            BlockState state = plan.parse(renamed(id) + (bracket < 0 ? "" : name.substring(bracket)));
            palette[names.getIntOr(name, 0)] = state.is(Blocks.STRUCTURE_VOID) ? null : state;
        }
        byte[] data = blocks.getByteArray(blocks == main ? "BlockData" : "Data").orElseThrow();
        int[] ids = Packed.varints(data, plan.cells.length);
        for (int i = 0; i < ids.length; i++) {
            plan.cells[i] = palette[ids[i]];
        }
        return plan;
    }

    /** Dateien vom Konstruktionsblock. */
    private static Plan structure(CompoundTag root, String title) {
        ListTag size = root.getListOrEmpty("size");
        Plan plan = new Plan(title, size.getIntOr(0, 0), size.getIntOr(1, 0), size.getIntOr(2, 0), 0, false);
        ListTag list = root.getListOrEmpty("palette");
        BlockState[] palette = palette(plan, list.isEmpty() ? root.getListOrEmpty("palettes").getListOrEmpty(0) : list);
        ListTag blocks = root.getListOrEmpty("blocks");
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag block = blocks.getCompoundOrEmpty(i);
            ListTag at = block.getListOrEmpty("pos");
            int x = at.getIntOr(0, -1);
            int y = at.getIntOr(1, -1);
            int z = at.getIntOr(2, -1);
            if (x >= 0 && y >= 0 && z >= 0 && x < plan.w && y < plan.h && z < plan.l) {
                plan.cells[plan.index(x, y, z)] = palette[block.getIntOr("state", 0)];
            }
        }
        return plan;
    }
}
