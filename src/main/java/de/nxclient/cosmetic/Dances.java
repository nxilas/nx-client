package de.nxclient.cosmetic;

import de.nxclient.Keys;
import de.nxclient.Lang;
import de.nxclient.Module;
import de.nxclient.Ui;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;

import java.util.List;

/** Tänze für die eigene Figur. Nur Bewegung am Bildschirm, der Server merkt davon nichts. */
public final class Dances {
    public static final List<String> ALL = List.of(
            "wave", "hop", "robot", "flow", "spin", "disco", "nod", "jack", "winner", "sway",
            "ballet", "box", "swim", "heli", "kick");

    private static final float PI = (float) Math.PI;
    private static final Pose POSE = new Pose();

    private static String current = "";
    private static long started;
    /** Läuft im Kosmetik-Menü, nur zum Anschauen. */
    private static String preview = "";
    private static CameraType cameraBefore;

    /** Winkel im Bogenmaß. y zeigt nach unten, rechts ist aus Sicht der Figur. */
    private static final class Pose {
        float up, yaw, roll;
        float headX, headY, headZ;
        float rax, ray, raz, lax, lay, laz;
        float rlx, rlz, llx, llz;

        void clear() {
            up = yaw = roll = headX = headY = headZ = 0;
            rax = ray = lax = lay = rlx = rlz = llx = llz = 0;
            raz = 0.08F;
            laz = -0.08F;
        }
    }

    private Dances() {
    }

    public static String name(String id) {
        return switch (id) {
            case "wave" -> Lang.t("Winken", "Wave");
            case "hop" -> Lang.t("Hüpfer", "Hop");
            case "robot" -> Lang.t("Roboter", "Robot");
            case "flow" -> Lang.t("Welle", "Flow");
            case "spin" -> Lang.t("Drehwurm", "Spin");
            case "disco" -> "Disco";
            case "nod" -> Lang.t("Nicker", "Nodder");
            case "jack" -> Lang.t("Hampelmann", "Jumping jack");
            case "winner" -> Lang.t("Sieger", "Winner");
            case "sway" -> Lang.t("Schunkeln", "Sway");
            case "ballet" -> Lang.t("Ballett", "Ballet");
            case "box" -> Lang.t("Boxer", "Boxer");
            case "swim" -> Lang.t("Schwimmer", "Swimmer");
            case "heli" -> Lang.t("Propeller", "Propeller");
            case "kick" -> "Kick";
            default -> id;
        };
    }

    // ---------- Starten und Stoppen ----------

    public static void tick(Minecraft mc) {
        while (Keys.dance.consumeClick()) {
            if (!current.isEmpty()) {
                stop(mc);
            } else if (Module.DANCE.enabled && mc.screen == null && mc.player != null) {
                mc.setScreen(new DanceScreen());
            }
        }
        if (!preview.isEmpty() && !(mc.screen instanceof CosmeticsScreen)) {
            preview = "";
        }
        if (current.isEmpty()) {
            return;
        }
        if (mc.player == null) {
            current = "";
            cameraBefore = null;
            return;
        }
        Options o = mc.options;
        // Am Anfang ist die Maustaste vom Aussuchen vielleicht noch gedrückt.
        boolean settled = System.nanoTime() - started > 400_000_000L;
        boolean moving = o.keyUp.isDown() || o.keyDown.isDown() || o.keyLeft.isDown() || o.keyRight.isDown()
                || o.keyJump.isDown() || o.keyShift.isDown() || o.keyAttack.isDown() || o.keyUse.isDown();
        if (mc.player.hurtTime > 0 || mc.player.isDeadOrDying() || mc.player.isPassenger()
                || settled && mc.screen == null && moving) {
            stop(mc);
        }
    }

    public static void start(Minecraft mc, String id) {
        if (mc.player == null) {
            return;
        }
        if (current.isEmpty()) {
            cameraBefore = mc.options.getCameraType();
        }
        current = id;
        started = System.nanoTime();
        mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
    }

    private static void stop(Minecraft mc) {
        current = "";
        if (cameraBefore != null) {
            mc.options.setCameraType(cameraBefore);
            cameraBefore = null;
        }
    }

    public static String preview() {
        return preview;
    }

    public static void setPreview(String id) {
        preview = id;
        started = System.nanoTime();
    }

    // ---------- Figur im Spiel ----------

