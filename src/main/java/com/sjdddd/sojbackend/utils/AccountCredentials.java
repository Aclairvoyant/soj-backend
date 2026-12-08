package com.sjdddd.sojbackend.utils;

import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.exception.BusinessException;
import org.springframework.util.DigestUtils;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;

public final class AccountCredentials {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int ITERATIONS = 600000;
    private static final String PREFIX = "pbkdf2-sha256$600000$";

    private AccountCredentials() {}

    public static void validatePassword(String value) {
        if (value == null || value.isBlank() || value.length() < 8) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "密码至少需要 8 位");
        }
    }

    public static String email(String value) {
        if (value == null || value.trim().length() > 256 ||
                !value.trim().matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "请输入正确的邮箱");
        }
        return value.trim().toLowerCase(Locale.ROOT);
    }

    public static String hash(String password) {
        validatePassword(password);
        byte[] salt = new byte[16];
        RANDOM.nextBytes(salt);
        return PREFIX + Base64.getEncoder().encodeToString(salt) + "$" +
                Base64.getEncoder().encodeToString(derive(password, salt));
    }

    public static boolean legacy(String hash) {
        return hash != null && hash.matches("[0-9a-f]{32}");
    }

    public static boolean matches(String password, String hash) {
        if (password == null || hash == null) return false;
        if (legacy(hash)) {
            String digest = DigestUtils.md5DigestAsHex(("sjdddd" + password).getBytes(StandardCharsets.UTF_8));
            return MessageDigest.isEqual(digest.getBytes(StandardCharsets.US_ASCII), hash.getBytes(StandardCharsets.US_ASCII));
        }
        if (!hash.startsWith(PREFIX)) return false;
        String[] parts = hash.substring(PREFIX.length()).split("\\$", -1);
        if (parts.length != 2) return false;
        try {
            byte[] salt = Base64.getDecoder().decode(parts[0]);
            byte[] expected = Base64.getDecoder().decode(parts[1]);
            return salt.length == 16 && expected.length == 32 && MessageDigest.isEqual(expected, derive(password, salt));
        } catch (IllegalArgumentException malformed) {
            return false;
        }
    }

    private static byte[] derive(String password, byte[] salt) {
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, ITERATIONS, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Password hashing unavailable", e);
        } finally {
            spec.clearPassword();
        }
    }
}
