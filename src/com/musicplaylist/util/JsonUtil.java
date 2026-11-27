package com.musicplaylist.util;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import com.musicplaylist.exception.MusicException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Shared JSON serialization/deserialization and HTTP response helpers powered by Gson.
 */
public final class JsonUtil {
    private static final Gson GSON = new GsonBuilder()
            .serializeNulls()
            .create();

    private JsonUtil() {
    }

    public static Gson getGson() {
        return GSON;
    }

    public static String toJson(Object obj) {
        return GSON.toJson(obj);
    }

    public static <T> T fromJson(String json, Class<T> clazz) throws MusicException {
        if (json == null || json.trim().isEmpty()) {
            throw new MusicException("Request body cannot be empty.", 400);
        }
        try {
            T result = GSON.fromJson(json, clazz);
            if (result == null) {
                throw new MusicException("Invalid JSON payload.", 400);
            }
            return result;
        } catch (JsonSyntaxException e) {
            throw new MusicException("Malformed JSON request body.", 400, e);
        }
    }

    public static JsonObject readJsonObject(HttpServletRequest request) throws IOException, MusicException {
        String body = readRequestBody(request);
        if (body.trim().isEmpty()) {
            throw new MusicException("Request body cannot be empty.", 400);
        }
        try {
            JsonElement element = JsonParser.parseString(body);
            if (!element.isJsonObject()) {
                throw new MusicException("Expected a JSON object in request body.", 400);
            }
            return element.getAsJsonObject();
        } catch (JsonSyntaxException e) {
            throw new MusicException("Malformed JSON request body.", 400, e);
        }
    }

    public static <T> T readRequestBody(HttpServletRequest request, Class<T> clazz)
            throws IOException, MusicException {
        return fromJson(readRequestBody(request), clazz);
    }

    public static String readRequestBody(HttpServletRequest request) throws IOException {
        request.setCharacterEncoding(StandardCharsets.UTF_8.name());
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = request.getReader()) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
        }
        return sb.toString();
    }

    public static void sendJson(HttpServletResponse response, int statusCode, Object data) throws IOException {
        response.setStatus(statusCode);
        response.setContentType("application/json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader("Cache-Control", "no-store");
        try (PrintWriter out = response.getWriter()) {
            out.print(GSON.toJson(data));
            out.flush();
        }
    }

    public static void sendSuccess(HttpServletResponse response, int statusCode, String message, Object data)
            throws IOException {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("success", true);
        if (message != null) {
            payload.put("message", message);
        }
        if (data != null) {
            payload.put("data", data);
        }
        sendJson(response, statusCode, payload);
    }

    public static void sendError(HttpServletResponse response, int statusCode, String message) throws IOException {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("success", false);
        payload.put("error", message != null ? message : "An unexpected error occurred.");
        sendJson(response, statusCode, payload);
    }

    public static String getString(JsonObject obj, String key) {
        if (obj == null || !obj.has(key) || obj.get(key).isJsonNull()) {
            return null;
        }
        return obj.get(key).getAsString();
    }
}
