package botamochi129.bte.mod.rail;

import botamochi129.bte.mod.block.entity.StraightNodeBlockEntity;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Rail hex ID -> CantProfile runtime index.
 *
 * <p>Cant is visual-only data consumed by rail/vehicle rendering. The primary source is
 * {@code StraightNodeBlockEntity#readCompoundTag}, which runs on both server world load and
 * client BE sync.
 *
 * <p>Keys are {@code Rail#getHexId()} (canonical endpoint ordering). The same rail may be
 * referenced by both endpoint BTE nodes, so we track owners per BE and only remove an entry
 * when no owner still provides it.
 */
public final class CantRegistry {

    private static final Map<String, CantProfile> BY_RAIL = new ConcurrentHashMap<>();
    private static final Map<String, Map<StraightNodeBlockEntity, CantProfile>> OWNERS = new ConcurrentHashMap<>();
    private static final Object LOCK = new Object();

    private CantRegistry() {
    }

    public static void put(String railHexId, CantProfile profile) {
        if (railHexId == null || railHexId.isEmpty() || profile == null) return;
        synchronized (LOCK) {
            if (profile.isNone()) {
                removeInternal(railHexId);
            } else {
                BY_RAIL.put(railHexId, profile);
                OWNERS.remove(railHexId); // legacy ownerless write
            }
        }
    }

    /** Owner-aware registration. Preferred for BE-backed cant data. */
    public static void put(StraightNodeBlockEntity owner, String railHexId, CantProfile profile) {
        if (owner == null) {
            put(railHexId, profile);
            return;
        }
        if (railHexId == null || railHexId.isEmpty()) return;
        synchronized (LOCK) {
            if (profile == null || profile.isNone()) {
                remove(owner, railHexId);
                return;
            }
            OWNERS.computeIfAbsent(railHexId, k -> new WeakHashMap<>()).put(owner, profile);
            BY_RAIL.put(railHexId, profile);
        }
    }

    public static void remove(String railHexId) {
        if (railHexId == null || railHexId.isEmpty()) return;
        synchronized (LOCK) {
            removeInternal(railHexId);
        }
    }

    /** Owner-aware removal. Keeps another owner's value when present. */
    public static void remove(StraightNodeBlockEntity owner, String railHexId) {
        if (owner == null) {
            remove(railHexId);
            return;
        }
        if (railHexId == null || railHexId.isEmpty()) return;
        synchronized (LOCK) {
            final Map<StraightNodeBlockEntity, CantProfile> owners = OWNERS.get(railHexId);
            if (owners == null) {
                BY_RAIL.remove(railHexId);
                return;
            }
            owners.remove(owner);
            refreshRail(railHexId, owners);
        }
    }

    /**
     * Reconcile one BE's cant map after read. Removes stale entries previously owned by this BE
     * unless another owner still has a value.
     */
    public static void reconcileNode(StraightNodeBlockEntity owner,
                                     Map<String, CantProfile> previous,
                                     Map<String, CantProfile> current) {
        if (owner == null) return;
        synchronized (LOCK) {
            if (previous != null) {
                for (String railHexId : previous.keySet()) {
                    if (railHexId == null || railHexId.isEmpty()) continue;
                    if (current != null && current.containsKey(railHexId)) continue;
                    final Map<StraightNodeBlockEntity, CantProfile> owners = OWNERS.get(railHexId);
                    if (owners != null) {
                        owners.remove(owner);
                        refreshRail(railHexId, owners);
                    } else {
                        // Legacy ownerless entry: only remove if no current owner claims it.
                        BY_RAIL.remove(railHexId);
                    }
                }
            }
            if (current != null) {
                for (Map.Entry<String, CantProfile> entry : current.entrySet()) {
                    final String railHexId = entry.getKey();
                    final CantProfile profile = entry.getValue();
                    if (railHexId == null || railHexId.isEmpty() || profile == null || profile.isNone()) continue;
                    OWNERS.computeIfAbsent(railHexId, k -> new WeakHashMap<>()).put(owner, profile);
                    BY_RAIL.put(railHexId, profile);
                }
            }
        }
    }

    /** Remove all entries owned by this BE. Call from BE invalidation/removal paths. */
    public static void removeNode(StraightNodeBlockEntity owner) {
        if (owner == null) return;
        synchronized (LOCK) {
            for (Map.Entry<String, Map<StraightNodeBlockEntity, CantProfile>> entry : OWNERS.entrySet()) {
                final Map<StraightNodeBlockEntity, CantProfile> owners = entry.getValue();
                if (owners.remove(owner) != null) {
                    refreshRail(entry.getKey(), owners);
                }
            }
        }
    }

    /**
     * @return configured cant, or {@code null} if none.
     */
    public static CantProfile get(String railHexId) {
        if (railHexId == null || railHexId.isEmpty()) return null;
        return BY_RAIL.get(railHexId);
    }

    /** Canted rails only. Returned map is read-only. */
    public static Map<String, CantProfile> all() {
        return Collections.unmodifiableMap(BY_RAIL);
    }

    /**
     * Clear session-scoped runtime state. Static maps outlive world/session boundaries.
     */
    public static void clear() {
        synchronized (LOCK) {
            BY_RAIL.clear();
            OWNERS.clear();
        }
    }

    private static void removeInternal(String railHexId) {
        BY_RAIL.remove(railHexId);
        OWNERS.remove(railHexId);
    }

    private static void refreshRail(String railHexId, Map<StraightNodeBlockEntity, CantProfile> owners) {
        owners.entrySet().removeIf(e -> e.getKey() == null || e.getValue() == null || e.getValue().isNone());
        if (owners.isEmpty()) {
            BY_RAIL.remove(railHexId);
            OWNERS.remove(railHexId);
            return;
        }
        CantProfile chosen = null;
        for (CantProfile profile : owners.values()) {
            if (profile != null && !profile.isNone()) {
                chosen = profile;
            }
        }
        if (chosen == null) {
            BY_RAIL.remove(railHexId);
            OWNERS.remove(railHexId);
        } else {
            BY_RAIL.put(railHexId, chosen);
        }
    }
}
