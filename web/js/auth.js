// Handles registration, login, and public landing session checks
document.addEventListener("DOMContentLoaded", async () => {
    const loginForm = document.getElementById("loginForm");
    const registerForm = document.getElementById("registerForm");
    const landingActions = document.getElementById("landingAuthActions");

    if (landingActions) {
        const user = await App.checkSessionOptional();
        if (user) {
            landingActions.innerHTML = `
                <a href="dashboard.html" class="btn btn-primary">Open Dashboard (${App.escapeHtml(user.username)})</a>
            `;
        }
    }

    if (loginForm) {
        const existingUser = await App.checkSessionOptional();
        if (existingUser) {
            window.location.href = App.apiUrl("/dashboard.html");
            return;
        }

        const alertEl = document.getElementById("authAlert");
        loginForm.addEventListener("submit", async (e) => {
            e.preventDefault();
            alertEl.className = "alert";
            const identifier = document.getElementById("loginUsername").value.trim();
            const password = document.getElementById("loginPassword").value;
            const submitBtn = loginForm.querySelector("button[type='submit']");

            if (!identifier || !password) {
                showAuthError(alertEl, "Please enter your username/email and password.");
                return;
            }

            submitBtn.disabled = true;
            submitBtn.textContent = "Signing in...";
            try {
                await App.request("/api/login", {
                    method: "POST",
                    skipAuthRedirect: true,
                    body: JSON.stringify({ username: identifier, password })
                });
                window.location.href = App.apiUrl("/dashboard.html");
            } catch (err) {
                showAuthError(alertEl, err.message);
                submitBtn.disabled = false;
                submitBtn.textContent = "Sign In";
            }
        });
    }

    if (registerForm) {
        const existingUser = await App.checkSessionOptional();
        if (existingUser) {
            window.location.href = App.apiUrl("/dashboard.html");
            return;
        }

        const alertEl = document.getElementById("authAlert");
        registerForm.addEventListener("submit", async (e) => {
            e.preventDefault();
            alertEl.className = "alert";
            const username = document.getElementById("regUsername").value.trim();
            const email = document.getElementById("regEmail").value.trim();
            const password = document.getElementById("regPassword").value;
            const confirm = document.getElementById("regConfirmPassword").value;
            const submitBtn = registerForm.querySelector("button[type='submit']");

            if (!/^[a-zA-Z0-9_]{3,24}$/.test(username)) {
                showAuthError(alertEl, "Username must be 3-24 characters (letters, numbers, underscores).");
                return;
            }
            if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
                showAuthError(alertEl, "Please enter a valid email address.");
                return;
            }
            if (password.length < 6) {
                showAuthError(alertEl, "Password must be at least 6 characters.");
                return;
            }
            if (password !== confirm) {
                showAuthError(alertEl, "Passwords do not match.");
                return;
            }

            submitBtn.disabled = true;
            submitBtn.textContent = "Creating account...";
            try {
                await App.request("/api/register", {
                    method: "POST",
                    skipAuthRedirect: true,
                    body: JSON.stringify({ username, email, password })
                });
                window.location.href = App.apiUrl("/dashboard.html");
            } catch (err) {
                showAuthError(alertEl, err.message);
                submitBtn.disabled = false;
                submitBtn.textContent = "Create Account";
            }
        });
    }

    function showAuthError(el, msg) {
        el.textContent = msg;
        el.className = "alert alert-error show";
    }
});
