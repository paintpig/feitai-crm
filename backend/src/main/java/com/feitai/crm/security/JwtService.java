package com.feitai.crm.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.feitai.crm.common.ApiException;
import com.feitai.crm.model.security.JwtHeader;
import com.feitai.crm.model.security.JwtPayload;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    private static final String EXAMPLE_SECRET = "replace-with-a-long-random-secret";

    private final ObjectMapper objectMapper;
    private final byte[] secret;
    private final long expirationHours;

    public JwtService(
            ObjectMapper objectMapper,
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.expiration-hours:12}") long expirationHours) {
        if (secret == null || secret.trim().isEmpty()) {
            throw new IllegalStateException("FEITAI_JWT_SECRET 未配置");
        }
        byte[] secretBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (EXAMPLE_SECRET.equals(secret)) {
            throw new IllegalStateException("FEITAI_JWT_SECRET 不能使用示例占位值");
        }
        if (secretBytes.length < 32) {
            throw new IllegalStateException("FEITAI_JWT_SECRET 长度不能少于 32 字节");
        }
        this.objectMapper = objectMapper;
        this.secret = secretBytes;
        this.expirationHours = expirationHours;
    }

    public String issue(Long userId, String username, int tokenVersion) {
        try {
            JwtHeader header = new JwtHeader("HS256", "JWT");

            Instant now = Instant.now();
            JwtPayload payload = new JwtPayload(
                    userId,
                    username,
                    tokenVersion,
                    now.getEpochSecond(),
                    now.plus(expirationHours, ChronoUnit.HOURS).getEpochSecond());

            String unsigned = encode(header) + "." + encode(payload);
            return unsigned + "." + sign(unsigned);
        } catch (Exception exception) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "登录凭证签发失败");
        }
    }

    public ParsedToken parseToken(String token) {
        try {
            String[] parts = token.split("\\.");
            if (parts.length != 3) {
                throw new IllegalArgumentException("token format");
            }
            String unsigned = parts[0] + "." + parts[1];
            byte[] actual = parts[2].getBytes(StandardCharsets.US_ASCII);
            byte[] expected = sign(unsigned).getBytes(StandardCharsets.US_ASCII);
            if (!MessageDigest.isEqual(actual, expected)) {
                throw new IllegalArgumentException("signature");
            }

            byte[] decoded = Base64.getUrlDecoder().decode(parts[1]);
            JwtPayload payload = objectMapper.readValue(decoded, JwtPayload.class);
            Long userId = payload.getSub();
            long expiresAt = payload.getExp();
            if (Instant.now().getEpochSecond() >= expiresAt) {
                throw new IllegalArgumentException("expired");
            }
            return new ParsedToken(userId, payload.getVer());
        } catch (Exception exception) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "登录已过期，请重新登录");
        }
    }

    public static final class ParsedToken {
        private final Long userId;
        private final int tokenVersion;

        public ParsedToken(Long userId, int tokenVersion) {
            this.userId = userId;
            this.tokenVersion = tokenVersion;
        }

        public Long getUserId() {
            return userId;
        }

        public int getTokenVersion() {
            return tokenVersion;
        }
    }

    private String encode(Object value) throws Exception {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(objectMapper.writeValueAsBytes(value));
    }

    private String sign(String value) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret, "HmacSHA256"));
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(mac.doFinal(value.getBytes(StandardCharsets.US_ASCII)));
    }
}
