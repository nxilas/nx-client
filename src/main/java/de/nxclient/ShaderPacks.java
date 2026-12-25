package de.nxclient;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * Richtige Shaderpacks mit Schatten und Wasser. Dafür braucht Minecraft die Mods Iris und Sodium.
 * Alles kommt direkt von Modrinth und wird erst beim Anklicken geladen.
 */
public final class ShaderPacks {
    /** load: 0 = leicht, 1 = mittel, 2 = schwer für die Grafikkarte. */
    public record Pack(String slug, String title, String infoDe, String infoEn, int load) {
        public String info() {
            return Lang.t(this.infoDe, this.infoEn);
        }
    }

    public static final List<Pack> PACKS = List.of(
            new Pack("makeup-ultra-fast-shaders", "MakeUp Ultra Fast", "Schön und schnell", "Pretty and fast", 0),
            new Pack("miniature-shader", "Miniature", "Klein, für schwache PCs", "Tiny, for slow PCs", 0),
            new Pack("complementary-reimagined", "Complementary Reimagined", "Minecraft, nur schöner", "Minecraft, but prettier", 1),
            new Pack("complementary-unbound", "Complementary Unbound", "Weich und echt", "Soft and real", 1),
            new Pack("bsl-shaders", "BSL", "Warm, tolles Wasser", "Warm, great water", 1),
            new Pack("solas-shader", "Solas", "Bunt und verträumt", "Colorful and dreamy", 2),
            new Pack("photon-shader", "Photon", "Sehr echt", "Very realistic", 2));

    private static final String GAME = "1.21.11";
    private static final String API = "https://api.modrinth.com/v2/";
    private static final Path ROOT = FabricLoader.getInstance().getGameDir();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("nxshaderpacks.json");
    /** Projekt -> Dateiname von geladenen Packs. */
    private static final Map<String, String> FILES = new HashMap<>();
    private static boolean loaded;
    private static volatile boolean busy;
    private static volatile String message = "";
    private static volatile boolean restart;

    private ShaderPacks() {
    }

    public static String message() {
        return message;
    }

    public static boolean busy() {
        return busy;
    }

    public static boolean irisLoaded() {
        return FabricLoader.getInstance().isModLoaded("iris");
    }

    private static synchronized Map<String, String> files() {
        if (!loaded) {
            loaded = true;
            try {
                if (Files.exists(FILE)) {
                    for (Map.Entry<String, JsonElement> entry : new Gson().fromJson(Files.readString(FILE), JsonObject.class).entrySet()) {
                        FILES.put(entry.getKey(), entry.getValue().getAsString());
                    }
                }
            } catch (Exception e) {
                NxClient.LOGGER.warn("Liste der Shaderpacks ist kaputt", e);
            }
        }
        return FILES;
    }

    public static boolean installed(Pack pack) {
        String name = files().get(pack.slug());
        return name != null && Files.exists(ROOT.resolve("shaderpacks").resolve(name));
    }

    /** Das Pack, das gerade benutzt wird. Ohne Iris das, was nach dem Neustart an ist. */
    public static boolean isOn(Pack pack) {
        String name = files().get(pack.slug());
        return name != null && name.equals(current);
    }

    private static String current = readCurrent();

    private static Path config() {
        return FabricLoader.getInstance().getConfigDir().resolve("iris.properties");
    }

    private static String readCurrent() {
        Properties values = new Properties();
        if (Files.exists(config())) {
            try (var in = Files.newBufferedReader(config())) {
                values.load(in);
            } catch (IOException | IllegalArgumentException e) {
                return null;
            }
        }
        return Boolean.parseBoolean(values.getProperty("enableShaders", "true")) ? values.getProperty("shaderPack") : null;
    }

    /** Klick im Menü: laden, einschalten oder wieder ausschalten. */
    public static void click(Pack pack) {
        if (busy) {
            return;
        }
        if (isOn(pack)) {
            use(null);
            return;
        }
        if (installed(pack) && (irisLoaded() || restart)) {
            use(files().get(pack.slug()));
            return;
        }
        busy = true;
        message = pack.title() + Lang.t(" wird geladen ...", " is loading ...");
        Thread thread = new Thread(() -> {
            try {
                if (!installed(pack)) {
                    String name = download(version(pack.slug(), false), ROOT.resolve("shaderpacks"), ".zip");
                    files().put(pack.slug(), name);
                    JsonObject json = new JsonObject();
                    files().forEach(json::addProperty);
                    Files.createDirectories(FILE.getParent());
                    Files.writeString(FILE, json.toString());
                }
                if (!irisLoaded() && !restart) {
                    message = Lang.t("Iris und Sodium werden geladen ...", "Loading Iris and Sodium ...");
                    installIris();
                    restart = true;
                }
                Minecraft.getInstance().execute(() -> use(files().get(pack.slug())));
            } catch (Exception e) {
                NxClient.LOGGER.warn("Shaderpack konnte nicht geladen werden", e);
                message = e instanceof Problem ? e.getMessage()
                        : Lang.t("Das hat nicht geklappt. Hast du Internet?", "That did not work. Are you online?");
            } finally {
                busy = false;
            }
        }, "Nx Shaderpacks");
        thread.setDaemon(true);
        thread.start();
    }

