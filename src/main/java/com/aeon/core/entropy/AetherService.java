package com.aeon.core.entropy;

import org.springframework.stereotype.Service;
import org.mapdb.DB;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AetherService {

    private final EntropyStore entropyStore;
    private final ConcurrentHashMap<String, String> stateCache = new ConcurrentHashMap<>();

    public AetherService(EntropyStore entropyStore) {
        this.entropyStore = entropyStore;
    }

    // Strategy A: Fast In-Memory Cache Read
    public String readFromCache(String timelineId) throws Exception {
        // Super fast, but might be empty (cold start)
        if (stateCache.containsKey(timelineId)) {
            return stateCache.get(timelineId);
        }
        throw new RuntimeException("Cache Miss");
    }

    // Strategy B: Off-Heap MapDB Storage Scan
    public String readFromMapDB(String timelineId) throws Exception {
        // Slightly slower disk I/O, but highly reliable
        Thread.sleep(30); // Simulate light disk seek
        try (DB shadow = entropyStore.createShadowStore(timelineId)) {
            String lastKnownGood = (String) shadow
                    .hashMap("system_registry")
                    .createOrOpen()
                    .get("last_stable_state");
            if (lastKnownGood != null) {
                return lastKnownGood;
            }
        }
        throw new RuntimeException("MapDB State Missing");
    }

    // Strategy C: Default System Fallback
    public String getSystemFallback() throws Exception {
        Thread.sleep(80); // Slowly compute default
        return "STATE_DEFAULTS_GENERIC";
    }

    public void updateTelemetry(String timelineId, String verifiedState) {
        stateCache.put(timelineId, verifiedState);
    }
}