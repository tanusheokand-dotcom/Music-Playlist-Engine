package com.musicplaylist.servlet;

import com.musicplaylist.model.User;
import com.musicplaylist.util.JsonUtil;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.Set;

/**
 * Protects private HTML pages and REST API routes using HttpSession authentication
 * and disables browser caching on protected resources.
 */
public class AuthFilter implements Filter {
    public static final String SESSION_USER_ATTR = "authenticatedUser";

    private static final Set<String> PROTECTED_PAGES = Set.of(
            "/dashboard.html",
            "/search.html",
            "/library.html",
            "/playlists.html"
    );

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) req;
        HttpServletResponse response = (HttpServletResponse) res;

        String contextPath = request.getContextPath();
        String uri = request.getRequestURI();
        String path = uri.startsWith(contextPath) ? uri.substring(contextPath.length()) : uri;

        boolean isApiProtected = path.startsWith("/api/songs") || path.startsWith("/api/playlists");
        boolean isPageProtected = PROTECTED_PAGES.contains(path);

        if (!isApiProtected && !isPageProtected) {
            chain.doFilter(request, response);
            return;
        }

        HttpSession session = request.getSession(false);
        User user = session != null ? (User) session.getAttribute(SESSION_USER_ATTR) : null;

        if (user == null) {
            if (isApiProtected) {
                JsonUtil.sendError(response, HttpServletResponse.SC_UNAUTHORIZED,
                        "Authentication required. Please log in.");
            } else {
                response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0");
                response.setHeader("Pragma", "no-cache");
                response.sendRedirect(contextPath + "/login.html");
            }
            return;
        }

        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);
        chain.doFilter(request, response);
    }

    public static User getAuthenticatedUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        Object attr = session.getAttribute(SESSION_USER_ATTR);
        return attr instanceof User ? (User) attr : null;
    }
}
