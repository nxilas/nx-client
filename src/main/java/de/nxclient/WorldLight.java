package de.nxclient;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.blaze3d.systems.RenderSystem;
import de.nxclient.mixin.PostChainAccessor;
import de.nxclient.mixin.PostPassAccessor;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryStack;

import java.lang.reflect.Method;
import java.util.Map;

/**
 * Licht, Schatten, Wasser und Himmel der Nx-Shader. Rechnet mit der Tiefe vom fertigen Bild, braucht also keine
 * weiteren Mods. Hier werden Sonnenstand, Himmelsfarben und Kamera ausgerechnet und an die Shader übergeben.
 */
public final class WorldLight {
    private static final int SIZE = 224;
    private static final String FRAME = "NxFrame";

    private static GpuBuffer buffer;
    private static float open = 1;
    private static long lastFrame = System.nanoTime();
    private static boolean failed;
    private static Method irisInUse;
    private static Object iris;
    private static boolean irisChecked;

    private WorldLight() {
    }

    public static void render(GraphicsResourceAllocator resources, DeltaTracker delta, Camera camera, Matrix4f view,
                              Matrix4f projection) {
        Minecraft mc = Minecraft.getInstance();
        if (Shaders.selected().isEmpty() || failed || mc.level == null || shaderPackInUse()) {
            return;
        }
        PostChain chain = mc.getShaderManager().getPostChain(NxClient.id("welt/" + Shaders.selected()), LevelTargetBundle.MAIN_TARGETS);
        if (chain == null) {
            return;
        }
        try {
            if (buffer == null || buffer.isClosed()) {
                buffer = RenderSystem.getDevice().createBuffer(() -> "Nx Licht", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, SIZE);
            }
            for (PostPass pass : ((PostChainAccessor) chain).nxclient$passes()) {
                Map<String, GpuBuffer> uniforms = ((PostPassAccessor) pass).nxclient$uniforms();
                GpuBuffer old = uniforms.get(FRAME);
                if (old != null && old != buffer) {
                    old.close();
                    uniforms.put(FRAME, buffer);
                }
            }
            write(mc, mc.level, delta.getGameTimeDeltaPartialTick(false), camera, view, projection);
            chain.process(mc.getMainRenderTarget(), resources);
        } catch (RuntimeException e) {
            // Lieber ohne Shader weiterspielen als abstürzen.
            failed = true;
            NxClient.LOGGER.error("Nx-Shader wurden ausgeschaltet", e);
        }
    }

    /** Große Shaderpacks machen ihr eigenes Licht, dann bleibt nur die Farbstimmung an. */
    private static boolean shaderPackInUse() {
        if (!irisChecked) {
            irisChecked = true;
            if (ShaderPacks.irisLoaded()) {
                try {
                    Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                    iris = api.getMethod("getInstance").invoke(null);
                    irisInUse = api.getMethod("isShaderPackInUse");
                } catch (ReflectiveOperationException e) {
                    NxClient.LOGGER.warn("Iris antwortet nicht", e);
                }
            }
        }
        try {
            return irisInUse != null && (boolean) irisInUse.invoke(iris);
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    private static void write(Minecraft mc, ClientLevel level, float partial, Camera camera, Matrix4f view, Matrix4f projection) {
        long now = System.nanoTime();
        float seconds = Math.min(0.1F, (now - lastFrame) / 1.0e9F);
        lastFrame = now;

        Matrix4f toScreen = new Matrix4f(projection).mul(view);
        Matrix4f toWorld = new Matrix4f(toScreen).invert();
        Vec3 eye = camera.position();
        boolean hasSky = level.dimensionType().hasSkyLight();
        boolean under = camera.getFluidInCamera() != FogType.NONE;
        // In Höhlen kommt keine Sonne an. Weicher Übergang, damit es am Eingang nicht springt.
        float sky = hasSky ? level.getBrightness(LightLayer.SKY, camera.blockPosition()) / 15.0F : 0;
        open += (smooth(0.05F, 0.75F, sky) - open) * (1 - (float) Math.exp(-seconds * 2.5F));

        double part = level.getDayTime() / 24000.0 - 0.25;
        part -= Math.floor(part);
        double angle = (part * 2 + 0.5 - Math.cos(part * Math.PI) / 2) / 3 * Math.PI * 2;
        Vector3f sun = new Vector3f((float) -Math.sin(angle), (float) Math.cos(angle), 0.18F).normalize();
        float height = sun.y;
        float day = smooth(-0.02F, 0.30F, height);
        float dusk = smooth(-0.22F, 0.02F, height) * (1 - smooth(0.10F, 0.42F, height));
        boolean night = height < -0.04F;
        float rain = hasSky ? level.getRainLevel(partial) : 0;

        Vector3f zenith = mix(new Vector3f(0.022F, 0.034F, 0.095F), new Vector3f(0.17F, 0.38F, 0.80F), day);
        Vector3f horizon = mix(new Vector3f(0.085F, 0.115F, 0.225F), new Vector3f(0.62F, 0.78F, 0.95F), day);
        zenith = mix(zenith, new Vector3f(0.20F, 0.21F, 0.46F), dusk * 0.75F);
        horizon = mix(horizon, new Vector3f(1.00F, 0.52F, 0.28F), dusk * 0.90F);
        float gray = 0.10F + 0.42F * day;
        zenith = mix(zenith, new Vector3f(gray * 0.8F, gray * 0.86F, gray), rain * 0.8F);
        horizon = mix(horizon, new Vector3f(gray, gray * 1.03F, gray * 1.1F), rain * 0.8F);
        Vector3f color = night ? new Vector3f(0.50F, 0.62F, 0.95F)
                : mix(new Vector3f(1.0F, 0.94F, 0.82F), new Vector3f(1.0F, 0.58F, 0.28F), dusk);
        // Beim Wechsel zwischen Sonne und Mond ist das Licht kurz ganz schwach.
        float power = night ? 0.42F * smooth(0.04F, 0.22F, -height) : 0.15F + 0.85F * smooth(-0.04F, 0.16F, height);
        if (night) {
            sun.negate();
        }

        try (MemoryStack stack = MemoryStack.stackPush()) {
            Std140Builder out = Std140Builder.onStack(stack, SIZE)
                    .putMat4f(toWorld)
                    .putMat4f(toScreen)
                    .putVec4(sun.x, sun.y, sun.z, power)
                    .putVec4(color.x, color.y, color.z, night ? 1 : 0)
                    .putVec4(zenith.x, zenith.y, zenith.z, open)
                    .putVec4(horizon.x, horizon.y, horizon.z, rain)
                    .putVec4((float) wrap(eye.x), (float) wrap(eye.y), (float) wrap(eye.z), (now / 1_000_000L % 3_600_000L) / 1000.0F)
                    .putVec4(Shaders.quality(), under ? 1 : 0, hasSky ? 1 : 0, mc.options.getEffectiveRenderDistance() * 16);
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffer.slice(), out.get());
        }
    }

    /** Kürzt Koordinaten, damit sie auch weit draußen genau bleiben. */
    private static double wrap(double value) {
        return value - Math.floor(value / 512) * 512;
    }

    private static float smooth(float from, float to, float value) {
        float t = Math.clamp((value - from) / (to - from), 0.0F, 1.0F);
        return t * t * (3 - 2 * t);
    }

    private static Vector3f mix(Vector3f a, Vector3f b, float part) {
        return new Vector3f(a).lerp(b, part);
    }
}
