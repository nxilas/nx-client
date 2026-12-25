package de.nxclient.builder;

import de.nxclient.Config;
import de.nxclient.Keys;
import de.nxclient.Lang;
import de.nxclient.NxClient;
import de.nxclient.Ui;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Auto-Builder: Bauplan aussuchen, Vorschau in der Welt ansehen, Rechtsklick und der Bau entsteht von selbst.
 * Alle Blöcke setzt der eingebaute Server der eigenen Welt. Auf fremden Servern passiert deshalb nichts.
 */
public final class AutoBuilder {
    /** Blöcke pro Schritt, 20 Schritte sind eine Sekunde: 20, 100, 1000, 10000 pro Sekunde oder alles sofort. */
    private static final int[] SPEEDS = {1, 5, 50, 500, 1_000_000};
    private static final int MAX_UNDO = 5;
    /** So viele geänderte Blöcke merkt sich Rückgängig insgesamt (16 Byte pro Block). */
    private static final int MAX_CHANGES = 8_000_000;
    private static final double REACH = 80;

    public static int speed = 1;
    public static boolean clear = true;

    // Vorschau, nur im Spiel-Thread.
    private static Plan plan;
    private static int turns;
    private static BlockPos origin;
    private static Rotation rotation = Rotation.NONE;
    private static String note = "";
    private static long noteUntil;

    // Bau, nur im Server-Thread.
    private static BuildJob job;
    private static final Deque<BuildJob> HISTORY = new ArrayDeque<>();

    // Für die Anzeige, darf jeder lesen.
    private static volatile int percent = -1;
    private static volatile boolean undoing;
    private static volatile int undoCount;
    private static volatile boolean stop;

    private AutoBuilder() {
    }

