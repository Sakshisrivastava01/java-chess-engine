package web;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages isolated game sessions keyed by unique session IDs for concurrent clients.
 */
public final class SessionManager {
    public static final class NotFoundException extends RuntimeException {
        public NotFoundException(String message) {
            super(message);
        }
    }

    private static final int MAX_ACTIVE_SESSIONS = 500;
    private static final long SESSION_TTL_MS = 6L * 60L * 60L * 1000L; // 6 hours

    private final Map<String, GameSession> sessions = new ConcurrentHashMap<>();

    public GameSession createSession(String difficultyName) {
        pruneExpiredSessions();
        String id = UUID.randomUUID().toString();
        GameSession.Difficulty difficulty = GameSession.Difficulty.fromName(difficultyName);
        GameSession session = new GameSession(id, difficulty);
        sessions.put(id, session);
        return session;
    }

    public GameSession getSession(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            throw new GameSession.BadRequestException("Session ID is required.");
        }
        GameSession session = sessions.get(sessionId);
        if (session == null) {
            throw new NotFoundException("Game session not found: " + sessionId);
        }
        return session;
    }

    public boolean removeSession(String sessionId) {
        return sessionId != null && sessions.remove(sessionId) != null;
    }

    public int getActiveSessionCount() {
        return sessions.size();
    }

    private void pruneExpiredSessions() {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<String, GameSession>> it = sessions.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, GameSession> entry = it.next();
            if (now - entry.getValue().getLastAccessedMillis() > SESSION_TTL_MS) {
                it.remove();
            }
        }
        if (sessions.size() >= MAX_ACTIVE_SESSIONS) {
            String oldestKey = null;
            long oldestAccess = Long.MAX_VALUE;
            for (Map.Entry<String, GameSession> entry : sessions.entrySet()) {
                long accessed = entry.getValue().getLastAccessedMillis();
                if (accessed < oldestAccess) {
                    oldestAccess = accessed;
                    oldestKey = entry.getKey();
                }
            }
            if (oldestKey != null) {
                sessions.remove(oldestKey);
            }
        }
    }
}
