package cn.wolfcode.ai.service.recommend;

import cn.wolfcode.ai.domain.SessionState;
import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;

@Component
public class StateStore {

    private final ConcurrentHashMap<String, SessionState> store = new ConcurrentHashMap<>();

    public SessionState getOrCreate(String sessionId) {
        return store.computeIfAbsent(sessionId, sid -> {
            SessionState state = new SessionState();
            state.setSessionId(sid);
            return state;
        });
    }

    public void save(SessionState state) {
        if (state != null && state.getSessionId() != null) {
            store.put(state.getSessionId(), state);
        }
    }

    public void clear(String sessionId) {
        if (sessionId != null) {
            store.remove(sessionId);
        }
    }
}
