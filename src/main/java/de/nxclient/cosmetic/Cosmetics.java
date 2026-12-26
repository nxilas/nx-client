package de.nxclient.cosmetic;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import de.nxclient.NxClient;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/** Eigene Kosmetik und die der Freunde aus dem GitHub-Ordner "shared". */
public final class Cosmetics {
    private static final String LIST = "https://api.github.com/repos/nxilas/nx-client/contents/shared";
    private static final String RAW = "https://raw.githubusercontent.com/nxilas/nx-client/main/shared/";
    private static final int MAX_BYTES = 2_000_000;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NORMAL).build();

    private static final Map<String, Look> FRIENDS = new ConcurrentHashMap<>();
    private static final Map<String, Identifier> CUSTOM_CAPES = new ConcurrentHashMap<>();

    private static Look own = Look.NONE;
    private static boolean started;

    private Cosmetics() {
    }

    private static Path gameDir() {
        return FabricLoader.getInstance().getGameDir();
    }

    private static Path configFile() {
        return FabricLoader.getInstance().getConfigDir().resolve("nxcosmetics.json");
    }

    public static Path customCapeFile() {
        return gameDir().resolve("nx-cape.png");
    }

    public static void load() {
        try {
            if (Files.exists(configFile())) {
                own = Look.read(GSON.fromJson(Files.readString(configFile()), JsonObject.class));
            }
        } catch (Exception e) {
            NxClient.LOGGER.warn("Kosmetik konnte nicht geladen werden", e);
        }
    }

    /** Lädt Bilder erst, wenn das Spiel bereit ist. */
    public static void tick(Minecraft mc) {
        if (started || mc.getOverlay() != null) {
            return;
        }
        started = true;
        try {
            // Der Launcher zeigt damit den richtigen Skin an.
            Files.writeString(gameDir().resolve("nx-player.txt"), mc.getUser().getName());
        } catch (IOException e) {
            NxClient.LOGGER.warn("Spielername konnte nicht gespeichert werden", e);
        }
        if (Files.exists(customCapeFile())) {
            try {
                register(ownName(), Files.readAllBytes(customCapeFile()));
            } catch (IOException e) {
                NxClient.LOGGER.warn("Eigenes Cape konnte nicht geladen werden", e);
            }
        }
        CompletableFuture.runAsync(Cosmetics::loadFriends);
    }

    private static String ownName() {
        return Minecraft.getInstance().getUser().getName().toLowerCase(Locale.ROOT);
    }

    public static Look own() {
        return own;
    }

    public static boolean hasCustomCape() {
        return CUSTOM_CAPES.containsKey(ownName());
    }

    public static void setOwn(Look look) {
        own = look;
        try {
            Files.createDirectories(configFile().getParent());
            Files.writeString(configFile(), GSON.toJson(look.write()));
        } catch (IOException e) {
            NxClient.LOGGER.warn("Kosmetik konnte nicht gespeichert werden", e);
        }
    }

    public static Look of(String playerName) {
        String name = playerName.toLowerCase(Locale.ROOT);
        return name.equals(ownName()) ? own : FRIENDS.getOrDefault(name, Look.NONE);
    }

    /** Bild des Capes oder null. */
    public static Identifier cape(String playerName) {
        String cape = of(playerName).cape();
        if (cape.isEmpty()) {
            return null;
        }
        return Look.CUSTOM.equals(cape)
                ? CUSTOM_CAPES.get(playerName.toLowerCase(Locale.ROOT)) : CapeAtlas.texture(cape);
    }

    public static Identifier ownCustomCape() {
        return CUSTOM_CAPES.get(ownName());
    }

    /** Speichert ein selbst gemaltes Cape, lädt es sofort und zieht es an. Muss auf dem Spiel-Thread laufen. */
    public static boolean applyCustomCape(byte[] png) {
        try {
            Files.createDirectories(customCapeFile().getParent());
            Files.write(customCapeFile(), png);
        } catch (IOException e) {
            NxClient.LOGGER.warn("Eigenes Cape konnte nicht gespeichert werden", e);
            return false;
        }
        register(ownName(), png);
        if (!CUSTOM_CAPES.containsKey(ownName())) {
            return false;
        }
        setOwn(new Look(Look.CUSTOM, own.wings(), own.hat(), own.aura()));
        return true;
    }

    /** Legt die eigenen Dateien zum Hochladen bereit (Ordner nx-freigabe). */
    public static boolean share() {
        try {
            Path folder = gameDir().resolve("nx-freigabe");
            Files.createDirectories(folder);
            Files.writeString(folder.resolve(ownName() + ".json"), GSON.toJson(own.write()));
            Path image = folder.resolve(ownName() + ".png");
            if (Look.CUSTOM.equals(own.cape()) && Files.exists(customCapeFile())) {
                Files.copy(customCapeFile(), image, StandardCopyOption.REPLACE_EXISTING);
            } else {
                Files.deleteIfExists(image);
            }
            return true;
        } catch (IOException e) {
            NxClient.LOGGER.warn("Freigabe hat nicht geklappt", e);
            return false;
        }
    }

    // ---------- Freunde ----------

    private static void loadFriends() {
        try {
            byte[] list = get(LIST);
            if (list == null) {
                return;
            }
            Set<String> files = new HashSet<>();
            for (JsonElement entry : GSON.fromJson(new String(list, java.nio.charset.StandardCharsets.UTF_8), JsonArray.class)) {
                files.add(entry.getAsJsonObject().get("name").getAsString());
            }
            for (String file : files) {
                String name = file.replace(".json", "");
                if (!file.endsWith(".json") || !name.matches("[a-z0-9_]{1,16}") || name.equals(ownName())) {
                    continue;
                }
                loadFriend(name, files.contains(name + ".png"));
            }
            NxClient.LOGGER.info("Kosmetik von {} Freunden geladen", FRIENDS.size());
        } catch (Exception e) {
            NxClient.LOGGER.warn("Kosmetik der Freunde konnte nicht geladen werden: {}", e.toString());
        }
    }

    private static void loadFriend(String name, boolean hasImage) {
        try {
            byte[] json = get(RAW + name + ".json");
            if (json == null) {
                return;
            }
            Look look = Look.read(GSON.fromJson(new String(json, java.nio.charset.StandardCharsets.UTF_8), JsonObject.class));
            if (Look.CUSTOM.equals(look.cape()) && hasImage) {
                byte[] image = get(RAW + name + ".png");
                if (image != null) {
                    Minecraft.getInstance().execute(() -> register(name, image));
                }
            }
            FRIENDS.put(name, look);
        } catch (Exception e) {
            NxClient.LOGGER.warn("Kosmetik von {} ist nicht lesbar: {}", name, e.toString());
        }
    }

    private static byte[] get(String url) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(20)).header("User-Agent", "nx-client").build();
        HttpResponse<byte[]> response = HTTP.send(request, HttpResponse.BodyHandlers.ofByteArray());
        return response.statusCode() == 200 && response.body().length <= MAX_BYTES ? response.body() : null;
    }

    /** Muss auf dem Spiel-Thread laufen. Capes sind doppelt so breit wie hoch. */
    private static void register(String name, byte[] png) {
        try {
            NativeImage image = NativeImage.read(new ByteArrayInputStream(png));
            if (image.getWidth() != image.getHeight() * 2 || image.getWidth() > 2048) {
                image.close();
                NxClient.LOGGER.warn("Cape von {} hat eine falsche Größe", name);
                return;
            }
            Identifier id = NxClient.id("custom_cape/" + name);
            Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "Nx Cape " + name, image));
            CUSTOM_CAPES.put(name, id);
        } catch (IOException e) {
            NxClient.LOGGER.warn("Cape von {} ist kein gültiges Bild", name);
        }
    }
}
