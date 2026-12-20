package com.resourcecontracts.common.contract;

import com.resourcecontracts.common.resource.ResourceType;

/** Position type from the contract (spec: BLOCK_ORE / CONTAINER_BARREL / ITEM). */
public enum PositionKind {
    BLOCK_ORE(ResourceType.BLOCK),
    CONTAINER_BARREL(ResourceType.BARREL),
    ITEM(ResourceType.ITEM);

    public final ResourceType resourceType;

    PositionKind(ResourceType t) {
        this.resourceType = t;
    }

    public static PositionKind of(ResourceType t) {
        for (PositionKind k : values()) {
            if (k.resourceType == t) {
                return k;
            }
        }
        return ITEM;
    }

    public static PositionKind parse(String s) {
        try {
            return valueOf(s);
        } catch (Exception e) {
            return ITEM;
        }
    }
}
