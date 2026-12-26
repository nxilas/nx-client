package de.nxclient;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Zusätzliche Dinge in der Welt: Chunk-Grenzen und Hitboxen (überall) sowie das Hervorheben von Blöcken
 * aus der Liste (nur sichtbare, daher serverfreundlich). Alles mit frei wählbaren Farben.
 */
public final class Overlays {
    private static int chunkColor = 0xFFF2C14E;
    private static int hitboxColor = 0xFFFFFFFF;

    /** Gefundene Blöcke mit ihrer Farbe, nur alle paar Ticks neu gesucht. */
    private record Found(BlockPos pos, int color) {
    }

    private static final List<Found> FOUND = new ArrayList<>();
    private static final int SCAN_RADIUS = 18;
    private static final int SCAN_EVERY = 12;
    private static final int MAX_FOUND = 500;
    private static int scanTimer;

    private Overlays() {
    }

    public static int chunkColor() {
        return chunkColor;
    }

    public static void setChunkColor(int rgb) {
        chunkColor = 0xFF000000 | rgb;
        Config.save();
    }

    public static int hitboxColor() {
        return hitboxColor;
    }

    public static void setHitboxColor(int rgb) {
        hitboxColor = 0xFF000000 | rgb;
        Config.save();
    }

    public static void loadColors(int chunk, int hitbox) {
        chunkColor = 0xFF000000 | (chunk & 0xFFFFFF);
        hitboxColor = 0xFF000000 | (hitbox & 0xFFFFFF);
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(Overlays::tick);
    }

    /** Sucht die Blöcke aus der Liste in der Nähe, aber nur selten, damit es flüssig bleibt. */
    private static void tick(Minecraft mc) {
        if (!Module.BLOCKS.enabled || mc.player == null || mc.level == null) {
            if (!FOUND.isEmpty()) {
                FOUND.clear();
            }
            return;
        }
        if (--scanTimer > 0) {
            return;
        }
        scanTimer = SCAN_EVERY;
        scan(mc);
    }

    private static void scan(Minecraft mc) {
        FOUND.clear();
        Vec3 eye = mc.player.getEyePosition();
        BlockPos center = mc.player.blockPosition();
        int minY = Math.max(mc.level.getMinY(), center.getY() - SCAN_RADIUS);
        int maxY = Math.min(mc.level.getMaxY(), center.getY() + SCAN_RADIUS);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = -SCAN_RADIUS; x <= SCAN_RADIUS; x++) {
            for (int z = -SCAN_RADIUS; z <= SCAN_RADIUS; z++) {
                for (int y = minY; y <= maxY; y++) {
                    pos.set(center.getX() + x, y, center.getZ() + z);
                    BlockState state = mc.level.getBlockState(pos);
                    int color = BlockMarks.colorOf(state.getBlock());
                    if (color != -1 && visible(mc, eye, pos)) {
                        FOUND.add(new Found(pos.immutable(), 0xFF000000 | color));
                        if (FOUND.size() >= MAX_FOUND) {
                            return;
                        }
                    }
                }
            }
        }
    }

    /** Nur Blöcke umfärben, die man wirklich sehen kann – so ist es kein Röntgen und auf Servern erlaubt. */
    private static boolean visible(Minecraft mc, Vec3 eye, BlockPos pos) {
        Vec3 target = Vec3.atCenterOf(pos);
        BlockHitResult hit = mc.level.clip(new ClipContext(eye, target,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(pos);
    }

    /** Wird beim Zeichnen der Welt aufgerufen (dort, wo auch F3 die Gizmos malt). */
    public static void emit(float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        if (Module.CHUNKS.enabled) {
            chunks(mc);
        }
        if (Module.HITBOXES.enabled) {
            hitboxes(mc, partialTick);
        }
        if (Module.HEARTS.enabled) {
            health(mc, partialTick);
        }
        if (Module.BLOCKS.enabled) {
            for (Found f : FOUND) {
                int c = f.color() & 0xFFFFFF;
                AABB box = new AABB(f.pos());
                // Erst gefülltes, halb durchsichtiges Leuchten in der Farbe, dann ein klarer Rand.
                Gizmos.cuboid(box, GizmoStyle.fill(0x99000000 | c));
                Gizmos.cuboid(box, GizmoStyle.stroke(0xFF000000 | c, 2.0F));
            }
        }
    }

    private static void chunks(Minecraft mc) {
        int px = mc.player.getBlockX();
        int pz = mc.player.getBlockZ();
        int baseX = Math.floorDiv(px, 16) * 16;
        int baseZ = Math.floorDiv(pz, 16) * 16;
        double y0 = Math.max(mc.level.getMinY(), mc.player.getY() - 48);
        double y1 = Math.min(mc.level.getMaxY(), mc.player.getY() + 48);
        for (int cx = -2; cx <= 2; cx++) {
            for (int cz = -2; cz <= 2; cz++) {
                int x = baseX + cx * 16;
                int z = baseZ + cz * 16;
                Gizmos.cuboid(new AABB(x, y0, z, x + 16, y1, z + 16), GizmoStyle.stroke(chunkColor, 1.5F));
            }
        }
    }

    private static void hitboxes(Minecraft mc, float partialTick) {
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity == mc.player || entity.isInvisible() || !entity.isAlive()) {
                continue;
            }
            Vec3 now = entity.position();
            Vec3 shown = entity.getPosition(partialTick);
            AABB box = entity.getBoundingBox().move(shown.subtract(now));
            Gizmos.cuboid(box, GizmoStyle.stroke(hitboxColor, 2.0F));
        }
    }

    /** Lebenspunkte als Zahl über dem Kopf, grün (voll) bis rot (fast tot). Nur sichtbare Spieler. */
    private static void health(Minecraft mc, float partialTick) {
        for (Player p : mc.level.players()) {
            if (p == mc.player || p.isInvisible() || !p.isAlive()) {
                continue;
            }
            float max = p.getMaxHealth();
            if (max <= 0) {
                continue;
            }
            float hp = Math.min(p.getHealth(), max);
            Vec3 b = p.getPosition(partialTick);
            Vec3 at = new Vec3(b.x, b.y + p.getBbHeight() + 0.55, b.z);
            String txt = String.valueOf((int) Math.ceil(hp));
            Gizmos.billboardText(txt, at,
                    TextGizmo.Style.forColorAndCentered(0xFF000000 | healthColor(hp / max)).withScale(0.32F));
        }
    }

    /** 1.0 = grün, 0.5 = gelb, 0.0 = rot. */
    private static int healthColor(float r) {
        r = Math.clamp(r, 0F, 1F);
        int red, green;
        if (r < 0.5F) {
            red = 0xE2;
            green = (int) (0x3B + (0xC2 - 0x3B) * (r / 0.5F));
        } else {
            red = (int) (0xE0 + (0x3B - 0xE0) * ((r - 0.5F) / 0.5F));
            green = 0xE0;
        }
        return (red << 16) | (green << 8) | 0x3A;
    }
}
