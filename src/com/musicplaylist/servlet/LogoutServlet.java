package com.musicplaylist.servlet;

import com.musicplaylist.util.JsonUtil;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

/**
 * Handles POST /api/logout by invalidating the current HttpSession.
 */
public class LogoutServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0");
        JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK, "Logged out successfully.", null);
    }
}
