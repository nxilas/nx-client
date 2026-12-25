package de.nxclient.builder;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/** Ein laufender Bau oder das Zurücknehmen davon. Läuft nur auf dem eingebauten Server der eigenen Welt. */
final class BuildJob {
    /** An die Spieler schicken, aber Nachbarn nicht anstoßen und nichts fallen lassen. */
    private static final int PLACE = 2 | 816;
    /** Wie PLACE, aber der Inhalt von Kisten fällt heraus statt zu verschwinden. */
    private static final int REMOVE = 2 | 16 | 32 | 512;
    /** Länger darf ein Schritt nicht dauern, sonst ruckelt die Welt. */
    private static final long MAX_NANOS = 25_000_000L;

    /** expected = nur ändern, wenn dort noch dieser Block steht (null = immer). */
    private record Step(BlockPos pos, BlockState state, BlockState expected) {
    }

    final ServerLevel level;
    final boolean undo;
    private final boolean connect;
    private final ArrayList<Step> steps = new ArrayList<>();
    private final List<Step> done = new ArrayList<>();
    private int next;

    private BuildJob(ServerLevel level, boolean undo, boolean connect) {
        this.level = level;
        this.undo = undo;
        this.connect = connect;
    }

    static BuildJob build(ServerLevel level, Plan plan, BlockPos origin, Rotation rotation, boolean clear) {
        BuildJob job = new BuildJob(level, false, plan.connect);
        if (clear) {
            // Von oben nach unten frei räumen.
            for (int i = plan.cells.length - 1; i >= 0; i--) {
                if (plan.cells[i] != null && plan.cells[i].isAir()) {
                    job.steps.add(new Step(AutoBuilder.place(plan, plan.pos(i), origin, rotation), plan.cells[i], null));
                }
            }
        }
        for (int i = 0; i < plan.cells.length; i++) {
            if (plan.cells[i] != null && !plan.cells[i].isAir()) {
                job.steps.add(new Step(AutoBuilder.place(plan, plan.pos(i), origin, rotation), plan.cells[i].rotate(rotation), null));
            }
        }
        return job;
    }

    /** Der Rückweg: alles in umgekehrter Reihenfolge wie vorher. */
    BuildJob reverse() {
        BuildJob job = new BuildJob(this.level, true, false);
        for (int i = this.done.size() - 1; i >= 0; i--) {
            job.steps.add(this.done.get(i));
        }
        return job;
    }

    /** Die erledigten Schritte werden nicht mehr gebraucht. Bei großen Bauten spart das viel Speicher. */
    void trim() {
        this.steps.clear();
        this.steps.trimToSize();
        this.next = 0;
    }

    boolean changed() {
        return !this.done.isEmpty();
    }

    int percent() {
        return this.steps.isEmpty() ? 100 : (int) (this.next * 100L / this.steps.size());
    }

    /** Setzt die nächsten Blöcke. Wahr, wenn alles fertig ist. */
    boolean tick(int amount) {
        long end = System.nanoTime() + MAX_NANOS;
        int left = amount;
        boolean sound = amount < 100;
        while (this.next < this.steps.size() && left > 0 && System.nanoTime() < end) {
            Step step = this.steps.get(this.next++);
            BlockState old = this.level.isOutsideBuildHeight(step.pos()) ? null : this.level.getBlockState(step.pos());
            if (old == null || old == step.state() || !allowed(step, old)) {
                continue;
            }
            this.level.setBlock(step.pos(), step.state(), this.undo ? REMOVE : PLACE);
            if (!this.undo) {
                this.done.add(new Step(step.pos(), old, step.state()));
            }
            if (sound && !step.state().isAir()) {
                sound = false;
                this.level.playSound(null, step.pos(), step.state().getSoundType().getPlaceSound(), SoundSource.BLOCKS, 0.7F, 0.9F);
            }
            // Wegräumen geht schneller als Bauen.
            left -= step.state().isAir() && this.next % 8 != 0 ? 0 : 1;
        }
        if (this.next < this.steps.size()) {
            return false;
        }
        if (this.connect) {
            connect();
        }
        return true;
    }

    private boolean allowed(Step step, BlockState old) {
        if (this.undo) {
            // Hat der Spieler dort inzwischen selbst etwas geändert, bleibt es stehen.
            return old.getBlock() == step.expected().getBlock();
        }
        // Kisten, Öfen und Schilder in der Welt werden nie überbaut.
        return !old.hasBlockEntity() && !old.is(Blocks.BEDROCK);
    }

    private void connect() {
        for (Step step : this.done) {
            BlockState state = this.level.getBlockState(step.pos());
            if (state.getBlock() instanceof CrossCollisionBlock || state.getBlock() instanceof WallBlock) {
                BlockState linked = Block.updateFromNeighbourShapes(state, this.level, step.pos());
                if (linked != state) {
                    this.level.setBlock(step.pos(), linked, PLACE);
                }
            }
        }
    }
}
