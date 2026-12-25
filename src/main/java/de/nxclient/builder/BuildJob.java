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

import java.util.ArrayDeque;
import java.util.Arrays;

/**
 * Ein laufender Bau oder das Zurücknehmen davon. Läuft nur auf dem eingebauten Server der eigenen Welt.
 * Große Baupläne entstehen Stück für Stück in Feldern von 16 x 16, damit immer nur wenige Chunks gebraucht werden.
 */
final class BuildJob {
    /** An die Spieler schicken, aber Nachbarn nicht anstoßen und nichts fallen lassen. */
    private static final int PLACE = 2 | 816;
    /** Wie PLACE, aber der Inhalt von Kisten fällt heraus statt zu verschwinden. */
    private static final int REMOVE = 2 | 16 | 32 | 512;
    /** Länger darf ein Schritt nicht dauern, sonst ruckelt die Welt. */
    private static final long MAX_NANOS = 25_000_000L;
    private static final int TILE = 16;
    private static final int ONE_PIECE = 128;

    /** Zaun, Mauer oder Scheibe, die sich noch verbinden muss, sobald die Felder ringsum fertig sind. */
    private record Link(BlockPos pos, int tile) {
    }

    final ServerLevel level;
    final boolean undo;

    // Bauen
    private Plan plan;
    private BlockPos origin;
    private Rotation rotation;
    private int tileW;
    private int tileL;
    private int tilesX;
    private int tiles;
    private int tile;
    private boolean clearing;
    private boolean clear;
    private int at;
    private final ArrayDeque<Link> links = new ArrayDeque<>();

    // Was geändert wurde: Ort, vorher (obere Hälfte) und nachher (untere Hälfte) als Nummern.
    private long[] places = new long[1024];
    private long[] states = new long[1024];
    private int changes;

    // Zurücknehmen
    private int total;

    private BuildJob(ServerLevel level, boolean undo) {
        this.level = level;
        this.undo = undo;
    }

    static BuildJob build(ServerLevel level, Plan plan, BlockPos origin, Rotation rotation, boolean clear) {
        BuildJob job = new BuildJob(level, false);
        boolean pieces = plan.w > ONE_PIECE || plan.l > ONE_PIECE;
        job.plan = plan;
        job.origin = origin;
        job.rotation = rotation;
        job.clear = clear;
        job.clearing = clear;
        job.tileW = pieces ? TILE : plan.w;
        job.tileL = pieces ? TILE : plan.l;
        job.tilesX = (plan.w + job.tileW - 1) / job.tileW;
        job.tiles = job.tilesX * ((plan.l + job.tileL - 1) / job.tileL);
        return job;
    }

    /** Der Rückweg: alles in umgekehrter Reihenfolge wie vorher. */
    BuildJob reverse() {
        BuildJob job = new BuildJob(this.level, true);
        job.places = this.places;
        job.states = this.states;
        job.changes = this.changes;
        job.total = this.changes;
        return job;
    }

    /** Nach dem Bau werden nur noch die Änderungen gebraucht. */
    void trim() {
        this.plan = null;
        this.links.clear();
        this.places = Arrays.copyOf(this.places, this.changes);
        this.states = Arrays.copyOf(this.states, this.changes);
    }

    int changes() {
        return this.changes;
    }

    boolean changed() {
        return this.changes > 0;
    }

    int percent() {
        if (this.undo) {
            return this.total == 0 ? 100 : (int) ((this.total - this.changes) * 100L / this.total);
        }
        if (this.tiles > 1) {
            return (int) (this.tile * 100L / this.tiles);
        }
        long size = Math.max(1, this.plan.ids.length);
        return this.tile > 0 ? 100 : (int) (((this.clear && !this.clearing ? size : 0) + this.at) * 100L / (this.clear ? size * 2 : size));
    }

    /** Setzt die nächsten Blöcke. Wahr, wenn alles fertig ist. */
    boolean tick(int amount) {
        long end = System.nanoTime() + MAX_NANOS;
        return this.undo ? undo(amount, end) : build(amount, end);
    }

