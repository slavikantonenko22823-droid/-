package com.resourcecontracts.common.contract;

public enum ContractStatus {
    DRAFT(0xAAAAAA),
    PENDING_SIGNATURE(0xFFAA00),
    ACTIVE(0x55FF55),
    COMPLETED(0x55FFFF),
    BREACHED(0xFF5555),
    CANCELLED(0x888888);

    public final int color;

    ContractStatus(int color) {
        this.color = color;
    }

    public String langKey() {
        return "status.resourcecontracts." + name().toLowerCase();
    }

    public boolean isFinal() {
        return this == COMPLETED || this == BREACHED || this == CANCELLED;
    }

    public static ContractStatus parse(String s) {
        try {
            return valueOf(s);
        } catch (Exception e) {
            return DRAFT;
        }
    }
}
