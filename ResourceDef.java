package com.resourcecontracts.common.resource;

import java.util.ArrayList;
import java.util.List;

/** One entry of resources.json. */
public class ResourceDef {
    public String key;
    public ResourceType type = ResourceType.ITEM;
    public String registryName;
    public String oreDict;
    /** Metadata filter for registryName matching, -1 = any. */
    public int meta = -1;
    public String displayName;
    public String icon;
    public boolean enabled = true;

    public final List<NbtRule> nbtMatch = new ArrayList<>();

    // --- barrel rules
    public boolean requireFull;
    public CountMode countMode = CountMode.ITEMS;
    public String amountTag;
    public String fluidTag;
    public String fluidName;
    public String capacityTag;
    public long capacity;

    public String name() {
        return displayName == null || displayName.isEmpty() ? key : displayName;
    }
}
