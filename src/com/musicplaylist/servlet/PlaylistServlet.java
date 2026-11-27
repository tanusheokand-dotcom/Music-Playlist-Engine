package com.musicplaylist.servlet;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.musicplaylist.exception.MusicException;
import com.musicplaylist.model.Playlist;
import com.musicplaylist.model.Song;
import com.musicplaylist.model.User;
import com.musicplaylist.service.PlaylistService;
import com.musicplaylist.util.JsonUtil;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Handles /api/playlists and /api/playlists/* endpoints:
 * - GET /api/playlists
 * - GET /api/playlists/{id}
 * - POST /api/playlists
 * - PUT /api/playlists/{id}
 * - DELETE /api/playlists/{id}
 * - POST /api/playlists/{id}/songs
 * - DELETE /api/playlists/{id}/songs/{songId}
 */
public class PlaylistServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private final PlaylistService playlistService = PlaylistService.getInstance();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        User user = AuthFilter.getAuthenticatedUser(request);
        if (user == null) {
            JsonUtil.sendError(response, HttpServletResponse.SC_UNAUTHORIZED, "Authentication required.");
            return;
        }

        String[] segments = splitPath(request.getPathInfo());
        try {
            if (segments.length == 0) {
                List<Playlist> playlists = playlistService.getPlaylists(user.getUsername());
                JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK, null, playlists);
            } else if (segments.length == 1) {
                Playlist playlist = playlistService.getPlaylist(user.getUsername(), segments[0]);
                JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK, null, playlist);
            } else {
                JsonUtil.sendError(response, HttpServletResponse.SC_NOT_FOUND, "Playlist endpoint not found.");
            }
        } catch (MusicException e) {
            JsonUtil.sendError(response, e.getStatusCode(), e.getMessage());
        } catch (Exception e) {
            JsonUtil.sendError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to fetch playlists.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        User user = AuthFilter.getAuthenticatedUser(request);
        if (user == null) {
            JsonUtil.sendError(response, HttpServletResponse.SC_UNAUTHORIZED, "Authentication required.");
            return;
        }

        String[] segments = splitPath(request.getPathInfo());
        try {
            if (segments.length == 0) {
                JsonObject body = JsonUtil.readJsonObject(request);
                String name = JsonUtil.getString(body, "name");
                String description = JsonUtil.getString(body, "description");
                Playlist created = playlistService.createPlaylist(user.getUsername(), name, description);
                JsonUtil.sendSuccess(response, HttpServletResponse.SC_CREATED,
                        "Playlist created.", created);
            } else if (segments.length == 2 && "songs".equals(segments[1])) {
                Song song = JsonUtil.readRequestBody(request, Song.class);
                Playlist updated = playlistService.addSongToPlaylist(user.getUsername(), segments[0], song);
                JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK,
                        "Song added to playlist.", updated);
            } else {
                JsonUtil.sendError(response, HttpServletResponse.SC_NOT_FOUND, "Playlist endpoint not found.");
            }
        } catch (MusicException e) {
            JsonUtil.sendError(response, e.getStatusCode(), e.getMessage());
        } catch (Exception e) {
            JsonUtil.sendError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to process playlist creation/update.");
        }
    }

    @Override
    protected void doPut(HttpServletRequest request, HttpServletResponse response) throws IOException {
        User user = AuthFilter.getAuthenticatedUser(request);
        if (user == null) {
            JsonUtil.sendError(response, HttpServletResponse.SC_UNAUTHORIZED, "Authentication required.");
            return;
        }

        String[] segments = splitPath(request.getPathInfo());
        if (segments.length != 1) {
            JsonUtil.sendError(response, HttpServletResponse.SC_BAD_REQUEST, "Playlist ID is required.");
            return;
        }

        try {
            JsonObject body = JsonUtil.readJsonObject(request);
            String name = JsonUtil.getString(body, "name");
            String description = JsonUtil.getString(body, "description");

            List<Long> orderedIds = null;
            if (body.has("orderedTrackIds") && body.get("orderedTrackIds").isJsonArray()) {
                orderedIds = new ArrayList<>();
                JsonArray arr = body.getAsJsonArray("orderedTrackIds");
                for (JsonElement el : arr) {
                    if (!el.isJsonNull()) {
                        orderedIds.add(el.getAsLong());
                    }
                }
            }

            Integer fromIndex = body.has("fromIndex") && !body.get("fromIndex").isJsonNull()
                    ? body.get("fromIndex").getAsInt() : null;
            Integer toIndex = body.has("toIndex") && !body.get("toIndex").isJsonNull()
                    ? body.get("toIndex").getAsInt() : null;

            Playlist updated = playlistService.updatePlaylist(
                    user.getUsername(), segments[0], name, description, orderedIds, fromIndex, toIndex);
            JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK, "Playlist updated.", updated);
        } catch (MusicException e) {
            JsonUtil.sendError(response, e.getStatusCode(), e.getMessage());
        } catch (Exception e) {
            JsonUtil.sendError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to update playlist.");
        }
    }

    @Override
    protected void doDelete(HttpServletRequest request, HttpServletResponse response) throws IOException {
        User user = AuthFilter.getAuthenticatedUser(request);
        if (user == null) {
            JsonUtil.sendError(response, HttpServletResponse.SC_UNAUTHORIZED, "Authentication required.");
            return;
        }

        String[] segments = splitPath(request.getPathInfo());
        try {
            if (segments.length == 1) {
                playlistService.deletePlaylist(user.getUsername(), segments[0]);
                JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK, "Playlist deleted.", null);
            } else if (segments.length == 3 && "songs".equals(segments[1])) {
                long songId;
                try {
                    songId = Long.parseLong(segments[2]);
                } catch (NumberFormatException e) {
                    throw new MusicException("Invalid song ID.", 400);
                }
                Playlist updated = playlistService.removeSongFromPlaylist(user.getUsername(), segments[0], songId);
                JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK,
                        "Song removed from playlist.", updated);
            } else {
                JsonUtil.sendError(response, HttpServletResponse.SC_NOT_FOUND, "Playlist endpoint not found.");
            }
        } catch (MusicException e) {
            JsonUtil.sendError(response, e.getStatusCode(), e.getMessage());
        } catch (Exception e) {
            JsonUtil.sendError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to delete playlist or song.");
        }
    }

    private String[] splitPath(String pathInfo) {
        if (pathInfo == null || pathInfo.trim().isEmpty() || "/".equals(pathInfo.trim())) {
            return new String[0];
        }
        String trimmed = pathInfo.startsWith("/") ? pathInfo.substring(1) : pathInfo;
        if (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed.isEmpty() ? new String[0] : trimmed.split("/");
    }
}
