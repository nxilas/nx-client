package de.nxclient;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Liedtext mit Zeiten vom kostenlosen Dienst lrclib.net. Dorthin gehen nur Titel und Künstler vom Lied. */
public final class Lyrics {
    private record Line(long at, String text) {
    }

    public enum State {
        LOADING, READY, MISSING
    }

    private static final Pattern TIME = Pattern.compile("\\[(\\d+):(\\d+(?:\\.\\d+)?)]");
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL).build();

    private static String wanted = "";
    private static State state = State.MISSING;
    private static List<Line> lines = List.of();

    private Lyrics() {
    }

    public static synchronized State state() {
        return state;
    }

    /** Lädt den Text, wenn es ein neues Lied ist. */
    public static synchronized void want(Music.Song song) {
        String key = song.title() + "\n" + song.artist();
        if (key.equals(wanted)) {
            return;
        }
        wanted = key;
        lines = List.of();
        state = State.LOADING;
        CompletableFuture.supplyAsync(() -> find(song)).whenComplete((found, error) -> {
            if (error != null) {
                NxClient.LOGGER.warn("Liedtext konnte nicht geladen werden: {}", error.toString());
            }
            done(key, found == null ? List.of() : found);
        });
    }

    private static synchronized void done(String key, List<Line> found) {
        if (key.equals(wanted)) {
            lines = found;
            state = found.isEmpty() ? State.MISSING : State.READY;
        }
    }

    /** Zeile, die gerade gesungen wird. Leer bei Musik ohne Gesang. */
    public static synchronized String at(long millis) {
        String text = "";
        for (Line line : lines) {
            if (line.at() > millis) {
                break;
            }
            text = line.text();
        }
        return text;
    }

    // ---------- Suchen ----------

    /** Entfernt Zusätze wie (feat. ...), [Official Video] oder - Remastered. */
    static String clean(String title) {
        String out = title.replaceAll("(?i)\\s*[(\\[][^)\\]]*(feat|ft\\.|with |official|video|audio|lyric|remaster|visuali|hd|4k)[^)\\]]*[)\\]]", "")
                .replaceAll("(?i)\\s+-\\s+[^-]*(remaster|single version|radio edit)[^-]*$", "")
                .replaceAll("(?i)\\s+(feat\\.|ft\\.).*$", "").trim();
        return out.isEmpty() ? title : out;
    }

    private static List<Line> find(Music.Song song) {
        String title = clean(song.title());
        String artist = song.artist().replaceAll("(?i)(\\s+-\\s+topic|vevo)$", "").split(",|;")[0].trim();
        List<Line> found = search(title, artist, song.duration());
        int dash = title.indexOf(" - ");
        if (found.isEmpty() && dash > 0) {
            // Bei YouTube steht der Künstler oft vorne im Titel.
            found = search(title.substring(dash + 3).trim(), title.substring(0, dash).trim(), song.duration());
        }
        return found;
    }

    private static List<Line> search(String title, String artist, long duration) {
        String query = "track_name=" + encode(title) + (artist.isEmpty() ? "" : "&artist_name=" + encode(artist));
        JsonElement answer = load("search?" + query);
        if (!(answer instanceof JsonArray array)) {
            return List.of();
        }
        List<JsonObject> hits = new ArrayList<>();
        for (JsonElement element : array) {
            if (element instanceof JsonObject hit && hit.has("syncedLyrics") && !hit.get("syncedLyrics").isJsonNull()
                    && (duration <= 0 || off(hit, duration) < 15)) {
                hits.add(hit);
            }
        }
        // Gleiche Länge heißt gleiche Aufnahme, nur dann passen die Zeiten.
        return hits.stream().min(Comparator.comparingDouble(hit -> duration <= 0 ? 0 : off(hit, duration)))
                .map(hit -> parse(hit.get("syncedLyrics").getAsString())).orElse(List.of());
    }

    private static double off(JsonObject hit, long duration) {
        JsonElement length = hit.get("duration");
        return length == null || length.isJsonNull() ? 14 : Math.abs(length.getAsDouble() - duration / 1000.0);
    }

    private static JsonElement load(String path) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create("https://lrclib.net/api/" + path))
                    .timeout(Duration.ofSeconds(20))
                    .header("User-Agent", "Nx Client (https://github.com/nxilas/nx-client)").build();
            HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
            return response.statusCode() == 200 ? new Gson().fromJson(response.body(), JsonElement.class) : null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String encode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }

    private static List<Line> parse(String text) {
        List<Line> out = new ArrayList<>();
        for (String row : text.split("\\R")) {
            Matcher m = TIME.matcher(row);
            List<Long> times = new ArrayList<>();
            int end = 0;
            while (m.find() && m.start() == end) {
                times.add(Long.parseLong(m.group(1)) * 60_000 + (long) (Double.parseDouble(m.group(2)) * 1000));
                end = m.end();
            }
            String words = row.substring(end).replaceAll("[\\p{Cntrl}§]", "").trim();
            for (long at : times) {
                out.add(new Line(at, words));
            }
        }
        out.sort(Comparator.comparingLong(Line::at));
        return List.copyOf(out);
    }
}
