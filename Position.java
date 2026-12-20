package com.resourcecontracts.common.contract;

import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

/**
 * One line of the contract: a resource from resources.json, the required amount, the progress and an
 * optional reward. The reward is stored as plain fields (not as an ItemStack) because its count may exceed 127.
 */
public class Position {
    public String key = "";
    public PositionKind kind = PositionKind.ITEM;
    public long required;
    public long collected;

    public String rewardItem = "";
    public int rewardMeta;
    public int rewardCount;

    public boolean done() {
        return collected >= required;
    }

    public boolean hasReward() {
        return rewardCount > 0 && rewardItem != null && !rewardItem.isEmpty();
    }

    /** Resolves the reward item (null if there is no reward or the item no longer exists). */
    public Item rewardItemObject() {
        if (!hasReward()) {
            return null;
        }
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(rewardItem));
        return item == null || item == Items.AIR ? null : item;
    }

    public ItemStack rewardDisplayStack() {
        Item item = rewardItemObject();
        return item == null ? ItemStack.EMPTY : new ItemStack(item, 1, rewardMeta);
    }

    public NBTTagCompound write() {
        NBTTagCompound t = new NBTTagCompound();
        t.setString("Key", key);
        t.setString("Kind", kind.name());
        t.setLong("Required", required);
        t.setLong("Collected", collected);
        t.setString("RewardItem", rewardItem == null ? "" : rewardItem);
        t.setInteger("RewardMeta", rewardMeta);
        t.setInteger("RewardCount", rewardCount);
        return t;
    }

    public static Position read(NBTTagCompound t) {
        Position p = new Position();
        p.key = t.getString("Key");
        p.kind = PositionKind.parse(t.getString("Kind"));
        p.required = t.getLong("Required");
        p.collected = t.getLong("Collected");
        p.rewardItem = t.getString("RewardItem");
        p.rewardMeta = t.getInteger("RewardMeta");
        p.rewardCount = t.getInteger("RewardCount");
        return p;
    }
}
