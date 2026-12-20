package com.resourcecontracts.common.resource;

public enum CountMode {
    /** Count whole items (barrels). */
    ITEMS,
    /** Count the units (mB / gas units) stored inside the barrels. */
    UNITS;

    public static CountMode parse(String s) {
        if (s != null) {
            for (CountMode m : values()) {
                if (m.name().equalsIgnoreCase(s.trim())) {
                    return m;
                }
            }
        }
        throw new IllegalArgumentException("unknown countMode '" + s + "' (expected items | units)");
    }
}
