package com.resourcecontracts;

public final class Reference {
    public static final String MODID = "resourcecontracts";
    public static final String NAME = "Resource Contracts";
    public static final String VERSION = "1.0.0";

    /** Maximum number of positions in one contract (limited by the GUI layout and validated on the server). */
    public static final int MAX_POSITIONS = 6;

    public static final int MAX_TITLE = 48;
    public static final int MAX_NAME = 40;
    public static final int MAX_TEXT = 200;

    private Reference() {
    }
}
