package com.minimall.common;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 轻量 JWT（HS256）签发与校验。载荷仅包含 sub(用户 id)、role、iat、exp。
 */
@Component
public class JwtService {

    public record JwtClaims(long userId, String role) {
    }

    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();
    private static final Pattern SUB_PATTERN = Pattern.compile("\"sub\"\\s*:\\s*(\\d+)");
    private static final Pattern ROLE_PATTERN = Pattern.compile("\"role\"\\s*:\\s*\"([A-Z_]+)\"");
    private static final Pattern EXP_PATTERN = Pattern.compile("\"exp\"\\s*:\\s*(\\d+)");

    private final byte[] secret;
    private final long expireSeconds;

    public JwtService(@Value("${app.jwt.secret}") String secret,
                      @Value("${app.jwt.expire-hours:24}") long expireHours) {
        if (secret == null || secret.length() < 32) {
            throw new IllegalStateException("app.jwt.secret 长度至少为 32 个字符");
        }
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
        this.expireSeconds = Math.max(1, expireHours) * 3600L;
    }

    public String issue(long userId, String role) {
        long now = Instant.now().getEpochSecond();
        String header = ENCODER.encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
        String payloadJson = "{\"sub\":" + userId + ",\"role\":\"" + role + "\",\"iat\":" + now
                + ",\"exp\":" + (now + expireSeconds) + "}";
        String payload = ENCODER.encodeToString(payloadJson.getBytes(StandardCharsets.UTF_8));
        return header + "." + payload + "." + sign(header + "." + payload);
    }

    /**
     * 校验签名与过期时间；无效返回 null。
     */
    public JwtClaims parse(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            return null;
        }
        try {
            String expected = sign(parts[0] + "." + parts[1]);
            if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), parts[2].getBytes(StandardCharsets.UTF_8))) {
                return null;
            }
            String json = new String(DECODER.decode(parts[1]), StandardCharsets.UTF_8);
            Matcher sub = SUB_PATTERN.matcher(json);
            Matcher role = ROLE_PATTERN.matcher(json);
            Matcher exp = EXP_PATTERN.matcher(json);
            if (!sub.find() || !role.find() || !exp.find()) {
                return null;
            }
            long expiresAt = Long.parseLong(exp.group(1));
            if (Instant.now().getEpochSecond() >= expiresAt) {
                return null;
            }
            return new JwtClaims(Long.parseLong(sub.group(1)), role.group(1));
        } catch (RuntimeException e) {
            return null;
        }
    }

    private String sign(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return ENCODER.encodeToString(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("HmacSHA256 not available", e);
        }
    }
}
