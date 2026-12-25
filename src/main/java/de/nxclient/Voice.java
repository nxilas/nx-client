package de.nxclient;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Blöcke per Sprache entfernen. Ein kleines Windows-Programm hört zu und erkennt die Blocknamen, die der Client ihm
 * vorgibt. Sagt man z. B. "lösch Stein", verschwindet Stein im Chunk. Nichts geht ins Internet, es läuft alles lokal.
 */
public final class Voice {
    private static final boolean WINDOWS = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("windows");
    /** Diese Wörter sagt man vor dem Block, sie gehören nicht zum Namen. */
    private static final Set<String> TRIGGERS = Set.of("lösch", "lösche", "weg", "entferne", "entfern", "clear", "remove", "delete", "nx");

    private static Process process;
    private static boolean failed;
    private static boolean started;

    private Voice() {
    }

    public static void tick(Minecraft mc) {
        if (!WINDOWS || failed) {
            return;
        }
        IntegratedServer server = mc.getSingleplayerServer();
        boolean want = Module.CLEAR.enabled && server != null && !server.isPublished() && mc.level != null;
        if (want && process == null) {
            start();
        } else if (!want && process != null) {
            stop();
        }
    }

    private static void stop() {
        process.destroy();
        process = null;
    }

    private static void start() {
        try {
            Path file = FabricLoader.getInstance().getConfigDir().resolve("nx-sprache.txt");
            Files.createDirectories(file.getParent());
            Files.write(file, BlockNames.phrases(), StandardCharsets.UTF_8);

            try (InputStream in = Voice.class.getResourceAsStream("/assets/nxclient/listen.ps1")) {
                String script = new String(in.readAllBytes(), StandardCharsets.UTF_8)
                        .replace("PFAD", file.toString().replace("'", "''"))
                        .replace("SPIEL", String.valueOf(ProcessHandle.current().pid()))
                        .replaceAll("\\s*\\R\\s*", " ");
                Process p = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-Command", script)
                        .redirectError(ProcessBuilder.Redirect.DISCARD).start();
                p.getOutputStream().close();
                process = p;
                started = false;
                Runtime.getRuntime().addShutdownHook(new Thread(p::destroy));
                Thread reader = new Thread(() -> read(p), "Nx Sprache");
                reader.setDaemon(true);
                reader.start();
            }
        } catch (Exception e) {
            failed = true;
            NxClient.LOGGER.warn("Sprachsteuerung geht nicht", e);
        }
    }

    private static void read(Process p) {
        try (BufferedReader in = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.US_ASCII))) {
            String line;
            while ((line = in.readLine()) != null) {
                if (p != process || line.isBlank()) {
                    continue;
                }
                line(line.trim());
            }
        } catch (Exception e) {
            NxClient.LOGGER.debug("Sprachsteuerung beendet", e);
        }
        // Ohne "OK" ist das Programm gleich wieder abgestürzt: dann fehlt wohl die Spracherkennung.
        if (p == process && !started) {
            failed = true;
            process = null;
            say(Lang.t("Sprache konnte nicht starten. Ist die Windows-Spracherkennung installiert?",
                    "Voice could not start. Is Windows speech recognition installed?"));
        }
    }

    private static void line(String line) {
        if (line.startsWith("OK:")) {
            started = true;
            say(Lang.t("Ich höre zu (", "Listening (") + line.substring(3) + Lang.t("). Sag z. B. \"lösch Stein\".",
                    "). Say e.g. \"clear stone\"."));
        } else if (line.equals("ERR:erkennung") || line.equals("ERR:speech") || line.equals("ERR:grammatik")) {
            say(Lang.t("Windows-Spracherkennung fehlt. Füge sie in den Windows-Einstellungen unter Sprache hinzu.",
                    "Windows speech recognition is missing. Add it in Windows Settings under Speech."));
        } else if (line.equals("ERR:mikro")) {
            say(Lang.t("Kein Mikrofon gefunden. Schließ eins an und schalte das Modul neu ein.",
                    "No microphone found. Connect one and switch the module off and on."));
        } else if (line.startsWith("W:") || line.startsWith("H:")) {
            heard(new String(Base64.getDecoder().decode(line.substring(2)), StandardCharsets.UTF_8), line.charAt(0) == 'W');
        }
    }

    private static void say(String text) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            if (mc.player != null) {
                mc.player.displayClientMessage(net.minecraft.network.chat.Component.literal("[Nx] " + text), false);
            }
        });
    }

    /** Erkannter Satz, z. B. "lösch stein". Vorne die Auslöser abschneiden, der Rest ist der Block. */
    private static void heard(String text, boolean sure) {
        String[] words = text.toLowerCase(Locale.ROOT).trim().split("\\s+");
        int start = 0;
        while (start < words.length && TRIGGERS.contains(words[start])) {
            start++;
        }
        String name = start < words.length ? String.join(" ", java.util.Arrays.copyOfRange(words, start, words.length)) : "";
        Block block = name.isEmpty() ? null : BlockNames.resolve(name);
        if (sure && block != null) {
            Minecraft.getInstance().execute(() -> ChunkClear.clear(block));
        } else {
            // Zeigt, dass das Zuhören geht, auch wenn der Name nicht sicher erkannt wurde.
            say(Lang.t("Gehört: \"", "Heard: \"") + text + "\""
                    + (block == null && !name.isEmpty() ? Lang.t(" (kein Block)", " (no block)") : Lang.t(" (undeutlich)", " (unclear)")));
        }
    }
}
