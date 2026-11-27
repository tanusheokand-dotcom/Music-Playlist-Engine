package com.musicplaylist.exception;

/**
 * Custom checked exception for domain, validation, authentication,
 * and external API errors in the Music Playlist Engine.
 */
public class MusicException extends Exception {
    private static final long serialVersionUID = 1L;
    private final int statusCode;

    public MusicException(String message) {
        this(message, 400);
    }

    public MusicException(String message, int statusCode) {
        super(message);
        this.statusCode = statusCode;
    }

    public MusicException(String message, Throwable cause) {
        this(message, 500, cause);
    }

    public MusicException(String message, int statusCode, Throwable cause) {
        super(message, cause);
        this.statusCode = statusCode;
    }

    public int getStatusCode() {
        return statusCode;
    }
}
