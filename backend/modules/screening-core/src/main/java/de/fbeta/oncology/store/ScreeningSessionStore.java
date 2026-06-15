package de.fbeta.oncology.store;

import de.fbeta.oncology.model.ScreeningSession;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class ScreeningSessionStore {
  private final ConcurrentHashMap<UUID, ScreeningSession> sessions = new ConcurrentHashMap<>();

  public ScreeningSession save(ScreeningSession session) {
    session.setUpdatedAt(Instant.now());
    sessions.put(session.getId(), session);
    return session;
  }

  public Optional<ScreeningSession> findById(UUID id) {
    return Optional.ofNullable(sessions.get(id));
  }

  public Collection<ScreeningSession> findAll() {
    return sessions.values();
  }

  public void clear() { sessions.clear(); }
}
