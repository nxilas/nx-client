package de.nxclient.builder;

import de.nxclient.NxClient;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** Ein geladener Bauplan. null heißt: diesen Platz in Ruhe lassen. */
public final class Plan {
    /** Grenzen für eigene Dateien. */
    public static final int MAX_SIDE = 512;
    public static final int MAX_CELLS = 4_000_000;
    /** Mehr Kästchen zeigt die Vorschau nicht, sonst ruckelt es. */
    private static final int MAX_PREVIEW = 2500;

    public final String title;
    public final int w;
    public final int h;
    public final int l;
    public final int sink;
    /** Pro Platz eine Nummer aus der Palette, 0 = null. So passen auch 50 Millionen Plätze in den Speicher. */
    final char[] ids;
    private final List<BlockState> palette = new ArrayList<>();
    private final Map<BlockState, Character> numbers = new IdentityHashMap<>();
    /** Zäune und Scheiben müssen sich nach dem Bauen noch verbinden (nur bei fertigen Plänen). */
    public final boolean connect;
    /** Orte der sichtbaren Blöcke für die Vorschau. */
    public final List<BlockPos> preview = new ArrayList<>();
    public int blocks;
    /** So viele Blocksorten aus der Datei kennt diese Version nicht. */
    public int unknown;

    Plan(String title, int w, int h, int l, int sink, boolean connect, char[] ids) {
        this.title = title;
        this.w = w;
        this.h = h;
        this.l = l;
        this.sink = sink;
        this.connect = connect;
        this.ids = ids;
        this.palette.add(null);
    }

    static Plan file(String title, int w, int h, int l) {
        if (w < 1 || h < 1 || l < 1 || w > MAX_SIDE || h > MAX_SIDE || l > MAX_SIDE || (long) w * h * l > MAX_CELLS) {
            throw new TooBig();
        }
        return new Plan(title, w, h, l, 0, false, new char[w * h * l]);
    }

    BlockState get(int index) {
        return this.palette.get(this.ids[index]);
    }

    void set(int index, BlockState state) {
        this.ids[index] = state == null ? 0 : this.numbers.computeIfAbsent(state, s -> {
            this.palette.add(s);
            return (char) (this.palette.size() - 1);
        });
    }

    static final class TooBig extends RuntimeException {
    }

    static Plan of(Blueprints.Entry entry, String title) {
        Blueprints.Draft draft = entry.make().get();
        // Die Nummern sind schon fertig, nur aus den Texten werden echte Blöcke.
        Plan plan = new Plan(title, draft.w, draft.h, draft.l, draft.sink, true, draft.ids);
        for (int i = 1; i < draft.palette.size(); i++) {
            plan.palette.add(plan.parse(draft.palette.get(i)));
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
        return x < 0 || y < 0 || z < 0 || x >= this.w || y >= this.h || z >= this.l ? null : get(index(x, y, z));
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
        int step = 1;
        int seen = 0;
        for (int i = 0; i < this.ids.length; i++) {
            BlockState state = get(i);
            if (state == null || state.isAir()) {
                continue;
            }
            this.blocks++;
            int x = i % this.w;
            int y = i / this.w / this.l;
            int z = i / this.w % this.l;
            if (!(open(x - 1, y, z) || open(x + 1, y, z) || open(x, y - 1, z) || open(x, y + 1, z)
                    || open(x, y, z - 1) || open(x, y, z + 1)) || seen++ % step != 0) {
                continue;
            }
            this.preview.add(new BlockPos(x, y, z));
            if (this.preview.size() > MAX_PREVIEW) {
                // Zu viele: jeden zweiten behalten und ab jetzt auch nur noch halb so viele nehmen.
                List<BlockPos> half = new ArrayList<>();
                for (int k = 0; k < this.preview.size(); k += 2) {
                    half.add(this.preview.get(k));
                }
                this.preview.clear();
                this.preview.addAll(half);
                step *= 2;
            }
        }
    }
}
