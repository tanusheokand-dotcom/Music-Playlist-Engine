// Playlist Management page controller (create, rename, delete, add/remove/reorder/play songs)
document.addEventListener("DOMContentLoaded", async () => {
    if (document.body.getAttribute("data-page") !== "playlists") return;

    const user = await App.requireAuth();
    if (!user) return;

    const listContainer = document.getElementById("playlistListContainer");
    const detailContainer = document.getElementById("playlistDetailContainer");
    const newBtn = document.getElementById("newPlaylistBtn");

    let playlists = [];
    let selectedId = new URLSearchParams(window.location.search).get("id");

    newBtn?.addEventListener("click", App.openCreatePlaylistModal);

    document.addEventListener("playlists:updated", (e) => {
        playlists = e.detail || [];
        if (playlists.length && (!selectedId || !playlists.some(p => p.id === selectedId))) {
            selectedId = playlists[0].id;
        }
        renderPlaylistSidebar();
        renderSelectedPlaylist();
    });

    async function loadPlaylists() {
        try {
            const res = await App.request("/api/playlists", { method: "GET" });
            playlists = res.data || [];
            App.state.playlists = playlists;
            if (playlists.length && (!selectedId || !playlists.some(p => p.id === selectedId))) {
                selectedId = playlists[0].id;
            }
            renderPlaylistSidebar();
            renderSelectedPlaylist();
        } catch (err) {
            detailContainer.innerHTML = `<div class="alert alert-error show">${App.escapeHtml(err.message)}</div>`;
        }
    }

    function renderPlaylistSidebar() {
        if (!playlists.length) {
            listContainer.innerHTML = `<p style="color:var(--text-muted);font-size:0.9rem;">No playlists yet. Click "+ Create Playlist" to make one.</p>`;
            return;
        }
        listContainer.innerHTML = playlists.map(pl => {
            const cover = pl.songs && pl.songs[0] && pl.songs[0].artworkUrl ? pl.songs[0].artworkUrl : "";
            return `
                <button type="button" class="playlist-item-btn ${pl.id === selectedId ? "active" : ""}" data-select-pl="${App.escapeHtml(pl.id)}">
                    <div class="playlist-thumb">
                        ${cover ? `<img src="${App.escapeHtml(cover)}" alt="">` : App.escapeHtml(pl.name.charAt(0).toUpperCase())}
                    </div>
                    <div style="min-width:0;flex:1;">
                        <div style="font-weight:700;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${App.escapeHtml(pl.name)}</div>
                        <div style="font-size:0.78rem;color:var(--text-muted);">${pl.songs ? pl.songs.length : 0} songs</div>
                    </div>
                </button>
            `;
        }).join("");

        listContainer.querySelectorAll("[data-select-pl]").forEach(btn => {
            btn.addEventListener("click", () => {
                selectedId = btn.getAttribute("data-select-pl");
                renderPlaylistSidebar();
                renderSelectedPlaylist();
            });
        });
    }

    function renderSelectedPlaylist() {
        const playlist = playlists.find(p => p.id === selectedId);
        if (!playlist) {
            detailContainer.innerHTML = `
                <div class="empty-state">
                    <h3>No Playlist Selected</h3>
                    <p style="margin:8px 0 18px;">Create your first playlist to organize, reorder, and stream your favorite previews.</p>
                    <button type="button" class="btn btn-primary" id="emptyCreatePlBtn">+ Create Playlist</button>
                </div>
            `;
            document.getElementById("emptyCreatePlBtn")?.addEventListener("click", App.openCreatePlaylistModal);
            return;
        }

        const songs = playlist.songs || [];
        const cover = songs[0] && songs[0].artworkUrl ? songs[0].artworkUrl : "";

        detailContainer.innerHTML = `
            <div class="playlist-hero">
                <div class="playlist-cover-lg">
                    ${cover ? `<img src="${App.escapeHtml(cover)}" alt="">` : `<span style="font-size:2.4rem;font-weight:800;">${App.escapeHtml(playlist.name.charAt(0).toUpperCase())}</span>`}
                </div>
                <div style="flex:1;min-width:220px;">
                    <div style="font-size:0.76rem;text-transform:uppercase;letter-spacing:0.08em;color:var(--accent-glow);font-weight:700;">Playlist</div>
                    <h2 style="font-size:1.85rem;font-weight:800;margin:4px 0;">${App.escapeHtml(playlist.name)}</h2>
                    <p style="color:var(--text-secondary);font-size:0.92rem;margin-bottom:14px;">
                        ${App.escapeHtml(playlist.description || "Custom curated playlist")} &bull; ${songs.length} song${songs.length === 1 ? "" : "s"}
                    </p>
                    <div style="display:flex;flex-wrap:wrap;gap:10px;">
                        <button type="button" class="btn btn-primary btn-sm" id="playPlaylistAllBtn">Play Playlist</button>
                        <button type="button" class="btn btn-secondary btn-sm" id="addSongFromLibBtn">+ Add From Library</button>
                        <button type="button" class="btn btn-secondary btn-sm" id="renamePlaylistBtn">Rename</button>
                        <button type="button" class="btn btn-danger btn-sm" id="deletePlaylistBtn">Delete</button>
                    </div>
                </div>
            </div>

            <div id="playlistSongsContainer" class="track-list">
                ${songs.length ? songs.map((song, idx) => renderTrackRow(song, idx, songs.length)).join("") : `
                    <div class="empty-state">
                        This playlist has no songs yet. Add songs from Search, your Library, or click "+ Add From Library" above.
                    </div>
                `}
            </div>
        `;

        bindPlaylistActions(playlist, songs);
    }

    function renderTrackRow(song, idx, total) {
        const playable = Player.hasValidPreview(song);
        const isPlaying = Player.state.isPlaying && Player.state.currentSong?.trackId === song.trackId;
        return `
            <div class="track-row ${isPlaying ? "is-playing" : ""}" data-track-id="${song.trackId}" draggable="true" data-index="${idx}">
                <div class="track-index">${idx + 1}</div>
                <img src="${App.escapeHtml(song.artworkUrl || "")}" alt="">
                <div class="track-main">
                    <div class="title">${App.escapeHtml(song.songName)}</div>
                    <div class="artist">${App.escapeHtml(song.artistName)}</div>
                </div>
                <div class="track-album">${App.escapeHtml(song.albumName)}</div>
                <div class="track-duration">${playable ? App.escapeHtml(song.durationFormatted || "0:30") : `<span class="badge-muted">No Preview</span>`}</div>
                <div class="track-row-actions">
                    <button type="button" class="btn-icon" data-pl-play="${idx}" title="${playable ? "Play" : "Preview Unavailable"}">
                        <svg width="15" height="15" viewBox="0 0 24 24" fill="currentColor"><path d="M8 5v14l11-7z"/></svg>
                    </button>
                    <button type="button" class="btn-icon" data-pl-up="${idx}" ${idx === 0 ? "disabled" : ""} title="Move Up">&uarr;</button>
                    <button type="button" class="btn-icon" data-pl-down="${idx}" ${idx === total - 1 ? "disabled" : ""} title="Move Down">&darr;</button>
                    <button type="button" class="btn-icon" data-pl-remove="${song.trackId}" title="Remove from Playlist">&times;</button>
                </div>
            </div>
        `;
    }

    function bindPlaylistActions(playlist, songs) {
        document.getElementById("playPlaylistAllBtn")?.addEventListener("click", () => {
            if (!songs.length) {
                App.showToast("Add songs to this playlist before playing.", "warning");
                return;
            }
            const firstPlayable = songs.findIndex(s => Player.hasValidPreview(s));
            if (firstPlayable === -1) {
                App.showToast("No songs in this playlist have an audio preview.", "warning");
                return;
            }
            Player.playSong(songs[firstPlayable], songs, firstPlayable);
        });

        document.getElementById("renamePlaylistBtn")?.addEventListener("click", () => openRenameModal(playlist));

        document.getElementById("deletePlaylistBtn")?.addEventListener("click", async () => {
            if (!confirm(`Delete playlist "${playlist.name}"?`)) return;
            try {
                await App.request(`/api/playlists/${encodeURIComponent(playlist.id)}`, { method: "DELETE" });
                App.showToast(`Deleted "${playlist.name}"`);
                selectedId = null;
                await loadPlaylists();
            } catch (err) {
                App.showToast(err.message, "error");
            }
        });

        document.getElementById("addSongFromLibBtn")?.addEventListener("click", () => openLibraryPickerModal(playlist));

        detailContainer.querySelectorAll("[data-pl-play]").forEach(btn => {
            btn.addEventListener("click", () => {
                const idx = Number(btn.getAttribute("data-pl-play"));
                Player.playSong(songs[idx], songs, idx);
            });
        });

        detailContainer.querySelectorAll("[data-pl-up]").forEach(btn => {
            btn.addEventListener("click", () => {
                const idx = Number(btn.getAttribute("data-pl-up"));
                if (idx > 0) moveSong(playlist.id, idx, idx - 1);
            });
        });

        detailContainer.querySelectorAll("[data-pl-down]").forEach(btn => {
            btn.addEventListener("click", () => {
                const idx = Number(btn.getAttribute("data-pl-down"));
                if (idx < songs.length - 1) moveSong(playlist.id, idx, idx + 1);
            });
        });

        detailContainer.querySelectorAll("[data-pl-remove]").forEach(btn => {
            btn.addEventListener("click", async () => {
                const songId = btn.getAttribute("data-pl-remove");
                try {
                    const res = await App.request(`/api/playlists/${encodeURIComponent(playlist.id)}/songs/${songId}`, {
                        method: "DELETE"
                    });
                    updateLocalPlaylist(res.data);
                    App.showToast("Removed song from playlist");
                } catch (err) {
                    App.showToast(err.message, "error");
                }
            });
        });

        // Drag and drop reordering
        let dragFromIdx = null;
        detailContainer.querySelectorAll(".track-row[draggable='true']").forEach(row => {
            row.addEventListener("dragstart", () => {
                dragFromIdx = Number(row.getAttribute("data-index"));
                row.style.opacity = "0.5";
            });
            row.addEventListener("dragend", () => {
                row.style.opacity = "1";
            });
            row.addEventListener("dragover", (e) => {
                e.preventDefault();
            });
            row.addEventListener("drop", (e) => {
                e.preventDefault();
                const toIdx = Number(row.getAttribute("data-index"));
                if (dragFromIdx !== null && dragFromIdx !== toIdx) {
                    moveSong(playlist.id, dragFromIdx, toIdx);
                }
                dragFromIdx = null;
            });
        });
    }

    async function moveSong(playlistId, fromIndex, toIndex) {
        try {
            const res = await App.request(`/api/playlists/${encodeURIComponent(playlistId)}`, {
                method: "PUT",
                body: JSON.stringify({ fromIndex, toIndex })
            });
            updateLocalPlaylist(res.data);
        } catch (err) {
            App.showToast(err.message, "error");
        }
    }

    function updateLocalPlaylist(updated) {
        const idx = playlists.findIndex(p => p.id === updated.id);
        if (idx !== -1) playlists[idx] = updated;
        App.state.playlists = playlists;
        renderPlaylistSidebar();
        renderSelectedPlaylist();
    }

    function openRenameModal(playlist) {
        let modal = document.getElementById("renamePlaylistModal");
        if (!modal) {
            document.body.insertAdjacentHTML("beforeend", `
                <div class="modal-backdrop" id="renamePlaylistModal">
                    <div class="modal-dialog">
                        <div class="modal-header">
                            <h3>Edit Playlist</h3>
                            <button type="button" class="btn-icon" id="closeRenameModalBtn">&times;</button>
                        </div>
                        <form id="renamePlaylistForm">
                            <div class="form-group">
                                <label for="renamePlaylistName">Playlist Name</label>
                                <input id="renamePlaylistName" class="form-control" type="text" maxlength="60" required>
                            </div>
                            <div class="form-group">
                                <label for="renamePlaylistDesc">Description</label>
                                <textarea id="renamePlaylistDesc" class="form-control" rows="2"></textarea>
                            </div>
                            <div style="display:flex;justify-content:flex-end;gap:10px;">
                                <button type="button" class="btn btn-secondary" id="cancelRenameModalBtn">Cancel</button>
                                <button type="submit" class="btn btn-primary">Save Changes</button>
                            </div>
                        </form>
                    </div>
                </div>
            `);
            modal = document.getElementById("renamePlaylistModal");
            const close = () => modal.classList.remove("open");
            document.getElementById("closeRenameModalBtn").addEventListener("click", close);
            document.getElementById("cancelRenameModalBtn").addEventListener("click", close);
        }

        document.getElementById("renamePlaylistName").value = playlist.name;
        document.getElementById("renamePlaylistDesc").value = playlist.description || "";
        const form = document.getElementById("renamePlaylistForm");
        form.onsubmit = async (e) => {
            e.preventDefault();
            try {
                const res = await App.request(`/api/playlists/${encodeURIComponent(playlist.id)}`, {
                    method: "PUT",
                    body: JSON.stringify({
                        name: document.getElementById("renamePlaylistName").value,
                        description: document.getElementById("renamePlaylistDesc").value
                    })
                });
                modal.classList.remove("open");
                updateLocalPlaylist(res.data);
                App.showToast("Playlist updated");
            } catch (err) {
                App.showToast(err.message, "error");
            }
        };
        modal.classList.add("open");
    }

    async function openLibraryPickerModal(playlist) {
        let modal = document.getElementById("pickLibModal");
        if (!modal) {
            document.body.insertAdjacentHTML("beforeend", `
                <div class="modal-backdrop" id="pickLibModal">
                    <div class="modal-dialog">
                        <div class="modal-header">
                            <h3>Add Songs From My Library</h3>
                            <button type="button" class="btn-icon" id="closePickLibBtn">&times;</button>
                        </div>
                        <div id="pickLibList" style="display:flex;flex-direction:column;gap:8px;"></div>
                    </div>
                </div>
            `);
            modal = document.getElementById("pickLibModal");
            document.getElementById("closePickLibBtn").addEventListener("click", () => modal.classList.remove("open"));
        }

        const listEl = document.getElementById("pickLibList");
        listEl.innerHTML = `<div class="spinner"></div>`;
        modal.classList.add("open");

        try {
            const res = await App.request("/api/songs/library", { method: "GET" });
            const libSongs = res.data || [];
            if (!libSongs.length) {
                listEl.innerHTML = `<p style="color:var(--text-secondary);">Your library is empty. <a href="search.html" style="color:var(--accent-glow);">Search music</a> to add songs first.</p>`;
                return;
            }
            listEl.innerHTML = libSongs.map((s, idx) => `
                <div style="display:flex;align-items:center;gap:12px;padding:8px;border-radius:10px;background:rgba(255,255,255,0.03);">
                    <img src="${App.escapeHtml(s.artworkUrl || "")}" style="width:40px;height:40px;border-radius:6px;object-fit:cover;" alt="">
                    <div style="flex:1;min-width:0;">
                        <div style="font-weight:600;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${App.escapeHtml(s.songName)}</div>
                        <div style="font-size:0.78rem;color:var(--text-secondary);">${App.escapeHtml(s.artistName)}</div>
                    </div>
                    <button type="button" class="btn btn-primary btn-sm" data-add-lib-idx="${idx}">Add</button>
                </div>
            `).join("");

            listEl.querySelectorAll("[data-add-lib-idx]").forEach(btn => {
                btn.addEventListener("click", async () => {
                    const song = libSongs[Number(btn.getAttribute("data-add-lib-idx"))];
                    try {
                        const addRes = await App.request(`/api/playlists/${encodeURIComponent(playlist.id)}/songs`, {
                            method: "POST",
                            body: JSON.stringify(song)
                        });
                        updateLocalPlaylist(addRes.data);
                        App.showToast(`Added "${song.songName}"`);
                    } catch (err) {
                        App.showToast(err.message, "error");
                    }
                });
            });
        } catch (err) {
            listEl.innerHTML = `<div class="alert alert-error show">${App.escapeHtml(err.message)}</div>`;
        }
    }

    await loadPlaylists();
});
