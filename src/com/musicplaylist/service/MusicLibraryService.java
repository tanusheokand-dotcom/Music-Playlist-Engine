package com.musicplaylist.service;

import com.musicplaylist.exception.MusicException;
import com.musicplaylist.model.MusicPlayer;
import com.musicplaylist.model.Song;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages each user's saved music library (backed by ArrayList) and playback history (MusicPlayer).
 */
public class MusicLibraryService {
    private static final MusicLibraryService INSTANCE = new MusicLibraryService();

    private final Map<String, ArrayList<Song>> librariesByUser = new ConcurrentHashMap<>();
    private final Map<String, MusicPlayer> playersByUser = new ConcurrentHashMap<>();

    private MusicLibraryService() {
    }

    public static MusicLibraryService getInstance() {
        return INSTANCE;
    }

    private String normalizeUser(String username) throws MusicException {
        if (username == null || username.trim().isEmpty()) {
            throw new MusicException("Authenticated user is required.", 401);
        }
        return username.trim().toLowerCase();
    }

    private ArrayList<Song> getOrCreateLibrary(String userKey) {
        return librariesByUser.computeIfAbsent(userKey, k -> new ArrayList<>());
    }

    public MusicPlayer getOrCreatePlayer(String username) throws MusicException {
        String key = normalizeUser(username);
        return playersByUser.computeIfAbsent(key, k -> new MusicPlayer());
    }

    public List<Song> getLibrary(String username, String filterQuery, String sortBy) throws MusicException {
        String key = normalizeUser(username);
        ArrayList<Song> library = getOrCreateLibrary(key);
        List<Song> result;
        synchronized (library) {
            result = new ArrayList<>();
            String query = filterQuery == null ? "" : filterQuery.trim().toLowerCase();
            for (Song song : library) {
                if (query.isEmpty() || matchesQuery(song, query)) {
                    result.add(song);
                }
            }
        }

        if ("title".equalsIgnoreCase(sortBy)) {
            result.sort(Song.BY_TITLE);
        } else if ("artist".equalsIgnoreCase(sortBy)) {
            result.sort(Song.BY_ARTIST);
        } else if ("duration".equalsIgnoreCase(sortBy)) {
            result.sort(Song.BY_DURATION);
        }
        return result;
    }

    public Song addSong(String username, Song song) throws MusicException {
        String key = normalizeUser(username);
        validateSong(song);
        ArrayList<Song> library = getOrCreateLibrary(key);
        synchronized (library) {
            for (Song existing : library) {
                if (existing.getTrackId() == song.getTrackId()) {
                    throw new MusicException("This song is already in your library.", 409);
                }
            }
            library.add(song);
        }
        return song;
    }

    public boolean removeSong(String username, long trackId) throws MusicException {
        String key = normalizeUser(username);
        ArrayList<Song> library = getOrCreateLibrary(key);
        synchronized (library) {
            Iterator<Song> iterator = library.iterator();
            while (iterator.hasNext()) {
                Song song = iterator.next();
                if (song.getTrackId() == trackId) {
                    iterator.remove();
                    return true;
                }
            }
        }
        throw new MusicException("Song not found in your library.", 404);
    }

    public void recordPlay(String username, Song song) throws MusicException {
        validateSong(song);
        if (!song.hasPreview()) {
            throw new MusicException("Audio preview is unavailable for this track.", 400);
        }
        MusicPlayer player = getOrCreatePlayer(username);
        player.playSong(song);
    }

    public List<Song> getRecentlyPlayed(String username) throws MusicException {
        MusicPlayer player = getOrCreatePlayer(username);
        return player.getRecentlyPlayedList();
    }

    private boolean matchesQuery(Song song, String query) {
        String title = song.getSongName() == null ? "" : song.getSongName().toLowerCase();
        String artist = song.getArtistName() == null ? "" : song.getArtistName().toLowerCase();
        String album = song.getAlbumName() == null ? "" : song.getAlbumName().toLowerCase();
        return title.contains(query) || artist.contains(query) || album.contains(query);
    }

    public static void validateSong(Song song) throws MusicException {
        if (song == null || song.getTrackId() <= 0) {
            throw new MusicException("Valid song trackId is required.", 400);
        }
        if (song.getSongName() == null || song.getSongName().trim().isEmpty()) {
            throw new MusicException("Song name is required.", 400);
        }
        if (song.getArtistName() == null || song.getArtistName().trim().isEmpty()) {
            song.setArtistName("Unknown Artist");
        }
        if (song.getAlbumName() == null) {
            song.setAlbumName("Single");
        }
        song.getDurationFormatted();
    }
}
