package com.musicplaylist.service;

import com.musicplaylist.exception.MusicException;
import com.musicplaylist.model.User;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * In-memory user registry and authentication service using PBKDF2WithHmacSHA256 password hashing.
 */
public class UserService {
    private static final UserService INSTANCE = new UserService();

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_]{3,24}$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final int SALT_BYTES = 16;
    private static final int HASH_ITERATIONS = 65536;
    private static final int KEY_LENGTH = 256;

    private final Map<String, User> usersByUsername = new ConcurrentHashMap<>();
    private final Map<String, User> usersByEmail = new ConcurrentHashMap<>();
    private final SecureRandom secureRandom = new SecureRandom();

    private UserService() {
    }

    public static UserService getInstance() {
        return INSTANCE;
    }

    public synchronized User register(String username, String email, String password) throws MusicException {
        String cleanUsername = username == null ? "" : username.trim();
        String cleanEmail = email == null ? "" : email.trim().toLowerCase();
        String rawPassword = password == null ? "" : password;

        validateRegistration(cleanUsername, cleanEmail, rawPassword);

        String usernameKey = cleanUsername.toLowerCase();
        if (usersByUsername.containsKey(usernameKey)) {
            throw new MusicException("Username is already taken.", 409);
        }
        if (usersByEmail.containsKey(cleanEmail)) {
            throw new MusicException("An account with this email already exists.", 409);
        }

        String passwordHash = hashPassword(rawPassword);
        User user = new User(cleanUsername, cleanEmail, passwordHash);
        usersByUsername.put(usernameKey, user);
        usersByEmail.put(cleanEmail, user);
        return user;
    }

    public User authenticate(String identifier, String password) throws MusicException {
        String cleanId = identifier == null ? "" : identifier.trim();
        String rawPassword = password == null ? "" : password;

        if (cleanId.isEmpty() || rawPassword.isEmpty()) {
            throw new MusicException("Username/email and password are required.", 400);
        }

        String key = cleanId.toLowerCase();
        User user = usersByUsername.get(key);
        if (user == null) {
            user = usersByEmail.get(key);
        }
        if (user == null || !verifyPassword(rawPassword, user.getPasswordHash())) {
            throw new MusicException("Invalid username/email or password.", 401);
        }
        return user;
    }

    public User findByUsername(String username) {
        if (username == null) {
            return null;
        }
        return usersByUsername.get(username.trim().toLowerCase());
    }

    private void validateRegistration(String username, String email, String password) throws MusicException {
        if (!USERNAME_PATTERN.matcher(username).matches()) {
            throw new MusicException(
                    "Username must be 3-24 characters and contain only letters, numbers, or underscores.", 400);
        }
        if (!EMAIL_PATTERN.matcher(email).matches()) {
            throw new MusicException("Please enter a valid email address.", 400);
        }
        if (password.length() < 6) {
            throw new MusicException("Password must be at least 6 characters long.", 400);
        }
    }

    private String hashPassword(String password) throws MusicException {
        byte[] salt = new byte[SALT_BYTES];
        secureRandom.nextBytes(salt);
        byte[] hash = pbkdf2(password.toCharArray(), salt);
        return Base64.getEncoder().encodeToString(salt) + ":" + Base64.getEncoder().encodeToString(hash);
    }

    private boolean verifyPassword(String password, String storedHash) throws MusicException {
        if (storedHash == null || !storedHash.contains(":")) {
            return false;
        }
        String[] parts = storedHash.split(":", 2);
        byte[] salt = Base64.getDecoder().decode(parts[0]);
        byte[] expectedHash = Base64.getDecoder().decode(parts[1]);
        byte[] actualHash = pbkdf2(password.toCharArray(), salt);
        return MessageDigest.isEqual(expectedHash, actualHash);
    }

    private byte[] pbkdf2(char[] password, byte[] salt) throws MusicException {
        try {
            PBEKeySpec spec = new PBEKeySpec(password, salt, HASH_ITERATIONS, KEY_LENGTH);
            SecretKeyFactory skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            return skf.generateSecret(spec).getEncoded();
        } catch (NoSuchAlgorithmException | InvalidKeySpecException e) {
            throw new MusicException("Unable to process password hash.", 500, e);
        }
    }
}
