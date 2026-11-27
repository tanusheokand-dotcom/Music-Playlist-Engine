package com.musicplaylist.servlet;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.musicplaylist.api.MusicApiService;
import com.musicplaylist.exception.MusicException;
import com.musicplaylist.model.MusicPlayer;
import com.musicplaylist.model.Song;
import com.musicplaylist.model.User;
import com.musicplaylist.service.MusicLibraryService;
import com.musicplaylist.util.JsonUtil;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Handles /api/songs/* endpoints:
 * - GET /api/songs/search?term=...&limit=...
 * - GET /api/songs/feed
 * - GET /api/songs/library?q=...&sort=...
 * - POST /api/songs/library
 * - DELETE /api/songs/library/{id}
 * - GET /api/songs/recent
 * - POST /api/songs/play
 * - POST /api/songs/player
 */
public class MusicServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    private final MusicApiService apiService = MusicApiService.getInstance();
    private final MusicLibraryService libraryService = MusicLibraryService.getInstance();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        User user = AuthFilter.getAuthenticatedUser(request);
        if (user == null) {
            JsonUtil.sendError(response, HttpServletResponse.SC_UNAUTHORIZED, "Authentication required.");
            return;
        }

        String path = normalizePath(request.getPathInfo());
        try {
            if ("/search".equals(path)) {
                String term = request.getParameter("term");
                int limit = parseIntParam(request.getParameter("limit"), 24);
                List<Song> results = apiService.searchSongs(term, limit);
                JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK, null, results);
            } else if ("/feed".equals(path)) {
                Map<String, Object> feed = apiService.getDashboardFeed();
                JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK, null, feed);
            } else if ("/library".equals(path)) {
                String query = request.getParameter("q");
                String sort = request.getParameter("sort");
                List<Song> library = libraryService.getLibrary(user.getUsername(), query, sort);
                JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK, null, library);
            } else if ("/recent".equals(path)) {
                List<Song> recent = libraryService.getRecentlyPlayed(user.getUsername());
                JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK, null, recent);
            } else {
                JsonUtil.sendError(response, HttpServletResponse.SC_NOT_FOUND, "Unknown music endpoint.");
            }
        } catch (MusicException e) {
            JsonUtil.sendError(response, e.getStatusCode(), e.getMessage());
        } catch (Exception e) {
            JsonUtil.sendError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to process music request.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        User user = AuthFilter.getAuthenticatedUser(request);
        if (user == null) {
            JsonUtil.sendError(response, HttpServletResponse.SC_UNAUTHORIZED, "Authentication required.");
            return;
        }

        String path = normalizePath(request.getPathInfo());
        try {
            if ("/library".equals(path)) {
                Song song = JsonUtil.readRequestBody(request, Song.class);
                Song added = libraryService.addSong(user.getUsername(), song);
                JsonUtil.sendSuccess(response, HttpServletResponse.SC_CREATED,
                        "Song added to your library.", added);
            } else if ("/play".equals(path)) {
                Song song = JsonUtil.readRequestBody(request, Song.class);
                libraryService.recordPlay(user.getUsername(), song);
                MusicPlayer player = libraryService.getOrCreatePlayer(user.getUsername());
                JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK,
                        "Playback recorded.", toPlayerState(player));
            } else if ("/player".equals(path)) {
                handlePlayerAction(request, response, user);
            } else {
                JsonUtil.sendError(response, HttpServletResponse.SC_NOT_FOUND, "Unknown music endpoint.");
            }
        } catch (MusicException e) {
            JsonUtil.sendError(response, e.getStatusCode(), e.getMessage());
        } catch (Exception e) {
            JsonUtil.sendError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to update music state.");
        }
    }

    @Override
    protected void doDelete(HttpServletRequest request, HttpServletResponse response) throws IOException {
        User user = AuthFilter.getAuthenticatedUser(request);
        if (user == null) {
            JsonUtil.sendError(response, HttpServletResponse.SC_UNAUTHORIZED, "Authentication required.");
            return;
        }

        String path = normalizePath(request.getPathInfo());
        try {
            if (path.startsWith("/library/")) {
                String idPart = path.substring("/library/".length());
                long trackId = parseTrackId(idPart);
                libraryService.removeSong(user.getUsername(), trackId);
                JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK,
                        "Song removed from your library.", null);
            } else {
                JsonUtil.sendError(response, HttpServletResponse.SC_NOT_FOUND, "Unknown music endpoint.");
            }
        } catch (MusicException e) {
            JsonUtil.sendError(response, e.getStatusCode(), e.getMessage());
        } catch (Exception e) {
            JsonUtil.sendError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Failed to remove song from library.");
        }
    }

    private void handlePlayerAction(HttpServletRequest request, HttpServletResponse response, User user)
            throws IOException, MusicException {
        JsonObject body = JsonUtil.readJsonObject(request);
        String action = JsonUtil.getString(body, "action");
        if (action == null) {
            throw new MusicException("Player action is required.", 400);
        }
        MusicPlayer player = libraryService.getOrCreatePlayer(user.getUsername());

        switch (action.toLowerCase()) {
            case "playqueue": {
                List<Song> queueSongs = new ArrayList<>();
                if (body.has("songs") && body.get("songs").isJsonArray()) {
                    JsonArray arr = body.getAsJsonArray("songs");
                    for (JsonElement el : arr) {
                        queueSongs.add(JsonUtil.getGson().fromJson(el, Song.class));
                    }
                }
                int startIndex = body.has("startIndex") && !body.get("startIndex").isJsonNull()
                        ? body.get("startIndex").getAsInt() : 0;
                player.playQueue(queueSongs, startIndex);
                break;
            }
            case "next":
                player.next();
                break;
            case "previous":
                player.previous();
                break;
            case "toggleshuffle":
                player.setShuffle(!player.isShuffle());
                break;
            case "togglerepeat":
                player.setRepeat(!player.isRepeat());
                break;
            case "enqueue": {
                Song song = JsonUtil.getGson().fromJson(body.get("song"), Song.class);
                player.enqueue(song);
                break;
            }
            default:
                throw new MusicException("Unsupported player action: " + action, 400);
        }
        JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK, null, toPlayerState(player));
    }

    private Map<String, Object> toPlayerState(MusicPlayer player) {
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("currentSong", player.getCurrentSong());
        state.put("shuffle", player.isShuffle());
        state.put("repeat", player.isRepeat());
        state.put("playing", player.isPlaying());
        state.put("upcoming", player.getUpcomingList());
        state.put("recentlyPlayed", player.getRecentlyPlayedList());
        return state;
    }

    private String normalizePath(String pathInfo) {
        if (pathInfo == null || pathInfo.isEmpty()) {
            return "/";
        }
        return pathInfo.endsWith("/") && pathInfo.length() > 1
                ? pathInfo.substring(0, pathInfo.length() - 1)
                : pathInfo;
    }

    private int parseIntParam(String val, int fallback) {
        if (val == null || val.isBlank()) {
            return fallback;
        }
        try {
            return Integer.parseInt(val.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private long parseTrackId(String idPart) throws MusicException {
        try {
            long id = Long.parseLong(idPart.trim());
            if (id <= 0) {
                throw new MusicException("Invalid track ID.", 400);
            }
            return id;
        } catch (NumberFormatException e) {
            throw new MusicException("Invalid track ID format.", 400);
        }
    }
}
