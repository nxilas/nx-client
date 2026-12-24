package de.nxclient.cosmetic;

import de.nxclient.Lang;
import de.nxclient.NxClient;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Setzt den im Nx Launcher ausgesuchten Skin beim eigenen Minecraft-Konto.
 * Die Anmeldung geht nur an die offizielle Minecraft-Adresse und wird nirgends gespeichert.
 */
public final class SkinUpload {
    private static final String URL = "https://api.minecraftservices.com/minecraft/profile/skins";

    /** Meldung für den Startbildschirm. */
    public static volatile String message = "";
    private static boolean started;

    private SkinUpload() {
    }

    public static void tick(Minecraft mc) {
        if (started || mc.getOverlay() != null) {
            return;
        }
        started = true;
        Path image = FabricLoader.getInstance().getGameDir().resolve("nx-skin.png");
        Path variant = FabricLoader.getInstance().getGameDir().resolve("nx-skin.txt");
        if (!Files.exists(image)) {
            return;
        }
        String token = mc.getUser().getAccessToken();
        message = Lang.t("Skin wird gesetzt ...", "Setting skin ...");
        CompletableFuture.runAsync(() -> {
            try {
                boolean slim = Files.exists(variant) && Files.readString(variant).trim().equals("slim");
                int status = upload(Files.readAllBytes(image), slim, token);
                if (status == 200) {
                    message = Lang.t("Skin gesetzt! Du siehst ihn nach dem nächsten Start.",
                            "Skin set! You will see it after the next start.");
                } else {
                    message = Lang.t("Skin konnte nicht gesetzt werden (Fehler ", "Skin could not be set (error ") + status + ")";
                }
                Files.deleteIfExists(image);
                Files.deleteIfExists(variant);
            } catch (Exception e) {
                message = Lang.t("Skin konnte nicht gesetzt werden.", "Skin could not be set.");
                NxClient.LOGGER.warn("Skin konnte nicht gesetzt werden: {}", e.getClass().getSimpleName());
            }
        });
    }

    private static int upload(byte[] png, boolean slim, String token) throws IOException, InterruptedException {
        String boundary = "nx-" + UUID.randomUUID();
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        write(body, "--" + boundary + "\r\nContent-Disposition: form-data; name=\"variant\"\r\n\r\n"
                + (slim ? "slim" : "classic") + "\r\n--" + boundary
                + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"skin.png\"\r\nContent-Type: image/png\r\n\r\n");
        body.write(png);
        write(body, "\r\n--" + boundary + "--\r\n");
        HttpRequest request = HttpRequest.newBuilder(URI.create(URL))
                .timeout(Duration.ofSeconds(30))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray())).build();
        return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private static void write(ByteArrayOutputStream out, String text) throws IOException {
        out.write(text.getBytes(StandardCharsets.UTF_8));
    }
}
