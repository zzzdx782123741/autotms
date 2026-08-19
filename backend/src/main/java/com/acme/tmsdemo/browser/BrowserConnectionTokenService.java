package com.acme.tmsdemo.browser;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class BrowserConnectionTokenService {
    private final SecureRandom random = new SecureRandom();
    private final Map<String, TokenRecord> tokens = new ConcurrentHashMap<>();
    private Clock clock;
    private final int ttlSeconds;

    @Autowired
    public BrowserConnectionTokenService(@Value("${tms-demo.browser.connection-token-seconds:60}") int ttlSeconds) {
        this(Clock.systemUTC(), ttlSeconds);
    }

    BrowserConnectionTokenService(Clock clock, int ttlSeconds) {
        this.clock = clock;
        this.ttlSeconds = ttlSeconds;
    }

    public String issue(String browserSessionId) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        tokens.put(hexDigest(raw), new TokenRecord(browserSessionId, clock.instant().plusSeconds(ttlSeconds)));
        return raw;
    }

    public boolean consume(String browserSessionId, String rawToken) {
        if (browserSessionId == null || rawToken == null || rawToken.length() > 256) return false;
        String digest = hexDigest(rawToken);
        TokenRecord record = tokens.get(digest);
        if (record == null || !record.browserSessionId().equals(browserSessionId)
            || clock.instant().isAfter(record.expiresAt())) return false;
        return tokens.remove(digest, record);
    }

    void setClockForTest(Clock clock) { this.clock = clock; }

    private String hexDigest(String value) {
        try {
            return java.util.HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("JVM 不支持 SHA-256", impossible);
        }
    }

    private record TokenRecord(String browserSessionId, Instant expiresAt) {}
}
