package com.musicplaylist.servlet;

import com.google.gson.JsonObject;
import com.musicplaylist.exception.MusicException;
import com.musicplaylist.model.User;
import com.musicplaylist.service.UserService;
import com.musicplaylist.util.JsonUtil;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Handles POST /api/login for authentication and GET /api/login for checking current session state.
 */
public class LoginServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private final UserService userService = UserService.getInstance();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        User user = AuthFilter.getAuthenticatedUser(request);
        if (user == null) {
            JsonUtil.sendError(response, HttpServletResponse.SC_UNAUTHORIZED, "Not logged in.");
            return;
        }
        JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK, "Authenticated.", toUserDto(user));
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            JsonObject body = JsonUtil.readJsonObject(request);
            String identifier = JsonUtil.getString(body, "username");
            if (identifier == null || identifier.trim().isEmpty()) {
                identifier = JsonUtil.getString(body, "email");
            }
            String password = JsonUtil.getString(body, "password");

            User user = userService.authenticate(identifier, password);

            HttpSession oldSession = request.getSession(false);
            if (oldSession != null) {
                oldSession.invalidate();
            }
            HttpSession session = request.getSession(true);
            session.setMaxInactiveInterval(60 * 60);
            session.setAttribute(AuthFilter.SESSION_USER_ATTR, user);

            JsonUtil.sendSuccess(response, HttpServletResponse.SC_OK,
                    "Login successful.", toUserDto(user));
        } catch (MusicException e) {
            JsonUtil.sendError(response, e.getStatusCode(), e.getMessage());
        } catch (Exception e) {
            JsonUtil.sendError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to process login.");
        }
    }

    private Map<String, Object> toUserDto(User user) {
        Map<String, Object> dto = new LinkedHashMap<>();
        dto.put("id", user.getId());
        dto.put("username", user.getUsername());
        dto.put("email", user.getEmail());
        return dto;
    }
}
