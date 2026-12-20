package com.resourcecontracts.common;

public class CommonProxy {
    public void preInit() {
    }

    /** Runs the task on the client main thread (no-op on a dedicated server). */
    public void runOnClient(Runnable r) {
    }
}
