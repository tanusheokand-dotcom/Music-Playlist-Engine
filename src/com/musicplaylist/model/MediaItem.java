package com.musicplaylist.model;

/**
 * Abstract base class representing a playable or displayable media entity.
 * Demonstrates abstraction, inheritance, and polymorphism in the domain model.
 */
public abstract class MediaItem {
    private String title;
    private long durationMillis;

    protected MediaItem() {
    }

    protected MediaItem(String title, long durationMillis) {
        this.title = title;
        this.durationMillis = Math.max(0L, durationMillis);
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public long getDurationMillis() {
        return durationMillis;
    }

    public void setDurationMillis(long durationMillis) {
        this.durationMillis = Math.max(0L, durationMillis);
    }

    public String getDurationFormatted() {
        long totalSeconds = durationMillis / 1000;
        long minutes = totalSeconds / 60;
        long seconds = totalSeconds % 60;
        return String.format("%d:%02d", minutes, seconds);
    }

    public abstract String getMediaType();

    public abstract String getSummary();
}
