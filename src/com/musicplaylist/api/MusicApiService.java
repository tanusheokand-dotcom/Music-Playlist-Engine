package com.musicplaylist.api;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import com.musicplaylist.exception.MusicException;
import com.musicplaylist.model.Song;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Integrates with the official Apple iTunes Search API using Java 11+ HttpClient and Gson.
 */
public class MusicApiService {
    private static final MusicApiService INSTANCE = new MusicApiService();
    private static final String ITUNES_SEARCH_URL = "https://itunes.apple.com/search";
    private static final long CACHE_TTL_MS = 5 * 60 * 1000L;

    private final HttpClient httpClient;
    private final Map<String, CachedResult> cache = new ConcurrentHashMap<>();

    private MusicApiService() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    public static MusicApiService getInstance() {
        return INSTANCE;
    }

    public List<Song> searchSongs(String term, int limit) throws MusicException {
        String cleanTerm = term == null ? "" : term.trim();
        if (cleanTerm.isEmpty()) {
            throw new MusicException("Please enter a song title or artist name to search.", 400);
        }
        int safeLimit = Math.max(1, Math.min(limit, 50));
        String cacheKey = cleanTerm.toLowerCase() + "|" + safeLimit;
        CachedResult cached = cache.get(cacheKey);
        if (cached != null && !cached.isExpired()) {
            return new ArrayList<>(cached.songs);
        }

        String encodedTerm = URLEncoder.encode(cleanTerm, StandardCharsets.UTF_8);
        String url = String.format("%s?term=%s&entity=song&limit=%d", ITUNES_SEARCH_URL, encodedTerm, safeLimit);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(12))
                .header("Accept", "application/json")
                .header("User-Agent", "MusicPlaylistEngine/1.0")
                .GET()
                .build();

        HttpResponse<String> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new MusicException("Music search request was interrupted.", 503, e);
        } catch (IOException e) {
            throw new MusicException("Unable to connect to the iTunes Search API. Check your internet connection.", 502, e);
        }

        if (response.statusCode() != 200) {
            throw new MusicException("iTunes Search API returned HTTP status " + response.statusCode() + ".", 502);
        }

        List<Song> songs = parseItunesResponse(response.body());
        cache.put(cacheKey, new CachedResult(songs));
        return songs;
    }

    public Map<String, Object> getDashboardFeed() throws MusicException {
        Map<String, Object> feed = new LinkedHashMap<>();
        feed.put("featured", searchSongs("the weeknd", 8));
        feed.put("trending", searchSongs("arijit singh", 8));
        feed.put("recommended", searchSongs("dua lipa", 8));
        return feed;
    }

    private List<Song> parseItunesResponse(String jsonBody) throws MusicException {
        if (jsonBody == null || jsonBody.trim().isEmpty()) {
            throw new MusicException("Empty response received from iTunes Search API.", 502);
        }
        try {
            JsonObject root = JsonParser.parseString(jsonBody).getAsJsonObject();
            if (!root.has("results") || !root.get("results").isJsonArray()) {
                return new ArrayList<>();
            }
            JsonArray results = root.getAsJsonArray("results");
            List<Song> songs = new ArrayList<>();
            for (JsonElement element : results) {
                if (!element.isJsonObject()) {
                    continue;
                }
                JsonObject item = element.getAsJsonObject();
                long trackId = getLong(item, "trackId");
                String trackName = getString(item, "trackName");
                if (trackId <= 0 || trackName == null || trackName.isBlank()) {
                    continue;
                }
                String artistName = defaultIfBlank(getString(item, "artistName"), "Unknown Artist");
                String albumName = defaultIfBlank(getString(item, "collectionName"), "Single");
                String artwork = upgradeArtwork(getString(item, "artworkUrl100"));
                long durationMillis = getLong(item, "trackTimeMillis");
                String previewUrl = getString(item, "previewUrl");
                String genreName = defaultIfBlank(getString(item, "primaryGenreName"), "Music");

                Song song = new Song(trackId, trackName, artistName, albumName, artwork, durationMillis, previewUrl);
                song.setGenreName(genreName);
                songs.add(song);
            }
            return songs;
        } catch (JsonSyntaxException | IllegalStateException e) {
            throw new MusicException("Failed to parse iTunes Search API response.", 502, e);
        }
    }

    private String upgradeArtwork(String url) {
        if (url == null || url.isBlank()) {
            return "";
        }
        return url.replace("100x100bb", "600x600bb");
    }

    private String getString(JsonObject obj, String key) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) {
            return null;
        }
        return obj.get(key).getAsString();
    }

    private long getLong(JsonObject obj, String key) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) {
            return 0L;
        }
        try {
            return obj.get(key).getAsLong();
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private String defaultIfBlank(String value, String fallback) {
        return (value == null || value.trim().isEmpty()) ? fallback : value.trim();
    }

    private static final class CachedResult {
        private final List<Song> songs;
        private final long timestamp;

        private CachedResult(List<Song> songs) {
            this.songs = new ArrayList<>(songs);
            this.timestamp = System.currentTimeMillis();
        }

        private boolean isExpired() {
            return (System.currentTimeMillis() - timestamp) > CACHE_TTL_MS;
        }
    }
}