    /** Wird nach der normalen Bewegung aufgerufen, auch für Rüstung und Cape. */
    public static void apply(HumanoidModel<?> model, int entityId) {
        String id = preview.isEmpty() ? current : preview;
        Minecraft mc = Minecraft.getInstance();
        if (id.isEmpty() || mc.player == null || mc.player.getId() != entityId) {
            return;
        }
        float time = (System.nanoTime() - started) / 1.0e9F;
        Pose p = POSE;
        pose(id, time, p);
        ModelPart root = model.root();
        // Zur Seite kippen, ohne dass die Füße wegrutschen: Drehpunkt ist der Boden.
        root.x += 24.0F * (float) Math.sin(p.roll);
        root.y += 24.0F * (1.0F - (float) Math.cos(p.roll)) - p.up;
        root.yRot = p.yaw;
        root.zRot = p.roll;
        model.head.setRotation(p.headX, p.headY, p.headZ);
        model.body.setRotation(0, 0, 0);
        model.rightArm.setRotation(p.rax, p.ray, p.raz);
        model.leftArm.setRotation(p.lax, p.lay, p.laz);
        model.rightLeg.setRotation(p.rlx, 0, p.rlz);
        model.leftLeg.setRotation(p.llx, 0, p.llz);
    }

    // ---------- Bewegungen ----------

    private static float sin(float v) {
        return (float) Math.sin(v);
    }

    /** Springt zwischen zwei Stellungen hin und her, mit kurzem weichen Übergang. */
    private static float snap(float v) {
        return Math.clamp(sin(v) * 4.0F, -1.0F, 1.0F);
    }

    private static void pose(String id, float t, Pose p) {
        p.clear();
        float w = t * 2 * PI;
        float s = sin(w);
        float beat = Math.abs(s);
        switch (id) {
            case "wave" -> {
                p.raz = 2.55F + 0.4F * sin(w * 1.5F);
                p.headZ = 0.12F * s;
                p.roll = 0.03F * s;
            }
            case "hop" -> {
                p.up = 4.5F * beat;
                p.raz = 2.0F + 0.6F * beat;
                p.laz = -p.raz;
                p.rlz = 0.08F + 0.2F * beat;
                p.llz = -p.rlz;
            }
            case "robot" -> {
                float a = snap(w * 0.5F);
                float b = snap(w * 0.5F + PI / 2);
                p.rax = -PI / 4 - PI / 4 * a;
                p.lax = -PI / 4 + PI / 4 * a;
                p.raz = 0.15F;
                p.laz = -0.15F;
                p.headY = 0.6F * b;
                p.yaw = 0.25F * a;
            }
            case "flow" -> {
                p.raz = PI / 2 + 0.7F * sin(w);
                p.headZ = 0.18F * sin(w - 0.9F);
                p.laz = -PI / 2 + 0.7F * sin(w - 1.8F + PI);
                p.roll = 0.06F * sin(w - 0.9F);
            }
            case "spin" -> {
                p.yaw = t * 8;
                p.raz = PI / 2 + 0.15F * s;
                p.laz = -p.raz;
                p.up = 1.5F * beat;
            }
            case "disco" -> {
                float k = 0.5F + 0.5F * snap(w * 0.5F);
                p.raz = -0.55F + 3.0F * k;
                p.rax = -0.35F;
                p.laz = -0.7F;
                p.lay = 0.6F;
                p.roll = 0.07F * s;
                p.headY = 0.4F - 0.8F * k;
                p.llz = -0.18F;
                p.rlz = 0.18F;
            }
            case "nod" -> {
                p.headX = 0.15F + 0.35F * s;
                p.rax = -1.15F;
                p.ray = -0.75F;
                p.lax = -1.05F;
                p.lay = 0.75F;
                p.raz = p.laz = 0;
                p.roll = 0.03F * sin(w * 0.5F);
            }
            case "jack" -> {
                float k = 0.5F - 0.5F * (float) Math.cos(w * 1.1F);
                p.raz = 0.15F + 2.7F * k;
                p.laz = -p.raz;
                p.rlz = 0.42F * k;
                p.llz = -p.rlz;
                p.up = 3.5F * Math.abs(sin(w * 1.1F));
            }
            case "winner" -> {
                p.raz = 2.75F;
                p.laz = -2.75F;
                p.rax = -0.45F * Math.max(0, s);
                p.lax = -0.45F * Math.max(0, -s);
                p.rlx = -0.7F * Math.max(0, s);
                p.llx = -0.7F * Math.max(0, -s);
                p.up = 1.5F * beat;
                p.yaw = 0.35F * sin(w * 0.25F);
                p.headX = -0.15F;
            }
            case "sway" -> {
                p.roll = 0.17F * sin(w * 0.6F);
                p.raz = 1.25F + 0.25F * sin(w * 0.6F);
                p.laz = -1.25F + 0.25F * sin(w * 0.6F);
                p.headZ = 0.2F * sin(w * 0.6F);
            }
            case "ballet" -> {
                p.yaw = t * 4.2F;
                p.raz = 2.75F;
                p.laz = -2.75F;
                p.rlz = 0.75F + 0.1F * s;
                p.rlx = 0.15F;
                p.up = 1.0F;
            }
            case "box" -> {
                float a = Math.max(0, sin(w * 1.4F));
                float b = Math.max(0, -sin(w * 1.4F));
                p.rax = -0.9F - 0.75F * a;
                p.lax = -0.9F - 0.75F * b;
                p.ray = -0.35F + 0.3F * a;
                p.lay = 0.35F - 0.3F * b;
                p.yaw = 0.3F * (a - b);
                p.up = 1.2F * Math.abs(sin(w * 1.4F));
                p.llx = -0.25F;
                p.rlx = 0.25F;
            }
            case "swim" -> {
                p.rax = -w * 0.9F % (2 * PI);
                p.lax = (-w * 0.9F - PI) % (2 * PI);
                p.yaw = 0.25F * sin(w * 0.9F);
                p.rlx = 0.25F * s;
                p.llx = -p.rlx;
            }
            case "heli" -> {
                p.rax = PI + 0.45F * sin(w * 2);
                p.raz = 0.45F * (float) Math.cos(w * 2);
                p.laz = -0.75F;
                p.lay = 0.5F;
                p.roll = 0.05F * s;
                p.headX = -0.2F;
                p.up = 1.2F * beat;
            }
            default -> {
                float a = Math.max(0, s);
                float b = Math.max(0, -s);
                p.rlx = -1.25F * a;
                p.llx = -1.25F * b;
                p.up = 1.5F * beat;
                p.rax = -0.5F * b;
                p.lax = -0.5F * a;
                p.raz = 0.9F;
                p.laz = -0.9F;
            }
        }
        // Weicher Anfang, sonst springen die Arme.
        float in = Math.min(1.0F, t * 5.0F);
        p.up *= in;
        p.roll *= in;
        p.rax *= in;
        p.lax *= in;
        p.raz *= in;
        p.laz *= in;
        p.rlx *= in;
        p.llx *= in;
        p.rlz *= in;
        p.llz *= in;
    }

