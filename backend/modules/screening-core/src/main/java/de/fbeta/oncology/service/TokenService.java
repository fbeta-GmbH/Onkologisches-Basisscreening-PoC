package de.fbeta.oncology.service;

import de.fbeta.oncology.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class TokenService {
  private static final Logger log = LoggerFactory.getLogger(TokenService.class);
  private final SecureRandom secureRandom = new SecureRandom();
  private final AppProperties properties;

  public TokenService(AppProperties properties) {
    this.properties = properties;
  }

  public String generateToken() {
    log.debug("Generating public form token");
    byte[] bytes = new byte[32];
    secureRandom.nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  public String hashToken(String token) {
    log.debug("Hashing token tokenPresent={}", token != null && !token.isBlank());
    try {
      MessageDigest digest = MessageDigest.getInstance("SHA-256");
      return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
    } catch (Exception e) {
      throw new IllegalStateException("Could not hash token", e);
    }
  }

  public Instant newExpiry() {
    Instant expiry = Instant.now().plusSeconds(properties.getTokenTtlMinutes() * 60);
    log.debug("Calculated token expiry ttlMinutes={} expiresAt={}", properties.getTokenTtlMinutes(), expiry);
    return expiry;
  }
}
