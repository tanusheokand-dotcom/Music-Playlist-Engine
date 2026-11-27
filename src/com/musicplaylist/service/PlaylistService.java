package com.musicplaylist.service;

import com.musicplaylist.exception.MusicException;
import com.musicplaylist.model.Playlist;
import com.musicplaylist.model.Song;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages user-owned playlists with strict per-user isolation.
 */
public class PlaylistService {
    private static final PlaylistService INSTANCE = new PlaylistService();

    private final Map<String, List<Playlist>> playlistsByUser = new ConcurrentHashMap<>();

    private PlaylistService() {
    }

    public static PlaylistService getInstance() {
        return INSTANCE;
    }

    private String normalizeUser(String username) throws MusicException {
        if (username == null || username.trim().isEmpty()) {
            throw new MusicException("Authenticated user is required.", 401);
        }
        return username.trim().toLowerCase();
    }

    private List<Playlist> getUserPlaylistList(String userKey) {
        return playlistsByUser.computeIfAbsent(userKey, k -> new ArrayList<>());
    }

    public List<Playlist> getPlaylists(String username) throws MusicException {
        String key = normalizeUser(username);
        List<Playlist> list = getUserPlaylistList(key);
        synchronized (list) {
            return new ArrayList<>(list);
        }
    }

    public Playlist getPlaylist(String username, String playlistId) throws MusicException {
        String key = normalizeUser(username);
        if (playlistId == null || playlistId.trim().isEmpty()) {
            throw new MusicException("Playlist ID is required.", 400);
        }
        List<Playlist> list = getUserPlaylistList(key);
        synchronized (list) {
            for (Playlist playlist : list) {
                if (playlist.getId().equals(playlistId)) {
                    verifyOwnership(key, playlist);
                    return playlist;
                }
            }
        }
        throw new MusicException("Playlist not found.", 404);
    }

    public Playlist createPlaylist(String username, String name, String description) throws MusicException {
        String key = normalizeUser(username);
        String cleanName = name == null ? "" : name.trim();
        if (cleanName.isEmpty() || cleanName.length() > 60) {
            throw new MusicException("Playlist name must be between 1 and 60 characters.", 400);
        }
        List<Playlist> list = getUserPlaylistList(key);
        Playlist created;
        synchronized (list) {
            for (Playlist existing : list) {
                if (existing.getName().equalsIgnoreCase(cleanName)) {
                    throw new MusicException("You already have a playlist named '" + cleanName + "'.", 409);
                }
            }
            created = new Playlist(cleanName, description == null ? "" : description.trim(), key);
            list.add(created);
        }
        return created;
    }

    public Playlist updatePlaylist(String username, String playlistId, String newName, String newDescription,
                                   List<Long> orderedTrackIds, Integer fromIndex, Integer toIndex)
            throws MusicException {
        String key = normalizeUser(username);
        Playlist playlist = getPlaylist(key, playlistId);
        synchronized (playlist) {
            verifyOwnership(key, playlist);
            if (newName != null) {
                String cleanName = newName.trim();
                if (cleanName.isEmpty() || cleanName.length() > 60) {
                    throw new MusicException("Playlist name must be between 1 and 60 characters.", 400);
                }
                List<Playlist> list = getUserPlaylistList(key);
                synchronized (list) {
                    for (Playlist other : list) {
                        if (!other.getId().equals(playlistId) && other.getName().equalsIgnoreCase(cleanName)) {
                            throw new MusicException("Another playlist already uses that name.", 409);
                        }
                    }
                }
                playlist.setName(cleanName);
            }
            if (newDescription != null) {
                playlist.setDescription(newDescription.trim());
            }
            if (orderedTrackIds != null && !orderedTrackIds.isEmpty()) {
                playlist.reorderByTrackIds(orderedTrackIds);
            } else if (fromIndex != null && toIndex != null) {
                if (!playlist.moveSong(fromIndex, toIndex)) {
                    throw new MusicException("Invalid song positions for reordering.", 400);
                }
            }
        }
        return playlist;
    }

    public void deletePlaylist(String username, String playlistId) throws MusicException {
        String key = normalizeUser(username);
        List<Playlist> list = getUserPlaylistList(key);
        synchronized (list) {
            Iterator<Playlist> iterator = list.iterator();
            while (iterator.hasNext()) {
                Playlist current = iterator.next();
                if (current.getId().equals(playlistId)) {
                    verifyOwnership(key, current);
                    iterator.remove();
                    return;
                }
            }
        }
        throw new MusicException("Playlist not found.", 404);
    }

    public Playlist addSongToPlaylist(String username, String playlistId, Song song) throws MusicException {
        String key = normalizeUser(username);
        MusicLibraryService.validateSong(song);
        Playlist playlist = getPlaylist(key, playlistId);
        synchronized (playlist) {
            verifyOwnership(key, playlist);
            if (!playlist.addSong(song)) {
                throw new MusicException("Song is already in this playlist.", 409);
            }
        }
        return playlist;
    }

    public Playlist removeSongFromPlaylist(String username, String playlistId, long trackId) throws MusicException {
        String key = normalizeUser(username);
        Playlist playlist = getPlaylist(key, playlistId);
        synchronized (playlist) {
            verifyOwnership(key, playlist);
            if (!playlist.removeSongById(trackId)) {
                throw new MusicException("Song not found in playlist.", 404);
            }
        }
        return playlist;
    }

    private void verifyOwnership(String userKey, Playlist playlist) throws MusicException {
        if (!userKey.equalsIgnoreCase(playlist.getOwnerUsername())) {
            throw new MusicException("You do not have permission to access this playlist.", 403);
        }
    }
}
