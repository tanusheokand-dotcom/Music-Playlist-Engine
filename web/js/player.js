// HTML5 Audio Music Player with queue, previous/next history, shuffle, repeat, seek, and volume
const Player = (() => {
    const STORAGE_KEY = "mpe_player_state_v1";
    const audio = new Audio();
    audio.preload = "metadata";

    const state = {
        queue: [],
        currentIndex: -1,
        currentSong: null,
        isPlaying: false,
        shuffle: false,
        repeat: false,
        volume: 0.85,
        isMuted: false
    };

    function saveState() {
        try {
            sessionStorage.setItem(STORAGE_KEY, JSON.stringify({
                queue: state.queue,
                currentIndex: state.currentIndex,
                currentSong: state.currentSong,
                shuffle: state.shuffle,
                repeat: state.repeat,
                volume: state.volume,
                currentTime: audio.currentTime || 0,
                wasPlaying: state.isPlaying
            }));
        } catch (_) {
            // ignore storage errors
        }
    }

    function restoreState() {
        try {
            const raw = sessionStorage.getItem(STORAGE_KEY);
            if (!raw) return;
            const saved = JSON.parse(raw);
            state.queue = Array.isArray(saved.queue) ? saved.queue : [];
            state.currentIndex = typeof saved.currentIndex === "number" ? saved.currentIndex : -1;
            state.currentSong = saved.currentSong || null;
            state.shuffle = Boolean(saved.shuffle);
            state.repeat = Boolean(saved.repeat);
            state.volume = typeof saved.volume === "number" ? saved.volume : 0.85;
            audio.volume = state.volume;

            if (state.currentSong && state.currentSong.previewUrl) {
                audio.src = state.currentSong.previewUrl;
                audio.addEventListener("loadedmetadata", () => {
                    if (saved.currentTime && saved.currentTime < audio.duration) {
                        audio.currentTime = saved.currentTime;
                    }
                    updateTimeUi();
                }, { once: true });
            }
        } catch (_) {
            // ignore corrupt storage
        }
    }

    function resetSession() {
        audio.pause();
        audio.removeAttribute("src");
        state.queue = [];
        state.currentIndex = -1;
        state.currentSong = null;
        state.isPlaying = false;
        sessionStorage.removeItem(STORAGE_KEY);
        updatePlayerUi();
    }

    function hasValidPreview(song) {
        return Boolean(song && song.previewUrl && String(song.previewUrl).trim().length > 0);
    }

    async function playSong(song, queueList = null, indexInQueue = 0) {
        if (!hasValidPreview(song)) {
            state.isPlaying = false;
            updatePlayerUi();
            App.showToast(`No audio preview is available for "${song ? song.songName : "this track"}".`, "warning");
            return false;
        }

        if (Array.isArray(queueList) && queueList.length > 0) {
            state.queue = queueList.slice();
            state.currentIndex = Math.max(0, Math.min(indexInQueue, state.queue.length - 1));
        } else if (!state.queue.some(s => s.trackId === song.trackId)) {
            state.queue = [song];
            state.currentIndex = 0;
        } else {
            state.currentIndex = state.queue.findIndex(s => s.trackId === song.trackId);
        }

        // Toggle pause/resume if clicking the exact same active track
        if (state.currentSong && state.currentSong.trackId === song.trackId && audio.src === song.previewUrl) {
            togglePlayPause();
            return true;
        }

        return await loadAndPlay(song);
    }

    async function loadAndPlay(song) {
        if (!hasValidPreview(song)) {
            state.isPlaying = false;
            updatePlayerUi();
            App.showToast(`Preview unavailable for "${song ? song.songName : "track"}".`, "warning");
            return false;
        }

        state.currentSong = song;
        audio.src = song.previewUrl;
        audio.volume = state.isMuted ? 0 : state.volume;

        try {
            await audio.play();
            state.isPlaying = true;
            updatePlayerUi();
            saveState();

            // Record play in Java backend (Stack<Song> for recently played)
            App.request("/api/songs/play", {
                method: "POST",
                body: JSON.stringify(song)
            }).then(() => {
                document.dispatchEvent(new CustomEvent("player:played", { detail: song }));
            }).catch(() => {});

            return true;
        } catch (err) {
            state.isPlaying = false;
            updatePlayerUi();
            App.showToast("Unable to play audio preview in browser.", "error");
            return false;
        }
    }

    function togglePlayPause() {
        if (!state.currentSong || !hasValidPreview(state.currentSong)) {
            App.showToast("Select a song with an available preview to start playing.", "warning");
            return;
        }
        if (audio.paused) {
            audio.play().then(() => {
                state.isPlaying = true;
                updatePlayerUi();
                saveState();
            }).catch(() => {
                state.isPlaying = false;
                updatePlayerUi();
                App.showToast("Audio playback could not resume.", "error");
            });
        } else {
            audio.pause();
            state.isPlaying = false;
            updatePlayerUi();
            saveState();
        }
    }

    async function nextTrack() {
        if (!state.queue.length) return;
        if (state.repeat && state.currentSong && hasValidPreview(state.currentSong)) {
            audio.currentTime = 0;
            await loadAndPlay(state.currentSong);
            return;
        }

        const playableIndices = state.queue
            .map((s, idx) => (hasValidPreview(s) ? idx : -1))
            .filter(idx => idx !== -1);

        if (!playableIndices.length) {
            state.isPlaying = false;
            updatePlayerUi();
            App.showToast("No playable previews remaining in queue.", "warning");
            return;
        }

        let nextIdx;
        if (state.shuffle && playableIndices.length > 1) {
            const others = playableIndices.filter(i => i !== state.currentIndex);
            nextIdx = others[Math.floor(Math.random() * others.length)];
        } else {
            const pos = playableIndices.indexOf(state.currentIndex);
            nextIdx = pos === -1 ? playableIndices[0] : playableIndices[(pos + 1) % playableIndices.length];
        }

        state.currentIndex = nextIdx;
        await loadAndPlay(state.queue[nextIdx]);
    }

    async function prevTrack() {
        if (!state.queue.length) return;
        if (audio.currentTime > 3) {
            audio.currentTime = 0;
            return;
        }

        const playableIndices = state.queue
            .map((s, idx) => (hasValidPreview(s) ? idx : -1))
            .filter(idx => idx !== -1);

        if (!playableIndices.length) return;

        const pos = playableIndices.indexOf(state.currentIndex);
        const prevIdx = pos <= 0
            ? playableIndices[playableIndices.length - 1]
            : playableIndices[pos - 1];

        state.currentIndex = prevIdx;
        await loadAndPlay(state.queue[prevIdx]);
    }

    function toggleShuffle() {
        state.shuffle = !state.shuffle;
        updatePlayerUi();
        saveState();
        App.showToast(state.shuffle ? "Shuffle enabled" : "Shuffle off");
    }

    function toggleRepeat() {
        state.repeat = !state.repeat;
        updatePlayerUi();
        saveState();
        App.showToast(state.repeat ? "Repeat track enabled" : "Repeat off");
    }

    function formatTime(sec) {
        if (!isFinite(sec) || sec < 0) return "0:00";
        const mins = Math.floor(sec / 60);
        const secs = Math.floor(sec % 60);
        return `${mins}:${secs < 10 ? "0" : ""}${secs}`;
    }

    function updateTimeUi() {
        const curEl = document.getElementById("playerCurrentTime");
        const durEl = document.getElementById("playerTotalTime");
        const seekEl = document.getElementById("playerSeek");
        const duration = isFinite(audio.duration) ? audio.duration : 0;
        const current = audio.currentTime || 0;

        if (curEl) curEl.textContent = formatTime(current);
        if (durEl) durEl.textContent = formatTime(duration);
        if (seekEl) {
            seekEl.max = duration || 30;
            seekEl.value = current;
        }
    }

    function updatePlayerUi() {
        const artEl = document.getElementById("playerArtwork");
        const titleEl = document.getElementById("playerTitle");
        const artistEl = document.getElementById("playerArtist");
        const playBtn = document.getElementById("playerPlayBtn");
        const shuffleBtn = document.getElementById("playerShuffleBtn");
        const repeatBtn = document.getElementById("playerRepeatBtn");
        const volEl = document.getElementById("playerVolume");

        if (state.currentSong) {
            if (titleEl) titleEl.textContent = state.currentSong.songName;
            if (artistEl) artistEl.textContent = state.currentSong.artistName;
            if (artEl) {
                artEl.innerHTML = state.currentSong.artworkUrl
                    ? `<img src="${App.escapeHtml(state.currentSong.artworkUrl)}" alt="Album art">`
                    : `<svg width="24" height="24" viewBox="0 0 24 24" fill="currentColor"><path d="M12 3v10.55A4 4 0 1 0 14 17V7h4V3h-6z"/></svg>`;
            }
        } else {
            if (titleEl) titleEl.textContent = "Ready to play";
            if (artistEl) artistEl.textContent = "Select any track with a preview";
            if (artEl) {
                artEl.innerHTML = `<svg width="24" height="24" viewBox="0 0 24 24" fill="var(--text-muted)"><path d="M12 3v10.55A4 4 0 1 0 14 17V7h4V3h-6z"/></svg>`;
            }
        }

        if (playBtn) {
            playBtn.innerHTML = state.isPlaying
                ? `<svg width="18" height="18" viewBox="0 0 24 24" fill="currentColor"><path d="M6 5h4v14H6zm8 0h4v14h-4z"/></svg>`
                : `<svg width="18" height="18" viewBox="0 0 24 24" fill="currentColor"><path d="M8 5v14l11-7z"/></svg>`;
            playBtn.title = state.isPlaying ? "Pause" : "Play";
        }

        shuffleBtn?.classList.toggle("active", state.shuffle);
        repeatBtn?.classList.toggle("active", state.repeat);
        if (volEl) volEl.value = Math.round((state.isMuted ? 0 : state.volume) * 100);

        // Highlight currently playing cards/rows
        document.querySelectorAll("[data-track-id]").forEach(el => {
            const tid = Number(el.getAttribute("data-track-id"));
            el.classList.toggle("is-playing", Boolean(state.isPlaying && state.currentSong && state.currentSong.trackId === tid));
        });
    }

    function bindEvents() {
        document.getElementById("playerPlayBtn")?.addEventListener("click", togglePlayPause);
        document.getElementById("playerNextBtn")?.addEventListener("click", nextTrack);
        document.getElementById("playerPrevBtn")?.addEventListener("click", prevTrack);
        document.getElementById("playerShuffleBtn")?.addEventListener("click", toggleShuffle);
        document.getElementById("playerRepeatBtn")?.addEventListener("click", toggleRepeat);

        const seekEl = document.getElementById("playerSeek");
        seekEl?.addEventListener("input", () => {
            if (audio.src) {
                audio.currentTime = Number(seekEl.value);
                updateTimeUi();
            }
        });

        const volEl = document.getElementById("playerVolume");
        volEl?.addEventListener("input", () => {
            state.volume = Number(volEl.value) / 100;
            state.isMuted = state.volume === 0;
            audio.volume = state.volume;
            saveState();
        });

        document.getElementById("playerMuteBtn")?.addEventListener("click", () => {
            state.isMuted = !state.isMuted;
            audio.volume = state.isMuted ? 0 : state.volume;
            updatePlayerUi();
        });

        audio.addEventListener("timeupdate", () => {
            updateTimeUi();
            saveState();
        });

        audio.addEventListener("ended", () => {
            if (state.repeat) {
                audio.currentTime = 0;
                audio.play().catch(() => {});
            } else {
                nextTrack();
            }
        });

        audio.addEventListener("error", () => {
            if (state.currentSong) {
                state.isPlaying = false;
                updatePlayerUi();
                App.showToast(`Audio preview failed to load for "${state.currentSong.songName}".`, "error");
            }
        });
    }

    document.addEventListener("DOMContentLoaded", () => {
        if (document.getElementById("playerBar")) {
            restoreState();
            bindEvents();
            updatePlayerUi();
        }
    });

    return {
        state,
        playSong,
        togglePlayPause,
        nextTrack,
        prevTrack,
        resetSession,
        hasValidPreview,
        updatePlayerUi
    };
})();

window.Player = Player;
