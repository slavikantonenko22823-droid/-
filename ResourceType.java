package com.resourcecontracts.common.resource;

public enum ResourceType {
    BLOCK, BARREL, ITEM;

    public static ResourceType parse(String s) {
        if (s != null) {
            for (ResourceType t : values()) {
                if (t.name().equalsIgnoreCase(s.trim())) {
                    return t;
                }
            }
        }
        throw new IllegalArgumentException("unknown resource type '" + s + "' (expected block | barrel | item)");
    }

    public static ResourceType byOrdinal(int i) {
        ResourceType[] v = values();
        return i >= 0 && i < v.length ? v[i] : ITEM;
    }
}
