package de.nxclient;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Schnell beitreten: Der Nx Launcher schreibt die Serveradresse in nx-join.txt.
 * Beim Start verbindet sich das Spiel einmal direkt mit diesem Server.
 */
public final class QuickJoin {
    private static final long MAX_AGE_MS = 15 * 60 * 1000L;
    private static boolean done;

    private QuickJoin() {
    }

    public static void tick(Minecraft mc) {
        if (done || mc.getOverlay() != null
                || !(mc.screen instanceof NxTitleScreen || mc.screen instanceof TitleScreen)) {
            return;
        }
        done = true;
        String address = read();
        if (address != null && ServerAddress.isValidAddress(address)) {
            ServerData data = new ServerData(address, address, ServerData.Type.OTHER);
            ConnectScreen.startConnecting(mc.screen, mc, ServerAddress.parseString(address), data, false, null);
        }
    }

    private static String read() {
        Path file = FabricLoader.getInstance().getGameDir().resolve("nx-join.txt");
        try {
            if (!Files.exists(file)) {
                return null;
            }
            long age = System.currentTimeMillis() - Files.getLastModifiedTime(file).toMillis();
            String address = Files.readString(file).trim();
            Files.delete(file);
            return age > MAX_AGE_MS || address.isEmpty() ? null : address;
        } catch (Exception e) {
            NxClient.LOGGER.warn("nx-join.txt konnte nicht gelesen werden", e);
            return null;
        }
    }
}
