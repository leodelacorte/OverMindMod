package com.modtek.ai;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Protecao de seguranca da Internet {@code tek://}:
 * - Armazena senha apenas como hash SHA-256 com prefixo de dominio (nunca em texto puro).
 * - Comparacao em tempo constante contra timing attacks.
 */
public final class NetworkSecurity {
    private static final String SALT = "modtek-tek-net-v2:";

    private NetworkSecurity() {}

    public static String hash(String plain) {
        if (plain == null || plain.isBlank()) return "";
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] dig = md.digest((SALT + plain.trim()).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(dig.length * 2);
            for (byte b : dig) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 indisponivel", e);
        }
    }

    public static boolean verify(String expectedHash, String plain) {
        if (expectedHash == null || expectedHash.isEmpty()) return true;
        if (plain == null || plain.isBlank()) return false;
        byte[] a = expectedHash.getBytes(StandardCharsets.UTF_8);
        byte[] b = hash(plain).getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(a, b);
    }

    public static String sanitizeMessage(String raw) {
        if (raw == null) return "";
        String s = raw.replaceAll("[\\r\\n\\t]", " ").trim();
        return s.length() > 120 ? s.substring(0, 120) : s;
    }
}
