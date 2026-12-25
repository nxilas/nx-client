package de.nxclient.builder;

import de.nxclient.NxClient;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Ein geladener Bauplan. In cells heißt null: diesen Platz in Ruhe lassen. */
public final class Plan {
    public static final int MAX_SIDE = 512;
    public static final int MAX_CELLS = 4_000_000;
    /** Mehr Kästchen zeigt die Vorschau nicht, sonst ruckelt es. */
    private static final int MAX_PREVIEW = 2500;

    public final String title;
    public final int w;
    public final int h;
    public final int l;
    public final int sink;
    public final BlockState[] cells;
    /** Zäune und Scheiben müssen sich nach dem Bauen noch verbinden (nur bei fertigen Plänen). */
    public final boolean connect;
    /** Orte der sichtbaren Blöcke für die Vorschau. */
    public final List<BlockPos> preview = new ArrayList<>();
    public int blocks;
    /** So viele Blocksorten aus der Datei kennt diese Version nicht. */
    public int unknown;

    Plan(String title, int w, int h, int l, int sink, boolean connect) {
        if (w < 1 || h < 1 || l < 1 || w > MAX_SIDE || h > MAX_SIDE || l > MAX_SIDE || (long) w * h * l > MAX_CELLS) {
            throw new TooBig();
        }
        this.title = title;
        this.w = w;
        this.h = h;
        this.l = l;
        this.sink = sink;
        this.connect = connect;
        this.cells = new BlockState[w * h * l];
    }

    static final class TooBig extends RuntimeException {
    }

    static Plan of(Blueprints.Entry entry, String title) {
        Blueprints.Draft draft = entry.make().get();
        Plan plan = new Plan(title, draft.w, draft.h, draft.l, draft.sink, true);
        Map<String, BlockState> states = new HashMap<>();
        for (int i = 0; i < draft.cells.length; i++) {
            if (draft.cells[i] != null) {
                plan.cells[i] = states.computeIfAbsent(draft.cells[i], plan::parse);
            }
        }
        plan.finish();
        return plan;
    }

    /** Liest einen Block wie "oak_stairs[facing=north]". Unbekanntes wird Luft. */
    BlockState parse(String text) {
        try {
            return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, text, false).blockState();
        } catch (Exception e) {
            NxClient.LOGGER.warn("Block im Bauplan ist unbekannt: {}", text);
            this.unknown++;
            return Blocks.AIR.defaultBlockState();
        }
    }

    int index(int x, int y, int z) {
        return (y * this.l + z) * this.w + x;
    }

    BlockState at(int x, int y, int z) {
        return x < 0 || y < 0 || z < 0 || x >= this.w || y >= this.h || z >= this.l ? null : this.cells[index(x, y, z)];
    }

    BlockPos pos(int index) {
        return new BlockPos(index % this.w, index / this.w / this.l, index / this.w % this.l);
    }

    private boolean open(int x, int y, int z) {
        BlockState state = at(x, y, z);
        return state == null || !state.canOcclude();
    }

    /** Zählt die Blöcke und sucht die von außen sichtbaren. */
    void finish() {
        List<BlockPos> shell = new ArrayList<>();
        for (int i = 0; i < this.cells.length; i++) {
            if (this.cells[i] == null || this.cells[i].isAir()) {
                continue;
            }
            this.blocks++;
            BlockPos p = pos(i);
            int x = p.getX();
            int y = p.getY();
            int z = p.getZ();
            if (open(x - 1, y, z) || open(x + 1, y, z) || open(x, y - 1, z) || open(x, y + 1, z)
                    || open(x, y, z - 1) || open(x, y, z + 1)) {
                shell.add(p);
            }
        }
        int step = shell.size() / MAX_PREVIEW + 1;
        for (int i = 0; i < shell.size(); i += step) {
            this.preview.add(shell.get(i));
        }
    }
}
