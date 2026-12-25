package de.nxclient;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.registries.BuiltInRegistries;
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
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
    private static Map<String, Block> names = Map.of();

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
            Map<String, Block> map = new HashMap<>();
            List<String> lines = new ArrayList<>();
            for (Block block : BuiltInRegistries.BLOCK) {
                if (block == Blocks.AIR || block == Blocks.CAVE_AIR || block == Blocks.VOID_AIR) {
                    continue;
                }
                String name = block.getName().getString().trim();
                String key = name.toLowerCase(Locale.ROOT);
                if (name.isEmpty() || name.length() > 60 || map.putIfAbsent(key, block) != null) {
                    continue;
                }
                lines.add(name);
            }
            names = map;
            Files.createDirectories(file.getParent());
            Files.write(file, lines, StandardCharsets.UTF_8);

            try (InputStream in = Voice.class.getResourceAsStream("/assets/nxclient/listen.ps1")) {
                String script = new String(in.readAllBytes(), StandardCharsets.UTF_8)
                        .replace("PFAD", file.toString().replace("'", "''"))
                        .replace("SPIEL", String.valueOf(ProcessHandle.current().pid()))
                        .replaceAll("\\s*\\R\\s*", " ");
                Process p = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-Command", script)
                        .redirectError(ProcessBuilder.Redirect.DISCARD).start();
                p.getOutputStream().close();
                process = p;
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
                heard(new String(Base64.getDecoder().decode(line.trim()), StandardCharsets.UTF_8));
            }
        } catch (Exception e) {
            NxClient.LOGGER.debug("Sprachsteuerung beendet", e);
        }
    }

    /** Erkannter Satz, z. B. "lösch stein". Vorne die Auslöser abschneiden, der Rest ist der Block. */
    private static void heard(String text) {
        String[] words = text.toLowerCase(Locale.ROOT).trim().split("\\s+");
        int start = 0;
        while (start < words.length && TRIGGERS.contains(words[start])) {
            start++;
        }
        if (start == 0 || start >= words.length) {
            return;
        }
        String name = String.join(" ", java.util.Arrays.copyOfRange(words, start, words.length));
        Block block = names.get(name);
        if (block != null) {
            Minecraft.getInstance().execute(() -> ChunkClear.clear(block));
        }
    }
}
