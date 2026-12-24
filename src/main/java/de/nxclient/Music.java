package de.nxclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Locale;

/**
 * Welche Musik gerade läuft. Windows weiß das selbst (Spotify, Browser und so weiter), ein kleines
 * PowerShell-Skript fragt alle zwei Sekunden nach. Es geht nichts ins Internet.
 */
public final class Music {
    public record Song(String title, String artist) {
    }

    private static final boolean WINDOWS = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("windows");
    private static volatile Song song;
    private static Process process;
    private static boolean failed;

    private Music() {
    }

    public static Song song() {
        return song;
    }

    public static void tick(Minecraft mc) {
        if (!WINDOWS || failed) {
            return;
        }
        if (Module.MUSIC.enabled && process == null) {
            start();
        } else if (!Module.MUSIC.enabled && process != null) {
            process.destroy();
            process = null;
            song = null;
        }
    }

    private static void start() {
        try (InputStream in = Music.class.getResourceAsStream("/assets/nxclient/music.ps1")) {
            String script = new String(in.readAllBytes(), StandardCharsets.UTF_8)
                    .replace("SPIEL", String.valueOf(ProcessHandle.current().pid()))
                    .replaceAll("\\s*\\R\\s*", " ");
            Process p = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-Command", script)
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start();
            p.getOutputStream().close();
            process = p;
            Runtime.getRuntime().addShutdownHook(new Thread(p::destroy));
            Thread reader = new Thread(() -> read(p), "Nx Musik");
            reader.setDaemon(true);
            reader.start();
        } catch (Exception e) {
            failed = true;
            NxClient.LOGGER.warn("Musikanzeige geht nicht", e);
        }
    }

    private static void read(Process p) {
        try (BufferedReader in = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.US_ASCII))) {
            String line;
            while ((line = in.readLine()) != null) {
                String[] parts = line.trim().split(":", -1);
                Song next = null;
                if (parts.length == 2 && !parts[0].isEmpty()) {
                    next = new Song(decode(parts[0]), decode(parts[1]));
                }
                if (p == process) {
                    song = next;
                }
            }
        } catch (Exception e) {
            NxClient.LOGGER.debug("Musikanzeige beendet", e);
        }
        if (p == process) {
            song = null;
        }
    }

    private static String decode(String text) {
        return new String(Base64.getDecoder().decode(text), StandardCharsets.UTF_8).replaceAll("[\\p{Cntrl}§]", "").trim();
    }

    // ---------- In der Welt ----------

    /** 0 = Ecke, 1 = neben dem Gegner, 2 = in der Luft. */
    public static int place;
    private static Player enemy;
    private static Vec3 floating;
    private static long lastFrame;

    public static String placeName() {
        return place == 1 ? Lang.t("Gegner", "Enemy") : place == 2 ? Lang.t("Luft", "Air") : Lang.t("Ecke", "Corner");
    }

    /** Wahr, wenn das Lied gerade in der Welt steht und nicht in der Ecke. */
    public static boolean inWorld() {
        return place == 2 || place == 1 && enemy != null;
    }

    /** Gegner ist, wen man zuletzt geschlagen oder angeschaut hat, bis er weg ist. */
    private static void findEnemy(Minecraft mc) {
        if (mc.player.getLastHurtMob() instanceof Player hit && usable(mc, hit)
                && mc.player.tickCount - mc.player.getLastHurtMobTimestamp() < 200) {
            enemy = hit;
        } else if (mc.crosshairPickEntity instanceof Player seen && usable(mc, seen)) {
            enemy = seen;
        } else if (enemy != null && !usable(mc, enemy)) {
            enemy = null;
        }
    }

    private static boolean usable(Minecraft mc, Player other) {
        return other != mc.player && other.level() == mc.level && other.isAlive() && !other.isInvisible()
                && !other.isSpectator() && other.distanceToSqr(mc.player) < 24 * 24;
    }

    public static void emit(float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui) {
            enemy = null;
            floating = null;
            return;
        }
        Song now = song;
        if (!Module.MUSIC.enabled || place == 0 || now == null) {
            return;
        }
        Vec3 eye = mc.player.getEyePosition(partialTick);
        if (place == 1) {
            findEnemy(mc);
            if (enemy == null) {
                return;
            }
            Vec3 feet = enemy.getPosition(partialTick);
            Vec3 to = new Vec3(feet.x - eye.x, 0, feet.z - eye.z).normalize();
            // Rechts neben dem Gegner, von uns aus gesehen.
            String title = fit(Ui.font(), now.title(), 120);
            double aside = 0.65 + Math.max(Ui.font().width(title) * TITLE, Ui.font().width(fit(Ui.font(), now.artist(), 120)) * ARTIST) / 32;
            text(now, new Vec3(feet.x - to.z * aside, feet.y + enemy.getBbHeight() * 0.8, feet.z + to.x * aside));
            return;
        }
        // Schwebt vor uns und zieht weich hinterher.
        Vec3 goal = eye.add(mc.player.getViewVector(partialTick).scale(4.5)).add(0, 1.1, 0);
        long time = System.nanoTime();
        double part = Math.min(1, (time - lastFrame) / 1.0e9 * 3);
        lastFrame = time;
        floating = floating == null || floating.distanceToSqr(goal) > 144 ? goal : floating.add(goal.subtract(floating).scale(part));
        text(now, floating);
    }

    private static final float TITLE = 0.42F;
    private static final float ARTIST = 0.3F;

    /** Normale Schrift in der Welt: hinter Wänden sieht man sie nicht. */
    private static void text(Song now, Vec3 at) {
        Gizmos.billboardText(fit(Ui.font(), now.title(), 120), at, TextGizmo.Style.forColorAndCentered(0xFFFFFFFF).withScale(TITLE));
        if (!now.artist().isEmpty()) {
            Gizmos.billboardText(fit(Ui.font(), now.artist(), 120), at.add(0, -0.26, 0),
                    TextGizmo.Style.forColorAndCentered(Ui.ACCENT).withScale(ARTIST));
        }
    }

    /** Kürzt lange Titel mit Punkten am Ende. */
    public static String fit(Font font, String text, int width) {
        return font.width(text) <= width ? text : font.plainSubstrByWidth(text, width - 6) + "...";
    }
}
