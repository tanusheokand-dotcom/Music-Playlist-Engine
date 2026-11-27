// Dashboard, Search Music, and My Library UI logic
const MusicUI = (() => {
    function renderSongCards(container, songs, options = {}) {
        if (!container) return;
        if (!songs || !songs.length) {
            container.innerHTML = `<div class="empty-state">${App.escapeHtml(options.emptyMessage || "No songs found.")}</div>`;
            return;
        }

        container.innerHTML = songs.map((song, index) => {
            const playable = Player.hasValidPreview(song);
            const isPlaying = Player.state.isPlaying && Player.state.currentSong?.trackId === song.trackId;
            return `
                <article class="song-card ${isPlaying ? "is-playing" : ""}" data-track-id="${song.trackId}">
                    <div class="artwork-wrap">
                        <img src="${App.escapeHtml(song.artworkUrl || "")}" alt="${App.escapeHtml(song.songName)}" loading="lazy">
                        <button type="button"
                                class="play-overlay-btn ${playable ? "" : "no-preview"}"
                                data-action="play"
                                data-index="${index}"
                                title="${playable ? "Play 30s Preview" : "Preview Unavailable"}">
                            ${playable
                                ? `<svg width="18" height="18" viewBox="0 0 24 24" fill="currentColor"><path d="M8 5v14l11-7z"/></svg>`
                                : `<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="9"/><line x1="5" y1="5" x2="19" y2="19"/></svg>`}
                        </button>
                    </div>
                    <div class="song-title" title="${App.escapeHtml(song.songName)}">${App.escapeHtml(song.songName)}</div>
                    <div class="song-artist" title="${App.escapeHtml(song.artistName)}">${App.escapeHtml(song.artistName)}</div>
                    <div class="song-album" title="${App.escapeHtml(song.albumName)}">${App.escapeHtml(song.albumName)}</div>
                    <div class="song-meta-row">
                        <span>${playable ? App.escapeHtml(song.durationFormatted || "0:30") : `<span class="badge-muted">No Preview</span>`}</span>
                        <div class="song-actions">
                            ${options.isLibrary ? `
                                <button type="button" class="btn-icon" data-action="remove-library" data-track="${song.trackId}" title="Remove from Library">
                                    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="3 6 5 6 21 6"/><path d="M19 6l-1 14H6L5 6"/></svg>
                                </button>
                            ` : `
                                <button type="button" class="btn-icon" data-action="add-library" data-index="${index}" title="Save to My Library">
                                    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M19 21l-7-5-7 5V5a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2z"/></svg>
                                </button>
                            `}
                            <button type="button" class="btn-icon" data-action="add-playlist" data-index="${index}" title="Add to Playlist">
                                <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/></svg>
                            </button>
                        </div>
                    </div>
                </article>
            `;
        }).join("");

        container.querySelectorAll("[data-action='play']").forEach(btn => {
            btn.addEventListener("click", () => {
                const idx = Number(btn.getAttribute("data-index"));
                Player.playSong(songs[idx], songs, idx);
            });
        });

        container.querySelectorAll("[data-action='add-library']").forEach(btn => {
            btn.addEventListener("click", () => {
                const idx = Number(btn.getAttribute("data-index"));
                App.addSongToLibrary(songs[idx]);
            });
        });

        container.querySelectorAll("[data-action='add-playlist']").forEach(btn => {
            btn.addEventListener("click", () => {
                const idx = Number(btn.getAttribute("data-index"));
                App.openAddToPlaylistModal(songs[idx]);
            });
        });

        if (options.onRemoveLibrary) {
            container.querySelectorAll("[data-action='remove-library']").forEach(btn => {
                btn.addEventListener("click", () => {
                    const trackId = Number(btn.getAttribute("data-track"));
                    options.onRemoveLibrary(trackId);
                });
            });
        }
    }

    async function initDashboard() {
        const user = await App.requireAuth();
        if (!user) return;

        const welcomeEl = document.getElementById("welcomeTitle");
        if (welcomeEl) welcomeEl.textContent = `Welcome back, ${user.username}`;

        renderQuickPlaylists();
        document.addEventListener("playlists:updated", renderQuickPlaylists);

        loadRecentlyPlayed();
        document.addEventListener("player:played", loadRecentlyPlayed);

        try {
            const res = await App.request("/api/songs/feed", { method: "GET" });
            const feed = res.data || {};
            renderSongCards(document.getElementById("featuredGrid"), feed.featured || []);
            renderSongCards(document.getElementById("trendingGrid"), feed.trending || []);
            renderSongCards(document.getElementById("recommendedGrid"), feed.recommended || []);
            renderPopularArtists([].concat(feed.featured || [], feed.trending || [], feed.recommended || []));
        } catch (err) {
            const msg = `<div class="empty-state">Unable to load live music feed: ${App.escapeHtml(err.message)}</div>`;
            ["featuredGrid", "trendingGrid", "recommendedGrid"].forEach(id => {
                const el = document.getElementById(id);
                if (el) el.innerHTML = msg;
            });
        }
    }

    function renderPopularArtists(songs) {
        const container = document.getElementById("popularArtistsGrid");
        if (!container) return;
        const map = new Map();
        for (const song of songs) {
            if (song.artistName && !map.has(song.artistName)) {
                map.set(song.artistName, song.artworkUrl || "");
            }
            if (map.size >= 8) break;
        }
        if (!map.size) {
            container.innerHTML = `<div class="empty-state">Search for any artist to explore tracks.</div>`;
            return;
        }
        container.innerHTML = Array.from(map.entries()).map(([artist, art]) => `
            <a class="artist-card" href="search.html?term=${encodeURIComponent(artist)}">
                <img src="${App.escapeHtml(art)}" alt="${App.escapeHtml(artist)}">
                <span>${App.escapeHtml(artist)}</span>
            </a>
        `).join("");
    }

    function renderQuickPlaylists() {
        const container = document.getElementById("quickPlaylistsGrid");
        if (!container) return;
        const playlists = App.state.playlists || [];
        if (!playlists.length) {
            container.innerHTML = `
                <button type="button" class="quick-playlist-card" id="dashEmptyCreatePl">
                    <div class="playlist-thumb">+</div>
                    <div>
                        <div style="font-weight:700;">Create First Playlist</div>
                        <div style="font-size:0.8rem;color:var(--text-muted);">Organize your favorite tracks</div>
                    </div>
                </button>
            `;
            document.getElementById("dashEmptyCreatePl")?.addEventListener("click", App.openCreatePlaylistModal);
            return;
        }

        container.innerHTML = playlists.slice(0, 6).map(pl => {
            const cover = pl.songs && pl.songs[0] && pl.songs[0].artworkUrl ? pl.songs[0].artworkUrl : "";
            return `
                <a class="quick-playlist-card" href="playlists.html?id=${encodeURIComponent(pl.id)}">
                    <div class="playlist-thumb">
                        ${cover ? `<img src="${App.escapeHtml(cover)}" alt="">` : App.escapeHtml(pl.name.charAt(0).toUpperCase())}
                    </div>
                    <div style="min-width:0;">
                        <div style="font-weight:700;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${App.escapeHtml(pl.name)}</div>
                        <div style="font-size:0.8rem;color:var(--text-muted);">${pl.songs ? pl.songs.length : 0} songs</div>
                    </div>
                </a>
            `;
        }).join("");
    }

    async function loadRecentlyPlayed() {
        const container = document.getElementById("recentlyPlayedGrid");
        if (!container) return;
        try {
            const res = await App.request("/api/songs/recent", { method: "GET" });
            renderSongCards(container, res.data || [], {
                emptyMessage: "No recently played tracks yet. Hit play on any song preview!"
            });
        } catch (_) {
            container.innerHTML = `<div class="empty-state">Unable to load recently played tracks.</div>`;
        }
    }

    async function initSearchPage() {
        const user = await App.requireAuth();
        if (!user) return;

        const form = document.getElementById("searchForm");
        const input = document.getElementById("searchInput");
        const resultsEl = document.getElementById("searchResultsGrid");
        const statusEl = document.getElementById("searchStatus");

        async function runSearch(term) {
            const clean = term.trim();
            if (!clean) {
                App.showToast("Please enter a song title or artist name.", "warning");
                return;
            }
            statusEl.innerHTML = `<div class="spinner"></div>`;
            resultsEl.innerHTML = "";
            try {
                const res = await App.request(`/api/songs/search?term=${encodeURIComponent(clean)}&limit=24`, { method: "GET" });
                const songs = res.data || [];
                statusEl.innerHTML = `<p style="color:var(--text-secondary);margin-bottom:16px;">Showing ${songs.length} results for <strong>${App.escapeHtml(clean)}</strong></p>`;
                renderSongCards(resultsEl, songs, {
                    emptyMessage: `No songs matched "${clean}". Try another song or artist name.`
                });
            } catch (err) {
                statusEl.innerHTML = `<div class="alert alert-error show">${App.escapeHtml(err.message)}</div>`;
            }
        }

        form?.addEventListener("submit", (e) => {
            e.preventDefault();
            runSearch(input.value);
        });

        document.querySelectorAll("[data-search-chip]").forEach(chip => {
            chip.addEventListener("click", () => {
                const term = chip.getAttribute("data-search-chip");
                input.value = term;
                runSearch(term);
            });
        });

        const params = new URLSearchParams(window.location.search);
        const initialTerm = params.get("term");
        if (initialTerm) {
            input.value = initialTerm;
            runSearch(initialTerm);
        }
    }

    async function initLibraryPage() {
        const user = await App.requireAuth();
        if (!user) return;

        const filterInput = document.getElementById("librarySearchInput");
        const sortSelect = document.getElementById("librarySortSelect");
        const listEl = document.getElementById("libraryContainer");
        const countEl = document.getElementById("libraryCount");
        const playAllBtn = document.getElementById("playLibraryBtn");
        let currentSongs = [];

        async function loadLibrary() {
            const q = filterInput ? filterInput.value.trim() : "";
            const sort = sortSelect ? sortSelect.value : "";
            try {
                const res = await App.request(
                    `/api/songs/library?q=${encodeURIComponent(q)}&sort=${encodeURIComponent(sort)}`,
                    { method: "GET" }
                );
                currentSongs = res.data || [];
                if (countEl) countEl.textContent = `${currentSongs.length} saved track${currentSongs.length === 1 ? "" : "s"}`;
                renderSongCards(listEl, currentSongs, {
                    isLibrary: true,
                    emptyMessage: q ? `No saved songs match "${q}".` : "Your library is empty. Search music and save your favorite tracks!",
                    onRemoveLibrary: async (trackId) => {
                        try {
                            await App.request(`/api/songs/library/${trackId}`, { method: "DELETE" });
                            App.showToast("Removed song from library");
                            await loadLibrary();
                        } catch (err) {
                            App.showToast(err.message, "error");
                        }
                    }
                });
            } catch (err) {
                listEl.innerHTML = `<div class="alert alert-error show">${App.escapeHtml(err.message)}</div>`;
            }
        }

        filterInput?.addEventListener("input", loadLibrary);
        sortSelect?.addEventListener("change", loadLibrary);
        playAllBtn?.addEventListener("click", () => {
            if (!currentSongs.length) {
                App.showToast("Add songs to your library first.", "warning");
                return;
            }
            const firstPlayable = currentSongs.findIndex(s => Player.hasValidPreview(s));
            if (firstPlayable === -1) {
                App.showToast("None of the songs in your library have an audio preview.", "warning");
                return;
            }
            Player.playSong(currentSongs[firstPlayable], currentSongs, firstPlayable);
        });

        await loadLibrary();
    }

    document.addEventListener("DOMContentLoaded", () => {
        const page = document.body.getAttribute("data-page");
        if (page === "dashboard") initDashboard();
        if (page === "search") initSearchPage();
        if (page === "library") initLibraryPage();
    });

    return { renderSongCards };
})();

window.MusicUI = MusicUI;
