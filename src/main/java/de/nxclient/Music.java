package de.nxclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;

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

    /** Kürzt lange Titel mit Punkten am Ende. */
    public static String fit(Font font, String text, int width) {
        return font.width(text) <= width ? text : font.plainSubstrByWidth(text, width - 6) + "...";
    }
}