    // ---------- Kleine Figur für die Menüs ----------

    /** Tanzende Figur von vorne. top = Oberkante vom Kopf, size = Größe von einem Pixel am Spieler. */
    public static void figure(GuiGraphics g, String id, int cx, int top, float size) {
        Pose p = POSE;
        pose(id, System.currentTimeMillis() % 600_000 / 1000.0F + 1, p);
        float turn = (float) Math.cos(p.yaw);
        float width = Math.max(0.3F, Math.abs(turn));
        boolean front = turn >= 0;
        var m = g.pose();
        m.pushMatrix();
        m.translate(cx, top + (8 - p.up) * size);
        m.scale(size, size);
        m.translate(0, 24);
        m.rotate(p.roll);
        m.translate(0, -24);
        m.scale(front ? width : -width, 1);
        limb(g, -2, 12, p.rlx, 0, p.rlz, 0, 0xFF4C4851);
        limb(g, 2, 12, p.llx, 0, p.llz, 0, 0xFF56525B);
        g.fill(-4, 0, 4, 12, Ui.ACCENT);
        g.fill(-4, 9, 4, 12, Ui.ACCENT_DARK);
        limb(g, -6, 2, p.rax, p.ray, p.raz, -2, 0xFF8A858C);
        limb(g, 6, 2, p.lax, p.lay, p.laz, -2, 0xFF7A757E);
        m.pushMatrix();
        m.translate(0, p.headX * 2);
        m.rotate(p.headZ);
        g.fill(-4, -8, 4, 0, 0xFFA8A2AA);
        g.fill(-4, -8, 4, -6, 0xFF35323D);
        if (front) {
            int look = Math.round(-p.headY * 2);
            g.fill(-3 + look, -4, -1 + look, -3, 0xFFFFFFFF);
            g.fill(1 + look, -4, 3 + look, -3, 0xFFFFFFFF);
        }
        m.popMatrix();
        m.popMatrix();
    }

    /** Rechnet die Drehung im Raum auf die Fläche um: nach vorne gestreckte Arme sehen kürzer aus. */
    private static void limb(GuiGraphics g, float x, float y, float rx, float ry, float rz, int start, int color) {
        float vx = sin(rx) * sin(ry);
        float vy = (float) Math.cos(rx);
        float cos = (float) Math.cos(rz);
        float ax = vx * cos - vy * sin(rz);
        float ay = vx * sin(rz) + vy * cos;
        float length = Math.max(0.35F, (float) Math.sqrt(ax * ax + ay * ay));
        var m = g.pose();
        m.pushMatrix();
        m.translate(x, y);
        m.rotate((float) Math.atan2(-ax, ay));
        m.scale(1, length);
        g.fill(-2, start, 2, start + 12, color);
        m.popMatrix();
    }
}
