package com.example.demo.restaurant;

import com.example.demo.restaurant.model.AuthRequest;
import com.example.demo.restaurant.model.AuthResponse;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.security.spec.KeySpec;
import java.util.Base64;
import java.util.Set;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final int ITERATIONS = 120_000;
    private static final int KEY_LENGTH = 256;
    private static final Set<String> ALLOWED_ROLES = Set.of("WAITER", "MANAGER");

    private final JdbcTemplate jdbcTemplate;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public AuthResponse register(AuthRequest request) {
        String username = requireText(request.username(), "\u8d26\u53f7\u4e0d\u80fd\u4e3a\u7a7a");
        String password = requireText(request.password(), "\u5bc6\u7801\u4e0d\u80fd\u4e3a\u7a7a");
        String role = normalizeRole(request.role());
        String displayName = request.displayName() == null || request.displayName().trim().isEmpty()
                ? username
                : request.displayName().trim();
        if (password.length() < 6) {
            throw new IllegalArgumentException("\u5bc6\u7801\u81f3\u5c11 6 \u4f4d");
        }
        try {
            jdbcTemplate.update(
                    "INSERT INTO app_user (username, password_hash, display_name, role) VALUES (?, ?, ?, ?)",
                    username,
                    hashPassword(password),
                    displayName,
                    role
            );
        } catch (DuplicateKeyException ex) {
            throw new IllegalArgumentException("\u8d26\u53f7\u5df2\u5b58\u5728");
        }
        return findUser(username, "\u6ce8\u518c\u6210\u529f");
    }

    public AuthResponse login(AuthRequest request) {
        String username = requireText(request.username(), "\u8d26\u53f7\u4e0d\u80fd\u4e3a\u7a7a");
        String password = requireText(request.password(), "\u5bc6\u7801\u4e0d\u80fd\u4e3a\u7a7a");
        String expectedRole = request.role() == null || request.role().trim().isEmpty()
                ? null
                : normalizeRole(request.role());
        return jdbcTemplate.query(
                "SELECT id, username, display_name, password_hash, role FROM app_user WHERE username = ?",
                rs -> {
                    if (!rs.next() || !verifyPassword(password, rs.getString("password_hash"))) {
                        throw new IllegalArgumentException("\u8d26\u53f7\u6216\u5bc6\u7801\u9519\u8bef");
                    }
                    String role = rs.getString("role");
                    if (expectedRole != null && !expectedRole.equals(role)) {
                        throw new IllegalArgumentException(roleLabel(role) + "\u8d26\u53f7\u8bf7\u4f7f\u7528\u5bf9\u5e94\u5de5\u4f5c\u7aef\u767b\u5f55");
                    }
                    return new AuthResponse(
                            rs.getLong("id"),
                            rs.getString("username"),
                            rs.getString("display_name"),
                            role,
                            "\u767b\u5f55\u6210\u529f"
                    );
                },
                username
        );
    }

    private AuthResponse findUser(String username, String message) {
        return jdbcTemplate.query(
                "SELECT id, username, display_name, role FROM app_user WHERE username = ?",
                rs -> {
                    if (!rs.next()) {
                        throw new IllegalStateException("\u8d26\u53f7\u4fdd\u5b58\u5931\u8d25");
                    }
                    return new AuthResponse(
                            rs.getLong("id"),
                            rs.getString("username"),
                            rs.getString("display_name"),
                            rs.getString("role"),
                            message
                    );
                },
                username
        );
    }

    private String normalizeRole(String role) {
        if (role == null || role.trim().isEmpty()) {
            return "MANAGER";
        }
        String normalized = role.trim().toUpperCase();
        if (!ALLOWED_ROLES.contains(normalized)) {
            throw new IllegalArgumentException("\u89d2\u8272\u53ea\u80fd\u662f\u670d\u52a1\u5458\u6216\u5e97\u957f");
        }
        return normalized;
    }

    private String roleLabel(String role) {
        return "WAITER".equals(role) ? "\u670d\u52a1\u5458" : "\u5e97\u957f";
    }

    private String hashPassword(String password) {
        byte[] salt = new byte[16];
        secureRandom.nextBytes(salt);
        byte[] hash = pbkdf2(password.toCharArray(), salt);
        return ITERATIONS + ":" + Base64.getEncoder().encodeToString(salt) + ":" + Base64.getEncoder().encodeToString(hash);
    }

    private boolean verifyPassword(String password, String storedHash) {
        String[] parts = storedHash.split(":");
        if (parts.length != 3) {
            return false;
        }
        byte[] salt = Base64.getDecoder().decode(parts[1]);
        byte[] expected = Base64.getDecoder().decode(parts[2]);
        byte[] actual = pbkdf2(password.toCharArray(), salt);
        if (actual.length != expected.length) {
            return false;
        }
        int diff = 0;
        for (int i = 0; i < actual.length; i++) {
            diff |= actual[i] ^ expected[i];
        }
        return diff == 0;
    }

    private byte[] pbkdf2(char[] password, byte[] salt) {
        try {
            KeySpec spec = new PBEKeySpec(password, salt, ITERATIONS, KEY_LENGTH);
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (NoSuchAlgorithmException | InvalidKeySpecException ex) {
            throw new IllegalStateException("\u5bc6\u7801\u52a0\u5bc6\u5931\u8d25", ex);
        }
    }

    private String requireText(String value, String message) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(message);
        }
        return value.trim();
    }
}
