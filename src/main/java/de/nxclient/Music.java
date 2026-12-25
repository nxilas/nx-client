package de.nxclient;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;

/**
 * Welche Musik gerade läuft. Windows weiß das selbst (Spotify, Browser und so weiter), ein kleines
 * PowerShell-Skript fragt jede Sekunde nach. In der Ecke stehen Bild und Name, in der Welt steht der Liedtext.
 */
public final class Music {
    public record Song(String title, String artist, long duration) {
    }

    private static final boolean WINDOWS = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("windows");
    private static volatile Song song;
    /** Stelle im Lied in Millisekunden, gemessen zum Zeitpunkt measured. */
    private static volatile long position;
    private static volatile long measured;
    private static volatile byte[] newCover;
    private static DynamicTexture cover;
    private static final Identifier COVER = NxClient.id("music_cover");
    private static Process process;
    private static boolean failed;

    private Music() {
    }

    public static Song song() {
        return song;
    }

    /** Bild vom Lied oder null. */
    public static Identifier cover() {
        return cover == null ? null : COVER;
    }

    private static void updateCover(Minecraft mc) {
        byte[] data = newCover;
        if (data == null) {
            return;
        }
        newCover = null;
        if (cover != null) {
            mc.getTextureManager().release(COVER);
            cover = null;
        }
        if (data.length > 0) {
            try {
                NativeImage image = NativeImage.read(data);
                cover = new DynamicTexture(() -> "Nx Musik", image);
                mc.getTextureManager().register(COVER, cover);
            } catch (Exception e) {
                cover = null;
                NxClient.LOGGER.debug("Bild vom Lied geht nicht", e);
            }
        }
    }

    public static void tick(Minecraft mc) {
        updateCover(mc);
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
                if (p != process) {
                    continue;
                }
                if (parts[0].equals("S") && parts.length == 5) {
                    if (parts[1].isEmpty()) {
                        song = null;
                        continue;
                    }
                    long at = Long.parseLong(parts[3]);
                    long now = System.nanoTime();
                    long guess = position + (now - measured) / 1_000_000;
                    Song next = new Song(decode(parts[1]), decode(parts[2]), Long.parseLong(parts[4]));
                    // Kleine Schwankungen ignorieren, sonst springt der Text hin und her.
                    if (!next.equals(song) || Math.abs(at - guess) > 250) {
                        position = at;
                        measured = now;
                    }
                    song = next;
                } else if (parts[0].equals("B") && parts.length == 2) {
                    newCover = Base64.getDecoder().decode(parts[1]);
                } else {
                    song = null;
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
            List<String> rows = rows(now);
            if (rows.isEmpty()) {
                return;
            }
            Vec3 feet = enemy.getPosition(partialTick);
            Vec3 to = new Vec3(feet.x - eye.x, 0, feet.z - eye.z).normalize();
            // Rechts neben dem Gegner, von uns aus gesehen.
            double widest = 0;
            for (String row : rows) {
                widest = Math.max(widest, Ui.font().width(row));
            }
            double aside = 0.65 + widest * SIZE / 32;
            text(rows, new Vec3(feet.x - to.z * aside, feet.y + enemy.getBbHeight() * 0.8, feet.z + to.x * aside));
            return;
        }
        List<String> rows = rows(now);
        // Schwebt vor uns und zieht weich hinterher.
        Vec3 goal = eye.add(mc.player.getViewVector(partialTick).scale(4.5)).add(0, 1.1, 0);
        long time = System.nanoTime();
        double part = Math.min(1, (time - lastFrame) / 1.0e9 * 3);
        lastFrame = time;
        floating = floating == null || floating.distanceToSqr(goal) > 144 ? goal : floating.add(goal.subtract(floating).scale(part));
        text(rows, floating);
    }

    private static final float SIZE = 0.42F;
    private static final int ROW_WIDTH = 130;
    private static Song missing;
    private static long missingSince;

    /** Die Zeile, die gerade gesungen wird, auf höchstens drei Reihen verteilt. */
    private static List<String> rows(Song now) {
        Lyrics.want(now);
        String line = switch (Lyrics.state()) {
            case LOADING -> "";
            case READY -> Lyrics.at(position + (System.nanoTime() - measured) / 1_000_000 + 150);
            case MISSING -> {
                if (!now.equals(missing)) {
                    missing = now;
                    missingSince = System.nanoTime();
                }
                // Nur kurz Bescheid sagen, dann nicht weiter stören.
                yield System.nanoTime() - missingSince < 5_000_000_000L
                        ? Lang.t("Kein Text für dieses Lied gefunden", "No lyrics found for this song") : "";
            }
        };
        List<String> rows = new ArrayList<>();
        StringBuilder row = new StringBuilder();
        for (String word : line.split(" ")) {
            if (!row.isEmpty() && Ui.font().width(row + " " + word) > ROW_WIDTH && rows.size() < 2) {
                rows.add(row.toString());
                row.setLength(0);
            }
            row.append(row.isEmpty() ? "" : " ").append(word);
        }
        if (!row.isEmpty()) {
            rows.add(row.toString());
        }
        return rows;
    }

    /** Normale Schrift in der Welt: hinter Wänden sieht man sie nicht. */
    private static void text(List<String> rows, Vec3 at) {
        for (int i = 0; i < rows.size(); i++) {
            Gizmos.billboardText(rows.get(i), at.add(0, ((rows.size() - 1) / 2.0 - i) * 0.28, 0),
                    TextGizmo.Style.forColorAndCentered(0xFFFFFFFF).withScale(SIZE));
        }
    }

    /** Kürzt lange Titel mit Punkten am Ende. */
    public static String fit(Font font, String text, int width) {
        return font.width(text) <= width ? text : font.plainSubstrByWidth(text, width - 6) + "...";
    }
}