    public static void register() {
        ClientTickEvents.START_CLIENT_TICK.register(AutoBuilder::tick);
        ServerTickEvents.END_SERVER_TICK.register(server -> work(server.isPublished()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            job = null;
            HISTORY.clear();
            percent = -1;
            undoCount = 0;
        });
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, NxClient.id("build"),
                (graphics, tracker) -> render(graphics));
    }

    // ---------- Knöpfe ----------

    public static boolean allowed() {
        Minecraft mc = Minecraft.getInstance();
        IntegratedServer server = mc.getSingleplayerServer();
        return mc.level != null && server != null && !server.isPublished();
    }

    public static boolean running() {
        return percent >= 0;
    }

    public static int percent() {
        return percent;
    }

    public static int undoCount() {
        return undoCount;
    }

    public static String speedName() {
        return speed == SPEEDS.length - 1 ? Lang.t("Sofort", "Instant") : SPEEDS[speed] * 20 + "/s";
    }

    public static void setSpeed(int value) {
        speed = Math.floorMod(value, SPEEDS.length);
    }

    public static void nextSpeed() {
        setSpeed(speed + 1);
        Config.save();
    }

    public static void toggleClear() {
        clear = !clear;
        Config.save();
    }

    public static void say(String text) {
        note = text;
        noteUntil = System.currentTimeMillis() + 4000;
    }

    public static String note() {
        return System.currentTimeMillis() < noteUntil ? note : "";
    }

    /** Geht hier gerade ein neuer Bau? Sonst steht der Grund in der Meldung. */
    public static boolean ready() {
        if (!allowed()) {
            say(Lang.t("Der Auto-Builder geht nur in deiner eigenen Welt.", "The auto builder only works in your own world."));
            return false;
        }
        if (running()) {
            say(Lang.t("Warte, bis der letzte Bau fertig ist.", "Wait until the last build is done."));
            return false;
        }
        return true;
    }

    /** Startet die Vorschau. Falsch, wenn es hier nicht geht. */
    public static boolean select(Plan chosen) {
        if (chosen == null || !ready()) {
            return false;
        }
        plan = chosen;
        turns = 0;
        origin = null;
        if (chosen.unknown > 0) {
            say(chosen.unknown + Lang.t(" Blocksorten gibt es hier nicht, sie fehlen.", " block types don't exist here and are left out."));
        } else if (chosen.w > 400 || chosen.l > 400) {
            say(Lang.t("Riesig! Am besten mit Tempo Sofort und in einer flachen Testwelt.", "Huge! Best with instant speed in a flat test world."));
        } else {
            say("");
        }
        return true;
    }

    public static void stop() {
        stop = true;
    }

    public static void undo() {
        IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
        if (!allowed() || running() || undoCount == 0) {
            return;
        }
        server.execute(() -> {
            if (job == null && !HISTORY.isEmpty()) {
                start(HISTORY.pop().reverse());
            }
        });
    }

    // ---------- Vorschau ----------

    private static void tick(Minecraft mc) {
        if (plan != null && (mc.player == null || !allowed())) {
            plan = null;
        }
        while (Keys.build.consumeClick()) {
            if (mc.screen != null) {
                continue;
            }
            if (plan != null) {
                turns++;
                Ui.click();
            } else {
                mc.setScreen(new BuildScreen(null));
            }
        }
        if (plan == null || mc.screen != null) {
            return;
        }
        aim(mc);
        boolean use = false;
        boolean attack = false;
        while (mc.options.keyUse.consumeClick()) {
            use = true;
        }
        while (mc.options.keyAttack.consumeClick()) {
            attack = true;
        }
        // Die Klicks gehören der Vorschau, das Spiel darf damit nichts abbauen oder setzen.
        mc.options.keyUse.setDown(false);
        mc.options.keyAttack.setDown(false);
        if (attack) {
            plan = null;
            Ui.click();
        } else if (use && origin != null) {
            build(mc);
        }
    }

    /** Der Bau steht dort, wo man hinschaut, mit der Vorderseite zum Spieler. */
    private static void aim(Minecraft mc) {
        rotation = Rotation.values()[Math.floorMod(facing(mc.player.getDirection().getOpposite()) + turns, 4)];
        HitResult hit = mc.player.pick(REACH, 1.0F, false);
        if (!(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK) {
            origin = null;
            return;
        }
        BlockPos at = block.getBlockPos();
        origin = mc.level.getBlockState(at).canBeReplaced() ? at : at.relative(block.getDirection());
    }

    private static int facing(Direction front) {
        return switch (front) {
            case EAST -> 1;
            case SOUTH -> 2;
            case WEST -> 3;
            default -> 0;
        };
    }

    /** Rechnet einen Platz im Bauplan in die Welt um. Der Punkt vorne in der Mitte liegt auf origin. */
    static BlockPos place(Plan plan, BlockPos cell, BlockPos origin, Rotation rotation) {
        return new BlockPos(cell.getX() - plan.w / 2, cell.getY() - plan.sink, cell.getZ()).rotate(rotation).offset(origin);
    }

    private static void build(Minecraft mc) {
        Plan chosen = plan;
        BlockPos at = origin;
        Rotation turned = rotation;
        boolean free = clear;
        ResourceKey<Level> world = mc.level.dimension();
        IntegratedServer server = mc.getSingleplayerServer();
        plan = null;
        percent = 0;
        undoing = false;
        server.execute(() -> {
            ServerLevel level = server.getLevel(world);
            if (level != null && job == null) {
                start(BuildJob.build(level, chosen, at, turned, free));
            } else if (job == null) {
                percent = -1;
            }
        });
    }

    /** Zeichnet die Vorschau, an derselben Stelle wie die Hitboxen. */
    public static void emit() {
        Minecraft mc = Minecraft.getInstance();
        if (plan == null || origin == null || mc.level == null) {
            return;
        }
        for (BlockPos cell : plan.preview) {
            BlockPos at = place(plan, cell, origin, rotation);
            BlockState state = plan.at(cell.getX(), cell.getY(), cell.getZ());
            int color = state.getMapColor(mc.level, at).col;
            // Ohne eigene Farbe (z. B. Glas) in der Farbe vom Client.
            Gizmos.cuboid(new AABB(at).deflate(0.03), new GizmoStyle(0, 0.0F, 0x70000000 | (color == 0 ? Ui.ACCENT & 0xFFFFFF : color)));
        }
        AABB a = new AABB(place(plan, new BlockPos(0, 0, 0), origin, rotation));
        AABB b = new AABB(place(plan, new BlockPos(plan.w - 1, plan.h - 1, plan.l - 1), origin, rotation));
        Gizmos.cuboid(a.minmax(b).inflate(0.02), GizmoStyle.stroke(Ui.ACCENT, 3.0F));
    }

    // ---------- Bauen ----------

    private static void start(BuildJob next) {
        stop = false;
        undoing = next.undo;
        percent = 0;
        job = next;
    }

    private static void work(boolean published) {
        BuildJob now = job;
        if (now == null) {
            return;
        }
        boolean finished = false;
        try {
            finished = !published && !stop && now.tick(now.undo ? Math.max(SPEEDS[speed], 50) : SPEEDS[speed]);
        } catch (Exception e) {
            NxClient.LOGGER.warn("Auto-Builder wurde abgebrochen", e);
            stop = true;
        }
        percent = now.percent();
        if (!finished && !stop && !published) {
            return;
        }
        job = null;
        stop = false;
        percent = -1;
        if (!now.undo && now.changed()) {
            now.trim();
            HISTORY.push(now);
            while (HISTORY.size() > MAX_UNDO || HISTORY.size() > 1 && HISTORY.stream().mapToInt(BuildJob::changes).sum() > MAX_CHANGES) {
                HISTORY.removeLast();
            }
        }
        undoCount = HISTORY.size();
        String text = !finished ? Lang.t("Bau gestoppt", "Build stopped")
                : now.undo ? Lang.t("Bau zurückgenommen", "Build undone") : Lang.t("Bau fertig", "Build done");
        Minecraft.getInstance().execute(() -> say(text));
    }

    // ---------- Anzeige ----------

    private static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.player == null || mc.screen instanceof BuildScreen) {
            return;
        }
        int now = percent;
        if (now >= 0) {
            String text = (undoing ? Lang.t("Nehme zurück ", "Undoing ") : Lang.t("Baue ", "Building ")) + now + " %";
            int x = g.guiWidth() / 2 - 60;
            Ui.round(g, x, 26, 120, 22, 7, 0xC0110D18);
            Ui.centered(g, text, g.guiWidth() / 2, 30, Ui.TEXT);
            Ui.round(g, x + 8, 41, 104, 3, 1.5F, Ui.OFF);
            Ui.round(g, x + 8, 41, 104 * now / 100.0F, 3, 1.5F, Ui.ACCENT);
        } else if (plan != null) {
            String size = plan.title + "  " + plan.w + " x " + plan.l + " x " + plan.h;
            String help = origin == null ? Lang.t("Schau auf den Boden. Linksklick: Abbrechen", "Look at the ground. Left click: cancel")
                    : Lang.t("Rechtsklick: Bauen   Linksklick: Abbrechen   ", "Right click: build   Left click: cancel   ")
                    + Keys.name(Keys.build) + Lang.t(": Drehen", ": rotate");
            int w = Math.max(Ui.font().width(size), Ui.font().width(help)) + 20;
            Ui.round(g, (g.guiWidth() - w) / 2.0F, 26, w, 28, 7, 0xC0110D18);
            Ui.centered(g, size, g.guiWidth() / 2, 31, Ui.ACCENT);
            Ui.centered(g, help, g.guiWidth() / 2, 42, Ui.TEXT);
        }
        if (!note().isEmpty()) {
            int w = Ui.font().width(note()) + 20;
            int y = now >= 0 ? 51 : plan != null ? 57 : 26;
            Ui.round(g, (g.guiWidth() - w) / 2.0F, y, w, 16, 7, 0xC0110D18);
            Ui.centered(g, note(), g.guiWidth() / 2, y + 4, Ui.TEXT);
        }
    }
}
