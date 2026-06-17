package de.fbeta.oncology.store;

import de.fbeta.oncology.model.ScreeningSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class ScreeningSessionStore {
  private static final Logger log = LoggerFactory.getLogger(ScreeningSessionStore.class);
  private final ConcurrentHashMap<UUID, ScreeningSession> sessions = new ConcurrentHashMap<>();

  public ScreeningSession save(ScreeningSession session) {
    log.debug("Saving screening session id={} status={}", session.getId(), session.getStatus());
    session.setUpdatedAt(Instant.now());
    sessions.put(session.getId(), session);
    return session;
  }

  public Optional<ScreeningSession> findById(UUID id) {
    Optional<ScreeningSession> session = Optional.ofNullable(sessions.get(id));
    log.debug("Lookup screening session id={} found={}", id, session.isPresent());
    return session;
  }

  public Collection<ScreeningSession> findAll() {
    log.debug("Loading all screening sessions count={}", sessions.size());
    return sessions.values();
  }

  public void clear() { sessions.clear(); }
}
