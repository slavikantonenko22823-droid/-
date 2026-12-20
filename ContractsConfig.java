package com.resourcecontracts.common;

import net.minecraftforge.common.config.Configuration;

import java.io.File;

/** General options: config/resourcecontracts/resourcecontracts.cfg */
public final class ContractsConfig {
    public static boolean autoTrackMining;
    public static boolean autoTrackPickup;
    public static boolean allowSelfContract;
    public static int maxRequired = 1_000_000_000;
    public static int maxDurationHours = 24 * 365;
    public static int maxVaultStacks = 512;
    public static int maxOpenContractsPerPlayer = 20;

    private ContractsConfig() {
    }

    public static void init(File file) {
        Configuration cfg = new Configuration(file);
        try {
            cfg.load();
            String c = "general";
            autoTrackMining = cfg.getBoolean("autoTrackMining", c, false,
                    "Count blocks mined by the contractor towards BLOCK_ORE positions automatically. "
                            + "WARNING: can be farmed by placing and re-mining blocks. Off by default.");
            autoTrackPickup = cfg.getBoolean("autoTrackPickup", c, false,
                    "Count items picked up by the contractor towards ITEM positions automatically "
                            + "(items thrown by players are ignored). Off by default.");
            allowSelfContract = cfg.getBoolean("allowSelfContract", c, false,
                    "Allow one player to be both customer and contractor (useful for testing).");
            maxRequired = cfg.getInt("maxRequired", c, 1_000_000_000, 1, Integer.MAX_VALUE,
                    "Maximum required amount of a single position.");
            maxDurationHours = cfg.getInt("maxDurationHours", c, 24 * 365, 1, 24 * 365 * 10,
                    "Maximum contract duration in hours.");
            maxVaultStacks = cfg.getInt("maxVaultStacks", c, 512, 9, 8192,
                    "Maximum number of item stacks a single contract can hold in delivered goods / escrow.");
            maxOpenContractsPerPlayer = cfg.getInt("maxOpenContractsPerPlayer", c, 20, 1, 1000,
                    "Maximum number of DRAFT / PENDING contracts one player can create.");
        } finally {
            if (cfg.hasChanged()) {
                cfg.save();
            }
        }
    }
}
