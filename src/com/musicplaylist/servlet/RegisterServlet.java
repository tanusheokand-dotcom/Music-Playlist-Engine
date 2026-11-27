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
 * Handles POST /api/register for creating new user accounts.
 */
public class RegisterServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private final UserService userService = UserService.getInstance();

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            JsonObject body = JsonUtil.readJsonObject(request);
            String username = JsonUtil.getString(body, "username");
            String email = JsonUtil.getString(body, "email");
            String password = JsonUtil.getString(body, "password");

            User user = userService.register(username, email, password);

            HttpSession oldSession = request.getSession(false);
            if (oldSession != null) {
                oldSession.invalidate();
            }
            HttpSession session = request.getSession(true);
            session.setMaxInactiveInterval(60 * 60);
            session.setAttribute(AuthFilter.SESSION_USER_ATTR, user);

            Map<String, Object> userDto = new LinkedHashMap<>();
            userDto.put("id", user.getId());
            userDto.put("username", user.getUsername());
            userDto.put("email", user.getEmail());

            JsonUtil.sendSuccess(response, HttpServletResponse.SC_CREATED,
                    "Account registered successfully.", userDto);
        } catch (MusicException e) {
            JsonUtil.sendError(response, e.getStatusCode(), e.getMessage());
        } catch (Exception e) {
            JsonUtil.sendError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to complete registration.");
        }
    }
}
