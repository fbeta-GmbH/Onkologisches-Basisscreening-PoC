package de.fbeta.oncology.store;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class TokenStore {
  private static final Logger log = LoggerFactory.getLogger(TokenStore.class);
  private final ConcurrentHashMap<String, UUID> tokenHashToSessionId = new ConcurrentHashMap<>();

  public void put(String tokenHash, UUID sessionId) {
    log.debug("Storing token hash mapping for sessionId={}", sessionId);
    tokenHashToSessionId.put(tokenHash, sessionId);
  }

  public Optional<UUID> findSessionIdByTokenHash(String tokenHash) {
    Optional<UUID> sessionId = Optional.ofNullable(tokenHashToSessionId.get(tokenHash));
    log.debug("Lookup token hash found={}", sessionId.isPresent());
    return sessionId;
  }

  public void remove(String tokenHash) {
    log.debug("Removing token hash mapping");
    tokenHashToSessionId.remove(tokenHash);
  }
  public void clear() { tokenHashToSessionId.clear(); }
}