    private boolean undo(int amount, long end) {
        for (int left = amount; this.changes > 0 && left > 0 && System.nanoTime() < end; left--) {
            long both = this.states[--this.changes];
            BlockPos pos = BlockPos.of(this.places[this.changes]);
            // Hat der Spieler dort inzwischen selbst etwas geändert, bleibt es stehen.
            if (this.level.getBlockState(pos).getBlock() == Block.stateById((int) both).getBlock()) {
                this.level.setBlock(pos, Block.stateById((int) (both >>> 32)), REMOVE);
            }
        }
        return this.changes == 0;
    }

    private boolean build(int amount, long end) {
        int left = amount;
        boolean sound = amount < 100;
        while (this.tile < this.tiles) {
            int x0 = this.tile % this.tilesX * this.tileW;
            int z0 = this.tile / this.tilesX * this.tileL;
            int wide = Math.min(this.tileW, this.plan.w - x0);
            int deep = Math.min(this.tileL, this.plan.l - z0);
            int size = wide * deep * this.plan.h;
            while (this.at < size) {
                if (left <= 0 || (this.at & 31) == 0 && System.nanoTime() > end) {
                    return false;
                }
                // Frei geräumt wird von oben nach unten, gebaut von unten nach oben.
                int i = this.clearing ? size - 1 - this.at : this.at;
                this.at++;
                int x = x0 + i % wide;
                int y = i / wide / deep;
                int z = z0 + i / wide % deep;
                BlockState state = this.plan.at(x, y, z);
                if (state == null || state.isAir() != this.clearing) {
                    continue;
                }
                state = state.rotate(this.rotation);
                BlockPos pos = AutoBuilder.place(this.plan, new BlockPos(x, y, z), this.origin, this.rotation);
                if (!put(pos, state)) {
                    continue;
                }
                if (this.clearing) {
                    // Wegräumen geht schneller als Bauen.
                    left -= this.changes % 8 == 0 ? 1 : 0;
                    continue;
                }
                left--;
                if (this.plan.connect && (state.getBlock() instanceof CrossCollisionBlock || state.getBlock() instanceof WallBlock)) {
                    this.links.add(new Link(pos, this.tile));
                }
                if (sound) {
                    sound = false;
                    this.level.playSound(null, pos, state.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 0.7F, 0.9F);
                }
            }
            this.at = 0;
            if (this.clearing) {
                this.clearing = false;
                continue;
            }
            this.tile++;
            this.clearing = this.clear;
            // Verbunden wird erst, wenn auch die nächste Reihe steht.
            link(this.tile - this.tilesX - 2);
        }
        link(this.tiles);
        return true;
    }

    private boolean put(BlockPos pos, BlockState state) {
        if (this.level.isOutsideBuildHeight(pos)) {
            return false;
        }
        BlockState old = this.level.getBlockState(pos);
        // Kisten, Öfen und Schilder in der Welt werden nie überbaut.
        if (old == state || old.hasBlockEntity() || old.is(Blocks.BEDROCK)) {
            return false;
        }
        this.level.setBlock(pos, state, PLACE);
        if (this.changes == this.places.length) {
            this.places = Arrays.copyOf(this.places, this.changes * 2);
            this.states = Arrays.copyOf(this.states, this.changes * 2);
        }
        this.places[this.changes] = pos.asLong();
        this.states[this.changes++] = (long) Block.getId(old) << 32 | Block.getId(state);
        return true;
    }

    private void link(int upTo) {
        while (!this.links.isEmpty() && this.links.peek().tile() <= upTo) {
            BlockPos pos = this.links.poll().pos();
            BlockState state = this.level.getBlockState(pos);
            if (state.getBlock() instanceof CrossCollisionBlock || state.getBlock() instanceof WallBlock) {
                BlockState linked = Block.updateFromNeighbourShapes(state, this.level, pos);
                if (linked != state) {
                    this.level.setBlock(pos, linked, PLACE);
                }
            }
        }
    }
}
