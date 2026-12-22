package dev.stageflow.security;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** RFC 6238, HMAC-SHA1, 30 second step, six digits. No external dependencies. */
public final class Totp {
    private Totp() {}
    public static byte[] decode(String secret) {
        if (secret == null || !secret.matches("[A-Z2-7]{32}")) throw new IllegalArgumentException("Expected 32 unpadded base32 characters");
        byte[] out = new byte[20]; int acc = 0, bits = 0, i = 0;
        for (char c : secret.toCharArray()) {
            acc = (acc << 5) | "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567".indexOf(c); bits += 5;
            if (bits >= 8) { bits -= 8; out[i++] = (byte)(acc >> bits); }
        }
        return out;
    }
    public static String code(byte[] key, long step, int digits) {
        if (step < 0 || (digits != 6 && digits != 8)) throw new IllegalArgumentException();
        try {
            Mac mac = Mac.getInstance("HmacSHA1"); mac.init(new SecretKeySpec(key, "HmacSHA1"));
            byte[] digest = mac.doFinal(ByteBuffer.allocate(8).putLong(step).array());
            int offset = digest[digest.length - 1] & 15;
            int val = ByteBuffer.wrap(digest, offset, 4).getInt() & 0x7fffffff;
            return String.format(java.util.Locale.ROOT, "%0" + digits + "d", val % (digits == 6 ? 1000000 : 100000000));
        } catch (java.security.GeneralSecurityException ex) { throw new IllegalStateException(ex); }
    }
    /** Returns matched time step, or -1. Reuse prevention is a separate atomic database operation. */
    public static long match(byte[] key, String submitted, long epochSeconds) {
        if (submitted == null || !submitted.matches("[0-9]{6}")) return -1;
        long current = Math.floorDiv(epochSeconds, 30), matched = -1;
        for (long t = Math.max(0, current - 1); t <= current + 1; t++) {
            if (MessageDigest.isEqual(code(key, t, 6).getBytes(StandardCharsets.US_ASCII), submitted.getBytes(StandardCharsets.US_ASCII))) matched = t;
        }
        return matched;
    }
}
