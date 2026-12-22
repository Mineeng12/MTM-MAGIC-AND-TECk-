package com.magictech.net;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-side memory of "this entity id is drawn at this size".
 * Plain Java on purpose (no Minecraft client imports) so the server can load this class too.
 */
public final class ScaleCache {
    private static final Map<Integer, Float> SCALES = new ConcurrentHashMap<>();

    private ScaleCache() {}

    public static float get(int entityId) {
        Float f = SCALES.get(entityId);
        return f == null ? 1.0f : f;
    }

    public static void put(int entityId, float scale) {
        if (scale == 1.0f) SCALES.remove(entityId);
        else SCALES.put(entityId, scale);
    }

    public static void remove(int entityId) {
        SCALES.remove(entityId);
    }

    public static void clear() {
        SCALES.clear();
    }
}
