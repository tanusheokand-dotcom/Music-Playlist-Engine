// Shared API client, session verification, sidebar shell, and UI modals
const App = (() => {
    const state = {
        user: null,
        playlists: [],
        libraryIds: new Set(),
        pendingPlaylistSong: null
    };

    function getContextPath() {
        const path = window.location.pathname;
        const knownPages = [
            "/index.html", "/login.html", "/register.html",
            "/dashboard.html", "/search.html", "/library.html", "/playlists.html"
        ];
        for (const page of knownPages) {
            if (path.endsWith(page)) {
                return path.slice(0, -page.length);
            }
        }
        return path.endsWith("/") ? path.slice(0, -1) : "";
    }

    function apiUrl(endpoint) {
        return `${getContextPath()}${endpoint}`;
    }

    async function request(endpoint, options = {}) {
        const config = {
            credentials: "same-origin",
            headers: {
                "Content-Type": "application/json",
                ...(options.headers || {})
            },
            ...options
        };
        const response = await fetch(apiUrl(endpoint), config);
        let payload = null;
        try {
            payload = await response.json();
        } catch (_) {
            payload = null;
        }

        if (response.status === 401 && !options.skipAuthRedirect) {
            window.location.href = apiUrl("/login.html");
            throw new Error("Session expired. Redirecting to login...");
        }

        if (!response.ok || (payload && payload.success === false)) {
            const msg = (payload && (payload.error || payload.message)) || `Request failed (${response.status})`;
            throw new Error(msg);
        }
        return payload;
    }

    async function requireAuth() {
        try {
            const res = await request("/api/login", { method: "GET", skipAuthRedirect: true });
            state.user = res.data;
            renderSidebarUser();
            await refreshQuickPlaylists();
            return state.user;
        } catch (_) {
            window.location.href = apiUrl("/login.html");
            return null;
        }
    }

    async function checkSessionOptional() {
        try {
            const res = await request("/api/login", { method: "GET", skipAuthRedirect: true });
            state.user = res.data;
            return state.user;
        } catch (_) {
            return null;
        }
    }

    function renderSidebarUser() {
        if (!state.user) return;
        const nameEl = document.getElementById("sidebarUsername");
        const avatarEl = document.getElementById("sidebarAvatar");
        if (nameEl) nameEl.textContent = state.user.username;
        if (avatarEl) avatarEl.textContent = state.user.username.charAt(0).toUpperCase();
    }

    async function refreshQuickPlaylists() {
        try {
            const res = await request("/api/playlists", { method: "GET" });
            state.playlists = res.data || [];
            document.dispatchEvent(new CustomEvent("playlists:updated", { detail: state.playlists }));
        } catch (_) {
            // ignore on init
        }
    }

    async function refreshLibraryIds() {
        try {
            const res = await request("/api/songs/library", { method: "GET" });
            state.libraryIds = new Set((res.data || []).map(s => s.trackId));
        } catch (_) {
            // ignore
        }
    }

    function showToast(message, type = "info") {
        let container = document.getElementById("toastContainer");
        if (!container) {
            container = document.createElement("div");
            container.id = "toastContainer";
            container.className = "toast-container";
            document.body.appendChild(container);
        }
        const toast = document.createElement("div");
        toast.className = `toast ${type}`;
        toast.textContent = message;
        container.appendChild(toast);
        setTimeout(() => {
            toast.remove();
        }, 3600);
    }

    function escapeHtml(str) {
        if (str === null || str === undefined) return "";
        return String(str)
            .replace(/&/g, "&amp;")
            .replace(/</g, "&lt;")
            .replace(/>/g, "&gt;")
            .replace(/"/g, "&quot;")
            .replace(/'/g, "&#39;");
    }

    function initSidebar() {
        const sidebar = document.getElementById("appSidebar");
        const overlay = document.getElementById("sidebarOverlay");
        const menuBtn = document.getElementById("mobileMenuBtn");

        const closeSidebar = () => {
            sidebar?.classList.remove("open");
            overlay?.classList.remove("open");
        };

        menuBtn?.addEventListener("click", () => {
            sidebar?.classList.toggle("open");
            overlay?.classList.toggle("open");
        });
        overlay?.addEventListener("click", closeSidebar);

        const logoutBtn = document.getElementById("logoutBtn");
        logoutBtn?.addEventListener("click", async () => {
            try {
                await request("/api/logout", { method: "POST", skipAuthRedirect: true });
            } catch (_) {
                // proceed to clear client state
            }
            if (window.Player) {
                window.Player.resetSession();
            }
            window.location.href = apiUrl("/login.html");
        });

        const createNavBtn = document.getElementById("navCreatePlaylist");
        createNavBtn?.addEventListener("click", () => {
            closeSidebar();
            openCreatePlaylistModal();
        });
    }

    function ensureSharedModals() {
        if (document.getElementById("createPlaylistModal")) return;
        const modalHtml = `
            <div class="modal-backdrop" id="createPlaylistModal">
                <div class="modal-dialog">
                    <div class="modal-header">
                        <h3>Create New Playlist</h3>
                        <button type="button" class="btn-icon" data-close-modal="createPlaylistModal" aria-label="Close">&times;</button>
                    </div>
                    <form id="globalCreatePlaylistForm">
                        <div class="form-group">
                            <label for="newPlaylistName">Playlist Name</label>
                            <input id="newPlaylistName" class="form-control" type="text" maxlength="60" placeholder="Late Night Vibes" required>
                        </div>
                        <div class="form-group">
                            <label for="newPlaylistDesc">Description (optional)</label>
                            <textarea id="newPlaylistDesc" class="form-control" rows="2" placeholder="Chill electronic and ambient tracks"></textarea>
                        </div>
                        <div style="display:flex;justify-content:flex-end;gap:10px;">
                            <button type="button" class="btn btn-secondary" data-close-modal="createPlaylistModal">Cancel</button>
                            <button type="submit" class="btn btn-primary">Create Playlist</button>
                        </div>
                    </form>
                </div>
            </div>

            <div class="modal-backdrop" id="addToPlaylistModal">
                <div class="modal-dialog">
                    <div class="modal-header">
                        <h3>Add Song to Playlist</h3>
                        <button type="button" class="btn-icon" data-close-modal="addToPlaylistModal" aria-label="Close">&times;</button>
                    </div>
                    <p id="modalSongPreview" style="color:var(--text-secondary);font-size:0.9rem;margin-bottom:14px;"></p>
                    <div id="modalPlaylistChoices" style="display:flex;flex-direction:column;gap:8px;margin-bottom:16px;"></div>
                    <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;">
                        <button type="button" class="btn btn-secondary btn-sm" id="modalQuickCreateBtn">+ New Playlist</button>
                        <button type="button" class="btn btn-secondary btn-sm" data-close-modal="addToPlaylistModal">Close</button>
                    </div>
                </div>
            </div>
        `;
        document.body.insertAdjacentHTML("beforeend", modalHtml);

        document.querySelectorAll("[data-close-modal]").forEach(btn => {
            btn.addEventListener("click", () => {
                document.getElementById(btn.getAttribute("data-close-modal"))?.classList.remove("open");
            });
        });

        document.getElementById("globalCreatePlaylistForm")?.addEventListener("submit", async (e) => {
            e.preventDefault();
            const nameInput = document.getElementById("newPlaylistName");
            const descInput = document.getElementById("newPlaylistDesc");
            try {
                const res = await request("/api/playlists", {
                    method: "POST",
                    body: JSON.stringify({ name: nameInput.value, description: descInput.value })
                });
                nameInput.value = "";
                descInput.value = "";
                document.getElementById("createPlaylistModal")?.classList.remove("open");
                showToast(`Created playlist "${res.data.name}"`);
                await refreshQuickPlaylists();
                if (state.pendingPlaylistSong) {
                    const song = state.pendingPlaylistSong;
                    state.pendingPlaylistSong = null;
                    await addSongToPlaylist(res.data.id, song);
                }
            } catch (err) {
                showToast(err.message, "error");
            }
        });

        document.getElementById("modalQuickCreateBtn")?.addEventListener("click", () => {
            document.getElementById("addToPlaylistModal")?.classList.remove("open");
            openCreatePlaylistModal();
        });
    }

    function openCreatePlaylistModal() {
        ensureSharedModals();
        document.getElementById("createPlaylistModal")?.classList.add("open");
        document.getElementById("newPlaylistName")?.focus();
    }

    async function openAddToPlaylistModal(song) {
        ensureSharedModals();
        state.pendingPlaylistSong = song;
        await refreshQuickPlaylists();

        const preview = document.getElementById("modalSongPreview");
        preview.textContent = `${song.songName} — ${song.artistName}`;

        const listEl = document.getElementById("modalPlaylistChoices");
        if (!state.playlists.length) {
            listEl.innerHTML = `<p style="color:var(--text-muted);font-size:0.88rem;">You don't have any playlists yet. Create one below!</p>`;
        } else {
            listEl.innerHTML = state.playlists.map(pl => `
                <button type="button" class="playlist-item-btn" data-pick-playlist="${escapeHtml(pl.id)}">
                    <div class="playlist-thumb">
                        ${pl.songs && pl.songs[0] && pl.songs[0].artworkUrl
                            ? `<img src="${escapeHtml(pl.songs[0].artworkUrl)}" alt="">`
                            : escapeHtml(pl.name.charAt(0).toUpperCase())}
                    </div>
                    <div style="flex:1;min-width:0;">
                        <div style="font-weight:600;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">${escapeHtml(pl.name)}</div>
                        <div style="font-size:0.78rem;color:var(--text-muted);">${pl.songs ? pl.songs.length : 0} songs</div>
                    </div>
                </button>
            `).join("");

            listEl.querySelectorAll("[data-pick-playlist]").forEach(btn => {
                btn.addEventListener("click", async () => {
                    const playlistId = btn.getAttribute("data-pick-playlist");
                    document.getElementById("addToPlaylistModal")?.classList.remove("open");
                    state.pendingPlaylistSong = null;
                    await addSongToPlaylist(playlistId, song);
                });
            });
        }
        document.getElementById("addToPlaylistModal")?.classList.add("open");
    }

    async function addSongToPlaylist(playlistId, song) {
        try {
            const res = await request(`/api/playlists/${encodeURIComponent(playlistId)}/songs`, {
                method: "POST",
                body: JSON.stringify(song)
            });
            showToast(`Added "${song.songName}" to ${res.data.name}`);
            await refreshQuickPlaylists();
        } catch (err) {
            showToast(err.message, "error");
        }
    }

    async function addSongToLibrary(song) {
        try {
            await request("/api/songs/library", {
                method: "POST",
                body: JSON.stringify(song)
            });
            state.libraryIds.add(song.trackId);
            showToast(`Saved "${song.songName}" to My Library`);
            return true;
        } catch (err) {
            showToast(err.message, "error");
            return false;
        }
    }

    document.addEventListener("DOMContentLoaded", () => {
        if (document.getElementById("appSidebar")) {
            initSidebar();
            ensureSharedModals();
        }
    });

    return {
        state,
        apiUrl,
        request,
        requireAuth,
        checkSessionOptional,
        refreshQuickPlaylists,
        refreshLibraryIds,
        showToast,
        escapeHtml,
        openCreatePlaylistModal,
        openAddToPlaylistModal,
        addSongToLibrary
    };
})();

window.App = App;
