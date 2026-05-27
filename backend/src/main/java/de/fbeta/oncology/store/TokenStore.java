package de.fbeta.oncology.store;

import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class TokenStore {
  private final ConcurrentHashMap<String, UUID> tokenHashToSessionId = new ConcurrentHashMap<>();

  public void put(String tokenHash, UUID sessionId) {
    tokenHashToSessionId.put(tokenHash, sessionId);
  }

  public Optional<UUID> findSessionIdByTokenHash(String tokenHash) {
    return Optional.ofNullable(tokenHashToSessionId.get(tokenHash));
  }

  public void remove(String tokenHash) { tokenHashToSessionId.remove(tokenHash); }
  public void clear() { tokenHashToSessionId.clear(); }
}
