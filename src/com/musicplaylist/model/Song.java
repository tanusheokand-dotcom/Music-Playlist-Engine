package com.musicplaylist.model;

import java.util.Comparator;
import java.util.Objects;

/**
 * Represents a music track fetched from the iTunes Search API or stored in a user's library/playlist.
 */
public class Song extends MediaItem {
    private long trackId;
    private String songName;
    private String artistName;
    private String albumName;
    private String artworkUrl;
    private String previewUrl;
    private String genreName;
    private String durationFormatted;

    public static final Comparator<Song> BY_TITLE = Comparator.comparing(
            s -> s.getSongName() == null ? "" : s.getSongName().toLowerCase()
    );

    public static final Comparator<Song> BY_ARTIST = Comparator.comparing(
            (Song s) -> s.getArtistName() == null ? "" : s.getArtistName().toLowerCase()
    ).thenComparing(BY_TITLE);

    public static final Comparator<Song> BY_DURATION = Comparator.comparingLong(Song::getDurationMillis)
            .thenComparing(BY_TITLE);

    public Song() {
        super();
    }

    public Song(long trackId, String songName, String artistName, String albumName,
                String artworkUrl, long durationMillis, String previewUrl) {
        super(songName, durationMillis);
        this.trackId = trackId;
        this.songName = songName;
        this.artistName = artistName;
        this.albumName = albumName;
        this.artworkUrl = artworkUrl;
        this.previewUrl = previewUrl;
        this.durationFormatted = super.getDurationFormatted();
    }

    public long getTrackId() {
        return trackId;
    }

    public void setTrackId(long trackId) {
        this.trackId = trackId;
    }

    public String getSongName() {
        return songName;
    }

    public void setSongName(String songName) {
        this.songName = songName;
        super.setTitle(songName);
    }

    @Override
    public void setTitle(String title) {
        super.setTitle(title);
        this.songName = title;
    }

    public String getArtistName() {
        return artistName;
    }

    public void setArtistName(String artistName) {
        this.artistName = artistName;
    }

    public String getAlbumName() {
        return albumName;
    }

    public void setAlbumName(String albumName) {
        this.albumName = albumName;
    }

    public String getArtworkUrl() {
        return artworkUrl;
    }

    public void setArtworkUrl(String artworkUrl) {
        this.artworkUrl = artworkUrl;
    }

    public String getPreviewUrl() {
        return previewUrl;
    }

    public void setPreviewUrl(String previewUrl) {
        this.previewUrl = previewUrl;
    }

    public String getGenreName() {
        return genreName;
    }

    public void setGenreName(String genreName) {
        this.genreName = genreName;
    }

    @Override
    public void setDurationMillis(long durationMillis) {
        super.setDurationMillis(durationMillis);
        this.durationFormatted = super.getDurationFormatted();
    }

    @Override
    public String getDurationFormatted() {
        this.durationFormatted = super.getDurationFormatted();
        return this.durationFormatted;
    }

    public boolean hasPreview() {
        return previewUrl != null && !previewUrl.trim().isEmpty();
    }

    @Override
    public String getMediaType() {
        return "SONG";
    }

    @Override
    public String getSummary() {
        return String.format("%s — %s (%s)",
                songName != null ? songName : "Unknown Track",
                artistName != null ? artistName : "Unknown Artist",
                getDurationFormatted());
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Song)) return false;
        Song song = (Song) o;
        return trackId == song.trackId;
    }

    @Override
    public int hashCode() {
        return Objects.hash(trackId);
    }
}
