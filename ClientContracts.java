package com.resourcecontracts.common.contract;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Client-side cache of contracts received through PacketSyncContract. Never trusted by the server. */
public final class ClientContracts {
    private static final Map<UUID, Contract> CACHE = new HashMap<>();

    private ClientContracts() {
    }

    public static void put(Contract c) {
        CACHE.put(c.id, c);
    }

    public static Contract get(UUID id) {
        return id == null ? null : CACHE.get(id);
    }

    public static void clear() {
        CACHE.clear();
    }
}
