package com.musicplaylist.model;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedList;
import java.util.List;
import java.util.Queue;
import java.util.Stack;

/**
 * Manages per-user playback queues, navigation history, and recently played tracks
 * using Queue, Deque, and Stack from the Java Collections Framework.
 */
public class MusicPlayer {
    private static final int MAX_RECENT_SIZE = 30;

    private Song currentSong;
    private final Queue<Song> upcomingQueue;
    private final Deque<Song> previousStack;
    private final Stack<Song> recentlyPlayed;
    private boolean shuffle;
    private boolean repeat;
    private boolean playing;

    public MusicPlayer() {
        this.upcomingQueue = new LinkedList<>();
        this.previousStack = new ArrayDeque<>();
        this.recentlyPlayed = new Stack<>();
        this.shuffle = false;
        this.repeat = false;
        this.playing = false;
    }

    public synchronized void playSong(Song song) {
        if (song == null || !song.hasPreview()) {
            return;
        }
        if (currentSong != null && currentSong.getTrackId() != song.getTrackId()) {
            previousStack.push(currentSong);
        }
        this.currentSong = song;
        this.playing = true;
        pushRecentlyPlayed(song);
    }

    public synchronized void playQueue(List<Song> songs, int startIndex) {
        if (songs == null || songs.isEmpty()) {
            return;
        }
        upcomingQueue.clear();
        int safeStart = Math.max(0, Math.min(startIndex, songs.size() - 1));
        Song starter = songs.get(safeStart);
        for (int i = safeStart + 1; i < songs.size(); i++) {
            Song candidate = songs.get(i);
            if (candidate != null && candidate.hasPreview()) {
                upcomingQueue.offer(candidate);
            }
        }
        if (starter != null && starter.hasPreview()) {
            playSong(starter);
        } else if (!upcomingQueue.isEmpty()) {
            playSong(upcomingQueue.poll());
        }
    }

    public synchronized void enqueue(Song song) {
        if (song != null && song.hasPreview()) {
            upcomingQueue.offer(song);
        }
    }

    public synchronized Song next() {
        if (repeat && currentSong != null) {
            playing = true;
            return currentSong;
        }
        if (upcomingQueue.isEmpty()) {
            playing = false;
            return null;
        }
        Song nextSong;
        if (shuffle && upcomingQueue.size() > 1) {
            List<Song> list = new ArrayList<>(upcomingQueue);
            Collections.shuffle(list);
            nextSong = list.remove(0);
            upcomingQueue.clear();
            upcomingQueue.addAll(list);
        } else {
            nextSong = upcomingQueue.poll();
        }
        if (currentSong != null) {
            previousStack.push(currentSong);
        }
        currentSong = nextSong;
        playing = true;
        pushRecentlyPlayed(currentSong);
        return currentSong;
    }

    public synchronized Song previous() {
        if (previousStack.isEmpty()) {
            return currentSong;
        }
        if (currentSong != null) {
            List<Song> rest = new ArrayList<>(upcomingQueue);
            upcomingQueue.clear();
            upcomingQueue.offer(currentSong);
            upcomingQueue.addAll(rest);
        }
        currentSong = previousStack.pop();
        playing = true;
        pushRecentlyPlayed(currentSong);
        return currentSong;
    }

    private void pushRecentlyPlayed(Song song) {
        if (song == null) {
            return;
        }
        recentlyPlayed.removeIf(s -> s.getTrackId() == song.getTrackId());
        recentlyPlayed.push(song);
        while (recentlyPlayed.size() > MAX_RECENT_SIZE) {
            recentlyPlayed.remove(0);
        }
    }

    public synchronized List<Song> getRecentlyPlayedList() {
        List<Song> result = new ArrayList<>();
        for (int i = recentlyPlayed.size() - 1; i >= 0; i--) {
            result.add(recentlyPlayed.get(i));
        }
        return result;
    }

    public synchronized List<Song> getUpcomingList() {
        return new ArrayList<>(upcomingQueue);
    }

    public synchronized Song getCurrentSong() {
        return currentSong;
    }

    public synchronized boolean isShuffle() {
        return shuffle;
    }

    public synchronized void setShuffle(boolean shuffle) {
        this.shuffle = shuffle;
    }

    public synchronized boolean isRepeat() {
        return repeat;
    }

    public synchronized void setRepeat(boolean repeat) {
        this.repeat = repeat;
    }

    public synchronized boolean isPlaying() {
        return playing;
    }

    public synchronized void setPlaying(boolean playing) {
        this.playing = playing;
    }
}