    /** Schaltet ein Pack ein, null schaltet alle aus. */
    private static void use(String name) {
        current = name;
        if (!irisLoaded()) {
            try {
                Properties values = new Properties();
                if (Files.exists(config())) {
                    try (var in = Files.newBufferedReader(config())) {
                        values.load(in);
                    }
                }
                values.setProperty("enableShaders", String.valueOf(name != null));
                if (name != null) {
                    values.setProperty("shaderPack", name);
                }
                Files.createDirectories(config().getParent());
                try (var out = Files.newBufferedWriter(config())) {
                    values.store(out, null);
                }
                message = name == null ? "" : Lang.t("Fertig! Starte das Spiel einmal neu.", "Done! Restart the game once.");
            } catch (IOException e) {
                message = Lang.t("Die Auswahl konnte nicht gespeichert werden.", "The choice could not be saved.");
            }
            return;
        }
        try {
            // Iris ist nur manchmal da, darum ohne feste Verbindung.
            Class<?> iris = Class.forName("net.irisshaders.iris.Iris");
            Object config = iris.getMethod("getIrisConfig").invoke(null);
            if (name != null) {
                config.getClass().getMethod("setShaderPackName", String.class).invoke(config, name);
            }
            config.getClass().getMethod("setShadersEnabled", boolean.class).invoke(config, name != null);
            config.getClass().getMethod("save").invoke(config);
            iris.getMethod("reload").invoke(null);
            message = "";
        } catch (ReflectiveOperationException e) {
            NxClient.LOGGER.warn("Iris konnte nicht umgeschaltet werden", e);
            message = Lang.t("Iris hat nicht geantwortet. Starte das Spiel neu.", "Iris did not respond. Restart the game.");
        }
    }

    // ---------- Modrinth ----------

    private static final class Problem extends IOException {
        Problem(String text) {
            super(text);
        }
    }

    private static final HttpClient HTTP = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(15)).build();

    private static <T> T get(String url, HttpResponse.BodyHandler<T> handler) throws IOException, InterruptedException {
        HttpResponse<T> response = HTTP.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(90))
                .header("User-Agent", "nxilas/nx-client").build(), handler);
        if (response.statusCode() != 200) {
            throw new IOException("Antwort " + response.statusCode() + " von " + url);
        }
        return response.body();
    }

    private static JsonArray versions(String slug, boolean fabric) throws IOException, InterruptedException {
        String url = API + "project/" + slug + "/version?game_versions=" + URLEncoder.encode("[\"" + GAME + "\"]", StandardCharsets.UTF_8)
                + (fabric ? "&loaders=" + URLEncoder.encode("[\"fabric\"]", StandardCharsets.UTF_8) : "");
        return new Gson().fromJson(get(url, HttpResponse.BodyHandlers.ofString()), JsonArray.class);
    }

    /** Neueste fertige Version für dieses Minecraft. */
    private static JsonObject version(String slug, boolean fabric) throws IOException, InterruptedException {
        for (JsonElement element : versions(slug, fabric)) {
            if (element.getAsJsonObject().get("version_type").getAsString().equals("release")) {
                return element.getAsJsonObject();
            }
        }
        throw new Problem(slug + Lang.t(" gibt es nicht für ", " is not available for ") + GAME);
    }

    /** Iris passt immer nur zu einer bestimmten Sodium-Version, darum werden beide zusammen ausgesucht. */
    private static void installIris() throws IOException, InterruptedException {
        Path mods = ROOT.resolve("mods");
        String have = FabricLoader.getInstance().getModContainer("sodium")
                .map(mod -> mod.getMetadata().getVersion().getFriendlyString().split("\\+")[0]).orElse(null);
        int tries = 0;
        for (JsonElement element : versions("iris", true)) {
            JsonObject iris = element.getAsJsonObject();
            if (!iris.get("version_type").getAsString().equals("release") || tries++ > 8) {
                continue;
            }
            JsonObject sodium = null;
            for (JsonElement need : iris.getAsJsonArray("dependencies")) {
                JsonObject dependency = need.getAsJsonObject();
                if (dependency.get("dependency_type").getAsString().equals("required") && !dependency.get("version_id").isJsonNull()) {
                    sodium = new Gson().fromJson(get(API + "version/" + dependency.get("version_id").getAsString(),
                            HttpResponse.BodyHandlers.ofString()), JsonObject.class);
                }
            }
            if (sodium == null) {
                continue;
            }
            if (have == null) {
                download(sodium, mods, ".jar");
                download(iris, mods, ".jar");
                return;
            }
            if (sodium.get("version_number").getAsString().contains("-" + have + "-")) {
                download(iris, mods, ".jar");
                return;
            }
        }
        throw new Problem(Lang.t("Dein Sodium passt zu keinem Iris. Lösch Sodium im Launcher und klick noch einmal.",
                "Your Sodium does not fit any Iris. Delete Sodium in the launcher and click again."));
    }

    /** Lädt die Datei, prüft sie und legt sie ab. Gibt den Dateinamen zurück. */
    private static String download(JsonObject version, Path folder, String ending) throws IOException, InterruptedException {
        JsonArray list = version.getAsJsonArray("files");
        JsonObject file = list.get(0).getAsJsonObject();
        for (JsonElement element : list) {
            if (element.getAsJsonObject().get("primary").getAsBoolean()) {
                file = element.getAsJsonObject();
            }
        }
        String name = file.get("filename").getAsString();
        if (!name.endsWith(ending) || name.contains("/") || name.contains("\\") || name.startsWith(".")) {
            throw new IOException("Komischer Dateiname: " + name);
        }
        byte[] data = get(file.get("url").getAsString(), HttpResponse.BodyHandlers.ofByteArray());
        try {
            String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-512").digest(data));
            if (!hash.equalsIgnoreCase(file.getAsJsonObject("hashes").get("sha512").getAsString())) {
                throw new Problem(Lang.t("Der Download ist beschädigt. Klick noch einmal.", "The download is damaged. Click again."));
            }
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
        Files.createDirectories(folder);
        Path part = folder.resolve(name + ".teil");
        Files.write(part, data);
        Files.move(part, folder.resolve(name), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        return name;
    }
}
