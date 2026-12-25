package de.nxclient.cosmetic;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import de.nxclient.NxClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** Zeichnet Flügel, Hüte und Auren an den Spieler. Maße in Pixeln, 16 Pixel = 1 Block, y zeigt nach unten. */
public class CosmeticsLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final Identifier CLOTH = NxClient.id("textures/cloth.png");
    private static final float[][] CORNERS = new float[4][5];
    private static int cornerCount;
    private static final int FULL_LIGHT = 0xF000F0;
    /** Kanten etwas dunkler als die Fläche. */
    private static final int EDGE = 0xFFC8C8D0;

    private final ElytraCape elytra;

    public CosmeticsLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, EntityRendererProvider.Context context) {
        super(parent);
        this.elytra = new ElytraCape(context);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state,
                       float yRot, float xRot) {
        Minecraft mc = Minecraft.getInstance();
        if (state.isInvisible || mc.level == null) {
            return;
        }
        Entity entity = mc.level.getEntity(state.id);
        if (!(entity instanceof Player player)) {
            return;
        }
        Look look = Cosmetics.of(player.getScoreboardName());
        if (!look.aura().isEmpty() && !player.isSpectator()) {
            aura(poseStack, collector, light, look.aura(), state);
        }
        poseStack.pushPose();
        getParentModel().root().translateAndRotate(poseStack);
        this.elytra.submit(poseStack, collector, light, state);
        poseStack.popPose();
        if (!look.wings().isEmpty()) {
            poseStack.pushPose();
            getParentModel().root().translateAndRotate(poseStack);
            getParentModel().body.translateAndRotate(poseStack);
            wings(poseStack, collector, light, look.wings(), state);
            poseStack.popPose();
        }
        if (!look.hat().isEmpty()) {
            poseStack.pushPose();
            getParentModel().root().translateAndRotate(poseStack);
            getParentModel().head.translateAndRotate(poseStack);
            hat(poseStack, collector, light, look.hat());
            poseStack.popPose();
        }
    }

    private static void aura(PoseStack poseStack, SubmitNodeCollector collector, int light, String id,
                             AvatarRenderState state) {
        float time = state.ageInTicks;
        if (Look.shape(id).equals("feet")) {
            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(Auras.CIRCLE),
                    (pose, out) -> Auras.circle(pose, out, id, time));
            return;
        }
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutoutNoCull(Auras.TEXTURE),
                (pose, out) -> Auras.draw(pose, out, id, time, light));
    }

    // ---------- Flügel ----------

    private static void wings(PoseStack poseStack, SubmitNodeCollector collector, int light, String id,
                              AvatarRenderState state) {
        int index = Look.WINGS.indexOf(id);
        if (index < 0) {
            return;
        }
        boolean[][] filled = WingAtlas.pixels(id);
        boolean stiff = "tech".equals(Look.shape(id));
        float speed = Math.min(1.0F, state.walkAnimationSpeed);
        // Das Tempo darf nicht mit der Zeit multipliziert werden, sonst springt der Schlag bei jeder Bewegung.
        float beat = state.ageInTicks * 0.11F + state.walkAnimationPos * 0.22F;
        float power = (stiff ? 4.0F : 9.0F) + (stiff ? 3.0F : 7.0F) * speed;
        float base = (float) Math.toRadians(24.0F + Math.sin(beat) * power);
        // Die Spitze schwingt etwas später als die Wurzel, dadurch biegt sich der Flügel.
        float bend = (float) Math.toRadians((stiff ? 0.0F : 16.0F) + Math.sin(beat - 0.9F) * power * 0.9F);
        int cell = WingAtlas.CELL;
        float px = 0.7F / 16.0F;
        float half = 0.5F / 16.0F;
        float top = 4.0F / 16.0F - 15.0F * px;
        float[] cx = new float[cell + 1];
        float[] cz = new float[cell + 1];
        float[] sin = new float[cell + 1];
        float[] cos = new float[cell + 1];
        cx[0] = 0.4F / 16.0F;
        // Über einem Brustpanzer sitzen die Flügel etwas weiter hinten.
        cz[0] = (state.chestEquipment.isEmpty() ? 3.2F : 4.2F) / 16.0F;
        for (int i = 0; i <= cell; i++) {
            float angle = base + bend * i / cell;
            sin[i] = (float) Math.sin(angle);
            cos[i] = (float) Math.cos(angle);
            if (i > 0) {
                cx[i] = cx[i - 1] + cos[i] * px;
                cz[i] = cz[i - 1] + sin[i] * px;
            }
        }
        float u0 = index % WingAtlas.COLUMNS * cell;
        float v0 = index / WingAtlas.COLUMNS * cell;
        float tw = WingAtlas.COLUMNS * cell;
        float th = WingAtlas.ROWS * cell;
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutoutNoCull(WingAtlas.TEXTURE), (pose, out) -> {
            for (int side = -1; side <= 1; side += 2) {
                // Vorder- und Rückseite in Streifen, damit die Biegung rund aussieht.
                for (int face = -1; face <= 1; face += 2) {
                    for (int i = 0; i < cell; i += 4) {
                        int j = i + 4;
                        float ax = side * (cx[i] - sin[i] * half * face);
                        float az = cz[i] + cos[i] * half * face;
                        float bx = side * (cx[j] - sin[j] * half * face);
                        float bz = cz[j] + cos[j] * half * face;
                        float nx = -side * sin[i] * face;
                        float nz = cos[i] * face;
                        float ua = (u0 + i) / tw;
                        float ub = (u0 + j) / tw;
                        float bottom = top + cell * px;
                        vertex(pose, out, ax, top, az, ua, v0 / th, light, -1, nx, 0, nz);
                        vertex(pose, out, ax, bottom, az, ua, (v0 + cell) / th, light, -1, nx, 0, nz);
                        vertex(pose, out, bx, bottom, bz, ub, (v0 + cell) / th, light, -1, nx, 0, nz);
                        vertex(pose, out, bx, top, bz, ub, v0 / th, light, -1, nx, 0, nz);
                    }
                }
                // Kanten: jeder Randpixel bekommt eine kleine Seitenfläche.
                for (int x = 0; x < cell; x++) {
                    for (int y = 0; y < cell; y++) {
                        if (!filled[x][y]) {
                            continue;
                        }
                        float u = (u0 + x + 0.5F) / tw;
                        float v = (v0 + y + 0.5F) / th;
                        float y0 = top + y * px;
                        float y1 = y0 + px;
                        if (y == 0 || !filled[x][y - 1]) {
                            edge(pose, out, side, cx, cz, sin, cos, half, x, x + 1, y0, y0, u, v, light, 0, -1, 0);
                        }
                        if (y == cell - 1 || !filled[x][y + 1]) {
                            edge(pose, out, side, cx, cz, sin, cos, half, x, x + 1, y1, y1, u, v, light, 0, 1, 0);
                        }
                        if (x == 0 || !filled[x - 1][y]) {
                            edge(pose, out, side, cx, cz, sin, cos, half, x, x, y0, y1, u, v, light,
                                    -side * cos[x], 0, -sin[x]);
                        }
                        if (x == cell - 1 || !filled[x + 1][y]) {
                            edge(pose, out, side, cx, cz, sin, cos, half, x + 1, x + 1, y0, y1, u, v, light,
                                    side * cos[x + 1], 0, sin[x + 1]);
                        }
                    }
                }
            }
        });
    }

    /** Schmale Fläche von der Vorder- zur Rückseite, von Spalte a / Höhe ya bis Spalte b / Höhe yb. */
    private static void edge(PoseStack.Pose pose, VertexConsumer out, int side, float[] cx, float[] cz, float[] sin,
                             float[] cos, float half, int a, int b, float ya, float yb, float u, float v, int light,
                             float nx, float ny, float nz) {
        vertex(pose, out, side * (cx[a] + sin[a] * half), ya, cz[a] - cos[a] * half, u, v, light, EDGE, nx, ny, nz);
        vertex(pose, out, side * (cx[a] - sin[a] * half), ya, cz[a] + cos[a] * half, u, v, light, EDGE, nx, ny, nz);
        vertex(pose, out, side * (cx[b] - sin[b] * half), yb, cz[b] + cos[b] * half, u, v, light, EDGE, nx, ny, nz);
        vertex(pose, out, side * (cx[b] + sin[b] * half), yb, cz[b] - cos[b] * half, u, v, light, EDGE, nx, ny, nz);
    }

    // ---------- Hüte ----------

    private static void hat(PoseStack poseStack, SubmitNodeCollector collector, int light, String id) {
        String shape = Look.shape(id);
        int light2 = "halo".equals(shape) ? FULL_LIGHT : light;
        int rgb = Look.rgb(id);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutoutNoCull(CLOTH), (pose, out) -> {
            for (HatShapes.Box b : HatShapes.of(shape)) {
                int color = b.color(rgb);
                float[] p = b.corners();
                quad(pose, out, light2, color, b.cloth(), b.w(), b.h(), p, 0, 2, 3, 1);
                quad(pose, out, light2, color, b.cloth(), b.w(), b.h(), p, 5, 7, 6, 4);
                quad(pose, out, light2, color, b.cloth(), b.d(), b.h(), p, 4, 6, 2, 0);
                quad(pose, out, light2, color, b.cloth(), b.d(), b.h(), p, 1, 3, 7, 5);
                quad(pose, out, light2, color, b.cloth(), b.w(), b.d(), p, 4, 0, 1, 5);
                quad(pose, out, light2, color, b.cloth(), b.w(), b.d(), p, 2, 6, 7, 3);
            }
        });
    }

    /** Fläche aus vier Ecken, Reihenfolge oben, unten, unten, oben. Ein Pixel Stoff ist ein Pixel am Spieler. */
    private static void quad(PoseStack.Pose pose, VertexConsumer out, int light, int color, int cloth, float w, float h,
                             float[] p, int... corner) {
        // Die Fläche schaut nach außen: Kreuzprodukt aus rechter und unterer Kante.
        int o = corner[0] * 3;
        int down = corner[1] * 3;
        int right = corner[3] * 3;
        float ax = p[right] - p[o];
        float ay = p[right + 1] - p[o + 1];
        float az = p[right + 2] - p[o + 2];
        float bx = p[down] - p[o];
        float by = p[down + 1] - p[o + 1];
        float bz = p[down + 2] - p[o + 2];
        float nx = by * az - bz * ay;
        float ny = bz * ax - bx * az;
        float nz = bx * ay - by * ax;
        float length = Math.max(1.0E-4F, (float) Math.sqrt(nx * nx + ny * ny + nz * nz));
        float left = cloth / 4.0F;
        float u = left + Math.min(1.0F, w / 16.0F) / 4.0F;
        float v = Math.min(1.0F, h / 16.0F);
        for (int i = 0; i < 4; i++) {
            int c = corner[i] * 3;
            vertex(pose, out, p[c] / 16.0F, p[c + 1] / 16.0F, p[c + 2] / 16.0F,
                    i < 2 ? left : u, i == 1 || i == 2 ? v : 0, light, color, nx / length, ny / length, nz / length);
        }
    }

    /** Sammelt vier Ecken und gibt sie so aus, dass die Vorderseite zur Lichtrichtung passt. */
    static void vertex(PoseStack.Pose pose, VertexConsumer out, float x, float y, float z, float u, float v,
                       int light, int color, float nx, float ny, float nz) {
        float[] c = CORNERS[cornerCount++];
        c[0] = x;
        c[1] = y;
        c[2] = z;
        c[3] = u;
        c[4] = v;
        if (cornerCount < 4) {
            return;
        }
        cornerCount = 0;
        // Minecraft beleuchtet Rückseiten umgekehrt. Falsch herum gedrehte Flächen wären sonst fast schwarz.
        float ax = CORNERS[2][0] - CORNERS[0][0];
        float ay = CORNERS[2][1] - CORNERS[0][1];
        float az = CORNERS[2][2] - CORNERS[0][2];
        float bx = CORNERS[3][0] - CORNERS[1][0];
        float by = CORNERS[3][1] - CORNERS[1][1];
        float bz = CORNERS[3][2] - CORNERS[1][2];
        float facing = (ay * bz - az * by) * nx + (az * bx - ax * bz) * ny + (ax * by - ay * bx) * nz;
        for (int i = 0; i < 4; i++) {
            float[] p = CORNERS[facing < 0 ? 3 - i : i];
            out.addVertex(pose, p[0], p[1], p[2]).setColor(color).setUv(p[3], p[4]).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light).setNormal(pose, nx, ny, nz);
        }
    }
}
