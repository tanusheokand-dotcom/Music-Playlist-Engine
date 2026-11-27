package com.musicplaylist.model;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.UUID;

/**
 * Represents a user-owned playlist backed by a LinkedList of Song objects
 * for efficient insertion, removal, and reordering.
 */
public class Playlist extends MediaItem implements Iterable<Song> {
    private String id;
    private String name;
    private String description;
    private String ownerUsername;
    private LinkedList<Song> songs;
    private long createdAt;
    private long updatedAt;

    public Playlist() {
        this.id = UUID.randomUUID().toString();
        this.songs = new LinkedList<>();
        this.createdAt = System.currentTimeMillis();
        this.updatedAt = this.createdAt;
    }

    public Playlist(String name, String description, String ownerUsername) {
        this();
        this.name = name;
        this.description = description != null ? description : "";
        this.ownerUsername = ownerUsername;
        super.setTitle(name);
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
        super.setTitle(name);
        this.updatedAt = System.currentTimeMillis();
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description != null ? description : "";
        this.updatedAt = System.currentTimeMillis();
    }

    public String getOwnerUsername() {
        return ownerUsername;
    }

    public void setOwnerUsername(String ownerUsername) {
        this.ownerUsername = ownerUsername;
    }

    public LinkedList<Song> getSongs() {
        return songs;
    }

    public void setSongs(LinkedList<Song> songs) {
        this.songs = songs != null ? songs : new LinkedList<>();
        recalculateDuration();
        this.updatedAt = System.currentTimeMillis();
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public long getUpdatedAt() {
        return updatedAt;
    }

    public boolean addSong(Song song) {
        if (song == null) {
            return false;
        }
        for (Song existing : songs) {
            if (existing.getTrackId() == song.getTrackId()) {
                return false;
            }
        }
        songs.add(song);
        recalculateDuration();
        this.updatedAt = System.currentTimeMillis();
        return true;
    }

    /**
     * Safely removes a song by trackId using an Iterator.
     */
    public boolean removeSongById(long trackId) {
        Iterator<Song> iterator = songs.iterator();
        while (iterator.hasNext()) {
            Song current = iterator.next();
            if (current.getTrackId() == trackId) {
                iterator.remove();
                recalculateDuration();
                this.updatedAt = System.currentTimeMillis();
                return true;
            }
        }
        return false;
    }

    public boolean moveSong(int fromIndex, int toIndex) {
        if (fromIndex < 0 || fromIndex >= songs.size() || toIndex < 0 || toIndex >= songs.size()) {
            return false;
        }
        if (fromIndex == toIndex) {
            return true;
        }
        Song song = songs.remove(fromIndex);
        songs.add(toIndex, song);
        this.updatedAt = System.currentTimeMillis();
        return true;
    }

    public void reorderByTrackIds(List<Long> orderedTrackIds) {
        if (orderedTrackIds == null || orderedTrackIds.isEmpty()) {
            return;
        }
        LinkedList<Song> reordered = new LinkedList<>();
        List<Song> remaining = new ArrayList<>(songs);
        for (Long id : orderedTrackIds) {
            if (id == null) continue;
            Iterator<Song> it = remaining.iterator();
            while (it.hasNext()) {
                Song candidate = it.next();
                if (candidate.getTrackId() == id) {
                    reordered.add(candidate);
                    it.remove();
                    break;
                }
            }
        }
        reordered.addAll(remaining);
        this.songs = reordered;
        this.updatedAt = System.currentTimeMillis();
    }

    public int getSongCount() {
        return songs.size();
    }

    public String getCoverArtwork() {
        for (Song song : songs) {
            if (song.getArtworkUrl() != null && !song.getArtworkUrl().isBlank()) {
                return song.getArtworkUrl();
            }
        }
        return null;
    }

    public void recalculateDuration() {
        long total = 0L;
        for (Song song : songs) {
            total += song.getDurationMillis();
        }
        super.setDurationMillis(total);
    }

    @Override
    public long getDurationMillis() {
        recalculateDuration();
        return super.getDurationMillis();
    }

    @Override
    public String getMediaType() {
        return "PLAYLIST";
    }

    @Override
    public String getSummary() {
        return String.format("%s (%d songs • %s)", name, songs.size(), getDurationFormatted());
    }

    @Override
    public Iterator<Song> iterator() {
        return songs.iterator();
    }
}
